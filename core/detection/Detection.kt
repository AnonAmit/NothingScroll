package dev.nothingscroll.core

data class Box(val x: Int, val y: Int, val right: Int, val bottom: Int) {
    val width get() = right - x
    val height get() = bottom - y
    val cx get() = x + width / 2
    val cy get() = y + height / 2
    fun contains(b: Box) = b.x >= x && b.y >= y && b.right <= right && b.bottom <= bottom
    fun intersects(b: Box) = x < b.right && right > b.x && y < b.bottom && bottom > b.y
}

data class Element(
    val box: Box, val text: String = "", val description: String = "", val id: String = "",
    val clickable: Boolean = false, val selected: Boolean = false, val scrollable: Boolean = false,
    val parent: Int = -1, val role: String = "", val editable: Boolean = false,
    val verticalPaging: Boolean = false, val indexInParent: Int = -1, val nodeKey: Int? = null
) {
    fun labels() = sequenceOf(description, text).filter { it.isNotBlank() }.map { it.trim().lowercase() }
}

data class Screen(
    val pkg: String, val frame: Box, val density: Float, val nodes: List<Element>,
    val sensitive: Boolean = false, val windowId: Int = 0, val activity: String = "",
    val fromShortsShelf: Boolean = false, val hasReplyField: Boolean = false,
    val verifiedShorts: List<Box>? = null
)

data class Hit(val confidence: Int, val reason: String, val action: Mode, val mask: Box? = null,
               val cards: List<Box> = emptyList())
interface Detector {
    val pkg: String
    val name: String
    fun inspect(screen: Screen, mode: Mode): Hit?
}

val registry: Map<String, Detector> = listOf<Detector>(
    YouTube, Instagram, Facebook, Snapchat, Reddit, TikTok, Chrome, Music
).associateBy { it.pkg }

class Engine {
    fun inspect(screen: Screen, policy: Policy): Hit? {
        if (screen.sensitive || screen.pkg !in policy.targets() || screen.frame.width <= 0 ||
            screen.frame.height <= 0 || screen.nodes.isEmpty() || screen.density <= 0) return null
        val profile = policy.apps.getValue(screen.pkg)
        val threshold = if (profile.highConfidence) 95 else 85
        val mode = profile.mode ?: policy.mode
        // Only a confirmed native viewer can act when a collapsed reply box is visible.
        if (screen.hasReplyField) {
            if (screen.pkg != Instagram.pkg && screen.pkg != Facebook.pkg && screen.pkg != YouTube.pkg &&
                screen.pkg != Snapchat.pkg) return null
            return registry[screen.pkg]?.inspect(screen, mode)
                ?.takeIf { it.confidence >= threshold && it.action != Mode.HIDE }
        }
        val custom = policy.rules.asSequence().filter { it.pkg == screen.pkg }
            .mapNotNull { it.inspect(screen) }.firstOrNull { it.confidence >= threshold }
        return custom ?: registry[screen.pkg]?.inspect(screen, mode)?.takeIf { it.confidence >= threshold }
    }
}
