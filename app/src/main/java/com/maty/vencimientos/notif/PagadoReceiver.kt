package com.maty.vencimientos.notif

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.maty.vencimientos.VencimientosApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Botón "Ya lo pagué" de la notificación. */
class PagadoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Avisos.EXTRA_ID, -1L)
        if (id < 0) return
        val pendiente = goAsync()
        val app = context.applicationContext as VencimientosApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.db.dao().buscar(id)?.let { v -> if (!v.pagado) app.db.marcarPagado(v) }
                Avisos.cancelar(context, id)
            } finally {
                pendiente.finish()
            }
        }
    }
}
