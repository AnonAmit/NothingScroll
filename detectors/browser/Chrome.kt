package dev.nothingscroll.core

import java.net.URI

object Chrome : Detector {
    override val pkg = "com.android.chrome"
    override val name = "Chrome"
    private val video = Regex("/shorts/[A-Za-z0-9_-]{5,64}/?")
    private val reel = Regex("/reels?/[A-Za-z0-9_-]{5,64}/?")
    private fun route(text: String): Boolean {
        val url = runCatching { URI(if ("://" in text) text else "https://$text") }.getOrNull() ?: return false
        if (url.scheme != "https" || url.userInfo != null || url.port != -1) return false
        return when (url.host?.lowercase()) {
            "youtube.com","m.youtube.com","www.youtube.com" -> video.matches(url.rawPath)
            "instagram.com","www.instagram.com","facebook.com","www.facebook.com","m.facebook.com" ->
                reel.matches(url.rawPath)
            else -> false
        }
    }
    override fun inspect(screen: Screen, mode: Mode): Hit? {
        val bar = screen.nodes.singleOrNull { it.editable } ?: return null
        if (!bar.role.endsWith("EditText") || bar.box.cy > screen.frame.y + screen.frame.height * .16 ||
            bar.box.width < screen.frame.width * .4 || !bar.id.startsWith("$pkg:id/")) return null
        var index = bar.parent
        var depth = 0
        while (index >= 0) {
            val ancestor = screen.nodes.getOrNull(index) ?: return null
            if (++depth > 32 || ancestor.role.endsWith("WebView")) return null
            index = ancestor.parent
        }
        if (!route(bar.text) || !screen.viewer()) return null
        return Hit(99, "Short video page", if (mode == Mode.HIDE) Mode.EXIT else mode)
    }
}
