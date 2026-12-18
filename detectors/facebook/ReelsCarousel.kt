package dev.nothingscroll.core

import kotlin.math.abs

/**
 * Facebook may expose a single centered card and two clipped slivers. A row
 * needs a nearby public section heading and independent carousel geometry.
 * Never extend a rectangle beyond a node Android actually exposed.
 */
internal fun Screen.facebookCarousel(): List<Box> {
    if (pkg != Facebook.pkg || sensitive || hasReplyField || frame.width >= frame.height) return emptyList()
    val titles = nodes.filter { n ->
        val b = n.box
        !n.editable && b.height in 1..(80*density).toInt() && b.x < frame.x + .35*frame.width &&
            b.cy < frame.y + frame.height*.78 && !n.selected && n.labels().any {
                sectionName(pkg,it) != null && "tab" !in it
            }
    }
    if (titles.isEmpty()) return emptyList()
    val slack = 9*density
    val margin = (14*density).toInt()
    val visibleCells = nodes.asSequence().filter {
        val b = it.box
        !it.editable && (it.clickable || it.shortLabel(pkg)) && b.right > frame.x && b.x < frame.right &&
            b.height > frame.width*.67 && b.height < frame.height*.76 && b.width in 1..(frame.width*.79).toInt()
    }.distinctBy { it.box }.toList()
    for (title in titles) {
        val start = title.box.bottom
        fun near(y: Int) = y >= start - slack && y <= start + 42*density
        // A persistent navigation tab above a post is not a section title.
        val peers = nodes.count { it.clickable && it.box.width <= frame.width*.26 &&
            abs(it.box.cy-title.box.cy) <= slack && it.box.height <= 80*density }
        if (peers >= 4) continue
        val strip = nodes.singleOrNull {
            val b = it.box
            it.scrollable && b.width >= frame.width*.86 && b.width <= frame.width*1.05 &&
                b.height in (frame.width*.80).toInt()..(frame.height*.70).toInt() &&
                frame.contains(b) && near(b.y)
        }
        for (main in visibleCells) {
            val b = main.box
            if (b.width !in (frame.width*.50).toInt()..(frame.width*.79).toInt() ||
                b.height < b.width*1.38 || b.height > b.width*2.16 ||
                !near(b.y) || !frame.contains(b)) continue
            val sides = visibleCells.filter { cell ->
                val s = cell.box
                abs(s.y-b.y) <= slack && abs(s.bottom-b.bottom) <= slack &&
                    (s.x <= frame.x+slack && b.x-s.right in 0..margin ||
                        s.right >= frame.right-slack && s.x-b.right in 0..margin)
            }
            val hasMenu = nodes.any { n ->
                n.clickable && n.box.height in 1..(68*density).toInt() &&
                    n.box.cx > frame.cx && abs(n.box.cy-title.box.cy) <= 16*density &&
                    n.labels().any { it.substringBefore(',') in setOf("close","hide","dismiss","more","more options") }
            }
            if (sides.isEmpty() && strip == null && !main.shortLabel(pkg) && !hasMenu) continue
            val raw = (sides + main).map { it.box }.sortedBy { it.x }
            if (raw.size > 3 || raw.zipWithNext().any { (x,y) -> x.right > y.x }) continue
            val visible = raw.map { it.copy(x=maxOf(frame.x,it.x),right=minOf(frame.right,it.right)) }
                .filter { it.width >= 12*density }
            if (visible.isNotEmpty() && safePair(raw,visible)) return visible
        }
        // Some layouts merge all tiles into one accessible horizontal list.
        // Only use its own measured bounds when there are no separate targets.
        if (strip != null && strip.box.height < frame.width*1.45 &&
            nodes.none { it !== strip && it.clickable && it.box.intersects(strip.box) }) {
            return listOf(strip.box)
        }
    }
    return emptyList()
}
