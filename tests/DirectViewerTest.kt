package dev.nothingscroll.core

import org.junit.Assert.*
import org.junit.Test

class DirectViewerTest {
    private val engine = Engine()
    private val meta = listOf(Instagram.pkg, Facebook.pkg)
    private val close = Element(Box(8,32,52,76), description = "Go back", clickable = true)
    private fun button(y: Int, name: String) =
        Element(Box(330,y,390,y+40), description = name, clickable = true, parent = 1)
    private fun title(name: String) = Element(Box(60,30,210,70), text = name)
    private fun Screen.plus(vararg extra: Element) = copy(nodes = nodes + extra)
    private fun Screen.match(mode: Mode = Mode.HIDE) = engine.inspect(this, enabled(pkg,mode))
    private fun Screen.noNavigation() = copy(nodes = nodes.take(2) + nodes.drop(5))

    @Test fun homeShelfItselfDoesNotExitAndOnlyCardTapsProvideEvidence() {
        val shelf = ShortsShelf()
        val home = viewer(selected = false)
        val cards = listOf(0,1).flatMap { col -> listOf(0,1).map { row ->
            val x = col * 202
            val y = 126 + row * 285
            Element(Box(x,y,x+196,y+278), clickable = true)
        } }
        val page = home.copy(nodes = home.nodes.take(5) + title("Shorts").copy(
            box = Box(6,82,112,119)) + cards)
        assertNull(page.match(Mode.EXIT))
        assertEquals(Mode.HIDE, page.match()?.action)
        for (card in cards) {
            shelf.observe(page)
            assertTrue(shelf.watching(page.windowId))
            shelf.tap(page.windowId, card.box, 100)
            val opened = home.copy(fromShortsShelf = shelf.recentlyTapped(800))
            assertEquals(Mode.EXIT, opened.match()?.action)
            assertNull(opened.match()?.mask)
            assertEquals(Mode.SHIELD, opened.match(Mode.SHIELD)?.action)
            assertFalse(shelf.recentlyTapped(1900))
        }
        shelf.observe(page)
        shelf.tap(page.windowId, Box(165,130,192,158), 2200)
        assertFalse(shelf.recentlyTapped(2300))
        shelf.observe(page)
        shelf.tap(page.windowId + 1, cards.first().box, 2500)
        assertFalse(shelf.recentlyTapped(2600))
        shelf.observe(page)
        shelf.forgetBounds()
        assertFalse(shelf.watching(page.windowId))
        shelf.observe(page.copy(nodes = page.nodes.filter { it.text != "Shorts" }))
        assertFalse(shelf.watching(page.windowId))
    }

    @Test fun youtubePortraitActionsOverrideInactiveTabEvenWithoutRecognizedPager() {
        val base = viewer(selected = false)
        val opened = base.copy(nodes = base.nodes.take(5).map { it.copy(scrollable = false) })
            .plus(button(298,"Like this video along with 345 other people"),
                button(362,"Dislike this video"), button(436,"View 1,234 comments"), button(515,"Share, Button"))
        assertEquals(Mode.EXIT, opened.match()?.action)
        assertEquals(Mode.EXIT, opened.noNavigation().match()?.action)
        assertEquals(Mode.SHIELD, opened.match(Mode.SHIELD)?.action)
        assertNull(opened.copy(nodes = opened.nodes.filterNot { it.description.contains("Dislike") }).match(Mode.EXIT))
    }

    @Test fun viewerHeadingTakesPriorityOverMaskForEveryEntryPoint() {
        for (pkg in meta + YouTube.pkg) {
            val name = if (pkg == YouTube.pkg) "Shorts" else "Reels"
            val opened = viewer(pkg,name,false).plus(title(name).copy(clickable = true))
            for (s in listOf(opened, opened.noNavigation())) {
                assertEquals(Mode.EXIT, s.match()?.action)
                assertEquals(Mode.SHIELD, s.match(Mode.SHIELD)?.action)
                assertNull(s.match()?.mask)
            }
            assertEquals(Mode.HIDE, viewer(pkg,name,false).match()?.action)
        }
    }

