package com.maty.alarma.util

import com.maty.alarma.data.EVERY_DAY
import com.maty.alarma.data.WEEKDAYS
import com.maty.alarma.data.WEEKEND
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    private val es: Locale = Locale.forLanguageTag("es-AR")
    val dayLetters = listOf("L", "M", "X", "J", "V", "S", "D")
    private val dayNames = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

    fun time(hour: Int, minute: Int): String = String.format(Locale.US, "%02d:%02d", hour, minute)

    fun timeOf(millis: Long): String {
        val dt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        return time(dt.hour, dt.minute)
    }

    fun days(mask: Int): String = when (mask) {
        0 -> "Una sola vez"
        WEEKDAYS -> "Lunes a viernes"
        WEEKEND -> "Fines de semana"
        EVERY_DAY -> "Todos los días"
        else -> (0..6).filter { mask and (1 shl it) != 0 }.joinToString(", ") { dayNames[it] }
    }

    /** "hoy 07:00", "mañana 07:00" o "lun 29/12 07:00". */
    fun whenText(millis: Long): String {
        val zone = ZoneId.systemDefault()
        val dt = Instant.ofEpochMilli(millis).atZone(zone)
        val today = LocalDate.now(zone)
        val t = time(dt.hour, dt.minute)
        return when (dt.toLocalDate()) {
            today -> "hoy $t"
            today.plusDays(1) -> "mañana $t"
            else -> dt.format(DateTimeFormatter.ofPattern("EEE d/M", es)).replace(".", "") + " $t"
        }
    }

    /** "Suena en 7 h 20 min". */
    fun until(millis: Long, now: Long = System.currentTimeMillis()): String {
        val totalMin = ((millis - now + 59_999) / 60_000).coerceAtLeast(0)
        val d = totalMin / (60 * 24)
        val h = (totalMin / 60) % 24
        val m = totalMin % 60
        val text = when {
            d > 0 -> "$d d $h h"
            h > 0 -> "$h h $m min"
            else -> "$m min"
        }
        return "Suena en $text"
    }
}
