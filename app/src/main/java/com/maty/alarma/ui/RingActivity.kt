package com.maty.alarma.ui

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maty.alarma.alarm.AlarmController
import com.maty.alarma.alarm.AlarmService
import com.maty.alarma.alarm.RingState
import com.maty.alarma.alarm.RingingState
import com.maty.alarma.data.title
import com.maty.alarma.util.Fmt
import kotlin.random.Random
import kotlinx.coroutines.delay

/** Pantalla completa tipo llamada entrante. Se ve aunque el celu esté bloqueado. */
class RingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent { AlarmaTheme(darkTheme = true) { RingRoute(onFinish = { finish() }) } }
    }
}

private val Background = Brush.verticalGradient(listOf(Color(0xFF1A1033), Color(0xFF3B1E5E), Color(0xFF0B0B12)))
private val Green = Color(0xFF43A047)

@Composable
private fun RingRoute(onFinish: () -> Unit) {
    val context = LocalContext.current
    val state by RingingState.state.collectAsState()
    var seenActive by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state !is RingState.Idle) {
            seenActive = true
        } else if (seenActive) {
            onFinish()
        } else {
            // Recién abierta: le damos unos segundos al servicio para arrancar.
            delay(6000)
            if (RingingState.state.value is RingState.Idle) onFinish()
        }
    }
    BackHandler(enabled = state is RingState.Ringing) { }

    Box(Modifier.fillMaxSize().background(Background)) {
        when (val s = state) {
            is RingState.Ringing -> RingingScreen(
                s,
                onSnooze = {
                    AlarmService.command(context, AlarmService.ACTION_SNOOZE)
                    onFinish()
                },
                onDismiss = {
                    AlarmService.command(context, AlarmService.ACTION_DISMISS)
                    onFinish()
                },
            )
            is RingState.Waiting -> WaitingScreen(
                s,
                onCancel = {
                    AlarmController.cancelFollowUp(context, s.alarm.id)
                    onFinish()
                },
                onClose = onFinish,
            )
            RingState.Idle -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }
    }
}

@Composable
private fun RingingScreen(s: RingState.Ringing, onSnooze: () -> Unit, onDismiss: () -> Unit) {
    val alarm = s.alarm
    var solving by remember(s) { mutableStateOf(false) }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000)
        }
    }
    val pulse = rememberInfiniteTransition(label = "pulso")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "escala",
    )

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Text(Fmt.timeOf(now), fontSize = 76.sp, fontWeight = FontWeight.Light, color = Color.White)
        Text(
            if (s.wakeCheck) "¿Seguís despierto?" else alarm.title(),
            fontSize = 28.sp,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        val sub = when {
            s.test -> "Prueba"
            s.repeatCount > 0 && alarm.maxRepeats > 0 -> "Repetición ${s.repeatCount} de ${alarm.maxRepeats}"
            s.repeatCount > 0 -> "Repetición ${s.repeatCount}"
            else -> null
        }
        if (sub != null) Text(sub, color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)

        Spacer(Modifier.weight(1f))
        if (solving) {
            MathChallenge(count = alarm.mathCount, onSolved = onDismiss, onCancel = { solving = false })
            Spacer(Modifier.weight(1f))
        } else {
            Icon(
                Icons.Default.Alarm,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(120.dp).scale(scale),
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { if (alarm.mathChallenge) solving = true else onDismiss() },
                modifier = Modifier.fillMaxWidth().height(76.dp),
                shape = RoundedCornerShape(38.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.White),
            ) { Text("Ya me levanté", fontSize = 24.sp, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = onSnooze,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(30.dp),
            ) { Text("Posponer ${alarm.snoozeMinutes} min", fontSize = 18.sp, color = Color.White) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private data class Problem(val text: String, val result: Int)

private fun newProblem(): Problem {
    val a = Random.nextInt(3, 13)
    val b = Random.nextInt(3, 13)
    val c = Random.nextInt(10, 100)
    return Problem("$a × $b + $c", a * b + c)
}

@Composable
private fun MathChallenge(count: Int, onSolved: () -> Unit, onCancel: () -> Unit) {
    var solved by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf(newProblem()) }
    var answer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    fun check() {
        if (answer.toIntOrNull() == problem.result) {
            solved += 1
            if (solved >= count) {
                onSolved()
            } else {
                problem = newProblem()
                answer = ""
            }
        } else {
            error = true
            answer = ""
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Cuenta ${solved + 1} de $count", color = Color.White.copy(alpha = 0.7f))
        Text("${problem.text} = ?", fontSize = 40.sp, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = answer,
            onValueChange = { v ->
                answer = v.filter { it.isDigit() }.take(5)
                error = false
            },
            singleLine = true,
            isError = error,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            textStyle = TextStyle(fontSize = 28.sp, color = Color.White, textAlign = TextAlign.Center),
            modifier = Modifier.width(200.dp),
        )
        if (error) Text("No es, probá de nuevo", color = Color(0xFFFF8A80))
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { check() },
            modifier = Modifier.fillMaxWidth().height(64.dp),
            shape = RoundedCornerShape(32.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.White),
        ) { Text("Verificar", fontSize = 20.sp) }
        TextButton(onClick = onCancel) { Text("Volver", color = Color.White) }
    }
}

@Composable
private fun WaitingScreen(s: RingState.Waiting, onCancel: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Icon(Icons.Default.Snooze, contentDescription = null, tint = Color.White, modifier = Modifier.size(96.dp))
        Spacer(Modifier.height(16.dp))
        Text(
            if (s.snoozed) "Pospuesta" else "No la apagaste",
            fontSize = 28.sp,
            color = Color.White,
        )
        Text(
            "Vuelve a sonar a las ${Fmt.timeOf(s.at)}",
            fontSize = 20.sp,
            color = Color.White.copy(alpha = 0.8f),
        )
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().height(64.dp),
            shape = RoundedCornerShape(32.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color.White),
        ) { Text("Ya me levanté, no repetir", fontSize = 18.sp) }
        TextButton(onClick = onClose) { Text("Cerrar", color = Color.White) }
    }
}
