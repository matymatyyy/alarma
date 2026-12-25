package com.maty.vencimientos.notif

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.maty.vencimientos.R
import com.maty.vencimientos.VencimientosApp
import com.maty.vencimientos.data.Ajustes
import com.maty.vencimientos.data.Fechas
import com.maty.vencimientos.data.Formato
import com.maty.vencimientos.data.Vencimiento
import com.maty.vencimientos.data.fechaLocal
import com.maty.vencimientos.ui.MainActivity
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object Avisos {
    const val CANAL = "vencimientos"
    private const val TRABAJO = "revisar_vencimientos"
    const val EXTRA_ID = "vencimiento_id"

    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(CANAL, "Vencimientos", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisos antes de que venza algo"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
    }

    /** Revisa una vez por día, cerca de la hora elegida en Ajustes. */
    fun programar(context: Context, reemplazar: Boolean) {
        val hora = Ajustes.horaAviso(context)
        val ahora = LocalDateTime.now()
        var proxima = ahora.toLocalDate().atTime(hora, 0)
        if (!proxima.isAfter(ahora)) proxima = proxima.plusDays(1)
        val demora = Duration.between(ahora, proxima).toMinutes()

        val pedido = PeriodicWorkRequestBuilder<RevisarWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(demora, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            TRABAJO,
            if (reemplazar) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            pedido,
        )
    }

    fun puedeNotificar(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** ¿Toca avisar hoy de este vencimiento? */
    fun tocaAvisar(v: Vencimiento, hoy: Long): Boolean {
        if (v.pagado || v.ultimoAviso == hoy) return false
        val dias = v.fecha - hoy
        if (dias > v.avisoDias) return false
        // Primer aviso al entrar en la ventana; después, el día anterior, el mismo día y cada día si ya venció.
        val primeroDeLaVentana = v.ultimoAviso == null || v.ultimoAviso < v.fecha - v.avisoDias
        return dias <= 1 || primeroDeLaVentana
    }

    fun mostrar(context: Context, v: Vencimiento, hoy: Long) {
        if (!puedeNotificar(context)) return
        val dias = v.fecha - hoy
        val titulo = "${v.nombre}: ${Formato.cuandoVence(dias).replaceFirstChar { it.lowercase() }}"
        val texto = buildString {
            append(Formato.fecha(v.fechaLocal))
            v.monto?.let { append(" · ").append(Formato.plata(it)) }
        }
        val abrir = PendingIntent.getActivity(
            context, v.id.toInt(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val pagado = PendingIntent.getBroadcast(
            context, v.id.toInt(),
            Intent(context, PagadoReceiver::class.java).putExtra(EXTRA_ID, v.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .addAction(0, "Ya lo pagué", pagado)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(v.id.toInt(), notif)
        } catch (_: SecurityException) {
        }
    }

    fun mostrarPrueba(context: Context) {
        if (!puedeNotificar(context)) return
        val notif = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Así te van a llegar los avisos")
            .setContentText("Unos días antes, el día anterior y el mismo día del vencimiento.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(0, notif)
        } catch (_: SecurityException) {
        }
    }

    fun cancelar(context: Context, id: Long) {
        NotificationManagerCompat.from(context).cancel(id.toInt())
    }
}

class RevisarWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val db = (applicationContext as VencimientosApp).db
        val hoy = Fechas.hoy().toEpochDay()
        for (v in db.dao().pendientes()) {
            if (Avisos.tocaAvisar(v, hoy)) {
                Avisos.mostrar(applicationContext, v, hoy)
                db.dao().actualizar(v.copy(ultimoAviso = hoy))
            }
        }
        return Result.success()
    }
}
