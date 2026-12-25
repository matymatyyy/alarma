package com.maty.vencimientos.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Light = lightColorScheme(primary = Color(0xFF1B6B43), secondaryContainer = Color(0xFFCFEBD9))
private val Dark = darkColorScheme(primary = Color(0xFF8ED6AC), secondaryContainer = Color(0xFF1F4D34))

/** Colores del semáforo, iguales en tema claro y oscuro. */
object Semaforo {
    val verde = Color(0xFF2E9E5B)
    val amarillo = Color(0xFFE0A100)
    val rojo = Color(0xFFD93A3A)
    val gris = Color(0xFF8A8A8A)

    fun color(dias: Long): Color = when {
        dias <= 3 -> rojo
        dias <= 10 -> amarillo
        else -> verde
    }
}

@Composable
fun VencimientosTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
