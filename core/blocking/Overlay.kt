package dev.nothingscroll

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.view.*
import android.view.WindowManager.LayoutParams
import android.widget.*
import dev.nothingscroll.core.*

/** One non-focusable window, never a global SYSTEM_ALERT_WINDOW. */
class Overlay(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var key: Triple<String, Int, Hit>? = null
    val visible get() = view != null

    fun remove() {
        val old = view ?: return
        key = null
        view = null
        old.visibility = View.GONE
        runCatching { windows.removeViewImmediate(old) }
    }

    // Bounds are measured from the physical left edge, including in RTL windows.
    @android.annotation.SuppressLint("RtlHardcoded")
    fun show(screen: Screen, hit: Hit, policy: Policy, onBack: () -> Unit, pause: () -> Unit,
             onTap: () -> Unit, attached: () -> Unit, failed: () -> Unit) {
        val next = Triple(screen.pkg, screen.windowId, hit)
        if (key == next) return
        remove()
        val box = hit.mask ?: screen.frame
        if (box.width <= 0 || box.height <= 0 || !screen.frame.contains(box)) return
        val mask = hit.action == Mode.HIDE
        val content = if (mask) View(service).apply {
            setBackgroundColor(Color.BLACK)
            contentDescription = "Short video tab hidden"
            setOnClickListener { onTap() }
        } else shield(screen.pkg, hit.reason, policy, onBack, pause)
        val params = LayoutParams(box.width, box.height, LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or
                LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = box.x
            y = box.y
            alpha = 0f
            if (Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
        }
        key = next
        view = content
        fun fail() { remove(); failed() }
        runCatching {
            windows.addView(content, params)
            content.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (view !== v) return@addOnLayoutChangeListener
                val actual = IntArray(2)
                v.getLocationOnScreen(actual)
                if (v.width != box.width || v.height != box.height || actual[0] != box.x || actual[1] != box.y) {
                    v.post { if (view === v) fail() }
                } else if (params.alpha == 0f) {
                    params.alpha = 1f
                    params.flags = params.flags and LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                    runCatching { windows.updateViewLayout(v, params) }.onSuccess { attached() }
                        .onFailure { v.post { if (view === v) fail() } }
                }
            }
        }.onFailure { fail() }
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
