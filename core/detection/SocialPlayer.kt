package dev.nothingscroll.core

import kotlin.math.abs

// Facebook and Snapchat can expose action names, nested counts or a mix.
// Read only short control labels in the edge column. Never match captions.
private val number = Regex("""\d[\d.,]*\s*[kmb]?""")
private val countBefore = Regex("""^(?:view (?:all )?)?\d[\d.,]*\s*[kmb]?\s+""")
private val countAfter = Regex("""\s+\d[\d.,]*\s*[kmb]?$""")
private val tabNames = setOf("snap map","map","chat","chats","camera","stories","friends","home",
    "feeds","notifications","profile","your profile","menu","marketplace","groups","watch","video","videos")
private val conflicting = setOf("live","facebook live","photos","watch","videos","video player",
    "stories","story","messages","chats","search results","chat","camera","snap map")

private fun actionLabel(input: String): String? {
    val label = input.lowercase().trim()
    if (number.matches(label)) return "count"
    val name = label.replace(countBefore,"").substringBefore(',').substringBefore('\n').trim()
        .removeSuffix(" button").replace(countAfter,"")
    return when (name) {
        "like","likes","like reel","like this reel","react","reactions","unlike","love",
        "favorite","favorites","favourite","favourites","add to favorites","remove from favorites",
        "favorite snap","like this spotlight","लाइक","पसंद करें" -> "like"
        "comments","comment","comment on this reel","view comments","add a comment","replies",
        "view replies","reply","open comments","open replies","कमेंट" -> "comment"
        "repost","reposts","reposted","repost snap","repost this snap","repost this spotlight" -> "repost"
        "share","shares","share reel","share this reel","share this video","share snap","send","send to",
        "send snap","send to friends","send this snap","शेयर करें" -> "share"
        "save","saved","saves","bookmark","save reel","save this reel","remove from saved" -> "save"
        else -> null
    }
}

/** Canonical type only, for an otherwise unread label on a compact edge icon. */
fun compactAction(value: CharSequence?): String? =
    if (value != null && value.length in 1..64) actionLabel(value.toString()) else null

private data class EdgeAction(val box: Box, val name: String, val actionable: Boolean)

private fun Screen.actionColumn(): List<EdgeAction> {
    val hits = mutableMapOf<Box,EdgeAction>()
    fun eligible(b: Box) = b.width in 1..(frame.width*.27).toInt() &&
        b.height in 1..(110*density).toInt() && frame.contains(b) &&
        b.cx >= frame.x + frame.width*.76 &&
        b.cy in (frame.y + frame.height*.31).toInt()..(frame.y + frame.height*.93).toInt()
    for ((i,node) in nodes.withIndex()) {
        if (node.editable || !eligible(node.box)) continue
        val owner = controlOwner(i)?.let { nodes[it] }?.takeIf { eligible(it.box) }
        val name = node.labels().mapNotNull {
            if (it == "count") "count" else compactAction(it)
        }.maxByOrNull { if (it == "count") 0 else 1 } ?: continue
        val box = owner?.box ?: node.box
        if (hits[box]?.name != null && name == "count") continue
        hits[box] = EdgeAction(box,name,owner != null)
        if (hits.size > 24) return emptyList()
    }
    // Child counts may also be separate siblings below each icon. Prefer the icon.
    return hits.values.filter { item ->
        item.name != "count" || hits.values.none { it.name != "count" &&
            abs(item.box.cy-it.box.cy) <= 24*density && abs(item.box.cx-it.box.cx) <= 22*density }
    }.sortedBy { it.box.cy }
}

data class PlayerEvidence(
    val heading: Boolean,
    val rail: Boolean,
    val matched: Boolean
)

private fun Screen.nativeBar(box: Box): Boolean = if (pkg == Snapchat.pkg)
    box.cy >= frame.bottom-frame.height*.14 else box.cy < frame.y+frame.height*.18

private fun String.navigationName() = tabLabel().substringBefore(',').trim().removeSuffix(" tab")

