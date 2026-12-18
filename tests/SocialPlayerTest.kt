package dev.nothingscroll.core

import org.junit.Assert.*
import org.junit.Test

class SocialPlayerTest {
    private val frame = Box(0,0,578,1280)
    private val engine = Engine()
    private fun Screen.hit(mode: Mode = Mode.EXIT) = engine.inspect(this,enabled(pkg,mode))
    private fun cell(b: Box, name: String, selected: Boolean = false) =
        Element(b,description=name,clickable=true,selected=selected,parent=0)

    private val facebookBar = listOf("Reels, tab 1 of 6","Feeds","Friends, 1 request","Marketplace",
        "Notifications","Menu").mapIndexed { i,name -> cell(Box(i*96,128,i*96+94,191),name,i==0) }
    private val snapBar = listOf("Snap Map","Chat, 7 unread","Camera","Stories","Spotlight, tab 5 of 5")
        .mapIndexed { i,name -> cell(Box(25+i*107,1160,125+i*107,1250),name,i==4) }
    private val title = Element(Box(222,83,359,130),text="Spotlight")
    private val fbLabels = listOf("44K likes","810 comments","Share, 483","6.1K saves")
    private val snapLabels = listOf("Add to Favorites","View replies","Repost","Send to")
    private fun buttons(labels: List<String>, y: Int) = labels.mapIndexed { i,label ->
        val top = y+85*i
        cell(Box(507,top,575,top+78),label)
    }
    private fun facebook(labels: List<String> = fbLabels) = Screen(Facebook.pkg,frame,1.6f,
        listOf(Element(frame)) + facebookBar + cell(Box(346,1144,443,1188),"Follow") + buttons(labels,847))
    private fun snap(labels: List<String> = snapLabels) = Screen(Snapchat.pkg,frame,1.6f,
        listOf(Element(frame),title) + snapBar + buttons(labels,664))

    @Test fun playersWithoutScrollableNodeHonorAllModes() {
        for (s in listOf(snap(),facebook())) {
            assertEquals(Mode.EXIT,s.hit()?.action)
            assertEquals(Mode.EXIT,s.hit(Mode.HIDE)?.action)
            assertEquals(Mode.SHIELD,s.hit(Mode.SHIELD)?.action)
            assertEquals(Mode.ONE,s.hit(Mode.ONE)?.action)
            assertEquals(Mode.ONE,s.copy(hasReplyField=true).hit(Mode.ONE)?.action)
            assertNull(s.copy(sensitive=true).hit())
            assertNull(engine.inspect(s,enabled(s.pkg).withApp(s.pkg) { it.copy(allowlisted=true) }))
        }
    }

    @Test fun spotlightWithNoSelectedTabAndNestedButtons() {
        val base = snap().nodes.dropLast(4).map { it.copy(selected=false) }.toMutableList()
        for (n in buttons(snapLabels,664)) {
            val i = base.size
            base += n.copy(description="")
            base += n.copy(parent=i,clickable=false)
        }
        val s = snap().copy(nodes=base)
        assertEquals(Mode.EXIT,s.hit()?.action)
        assertTrue(s.socialPlayer().rail)
        assertNull(s.copy(nodes=base-title).hit())
    }

    @Test fun countsAloneNeedExtraPlayerEvidence() {
        val counts = listOf("12K","38","315","970")
        val snap = snap(counts)
        val fb = facebook(counts)
        assertEquals(Mode.EXIT,snap.hit()?.action)
        assertEquals(Mode.EXIT,fb.hit()?.action)
        assertNull(snap.copy(nodes=snap.nodes-title).hit())
        assertNull(snap.copy(nodes=listOf(Element(frame),title)+buttons(counts,664)).hit())
        assertNull(fb.copy(nodes=fb.nodes.filterNot { it.description=="Follow" }).hit())
        assertNull(snap.copy(nodes=snap.nodes.dropLast(1)).hit())
        assertEquals("count",compactAction("6.1K"))
        assertNull(compactAction("A private caption about Spotlight"))
    }

