package com.maty.alarma.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maty.alarma.alarm.AlarmScheduler
import com.maty.alarma.data.Alarm
import com.maty.alarma.util.Fmt

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
    )
}

@Composable
fun SwitchRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Fila con − valor + que recorre una lista de opciones. */
@Composable
fun OptionStepper(
    title: String,
    options: List<Int>,
    value: Int,
    label: (Int) -> String,
    subtitle: String? = null,
    onChange: (Int) -> Unit,
) {
    val idx = options.indexOfFirst { it >= value }.let { if (it == -1) options.lastIndex else it }
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = { if (idx > 0) onChange(options[idx - 1]) }, enabled = idx > 0) {
            Icon(Icons.Default.Remove, contentDescription = "Menos")
        }
        Text(
            label(value),
            modifier = Modifier.widthIn(min = 76.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        IconButton(onClick = { if (idx < options.lastIndex) onChange(options[idx + 1]) }, enabled = idx < options.lastIndex) {
            Icon(Icons.Default.Add, contentDescription = "Más")
        }
    }
}

fun toastNext(context: Context, alarm: Alarm) {
    if (!alarm.enabled) return
    val at = AlarmScheduler.nextTrigger(alarm) ?: return
    Toast.makeText(context, "${Fmt.until(at)} (${Fmt.whenText(at)})", Toast.LENGTH_SHORT).show()
}
