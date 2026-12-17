package dev.nothingscroll

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.view.*
import android.view.WindowManager.LayoutParams
import android.widget.*
import dev.nothingscroll.core.*

/** One window per exact target. The space between cards stays with the app. */
class Overlay(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private val views = mutableListOf<View>()
    private data class Key(val pkg: String, val id: Int, val frame: Box, val hit: Hit)
    private var key: Key? = null
    val coversShelf get() = key?.hit?.cards?.isNotEmpty() == true

    fun remove() {
        key = null
        for (old in views.toList()) {
            views.remove(old)
            old.visibility = View.GONE
            runCatching { windows.removeViewImmediate(old) }
        }
    }

    fun show(screen: Screen, hit: Hit, policy: Policy, onBack: () -> Unit, pause: () -> Unit,
             onTap: () -> Unit, onHomeScroll: (Boolean) -> Unit, attached: () -> Unit, failed: () -> Unit) {
        val next = Key(screen.pkg, screen.windowId, screen.frame, hit)
        if (key == next) return
        remove()
        val surfaces = when (hit.action) {
            Mode.HIDE -> buildList<Pair<Box, View>> {
                hit.mask?.let { box ->
                    add(box to View(service).apply {
                        setBackgroundColor(Color.BLACK)
                        contentDescription = "Short video tab hidden"
                        setOnClickListener { onTap() }
                    })
                }
                for (box in hit.cards) add(box to ShelfCover(service, onTap, onHomeScroll))
            }
            Mode.ONE -> listOf(screen.frame to ClipLock(service, onBack, onTap))
            Mode.SHIELD -> listOf(screen.frame to shield(screen.pkg, hit.reason, policy, onBack, pause))
            Mode.EXIT -> return
        }
        if (surfaces.isEmpty() || surfaces.any { (b, _) ->
                b.width <= 0 || b.height <= 0 || !screen.frame.contains(b)
            }) return
        key = next
        for ((box, content) in surfaces) {
            if (key !== next) break
            attach(box, content, attached) {
                if (key === next) {
                    remove()
                    failed()
                }
            }
        }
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
        views += content
        content.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (v !in views) return@addOnLayoutChangeListener
            val actual = IntArray(2)
            v.getLocationOnScreen(actual)
            if (v.width != box.width || v.height != box.height || actual[0] != box.x || actual[1] != box.y) {
                v.post { if (v in views) failed() }
            } else if (params.alpha == 0f) {
                params.alpha = 1f
                params.flags = params.flags and LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                runCatching { windows.updateViewLayout(v, params) }.onSuccess { attached() }
                    .onFailure { v.post { if (v in views) failed() } }
            }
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
