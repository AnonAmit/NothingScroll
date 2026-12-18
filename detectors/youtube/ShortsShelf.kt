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
    verifiedShorts?.let { return it }
    val heading = nodes.filter { node ->
        node.box.height in 1..(80 * density).toInt() && node.box.cy < frame.y + .78 * frame.height &&
            (isShortsTitle(node.text) || isShortsTitle(node.description))
    }.map { it.box }.distinct().singleOrNull() ?: return homeGrid()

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
        if (!safePair(pair, visible)) break
        result += visible
        top = maxOf(left.bottom,right.bottom)
    }
    return result.ifEmpty { homeGrid() }
}

// Ignore controls entirely inside the card, but never cover adjacent controls or navigation.
internal fun Screen.safePair(raw: List<Box>, visible: List<Box>): Boolean = visible.none { card ->
    !frame.contains(card) || nodes.any { node ->
        val b = node.box
        node.clickable && b !in raw && b.intersects(card) &&
            (!card.contains(b) || b.cy >= frame.bottom - frame.height * .10 &&
                b.width < frame.width * .32 && b.height <= 88 * density)
    }
}

internal fun Box.coversCard(card: Box) = x == card.x && right == card.right && contains(card)

/** Resolve only the scrollable Home ancestor containing this exact set of cards. */
fun Screen.homeScrollPath(expected: List<Box>): List<Int>? {
    if (expected.isEmpty() || feedCards() != expected) return null
    val first = expected.first()
    val index = nodes.indexOfFirst {
        it.box.contains(first) && (it.clickable && it.box.width <= frame.width*.67 ||
            pkg == Facebook.pkg && (it.scrollable && it.box == first ||
                it.box.width <= frame.width*.79 && (it.clickable || it.shortLabel(pkg))))
    }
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

/**
 * Some YouTube Home variants start with the grid, even on the first scan.
 * Require an edge-to-edge pair of columns, a Home context and either explicit
 * card types or a second row plus a tightly adjacent ordinary video or menus.
 */
private fun Screen.homeGrid(): List<Box> {
    val list = listBounds() ?: return emptyList()
    val bar = navigation(setOf("shorts","शॉर्ट्स"))
    if (bar?.selected == true) return emptyList()
    val home = nodes.any { n ->
        n.selected && n.labels().any { it.tabLabel() in setOf("home","होम","inicio","accueil","startseite") }
    }
    val chips = nodes.filter { n ->
        n.clickable && n.box.cy < frame.y + frame.height * .20 && n.box.height <= 64*density &&
            n.labels().any { it in setOf("home","subs","music","live","podcasts","all","gaming","news") }
    }.distinctBy { it.box.cx }.size >= 3
    val bottom = minOf(frame.bottom,list.bottom,bar?.box?.y ?: frame.bottom)
    val top = maxOf(list.y,frame.y)
    val slack = 7*density
    val candidates = nodes.filter { n ->
        val b = n.box
        n.clickable && !n.editable && b.x >= frame.x && b.right <= frame.right &&
            b.width >= frame.width*.445 && b.width <= frame.width*.505 &&
            b.height <= b.width*2.18 && b.y < bottom && b.bottom > top
    }.distinctBy { it.box }
    fun pair(y: Int, clipped: Boolean): List<Element> {
        val cells = candidates.filter {
            val b = it.box
            abs(y-b.y) <= slack && (b.height >= b.width*1.28 ||
                clipped && b.bottom >= bottom-slack && b.height >= b.width*.55)
        }.sortedBy { it.box.x }
        if (cells.size != 2) return emptyList()
        val a = cells[0].box
        val b = cells[1].box
        return cells.takeIf {
            a.x - frame.x <= slack && frame.right-b.right <= slack && b.x-a.right in 0..(12*density).toInt() &&
                abs(a.width-b.width) <= slack && abs(a.bottom-b.bottom) <= slack
        }.orEmpty()
    }
    for (seed in candidates) {
        val first = pair(seed.box.y,false)
        if (first.isEmpty()) continue
        val a = first.first().box
        val nextY = candidates.map { it.box.y }.filter { it >= a.bottom }.minOrNull()
        val second = if (nextY != null && nextY-a.bottom <= 12*density) pair(nextY,true) else emptyList()
        val explicit = first.all { it.shortLabel(pkg) }
        if (!explicit) {
            if (second.isEmpty() || !(home || chips && bar != null)) continue
            val previousVideo = nodes.any {
                it.clickable && it.box.width >= frame.width*.86 && it.box.height >= 92*density &&
                    a.y - it.box.bottom in 0..(38*density).toInt()
            }
            val menus = first.all { cell -> nodes.any { n ->
                n.clickable && cell.box.contains(n.box) && n.box.width <= 72*density &&
                    n.box.cy - cell.box.y <= 65*density && n.box.cx > cell.box.cx &&
                    n.labels().any { it.substringBefore(',') in setOf("more","more options","options","action menu") }
            } }
            if (!previousVideo && !menus && !(chips && home && bar != null)) continue
        }
        val raw = (first + second).map { it.box }
        val visible = raw.map { it.copy(y=maxOf(top,it.y),bottom=minOf(bottom,it.bottom)) }
        if (visible.any { it.height < 24*density } || !safePair(raw,visible)) continue
        return visible
    }
    return emptyList()
}
