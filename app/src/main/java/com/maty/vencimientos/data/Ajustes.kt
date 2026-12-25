package com.maty.vencimientos.data

import android.content.Context

object Ajustes {
    private const val PREFS = "ajustes"
    private const val HORA = "hora_aviso"

    fun horaAviso(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(HORA, 9)

    fun guardarHoraAviso(context: Context, hora: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(HORA, hora).apply()
    }
}
