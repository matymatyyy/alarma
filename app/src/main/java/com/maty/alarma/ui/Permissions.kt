package com.maty.alarma.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.maty.alarma.alarm.AlarmScheduler

data class PermStatus(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val fullScreen: Boolean,
    val battery: Boolean,
) {
    val allOk get() = notifications && exactAlarms && fullScreen && battery
}

fun readPermissions(context: Context): PermStatus {
    val notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val fullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    val battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    return PermStatus(notifications, AlarmScheduler.canScheduleExact(context), fullScreen, battery)
}

private fun Context.openSettings(action: String) {
    val pkg = Uri.parse("package:$packageName")
    runCatching { startActivity(Intent(action, pkg)) }.onFailure {
        runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)) }
    }
}

private val isXiaomi: Boolean
    get() = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

/** Tarjeta que aparece solo si falta algún permiso para que la alarma no falle. */
@SuppressLint("BatteryLife", "InlinedApi")
@Composable
fun PermissionsCard() {
    val context = LocalContext.current
    var status by remember { mutableStateOf(readPermissions(context)) }
    val prefs = remember { context.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var xiaomiDone by remember { mutableStateOf(prefs.getBoolean("xiaomi_ok", false)) }
    LifecycleResumeEffect(Unit) {
        status = readPermissions(context)
        onPauseOrDispose { }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        status = readPermissions(context)
    }
    val showXiaomi = isXiaomi && !xiaomiDone
    if (status.allOk && !showXiaomi) return

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Para que la alarma no falle",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            if (!status.notifications) {
                PermRow("Notificaciones", "Sin esto no se ve la alarma") {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            if (!status.exactAlarms) {
                PermRow("Alarmas a horario exacto", "Para que suene en el minuto justo") {
                    context.openSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                }
            }
            if (!status.fullScreen) {
                PermRow("Pantalla completa", "Para que aparezca como una llamada con el celu bloqueado") {
                    context.openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                }
            }
            if (!status.battery) {
                PermRow("Sin límite de batería", "Así el sistema no la frena de noche") {
                    context.openSettings(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                }
            }
            if (showXiaomi) {
                Text(
                    "En Xiaomi: en Información de la app activá \"Inicio automático\" y en Ahorro de batería elegí \"Sin restricciones\". También en \"Otros permisos\" activá \"Mostrar en pantalla de bloqueo\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Row {
                    TextButton(onClick = { context.openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }) {
                        Text("Abrir ajustes")
                    }
                    TextButton(onClick = {
                        prefs.edit().putBoolean("xiaomi_ok", true).apply()
                        xiaomiDone = true
                    }) { Text("Ya lo hice") }
                }
            }
        }
    }
}

@Composable
private fun PermRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
        }
        FilledTonalButton(onClick = onClick) { Text("Activar") }
    }
}