    @Test fun duplicateSpotlightLabelDoesNotPreventTabHiding() {
        for ((s,expected) in listOf(snap() to snapBar.last(),facebook() to facebookBar.first())) {
            val bare = s.copy(nodes=s.nodes.dropLast(4).map {
                if (it == title) it.copy(clickable=true,parent=0) else it.copy(selected=false)
            })
            assertEquals(expected.box,bare.hit(Mode.HIDE)?.mask)
            assertNull(bare.hit())
            assertNull(bare.copy(nodes=bare.nodes+cell(expected.box,"Other button")).hit(Mode.HIDE))
        }
    }

    @Test fun ordinaryPostsStoriesAndChatNeverActOnLabelsAlone() {
        for (s in listOf(facebook(),snap())) {
            val flat = s.nodes.take(s.nodes.size-4) + s.nodes.takeLast(4).mapIndexed { i,n ->
                n.copy(box=Box(24+117*i,870,96+117*i,945))
            }
            assertNull(s.copy(nodes=flat).hit())
            assertNull(s.copy(nodes=s.nodes.dropLast(4)).hit())
            assertNull(s.copy(nodes=s.nodes.map {
                if (it == title || it.selected) it.copy(text="",description="Stories",selected=true) else it
            }).hit())
            assertNull(s.copy(nodes=s.nodes.map { it.copy(selected=false) }.filterNot { it==title } +
                Element(Box(190,35,399,86),text="Messages")).hit())
        }
        assertNull(facebook().copy(nodes=listOf(Element(frame))+buttons(fbLabels,847)).hit())
        assertNull(snap().copy(nodes=listOf(Element(frame),title,cell(frame,"Photo"))).hit())
    }

    private val center = Box(112,233,478,884)
    private val left = Box(0,233,101,884)
    private val right = Box(489,233,578,884)
    private fun row(boxes: List<Box>): Screen = Screen(Facebook.pkg,frame,1.6f,
        listOf(Element(frame),Element(Box(0,66,578,1250),parent=0,indexInParent=2,scrollable=true),
            cell(Box(15,185,116,224),"Reels").copy(parent=1),
            cell(Box(470,182,509,225),"More options").copy(parent=1),
            cell(Box(0,905,578,1250),"Regular post").copy(parent=1)) +
            boxes.map { cell(it,"").copy(parent=1) })

    @Test fun facebookCarouselClipsPartlyVisibleNeighborsAndSkipsFollowingPost() {
        for (boxes in listOf(listOf(left,center,right),
            listOf(left.copy(x=-265),center,right.copy(right=855)))) {
            val page = row(boxes)
            val hit = requireNotNull(page.hit(Mode.HIDE))
            assertEquals(listOf(left,center,right),hit.cards)
            assertEquals(listOf(2),page.homeScrollPath(hit.cards))
            assertEquals(hit.cards,page.hit(Mode.ONE)?.cards)
            assertTrue(hit.cards.none { it.intersects(page.nodes[4].box) })
            assertNull(page.hit())
            assertNull(page.copy(nodes=page.nodes.drop(3)).hit(Mode.HIDE))
            assertNull(page.copy(nodes=page.nodes+cell(Box(91,300,151,396),"Floating")).hit(Mode.HIDE))
        }
        assertEquals(listOf(center),row(listOf(center)).hit(Mode.HIDE)?.cards)
    }

    @Test fun singleAccessibleCarouselNeedsHeadingAndNoOverlappingControls() {
        val strip = Element(Box(0,233,578,884),scrollable=true,parent=1,indexInParent=3)
        val base = row(emptyList())
        val page = base.copy(nodes=base.nodes+strip)
        assertEquals(listOf(strip.box),page.hit(Mode.HIDE)?.cards)
        assertEquals(listOf(2),page.homeScrollPath(listOf(strip.box)))
        assertNull(page.copy(nodes=page.nodes+cell(Box(13,303,230,387),"Other")).hit(Mode.HIDE))
        assertNull(page.copy(nodes=page.nodes.map {
            if (it.description=="Reels") it.copy(description="Stories") else it
        }).hit(Mode.HIDE))
    }
}
