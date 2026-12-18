package dev.nothingscroll

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.os.SystemClock
import kotlinx.coroutines.delay
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import dev.nothingscroll.core.*

@Composable
fun Applications(ui: Ui) {
    val p = ui.policy
    var expanded by remember { mutableStateOf<String?>(null) }
    var building by remember { mutableStateOf(false) }
    Heading("APPS")
    Caption("Detectors are experimental. No app versions have been verified yet.")
    if (building) RuleEditor(ui) { building = false }
    else OutlinedButton({ building = true }) { Text("Create custom rule") }
    val packages = (registry.keys + p.rules.map { it.pkg }).sortedByDescending { it in ui.installed }
    packages.forEach { pkg ->
        val profile = p.apps[pkg] ?: Profile()
        val rules = p.rules.filter { it.pkg == pkg }
        val name = registry[pkg]?.name ?: pkg
        Panel(Modifier.fillMaxWidth()) {
            Toggle(name, profile.enabled && !profile.allowlisted,
                when {
                    profile.allowlisted -> "Always allowed"
                    pkg !in registry -> "Custom rules only"
                    pkg !in ui.installed -> "Not installed"
                    else -> "v${ui.installed[pkg]}  ·  Unverified"
                }) { on -> ui.profile(pkg) { it.copy(enabled = on, allowlisted = false) } }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Caption(if (rules.isEmpty()) (profile.mode ?: p.mode).title else "${rules.size} custom rules", Modifier.weight(1f))
                TextButton({ expanded = if (expanded == pkg) null else pkg }) {
                    Text(if (expanded == pkg) "Done" else "Configure")
                }
            }
            if (expanded == pkg) {
                if (pkg in registry) {
                    Choices(listOf("Default") + Mode.entries.map { it.title }, (profile.mode?.ordinal ?: -1) + 1) { i ->
                        ui.profile(pkg) { it.copy(mode = Mode.entries.getOrNull(i - 1)) }
                    }
                    val mode = profile.mode ?: p.mode
                    val supportsCovers = pkg != Chrome.pkg && pkg != TikTok.pkg
                    Caption(when (mode) {
                        Mode.EXIT -> "Leave a recognized short video with Back. Home cards stay visible."
                        Mode.SHIELD -> "Show a blocking screen on a recognized short video. Home cards stay visible."
                        Mode.ONE -> "Play one clip with swipes and taps locked. Use Back to leave. A recognized YouTube Home card triggers Auto exit."
                        Mode.HIDE -> if (supportsCovers) "Cover recognized tabs and cards. Exit detected players, including shared links."
                            else "Uses Auto exit here. No tab is covered."
                    })
                    if (supportsCovers && (mode == Mode.ONE || mode == Mode.HIDE)) {
                        Caption("Swipe on a cover to scroll the list. Some layouts expose only a tab.")
                    }
                    DeviceCheck(pkg, ui.active && pkg in ui.selected)
                }
                Toggle("Allowlist", profile.allowlisted, "Skip this app and its custom rules") { on ->
                    ui.profile(pkg) { it.copy(allowlisted = on) }
                }
                Toggle("High confidence only", profile.highConfidence, "Requires a score of at least 95.") { on ->
                    ui.profile(pkg) { it.copy(highConfidence = on) }
                }
                rules.forEach { rule ->
                    Caption("${rule.id}\n${rule.action.title}  ·  Threshold ${rule.threshold}")
                    TextButton({
                        ui.update { policy ->
                            val remaining = policy.rules - rule
                            val apps = if (pkg !in registry && remaining.none { it.pkg == pkg }) policy.apps - pkg else policy.apps
                            policy.copy(rules = remaining, apps = apps)
                        }
                    }) { Text("Delete rule") }
                }
            }
        }
    }
}

