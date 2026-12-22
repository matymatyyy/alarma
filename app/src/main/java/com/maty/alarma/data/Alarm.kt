package com.maty.alarma.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Una alarma. [days] es una máscara de bits: bit 0 = lunes ... bit 6 = domingo.
 * Si [days] es 0, la alarma suena una sola vez y después se apaga.
 */
@Entity(tableName = "alarms")
data class Alarm(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int = 7,
    val minute: Int = 0,
    val days: Int = 0,
    val label: String = "",
    val enabled: Boolean = true,
    val ringtoneUri: String? = null,
    val ringtoneName: String? = null,
    val vibrate: Boolean = true,
    val volume: Int = 100,
    val gradual: Boolean = true,
    val gradualSeconds: Int = 30,
    /** Cuántos minutos suena antes de darla por "no atendida". */
    val ringMinutes: Int = 2,
    val snoozeMinutes: Int = 5,
    /** Si no la apagás, vuelve a sonar cada tantos minutos. 0 = no repite. */
    val repeatMinutes: Int = 5,
    /** Máximo de repeticiones automáticas. 0 = sin límite. */
    val maxRepeats: Int = 6,
    val mathChallenge: Boolean = false,
    val mathCount: Int = 2,
    /** Minutos después de apagarla en que vuelve a sonar para confirmar que estás despierto. 0 = no. */
    val wakeCheckMinutes: Int = 0,
    /** Las ocurrencias anteriores a este instante (epoch ms) se saltean. */
    val skipUntil: Long = 0,
)

fun Alarm.hasDay(dayIndex: Int): Boolean = days and (1 shl dayIndex) != 0

fun Alarm.title(): String = label.ifBlank { "Alarma" }

const val WEEKDAYS = 0b0011111
const val WEEKEND = 0b1100000
const val EVERY_DAY = 0b1111111