// Ignore the duplicate centered Spotlight title and standalone Reels headings.
// Resolve labels to a real button and require two other labeled aligned controls.
internal fun Screen.socialTab(labels: Set<String>): Element? {
    val cells = mutableMapOf<Int,Boolean>()
    val peers = mutableSetOf<Int>()
    for ((index,node) in nodes.withIndex()) {
        if (!nativeBar(node.box)) continue
        val name = node.labels().map { it.navigationName() }.firstOrNull { it in labels || it in tabNames } ?: continue
        val i = controlOwner(index) ?: continue
        val owner = nodes[i]
        val b = owner.box
        if (!frame.contains(b) || !nativeBar(b) || owner.parent < 0 ||
            b.width !in (22*density).toInt()..(frame.width*.28).toInt() ||
            b.height !in (22*density).toInt()..(86*density).toInt()) continue
        if (name in labels) cells[i] = cells[i] == true || node.selected || owner.selected else peers += i
    }
    val matches = cells.keys.filter { index ->
        val b = nodes[index].box
        peers.map { nodes[it].box }.filter {
            abs(it.cy-b.cy) <= 12*density && !it.intersects(b)
        }.distinctBy { it.cx }.size >= 2 && nodes.withIndex().none { (i,n) ->
            i != index && n.clickable && n.box.intersects(b) && !(inside(n,index) && b.contains(n.box))
        }
    }
    val i = matches.singleOrNull() ?: return null
    return nodes[i].copy(selected = cells.getValue(i))
}

fun Screen.socialPlayer(tab: Element? = null): PlayerEvidence {
    val snap = pkg == Snapchat.pkg
    val none = PlayerEvidence(false,false,false)
    if ((!snap && pkg != Facebook.pkg) || sensitive || frame.height <= frame.width) return none
    val names = if (snap) setOf("spotlight","स्पॉटलाइट") else setOf("reels","réels","रील्स")
    var heading = false
    var follow = false
    var player = false
    val navigation = mutableSetOf<String>()
    for (n in nodes) {
        val b = n.box
        if (n.editable || b.height <= 0 || b.width <= 0) continue
        if (b.width >= frame.width*.74 && b.height >= frame.height*.61 &&
            (n.verticalPaging || n.role.endsWith("ViewPager") || n.role.endsWith("ViewPager2") ||
                n.labels().any { it in setOf("reel player","reels player","spotlight player") })) player = true
        if (!frame.contains(b) || b.height > 92*density) continue
        for (label in n.labels()) {
            val name = label.navigationName()
            if (nativeBar(b) && name in tabNames) navigation += name
            if (b.cy < frame.y + frame.height*.18) {
                val centered = abs(b.cx-frame.cx) < frame.width*.21
                if (name in conflicting && (n.selected || (centered && !n.clickable && "tab" !in label))) return none
                if (name in names && (if (snap) centered else b != tab?.box) && "tab" !in label) heading = true
            }
            if (!snap && n.clickable && b.cy > frame.y+frame.height*.68 && b.cx < frame.x+frame.width*.84 &&
                name in setOf("follow","following","follow creator","फ़ॉलो करें")) follow = true
        }
    }
    val column = actionColumn()
    val expected = if (snap) listOf("like","comment","repost","share") else listOf("like","comment","share","save")
    var rail = false
    for (length in 4 downTo 3) for (group in column.windowed(length)) {
        val first = group.first().box
        val last = group.last().box
        if (group.any { abs(it.box.cx-first.cx) > minOf(32*density,frame.width*.08f) } ||
            last.cy-first.cy < frame.height*.10 || group.zipWithNext().any { (a,b) ->
                b.box.cy-a.box.cy < 22*density || b.box.cy-a.box.cy > frame.height*.17 ||
                    a.box.intersects(b.box)
            }) continue
        val kinds = group.map { it.name }
        val roles = kinds.filter { it != "count" }
        if (roles != expected.filter { it in roles }) continue
        rail = true
        val complete = length == 4 && kinds.indices.all { kinds[it] == "count" || kinds[it] == expected[it] }
        val typed = roles.size >= 3 && "comment" in roles && "share" in roles
        val controls = group.count { it.actionable }
        val selected = tab?.selected == true
        val match = if (snap) {
            // The Spotlight header remains centered when the bottom bar is visible.
            (heading || selected) && (typed && (controls >= 2 || navigation.size >= 2 || player) ||
                complete && (heading && (selected || navigation.size >= 2) || selected && player))
        } else {
            val low = first.cy > frame.y+frame.height*.48 && last.cy > frame.y+frame.height*.77
            val reelContext = selected || heading || player && follow
            low && (typed && reelContext && (controls >= 2 || navigation.size >= 2 || player) ||
                complete && (reelContext && (follow || roles.size >= 2 && navigation.size >= 2) ||
                    follow && navigation.size >= 2 && ("save" in roles && roles.size >= 3 ||
                        tab != null && controls >= 3)))
        }
        if (match) return PlayerEvidence(heading,true,true)
    }
    return PlayerEvidence(heading,rail,false)
}
