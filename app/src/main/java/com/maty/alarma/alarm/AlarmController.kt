package com.maty.alarma.alarm

import android.content.Context
import com.maty.alarma.app
import com.maty.alarma.data.Alarm
import com.maty.alarma.widget.Widgets

/** Toda la lógica que cambia alarmas pasa por acá: guarda, programa y refresca los widgets. */
object AlarmController {

    fun nextOf(alarms: List<Alarm>, now: Long = System.currentTimeMillis()): Pair<Alarm, Long>? =
        alarms.filter { it.enabled }
            .mapNotNull { a -> AlarmScheduler.nextTrigger(a, now)?.let { a to it } }
            .minByOrNull { it.second }

    suspend fun save(context: Context, alarm: Alarm): Alarm {
        val id = context.app.db.alarmDao().upsert(alarm)
        val saved = if (alarm.id == 0L) alarm.copy(id = id) else alarm
        AlarmScheduler.schedule(context, saved)
        if (!saved.enabled) {
            AlarmScheduler.cancelRepeat(context, saved.id)
            Notifications.cancelFollowUp(context, saved.id)
        }
        Widgets.updateAll(context)
        return saved
    }

    suspend fun setEnabled(context: Context, alarm: Alarm, enabled: Boolean): Alarm =
        save(context, alarm.copy(enabled = enabled, skipUntil = 0))

    suspend fun delete(context: Context, alarm: Alarm) {
        AlarmScheduler.cancel(context, alarm.id)
        Notifications.cancelFollowUp(context, alarm.id)
        context.app.db.alarmDao().delete(alarm)
        val settings = context.app.settings
        if (settings.current().quickAlarmId == alarm.id) settings.update { it.copy(quickAlarmId = -1) }
        Widgets.updateAll(context)
    }

    /** Saltea la próxima vez que suena. Devuelve cuándo suena después, o null si quedó apagada. */
    suspend fun skipNext(context: Context, alarm: Alarm): Long? {
        if (alarm.days == 0) {
            setEnabled(context, alarm, false)
            return null
        }
        val next = AlarmScheduler.nextTrigger(alarm) ?: return null
        val saved = save(context, alarm.copy(skipUntil = next + 60_000))
        return AlarmScheduler.nextTrigger(saved)
    }

    suspend fun clearSkip(context: Context, alarm: Alarm): Alarm = save(context, alarm.copy(skipUntil = 0))

    /** La alarma sonó: si es de una sola vez se apaga, si repite se programa la siguiente. */
    suspend fun onMainFired(context: Context, alarmId: Long) {
        val dao = context.app.db.alarmDao()
        val alarm = dao.get(alarmId) ?: return
        if (alarm.days == 0) {
            dao.upsert(alarm.copy(enabled = false))
        } else {
            AlarmScheduler.schedule(context, alarm, System.currentTimeMillis() + 30_000)
        }
        Widgets.updateAll(context)
    }

    suspend fun rescheduleAll(context: Context) {
        context.app.db.alarmDao().getAll().forEach { AlarmScheduler.schedule(context, it) }
        Widgets.updateAll(context)
    }

    fun cancelFollowUp(context: Context, alarmId: Long) {
        AlarmScheduler.cancelRepeat(context, alarmId)
        Notifications.cancelFollowUp(context, alarmId)
        val s = RingingState.state.value
        if (s is RingState.Waiting && s.alarm.id == alarmId) RingingState.set(RingState.Idle)
    }

    // ---- Alarma de mañana (la del widget) ----

    suspend fun quickAlarm(context: Context): Alarm? {
        val id = context.app.settings.current().quickAlarmId
        return if (id > 0) context.app.db.alarmDao().get(id) else null
    }

    /** Prende o apaga la alarma de mañana. Devuelve cuándo suena si quedó prendida. */
    suspend fun toggleQuick(context: Context): Long? {
        val settings = context.app.settings
        val s = settings.current()
        val existing = quickAlarm(context)
        if (existing?.enabled == true) {
            setEnabled(context, existing, false)
            return null
        }
        val base = existing ?: s.newAlarm().copy(label = "Alarma de mañana")
        val saved = save(
            context,
            base.copy(hour = s.quickHour, minute = s.quickMinute, days = 0, enabled = true, skipUntil = 0),
        )
        if (saved.id != s.quickAlarmId) settings.update { it.copy(quickAlarmId = saved.id) }
        Widgets.updateAll(context)
        return AlarmScheduler.nextTrigger(saved)
    }

    suspend fun adjustQuick(context: Context, deltaMinutes: Int) {
        val s = context.app.settings.current()
        val total = Math.floorMod(s.quickHour * 60 + s.quickMinute + deltaMinutes, 24 * 60)
        setQuickTime(context, total / 60, total % 60)
    }

    suspend fun setQuickTime(context: Context, hour: Int, minute: Int) {
        context.app.settings.update { it.copy(quickHour = hour, quickMinute = minute) }
        val q = quickAlarm(context)
        if (q != null && q.enabled) {
            save(context, q.copy(hour = hour, minute = minute, skipUntil = 0))
        } else {
            Widgets.updateAll(context)
        }
    }
}
