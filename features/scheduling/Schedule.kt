package dev.nothingscroll

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import dev.nothingscroll.core.Period
import java.time.DayOfWeek
import java.util.Locale

private fun time(minute: Int) = String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60)

@Composable
fun Schedule(ui: Ui) {
    val p = ui.policy
    val context = LocalContext.current
    var creating by remember { mutableStateOf(false) }
    Section("Schedule")
    Panel(Modifier.fillMaxWidth()) {
        Text(if (p.scheduled) "During selected hours" else "Always on")
        if (p.periods.isNotEmpty()) {
            Toggle("Use schedule", p.scheduled) { on -> ui.update { it.copy(scheduled = on) } }
        }
        p.periods.forEach { period ->
            Text("${period.name}   ${time(period.start)} – ${time(period.end)}" +
                if (period.end < period.start) " (+1 day)" else "")
            Caption(period.days.sorted().joinToString("  ") { it.name.take(3) })
            TextButton({
                ui.update {
                    val remaining = it.periods - period
                    it.copy(periods = remaining, scheduled = it.scheduled && remaining.isNotEmpty())
                }
            }) { Text("Remove ${period.name}") }
        }
        if (!creating) {
            OutlinedButton({ creating = true }) { Text("Add hours") }
        } else {
            val templates = listOf("Study", "Work", "Sleep", "Custom")
            var preset by remember { mutableIntStateOf(0) }
            var start by remember { mutableIntStateOf(16*60) }
            var end by remember { mutableIntStateOf(19*60) }
            val weekdays = DayOfWeek.entries.take(5).toSet()
            var days by remember { mutableStateOf(weekdays) }
            Choices(templates, preset) {
                preset = it
                start = listOf(16,9,22,8)[it] * 60
                end = listOf(19,17,7,12)[it] * 60
                days = if (it < 2) weekdays else DayOfWeek.entries.toSet()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    TimePickerDialog(context, { _, h, m -> start = h*60 + m }, start/60, start%60, true).show()
                }) { Text("From ${time(start)}") }
                OutlinedButton({
                    TimePickerDialog(context, { _, h, m -> end = h*60 + m }, end/60, end%60, true).show()
                }) { Text("To ${time(end)}") }
            }
            Caption("Starts on these days. Overnight hours continue into the next day.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                DayOfWeek.entries.forEach { day ->
                    FilterChip(day in days, {
                        days = if (day in days) days - day else days + day
                    }, { Text(day.name.take(3)) })
                }
            }
            Button(enabled = start != end && days.isNotEmpty(), onClick = {
                val entry = Period(templates[preset], days, start, end)
                ui.update { it.copy(periods = (it.periods + entry).distinct(), scheduled = true) }
                creating = false
            }) { Text("Save and use schedule") }
            TextButton({ creating = false }) { Text("Cancel") }
        }
    }
}
