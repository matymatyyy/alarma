package com.maty.alarma.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maty.alarma.alarm.AlarmController
import com.maty.alarma.alarm.AlarmScheduler
import com.maty.alarma.app
import com.maty.alarma.data.Alarm
import com.maty.alarma.data.AppSettings
import com.maty.alarma.data.title
import com.maty.alarma.util.Fmt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmListScreen(onEdit: (Long) -> Unit, onNew: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    val alarms by remember { app.db.alarmDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val settings by remember { app.settings.flow }.collectAsStateWithLifecycle(AppSettings())
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    val next = remember(alarms, now) { AlarmController.nextOf(alarms, now) }
    val quick = alarms.firstOrNull { it.id == settings.quickAlarmId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Alarmas") },
                actions = {
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "Ajustes") }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNew,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nueva alarma") },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { PermissionsCard() }
            item { NextAlarmHeader(next, now) }
            item {
                QuickAlarmCard(
                    settings = settings,
                    on = quick?.enabled == true,
                    onToggle = {
                        scope.launch {
                            val at = AlarmController.toggleQuick(context)
                            if (at != null) Toast.makeText(context, "Te despierto ${Fmt.whenText(at)}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onAdjust = { delta -> scope.launch { AlarmController.adjustQuick(context, delta) } },
                )
            }
            if (alarms.isEmpty()) {
                item {
                    Text(
                        "Todavía no tenés alarmas. Tocá \"Nueva alarma\" para crear la primera.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(alarms, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    now = now,
                    onClick = { onEdit(alarm.id) },
                    onToggle = { enabled ->
                        scope.launch {
                            val saved = AlarmController.setEnabled(context, alarm, enabled)
                            toastNext(context, saved)
                        }
                    },
                    onSkip = {
                        scope.launch {
                            val after = AlarmController.skipNext(context, alarm)
                            val msg = if (after != null) "Salteada. La siguiente: ${Fmt.whenText(after)}" else "Alarma apagada"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onUnskip = { scope.launch { AlarmController.clearSkip(context, alarm) } },
                    onDuplicate = { scope.launch { AlarmController.save(context, alarm.copy(id = 0, skipUntil = 0)) } },
                    onDelete = { scope.launch { AlarmController.delete(context, alarm) } },
                )
            }
        }
    }
}

@Composable
private fun NextAlarmHeader(next: Pair<Alarm, Long>?, now: Long) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(20.dp)) {
            if (next == null) {
                Text("No hay alarmas activas", style = MaterialTheme.typography.titleLarge)
            } else {
                Text("Próxima alarma", style = MaterialTheme.typography.labelLarge)
                Text(
                    Fmt.whenText(next.second),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text("${Fmt.until(next.second, now)} · ${next.first.title()}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun QuickAlarmCard(settings: AppSettings, on: Boolean, onToggle: () -> Unit, onAdjust: (Int) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Alarma de mañana", style = MaterialTheme.typography.titleMedium)
                Text(
                    "La misma del widget: un toque y listo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onAdjust(-15) }) { Icon(Icons.Default.Remove, contentDescription = "15 minutos antes") }
                    Text(
                        Fmt.time(settings.quickHour, settings.quickMinute),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(onClick = { onAdjust(15) }) { Icon(Icons.Default.Add, contentDescription = "15 minutos después") }
                }
            }
            Switch(checked = on, onCheckedChange = { onToggle() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmCard(
    alarm: Alarm,
    now: Long,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onUnskip: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val next = if (alarm.enabled) AlarmScheduler.nextTrigger(alarm, now) else null
    val skipped = alarm.enabled && alarm.skipUntil > now

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (alarm.enabled) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    Fmt.time(alarm.hour, alarm.minute),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (alarm.enabled) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("${alarm.title()} · ${Fmt.days(alarm.days)}", style = MaterialTheme.typography.bodyMedium)
                if (next != null) {
                    Text(
                        if (skipped) "Próxima salteada · suena ${Fmt.whenText(next)}" else Fmt.until(next, now),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                val extras = buildList {
                    if (alarm.repeatMinutes > 0) add("repite cada ${alarm.repeatMinutes} min")
                    if (alarm.mathChallenge) add("cuentas")
                    if (alarm.wakeCheckMinutes > 0) add("control de despierto")
                }
                if (extras.isNotEmpty()) {
                    Text(
                        extras.joinToString(" · ").replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(checked = alarm.enabled, onCheckedChange = onToggle)
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Más opciones") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (alarm.enabled && !skipped) {
                        DropdownMenuItem(text = { Text("Saltar la próxima") }, onClick = { menu = false; onSkip() })
                    }
                    if (skipped) {
                        DropdownMenuItem(text = { Text("No saltar") }, onClick = { menu = false; onUnskip() })
                    }
                    DropdownMenuItem(text = { Text("Duplicar") }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Eliminar") }, onClick = { menu = false; confirmDelete = true })
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar la alarma?") },
            text = { Text("${Fmt.time(alarm.hour, alarm.minute)} · ${alarm.title()}") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}
