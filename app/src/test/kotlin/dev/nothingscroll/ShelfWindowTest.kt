package dev.nothingscroll

import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nothingscroll.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowWindowManagerImpl

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp-mdpi")
class ShelfWindowTest {
    @Test fun sameWindowScrollReusesTabAndCardWindowsThenRemovesOnlyDepartedCards() {
        val controller = Robolectric.buildService(ScrollService::class.java).create()
        val service = controller.get()
        val overlay = Overlay(service)
        try {
            val manager = Shadow.extract<ShadowWindowManagerImpl>(service.getSystemService(WindowManager::class.java))
            val page = Screen(YouTube.pkg,Box(0,0,400,800),1f,emptyList(),windowId=7)
            val tab = Box(100,720,180,780)
            var failure = false
            var swipedAt = 0
            fun show(y: Int, nav: Box = tab) {
                val cards = if (y < 0) emptyList() else listOf(Box(0,y,195,y+285),Box(200,y,395,y+285))
                overlay.show(page, Hit(96,"Shorts navigation",Mode.HIDE,nav,cards),
                    Policy(), {}, {}, {}, { swipedAt = y }, {}, { failure = true })
            }
            show(300)
            val first = manager.views.toList()
            assertFalse(failure)
            assertEquals(3,first.size)
            show(110)
            assertFalse(failure)
            assertEquals(first, manager.views)
            val covers = first.filterIsInstance<ShelfCover>()
            assertEquals(2,covers.size)
            for (cover in covers) assertEquals(110,(cover.layoutParams as WindowManager.LayoutParams).y)
            covers.first().scroll(true)
            assertEquals(110,swipedAt)
            val originalTab = first.filterIsInstance<TabCover>().single()
            show(-1, Box(100,728,180,788))
            assertEquals(first.filterNot { it is ShelfCover },manager.views)
            assertSame(originalTab, manager.views.single())
            assertEquals(728, (originalTab.layoutParams as WindowManager.LayoutParams).y)
            overlay.remove()
            assertTrue(manager.views.isEmpty())
        } finally {
            overlay.remove()
            controller.destroy()
        }
    }
}
