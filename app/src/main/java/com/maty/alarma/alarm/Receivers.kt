package com.maty.alarma.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Lo dispara AlarmManager a la hora de la alarma (o de una repetición). */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(AlarmService.EXTRA_ALARM_ID, -1L)
        if (id < 0) return
        val isRepeat = intent.action == AlarmScheduler.ACTION_REPEAT
        AlarmService.ring(
            context,
            alarmId = id,
            repeatCount = intent.getIntExtra(AlarmService.EXTRA_REPEAT_COUNT, 0),
            wakeCheck = intent.getBooleanExtra(AlarmService.EXTRA_WAKE_CHECK, false),
            test = false,
        )
        if (!isRepeat) {
            val pending = goAsync()
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    AlarmController.onMainFired(appContext, id)
                } finally {
                    pending.finish()
                }
            }
        }
    }
}

/** Botón "Ya me levanté" de la notificación que avisa que va a volver a sonar. */
class AlarmActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_CANCEL_FOLLOW_UP = "com.maty.alarma.CANCEL_FOLLOW_UP"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_CANCEL_FOLLOW_UP) {
            val id = intent.getLongExtra(AlarmService.EXTRA_ALARM_ID, -1L)
            if (id >= 0) AlarmController.cancelFollowUp(context, id)
        }
    }
}

/** Después de reiniciar, cambiar la hora o actualizar la app, vuelve a programar todo. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmController.rescheduleAll(appContext)
            } finally {
                pending.finish()
            }
        }
    }
}
