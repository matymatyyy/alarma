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
import androidx.glance.action.actionStartActivity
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
import com.maty.alarma.data.Alarm
import com.maty.alarma.data.title
import com.maty.alarma.ui.MainActivity
import com.maty.alarma.util.Fmt

/** Widget "Próxima alarma": cuándo suena la próxima, con botón para saltearla. */
class NextAlarmWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.app
        val initialAlarms = app.db.alarmDao().getAll()
        provideContent {
            val alarms by remember { app.db.alarmDao().observeAll() }.collectAsState(initialAlarms)
            val next = AlarmController.nextOf(alarms)
            GlanceTheme { NextContent(next) }
        }
    }
}

@Composable
private fun NextContent(next: Pair<Alarm, Long>?) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                "Próxima alarma",
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            )
            if (next == null) {
                Text("Sin alarmas activas", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 18.sp))
            } else {
                Text(
                    Fmt.whenText(next.second),
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    next.first.title(),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                    maxLines = 1,
                )
            }
        }
        if (next != null) {
            Box(
                modifier = GlanceModifier
                    .cornerRadius(16.dp)
                    .background(GlanceTheme.colors.secondaryContainer)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clickable(actionRunCallback<SkipNextAction>()),
                contentAlignment = Alignment.Center,
            ) {
                Text("Saltar", style = TextStyle(color = GlanceTheme.colors.onSecondaryContainer, fontSize = 14.sp))
            }
        }
    }
}

class SkipNextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val next = AlarmController.nextOf(context.app.db.alarmDao().getAll()) ?: return
        val after = AlarmController.skipNext(context, next.first)
        val msg = if (after != null) "Salteada. La siguiente: ${Fmt.whenText(after)}"
        else "Salteada la de ${Fmt.whenText(next.second)}"
        Widgets.toast(context, msg)
    }
}
