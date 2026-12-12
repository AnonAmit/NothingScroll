package dev.nothingscroll

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.*
import dev.nothingscroll.core.*
import java.time.format.DateTimeFormatter

@Composable
fun Analytics(ui: Ui) {
    Heading("ANALYTICS")
    val report = ui.report ?: return
    Panel(Modifier.fillMaxWidth()) {
        Caption("Last 7 days")
        Heading("${report.lastSeven.sumOf { it.second }} BLOCKS")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            val max = report.lastSeven.maxOf { it.second }.coerceAtLeast(1)
            report.lastSeven.forEach { (day, n) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("$n")
                    Box(Modifier.width(14.dp).height((2 + 96 * n.toFloat()/max).dp).clip(CircleShape)
                        .background(if (n == 0L) MaterialTheme.colorScheme.outline else Signal))
                    Caption(day.format(DateTimeFormatter.ofPattern("EEEEE")))
                }
            }
        }
    }
    Panel(Modifier.fillMaxWidth()) {
        Text("${report.month} this month")
        Text("${report.total} all time")
        Text("${report.streak} consecutive days with blocks through today")
        Caption("Estimated time saved  ·  ${report.estimatedMinutes} min")
        Caption("Assumes 2 minutes per block. Time spent in other apps is never measured.")
    }
    Section("Most blocked  /  All time")
    if (report.total == 0L) Caption("No recorded blocks yet.")
    for ((pkg, n) in report.byApp) Panel(Modifier.fillMaxWidth()) {
        Text("${registry[pkg]?.name ?: pkg}   /   $n")
    }
    Section("Daily history")
    report.daily.toSortedMap(reverseOrder()).entries.take(31).forEach { (day, n) -> Text("$day     $n") }
}
