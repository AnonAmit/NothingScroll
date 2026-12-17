package dev.nothingscroll

import android.content.Context
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nothingscroll.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp-mdpi")
class ClipTouchTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private fun gesture(view: View, vararg ys: Float) {
        view.measure(View.MeasureSpec.makeMeasureSpec(400,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800,View.MeasureSpec.EXACTLY))
        view.layout(0,0,400,800)
        ys.forEachIndexed { i,y ->
            val type = when (i) {
                0 -> MotionEvent.ACTION_DOWN
                ys.lastIndex -> MotionEvent.ACTION_UP
                else -> MotionEvent.ACTION_MOVE
            }
            val event = MotionEvent.obtain(0L, 50L*i, type, 175f, y, 0)
            try { assertTrue(view.dispatchTouchEvent(event)) } finally { event.recycle() }
        }
    }

    @Test fun lockConsumesBothDirectionsAndLeavesBackUsable() {
        var swipes = 0
        var back = 0
        val lock = ClipLock(context,{ back++ }, { swipes++ })
        gesture(lock, 680f, 470f, 300f, 200f)
        gesture(lock, 140f, 390f, 600f)
        gesture(lock, 450f, 450f)
        assertEquals(2,swipes)
        assertEquals(0,back)
        assertTrue(lock.getChildAt(0).performClick())
        assertEquals(1,back)
    }

    @Test fun shelfSeparatesBlockedTapsFromScrollRequests() {
        var taps = 0
        val directions = mutableListOf<Boolean>()
        val cover = ShelfCover(context,{ taps++ }, { directions.add(it) })
        gesture(cover, 580f, 575f, 381f, 150f)
        gesture(cover, 150f, 172f, 500f)
        assertEquals(0,taps)
        gesture(cover, 400f, 400f)
        assertEquals(1,taps)
        assertEquals(listOf(true,false),directions)
    }

    @Test fun settingsRoundTripAndRespectStrictMode() {
        val policy = Policy(mode=Mode.ONE,strict=true,
            apps=mapOf(Instagram.pkg to Profile(enabled=true,mode=Mode.ONE)))
        assertEquals(policy,decode(encode(policy)))
        assertTrue(policy.requiresApproval(policy.copy(mode=Mode.HIDE)))
        assertTrue(policy.requiresApproval(policy.withApp(Instagram.pkg) { it.copy(mode=Mode.EXIT) }))
    }
}
