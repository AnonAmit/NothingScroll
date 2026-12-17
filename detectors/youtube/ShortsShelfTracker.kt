package dev.nothingscroll.core

import kotlin.math.abs

/**
 * Home recycles its heading before the last card leaves the screen. Store only
 * geometry and transient node keys for at most two confirmed pairs. Old bounds
 * and scroll deltas are never used as overlay coordinates.
 */
class ShortsShelf {
    private data class Card(val box: Box, val key: Int?)
    private var window = -1
    private var frame: Box? = null
    private var cards = emptyList<Card>()
    private var rowHeight = 0
    private var missingFrame = false
    private var delta = 0
    private var movingUntil = 0L
    private var tappedUntil = 0L

    fun reset() {
        window = -1
        frame = null
        forgetBounds()
        returned()
    }

    fun returned() {
        movingUntil = 0
        tappedUntil = 0
    }

    fun forgetBounds() {
        cards = emptyList()
        delta = 0
        rowHeight = 0
        missingFrame = false
    }

    fun missing(now: Long) {
        missingFrame = true
        expire(now)
    }

    private fun expire(now: Long) {
        if (missingFrame && now >= maxOf(movingUntil, tappedUntil)) forgetBounds()
    }

    // Retain the pair identities briefly so Back can restore a scrolled Home page.
    fun opened(now: Long) {
        if (!missingFrame || !recentlyTapped(now)) tappedUntil = now + 1800
        missingFrame = true
        movingUntil = 0
    }

    fun watching(id: Int) = window == id && cards.isNotEmpty()

    fun scroll(id: Int, dy: Int, now: Long): Boolean {
        expire(now)
        if (!watching(id)) return false
        if (!missingFrame) movingUntil = now + 800
        // Android may omit the delta. Never extrapolate past a full viewport.
        val height = frame?.height ?: 0
        if (dy in -height..height && dy != -1) delta = (delta + dy).coerceIn(-height, height)
        return true
    }

    fun tap(id: Int, box: Box?, now: Long) {
        expire(now)
        val moving = now < movingUntil
        val matches = watching(id) && box != null && cards.any {
            val b = it.box
            b.contains(box) && box.width >= b.width * .6 && box.height >= b.height * .6 ||
                moving && abs(b.x - box.x) <= 4 && abs(b.right - box.right) <= 4 &&
                box.height in (b.width * .45).toInt()..(b.width * 2.35).toInt()
        }
        // YouTube may already have detached the tapped node. A hint only changes
        // the action if the new screen also passes independent player detection.
        tappedUntil = if (matches || window == id && moving && box == null) now + 1800 else 0
        movingUntil = 0
        if (tappedUntil == 0L) forgetBounds()
    }

    fun recentlyTapped(now: Long) = now < tappedUntil

    fun resolve(screen: Screen, now: Long): Screen {
        if (screen.pkg != YouTube.pkg || screen.sensitive || screen.frame != frame ||
            screen.windowId != window) {
            reset()
            return screen
        }
        expire(now)
        val moving = now < movingUntil
        val hint = recentlyTapped(now) || moving
        if (screen.hasReplyField) return screen.copy(fromShortsShelf = hint)
        if (screen.shortsCards().isNotEmpty()) return screen
        val live = if (cards.isEmpty()) emptyList() else continued(screen, moving)
        return screen.copy(verifiedShorts = live, fromShortsShelf = live.isEmpty() && hint)
    }

    fun observe(screen: Screen, regions: List<Box> = screen.shortsCards(), now: Long = Long.MAX_VALUE) {
        if (screen.pkg != YouTube.pkg || screen.sensitive || screen.hasReplyField) {
            reset()
            return
        }
        if (screen.windowId != window || screen.frame != frame) reset()
        if (regions.isEmpty()) {
            // A partial scroll frame is not permission to paint. Allow one brief
            // opportunity to re-identify the same nodes on the settling scan.
            missing(now)
            return
        }
        missingFrame = false
        window = screen.windowId
        frame = screen.frame
        val next = regions.map { box ->
            Card(box, screen.nodes.singleOrNull { it.clickable && it.box.coversCard(box) }?.nodeKey)
        }
        val continued = screen.verifiedShorts != null
        // A swipe can reverse before the heading returns. Keep the other verified
        // pair's identities, never synthesize a missing row from its old position.
        val other = if (continued && next.size == 2 && cards.size == 4) {
            cards.chunked(2).singleOrNull { row ->
                row.all { it.key != null && next.none { n -> n.key == it.key } }
            }.orEmpty()
        } else emptyList()
        val updated = next + other
        if (cards != updated) delta = 0
        rowHeight = maxOf(next.maxOf { it.box.height }, if (continued) rowHeight else 0)
        cards = updated
    }

