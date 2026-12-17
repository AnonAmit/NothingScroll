package dev.nothingscroll.core

import kotlin.math.abs

private val titles = setOf("shorts", "shorts, heading", "youtube shorts", "शॉर्ट्स", "शॉर्ट्स, शीर्षक")

// Mid-page headings can be plain TextViews. Keep only the matching public label.
fun isShortsTitle(label: CharSequence?): Boolean =
    label != null && label.length in 1..32 && label.toString().trim().lowercase() in titles

/**
 * Find the paired cards directly under a Shorts section title. No panel is inferred
 * from the title alone. The second row may end behind the bottom navigation bar.
 */
fun Screen.shortsCards(): List<Box> {
    if (pkg != YouTube.pkg || sensitive || frame.height <= frame.width || density <= 0) return emptyList()
    val heading = nodes.filter { node ->
        node.box.height in 1..(80 * density).toInt() && node.box.cy < frame.y + .78 * frame.height &&
            (isShortsTitle(node.text) || isShortsTitle(node.description))
    }.map { it.box }.distinct().singleOrNull() ?: return emptyList()

    val nav = navigation(setOf("shorts", "शॉर्ट्स"))
    // Off-screen cards can overlap the bottom bar in the node tree. In that case
    // the tab itself is ambiguous, but its list viewport still bounds the cards.
    val viewportBottom = nodes.asSequence().filter {
        it.scrollable && it.box.contains(heading) && it.box.width >= frame.width * .8 &&
            it.box.height >= frame.height * .55 && it.box.bottom >= frame.y + frame.height * .65
    }.minOfOrNull { it.box.bottom } ?: frame.bottom
    val limit = minOf(frame.bottom, nav?.box?.y ?: frame.bottom, viewportBottom)
    val tolerance = 10 * density
    // Use actual exposed card bounds. Clipping can only reduce a mask.
    val candidates = nodes.asSequence().filter { it.clickable && !it.editable }.map { it.box }.filter {
        it.x >= frame.x && it.right <= frame.right && it.width >= frame.width * .36 &&
            it.width <= frame.width * .515 && it.y >= heading.bottom - tolerance && it.y < limit &&
            it.height <= it.width * 2.35
    }.distinct().toList()

    val result = mutableListOf<Box>()
    var top = heading.bottom
    for (row in 0..1) {
        val gap = if (row == 0) 60 * density else 18 * density
        val pair = candidates.filter { b ->
            val clipped = row == 1 && b.bottom >= limit - tolerance
            b.y >= top - tolerance && b.y <= top + gap &&
                (b.height >= b.width * 1.10 || clipped) && minOf(limit,b.bottom) - b.y >= 24 * density
        }.sortedBy { it.x }
        if (pair.size != 2) break
        val (left, right) = pair
        if (left.right > right.x || right.x - left.right > frame.width * .12 ||
            abs(left.y - right.y) > tolerance || abs(left.width - right.width) > tolerance ||
            abs(minOf(left.bottom,limit) - minOf(right.bottom,limit)) > tolerance) break
        if (row > 0 && (abs(left.x - result[0].x) > tolerance ||
                abs(right.x - result[1].x) > tolerance || minOf(left.y,right.y) < top)) break
        val visible = pair.map { it.copy(bottom = minOf(it.bottom, limit)) }
        // Reject boundaries that cross other controls. Small controls fully inside
        // a Short (e.g. its menu) are part of the card. Never cover the nav bar.
        if (visible.any { card ->
                !frame.contains(card) || nodes.any { node ->
                    val b = node.box
                    node.clickable && b !in pair && b.intersects(card) &&
                        (!card.contains(b) || b.cy >= frame.bottom - frame.height * .10 &&
                            b.width < frame.width * .32 && b.height <= 88 * density)
                }
            }) break
        result += visible
        top = maxOf(left.bottom,right.bottom)
    }
    return result
}

/** A brief origin hint if a tap reaches YouTube before a mask is attached. */
class ShortsShelf {
    private var window = -1
    private var cards = emptyList<Box>()
    private var tappedUntil = 0L

    fun reset() {
        window = -1
        cards = emptyList()
        tappedUntil = 0L
    }

    fun forgetBounds() { cards = emptyList() }

    fun watching(id: Int) = window == id && cards.isNotEmpty()

    fun tap(id: Int, box: Box?, now: Long) {
        tappedUntil = if (watching(id) && box != null && cards.any {
            it.contains(box) && box.width >= it.width * .6 && box.height >= it.height * .6
        }) now + 1800 else 0
        forgetBounds()
    }

    fun recentlyTapped(now: Long) = now < tappedUntil

    fun observe(screen: Screen, regions: List<Box> = screen.shortsCards()) {
        if (screen.pkg != YouTube.pkg || screen.sensitive) {
            reset()
            return
        }
        window = screen.windowId
        cards = regions
    }
}

/** Resolve only the scrollable Home ancestor containing this exact set of cards. */
fun Screen.homeScrollPath(expected: List<Box>): List<Int>? {
    if (expected.isEmpty() || shortsCards() != expected) return null
    val first = expected.first()
    val index = nodes.indexOfFirst { it.clickable && it.box == first }
    if (index < 0) return null
    var ancestor = nodes[index].parent
    while (ancestor >= 0) {
        val item = nodes.getOrNull(ancestor) ?: return null
        if (item.scrollable && item.box.height >= frame.height * .55 &&
            item.box.width >= frame.width * .80 && expected.all { item.box.contains(it) }) {
            val path = mutableListOf<Int>()
            var cursor = ancestor
            while (cursor > 0) {
                val n = nodes[cursor]
                if (n.indexInParent < 0 || n.parent !in 0 until cursor) return null
                path += n.indexInParent
                cursor = n.parent
            }
            return path.reversed()
        }
        if (item.parent >= ancestor) return null
        ancestor = item.parent
    }
    return null
}
