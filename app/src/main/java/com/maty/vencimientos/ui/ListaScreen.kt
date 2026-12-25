package com.maty.vencimientos.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.maty.vencimientos.data.AppDb
import com.maty.vencimientos.data.Fechas
import com.maty.vencimientos.data.Formato
import com.maty.vencimientos.data.Repeticion
import com.maty.vencimientos.data.Vencimiento
import com.maty.vencimientos.data.fechaLocal
import com.maty.vencimientos.data.rep
import com.maty.vencimientos.notif.Avisos
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListaScreen(
    db: AppDb,
    onAgregar: () -> Unit,
    onEditar: (Long) -> Unit,
    onHistorial: () -> Unit,
    onAjustes: () -> Unit,
) {
    val context = LocalContext.current
    val todos by db.dao().todos().collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var verPagados by rememberSaveable { mutableStateOf(false) }

    // El día cambia si la app queda abierta pasada la medianoche
    var hoy by remember { mutableStateOf(Fechas.hoy()) }
    var puedeNotificar by remember { mutableStateOf(Avisos.puedeNotificar(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hoy = Fechas.hoy()
        puedeNotificar = Avisos.puedeNotificar(context)
    }

    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        puedeNotificar = Avisos.puedeNotificar(context)
    }
    LaunchedEffect(Unit) {
        if (!puedeNotificar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun pagar(v: Vencimiento) {
        scope.launch {
            val deshacer = db.marcarPagado(v)
            Avisos.cancelar(context, v.id)
            val mensaje = if (v.rep == Repeticion.NINGUNA) {
                "${v.nombre} marcado como pagado"
            } else {
                val prox = Fechas.siguiente(v.fechaLocal, v.rep, v.diaAncla)
                "${v.nombre} pagado. El próximo vence el ${Formato.fechaCorta(prox)}"
            }
            val r = snackbar.showSnackbar(mensaje, actionLabel = "Deshacer", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) db.deshacer(deshacer)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vencimientos") },
                actions = {
                    IconButton(onClick = onHistorial) { Icon(Icons.Default.History, "Historial de pagos") }
                    IconButton(onClick = onAjustes) { Icon(Icons.Default.Settings, "Ajustes") }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAgregar,
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Agregar") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val lista = todos ?: return@Scaffold
        val pendientes = lista.filter { !it.pagado }
        val pagados = lista.filter { it.pagado }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!puedeNotificar) {
                item {
                    AvisoPermiso {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    }
                }
            }

            if (pendientes.isEmpty()) {
                item { Vacio(hayPagados = pagados.isNotEmpty()) }
            } else {
                item { Resumen(pendientes, hoy.toEpochDay()) }
                items(pendientes, key = { it.id }) { v ->
                    TarjetaVencimiento(
                        v = v,
                        dias = Fechas.diasRestantes(v, hoy),
                        onClick = { onEditar(v.id) },
                        onPagado = { pagar(v) },
                    )
                }
            }

            if (pagados.isNotEmpty()) {
                item {
                    TextButton(onClick = { verPagados = !verPagados }) {
                        Text("Ya pagados (${pagados.size})")
                        Icon(if (verPagados) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                    }
                }
                if (verPagados) {
                    items(pagados, key = { it.id }) { v -> TarjetaPagado(v) { onEditar(v.id) } }
                }
            }
        }
    }
}

@Composable
private fun Resumen(pendientes: List<Vencimiento>, hoy: Long) {
    val vencidos = pendientes.filter { it.fecha < hoy }
    val proximos = pendientes.filter { it.fecha in hoy..(hoy + 30) }
    val total = (vencidos + proximos).mapNotNull { it.monto }.sum()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            val texto = when (proximos.size) {
                0 -> "Nada vence en los próximos 30 días"
                1 -> "1 vencimiento en los próximos 30 días"
                else -> "${proximos.size} vencimientos en los próximos 30 días"
            }
            Text(texto, style = MaterialTheme.typography.titleMedium)
            if (vencidos.isNotEmpty()) {
                Text(
                    if (vencidos.size == 1) "1 ya venció" else "${vencidos.size} ya vencieron",
                    color = Semaforo.rojo,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (total > 0) {
                Text("Para pagar: ${Formato.plata(total)}", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun TarjetaVencimiento(v: Vencimiento, dias: Long, onClick: () -> Unit, onPagado: () -> Unit) {
    val color = Semaforo.color(dias)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(8.dp).fillMaxHeight().background(color))
            Column(Modifier.weight(1f).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp)) {
                Text(v.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Etiqueta(Formato.cuandoVence(dias), color)
                Spacer(Modifier.height(4.dp))
                Text(Formato.fecha(v.fechaLocal), style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    v.monto?.let {
                        Text(Formato.plata(it), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(10.dp))
                    }
                    if (v.rep != Repeticion.NINGUNA) {
                        Icon(Icons.Default.Repeat, null, Modifier.padding(end = 2.dp).width(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (v.rep == Repeticion.MENSUAL) "Mensual" else "Anual",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            FilledTonalButton(
                onClick = onPagado,
                modifier = Modifier.align(Alignment.CenterVertically).padding(end = 12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Icon(Icons.Default.Check, null, Modifier.width(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Pagado")
            }
        }
    }
}

@Composable
private fun Etiqueta(texto: String, color: Color) {
    Box(
        Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(texto, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TarjetaPagado(v: Vencimiento, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Check, null, tint = Semaforo.verde)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(v.nombre, textDecoration = TextDecoration.LineThrough)
                Text(
                    Formato.fecha(v.fechaLocal) + (v.monto?.let { " · " + Formato.plata(it) } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AvisoPermiso(onActivar: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.NotificationsOff, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(12.dp))
            Text(
                "Las notificaciones están apagadas, así que no te va a llegar ningún aviso.",
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            TextButton(onClick = onActivar) { Text("Activar") }
        }
    }
}

@Composable
private fun Vacio(hayPagados: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (hayPagados) "Estás al día" else "Todavía no cargaste nada",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (hayPagados) "No tenés nada pendiente. Tocá Agregar para sumar otro vencimiento."
            else "Tocá Agregar para sumar el monotributo, el seguro de la moto, la licencia o lo que tengas que pagar o renovar.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
