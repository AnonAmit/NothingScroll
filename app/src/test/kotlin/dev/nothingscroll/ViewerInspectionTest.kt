package dev.nothingscroll

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nothingscroll.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAccessibilityNodeInfo
import org.robolectric.shadows.ShadowAccessibilityService
import org.robolectric.shadows.ShadowAccessibilityWindowInfo

/** Exercise the Android adapter with synthetic accessible controls, without reading any other app. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp-mdpi")
@Suppress("DEPRECATION")
class ViewerInspectionTest {
    private fun node(pkg: String, box: Rect, label: String = "") =
        AccessibilityNodeInfo.obtain().apply {
            packageName = pkg
            className = "android.view.View"
            isVisibleToUser = true
            isEnabled = true
            setBoundsInScreen(box)
            contentDescription = label
        }

    private fun AccessibilityNodeInfo.child(other: AccessibilityNodeInfo) {
        Shadow.extract<ShadowAccessibilityNodeInfo>(this).addChild(other)
    }

    @Test fun readViewerWhileOmittingInactiveReplyFieldAndSkippingPrivateWindows() {
        val controller = Robolectric.buildService(ScrollService::class.java).create()
        try {
            val service = controller.get()
            val adapter = Inspector(service)
            val access = Shadow.extract<ShadowAccessibilityService>(service)
            val frame = Rect(0,0,400,800)
            val window = AccessibilityWindowInfo.obtain()
            Shadow.extract<ShadowAccessibilityWindowInfo>(window).apply {
                setType(AccessibilityWindowInfo.TYPE_APPLICATION)
                setBoundsInScreen(frame)
                setActive(true)
                setFocused(true)
                setId(7)
            }
            access.setWindows(listOf(window))
            for (pkg in listOf(Instagram.pkg, Facebook.pkg, YouTube.pkg)) {
                val root = node(pkg, frame)
                Shadow.extract<ShadowAccessibilityNodeInfo>(root).setAccessibilityWindowInfo(window)
                access.setRootInActiveWindow(root)
                root.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN)
                root.child(node(pkg, Rect(10,30,50,70),"Back").apply { isClickable = true })
                val labels = if (pkg == YouTube.pkg) listOf("Like", "Dislike", "Comments", "Share")
                    else listOf("Like", "Comments", "Share")
                for ((index,label) in labels.withIndex()) {
                    val top = 300 + 70*index
                    val box = Rect(332,top,388,top+48)
                    val button = node(pkg,box).apply { addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK) }
                    button.child(node(pkg,box,label))
                    root.child(button)
                }
                val reply = node(pkg,Rect(20,710,380,770),"Private input").apply {
                    isEditable = true
                    text = "Private value"
                }
                if (pkg != YouTube.pkg) root.child(reply)
                fun read(activity: String = "") = adapter.read(setOf(pkg), activity)
                val snapshot = requireNotNull(read())
                assertTrue(snapshot.nodes.first().verticalPaging)
                assertEquals(pkg != YouTube.pkg, snapshot.hasReplyField)
                assertTrue(snapshot.nodes.none { it.editable || it.text.contains("Private") ||
                    it.description.contains("Private") })
                val policy = Policy(consent = true, mode = Mode.HIDE, apps = mapOf(pkg to Profile(true)))
                assertEquals(Mode.EXIT, Engine().inspect(snapshot, policy)?.action)
                assertNull(read("DirectMessageActivity"))
                assertNull(adapter.read(setOf(Reddit.pkg), ""))
                if (pkg == YouTube.pkg) root.child(reply)
                reply.isFocused = true
                assertNull(read())
                reply.isFocused = false
                reply.isPassword = true
                assertNull(read())
            }
        } finally {
            controller.destroy()
        }
    }

    @Test fun midPagePlainHeadingAndPartialRowReachTheEngine() {
        val controller = Robolectric.buildService(ScrollService::class.java).create()
        try {
            val service = controller.get()
            val adapter = Inspector(service)
            val access = Shadow.extract<ShadowAccessibilityService>(service)
            val frame = Rect(0,0,400,800)
            val window = AccessibilityWindowInfo.obtain()
            Shadow.extract<ShadowAccessibilityWindowInfo>(window).apply {
                setType(AccessibilityWindowInfo.TYPE_APPLICATION)
                setBoundsInScreen(frame)
                setActive(true)
                setFocused(true)
                setId(9)
            }
            access.setWindows(listOf(window))
            val root = node(YouTube.pkg,frame).apply {
                isScrollable = true
                addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
            }
            val rootInfo = Shadow.extract<ShadowAccessibilityNodeInfo>(root)
            rootInfo.setAccessibilityWindowInfo(window)
            access.setRootInActiveWindow(root)
            root.child(node(YouTube.pkg,Rect(4,190,320,220)).apply { text = "Ordinary body" })
            root.child(node(YouTube.pkg,Rect(15,251,98,286)).apply { text = "Shorts" })
            for (x in listOf(0,202)) {
                root.child(node(YouTube.pkg,Rect(x,296,x+198,571)).apply { isClickable = true })
                root.child(node(YouTube.pkg,Rect(x,574,x+198,800)).apply { isClickable = true })
            }
            val snapshot = requireNotNull(adapter.read(setOf(YouTube.pkg),""))
            assertFalse(snapshot.nodes.any { it.text == "Ordinary body" })
            assertEquals("Shorts",snapshot.nodes[2].text)
            val policy = Policy(consent=true, mode=Mode.ONE, apps=mapOf(YouTube.pkg to Profile(true)))
            val hit = requireNotNull(Engine().inspect(snapshot,policy))
            assertEquals(4,hit.cards.size)
            assertNull(hit.mask)
            assertTrue(rootInfo.performedActions.isEmpty())
            adapter.scrollHome(snapshot,hit.cards,true)
            assertEquals(listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD),rootInfo.performedActions)
            assertFalse(adapter.scrollHome(snapshot,hit.cards.drop(1),true))
            assertEquals(1,rootInfo.performedActions.size)
        } finally {
            controller.destroy()
        }
    }

    @Test fun reelHeadingAndNestedTabLabelAreDetectedFromAndroidNodes() {
        val controller = Robolectric.buildService(ScrollService::class.java).create()
        try {
            val service = controller.get()
            val adapter = Inspector(service)
            val access = Shadow.extract<ShadowAccessibilityService>(service)
            val frame = Rect(0,0,400,800)
            val window = AccessibilityWindowInfo.obtain()
            Shadow.extract<ShadowAccessibilityWindowInfo>(window).apply {
                setType(AccessibilityWindowInfo.TYPE_APPLICATION)
                setBoundsInScreen(frame)
                setActive(true)
                setFocused(true)
                setId(11)
            }
            access.setWindows(listOf(window))
            for (pkg in listOf(Instagram.pkg,Facebook.pkg)) {
                val root = node(pkg,frame).apply {
                    isScrollable = true
                    addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
                }
                val info = Shadow.extract<ShadowAccessibilityNodeInfo>(root)
                info.setAccessibilityWindowInfo(window)
                access.setRootInActiveWindow(root)
                root.child(node(pkg,Rect(12,245,85,278)).apply { text = "Reels" })
                for (x in listOf(8,180)) root.child(node(pkg,Rect(x,284,x+165,546)).apply { isClickable=true })
                for ((i,label) in listOf("Home","Reels, tab, 2 of 3","Search").withIndex()) {
                    val x = i * 100
                    val cell = node(pkg,Rect(x,720,x+90,782)).apply { isClickable=true }
                    cell.child(node(pkg,Rect(x+27,735,x+63,771),label))
                    root.child(cell)
                }
                val screen = requireNotNull(adapter.read(setOf(pkg),""))
                val policy = Policy(consent=true,mode=Mode.HIDE,apps=mapOf(pkg to Profile(true)))
                val hit = requireNotNull(Engine().inspect(screen,policy))
                assertEquals(Box(100,720,190,782),hit.mask)
                assertEquals(2,hit.cards.size)
                adapter.scrollHome(screen,hit.cards,true)
                assertEquals(listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD),info.performedActions)
                assertNull(adapter.read(setOf(pkg),"DirectMessageActivity"))
            }
        } finally {
            controller.destroy()
        }
    }

    @Test fun youtubeInspectionToServiceSendsOnlyOneBackForRepeatedPlayerFrames() {
        val controller = Robolectric.buildService(ScrollService::class.java).create()
        try {
            val service = controller.get()
            val adapter = Inspector(service)
            val access = Shadow.extract<ShadowAccessibilityService>(service)
            val frame = Rect(0,0,400,800)
            val window = AccessibilityWindowInfo.obtain()
            Shadow.extract<ShadowAccessibilityWindowInfo>(window).apply {
                setType(AccessibilityWindowInfo.TYPE_APPLICATION)
                setBoundsInScreen(frame)
                setActive(true)
                setFocused(true)
                setId(15)
            }
            access.setWindows(listOf(window))
            val root = node(YouTube.pkg,frame)
            Shadow.extract<ShadowAccessibilityNodeInfo>(root).setAccessibilityWindowInfo(window)
            access.setRootInActiveWindow(root)
            root.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN)
            root.child(node(YouTube.pkg,Rect(8,16,52,60),"Back").apply { isClickable=true })
            for ((i,label) in listOf("Like","Comments","Share").withIndex()) {
                root.child(node(YouTube.pkg,Rect(330,292+i*84,390,352+i*84),label).apply { isClickable=true })
            }
            // Seed the app's own in-memory test session. No device permissions
            // or Android settings are changed by a host test.
            val policy = Policy(consent=true,mode=Mode.EXIT,apps=mapOf(YouTube.pkg to Profile(true)))
            val type = ScrollService::class.java
            type.getDeclaredField("policy").apply { isAccessible=true }.set(service,policy)
            val session = type.getDeclaredField("session").apply { isAccessible=true }
                .get(service) as InspectionSession
            session.connect()
            session.apply(policy,java.time.ZonedDateTime.now())
            val screen = requireNotNull(adapter.read(session.targets,""))
            val evaluate = type.getDeclaredMethod("evaluate",Screen::class.java).apply { isAccessible=true }
            evaluate.invoke(service,screen.copy(windowId=55))
            assertTrue(access.globalActionsPerformed.isEmpty())
            repeat(3) { evaluate.invoke(service,screen) }
            assertEquals(listOf(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK),
                access.globalActionsPerformed)
        } finally {
            controller.destroy()
        }
    }

    @Test fun facebookAndSnapchatExposeDifferentHeadersAndCountOnlyControls() {
        val controller = Robolectric.buildService(ScrollService::class.java).create()
        try {
            val service = controller.get()
            val access = Shadow.extract<ShadowAccessibilityService>(service)
            val adapter = Inspector(service)
            val frame = Rect(0,0,400,800)
            val window = AccessibilityWindowInfo.obtain()
            Shadow.extract<ShadowAccessibilityWindowInfo>(window).apply {
                setType(AccessibilityWindowInfo.TYPE_APPLICATION)
                setBoundsInScreen(frame)
                setActive(true)
                setFocused(true)
                setId(18)
            }
            access.setWindows(listOf(window))
            for (pkg in listOf(Facebook.pkg,Snapchat.pkg)) {
                val snap = pkg == Snapchat.pkg
                val root = node(pkg,frame)
                Shadow.extract<ShadowAccessibilityNodeInfo>(root).setAccessibilityWindowInfo(window)
                access.setRootInActiveWindow(root)
                val names = if (snap) listOf("Snap Map","Chat","Camera","Stories","Spotlight")
                    else listOf("Reels","Friends","Marketplace","Notifications","Menu")
                for ((index,name) in names.withIndex()) {
                    val x = index*80
                    val y = if (snap) 728 else 72
                    val button = node(pkg,Rect(x,y,x+77,y+48),name).apply {
                        isSelected = index == if (snap) 4 else 0
                        addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
                    }
                    root.child(button)
                }
                if (snap) root.child(node(pkg,Rect(142,35,258,74),"Spotlight"))
                else root.child(node(pkg,Rect(214,706,291,741),"Follow").apply { isClickable=true })
                val start = if (snap) 425 else 532
                for ((i,count) in listOf("11K","234","9","88").withIndex()) {
                    val y = start+53*i
                    root.child(node(pkg,Rect(359,y,397,y+24)).apply { text = count })
                }
                root.child(node(pkg,Rect(358,301,395,329),"Private body"))
                val value = requireNotNull(adapter.read(setOf(pkg),""))
                assertEquals(4,value.nodes.count { it.text == "count" })
                assertFalse(value.nodes.any { "Private" in it.description || "11K" in it.text })
                val policy = Policy(consent=true,mode=Mode.EXIT,apps=mapOf(pkg to Profile(true)))
                assertEquals(Mode.EXIT,Engine().inspect(value,policy)?.action)
                CompatibilityCheck.start(pkg,10)
                CompatibilityCheck.inspectClues(value,20)
                val observations = requireNotNull(CompatibilityCheck.result.value).signals
                assertTrue(CompatibilityCheck.Signal.CONTROLS in observations)
                assertTrue((if (snap) CompatibilityCheck.Signal.SPOTLIGHT else CompatibilityCheck.Signal.REELS) in observations)
                assertNull(adapter.read(setOf(pkg),"ChatRoomActivity"))
            }
        } finally {
            CompatibilityCheck.clear()
            controller.destroy()
        }
    }

    @Test fun facebookMergedCarouselScrollsItsParentAndPreservesTheNextPost() {
        val controller = Robolectric.buildService(ScrollService::class.java).create()
        try {
            val service = controller.get()
            val access = Shadow.extract<ShadowAccessibilityService>(service)
            val inspector = Inspector(service)
            val frame = Rect(0,0,400,800)
            val window = AccessibilityWindowInfo.obtain()
            Shadow.extract<ShadowAccessibilityWindowInfo>(window).apply {
                setType(AccessibilityWindowInfo.TYPE_APPLICATION)
                setBoundsInScreen(frame)
                setActive(true)
                setFocused(true)
                setId(19)
            }
            access.setWindows(listOf(window))
            val pkg = Facebook.pkg
            val root = node(pkg,frame).apply {
                isScrollable=true
                addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
            }
            val info = Shadow.extract<ShadowAccessibilityNodeInfo>(root)
            info.setAccessibilityWindowInfo(window)
            access.setRootInActiveWindow(root)
            root.child(node(pkg,Rect(12,168,95,200),"Reels").apply { isClickable=true })
            val strip = node(pkg,Rect(0,208,400,650)).apply { isScrollable=true }
            root.child(strip)
            root.child(node(pkg,Rect(0,665,400,800),"Next post").apply { isClickable=true })
            val screen = requireNotNull(inspector.read(setOf(pkg),""))
            val policy = Policy(consent=true,mode=Mode.HIDE,apps=mapOf(pkg to Profile(true)))
            val hit = requireNotNull(Engine().inspect(screen,policy))
            assertEquals(listOf(Box(0,208,400,650)),hit.cards)
            inspector.scrollHome(screen,hit.cards,true)
            assertEquals(listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD),info.performedActions)
            assertTrue(Shadow.extract<ShadowAccessibilityNodeInfo>(strip).performedActions.isEmpty())
        } finally {
            controller.destroy()
        }
    }
}
