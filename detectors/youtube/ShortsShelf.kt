package dev.nothingscroll.core

import kotlin.math.abs

/**
 * A short-lived origin hint, never a reason to block Home. Keep just the bounds
 * of the paired portrait cards immediately below the Shorts section heading.
 */
class ShortsShelf {
    private var window = -1
    private var cards = emptyList<Box>()
    private var tappedUntil = 0L

    fun reset() {
        window = -1
        cards = emptyList()
        tappedUntil = 0L
    }

    fun forgetBounds() {
        cards = emptyList()
    }

    fun watching(id: Int) = window == id && cards.isNotEmpty()

    fun tap(id: Int, box: Box?, now: Long) {
        tappedUntil = if (watching(id) && box != null && cards.any {
            it.contains(box) && box.width >= it.width * .6 && box.height >= it.height * .6
        }) now + 1800 else 0
        forgetBounds()
    }

    fun recentlyTapped(now: Long) = now < tappedUntil

    fun observe(screen: Screen) = with(screen) {
        if (pkg != YouTube.pkg || sensitive) {
            reset()
            return
        }
        window = windowId
        cards = emptyList()
        val title = nodes.singleOrNull { n ->
            n.box.height in 1..(72 * density).toInt() && n.box.cy < frame.y + .74 * frame.height &&
                n.labels().any { it == "shorts" || it == "shorts, heading" }
        } ?: return
        val candidates = nodes.mapNotNull { node ->
            val b = node.box
            b.takeIf { node.clickable && frame.contains(b) && b.y >= title.box.bottom - 4 * density &&
                b.width.toDouble() in frame.width * .36..frame.width * .52 &&
                b.height.toDouble() in b.width * 1.12..b.width * 2.25 }
        }.distinct()
        val found = mutableListOf<Box>()
        var top = title.box.bottom
        for (i in 0..1) {
            val row = candidates.filter { it.y - top in (-4 * density).toInt()..(40 * density).toInt() }
            if (row.size != 2) break
            val (left,right) = row.sortedBy { it.x }
            if (left.right > right.x || right.x - left.right > frame.width * .12 ||
                abs(left.y - right.y) > 12 * density || abs(left.bottom - right.bottom) > 12 * density) break
            found += row
            top = maxOf(left.bottom, right.bottom)
        }
        cards = found
    }
}
