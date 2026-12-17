package dev.nothingscroll

import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import dev.nothingscroll.core.*

@Composable
fun Preferences(ui: Ui) {
    val p = ui.policy
    val context = LocalContext.current
    var clear by remember { mutableStateOf(false) }
    Heading("SETTINGS")
    Panel(Modifier.fillMaxWidth()) {
        Text("Default action")
        Choices(Mode.entries.map { it.title }, p.mode.ordinal) { index ->
            ui.update { it.copy(mode = Mode.entries[index]) }
        }
        Caption(when (p.mode) {
            Mode.EXIT -> "Press Back once when a viewer is recognized."
            Mode.HIDE -> "Cover recognized tabs and YouTube Home Shorts. Exit detected viewers, including links."
            Mode.ONE -> "Watch a clip without swiping to the next. A visible lock blocks player taps and swipes. Tap Back to leave. Recognized tabs and Home Shorts stay covered."
            Mode.SHIELD -> "Show a blocking screen with a Return button."
        })
    }
    Section("Temporary bypass")
    Panel(Modifier.fillMaxWidth()) {
        val durations = listOf(1,5,10,15)
        var custom by remember(p.pauseMinutes) { mutableStateOf(p.pauseMinutes.toString()) }
        Choices(durations.map { "$it min" }, durations.indexOf(p.pauseMinutes)) { n ->
            ui.update { it.copy(pauseMinutes = durations[n]) }
        }
        OutlinedTextField(custom, { if (it.length <= 4 && it.all(Char::isDigit)) custom = it },
            label = { Text("Custom minutes (1–1440)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        val duration = custom.toIntOrNull() ?: 0
        if (duration != p.pauseMinutes) {
            TextButton(enabled = duration in 1..1440, onClick = {
                ui.update { it.copy(pauseMinutes = duration) }
            }) { Text("Save duration") }
        }
        Button(onClick = {
            if (ui.paused) ui.update { it.copy(pauseUntil = 0) }
            else ui.update { it.paused(System.currentTimeMillis()) }
        }, enabled = p.enabled) { Text(if (ui.paused) "Resume" else "Pause for ${p.pauseMinutes} min") }
    }
    Schedule(ui)
    Section("Strict mode")
    Panel(Modifier.fillMaxWidth()) {
        Toggle("Delay changes", p.strict, "Applies to pauses, disabling, rules and schedules.") { on ->
            ui.update { it.copy(strict = on) }
        }
        Caption("Cooldown")
        val delays = listOf(5,15,30,60,120,300)
        Choices(delays.map { "${it}s" }, delays.indexOf(p.waitSeconds)) { n ->
            ui.update { it.copy(waitSeconds = delays[n]) }
        }
        val available = BiometricManager.from(context).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        if (available || p.authenticate) {
            Toggle("Require Android confirmation", p.authenticate, "Uses biometrics or your device lock in strict mode.") { on ->
                ui.update { it.copy(authenticate = on) }
            }
        } else Caption("Set up an Android screen lock to enable confirmation.")
        Caption("You can always revoke accessibility access or uninstall in Android Settings.")
    }
    Section("Appearance")
    Panel(Modifier.fillMaxWidth()) {
        Choices(Palette.entries.map { it.name }, p.theme.ordinal) { index ->
            ui.update { it.copy(theme = Palette.entries[index]) }
        }
    }
    Section("Privacy and access")
    Panel(Modifier.fillMaxWidth()) {
        Caption("Only settings and daily counts are saved locally. Screen text is processed in memory. No internet permission or telemetry.")
        TextButton({ context.accessibility() }) { Text("Android Accessibility settings") }
        TextButton({ clear = true }) { Text("Clear statistics") }
    }
    if (clear) AlertDialog({ clear = false }, title = { Text("Delete all counts?") },
        text = { Text("This cannot be undone. Your rules and settings will stay.") },
        confirmButton = { TextButton({ ui.clear(); clear = false }) { Text("Delete") } },
        dismissButton = { TextButton({ clear = false }) { Text("Cancel") } })
    Caption("Scroll Less. Live More.")
}
