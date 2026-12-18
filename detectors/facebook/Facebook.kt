package dev.nothingscroll.core

object Facebook : FeedDetector("com.facebook.katana", "Facebook", "Reels", setOf("reels","réels"),
    direct = DirectViewer.REELS) {
    override fun navigationCell(screen: Screen) =
        screen.socialTab(setOf("reels","réels","रील्स")) ?: super.navigationCell(screen)

    override fun appPlayer(screen: Screen, tab: Element?) = screen.socialPlayer(tab).matched
}
