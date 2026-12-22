package com.maty.alarma.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AlarmaTheme { AppRoot() } }
    }
}

private sealed interface Screen {
    data object List : Screen
    data class Edit(val alarmId: Long?) : Screen
    data object Settings : Screen
}

@Composable
private fun AppRoot() {
    var screen by remember { mutableStateOf<Screen>(Screen.List) }
    BackHandler(enabled = screen != Screen.List) { screen = Screen.List }
    when (val s = screen) {
        Screen.List -> AlarmListScreen(
            onEdit = { screen = Screen.Edit(it) },
            onNew = { screen = Screen.Edit(null) },
            onSettings = { screen = Screen.Settings },
        )
        is Screen.Edit -> EditAlarmScreen(alarmId = s.alarmId, onDone = { screen = Screen.List })
        Screen.Settings -> SettingsScreen(onBack = { screen = Screen.List })
    }
}
