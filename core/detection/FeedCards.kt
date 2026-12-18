package dev.nothingscroll.core

import kotlin.math.abs

private val reels = setOf("reels","réels","रील्स","reels and short videos","suggested reels","reels for you")
private val shortVideo = setOf("short videos","short-form videos","clips")
private val samples = setOf("samples","échantillons","muestras")
private val spotlight = setOf("spotlight")
private fun headings(pkg: String) = when (pkg) {
    Instagram.pkg, Facebook.pkg -> reels
    Music.pkg -> samples
    Reddit.pkg -> shortVideo
    Snapchat.pkg -> spotlight
    else -> emptySet()
}

// The adapter only retains recognized public section names for non-interactive body nodes.
fun sectionName(pkg: String, value: CharSequence?): String? {
    if (value == null || value.length !in 1..42) return null
    if (pkg == YouTube.pkg) return if (isShortsTitle(value)) "Shorts" else null
    return value.toString().trim().lowercase().removeSuffix(", heading").takeIf { it in headings(pkg) }
}

internal fun Screen.listBounds(): Box? = nodes.asSequence().filter {
    it.scrollable && it.box.width >= frame.width * .8 && it.box.height >= frame.height * .55 &&
        it.box.cy in (frame.y + frame.height * .3).toInt()..(frame.y + frame.height * .7).toInt()
}.minByOrNull { it.box.height }?.box

// Public card type must be a separate accessibility label, never a word in a caption.
internal fun Element.shortLabel(pkg: String): Boolean = labels().any {
    val name = it.substringBefore(',').substringBefore('\n').trim()
    when (pkg) {
        YouTube.pkg -> name in setOf("short","shorts","youtube short","youtube shorts","शॉर्ट्स") ||
            name.startsWith("shorts video by ")
        Instagram.pkg, Facebook.pkg -> name in setOf("reel","reels","réel","रील") ||
            name.startsWith("reel by ") || name.startsWith("reel from ")
        else -> name in headings(pkg)
    }
}

fun Screen.feedCards(): List<Box> {
    if (sensitive || hasReplyField || frame.height <= frame.width || density <= 0) return emptyList()
    if (pkg == YouTube.pkg) return shortsCards()
    if (pkg == Facebook.pkg) {
        val carousel = facebookCarousel()
        if (carousel.isNotEmpty()) return carousel
    }
    val names = headings(pkg)
    if (names.isEmpty()) return emptyList()
    val list = listBounds() ?: return emptyList()
    val bar = navigation(names)?.box
    val bottom = minOf(frame.bottom, list.bottom, bar?.y?.takeIf { it > frame.cy } ?: frame.bottom)
    val top = maxOf(frame.y, list.y, bar?.bottom?.takeIf { it < frame.cy } ?: frame.y)
    val titles = nodes.filter { n ->
        n.box != bar && !n.editable && n.box.height in 1..(76*density).toInt() &&
            n.box.y >= top && n.box.bottom < bottom && n.labels().any { sectionName(pkg,it) != null } &&
            (!n.clickable || n.box.width >= frame.width * .32)
    }
    val candidates = nodes.filter { n ->
        val b = n.box
        n.clickable && !n.editable && b.width in (frame.width*.25).toInt()..(frame.width*.66).toInt() &&
            b.height in (b.width*1.17).toInt()..(b.width*2.35).toInt() &&
            b.bottom > top && b.y < bottom && b.x < frame.right && b.right > frame.x
    }.distinctBy { it.box }
    for (seed in candidates) {
        val row = candidates.filter {
            abs(it.box.y-seed.box.y) <= 8*density && abs(it.box.bottom-seed.box.bottom) <= 10*density &&
                abs(it.box.width-seed.box.width) <= 12*density
        }.sortedBy { it.box.x }
        if (row.size !in 2..4 || row.zipWithNext().any { (a,b) ->
                b.box.x < a.box.right || b.box.x - a.box.right > 28*density }) continue
        val labeled = row.count { it.shortLabel(pkg) } >= 2
        val title = titles.any { seed.box.y - it.box.bottom in 0..(44*density).toInt() }
        if (!labeled && !title) continue
        val raw = row.map { it.box }
        val visible = raw.map { b ->
            Box(maxOf(frame.x,b.x), maxOf(top,b.y), minOf(frame.right,b.right), minOf(bottom,b.bottom))
        }.filter { it.width >= 24*density && it.height >= 32*density }
        if (visible.isNotEmpty() && safePair(raw,visible)) return visible
    }
    return emptyList()
}
