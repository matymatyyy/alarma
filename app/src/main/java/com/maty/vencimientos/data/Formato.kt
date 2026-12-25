package com.maty.vencimientos.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formato {
    private val locale = Locale("es", "AR")
    private val simbolos = DecimalFormatSymbols(locale).apply {
        decimalSeparator = ','
        groupingSeparator = '.'
    }
    private val conDecimales = DecimalFormat("#,##0.00", simbolos)
    private val sinDecimales = DecimalFormat("#,##0", simbolos)
    private val fechaLarga = DateTimeFormatter.ofPattern("EEE d 'de' MMM yyyy", locale)
    private val fechaCorta = DateTimeFormatter.ofPattern("d MMM", locale)

    fun plata(monto: Double): String =
        "$ " + if (monto % 1.0 == 0.0) sinDecimales.format(monto) else conDecimales.format(monto)

    fun fecha(fecha: LocalDate): String = fechaLarga.format(fecha).replace(".", "")

    fun fechaCorta(fecha: LocalDate): String = fechaCorta.format(fecha).replace(".", "")

    /** "Hoy", "Mañana", "En 5 días", "Venció ayer", "Venció hace 3 días". */
    fun cuandoVence(dias: Long): String = when {
        dias == 0L -> "Vence hoy"
        dias == 1L -> "Vence mañana"
        dias > 1L -> "Vence en $dias días"
        dias == -1L -> "Venció ayer"
        else -> "Venció hace ${-dias} días"
    }

    /** Acepta "12.345,50", "12345.5", "12345,5" o "12345". */
    fun leerMonto(texto: String): Double? {
        val t = texto.trim().replace("$", "").replace(" ", "")
        if (t.isEmpty()) return null
        val normalizado = when {
            t.contains(',') -> t.replace(".", "").replace(',', '.')
            t.count { it == '.' } > 1 -> t.replace(".", "")
            // "12.500" es más probable que sea doce mil quinientos que doce coma cinco
            t.contains('.') && t.substringAfter('.').length == 3 -> t.replace(".", "")
            else -> t
        }
        return normalizado.toDoubleOrNull()
    }

    fun montoParaEditar(monto: Double?): String = when {
        monto == null -> ""
        monto % 1.0 == 0.0 -> monto.toLong().toString()
        else -> conDecimales.format(monto).replace(".", "")
    }
}
