package dev.nothingscroll.core

object Instagram : FeedDetector("com.instagram.android", "Instagram", "Reels", setOf("reels","réels"),
    direct = DirectViewer.REELS)
