package dev.nothingscroll.core

import kotlin.math.abs

private val tabSuffix = Regex("""(?:[, ]+(?:selected|tab|button|navigation tab|\d+ (?:of|/) \d+))+$""")
private val peerLabels = setOf("home","explore","subscriptions","you","library","profile","search",
    "create","notifications","friends","chat","inbox","shop","watch","camera","map","stories",
    "messages","direct","direct messages","activity","account","your profile","menu","marketplace","groups",
    "inicio","suscripciones","perfil","accueil","abonnements","recherche","startseite","suche","abos",
    "início","inscrições","explorar","buscar","profil","bibliothèque","bibliothek","होम","खोजें","प्रोफ़ाइल")

internal fun String.tabLabel() = replace(tabSuffix, "").trim(',', ' ')

private fun Screen.smallTab(node: Element): Boolean = with(node.box) {
    node.clickable && frame.contains(this) && width in (24*density).toInt()..(144*density).toInt() &&
        height in (24*density).toInt()..(88*density).toInt() && width <= frame.width * .32 &&
        (cy > frame.bottom - frame.height * .2 || cy < frame.y + frame.height * .18)
}

// A label and the click action can belong to an icon and its outer cell respectively.
internal fun Screen.controlOwner(index: Int): Int? {
    val child = nodes[index]
    var i = index
    repeat(5) {
        val n = nodes.getOrNull(i) ?: return null
        if (!n.box.contains(child.box) || n.editable) return null
        if (n.clickable) return i
        if (n.parent !in 0 until i) return null
        i = n.parent
    }
    return null
}

internal fun Screen.inside(node: Element, ancestor: Int): Boolean {
    var i = node.parent
    while (i in nodes.indices) {
        if (i == ancestor) return true
        val next = nodes[i].parent
        if (next !in 0 until i) return false
        i = next
    }
    return false
}

private fun Screen.behindBar(node: Element, bar: Box): Boolean {
    if (bar.cy < frame.cy || node.box.width < frame.width * .32 || node.box.y >= bar.y ||
        node.box.height < 96 * density) return false
    // Recycler children can extend under a stationary bar in Android's tree.
    return nodes.indices.any { i ->
        val list = nodes[i]
        list.scrollable && list.box.width >= frame.width * .8 &&
            list.box.bottom <= bar.y + 4*density && inside(node,i)
    }
}

fun Screen.navigation(labels: Set<String>): Element? {
    val targets = mutableSetOf<Int>()
    val selected = mutableSetOf<Int>()
    val peers = mutableSetOf<Int>()
    for ((i,n) in nodes.withIndex()) {
        if (n.box.cy in (frame.y + frame.height*.18).toInt()..(frame.bottom - frame.height*.2).toInt()) continue
        val label = n.labels().map { it.tabLabel() }.firstOrNull { it in labels || it in peerLabels } ?: continue
        val owner = controlOwner(i) ?: continue
        if (!smallTab(nodes[owner])) continue
        if (label in labels) {
            targets += owner
            if (n.selected) selected += owner
        } else peers += owner
    }
    val index = targets.singleOrNull() ?: return null
    val target = nodes[index]
    val b = target.box
    if (target.parent < 0) return null
    val siblings = peers.filter { i ->
        val p = nodes[i]
        i != index && abs(p.box.cy - b.cy) <= 10 * density && !b.intersects(p.box) &&
            (p.parent == target.parent || b.cy > frame.bottom - frame.height * .15 &&
                abs(p.box.height - b.height) <= 16 * density)
    }.distinctBy { nodes[it].box.cx }
    if (siblings.size < 2) return null
    if (nodes.withIndex().any { (i,n) ->
            i != index && n.clickable && b.intersects(n.box) &&
                !(b.contains(n.box) && inside(n,index)) && !behindBar(n,b)
        }) return null
    return if (index in selected && !target.selected) target.copy(selected=true) else target
}

internal val actions = listOf(
    setOf("like","likes","unlike","me gusta","j’aime","gefällt mir","curtir","upvote","favorite"),
    setOf("comment","comments","view comments","comentarios","commentaires","kommentare","comentários","reply"),
    setOf("share","send","compartir","partager","teilen","compartilhar","send to")
)

fun Screen.viewer(): Boolean {
    val largePager = nodes.any {
        (it.scrollable || it.role.endsWith("ViewPager") || it.role.endsWith("ViewPager2")) &&
            it.box.width >= frame.width * .75 && it.box.height >= frame.height * .56 &&
            it.box.contains(Box(frame.cx, frame.cy, frame.cx + 1, frame.cy + 1))
    }
    if (!largePager) return false
    val rail = nodes.filter {
        it.clickable && frame.contains(it.box) && it.box.width <= frame.width * .32 &&
            it.box.cy < frame.bottom - frame.height * .1 &&
            (it.box.cx > frame.right - frame.width * .24 || it.box.cx < frame.x + frame.width * .24)
    }
    val buttons = actions.map { names ->
        rail.firstOrNull { node -> node.labels().any { it.substringBefore(',').trim() in names } } ?: return false
    }
    return buttons.distinctBy { it.box.cy }.size == 3 &&
        buttons.maxOf { it.box.cx } - buttons.minOf { it.box.cx } < 40 * density &&
        buttons.maxOf { it.box.cy } - buttons.minOf { it.box.cy } >= 68 * density
}

open class FeedDetector(
    override val pkg: String, override val name: String,
    private val feed: String, private val tabs: Set<String> = setOf(feed.lowercase()),
    private val canHide: Boolean = true, private val requireSelected: Boolean = false,
    private val direct: DirectViewer? = null
) : Detector {
    protected open fun navigationCell(screen: Screen): Element? = screen.navigation(tabs)
    protected open fun appPlayer(screen: Screen, tab: Element?): Boolean = false

    override fun inspect(screen: Screen, mode: Mode): Hit? {
        val tab = navigationCell(screen)
        // A shared link can open over an unselected tab. Evaluate the player first.
        val selected = tab?.selected == true
        val heading = !selected && tab == null && !requireSelected && screen.nodes.any { node ->
            !node.clickable && !node.editable && node.box.cy < screen.frame.y + screen.frame.height * .16 &&
                node.box.height in 1..(72 * screen.density).toInt() && node.labels().any { it in tabs }
        }
        val confidence = when {
            selected && screen.viewer() -> 98
            appPlayer(screen, tab) -> 96
            direct?.matches(screen, tab, tabs) == true -> 96
            heading && screen.viewer() -> 89
            else -> null
        }
        if (confidence != null) {
            val action = when {
                mode == Mode.HIDE -> Mode.EXIT
                mode == Mode.ONE && pkg == YouTube.pkg && screen.fromShortsShelf -> Mode.EXIT
                else -> mode
            }
            return Hit(confidence, "$feed viewer", action)
        }
        if ((mode == Mode.HIDE || mode == Mode.ONE) && canHide && !selected) {
            val cards = screen.feedCards()
            if (tab != null || cards.isNotEmpty()) {
                return Hit(96, "$feed navigation", Mode.HIDE, tab?.box, cards)
            }
        }
        return null
    }
}
