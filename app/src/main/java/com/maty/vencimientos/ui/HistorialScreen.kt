package com.maty.vencimientos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maty.vencimientos.data.AppDb
import com.maty.vencimientos.data.Fechas
import com.maty.vencimientos.data.Formato
import com.maty.vencimientos.data.Pago
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialScreen(db: AppDb, onVolver: () -> Unit) {
    val pagos by db.dao().pagos().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var borrar by remember { mutableStateOf<Pago?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Historial de pagos") },
                navigationIcon = {
                    IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
            )
        },
    ) { padding ->
        val hoy = Fechas.hoy()
        val delMes = pagos.filter { LocalDate.ofEpochDay(it.pagadoEn).let { d -> d.year == hoy.year && d.month == hoy.month } }
        val delAnio = pagos.filter { LocalDate.ofEpochDay(it.pagadoEn).year == hoy.year }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Este mes: ${Formato.plata(delMes.mapNotNull { it.monto }.sum())}", style = MaterialTheme.typography.titleMedium)
                        Text("En ${hoy.year}: ${Formato.plata(delAnio.mapNotNull { it.monto }.sum())}")
                    }
                }
            }
            if (pagos.isEmpty()) {
                item {
                    Text(
                        "Cuando marques algo como pagado, aparece acá.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }
            items(pagos, key = { it.id }) { p ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.nombre, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Vencía el ${Formato.fechaCorta(LocalDate.ofEpochDay(p.fechaVencimiento))} · " +
                                    "pagado el ${Formato.fechaCorta(LocalDate.ofEpochDay(p.pagadoEn))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        p.monto?.let { Text(Formato.plata(it), fontWeight = FontWeight.Medium) }
                        IconButton(onClick = { borrar = p }) { Icon(Icons.Default.Close, "Borrar del historial") }
                    }
                }
            }
        }
    }

    borrar?.let { p ->
        AlertDialog(
            onDismissRequest = { borrar = null },
            title = { Text("¿Borrar este pago del historial?") },
            text = { Text("Solo se borra el registro. El vencimiento queda como está.") },
            confirmButton = {
                TextButton(onClick = {
                    borrar = null
                    scope.launch { db.dao().borrarPago(p.id) }
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { borrar = null }) { Text("Cancelar") } },
        )
    }
}
