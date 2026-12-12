package dev.nothingscroll.core

import java.time.ZonedDateTime

/** Only the bound service may start inspection. Each configuration replaces the old scope. */
class InspectionSession {
    var targets: Set<String> = emptySet()
        private set
    var connected = false
        private set

    fun connect() { connected = true }
    fun apply(policy: Policy, now: ZonedDateTime) {
        targets = if (connected && policy.active(now)) policy.targets() else emptySet()
    }
    fun disconnect() {
        connected = false
        targets = emptySet()
    }
}
