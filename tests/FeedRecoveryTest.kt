package dev.nothingscroll.core

import org.junit.Assert.*
import org.junit.Test

class FeedRecoveryTest {
    private val engine = Engine()
    private val frame = Box(0,0,578,1280)
    private val tab = Box(145,1179,290,1258)
    private fun Screen.hit(mode: Mode = Mode.HIDE) = engine.inspect(this,enabled(pkg,mode))
    private fun cell(box: Box, name: String="", parent: Int=0, selected: Boolean=false) =
        Element(box,description=name,clickable=true,parent=parent,selected=selected)
    private val grid = listOf(
        Box(0,481,287,912), Box(291,481,578,912), Box(0,916,287,1347), Box(291,916,578,1347))
    private val home = Screen(YouTube.pkg,frame,1.6f,listOf(
        Element(frame),
        Element(Box(0,202,578,1179),scrollable=true,parent=0,indexInParent=1),
        cell(Box(0,202,578,453),"Ordinary video",1),
        cell(Box(0,1179,144,1258),"Home",selected=true),
        cell(tab,"Shorts, tab, 2 of 4"),
        cell(Box(291,1179,433,1258),"Create"),
        cell(Box(434,1179,577,1258),"You")
    ) + grid.map { cell(it,parent=1) })
    @Test fun coldStartOnHomeGridWithNoHeadingAndContentUnderTheBar() {
        for (mode in listOf(Mode.HIDE,Mode.ONE)) {
            val hit = requireNotNull(home.hit(mode))
            assertEquals(Mode.HIDE,hit.action)
            assertEquals(tab,hit.mask)
            assertEquals(grid.map { it.copy(bottom=minOf(1179,it.bottom)) },hit.cards)
            assertTrue(hit.cards.none { it.intersects(tab) || it.intersects(home.nodes[2].box) })
            assertEquals(listOf(1),home.homeScrollPath(hit.cards))
        }
        assertNull(home.hit(Mode.EXIT))
        assertNull(home.hit(Mode.SHIELD))
    }
    @Test fun headerlessGridStillNeedsIndependentHomeEvidence() {
        val ambiguous = home.copy(nodes=home.nodes.map { it.copy(selected=false) })
        assertTrue(ambiguous.shortsCards().isEmpty())
        assertTrue(home.copy(nodes=home.nodes.dropLast(2)).shortsCards().isEmpty())
        assertTrue(home.copy(nodes=home.nodes + cell(Box(260,550,328,685))).shortsCards().isEmpty())
        val labels = ambiguous.copy(nodes=ambiguous.nodes.map {
            if (it.box in grid) it.copy(description="Shorts, Video") else it
        })
        assertEquals(4,labels.shortsCards().size)
        assertTrue(labels.copy(sensitive=true).shortsCards().isEmpty())
    }
    @Test fun peersWithWrappedAndNumberedLabelsAreRecognizedButCollisionsAreNot() {
        val page = viewer(Instagram.pkg,"Reels",false)
        val wrapped = page.copy(nodes=page.nodes.map { if (it.description=="Reels") it.copy(description="") else it } +
            Element(Box(120,730,155,767),description="Reels, tab, 2 of 5",parent=3))
        assertEquals(page.nodes[3].box,wrapped.hit()?.mask)
        assertNull(wrapped.copy(nodes=wrapped.nodes+cell(Box(155,733,197,779))).hit())
    }
    @Test fun labeledReelsRowIsHiddenAndScrollableWithoutCoveringRegularPosts() {
        for (pkg in listOf(Instagram.pkg,Facebook.pkg)) {
            val row = listOf(Box(8,396,244,792),Box(250,396,486,792),Box(492,396,728,792))
            val screen = Screen(pkg,frame,1.6f,listOf(
                Element(frame),Element(Box(0,80,578,1179),scrollable=true,parent=0,indexInParent=2),
                cell(Box(0,80,578,310),"Photo",1),
                Element(Box(24,326,175,382),text="Reels",parent=1)
            ) + row.map { cell(it,parent=1) })
            for (mode in listOf(Mode.HIDE,Mode.ONE)) {
                val cards = requireNotNull(screen.hit(mode)).cards
                assertEquals(row.map { it.copy(right=minOf(578,it.right)) },cards)
                assertEquals(listOf(2),screen.homeScrollPath(cards))
            }
            assertNull(screen.hit(Mode.EXIT))
            val posts = screen.copy(nodes=screen.nodes.map { it.copy(text="A post about Reels") })
            assertNull(posts.hit())
            val named = posts.copy(nodes=posts.nodes.map { if (it.box in row) it.copy(description="Reel by creator") else it })
            assertEquals(3,named.hit()?.cards?.size)
        }
    }
    @Test fun inactiveTabAndLargeVerticalPlayerWithBackUseConfiguredAction() {
        val v = viewer(selected=false)
        val s = v.copy(nodes=v.nodes.map { if (it.scrollable) it.copy(verticalPaging=true) else it } +
            cell(Box(8,16,60,62),"Back"))
        for (mode in Mode.entries) assertEquals(if(mode==Mode.HIDE) Mode.EXIT else mode,s.hit(mode)?.action)
        assertNull(v.hit(Mode.EXIT))
        assertNull(s.copy(nodes=s.nodes.dropLast(2)).hit(Mode.EXIT))
        assertNull(s.copy(nodes=s.nodes+Element(Box(60,10,240,60),text="Video player")).hit(Mode.EXIT))
    }
    @Test fun unlabeledSideActionsRequireAppOwnedSemanticsAndAPlayer() {
        val v = viewer(selected=false)
        fun fixture(prefix: String) = v.copy(nodes=v.nodes.take(5) +
            listOf("reaction_like","reaction_dislike","open_comments").mapIndexed { i,name ->
                cell(Box(335,300+i*70,385,350+i*70)).copy(id="$prefix:id/test_$name")
            },activity="fixture.ShortsPlayerActivity")
        assertEquals(Mode.EXIT,fixture(v.pkg).hit(Mode.EXIT)?.action)
        assertNull(fixture("example.other").hit(Mode.EXIT))
        assertNull(fixture(v.pkg).copy(activity="fixture.Main").hit(Mode.EXIT))
        assertNull(fixture(v.pkg).copy(nodes=v.nodes.take(5)).hit(Mode.EXIT))
    }
}
