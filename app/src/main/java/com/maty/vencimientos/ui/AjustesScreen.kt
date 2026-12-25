package com.maty.vencimientos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.maty.vencimientos.data.Ajustes
import com.maty.vencimientos.notif.Avisos

private val HORAS = listOf(7, 8, 9, 10, 12, 18, 20, 21)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AjustesScreen(onVolver: () -> Unit) {
    val context = LocalContext.current
    var hora by remember { mutableStateOf(Ajustes.horaAviso(context)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = {
                    IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Hora de los avisos", style = MaterialTheme.typography.titleMedium)
            Text(
                "El celu revisa una vez por día, cerca de esta hora. Android puede atrasarlo un rato para ahorrar batería.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HORAS.forEach { h ->
                    FilterChip(
                        selected = hora == h,
                        onClick = {
                            hora = h
                            Ajustes.guardarHoraAviso(context, h)
                            Avisos.programar(context, reemplazar = true)
                        },
                        label = { Text("%02d:00".format(h)) },
                    )
                }
            }
            OutlinedButton(onClick = { Avisos.mostrarPrueba(context) }) {
                Text("Mandar un aviso de prueba")
            }
        }
    }
}
