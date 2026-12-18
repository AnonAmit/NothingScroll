package dev.nothingscroll

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Export the real screens of a clean host install without granting system access. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w412dp-h916dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviewTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) = with(compose) {
        waitForIdle()
        runOnIdle {
            val view = activity.window.decorView
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            val output = File("build/previews").apply { mkdirs() }
            output.resolve("$name.png").outputStream().use {
                check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            image.recycle()
        }
    }

    @Test fun firstRunScreens() = with(compose) {
        val skip = "Continue with protection off"
        waitUntil(30000) { onAllNodesWithText(skip).fetchSemanticsNodes().isNotEmpty() }
        capture("onboarding")
        onNodeWithText(skip).performScrollTo().performClick()
        waitUntil(30000) { onAllNodesWithText("Home").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("PERMISSION REQUIRED").assertExists()
        capture("home")
        onNodeWithText("Apps").performClick()
        onAllNodesWithText("Configure")[0].performClick()
        onNodeWithText("High confidence only").assertExists()
        capture("apps")
        onNodeWithText("Analytics").performClick()
        onNodeWithText("No recorded blocks yet.").assertExists()
        capture("analytics")
        onNodeWithText("Settings").performClick()
        onNodeWithText("Default action").assertExists()
        capture("settings")
        onNodeWithText("One clip").performScrollTo().performClick()
        waitUntil(30000) {
            onAllNodesWithText("Watch a clip without swiping", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        capture("one-clip")
        onNodeWithText("Apps").performClick()
        onAllNodesWithText("Configure")[0].performClick()
        onNodeWithText("Play one clip with swipes", substring = true).assertExists()
        onNodeWithText("Swipe on a cover to scroll the list", substring = true).assertExists()
        onNodeWithText("Shield").performScrollTo().performClick()
        waitUntil(30000) {
            onAllNodesWithText("Play one clip with swipes", substring = true).fetchSemanticsNodes().isEmpty()
        }
    }
}
