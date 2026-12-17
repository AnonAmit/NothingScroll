package dev.nothingscroll

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import dev.nothingscroll.core.*

@Composable
fun Onboarding(ui: Ui) {
    val context = LocalContext.current
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Mark()
                Text("NothingScroll", fontSize = 19.sp)
            }
            Spacer(Modifier.height(14.dp))
            Heading("SCROLL LESS.\nLIVE MORE.", 41)
            Text("Keep the parts you use. Skip the short videos.", fontSize = 18.sp)
            Panel(Modifier.fillMaxWidth()) {
                Text("Accessibility access", fontSize = 19.sp)
                Caption("Android allows this service to read visible controls and text, including private information. It can press Back, cover Shorts cards, scroll Home when you swipe a cover, or lock touches over a clip.")
                Caption("NothingScroll inspects selected apps for short video feeds. It skips password fields and processes the screen in memory. No screen content is saved or sent. Only settings and daily counts per app stay here.")
                Caption("Choose apps under Apps. Switch protection off on Home or revoke access in Android Settings at any time.")
            }
            Text("In Accessibility, find NothingScroll under installed or downloaded apps and enable the service.")
            Button(onClick = {
                ui.update { it.copy(consent = true, apps = it.apps.ifEmpty {
                    ui.installed.keys.filter { it == YouTube.pkg || it == Instagram.pkg }
                        .associateWith { Profile(enabled = true) }
                }) }
                context.accessibility()
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Agree and open Accessibility") }
            Caption("YouTube and Instagram start selected if installed. Compatibility varies by version.")
            TextButton(onClick = { ui.update { it.copy(consent = true, enabled = false) } },
                modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Continue with protection off") }
        }
    }
}
