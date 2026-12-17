package dev.nothingscroll.core

/** A feed is one episode. Unknown windows and transient missing roots cannot unlock it. */
class ActionGuard {
    private var handled: String? = null
    private var clearSince: Long? = null
    private var lastBack: Long? = null
    enum class ExitStep { BACK, WAIT, SHIELD }

    // While Back is in flight, do not flash a mask. A still-visible viewer
    // after verification (or a rapid reopen) must not be left scrollable.
    fun exitStep(pkg: String, now: Long, verifying: Boolean) = when {
        verifying -> ExitStep.WAIT
        claim(pkg, now) -> ExitStep.BACK
        else -> ExitStep.SHIELD
    }

    fun claim(pkg: String, now: Long): Boolean {
        clearSince = null
        if (handled == pkg || lastBack?.let { now - it < 1800 } == true) return false
        handled = pkg
        lastBack = now
        return true
    }
    fun ordinaryScreen(now: Long) {
        val since = clearSince
        if (since == null) clearSince = now else if (now - since >= 600) handled = null
    }
    fun leaveApp() {
        clearSince = null
        handled = null
    }
}

class EventGate {
    private var previous = -1L
    private var at = -1000L
    fun accept(key: Long, now: Long): Boolean {
        if (previous == key && now - at < 100) return false
        previous = key
        at = now
        return true
    }
}
