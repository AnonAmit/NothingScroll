package dev.nothingscroll

import android.accessibilityservice.AccessibilityService
import android.content.*
import android.content.res.Configuration
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import dev.nothingscroll.core.*
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@AndroidEntryPoint
class ScrollService : AccessibilityService() {
    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var attempts: Attempts
    private val inspector by lazy { Inspector(this) }
    private val engine = Engine()
    private val overlay by lazy { Overlay(this) }
    private var overlayEvents = false
    private var lastMaskTap = -1000L
    private var failedOverlay: Pair<Int, Hit>? = null
    private var homeSwipe: Job? = null
    private val guard = ActionGuard()
    private val gate = EventGate()
    private val shelf = ShortsShelf()
    private var afterTap: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate +
        CoroutineExceptionHandler { _, _ ->
            reset()
            Connection.warning.value = "Protection interrupted. Check Accessibility settings."
        })
    private var watch: Job? = null
    private var deadline: Job? = null
    private var scan: Job? = null
    private var verify: Job? = null
    private var policy = Policy()
    private val session = InspectionSession()
    private val targets get() = session.targets
    private var foreground = ""
    private var activity = ""
    private var dirty = false
    private var receiverRegistered = false
    private val clock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) reset() else configure(policy)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(this, clock, IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_OFF)
            }, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
        session.connect()
        Connection.connected.value = true
        watch?.cancel()
        watch = scope.launch {
            settings.policy.catch {
                configure(Policy())
                Connection.warning.value = "Settings unavailable. Protection stopped."
            }.collect(::configure)
        }
    }

    private fun configure(value: Policy) {
        reset()
        policy = value
        val now = ZonedDateTime.now()
        session.apply(value, now)
        serviceInfo = serviceInfo.apply {
            packageNames = targets.ifEmpty { setOf(packageName) }.toTypedArray()
        }
        deadline?.cancel()
        deadline = scope.launch {
            delay(value.nextChange(now))
            configure(policy)
        }
        requestScan()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || targets.isEmpty()) return
        val pkg = event.packageName?.toString().orEmpty()
        // While a mask is present, listen for window departure as well. Never inspect
        // content events from other packages, including our own overlay.
        if (pkg !in targets) {
            if (!overlayEvents || pkg == packageName) return
            when (event.eventType) {
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                    reset()
                    guard.leaveApp()
                }
                AccessibilityEvent.TYPE_WINDOWS_CHANGED -> requestScan()
                else -> return
            }
            return
        }
        if (pkg != foreground) {
            reset()
            foreground = pkg
        }
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (overlayEvents && activity != event.className?.toString()) clearOverlay()
            activity = event.className?.toString().orEmpty()
        }
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            if (pkg != YouTube.pkg && pkg != Instagram.pkg && pkg != Facebook.pkg) return
            if (pkg == YouTube.pkg) {
                val box = if (shelf.watching(event.windowId)) inspector.youtubeTap(event) else null
                shelf.tap(event.windowId, box, SystemClock.elapsedRealtime())
            }
            // A click can precede the player tree, with no later content event.
            afterTap?.cancel()
            afterTap = scope.launch {
                delay(650)
                requestScan()
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            shelf.forgetBounds()
            // Never leave covers at the old positions as Home moves.
            if (overlay.coversShelf) clearOverlay()
        }
        val key = (event.windowId.toLong() shl 32) xor event.eventType.toLong() xor
            (event.contentChangeTypes.toLong() shl 16)
        if (gate.accept(key, SystemClock.elapsedRealtime())) requestScan()
    }

    // One traversal at a time. At most one trailing scan even during continuous scroll.
    private fun requestScan() {
        if (targets.isEmpty()) return
        if (scan?.isActive == true) { dirty = true; return }
        scan = scope.launch {
            do {
                dirty = false
                delay(120)
                if (!policy.active(ZonedDateTime.now())) { configure(policy); return@launch }
                val snapshot = read()
                if (snapshot != null) evaluate(snapshot) else {
                    shelf.forgetBounds()
                    clearOverlay()
                }
            } while (dirty)
        }
    }

    private suspend fun read(): Screen? {
        val allowed = targets
        val current = activity
        val snapshot = withContext(Dispatchers.Default) { inspector.read(allowed, current) } ?: return null
        return if (snapshot.pkg == YouTube.pkg && shelf.recentlyTapped(SystemClock.elapsedRealtime())) {
            snapshot.copy(fromShortsShelf = true)
        } else snapshot
    }

    private fun evaluate(screen: Screen) {
        foreground = screen.pkg
        val detected = engine.inspect(screen, policy)
        if (screen.pkg == YouTube.pkg) {
            when (detected?.action) {
                null -> shelf.observe(screen)
                Mode.HIDE -> shelf.observe(screen, detected.cards)
                else -> shelf.forgetBounds()
            }
        }
        if (detected == null) {
            clearOverlay()
            guard.ordinaryScreen(SystemClock.elapsedRealtime())
            failedOverlay = null
            return
        }
        if (!current(screen)) { clearOverlay(); return }
        val hit = if (detected.action == Mode.EXIT) {
            when (guard.exitStep(screen.pkg, SystemClock.elapsedRealtime(), verify?.isActive == true)) {
                ActionGuard.ExitStep.WAIT -> return
                ActionGuard.ExitStep.BACK -> {
                    clearOverlay()
                    if (back(screen.pkg, count = true)) return
                    if (!current(screen)) return
                }
                ActionGuard.ExitStep.SHIELD -> Unit
            }
            detected.copy(action = Mode.SHIELD)
        } else detected
        if (failedOverlay == (screen.windowId to hit)) return
        if (hit.action == Mode.HIDE) guard.ordinaryScreen(SystemClock.elapsedRealtime())
        if (!overlayEvents) {
            overlayEvents = true
            serviceInfo = serviceInfo.apply { packageNames = null }
        }
        // Click handlers must never retain screen labels or the node list.
        val target = screen.copy(nodes = emptyList(), activity = "")
        overlay.show(target, hit, policy,
            onBack = {
                clearOverlay()
                if (current(target)) back(target.pkg, count = false)
            },
            pause = {
                if (current(target)) scope.launch {
                    settings.update { if (it.strict) it else it.paused(System.currentTimeMillis()) }
                }
            },
            onTap = {
                val now = SystemClock.elapsedRealtime()
                if (now - lastMaskTap > 900 && current(target)) {
                    record(target.pkg)
                    lastMaskTap = now
                }
            },
            onHomeScroll = { forward ->
                if (homeSwipe?.isActive != true && current(target)) {
                    homeSwipe = scope.launch {
                        val live = read() ?: return@launch
                        if (live.pkg != YouTube.pkg || live.windowId != target.windowId ||
                            !current(live) || engine.inspect(live, policy) != hit) return@launch
                        if (inspector.scrollHome(live, hit.cards, forward)) {
                            shelf.forgetBounds()
                            clearOverlay()
                        } else {
                            Connection.warning.value = "Home scrolling unavailable. Swipe outside the Shorts cards."
                        }
                        requestScan()
                    }
                }
            },
            attached = {
                if (hit.action == Mode.SHIELD && guard.claim(target.pkg, SystemClock.elapsedRealtime())) {
                    record(target.pkg)
                }
            },
            failed = {
                failedOverlay = target.windowId to hit
                clearOverlay()
                Connection.warning.value = "Overlay unavailable. Controls left unchanged."
            })
    }

    private fun clearOverlay() {
        overlay.remove()
        if (overlayEvents) {
            overlayEvents = false
            serviceInfo?.let {
                it.packageNames = targets.ifEmpty { setOf(packageName) }.toTypedArray()
                serviceInfo = it
            }
        }
    }

    private fun back(pkg: String, count: Boolean): Boolean {
        if (!performGlobalAction(GLOBAL_ACTION_BACK)) {
            Connection.warning.value = "Android declined Back. Navigate manually."
            return false
        }
        verify?.cancel()
        verify = scope.launch {
            delay(500)
            val after = read()
            if (after != null && after.pkg == pkg &&
                engine.inspect(after, policy)?.action.let { it == null || it == Mode.HIDE }) {
                shelf.reset()
                guard.ordinaryScreen(SystemClock.elapsedRealtime())
                if (count) record(pkg)
                delay(700)
            } else if (after?.pkg == pkg) {
                Connection.warning.value = "Exit unconfirmed. No repeat Back will be sent."
            }
            // Reinspect current bounds. A persistent viewer gets a shield, never a second Back.
            requestScan()
        }
        return true
    }

    @Suppress("DEPRECATION")
    private fun current(screen: Screen): Boolean {
        if (!policy.active(ZonedDateTime.now()) || screen.pkg !in targets) return false
        val root = rootInActiveWindow ?: return false
        return try {
            root.windowId == screen.windowId && root.packageName?.toString() == screen.pkg
        } finally { if (android.os.Build.VERSION.SDK_INT < 33) root.recycle() }
    }

    private fun record(pkg: String) {
        scope.launch {
            try {
                attempts.record(pkg)
                Connection.warning.value = null
            } catch (e: android.database.SQLException) {
                Connection.warning.value = "Could not save this count."
            }
        }
    }

    private fun reset() {
        clearOverlay()
        failedOverlay = null
        homeSwipe?.cancel()
        afterTap?.cancel()
        shelf.reset()
        scan?.cancel()
        verify?.cancel()
        dirty = false
        foreground = ""
        activity = ""
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        reset()
        requestScan()
    }
    override fun onInterrupt() {
        reset()
        Connection.warning.value = "Service interrupted. Waiting for the next eligible screen."
    }
    private fun disconnect() {
        reset()
        deadline?.cancel()
        watch?.cancel()
        session.disconnect()
        if (receiverRegistered) unregisterReceiver(clock)
        receiverRegistered = false
        Connection.connected.value = false
    }
    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }
    override fun onDestroy() {
        disconnect()
        scope.cancel()
        super.onDestroy()
    }
}
