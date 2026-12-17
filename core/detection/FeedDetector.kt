package dev.nothingscroll.core

import kotlin.math.abs

private val tabSuffix = Regex("""[, ]+(?:selected,? )?(?:tab|button)(?:,? \d+ of \d+)?$""")
private val peerLabels = setOf("home","explore","subscriptions","you","library","profile","search",
    "create","notifications","friends","chat","inbox","shop","watch","camera","map","stories",
    "inicio","suscripciones","perfil","accueil","abonnements","recherche","startseite","suche","abos",
    "início","inscrições","explorar","buscar","profil","bibliothèque","bibliothek")
private fun Element.tab(labels: Set<String>) = labels().any {
    it.replace(tabSuffix, "").trim(',', ' ') in labels
}

private fun Screen.smallTab(node: Element): Boolean = with(node.box) {
    node.clickable && frame.contains(this) && width in (24*density).toInt()..(144*density).toInt() &&
        height in (24*density).toInt()..(88*density).toInt() && width <= frame.width * .32 &&
        (cy > frame.bottom - frame.height * .2 || cy < frame.y + frame.height * .18)
}

// Only cover a single unambiguous clickable cell with two distinct labeled siblings.
fun Screen.navigation(labels: Set<String>): Element? {
    return nodes.filter { target ->
        if (!smallTab(target) || !target.tab(labels) || target.parent < 0) return@filter false
        val peers = nodes.filter { it !== target && it.parent == target.parent && smallTab(it) &&
            abs(it.box.cy - target.box.cy) <= 10 * density && it.tab(peerLabels) }
        peers.distinctBy { it.box.cx }.size >= 2 && nodes.none {
            it !== target && it.clickable && target.box.intersects(it.box)
        }
    }.singleOrNull()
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
    override fun inspect(screen: Screen, mode: Mode): Hit? {
        val tab = screen.navigation(tabs)
        // A shared link can open over an unselected tab. Evaluate the player first.
        val selected = tab?.selected == true
        val heading = !selected && tab == null && !requireSelected && screen.nodes.any { node ->
            !node.clickable && !node.editable && node.box.cy < screen.frame.y + screen.frame.height * .16 &&
                node.box.height in 1..(72 * screen.density).toInt() && node.labels().any { it in tabs }
        }
        val confidence = when {
            selected && screen.viewer() -> 98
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
            val cards = if (pkg == YouTube.pkg) screen.shortsCards() else emptyList()
            if (tab != null || cards.isNotEmpty()) {
                return Hit(96, "$feed navigation", Mode.HIDE, tab?.box, cards)
            }
        }
        return null
    }
}
