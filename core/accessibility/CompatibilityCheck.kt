package dev.nothingscroll

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional one-minute device check. Only boolean observations from normal,
 * already-authorized scans. Does not start inspection or store event contents.
 */
object CompatibilityCheck {
    enum class Signal(val title: String) {
        EVENT("App event received"),
        READ("Accessible window read"),
        UNAVAILABLE("Some windows skipped or unavailable"),
        TAB("Navigation tab recognized"),
        CARDS("Feed cards recognized"),
        VIEWER("Short video player recognized"),
        MASK("Cover attached"),
        BACK("Android accepted Back"),
        RETURNED("Ordinary screen detected after Back"),
        LOCK("One clip lock attached"),
        SHIELD("Shield attached"),
        FAILED("Android could not position an overlay")
    }

    data class Result(val pkg: String, val until: Long, val signals: Set<Signal> = emptySet())
    private val active = MutableStateFlow<Result?>(null)
    val result = active.asStateFlow()

    fun start(pkg: String, now: Long = SystemClock.elapsedRealtime()) {
        active.value = Result(pkg, now + 60_000)
    }

    fun observe(pkg: String, signal: Signal, now: Long = SystemClock.elapsedRealtime()) {
        val check = active.value ?: return
        if (check.pkg != pkg || now >= check.until || signal in check.signals) return
        active.value = check.copy(signals = check.signals + signal)
    }

    fun clear() { active.value = null }
}
