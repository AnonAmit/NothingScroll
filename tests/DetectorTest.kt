package dev.nothingscroll.core

import org.junit.Assert.*
import org.junit.Test

internal fun viewer(pkg: String = YouTube.pkg, title: String = "Shorts", selected: Boolean = true): Screen {
    val frame = Box(0, 0, 400, 800)
    fun cell(x: Int, label: String, active: Boolean = false) =
        Element(Box(x,720,x+80,780), description = label, clickable = true, selected = active, parent = 0)
    fun action(y: Int, label: String) =
        Element(Box(330,y,390,y+48), description = label, clickable = true, parent = 1)
    return Screen(pkg, frame, 1f, listOf(
        Element(frame), Element(Box(0,40,400,715), scrollable = true),
        cell(10,"Home"), cell(100,title,selected), cell(190,"Profile"),
        action(310,"Like"), action(410,"Comments"), action(500,"Share")
    ))
}

internal fun enabled(pkg: String = YouTube.pkg, mode: Mode = Mode.EXIT) =
    Policy(consent = true, apps = mapOf(pkg to Profile(enabled = true)), mode = mode)

class DetectorTest {
    private val engine = Engine()
    @Test fun selectedTabAndRailAndPager() {
        assertEquals(Mode.EXIT, engine.inspect(viewer(), enabled())?.action)
        assertEquals(98, engine.inspect(viewer(Instagram.pkg,"Reels"), enabled(Instagram.pkg))?.confidence)
    }
    @Test fun missingEvidencePasses() {
        val screen = viewer()
        for (i in listOf(1,3,5,6,7)) {
            assertNull(engine.inspect(screen.copy(nodes = screen.nodes.filterIndexed { n, _ -> i != n }), enabled()))
        }
        assertNull(engine.inspect(screen.copy(sensitive = true), enabled()))
        assertNull(engine.inspect(viewer(selected = false), enabled()))
        assertNull(engine.inspect(screen.copy(nodes = emptyList()), enabled()))
    }
    @Test fun messagesAndSearchResultsPass() {
        val labels = listOf("Shorts", "Try these Reels", "Reels", "YouTube Shorts", "Search Shorts")
        for (pkg in listOf(Instagram.pkg, YouTube.pkg)) {
            val nodes = labels.map { Element(Box(30,20,100,50), text = it) }
            assertNull(engine.inspect(Screen(pkg,Box(0,0,400,800),1f,nodes), enabled(pkg)))
        }
    }
    @Test fun packageAndAllowlist() {
        assertNull(engine.inspect(viewer(), enabled(Instagram.pkg)))
        assertNull(engine.inspect(viewer(), enabled().withApp(YouTube.pkg) { it.copy(allowlisted = true) }))
        assertNull(engine.inspect(viewer(), enabled().withApp(YouTube.pkg) { it.copy(enabled = false) }))
        assertNull(engine.inspect(viewer("example.fake"), enabled("example.fake")))
        assertFalse(eligible("com.android.settings"))
        assertFalse(eligible("dev.nothingscroll"))
    }
    @Test fun maskRequiresExactNonOverlappingBounds() {
        val s = viewer(selected = false)
        val p = enabled(mode = Mode.HIDE)
        assertEquals(Box(100,720,180,780), engine.inspect(s,p)?.mask)
        assertNull(engine.inspect(s.copy(frame = Box(0,0,400,750)),p))
        val collision = Element(Box(170,750,200,780), clickable = true)
        assertNull(engine.inspect(s.copy(nodes = s.nodes + collision),p))
        assertNull(engine.inspect(s.copy(density = 4f), p))
        assertNull(engine.inspect(s.copy(nodes = s.nodes + s.nodes[3]),p))
    }
    @Test fun duplicateEventsAndLoopProtection() {
        val events = EventGate()
        assertTrue(events.accept(4,0))
        assertFalse(events.accept(4,10))
        assertTrue(events.accept(4,200))
        val actions = ActionGuard()
        assertTrue(actions.claim("app", 100))
        assertFalse(actions.claim("app", 8100))
        actions.ordinaryScreen(8200)
        assertFalse(actions.claim("app", 8400))
        actions.ordinaryScreen(8500)
        actions.ordinaryScreen(9500)
        assertTrue(actions.claim("app", 9600))
        assertFalse(actions.claim("other", 9700))
    }
}
