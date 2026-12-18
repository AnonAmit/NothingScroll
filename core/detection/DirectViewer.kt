package dev.nothingscroll.core

import kotlin.math.abs

private enum class Control { LIKE, DISLIKE, COMMENT, SHARE, EXTRA, REEL_TOOL }

private val exitLabels = setOf("back", "go back", "navigate up", "close", "dismiss", "volver",
    "atrás", "retour", "zurück", "voltar", "वापस", "बंद करें")
private val otherViewers = setOf("watch", "video", "videos", "live", "stories", "story",
    "photo", "photos", "messages", "chats", "search results", "video player")
private val thousandsSeparator = Regex("""(?<=\d),(?=\d)""")
private val countedAction = Regex("""(?:view (?:all )?)?\d[\d.,\s]*[kmb]?\s+(likes?|comments?|shares?)""")
private val actionCount = Regex("""(likes?|comments?|shares?)\s+\d[\d.,\s]*[kmb]?""")

private val likes = actions[0] + setOf("like this video", "like this reel", "remove like",
    "like reel", "like this short", "like video", "like this", "लाइक", "पसंद करें")
private val dislikes = setOf("dislike", "dislike this video", "dislike this short", "dislike video",
    "remove dislike", "i dislike this", "नापसंद करें", "नापसंद")
private val comments = actions[1] + setOf("add comment", "open comments", "view all comments",
    "comment on this reel", "comment on this video", "कमेंट", "टिप्पणियां")
private val shares = actions[2] + setOf("share this reel", "share this video", "send reel",
    "share reel", "share video", "share this short", "share post", "send post", "send to friends", "शेयर करें", "शेयर")
private val tools = setOf("remix this reel", "use audio", "use this audio", "original audio",
    "reel audio", "view audio page", "reels camera")
private val extras = setOf("save", "more", "more options", "repost", "remix", "options")

// Only normalize control labels, never search through titles or message bodies.
private fun String.control(): Control? {
    val raw = thousandsSeparator.replace(this, "").substringBefore(',').substringBefore('\n')
        .trim().removeSuffix(" button").removeSuffix(".").removeSuffix(" selected").trim()
    if (raw.startsWith("dislike this video ") || raw.startsWith("i dislike this video ")) return Control.DISLIKE
    if (raw.startsWith("view comments ") || raw.startsWith("open comments ")) return Control.COMMENT
    val label = countedAction.matchEntire(raw)?.groupValues?.get(1)
        ?: actionCount.matchEntire(raw)?.groupValues?.get(1) ?: raw.removePrefix("i ")
    return when {
        label in likes || label.startsWith("like this video along with ") -> Control.LIKE
        label in dislikes -> Control.DISLIKE
        label in comments -> Control.COMMENT
        label in shares -> Control.SHARE
        label in tools -> Control.REEL_TOOL
        label in extras -> Control.EXTRA
        else -> null
    }
}

// Only read semantic tokens from IDs exposed by this app. No version-specific
// resource paths. An ID alone never identifies a player or triggers an action.
private val boundary = Regex("(?<=[a-z])(?=[A-Z])")
private val separators = Regex("[^a-z]+")
private fun String.parts() = boundary.replace(take(128), " ").lowercase().split(separators)
private fun Element.parts(pkg: String): List<String> =
    if (id.startsWith("$pkg:id/")) id.substringAfter('/').parts() else emptyList()

private fun Element.actionKind(pkg: String): Control? {
    labels().firstNotNullOfOrNull { it.control() }?.let { return it }
    val parts = parts(pkg)
    return when {
        "dislike" in parts -> Control.DISLIKE
        "comment" in parts || "comments" in parts -> Control.COMMENT
        "share" in parts || "send" in parts -> Control.SHARE
        "like" in parts || "unlike" in parts -> Control.LIKE
        "remix" in parts -> Control.EXTRA
        else -> null
    }
}

