package dev.nothingscroll.core

import org.junit.Assert.*
import org.junit.Test

class ShortsScrollTest {
    private val frame = Box(0,0,578,1280)
    private val tab = Box(145,1179,289,1258)
    private val policy = enabled(mode = Mode.ONE)
    private val engine = Engine()
    private val shelf = ShortsShelf()
    private fun home(dy: Int = 0, title: Boolean = dy == 0, keys: Int? = 100): Screen {
        val nodes = mutableListOf(
            Element(frame),
            Element(Box(0,66,578,1179), parent = 0, scrollable = true, indexInParent = 2),
            Element(Box(0,1179,144,1258), clickable=true, description="Home", selected=true, parent=0),
            Element(tab, clickable=true, description="Shorts", parent=0),
            Element(Box(290,1179,434,1258), clickable=true, description="Create", parent=0)
        )
        if (title) nodes += Element(Box(22,277-dy,112,306-dy), text="Shorts", parent=1)
        for (i in 0..3) {
            val y = 330 + (i / 2) * 436 - dy
            if (y + 431 <= 66) continue
            val b = if (i%2 == 0) Box(0,y,286,y+431) else Box(291,y,578,y+431)
            nodes += Element(b, clickable=true, parent=1, nodeKey=keys?.plus(i))
        }
        if (dy > 40) nodes += Element(Box(0,1202-dy,578,1460-dy), clickable=true,
            description="Ordinary video", parent=1)
        return Screen(YouTube.pkg,frame,1.6f,nodes,windowId=7)
    }

    private fun player() = Screen(YouTube.pkg,frame,1.6f,listOf(
        Element(frame, verticalPaging=true),
        Element(Box(20,90,88,160), clickable=true, description="Back"),
        Element(Box(475,480,566,556), clickable=true, description="Like"),
        Element(Box(475,640,566,716), clickable=true, description="Comments")
    ),windowId=7)

    @Test fun scrollPastHeadingAndKeepClippedPairsAndTabInBothModes() {
        for (mode in listOf(Mode.HIDE, Mode.ONE)) {
            shelf.reset()
            val initial = home()
            assertEquals(4, initial.shortsCards().size)
            shelf.observe(initial)
            assertTrue(shelf.scroll(7, 0, 100))
            assertTrue(shelf.scroll(7, 380, 108))
            val raw = home(380)
            assertTrue(raw.shortsCards().isEmpty())
            val page = shelf.resolve(raw, 126)
            val hit = requireNotNull(engine.inspect(page, policy.copy(mode=mode)))
            assertEquals(tab, hit.mask)
            assertEquals(listOf(Box(0,66,286,381), Box(291,66,578,381),
                Box(0,386,286,817), Box(291,386,578,817)),hit.cards)
            assertTrue(hit.cards.none { it.intersects(raw.nodes.last().box) })
            assertEquals(listOf(2),page.homeScrollPath(hit.cards))
            shelf.observe(page, hit.cards, 126)
            // A settled shelf remains covered even after the transient origin hint expires.
            assertEquals(hit.cards,shelf.resolve(raw, 1900).shortsCards())
            assertTrue(shelf.scroll(7, 420, 2110))
            val last = shelf.resolve(home(800), 2150)
            assertEquals(listOf(Box(0,66,286,397),Box(291,66,578,397)),last.shortsCards())
            assertEquals(listOf(2),last.homeScrollPath(last.shortsCards()))
            shelf.observe(last, now=2150)
            assertTrue(shelf.scroll(7, -420, 2190))
            assertEquals(hit.cards, shelf.resolve(raw,2210).shortsCards())
            assertTrue(shelf.resolve(home(1150), 2230).shortsCards().isEmpty())
        }
    }

    @Test fun immediateTapOnMovedCardEvenWithDetachedSourceRequiresIndependentViewerEvidence() {
        for (tap in listOf(Box(291,386,578,817),null)) {
            shelf.observe(home())
            shelf.scroll(7, 380, 100)
            shelf.missing(105)
            shelf.tap(7, tap, 110)
            val page = shelf.resolve(player(), 180)
            assertTrue(page.fromShortsShelf)
            assertEquals(Mode.EXIT,engine.inspect(page,policy)?.action)
            assertNull(engine.inspect(page.copy(nodes=page.nodes.dropLast(1)),policy))
            assertNull(engine.inspect(shelf.resolve(player(), 2000),policy))
            shelf.reset()
        }
    }

