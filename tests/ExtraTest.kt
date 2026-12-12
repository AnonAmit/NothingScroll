package dev.nothingscroll.core

import org.junit.Assert.*
import org.junit.Test

class ExtraTest {
    private val engine = Engine()
    private val pkg = "test.reader"
    private val rule = Rule(pkg, "$pkg:id/tab", "Watch*", "", true, false, Mode.SHIELD, 85)
    @Test fun invalidRulesFailOpen() {
        assertTrue(rule.valid())
        for (bad in listOf(
            rule.copy(pkg = "com.android.settings"), rule.copy(id = "foreign.app:id/tab"),
            rule.copy(id = ""), rule.copy(selected = false), rule.copy(action = Mode.HIDE),
            rule.copy(text = "*"), rule.copy(text = "We*ak"), rule.copy(threshold = 96)
        )) assertFalse(bad.valid())
    }
    @Test fun ruleFieldsBelongToOneSelectedNode() {
        val p = enabled(pkg).copy(rules = listOf(rule))
        val s = viewer(pkg)
        val button = Element(Box(10,20,90,80), text = "Watch clips", id = rule.id, selected = true)
        fun hit(vararg nodes: Element) = engine.inspect(s.copy(nodes = nodes.toList()),p)
        assertEquals(Mode.SHIELD,hit(button)?.action)
        assertNull(hit(button.copy(selected = false)))
        assertNull(hit(button.copy(text = ""), button.copy(id = "")))
        assertNull(hit(button.copy(editable = true)))
        assertNull(engine.inspect(s.copy(nodes = listOf(button)), p.withApp(pkg) { it.copy(highConfidence = true) }))
    }
    @Test fun browserRequiresRealHostAddressAndFeed() {
        val p = enabled(Chrome.pkg)
        val s = viewer(Chrome.pkg)
        fun match(url: String, editable: Boolean = true): Hit? {
            val address = Element(Box(20,22,340,72), url, id = "${Chrome.pkg}:id/test_fixture",
                editable = editable, role = "android.widget.EditText")
            return engine.inspect(s.copy(nodes = s.nodes + address), p)
        }
        assertEquals(Mode.EXIT, match("https://www.youtube.com/shorts/123456")?.action)
        assertNotNull(match("instagram.com/reel/a1b2c3/"))
        assertNull(match("https://youtube.com.evil.example/shorts/123456"))
        assertNull(match("https://www.youtube.com/watch?v=shorts"))
        assertNull(match("https://youtube.com/shorts/123456", false))
        assertNull(match("https://evil.example@youtube.com/shorts/123456"))
    }
    @Test fun additionalAppContracts() {
        listOf(Facebook to "Reels", Reddit to "Clips", Snapchat to "Spotlight", Music to "Samples").forEach { (app, tab) ->
            val p = enabled(app.pkg, Mode.SHIELD)
            assertEquals(Mode.SHIELD, engine.inspect(viewer(app.pkg, tab), p)?.action)
            assertNull(engine.inspect(viewer(app.pkg, "Watch"),p))
            assertNull(engine.inspect(viewer(app.pkg, tab, false), p))
        }
        val s = viewer(TikTok.pkg)
        val tab = Element(Box(10,0,180,62), "For You", selected = true, parent = 0)
        val other = Element(Box(185,0,370,62), "Following", parent = 0)
        assertNull(engine.inspect(s.copy(nodes = s.nodes + tab), enabled(s.pkg)))
        assertNotNull(engine.inspect(s.copy(nodes = s.nodes + tab + other), enabled(s.pkg)))
    }
    @Test fun strictGuardProtectsAlternatePaths() {
        val p = enabled().copy(strict = true, authenticate = true)
        assertTrue(p.requiresApproval(p.copy(enabled = false)))
        assertTrue(p.requiresApproval(p.copy(strict = false)))
        assertTrue(p.requiresApproval(p.paused(100L)))
        assertTrue(p.requiresApproval(p.copy(authenticate = false)))
        assertTrue(p.requiresApproval(p.copy(waitSeconds = 5)))
        assertTrue(p.requiresApproval(p.withApp(YouTube.pkg) { it.copy(allowlisted = true) }))
        assertFalse(p.requiresApproval(p.copy(theme = Palette.System)))
        assertFalse(p.paused(1000).requiresApproval(p))
    }
}
