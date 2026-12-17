package dev.nothingscroll

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.view.accessibility.AccessibilityWindowInfo
import dev.nothingscroll.core.*

private fun Rect.box() = Box(left, top, right, bottom)

@Suppress("DEPRECATION")
private fun AccessibilityNodeInfo.release() {
    if (Build.VERSION.SDK_INT < 33) recycle()
}

private val verticalActions = setOf(AccessibilityAction.ACTION_SCROLL_UP.id,
    AccessibilityAction.ACTION_SCROLL_DOWN.id, AccessibilityAction.ACTION_PAGE_UP.id,
    AccessibilityAction.ACTION_PAGE_DOWN.id)

private fun AccessibilityNodeInfo.privateField() =
    isPassword || (Build.VERSION.SDK_INT >= 34 && isAccessibilityDataSensitive)

class Inspector(private val service: AccessibilityService) {
    private val lock = service.getSystemService(KeyguardManager::class.java)

    /** Only requested for taps in a window with a recognized YouTube shelf. */
    fun youtubeTap(event: AccessibilityEvent): Box? = runCatching {
        if (lock.isKeyguardLocked || event.isPassword || event.packageName?.toString() != YouTube.pkg) return null
        val source = event.source ?: return null
        try {
            if (source.windowId != event.windowId || source.packageName?.toString() != YouTube.pkg ||
                source.privateField() || source.isEditable || !source.isVisibleToUser) return null
            Rect().also(source::getBoundsInScreen).box()
        } finally { source.release() }
    }.getOrNull()

    @Suppress("DEPRECATION")
    fun read(packages: Set<String>, activity: String): Screen? = runCatching {
        if (packages.isEmpty() || lock.isKeyguardLocked) return null
        if (listOf("password", "login", "signin", "payment", "checkout", "credential", "incognito",
                "directmessage", "messaging", "conversation", "searchactivity", "chatroom")
                .any { activity.contains(it, ignoreCase = true) }) return null
        val rect = Rect()
        val windows = service.windows
        val windowId = try {
            if (windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }) return null
            val app = windows.singleOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION } ?: return null
            if (!app.isActive || !app.isFocused || app.isInPictureInPictureMode) return null
            app.getBoundsInScreen(rect)
            app.id
        } finally {
            if (Build.VERSION.SDK_INT < 33) windows.forEach { it.recycle() }
        }
        val metrics = service.resources.displayMetrics
        val frame = rect.box()
        if (frame.width < metrics.widthPixels * .9 || frame.height < metrics.heightPixels * .8) return null
        val root = service.rootInActiveWindow ?: return null
        try {
            val pkg = root.packageName?.toString() ?: return null
            if (pkg !in packages || root.windowId != windowId) return null
            val nodes = ArrayList<Element>(96)
            val reels = pkg == Instagram.pkg || pkg == Facebook.pkg
            val direct = reels || pkg == YouTube.pkg
            var hasReplyField = false
            var budget = 320
            fun visit(n: AccessibilityNodeInfo, parent: Int, depth: Int): Boolean {
                if (--budget < 0 || depth > 32 || n.childCount > 120) return false
                if (!n.isVisibleToUser) return true
                if (n.privateField() || n.packageName?.toString() != pkg) return false
                n.getBoundsInScreen(rect)
                if (n.isEditable) {
                    if (n.isFocused || n.isAccessibilityFocused) return false
                    // Some full-screen Reels expose a collapsed reply box. Skip its entire
                    // subtree, including value and hint. No custom rules or masks here.
                    if (reels && !hasReplyField && rect.top >= frame.y + frame.height * .79 &&
                        rect.height() in 1..(88 * metrics.density).toInt()) {
                        hasReplyField = true
                        return true
                    }
                    if (pkg != Chrome.pkg || !n.viewIdResourceName.orEmpty().startsWith("$pkg:id/")) return false
                }
                val index = nodes.size
                val role = n.className?.toString().orEmpty()
                val id = n.viewIdResourceName.orEmpty()
                val big = direct && rect.width() >= frame.width * .76 && rect.height() >= frame.height * .65
                val clickable = n.isEnabled && (n.isClickable ||
                    direct && n.actionList.any { it.id == AccessibilityAction.ACTION_CLICK.id })
                val insideButton = direct && nodes.getOrNull(parent)?.let {
                    it.clickable || nodes.getOrNull(it.parent)?.clickable == true
                } == true && rect.width() <= frame.width * .32 &&
                    kotlin.math.abs(rect.centerX() - frame.cx) >= frame.width * .26
                // Never read editable content except the unfocused browser address.
                val readLabel = !n.isEditable && (clickable || insideButton || n.isSelected || n.isHeading ||
                    rect.centerY() < frame.y + frame.height * .18 || id.isNotEmpty() && pkg !in registry)
                val address = pkg == Chrome.pkg && n.isEditable &&
                    rect.centerY() < frame.y + frame.height * .18
                nodes += Element(rect.box(),
                    if (readLabel || address) n.text?.take(160)?.toString().orEmpty() else "",
                    if (readLabel || big) n.contentDescription?.take(120)?.toString().orEmpty() else "",
                    id, clickable, n.isSelected || n.isChecked, n.isScrollable, parent, role, n.isEditable,
                    verticalPaging = big && n.actionList.any { it.id in verticalActions })
                for (i in 0 until n.childCount) {
                    val child = n.getChild(i) ?: return false
                    try { if (!visit(child, index, depth + 1)) return false } finally { child.release() }
                }
                return true
            }
            if (!visit(root, -1, 0)) return null
            Screen(pkg, frame, metrics.density, nodes, windowId = windowId, activity = activity,
                hasReplyField = hasReplyField)
        } finally { root.release() }
    }.getOrNull()
}
