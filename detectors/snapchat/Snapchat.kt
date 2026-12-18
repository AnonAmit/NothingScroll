package dev.nothingscroll.core

object Snapchat : FeedDetector("com.snapchat.android", "Snapchat", "Spotlight") {
    override fun navigationCell(screen: Screen) =
        screen.socialTab(setOf("spotlight","स्पॉटलाइट")) ?: super.navigationCell(screen)

    override fun appPlayer(screen: Screen, tab: Element?) = screen.socialPlayer(tab).matched
}
