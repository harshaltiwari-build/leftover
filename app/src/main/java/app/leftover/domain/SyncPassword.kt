package app.leftover.domain

/** What makes a sync password good enough. The same rules as the web app (web/src/ui/sync.tsx): long matters most. */
object SyncPassword {
    const val MIN = 10
    private val easy = Regex("^(\\d+|password.*|qwerty.*|leftover.*)$", RegexOption.IGNORE_CASE)

    /** What's wrong with [password], or null when it's fine. */
    fun problem(password: String, email: String = ""): String? {
        val name = email.substringBefore('@').takeIf { '@' in email && it.length > 3 }
        return when {
            password.codePointCount(0, password.length) < MIN -> "Use at least $MIN characters. A few unrelated words are easy to remember."
            password.toSet().size < 5 || easy.matches(password) || (name != null && password.contains(name, ignoreCase = true)) -> "That one is easy to guess. Try a few unrelated words."
            else -> null
        }
    }

    fun isEmail(s: String) = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(s.trim())
    fun isCode(s: String) = s.count { it.isLetterOrDigit() } == 25

    fun ago(then: Long, now: Long): String {
        val m = ((now - then) / 60_000).coerceAtLeast(0)
        return when { m < 1 -> "just now"; m < 60 -> "$m min ago"; m < 1440 -> "${m / 60} h ago"; m < 2880 -> "yesterday"; else -> "${m / 1440} days ago" }
    }
}
