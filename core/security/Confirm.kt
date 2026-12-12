package dev.nothingscroll

import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.LocalActivity
import androidx.fragment.app.FragmentActivity
import dev.nothingscroll.core.Policy
import kotlinx.coroutines.delay

val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
    BiometricManager.Authenticators.DEVICE_CREDENTIAL

@Composable
fun ConfirmChange(policy: Policy, cancel: () -> Unit, approved: () -> Unit) {
    val activity = LocalActivity.current as? FragmentActivity ?: return
    val deadline = remember { SystemClock.elapsedRealtime() + policy.waitSeconds * 1000L }
    var seconds by remember { mutableIntStateOf(policy.waitSeconds) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(deadline) {
        while (seconds > 0) {
            delay(250)
            seconds = ((deadline - SystemClock.elapsedRealtime() + 999L) / 1000).toInt().coerceAtLeast(0)
        }
    }
    AlertDialog(onDismissRequest = cancel, title = { Text("Strict mode") }, text = {
        Text(error ?: if (seconds > 0) "Wait $seconds seconds to change protection. You can cancel at any time."
        else if (policy.authenticate) "Confirm with your screen lock or biometrics." else "Apply this change?")
    }, confirmButton = {
        TextButton(enabled = seconds == 0, onClick = {
            if (!policy.authenticate) approved()
            else {
                val prompt = BiometricPrompt(activity, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = approved()
                    override fun onAuthenticationError(code: Int, message: CharSequence) {
                        error = message.toString()
                    }
                })
                prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Confirm protection change")
                    .setAllowedAuthenticators(authenticators).build())
            }
        }) { Text("Confirm") }
    }, dismissButton = { TextButton(cancel) { Text("Cancel") } })
}
