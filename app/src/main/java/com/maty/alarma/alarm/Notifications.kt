package com.maty.alarma.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.maty.alarma.R
import com.maty.alarma.data.Alarm
import com.maty.alarma.data.title
import com.maty.alarma.ui.MainActivity
import com.maty.alarma.ui.RingActivity
import com.maty.alarma.util.Fmt

object Notifications {
    const val CH_RING = "alarma_sonando"
    const val CH_INFO = "alarma_avisos"
    const val RING_ID = 1001

    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun followUpId(alarmId: Long): Int = 2000 + alarmId.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val ring = NotificationChannel(CH_RING, "Alarma sonando", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Pantalla completa cuando suena una alarma"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        val info = NotificationChannel(CH_INFO, "Avisos de alarmas", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Posponer, repeticiones y alarmas perdidas"
            setSound(null, null)
        }
        nm.createNotificationChannels(listOf(ring, info))
    }

    private fun ringActivityIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 10,
        Intent(context, RingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
        FLAGS,
    )

    private fun mainIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 13, Intent(context, MainActivity::class.java), FLAGS,
    )

    private fun serviceAction(context: Context, requestCode: Int, action: String): PendingIntent =
        PendingIntent.getForegroundService(
            context, requestCode, Intent(context, AlarmService::class.java).setAction(action), FLAGS,
        )

    fun ringing(context: Context, title: String, text: String, mathLocked: Boolean): Notification {
        val full = ringActivityIntent(context)
        val snooze = serviceAction(context, 11, AlarmService.ACTION_SNOOZE)
        val dismiss = if (mathLocked) full else serviceAction(context, 12, AlarmService.ACTION_DISMISS)
        return NotificationCompat.Builder(context, CH_RING)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .addAction(0, "Posponer", snooze)
            .addAction(0, if (mathLocked) "Resolver para apagar" else "Ya me levanté", dismiss)
            .build()
    }

    private fun cancelFollowUpIntent(context: Context, alarmId: Long): PendingIntent = PendingIntent.getBroadcast(
        context, followUpId(alarmId),
        Intent(context, AlarmActionReceiver::class.java)
            .setAction(AlarmActionReceiver.ACTION_CANCEL_FOLLOW_UP)
            .putExtra(AlarmService.EXTRA_ALARM_ID, alarmId),
        FLAGS,
    )

    /** Aviso de que la alarma va a volver a sonar (pospuesta o porque no la apagaste). */
    fun showFollowUp(context: Context, alarm: Alarm, at: Long, snoozed: Boolean) {
        val title = if (snoozed) "Pospuesta hasta las ${Fmt.timeOf(at)}"
        else "No la apagaste: vuelve a sonar a las ${Fmt.timeOf(at)}"
        val n = NotificationCompat.Builder(context, CH_INFO)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle(title)
            .setContentText(alarm.title())
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(ringActivityIntent(context))
            .addAction(0, "Ya me levanté", cancelFollowUpIntent(context, alarm.id))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(followUpId(alarm.id), n)
    }

    fun showWakeCheck(context: Context, alarm: Alarm, at: Long) {
        val n = NotificationCompat.Builder(context, CH_INFO)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle("Control de despierto a las ${Fmt.timeOf(at)}")
            .setContentText("Va a sonar de nuevo para confirmar que no te dormiste")
            .setOngoing(false)
            .setContentIntent(mainIntent(context))
            .addAction(0, "Cancelar control", cancelFollowUpIntent(context, alarm.id))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(followUpId(alarm.id), n)
    }

    fun showMissed(context: Context, alarm: Alarm) {
        val n = NotificationCompat.Builder(context, CH_INFO)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle("Alarma sin apagar")
            .setContentText("${alarm.title()} sonó y nadie la apagó")
            .setAutoCancel(true)
            .setContentIntent(mainIntent(context))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(followUpId(alarm.id), n)
    }

    fun cancelFollowUp(context: Context, alarmId: Long) {
        context.getSystemService(NotificationManager::class.java).cancel(followUpId(alarmId))
    }
}