    @Test fun headerlessSharedReelsWorkWithNestedButtonsAndCounts() {
        for (pkg in meta) {
            val original = viewer(pkg,"Reels",false)
            val buttons = listOf("1,249 likes", "Comments, 87", "Send, button", "More options")
            val nodes = original.nodes.take(5).toMutableList()
            for ((i,name) in buttons.withIndex()) {
                val owner = button(310 + 77*i, "")
                val index = nodes.size
                nodes += owner
                nodes += owner.copy(parent = index, clickable = false, text = name)
            }
            val opened = original.copy(nodes = nodes + close)
            assertEquals(Mode.EXIT, opened.match()?.action)
            val strict = enabled(pkg).withApp(pkg) { it.copy(highConfidence = true, mode = Mode.SHIELD) }
            assertEquals(Mode.SHIELD, engine.inspect(opened,strict)?.action)
            assertNull(engine.inspect(opened,strict.withApp(pkg) { it.copy(allowlisted = true) }))
        }
    }

    @Test fun verticalPlayerWithReturnControlIsDistinctFromMessagePreview() {
        for (pkg in meta) {
            val preview = viewer(pkg,"Reels",false).noNavigation().plus(close)
            assertNull(preview.match())
            val player = preview.copy(nodes = preview.nodes.map {
                if (it.scrollable) it.copy(verticalPaging = true) else it
            })
            assertEquals(Mode.EXIT, player.match()?.action)
            assertEquals(Mode.SHIELD, player.match(Mode.SHIELD)?.action)
            assertNull(player.copy(sensitive = true).match())
            assertNull(player.plus(title("Videos")).match())
            assertNull(player.plus(title("Messages")).match())
            assertNull(player.copy(nodes = player.nodes.filterNot { it.description == "Share" }).match())
            assertNull(player.copy(nodes = player.nodes.filterNot { it.description == "Go back" }).match())
        }
    }

    @Test fun unrelatedScreensDoNotTriggerViewerActions() {
        for (pkg in meta + YouTube.pkg) {
            val tab = if (pkg == YouTube.pkg) "Shorts" else "Reels"
            val s = viewer(pkg,tab,false)
            val horizontal = s.copy(nodes = s.nodes.take(5) + title(tab) + listOf("Like","Comment","Share").mapIndexed { i, name ->
                Element(Box(i*95,412,i*95+65,466), description = name, clickable = true)
            })
            assertNull(horizontal.match(Mode.EXIT))
            assertNull(s.noNavigation().plus(title("I sent you a reel")).match())
            assertNull(s.copy(nodes = s.nodes.take(5), hasReplyField = true).match())
            val opposed = s.noNavigation().copy(nodes = s.noNavigation().nodes.map {
                if (it.description == "Share") it.copy(box = Box(10,500,70,548)) else it
            }).plus(title(tab))
            assertNull(opposed.match())
        }
    }

    @Test fun backIsFollowedByShieldIfViewerPersistsOrReopensQuickly() {
        val guard = ActionGuard()
        val app = Instagram.pkg
        assertEquals(ActionGuard.ExitStep.BACK, guard.exitStep(app,100,false))
        assertEquals(ActionGuard.ExitStep.WAIT, guard.exitStep(app,350,true))
        assertEquals(ActionGuard.ExitStep.SHIELD, guard.exitStep(app,750,false))
        assertEquals(ActionGuard.ExitStep.SHIELD, guard.exitStep(app,5500,false))
        guard.ordinaryScreen(5600)
        guard.ordinaryScreen(6300)
        assertEquals(ActionGuard.ExitStep.BACK, guard.exitStep(app,6400,false))
        guard.ordinaryScreen(6600)
        guard.ordinaryScreen(7300)
        assertEquals(ActionGuard.ExitStep.SHIELD, guard.exitStep(app,7400,false))
    }
}
