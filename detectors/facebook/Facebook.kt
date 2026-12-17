package dev.nothingscroll.core

object Facebook : FeedDetector("com.facebook.katana", "Facebook", "Reels", setOf("reels","réels"),
    direct = DirectViewer.REELS)
