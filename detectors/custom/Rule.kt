package dev.nothingscroll.core

data class Rule(
    val pkg: String, val id: String, val text: String, val description: String,
    val selected: Boolean, val viewer: Boolean, val action: Mode, val threshold: Int
) {
    fun valid() = eligible(pkg) && id.startsWith("$pkg:id/") &&
        id.removePrefix("$pkg:id/").matches(Regex("[a-zA-Z][a-zA-Z0-9_]{0,95}")) &&
        listOf(text, description).any { it.isNotBlank() } &&
        listOf(text, description).all { it.length <= 80 && (it.isEmpty() || it.trim('*',' ').length >= 2 && '*' !in it.trim('*')) } &&
        (selected || viewer) && (action == Mode.EXIT || action == Mode.SHIELD) && threshold in 85..score()
}

// Literal, case-insensitive match with optional leading and/or trailing wildcard.
// No user-supplied regular expressions run on the accessibility event path.
private fun String.matchesPattern(pattern: String): Boolean {
    if (pattern.isEmpty()) return true
    val literal = pattern.trim('*')
    return when {
        pattern.first() == '*' && pattern.last() == '*' -> contains(literal,true)
        pattern.first() == '*' -> endsWith(literal,true)
        pattern.last() == '*' -> startsWith(literal,true)
        else -> equals(literal,true)
    }
}

fun Rule.score() = 75 + (if (selected) 10 else 0) + (if (viewer) 10 else 0) +
    (if (text.isNotEmpty() && description.isNotEmpty()) 5 else 0)

fun Rule.inspect(screen: Screen): Hit? {
    if (!valid() || pkg != screen.pkg || score() < threshold) return null
    if (screen.nodes.none { n ->
        n.id == id && !n.editable && (!selected || n.selected) && screen.frame.contains(n.box) &&
            n.text.matchesPattern(text) && n.description.matchesPattern(description)
    }) return null
    if (viewer && !screen.viewer()) return null
    return Hit(score(), "Custom rule matched", action)
}
