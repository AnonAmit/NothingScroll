package dev.nothingscroll

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import dev.nothingscroll.core.*

private fun Rect.box() = Box(left, top, right, bottom)

@Suppress("DEPRECATION")
private fun AccessibilityNodeInfo.release() {
    if (Build.VERSION.SDK_INT < 33) recycle()
}

class Inspector(private val service: AccessibilityService) {
    private val lock = service.getSystemService(KeyguardManager::class.java)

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
            var budget = 320
            fun visit(n: AccessibilityNodeInfo, parent: Int, depth: Int): Boolean {
                if (--budget < 0 || depth > 32 || n.childCount > 120) return false
                if (n.isPassword || (Build.VERSION.SDK_INT >= 34 && n.isAccessibilityDataSensitive)) return false
                if (!n.isVisibleToUser) return true
                if (n.isEditable && pkg == "com.android.chrome" &&
                    (!n.viewIdResourceName.orEmpty().startsWith("$pkg:id/") || n.isFocused)) return false
                if (n.isEditable && (n.isFocused || pkg != "com.android.chrome")) return false
                if (n.packageName?.toString() != pkg) return false
                n.getBoundsInScreen(rect)
                val index = nodes.size
                val role = n.className?.toString().orEmpty()
                val id = n.viewIdResourceName.orEmpty()
                // Do not read arbitrary body paragraphs, conversations or text entry buffers.
                val readLabel = !n.isEditable && (n.isClickable || n.isSelected || n.isHeading ||
                    rect.centerY() < frame.y + frame.height * .18 || id.isNotEmpty() && pkg !in registry)
                val address = pkg == "com.android.chrome" && n.isEditable && !n.isFocused &&
                    rect.centerY() < frame.y + frame.height * .18
                nodes += Element(rect.box(),
                    if (readLabel || address) n.text?.take(160)?.toString().orEmpty() else "",
                    if (readLabel) n.contentDescription?.take(120)?.toString().orEmpty() else "",
                    id, n.isClickable && n.isEnabled, n.isSelected || n.isChecked, n.isScrollable,
                    parent, role, n.isEditable)
                for (i in 0 until n.childCount) {
                    val child = n.getChild(i) ?: return false
                    try { if (!visit(child, index, depth + 1)) return false } finally { child.release() }
                }
                return true
            }
            if (!visit(root, -1, 0)) return null
            Screen(pkg, frame, metrics.density, nodes, windowId = windowId, activity = activity)
        } finally { root.release() }
    }.getOrNull()
}
