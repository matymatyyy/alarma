package com.maty.alarma.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maty.alarma.alarm.AlarmController
import com.maty.alarma.alarm.AlarmService
import com.maty.alarma.app
import com.maty.alarma.data.Alarm
import com.maty.alarma.data.EVERY_DAY
import com.maty.alarma.data.WEEKDAYS
import com.maty.alarma.data.WEEKEND
import com.maty.alarma.util.Fmt
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun EditAlarmScreen(alarmId: Long?, onDone: () -> Unit) {
    val context = LocalContext.current
    var initial by remember { mutableStateOf<Alarm?>(null) }
    LaunchedEffect(alarmId) {
        initial = alarmId?.let { context.app.db.alarmDao().get(it) }
            ?: context.app.settings.current().newAlarm().copy(days = WEEKDAYS)
    }
    val start = initial
    if (start == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    EditContent(start = start, isNew = alarmId == null, onDone = onDone)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditContent(start: Alarm, isNew: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var a by remember { mutableStateOf(start) }
    val time = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
    var confirmDelete by remember { mutableStateOf(false) }

    fun result(): Alarm = a.copy(hour = time.hour, minute = time.minute, enabled = true, skipUntil = 0)

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val uri = r.data?.let { pickedRingtone(it) }
            a = if (uri == null) a.copy(ringtoneUri = null, ringtoneName = null)
            else a.copy(ringtoneUri = uri.toString(), ringtoneName = ringtoneTitle(context, uri))
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            a = a.copy(ringtoneUri = uri.toString(), ringtoneName = displayName(context, uri))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Nueva alarma" else "Editar alarma") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (!isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar")
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val saved = AlarmController.save(context, result())
                                a = saved
                                AlarmService.ring(context, saved.id, repeatCount = 0, wakeCheck = false, test = true)
                                context.startActivity(
                                    Intent(context, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) { Text("Probar") }
                    Button(
                        onClick = {
                            scope.launch {
                                val saved = AlarmController.save(context, result())
                                toastNext(context, saved)
                                onDone()
                            }
                        },
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) { Text("Guardar") }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                TimePicker(state = time)
            }
            OutlinedTextField(
                value = a.label,
                onValueChange = { a = a.copy(label = it) },
                label = { Text("Nombre (ej: Trabajo)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionTitle("Días")
            DaysSelector(a.days) { a = a.copy(days = it) }

            SectionTitle("Sonido")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MusicNote, contentDescription = null)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Tono", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        a.ringtoneName ?: "Predeterminado del teléfono",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Tono de la alarma")
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, a.ringtoneUri?.let(Uri::parse))
                    runCatching { ringtonePicker.launch(intent) }
                }) { Text("Tonos del sistema") }
                OutlinedButton(onClick = { runCatching { filePicker.launch(arrayOf("audio/*")) } }) {
                    Text("Canción del celu")
                }
            }
            Text("Volumen: ${a.volume}%", style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = a.volume.toFloat(),
                onValueChange = { a = a.copy(volume = it.roundToInt()) },
                valueRange = 10f..100f,
            )
            SwitchRow("Subir el volumen de a poco", checked = a.gradual) { a = a.copy(gradual = it) }
            if (a.gradual) {
                OptionStepper(
                    title = "Tarda en llegar al máximo",
                    options = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120),
                    value = a.gradualSeconds,
                    label = { "$it seg" },
                ) { a = a.copy(gradualSeconds = it) }
            }
            SwitchRow("Vibrar", checked = a.vibrate) { a = a.copy(vibrate = it) }
            OptionStepper(
                title = "Suena durante",
                options = listOf(1, 2, 3, 5, 10, 15),
                value = a.ringMinutes,
                label = { "$it min" },
                subtitle = "Si no la tocás en ese tiempo, cuenta como no atendida",
            ) { a = a.copy(ringMinutes = it) }

            SectionTitle("Para no quedarte dormido")
            OptionStepper(
                title = "Posponer",
                options = listOf(1, 2, 3, 5, 10, 15, 20, 30),
                value = a.snoozeMinutes,
                label = { "$it min" },
            ) { a = a.copy(snoozeMinutes = it) }
            OptionStepper(
                title = "Si no la apagás, vuelve a sonar",
                options = listOf(0, 1, 2, 3, 5, 10, 15, 20, 30),
                value = a.repeatMinutes,
                label = { if (it == 0) "No" else "cada $it min" },
            ) { a = a.copy(repeatMinutes = it) }
            if (a.repeatMinutes > 0) {
                OptionStepper(
                    title = "Cuántas veces como máximo",
                    options = listOf(0, 1, 2, 3, 4, 5, 6, 8, 10, 15, 20),
                    value = a.maxRepeats,
                    label = { if (it == 0) "Sin límite" else "$it veces" },
                ) { a = a.copy(maxRepeats = it) }
            }
            SwitchRow(
                "Resolver cuentas para apagarla",
                subtitle = "Te obliga a despertarte un poco antes de cortarla",
                checked = a.mathChallenge,
            ) { a = a.copy(mathChallenge = it) }
            if (a.mathChallenge) {
                OptionStepper(
                    title = "Cantidad de cuentas",
                    options = listOf(1, 2, 3, 4, 5),
                    value = a.mathCount,
                    label = { "$it" },
                ) { a = a.copy(mathCount = it) }
            }
            OptionStepper(
                title = "Control de despierto",
                options = listOf(0, 3, 5, 10, 15, 20, 30),
                value = a.wakeCheckMinutes,
                label = { if (it == 0) "No" else "a los $it min" },
                subtitle = "Después de apagarla vuelve a sonar una vez para confirmar que no te volviste a dormir",
            ) { a = a.copy(wakeCheckMinutes = it) }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar la alarma?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        AlarmController.delete(context, a)
                        onDone()
                    }
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaysSelector(mask: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Fmt.dayLetters.forEachIndexed { i, letter ->
            val on = mask and (1 shl i) != 0
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onChange(mask xor (1 shl i)) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    letter,
                    fontWeight = FontWeight.SemiBold,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = { onChange(WEEKDAYS) }, label = { Text("Lun a vie") })
        AssistChip(onClick = { onChange(WEEKEND) }, label = { Text("Finde") })
        AssistChip(onClick = { onChange(EVERY_DAY) }, label = { Text("Todos") })
        AssistChip(onClick = { onChange(0) }, label = { Text("Una sola vez") })
    }
    Text(Fmt.days(mask), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun pickedRingtone(data: Intent): Uri? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
    } else {
        @Suppress("DEPRECATION")
        data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
    }

private fun ringtoneTitle(context: Context, uri: Uri): String =
    runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull() ?: "Tono elegido"

private fun displayName(context: Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "Canción elegida"
