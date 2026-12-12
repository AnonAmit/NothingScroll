package dev.nothingscroll.core

object TikTok : Detector {
    override val pkg = "com.zhiliaoapp.musically"
    override val name = "TikTok"
    private val tabs = setOf("for you","following","para ti","siguiendo","pour toi","für dich")
    override fun inspect(screen: Screen, mode: Mode): Hit? {
        val header = screen.nodes.filter { n ->
            n.box.cy < screen.frame.y + screen.frame.height * .18 && n.labels().any { it in tabs }
        }
        val current = header.singleOrNull { it.selected } ?: return null
        if (current.parent < 0 || header.none { it != current && it.parent == current.parent }) return null
        if (!screen.viewer()) return null
        return Hit(97, "Short video feed", if (mode == Mode.HIDE) Mode.EXIT else mode)
    }
}