private fun Screen.large(b: Box): Boolean =
    b.width >= frame.width * .76 && b.height >= frame.height * .65 &&
        b.x <= frame.cx && b.right >= frame.cx && b.y <= frame.cy && b.bottom >= frame.cy

private fun Screen.sideButton(b: Box) = frame.contains(b) &&
    b.width in 1..(frame.width * .32).toInt() && b.height in 1..(108 * density).toInt() &&
    b.cy in (frame.y + frame.height * .20).toInt()..(frame.y + frame.height * .92).toInt() &&
    abs(b.cx - frame.cx) >= frame.width * .26

private fun Screen.buttonBounds(element: Element): Box? {
    var current = element
    // TalkBack sometimes exposes the label on a child of a clickable control.
    repeat(5) {
        if (current.clickable) return current.box.takeIf { sideButton(it) }
        val parent = nodes.getOrNull(current.parent) ?: return null
        if (!parent.box.contains(current.box)) return null
        current = parent
    }
    return null
}

private data class Button(val kind: Control, val box: Box)

/** Entry through a Home card, shared link or message can leave another tab selected. */
enum class DirectViewer {
    SHORTS, REELS;

    internal fun matches(screen: Screen, tab: Element?, headings: Set<String>): Boolean = with(screen) {
        var header = false
        var close = false
        var pager = false
        var vertical = false
        fun namedPlayer(words: List<String>): Boolean {
            val kind = if (this@DirectViewer == SHORTS) "shorts" in words || "reel" in words
                else "reel" in words || "reels" in words
            return kind && words.any { it in setOf("viewer","player","pager","watch","playback") }
        }
        var explicitPlayer = namedPlayer(activity.substringAfterLast('.').parts())
        var reelTool = false
        val buttons = ArrayList<Button>(8)
        for (node in nodes) {
            if (node.editable) continue
            val b = node.box
            if (large(b)) {
                val pages = node.role.endsWith("ViewPager") || node.role.endsWith("ViewPager2")
                pager = pager || node.scrollable || pages || node.verticalPaging
                vertical = vertical || node.verticalPaging || pages
                if (node.labels().any { it.substringBefore(',') in playerLabels() } ||
                    namedPlayer(node.parts(pkg))) explicitPlayer = true
            }
            if (node === tab || b.width <= 0 || b.height <= 0 || !frame.contains(b)) continue
            if (b.cy < frame.y + frame.height * .18 && b.height <= 88 * density) {
                for (label in node.labels()) {
                    val name = label.substringBefore(',').trim().removeSuffix(" button")
                    if (name in otherViewers && (!node.clickable || node.selected)) return false
                    if (name in headings && !label.contains("tab") &&
                        (!node.clickable || b.cy < frame.y + frame.height * .13)) header = true
                    if (name in exitLabels && node.clickable && b.width <= frame.width * .28) close = true
                }
            }
            if (node.clickable && b.cy > frame.cy && b.height <= 88*density &&
                node.labels().any { it.substringBefore(',') in tools }) reelTool = true
            if (!sideButton(b)) continue
            val bounds = buttonBounds(node) ?: continue
            val control = node.actionKind(pkg) ?: continue
            if (buttons.size >= 32) return false
            buttons += Button(control, bounds)
        }

        // A verified card tap plus a new full-screen pager can still identify a Short
        // if YouTube omits a count or action while the player is loading.
        if (this@DirectViewer == SHORTS && fromShortsShelf && frame.height > frame.width &&
            (explicitPlayer || vertical && close) && shortsCards().isEmpty()) {
            val distinct = buttons.filter { it.kind == Control.LIKE || it.kind == Control.DISLIKE ||
                it.kind == Control.SHARE || it.kind == Control.COMMENT }
            if (distinct.any { a -> distinct.any { b -> a.kind != b.kind &&
                    abs(a.box.cx - b.box.cx) < 28 * density && abs(a.box.cy - b.box.cy) > 38 * density } }) return true
        }
        // Portrait players can omit selection, a heading or one action label.
        // Require independent player context and a single column of distinct
        // buttons. Ordinary horizontal video actions never qualify.
        if (frame.height > frame.width && buttons.size >= 3) {
            for (anchor in buttons) {
                val rail = buttons.filter { abs(it.box.cx-anchor.box.cx) <= minOf(32*density,frame.width*.09f) }
                    .distinctBy { it.box }.sortedBy { it.box.cy }
                val distinct = rail.filter { it.kind in setOf(Control.LIKE,Control.DISLIKE,Control.COMMENT,Control.SHARE) }
                    .distinctBy { it.kind }
                if (distinct.size < 3 || distinct.last().box.cy - distinct.first().box.cy < 74*density ||
                    distinct.zipWithNext().any { (a,b) -> b.box.cy - a.box.cy < 20*density ||
                        b.box.cy - a.box.cy > frame.height * .33 || a.box.intersects(b.box) }) continue
                val kinds = distinct.map { it.kind }
                val main = Control.COMMENT in kinds && Control.SHARE in kinds
                when (this@DirectViewer) {
                    SHORTS -> {
                        val negative = Control.DISLIKE in kinds
                        val specific = explicitPlayer || header && (pager || close) ||
                            vertical && (close || fromShortsShelf) || fromShortsShelf && pager
                        if (specific && (main || negative)) return true
                        if (negative && pager && (main || vertical && Control.COMMENT in kinds)) return true
                    }
                    REELS -> if (main && (explicitPlayer || pager && (header || reelTool ||
                        close && (vertical || hasReplyField)))) return true
                }
            }
        }
        if (buttons.size < 3) return false
        // Require separate aligned controls in viewer order. Never stitch together
        // controls from several rows of posts, a toolbar, or opposite screen edges.
        val portrait = frame.height > frame.width
        val minGap = (22 * density).toInt()
        val maxGap = (frame.height * .32).toInt()
        for (like in buttons) {
            if (like.kind != Control.LIKE) continue
            val column = buttons.filter { abs(it.box.cx - like.box.cx) <= minOf(36 * density, frame.width * .09f) }
            for (comment in column) {
                if (comment.kind != Control.COMMENT || comment.box.cy - like.box.cy !in minGap..maxGap) continue
                val dislike = this@DirectViewer == SHORTS && column.any { it.kind == Control.DISLIKE &&
                    it.box.cy - like.box.cy >= minGap && comment.box.cy - it.box.cy >= minGap }
                if (portrait && dislike && pager && (fromShortsShelf || header)) return true
                val share = column.firstOrNull { it.kind == Control.SHARE &&
                    it.box.cy - comment.box.cy in minGap..maxGap } ?: continue
                if (share.box.cy - like.box.cy < 68 * density) continue
                if (explicitPlayer || header && (pager || close) || tab?.selected == true && pager) return true
                if (!portrait) continue
                if (this@DirectViewer == SHORTS) {
                    if (dislike || fromShortsShelf && (pager || close)) return true
                } else {
                    val audio = column.any { it.kind == Control.REEL_TOOL && it.box.cy > share.box.cy }
                    val extra = column.any { it.kind == Control.EXTRA && it.box.cy > comment.box.cy &&
                        abs(it.box.cy - share.box.cy) >= minGap }
                    if (audio && (pager || close || header) || header && extra ||
                        close && pager && (vertical || extra || hasReplyField)) return true
                }
            }
        }
        false
    }

    private fun playerLabels() = if (this == SHORTS) shortsPlayers else reelsPlayers

    private companion object {
        val shortsPlayers = setOf("shorts player", "youtube shorts player", "shorts viewer")
        val reelsPlayers = setOf("reels player", "reel player", "reels viewer", "reel viewer")
    }
}
