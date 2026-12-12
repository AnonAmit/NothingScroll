package dev.nothingscroll

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import dev.nothingscroll.core.*
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlin.math.*

@Composable
private fun Power(active: Boolean, label: String, tap: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val ink = LocalContentColor.current
    val phase = if (active) rememberInfiniteTransition(label = "Halo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(5400, easing = LinearEasing)), label = "Sweep"
    ) else remember { mutableFloatStateOf(0f) }
    Canvas(Modifier.size(204.dp).clip(CircleShape).semantics { contentDescription = label }
        .clickable(role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); tap() }) {
        val r = size.minDimension / 2
        drawCircle(ink.copy(.055f), r * .70f)
        drawCircle(ink.copy(.15f), r * .69f, style = Stroke(1.dp.toPx()))
        for (ring in 0..3) for (i in 0 until 72) {
            val angle = (i / 72f - .25f) * 2 * PI
            val radius = r * (.77 + ring * .065)
            val glow = if (active) (.5 + .5*cos(angle - phase.value*2*PI)).pow(8).toFloat() else 0f
            val color = if (i == 0 || active && ring == 3) Signal else ink
            drawCircle(color.copy(alpha = if (i == 0) 1f else .14f + ring * .1f + glow * .55f),
                r * .017f, center + Offset((cos(angle)*radius).toFloat(), (sin(angle)*radius).toFloat()))
        }
        val c = if (active) Signal else ink
        drawArc(c, -56f, 292f, false, center - Offset(r*.23f,r*.21f), Size(r*.46f,r*.46f),
            style = Stroke(r*.045f, cap = StrokeCap.Round))
        drawLine(c, center - Offset(0f,r*.28f), center - Offset(0f,r*.03f), r*.045f, StrokeCap.Round)
    }
}

@Composable
fun Dashboard(ui: Ui) {
    val context = LocalContext.current
    val p = ui.policy
    val targets = ui.selected
    val warning by Connection.warning.collectAsState()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Mark()
        Text("NothingScroll", fontSize = 20.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        Switch(p.enabled, { on -> ui.update { it.copy(enabled = on, pauseUntil = 0) } },
            Modifier.semantics { contentDescription = "Master protection" })
    }
    val status = when {
        !ui.connected -> "PERMISSION REQUIRED"
        ui.active -> "PROTECTION ACTIVE"
        else -> "PROTECTION PAUSED"
    }
    val hint = when {
        !ui.connected -> "Tap to open Accessibility"
        !p.enabled -> "Tap to enable protection"
        ui.paused -> "Paused until " + Instant.ofEpochMilli(p.pauseUntil).atZone(ui.now.zone)
            .format(DateTimeFormatter.ofPattern("EEE HH:mm")) + "  ·  Tap to resume"
        targets.isEmpty() -> "Tap to choose apps"
        !ui.active -> "Outside your schedule  ·  Edit hours"
        else -> "${targets.size} selected  /  ${p.mode.title}  /  Tap to pause"
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Power(ui.active, hint) {
            when {
                !ui.connected -> context.accessibility()
                !p.enabled || ui.paused -> ui.update { it.copy(enabled = true, pauseUntil = 0) }
                targets.isEmpty() -> ui.navigate(1)
                !ui.active -> ui.navigate(3)
                else -> ui.update { it.paused(System.currentTimeMillis()) }
            }
        }
        Heading(status, 23)
        Caption(hint)
    }
    warning?.let { Caption(it) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.weight(1f)) { Caption("Today"); Heading(ui.report?.todayCount?.toString() ?: "—", 34) }
        Panel(Modifier.weight(1f)) { Caption("All blocks"); Heading(ui.report?.total?.toString() ?: "—", 34) }
    }
    Caption("${ui.report?.estimatedMinutes ?: "—"} min saved (est.)  ·  ${targets.size} apps configured")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Protection", Modifier.weight(1f), fontSize = 19.sp)
        TextButton({ ui.navigate(1) }) { Text("Manage apps") }
    }
    Panel(Modifier.fillMaxWidth()) {
        val quick = registry.keys.sortedByDescending { it in ui.installed }.take(3)
        for (pkg in quick) {
            val app = registry.getValue(pkg)
            val profile = p.apps[pkg] ?: Profile()
            Toggle(app.name, profile.enabled && !profile.allowlisted,
                if (pkg !in ui.installed) "Not installed" else (profile.mode ?: p.mode).title) { on ->
                ui.profile(pkg) { it.copy(enabled = on, allowlisted = false) }
            }
        }
    }
    Caption("Accessibility ${if (ui.connected) "connected" else "disconnected"}  ·  Default mode: ${p.mode.title}")
}
