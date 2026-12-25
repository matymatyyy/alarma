package com.maty.vencimientos.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.maty.vencimientos.VencimientosApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val db = (application as VencimientosApp).db
        setContent {
            VencimientosTheme {
                App(db)
            }
        }
    }
}

private const val LISTA = "lista"
private const val NUEVO = "nuevo"
private const val HISTORIAL = "historial"
private const val AJUSTES = "ajustes"

@Composable
private fun App(db: com.maty.vencimientos.data.AppDb) {
    // "editar:<id>" para editar uno existente
    var pantalla by rememberSaveable { mutableStateOf(LISTA) }
    val volver = { pantalla = LISTA }
    if (pantalla != LISTA) BackHandler(onBack = volver)

    when {
        pantalla == LISTA -> ListaScreen(
            db = db,
            onAgregar = { pantalla = NUEVO },
            onEditar = { id -> pantalla = "editar:$id" },
            onHistorial = { pantalla = HISTORIAL },
            onAjustes = { pantalla = AJUSTES },
        )
        pantalla == NUEVO -> EditarScreen(db = db, id = null, onListo = volver)
        pantalla.startsWith("editar:") ->
            EditarScreen(db = db, id = pantalla.removePrefix("editar:").toLongOrNull(), onListo = volver)
        pantalla == HISTORIAL -> HistorialScreen(db = db, onVolver = volver)
        pantalla == AJUSTES -> AjustesScreen(onVolver = volver)
    }
}
