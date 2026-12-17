package dev.nothingscroll.core

import org.junit.Assert.*
import org.junit.Test

class OneClipTest {
    private val engine = Engine()
    private val one = enabled(mode = Mode.ONE)
    private val frame = Box(0,0,578,1280)
    private val shortTab = Box(145,1179,289,1258)
    private val first = Box(0,477,286,907)
    private val second = Box(291,477,578,907)
    private val third = Box(0,912,286,1179)
    private val fourth = Box(291,912,578,1179)
    private val visible = listOf(first,second,third,fourth)

    // Same geometry as a portrait Home page with a partly clipped lower row.
    private fun home(): Screen {
        val nodes = listOf(
            Element(frame),
            Element(Box(0,66,578,1179), parent=0, scrollable=true, indexInParent=3),
            Element(Box(0,70,578,375), description="Ordinary video", clickable=true, parent=1),
            Element(Box(20,415,157,463), text="Shorts", parent=1),
            Element(Box(499,415,563,465), description="More options", clickable=true, parent=1)
        ) + visible.map { Element(it, clickable=true, parent=1) } + listOf(
            Element(Box(0,1179,144,1258), clickable=true, description="Home", selected=true, parent=0),
            Element(shortTab, clickable=true, description="Shorts", parent=0),
            Element(Box(290,1179,434,1258), clickable=true, description="Create", parent=0)
        )
        return Screen(YouTube.pkg,frame,1.6f,nodes)
    }

    @Test fun coversOnlyShortsCardsAndTabAndKeepsHomeScrollable() {
        val s = home()
        for (mode in listOf(Mode.HIDE,Mode.ONE)) {
            val hit = requireNotNull(engine.inspect(s, one.copy(mode=mode)))
            assertEquals(Mode.HIDE,hit.action)
            assertEquals(shortTab,hit.mask)
            assertEquals(visible,hit.cards)
            assertTrue(hit.cards.none { it.intersects(s.nodes[2].box) || it.intersects(shortTab) })
            assertEquals(listOf(3),s.homeScrollPath(hit.cards))
        }
        assertNull(engine.inspect(s,one.copy(mode=Mode.EXIT)))
        assertNull(engine.inspect(s,one.withApp(YouTube.pkg) { it.copy(allowlisted=true) }))
    }

    @Test fun clippedRowCannotCoverNavigationAndShelfWorksWhenTabIsAbsent() {
        val s = home()
        val beyond = s.copy(nodes=s.nodes.map { node ->
            if (node.box in listOf(third,fourth)) node.copy(box=node.box.copy(bottom=1342)) else node
        })
        assertEquals(visible,beyond.shortsCards())
        val noTab = s.copy(nodes=s.nodes.dropLast(3))
        val hit = requireNotNull(engine.inspect(noTab,one))
        assertNull(hit.mask)
        assertEquals(visible,hit.cards)
    }

    @Test fun ambiguousGeometryAndExpiredLayoutFailOpen() {
        val s = home()
        fun without(n:Int) = s.copy(nodes=s.nodes.filterIndexed { i,_ -> i!=n })
        assertTrue(without(3).shortsCards().isEmpty())
        assertTrue(without(5).shortsCards().isEmpty())
        assertNull(without(3).homeScrollPath(visible))
        val floating = Element(Box(255,544,343,603),clickable=true)
        assertTrue(s.copy(nodes=s.nodes+floating).shortsCards().isEmpty())
        assertTrue(s.copy(sensitive=true).shortsCards().isEmpty())
        assertTrue(s.copy(pkg=Instagram.pkg).shortsCards().isEmpty())
        assertTrue(s.copy(nodes=s.nodes.map {
            if (it.text == "Shorts") it.copy(text="A video about Shorts") else it
        }).shortsCards().isEmpty())
    }

    @Test fun sharedViewerLocksButHomeOriginExits() {
        for (pkg in listOf(YouTube.pkg,Instagram.pkg,Facebook.pkg)) {
            val label = if (pkg == YouTube.pkg) "Shorts" else "Reels"
            val screen = viewer(pkg,label,false)
            val asked = enabled(pkg,Mode.ONE)
            val direct = screen.copy(nodes=screen.nodes + Element(Box(50,30,190,70),text=label))
            assertEquals(Mode.ONE,engine.inspect(direct,asked)?.action)
            assertEquals(Mode.ONE,engine.inspect(direct.copy(hasReplyField=true),asked)?.action)
            assertEquals(Mode.HIDE,engine.inspect(screen,asked)?.action)
            assertEquals(Mode.SHIELD,engine.inspect(direct,asked.withApp(pkg) { it.copy(mode=Mode.SHIELD) })?.action)
            assertEquals(Mode.EXIT,engine.inspect(direct,asked.withApp(pkg) { it.copy(mode=Mode.HIDE) })?.action)
            if (pkg == YouTube.pkg) assertEquals(Mode.EXIT,engine.inspect(direct.copy(fromShortsShelf=true),asked)?.action)
        }
    }

    @Test fun shortTapNeedsAnIndependentPlayerSignal() {
        val v = viewer(selected=false)
        val minimal = v.copy(nodes=v.nodes.dropLast(1).map {
            if (it.scrollable) it.copy(verticalPaging=true) else it
        } + Element(Box(10,10,50,50),description="Back",clickable=true))
        assertEquals(Mode.HIDE,engine.inspect(minimal,one)?.action)
        assertEquals(Mode.EXIT,engine.inspect(minimal.copy(fromShortsShelf=true),one)?.action)
        assertNull(engine.inspect(home().copy(fromShortsShelf=true),one.copy(mode=Mode.EXIT)))
        assertFalse(Rule("dev.reader","dev.reader:id/video","video","",true,false,Mode.ONE,85).valid())
    }
}
