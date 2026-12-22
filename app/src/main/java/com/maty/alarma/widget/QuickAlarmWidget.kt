package com.maty.alarma.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.maty.alarma.alarm.AlarmController
import com.maty.alarma.app
import com.maty.alarma.util.Fmt

/** Widget "Alarma de mañana": tocás la hora y queda activada; − y + la mueven 15 minutos. */
class QuickAlarmWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.app
        val initialSettings = app.settings.current()
        val initialAlarms = app.db.alarmDao().getAll()
        provideContent {
            val settings by remember { app.settings.flow }.collectAsState(initialSettings)
            val alarms by remember { app.db.alarmDao().observeAll() }.collectAsState(initialAlarms)
            val on = alarms.firstOrNull { it.id == settings.quickAlarmId }?.enabled == true
            GlanceTheme { QuickContent(settings.quickHour, settings.quickMinute, on) }
        }
    }
}

@Composable
private fun QuickContent(hour: Int, minute: Int, on: Boolean) {
    val bg = if (on) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.widgetBackground
    val fg = if (on) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSurface
    Column(
        modifier = GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(bg).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (on) "Mañana te despierto" else "Alarma de mañana",
            style = TextStyle(color = fg, fontSize = 13.sp),
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "−",
                modifier = GlanceModifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clickable(actionRunCallback<AdjustQuickAlarmAction>(actionParametersOf(AdjustQuickAlarmAction.Delta to -15))),
                style = TextStyle(color = fg, fontSize = 26.sp, fontWeight = FontWeight.Bold),
            )
            Box(
                modifier = GlanceModifier.padding(horizontal = 4.dp).clickable(actionRunCallback<ToggleQuickAlarmAction>()),
                contentAlignment = Alignment.Center,
            ) {
                Text(Fmt.time(hour, minute), style = TextStyle(color = fg, fontSize = 32.sp, fontWeight = FontWeight.Bold))
            }
            Text(
                "+",
                modifier = GlanceModifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clickable(actionRunCallback<AdjustQuickAlarmAction>(actionParametersOf(AdjustQuickAlarmAction.Delta to 15))),
                style = TextStyle(color = fg, fontSize = 26.sp, fontWeight = FontWeight.Bold),
            )
        }
        Text(
            if (on) "Activada · tocá la hora para apagarla" else "Tocá la hora para activarla",
            style = TextStyle(color = fg, fontSize = 11.sp),
            maxLines = 1,
        )
    }
}

class ToggleQuickAlarmAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val at = AlarmController.toggleQuick(context)
        Widgets.toast(context, if (at != null) "Te despierto ${Fmt.whenText(at)}" else "Alarma de mañana apagada")
    }
}

class AdjustQuickAlarmAction : ActionCallback {
    companion object {
        val Delta = ActionParameters.Key<Int>("delta")
    }

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        AlarmController.adjustQuick(context, parameters[Delta] ?: 15)
    }
}
