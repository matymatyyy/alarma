package com.maty.alarma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maty.alarma.alarm.AlarmController
import com.maty.alarma.app
import com.maty.alarma.data.AppSettings
import com.maty.alarma.data.SettingsStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store: SettingsStore = context.app.settings
    val scope = rememberCoroutineScope()
    val s by remember { store.flow }.collectAsStateWithLifecycle(AppSettings())
    fun update(t: (AppSettings) -> AppSettings) = scope.launch { store.update(t) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SectionTitle("Alarma de mañana (widget)")
            Text(
                "Es la hora que se activa cuando tocás el widget. También la cambiás con − y + en el widget.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OptionStepper("Hora", (0..23).toList(), s.quickHour, { String.format("%02d h", it) }) { h ->
                scope.launch { AlarmController.setQuickTime(context, h, s.quickMinute) }
            }
            OptionStepper("Minutos", (0..55 step 5).toList(), s.quickMinute, { String.format("%02d min", it) }) { m ->
                scope.launch { AlarmController.setQuickTime(context, s.quickHour, m) }
            }

            SectionTitle("Valores para alarmas nuevas")
            OptionStepper("Posponer", listOf(1, 2, 3, 5, 10, 15, 20, 30), s.defaultSnooze, { "$it min" }) { v ->
                update { it.copy(defaultSnooze = v) }
            }
            OptionStepper(
                "Si no la apagás, vuelve a sonar",
                listOf(0, 1, 2, 3, 5, 10, 15, 20, 30),
                s.defaultRepeat,
                { if (it == 0) "No" else "cada $it min" },
            ) { v -> update { it.copy(defaultRepeat = v) } }
            OptionStepper(
                "Máximo de repeticiones",
                listOf(0, 1, 2, 3, 4, 5, 6, 8, 10, 15, 20),
                s.defaultMaxRepeats,
                { if (it == 0) "Sin límite" else "$it veces" },
            ) { v -> update { it.copy(defaultMaxRepeats = v) } }
            OptionStepper("Suena durante", listOf(1, 2, 3, 5, 10, 15), s.defaultRingMinutes, { "$it min" }) { v ->
                update { it.copy(defaultRingMinutes = v) }
            }
            OptionStepper(
                "Control de despierto",
                listOf(0, 3, 5, 10, 15, 20, 30),
                s.defaultWakeCheck,
                { if (it == 0) "No" else "a los $it min" },
            ) { v -> update { it.copy(defaultWakeCheck = v) } }

            SectionTitle("Sonido")
            SwitchRow(
                "Volumen de alarma al máximo mientras suena",
                subtitle = "Sube el volumen de alarmas del teléfono y lo deja como estaba al apagarla",
                checked = s.forceSystemVolume,
            ) { v -> update { it.copy(forceSystemVolume = v) } }

            SectionTitle("Widgets")
            Text(
                "Mantené apretado el inicio, tocá Widgets y buscá \"Alarma\". Hay dos:\n" +
                    "• Alarma de mañana: tocás la hora y queda activada para el día siguiente; con − y + la movés de a 15 minutos.\n" +
                    "• Próxima alarma: muestra cuándo suena la próxima y tiene un botón para saltearla.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}
