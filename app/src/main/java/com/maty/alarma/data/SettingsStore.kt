package com.maty.alarma.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "ajustes")

data class AppSettings(
    val quickHour: Int = 7,
    val quickMinute: Int = 0,
    val quickAlarmId: Long = -1,
    val defaultSnooze: Int = 5,
    val defaultRepeat: Int = 5,
    val defaultMaxRepeats: Int = 6,
    val defaultRingMinutes: Int = 2,
    val defaultWakeCheck: Int = 0,
    val forceSystemVolume: Boolean = true,
) {
    fun newAlarm(): Alarm = Alarm(
        snoozeMinutes = defaultSnooze,
        repeatMinutes = defaultRepeat,
        maxRepeats = defaultMaxRepeats,
        ringMinutes = defaultRingMinutes,
        wakeCheckMinutes = defaultWakeCheck,
    )
}

class SettingsStore(private val context: Context) {
    private object K {
        val quickHour = intPreferencesKey("quick_hour")
        val quickMinute = intPreferencesKey("quick_minute")
        val quickAlarmId = longPreferencesKey("quick_alarm_id")
        val snooze = intPreferencesKey("default_snooze")
        val repeat = intPreferencesKey("default_repeat")
        val maxRepeats = intPreferencesKey("default_max_repeats")
        val ringMinutes = intPreferencesKey("default_ring_minutes")
        val wakeCheck = intPreferencesKey("default_wake_check")
        val forceVolume = booleanPreferencesKey("force_system_volume")
    }

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            quickHour = p[K.quickHour] ?: d.quickHour,
            quickMinute = p[K.quickMinute] ?: d.quickMinute,
            quickAlarmId = p[K.quickAlarmId] ?: d.quickAlarmId,
            defaultSnooze = p[K.snooze] ?: d.defaultSnooze,
            defaultRepeat = p[K.repeat] ?: d.defaultRepeat,
            defaultMaxRepeats = p[K.maxRepeats] ?: d.defaultMaxRepeats,
            defaultRingMinutes = p[K.ringMinutes] ?: d.defaultRingMinutes,
            defaultWakeCheck = p[K.wakeCheck] ?: d.defaultWakeCheck,
            forceSystemVolume = p[K.forceVolume] ?: d.forceSystemVolume,
        )
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { read(it) }

    suspend fun current(): AppSettings = flow.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val s = transform(read(p))
            p[K.quickHour] = s.quickHour
            p[K.quickMinute] = s.quickMinute
            p[K.quickAlarmId] = s.quickAlarmId
            p[K.snooze] = s.defaultSnooze
            p[K.repeat] = s.defaultRepeat
            p[K.maxRepeats] = s.defaultMaxRepeats
            p[K.ringMinutes] = s.defaultRingMinutes
            p[K.wakeCheck] = s.defaultWakeCheck
            p[K.forceVolume] = s.forceSystemVolume
        }
    }
}
