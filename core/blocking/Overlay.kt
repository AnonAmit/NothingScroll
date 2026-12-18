package dev.nothingscroll

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.*
import android.view.WindowManager.LayoutParams
import android.widget.*
import dev.nothingscroll.core.*

/** One window per exact target. The space between cards stays with the app. */
class Overlay(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private class Surface(val view: View, val params: LayoutParams, var box: Box)
    private val views = mutableListOf<Surface>()
    private data class Key(val pkg: String, val id: Int, val frame: Box, val hit: Hit)
    private var key: Key? = null
    private var onFailure: (() -> Unit)? = null
    val hasCards get() = key?.hit?.cards?.isNotEmpty() == true
    fun belongsTo(pkg: String, window: Int) = key?.let { it.id == window && it.pkg == pkg } == true

    private fun discard(surface: Surface) {
        if (!views.remove(surface)) return
        surface.view.visibility = View.GONE
        runCatching { windows.removeViewImmediate(surface.view) }
    }

    fun remove() {
        key = null
        onFailure = null
        views.toList().forEach(::discard)
    }

    fun show(screen: Screen, hit: Hit, policy: Policy, onBack: () -> Unit, pause: () -> Unit,
             onTap: () -> Unit, onHomeScroll: (Boolean) -> Unit, attached: () -> Unit, failed: () -> Unit) {
        val next = Key(screen.pkg, screen.windowId, screen.frame, hit)
        if (key == next) return
        val previous = key
        val reuse = previous != null && previous.pkg == next.pkg && previous.id == next.id &&
            previous.frame == next.frame && previous.hit.action == Mode.HIDE && hit.action == Mode.HIDE
        if (!reuse) remove()
        val unused = views.toMutableList()
        key = next
        fun aborted() {
            if (key !== next) return
            remove()
            failed()
        }
        onFailure = ::aborted
        fun place(box: Box, existing: Surface? = null, create: () -> View) {
            if (key !== next) return
            if (box.width <= 0 || box.height <= 0 || !screen.frame.contains(box)) return aborted()
            if (existing == null) {
                attach(box, create(), attached, ::aborted)
                return
            }
            unused.remove(existing)
            val view = existing.view
            if (view is ShelfCover) view.scroll = onHomeScroll
            if (box == existing.box) return
            // Move the existing touch window in one WindowManager operation. Never
            // tear down the entire grid or its stationary tab for a scroll frame.
            existing.box = box
            val params = existing.params
            params.x = box.x
            params.y = box.y
            params.width = box.width
            params.height = box.height
            runCatching { windows.updateViewLayout(view, params) }.onFailure { aborted() }
        }
        when (hit.action) {
            Mode.HIDE -> {
                hit.mask?.let { box ->
                    place(box, unused.firstOrNull { it.view !is ShelfCover }) {
                        TabCover(service, onTap)
                    }
                }
                for (box in hit.cards) {
                    val existing = unused.filter { it.view is ShelfCover && it.box.x == box.x }
                        .minByOrNull { kotlin.math.abs(it.box.cy - box.cy) }
                    place(box, existing) {
                        ShelfCover(service, onTap, onHomeScroll).apply {
                            val name = hit.reason.removeSuffix(" navigation")
                            text = service.getString(R.string.cards_hidden, name)
                            contentDescription = service.getString(R.string.cards_swipe, name)
                        }
                    }
                }
            }
            Mode.ONE -> place(screen.frame) { ClipLock(service, onBack, onTap) }
            Mode.SHIELD -> place(screen.frame) { shield(screen.pkg, hit.reason, policy, onBack, pause) }
            Mode.EXIT -> remove()
        }
        unused.forEach(::discard)
    }

    @android.annotation.SuppressLint("RtlHardcoded")
    private fun attach(box: Box, content: View, attached: () -> Unit, failed: () -> Unit) {
        val params = LayoutParams(box.width, box.height, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or
                LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = box.x
            y = box.y
            alpha = 0f
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        val surface = Surface(content, params, box)
        views += surface
        val actual = IntArray(2)
        // A position-only update need not trigger onLayout. Check the physical
        // window on pre-draw for both first attachment and subsequent moves.
        content.viewTreeObserver.addOnPreDrawListener {
            if (surface !in views) return@addOnPreDrawListener true
            val target = surface.box
            content.getLocationOnScreen(actual)
            fun reject() {
                content.post {
                    if (surface in views && surface.box == target) {
                        onFailure?.invoke()
                    }
                }
            }
            if (content.width != target.width || content.height != target.height ||
                actual[0] != target.x || actual[1] != target.y) {
                reject()
            } else if (params.alpha == 0f) {
                params.alpha = 1f
                params.flags = params.flags and LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                runCatching { windows.updateViewLayout(content, params) }.onSuccess { attached() }
                    .onFailure { reject() }
            }
            true
        }
        runCatching { windows.addView(content, params) }.onFailure { failed() }
    }

    private fun shield(pkg: String, reason: String, policy: Policy, back: () -> Unit, pause: () -> Unit): View {
        val pad = (24 * service.resources.displayMetrics.density).toInt()
        val stack = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
        }
        fun label(value: String, size: Float, color: Int) {
            stack.addView(TextView(service).apply {
                text = value
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
                setPadding(0,0,0,pad/2)
                if (size >= 26) typeface = service.resources.getFont(R.font.doto)
            })
        }
        fun button(value: String, click: () -> Unit) {
            stack.addView(Button(service).apply {
                text = value
                isAllCaps = false
                setOnClickListener { click() }
            })
        }
        label("SHORTS BLOCKED.", 30f, Color.WHITE)
        label(registry[pkg]?.name ?: pkg, 20f, Color.WHITE)
        label(reason, 16f, Color.LTGRAY)
        button("Return", back)
        if (!policy.strict) button("Pause for ${policy.pauseMinutes} min", pause)
        else label("Open NothingScroll to request a pause.", 14f, Color.LTGRAY)
        return ScrollView(service).apply {
            setBackgroundColor(Color.BLACK)
            isFillViewport = true
            addView(stack)
        }
    }
}