@Composable
private fun RuleEditor(ui: Ui, close: () -> Unit) {
    var pkg by remember { mutableStateOf("") }
    var id by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(true) }
    var viewer by remember { mutableStateOf(true) }
    var mode by remember { mutableStateOf(Mode.SHIELD) }
    var minimum by remember { mutableIntStateOf(85) }
    val rule = Rule(pkg, id, text.trim(), description.trim(), selected, viewer, mode, minimum)
    Panel(Modifier.fillMaxWidth()) {
        Text("Custom rule", fontSize = 20.sp)
        Caption("Use a verified ID and a public control label. Never enter private text. All supplied fields must match one element. Use * only at the start or end.")
        OutlinedTextField(pkg, { pkg = it.trim().take(200) }, label = { Text("Application package") }, singleLine = true)
        OutlinedTextField(id, { id = it.trim().take(300) }, label = { Text("package:id/view_name") }, singleLine = true)
        OutlinedTextField(text, { text = it.take(80) }, label = { Text("Text pattern") }, singleLine = true)
        OutlinedTextField(description, { description = it.take(80) }, label = { Text("Description pattern") }, singleLine = true)
        Toggle("Must be selected", selected) { selected = it }
        Toggle("Require video viewer", viewer) { viewer = it }
        val actions = listOf(Mode.SHIELD, Mode.EXIT)
        Choices(actions.map { it.title }, actions.indexOf(mode)) { mode = actions[it] }
        Caption("Minimum confidence  ·  Rule score ${rule.score()}")
        val values = listOf(85,90,95,100)
        Choices(values.map(Int::toString), values.indexOf(minimum)) { minimum = values[it] }
        val warning = when {
            !eligible(pkg) -> "Enter a valid non-system package."
            !id.startsWith("$pkg:id/") -> "Use a fully qualified ID owned by that package."
            text.isBlank() && description.isBlank() -> "Enter a text or description pattern."
            !selected && !viewer -> "Require selection or viewer evidence."
            rule.score() < minimum -> "Threshold exceeds available evidence."
            !rule.valid() -> "Check the ID and patterns. Include at least two literal characters."
            rule in ui.policy.rules -> "This rule already exists."
            ui.policy.rules.size >= 50 -> "Limit of 50 rules reached."
            else -> null
        }
        if (warning != null) Caption(warning)
        Caption("Custom rules run before built-in detection. Check the app switch and allowlist after saving.")
        Button(enabled = warning == null, onClick = {
            ui.update { p -> p.copy(rules = (p.rules + rule).distinct(),
                apps = if (pkg in p.apps) p.apps else p.apps + (pkg to Profile(enabled = true))) }
            close()
        }) { Text("Save rule") }
        TextButton(close) { Text("Cancel") }
    }
}

@Composable
private fun DeviceCheck(pkg: String, enabled: Boolean) {
    val check by CompatibilityCheck.result.collectAsStateWithLifecycle()
    val current = check?.takeIf { it.pkg == pkg }
    if (current == null) {
        if (enabled) {
            OutlinedButton({ CompatibilityCheck.start(pkg) }) { Text("Check detection for 1 minute") }
            Caption("Open this app and try a short video. Only detection results are kept in memory.")
        }
        return
    }
    var ended by remember(current.until) { mutableStateOf(SystemClock.elapsedRealtime() >= current.until) }
    LaunchedEffect(current.until) {
        delay((current.until - SystemClock.elapsedRealtime()).coerceAtLeast(0))
        ended = true
    }
    Text(if (ended) "Detection check finished" else "Checking ${registry[pkg]?.name.orEmpty()}")
    if (!ended) Caption("Open the selected app, scroll Home, try a short video, then return here.")
    if (current.signals.isEmpty()) Caption(if (ended) "No events received. Check protection and Accessibility."
        else "Waiting for an app event.")
    else current.signals.forEach { Caption("•  ${it.title}") }
    if (ended && CompatibilityCheck.Signal.READ in current.signals &&
        CompatibilityCheck.Signal.VIEWER !in current.signals) Caption("No short video player recognized in this check.")
    TextButton({ CompatibilityCheck.clear() }) { Text(if (ended) "Clear results" else "Stop and clear") }
}
