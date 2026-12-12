package dev.nothingscroll.core

// Ordinary Reddit post video and the generic Watch tab are insufficient.
object Reddit : FeedDetector("com.reddit.frontpage", "Reddit", "Short videos",
    setOf("short videos","short-form videos","clips"), requireSelected = true)