    private fun continued(s: Screen, moving: Boolean): List<Box> = with(s) {
        val listIndex = nodes.indices.filter {
            val node = nodes[it]
            node.scrollable && node.box.width >= frame.width * .8 && node.box.height >= frame.height * .55 &&
                node.box.contains(Box(frame.cx, frame.cy, frame.cx + 1, frame.cy + 1))
        }.minByOrNull { nodes[it].box.height } ?: return emptyList()
        val list = nodes[listIndex].box
        // Sticky header buttons outside the scrollable list are never part of a card.
        val toolbar = nodes.filter {
            it.clickable && it.box.cy < frame.y + frame.height * .18 &&
                it.box.height in 1..(80 * density).toInt() && !it.under(nodes, listIndex)
        }.maxOfOrNull { it.box.bottom } ?: frame.y
        val top = maxOf(frame.y, list.y, toolbar)
        val bottom = minOf(frame.bottom, list.bottom, navigation(setOf("shorts","शॉर्ट्स"))?.box?.y ?: frame.bottom)
        val tolerance = (10 * density).toInt()
        val result = mutableListOf<Box>()
        val candidates = nodes.filter { it.clickable && !it.editable && it.box.bottom > top &&
            it.box.y < bottom && it.under(nodes, listIndex) }
        for (row in cards.chunked(2)) {
            if (row.size != 2) continue
            val matches = row.mapNotNull { old ->
                val b = old.box
                // A returning row may line up with the predicted position of a
                // different row. Prefer the original node when it still exists.
                val keyed = old.key != null && candidates.any { it.nodeKey == old.key }
                candidates.singleOrNull { node ->
                    val n = node.box
                    if (n.x != b.x || n.right != b.right || n.height > n.width * 2.35) return@singleOrNull false
                    val y = maxOf(top, n.y)
                    val end = minOf(bottom, n.bottom)
                    val h = end - y
                    if (h < 16 * density || h > rowHeight + tolerance ||
                        h < rowHeight - tolerance && y > top + tolerance && end < bottom - tolerance)
                        return@singleOrNull false
                    if (keyed) return@singleOrNull node.nodeKey == old.key
                    if (node.nodeKey != null && cards.any { it.key == node.nodeKey }) return@singleOrNull false
                    val startY = if (b.y == top) b.bottom - rowHeight else b.y
                    val endY = if (b.bottom == bottom) b.y + rowHeight else b.bottom
                    val predicted = moving && delta != 0 &&
                        abs(y - maxOf(top, startY - delta)) <= tolerance &&
                        abs(end - minOf(bottom, endY - delta)) <= tolerance
                    predicted || (y == b.y && end == b.bottom && old.key == node.nodeKey)
                }?.box
            }
            if (matches.size != 2) continue
            val pair = matches.map { it.copy(y = maxOf(it.y, top), bottom = minOf(it.bottom, bottom)) }
            val (left, right) = pair
            if (abs(left.y - right.y) > tolerance || abs(left.bottom - right.bottom) > tolerance ||
                !safePair(matches, pair) || result.any { it.intersects(left) || it.intersects(right) }) continue
            result += pair
        }
        result.chunked(2).sortedBy { it.first().y }.flatten()
    }

    private fun Element.under(nodes: List<Element>, ancestor: Int): Boolean {
        var index = parent
        while (index in nodes.indices) {
            if (index == ancestor) return true
            val next = nodes[index].parent
            if (next >= index) return false
            index = next
        }
        return false
    }
}