    @Test fun noClickEventCanStillProtectAViewerDuringScrollButOrdinaryTapClearsHint() {
        shelf.observe(home())
        shelf.scroll(7, 380, 10)
        assertEquals(Mode.EXIT,engine.inspect(shelf.resolve(player(),70),policy)?.action)
        val page = home(380)
        shelf.tap(7,page.nodes.last().box,75)
        assertFalse(shelf.resolve(player(),80).fromShortsShelf)
        assertEquals(Mode.HIDE,engine.inspect(shelf.resolve(page,90),policy)?.action)
    }

    @Test fun unrelatedContentAndOtherWindowsCannotInheritMasks() {
        shelf.observe(home())
        shelf.scroll(7, 0, 10)
        assertTrue(shelf.resolve(home(380,keys=700),15).shortsCards().isEmpty())
        val raw = home(380)
        val obstructed = raw.copy(nodes=raw.nodes+Element(Box(249,80,341,814),clickable=true))
        assertTrue(shelf.resolve(obstructed, 16).shortsCards().isEmpty())
        assertTrue(shelf.resolve(raw.copy(windowId=8), 30).shortsCards().isEmpty())
        assertFalse(shelf.watching(7))
        assertFalse(shelf.resolve(player(), 40).fromShortsShelf)
        shelf.observe(home())
        shelf.scroll(7, 380, 50)
        assertTrue(shelf.resolve(raw.copy(sensitive=true), 60).shortsCards().isEmpty())
        assertTrue(shelf.resolve(raw, 70).shortsCards().isEmpty())
    }

    @Test fun toolbarIsExcludedAndBackRestoresAHeaderlessShelf() {
        shelf.observe(home())
        shelf.scroll(7,380,100)
        val raw = home(380)
        val toolbar = Element(Box(14,78,99,165),clickable=true,parent=0)
        val moved = raw.copy(nodes=raw.nodes + toolbar)
        val page = shelf.resolve(moved,115)
        assertEquals(165, page.shortsCards().first().y)
        assertTrue(page.shortsCards().none { it.intersects(toolbar.box) })
        shelf.observe(page,now=115)
        shelf.tap(7,null,125)
        val incoming = player()
        val actions = incoming.nodes.take(2) + incoming.nodes[2].copy(description="I like this video") +
            incoming.nodes[3].copy(description="I dislike this video")
        assertEquals(Mode.EXIT,engine.inspect(shelf.resolve(incoming.copy(nodes=actions),200),policy)?.action)
        shelf.opened(200)
        val returned = shelf.resolve(moved, 700)
        shelf.returned()
        shelf.observe(returned, now=700)
        assertEquals(page.shortsCards(),returned.shortsCards())
        assertFalse(shelf.resolve(player(),720).fromShortsShelf)
    }

    @Test fun repeatedScrollingOnAnOrdinaryListDoesNotExtendAMissingShelf() {
        shelf.observe(home())
        shelf.scroll(7, 80, 100)
        shelf.missing(160)
        shelf.scroll(7, 80, 600)
        assertFalse(shelf.scroll(7, 80, 1100))
        assertFalse(shelf.resolve(player(),1120).fromShortsShelf)
    }

    @Test fun successiveSwipesInBothDirectionsStayWithinVisibleCardEdges() {
        val offsets = (275..1090 step 7).toList()
        shelf.observe(home())
        var last = 0
        for ((i,dy) in (offsets + offsets.reversed()).withIndex()) {
            val now = 100L * (i + 1)
            assertTrue(shelf.scroll(7,dy-last,now))
            val raw = home(dy)
            val page = shelf.resolve(raw, now+40)
            val expected = raw.nodes.filter { it.nodeKey != null }.map { it.box }
                .map { it.copy(y=maxOf(66,it.y), bottom=minOf(1179,it.bottom)) }
                .filter { it.height >= 26 }
            assertEquals("offset $dy after $last",expected,page.shortsCards())
            shelf.observe(page,now=now+40)
            last = dy
        }
    }

    @Test fun motionAloneCannotPaintAndMissingRowsExpire() {
        shelf.observe(home(keys=null))
        shelf.scroll(7,380,100)
        val moved = home(380,keys=null)
        val blank = moved.copy(nodes=moved.nodes.take(5))
        assertTrue(shelf.resolve(blank, 200).shortsCards().isEmpty())
        shelf.observe(blank, now=200)
        assertTrue(shelf.resolve(moved, 260).shortsCards().isNotEmpty())
        shelf.observe(blank, now=1200)
        assertFalse(shelf.watching(7))
        assertTrue(shelf.resolve(moved,1300).shortsCards().isEmpty())
    }
}
