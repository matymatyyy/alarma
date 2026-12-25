package com.maty.vencimientos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.maty.vencimientos.data.AppDb
import com.maty.vencimientos.data.Fechas
import com.maty.vencimientos.data.Formato
import com.maty.vencimientos.data.Repeticion
import com.maty.vencimientos.data.Vencimiento
import com.maty.vencimientos.notif.Avisos
import kotlinx.coroutines.launch
import java.time.LocalDate

private val SUGERENCIAS = listOf(
    "Monotributo" to Repeticion.MENSUAL,
    "Seguro de la moto" to Repeticion.MENSUAL,
    "Licencia de conducir" to Repeticion.NINGUNA,
    "Patente" to Repeticion.NINGUNA,
    "Luz" to Repeticion.MENSUAL,
    "Internet" to Repeticion.MENSUAL,
    "Celular" to Repeticion.MENSUAL,
    "Tarjeta de crédito" to Repeticion.MENSUAL,
)

private val OPCIONES_AVISO = listOf(1, 3, 7, 15)
private const val MS_POR_DIA = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditarScreen(db: AppDb, id: Long?, onListo: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var original by remember { mutableStateOf<Vencimiento?>(null) }
    var cargado by rememberSaveable { mutableStateOf(id == null) }

    var nombre by rememberSaveable { mutableStateOf("") }
    var fecha by rememberSaveable { mutableStateOf(Fechas.hoy().plusDays(7).toEpochDay()) }
    var montoTexto by rememberSaveable { mutableStateOf("") }
    var repeticion by rememberSaveable { mutableStateOf(Repeticion.NINGUNA.name) }
    var avisoDias by rememberSaveable { mutableStateOf(3) }
    var nota by rememberSaveable { mutableStateOf("") }
    var pagado by rememberSaveable { mutableStateOf(false) }

    var elegirFecha by remember { mutableStateOf(false) }
    var confirmarBorrar by remember { mutableStateOf(false) }
    var errorNombre by remember { mutableStateOf(false) }
    var errorMonto by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != null) {
            val v = db.dao().buscar(id)
            original = v
            if (v != null && !cargado) {
                nombre = v.nombre
                fecha = v.fecha
                montoTexto = Formato.montoParaEditar(v.monto)
                repeticion = v.repeticion
                avisoDias = v.avisoDias
                nota = v.nota
                pagado = v.pagado
                cargado = true
            }
        }
    }

    fun guardar() {
        errorNombre = nombre.isBlank()
        val monto = Formato.leerMonto(montoTexto)
        errorMonto = montoTexto.isNotBlank() && monto == null
        if (errorNombre || errorMonto) return
        scope.launch {
            val base = original
            val dia = LocalDate.ofEpochDay(fecha).dayOfMonth
            if (base == null) {
                db.dao().insertar(
                    Vencimiento(
                        nombre = nombre.trim(),
                        fecha = fecha,
                        monto = monto,
                        repeticion = repeticion,
                        diaAncla = dia,
                        avisoDias = avisoDias,
                        nota = nota.trim(),
                    )
                )
            } else {
                val cambioFecha = base.fecha != fecha || base.avisoDias != avisoDias
                db.dao().actualizar(
                    base.copy(
                        nombre = nombre.trim(),
                        fecha = fecha,
                        monto = monto,
                        repeticion = repeticion,
                        diaAncla = if (base.fecha != fecha) dia else base.diaAncla,
                        avisoDias = avisoDias,
                        nota = nota.trim(),
                        pagado = pagado,
                        ultimoAviso = if (cambioFecha || base.pagado != pagado) null else base.ultimoAviso,
                    )
                )
            }
            onListo()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id == null) "Nuevo vencimiento" else "Editar") },
                navigationIcon = {
                    IconButton(onClick = onListo) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
                actions = {
                    if (id != null) {
                        IconButton(onClick = { confirmarBorrar = true }) { Icon(Icons.Default.Delete, "Eliminar") }
                    }
                },
            )
        },
    ) { padding ->
        if (!cargado) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (id == null) {
                Text("Ideas rápidas", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SUGERENCIAS.forEach { (texto, rep) ->
                        SuggestionChip(
                            onClick = { nombre = texto; repeticion = rep.name; errorNombre = false },
                            label = { Text(texto) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it; errorNombre = false },
                label = { Text("Qué es") },
                placeholder = { Text("Ej.: Monotributo") },
                isError = errorNombre,
                supportingText = { if (errorNombre) Text("Ponele un nombre") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                Text("Vence el", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { elegirFecha = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CalendarMonth, null)
                    Spacer(Modifier.width(8.dp))
                    Text(Formato.fecha(LocalDate.ofEpochDay(fecha)))
                }
            }

            OutlinedTextField(
                value = montoTexto,
                onValueChange = { montoTexto = it; errorMonto = false },
                label = { Text("Monto (opcional)") },
                prefix = { Text("$ ") },
                isError = errorMonto,
                supportingText = { if (errorMonto) Text("No entiendo ese número") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                Text("Se repite", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Repeticion.entries.forEach { r ->
                        FilterChip(
                            selected = repeticion == r.name,
                            onClick = { repeticion = r.name },
                            label = { Text(r.etiqueta) },
                        )
                    }
                }
                if (repeticion != Repeticion.NINGUNA.name) {
                    Text(
                        "Cuando lo marques como pagado, pasa solo a la próxima fecha.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column {
                Text("Primer aviso", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OPCIONES_AVISO.forEach { d ->
                        FilterChip(
                            selected = avisoDias == d,
                            onClick = { avisoDias = d },
                            label = { Text(if (d == 1) "1 día antes" else "$d días antes") },
                        )
                    }
                }
                Text(
                    "Después te avisa también el día anterior y el mismo día.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = nota,
                onValueChange = { nota = it },
                label = { Text("Nota (opcional)") },
                placeholder = { Text("Ej.: se paga desde la app del banco") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )

            if (id != null && pagado) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Está marcado como pagado.", modifier = Modifier.weight(1f))
                    TextButton(onClick = { pagado = false }) { Text("Volver a pendiente") }
                }
            }

            Button(onClick = ::guardar, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Guardar")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (elegirFecha) {
        val estado = rememberDatePickerState(initialSelectedDateMillis = fecha * MS_POR_DIA)
        DatePickerDialog(
            onDismissRequest = { elegirFecha = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let { fecha = Math.floorDiv(it, MS_POR_DIA) }
                    elegirFecha = false
                }) { Text("Listo") }
            },
            dismissButton = { TextButton(onClick = { elegirFecha = false }) { Text("Cancelar") } },
        ) {
            DatePicker(state = estado)
        }
    }

    if (confirmarBorrar) {
        AlertDialog(
            onDismissRequest = { confirmarBorrar = false },
            title = { Text("¿Eliminar ${nombre.ifBlank { "este vencimiento" }}?") },
            text = { Text("Se borra de la lista. Los pagos que ya registraste quedan en el historial.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarBorrar = false
                    val v = original
                    if (v != null) {
                        scope.launch {
                            db.dao().borrar(v)
                            Avisos.cancelar(context, v.id)
                            onListo()
                        }
                    } else {
                        onListo()
                    }
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text("Cancelar") } },
        )
    }
}
