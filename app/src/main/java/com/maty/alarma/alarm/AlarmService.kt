package com.maty.alarma.alarm

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.maty.alarma.app
import com.maty.alarma.data.Alarm
import com.maty.alarma.data.title
import com.maty.alarma.util.Fmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Servicio en primer plano que hace sonar la alarma: sonido, vibración, pantalla completa
 * y, si no la apagás, la vuelve a programar cada N minutos.
 */
class AlarmService : Service() {

    companion object {
        const val ACTION_RING = "com.maty.alarma.RING"
        const val ACTION_SNOOZE = "com.maty.alarma.SNOOZE"
        const val ACTION_DISMISS = "com.maty.alarma.DISMISS"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_REPEAT_COUNT = "repeat_count"
        const val EXTRA_WAKE_CHECK = "wake_check"
        const val EXTRA_TEST = "test"

        fun ring(context: Context, alarmId: Long, repeatCount: Int, wakeCheck: Boolean, test: Boolean) {
            val i = Intent(context, AlarmService::class.java)
                .setAction(ACTION_RING)
                .putExtra(EXTRA_ALARM_ID, alarmId)
                .putExtra(EXTRA_REPEAT_COUNT, repeatCount)
                .putExtra(EXTRA_WAKE_CHECK, wakeCheck)
                .putExtra(EXTRA_TEST, test)
            ContextCompat.startForegroundService(context, i)
        }

        fun command(context: Context, action: String) {
            ContextCompat.startForegroundService(context, Intent(context, AlarmService::class.java).setAction(action))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var volumeJob: Job? = null
    private var timeoutJob: Job? = null
    private var savedStreamVolume: Int? = null

    private var current: Alarm? = null
    private var repeatCount = 0
    private var wakeCheck = false
    private var test = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Siempre hay que pasar a primer plano enseguida, venga la orden que venga.
        val c = current
        val notification = if (c != null) ringingNotification(c)
        else Notifications.ringing(this, "Alarma", "Sonando…", false)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else 0
        ServiceCompat.startForeground(this, Notifications.RING_ID, notification, type)

        when (intent?.action) {
            ACTION_RING -> {
                val id = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                val count = intent.getIntExtra(EXTRA_REPEAT_COUNT, 0)
                val wc = intent.getBooleanExtra(EXTRA_WAKE_CHECK, false)
                val t = intent.getBooleanExtra(EXTRA_TEST, false)
                scope.launch { startRinging(id, count, wc, t) }
            }
            ACTION_SNOOZE -> snooze()
            ACTION_DISMISS -> dismiss()
            else -> if (current == null) stopNow()
        }
        return START_NOT_STICKY
    }

    private suspend fun startRinging(alarmId: Long, count: Int, wc: Boolean, isTest: Boolean) {
        val alarm = withContext(Dispatchers.IO) { app.db.alarmDao().get(alarmId) }
        if (alarm == null) {
            if (current == null) stopNow()
            return
        }
        // Si ya estaba sonando otra, la damos por no atendida y la reprogramamos.
        current?.let { previous ->
            stopSound()
            if (previous.id != alarm.id) {
                scheduleFollowUp(previous, repeatCount, test)?.let { at ->
                    Notifications.showFollowUp(this, previous, at, snoozed = false)
                }
            }
        }
        val settings = app.settings.current()
        current = alarm
        repeatCount = count
        wakeCheck = wc
        test = isTest

        AlarmScheduler.cancelRepeat(this, alarm.id)
        Notifications.cancelFollowUp(this, alarm.id)
        acquireWakeLock(alarm.ringMinutes)
        getSystemService(NotificationManager::class.java).notify(Notifications.RING_ID, ringingNotification(alarm))
        RingingState.set(RingState.Ringing(alarm, count, wc, isTest))

        if (settings.forceSystemVolume) raiseStreamVolume()
        playSound(alarm)
        if (alarm.vibrate) startVibration()

        timeoutJob?.cancel()
        timeoutJob = scope.launch {
            delay(alarm.ringMinutes.coerceAtLeast(1) * 60_000L)
            onTimeout()
        }
    }

    private fun ringingNotification(alarm: Alarm): android.app.Notification {
        val title = if (wakeCheck) "¿Seguís despierto?" else alarm.title()
        val extra = when {
            test -> " · prueba"
            repeatCount > 0 -> " · repetición $repeatCount"
            else -> ""
        }
        return Notifications.ringing(this, title, Fmt.time(alarm.hour, alarm.minute) + extra, alarm.mathChallenge)
    }

    /** Sonó todo el tiempo configurado y nadie la apagó. */
    private fun onTimeout() {
        val alarm = current ?: return
        stopSound()
        val at = scheduleFollowUp(alarm, repeatCount, test)
        current = null
        if (at != null) {
            Notifications.showFollowUp(this, alarm, at, snoozed = false)
            RingingState.set(RingState.Waiting(alarm, at, snoozed = false))
        } else {
            if (!test) Notifications.showMissed(this, alarm)
            RingingState.set(RingState.Idle)
        }
        stopNow()
    }

    private fun scheduleFollowUp(alarm: Alarm, count: Int, isTest: Boolean): Long? {
        if (isTest || alarm.repeatMinutes <= 0) return null
        if (alarm.maxRepeats > 0 && count >= alarm.maxRepeats) return null
        val at = System.currentTimeMillis() + alarm.repeatMinutes * 60_000L
        AlarmScheduler.scheduleRepeat(this, alarm.id, count + 1, at, wakeCheck = false)
        return at
    }

    private fun snooze() {
        val alarm = current ?: return stopNow()
        stopSound()
        val at = System.currentTimeMillis() + alarm.snoozeMinutes.coerceAtLeast(1) * 60_000L
        // Posponer no cuenta como repetición automática.
        AlarmScheduler.scheduleRepeat(this, alarm.id, repeatCount, at, wakeCheck = false)
        Notifications.showFollowUp(this, alarm, at, snoozed = true)
        RingingState.set(RingState.Waiting(alarm, at, snoozed = true))
        current = null
        stopNow()
    }

    private fun dismiss() {
        val alarm = current
        stopSound()
        if (alarm != null) {
            AlarmScheduler.cancelRepeat(this, alarm.id)
            Notifications.cancelFollowUp(this, alarm.id)
            if (!test && !wakeCheck && alarm.wakeCheckMinutes > 0) {
                val at = System.currentTimeMillis() + alarm.wakeCheckMinutes * 60_000L
                AlarmScheduler.scheduleRepeat(this, alarm.id, 0, at, wakeCheck = true)
                Notifications.showWakeCheck(this, alarm, at)
            }
        }
        current = null
        RingingState.set(RingState.Idle)
        stopNow()
    }

    private fun playSound(alarm: Alarm) {
        val target = (alarm.volume.coerceIn(1, 100)) / 100f
        val candidates = listOfNotNull(
            alarm.ringtoneUri?.let(Uri::parse),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
        )
        var mp: MediaPlayer? = null
        for (uri in candidates) {
            val p = MediaPlayer()
            try {
                p.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                p.setDataSource(this, uri)
                p.isLooping = true
                p.prepare()
                mp = p
                break
            } catch (e: Exception) {
                p.release()
            }
        }
        val playerReady = mp ?: return
        val start = if (alarm.gradual) 0.05f.coerceAtMost(target) else target
        playerReady.setVolume(start, start)
        playerReady.start()
        player = playerReady
        if (alarm.gradual) {
            volumeJob?.cancel()
            volumeJob = scope.launch {
                val steps = alarm.gradualSeconds.coerceAtLeast(1) * 4
                for (i in 1..steps) {
                    delay(250)
                    val v = start + (target - start) * i / steps
                    player?.setVolume(v, v)
                }
            }
        }
    }

    private fun startVibration() {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
        vibrator = v
    }

    private fun raiseStreamVolume() {
        val am = getSystemService(AudioManager::class.java)
        if (savedStreamVolume == null) savedStreamVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        }
    }

    private fun restoreStreamVolume() {
        val saved = savedStreamVolume ?: return
        runCatching { getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_ALARM, saved, 0) }
        savedStreamVolume = null
    }

    private fun acquireWakeLock(minutes: Int) {
        wakeLock?.let { if (it.isHeld) it.release() }
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alarma:sonando").apply {
            acquire((minutes.coerceAtLeast(1) + 1) * 60_000L)
        }
    }

    private fun stopSound() {
        timeoutJob?.cancel()
        volumeJob?.cancel()
        player?.let { p ->
            runCatching { p.stop() }
            p.release()
        }
        player = null
        vibrator?.cancel()
        vibrator = null
        restoreStreamVolume()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun stopNow() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopSound()
        scope.cancel()
        super.onDestroy()
    }
}
