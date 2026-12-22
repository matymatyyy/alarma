package com.maty.alarma.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.maty.alarma.data.Alarm
import com.maty.alarma.data.hasDay
import com.maty.alarma.ui.MainActivity
import java.time.Instant
import java.time.ZoneId

object AlarmScheduler {
    const val ACTION_FIRE = "com.maty.alarma.FIRE"
    const val ACTION_REPEAT = "com.maty.alarma.REPEAT"

    /** Próximo momento (epoch ms) en que suena la alarma, o null si no corresponde. */
    fun nextTrigger(alarm: Alarm, fromMillis: Long = System.currentTimeMillis()): Long? {
        val zone = ZoneId.systemDefault()
        val base = maxOf(fromMillis, alarm.skipUntil)
        val baseDt = Instant.ofEpochMilli(base).atZone(zone)
        val startDate = baseDt.toLocalDate()
        for (i in 0..7) {
            val date = startDate.plusDays(i.toLong())
            val candidate = date.atTime(alarm.hour, alarm.minute).atZone(zone)
            if (!candidate.isAfter(baseDt)) continue
            if (alarm.days == 0 || alarm.hasDay(date.dayOfWeek.value - 1)) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    /** Programa la próxima ocurrencia "normal" de la alarma. Devuelve cuándo suena. */
    fun schedule(context: Context, alarm: Alarm, fromMillis: Long = System.currentTimeMillis()): Long? {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(mainIntent(context, alarm.id))
        if (!alarm.enabled) return null
        val at = nextTrigger(alarm, fromMillis) ?: return null
        set(context, at, mainIntent(context, alarm.id))
        return at
    }

    /** Programa una repetición (posponer, "no la apagaste" o control de despierto). */
    fun scheduleRepeat(context: Context, alarmId: Long, repeatCount: Int, atMillis: Long, wakeCheck: Boolean) {
        set(context, atMillis, repeatIntent(context, alarmId, repeatCount, wakeCheck))
    }

    fun cancelRepeat(context: Context, alarmId: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(repeatIntent(context, alarmId, 0, false))
    }

    fun cancel(context: Context, alarmId: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(mainIntent(context, alarmId))
        cancelRepeat(context, alarmId)
    }

    private fun set(context: Context, at: Long, operation: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        try {
            if (canScheduleExact(context)) {
                val show = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), operation)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
        }
    }

    private fun mainIntent(context: Context, alarmId: Long): PendingIntent {
        val i = Intent(context, AlarmReceiver::class.java)
            .setAction(ACTION_FIRE)
            .putExtra(AlarmService.EXTRA_ALARM_ID, alarmId)
        return PendingIntent.getBroadcast(
            context, (alarmId * 2).toInt(), i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun repeatIntent(context: Context, alarmId: Long, repeatCount: Int, wakeCheck: Boolean): PendingIntent {
        val i = Intent(context, AlarmReceiver::class.java)
            .setAction(ACTION_REPEAT)
            .putExtra(AlarmService.EXTRA_ALARM_ID, alarmId)
            .putExtra(AlarmService.EXTRA_REPEAT_COUNT, repeatCount)
            .putExtra(AlarmService.EXTRA_WAKE_CHECK, wakeCheck)
        return PendingIntent.getBroadcast(
            context, (alarmId * 2 + 1).toInt(), i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
