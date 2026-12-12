package dev.nothingscroll

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun visitTabsWithoutEnablingService() = with(compose) {
        val skip = "Continue with protection off"
        waitUntil(60000) {
            onAllNodesWithText(skip).fetchSemanticsNodes().isNotEmpty() ||
                onAllNodesWithText("Home").fetchSemanticsNodes().isNotEmpty()
        }
        if (onAllNodesWithText(skip).fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithText("Accessibility access").assertExists()
            onNodeWithText(skip).performScrollTo().performClick()
        }
        waitUntil(30000) { onAllNodesWithText("Home").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("Master protection").assertExists()
        onNodeWithText("Apps").performClick()
        onNodeWithText("YouTube").assertExists()
        onNodeWithText("Analytics").performClick()
        onNodeWithText("Last 7 days").assertExists()
        onNodeWithText("Settings").performClick()
        onNodeWithText("Default action").assertExists()
        onNodeWithText("Home").performClick()
        onNodeWithText("NothingScroll").assertExists()
        Unit
    }
}
