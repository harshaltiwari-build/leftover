package app.leftover.domain

/** Reads what a category is for from its name. */
internal object CategoryWords {
    private val wordBreak = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    fun of(text: String): List<String> = text.lowercase().split(wordBreak).filter { it.isNotEmpty() }

    /**
     * Whether a word in [name] starts with [token]. "car." only fits the whole word, or its plural, so care isn't a car;
     * "deliver-quick" doesn't fit a name that also says quick, so couriers stay out of "Quick delivery".
     */
    fun fits(name: String, token: String): Boolean {
        val named = of(name)
        val start = token.substringBefore('-')
        val unless = token.substringAfter('-', "")
        if (unless.isNotEmpty() && named.any { it.startsWith(unless) }) return false
        return named.any { word -> if (start.endsWith('.')) word == start.dropLast(1) || word == start.dropLast(1) + "s" else word.startsWith(start) }
    }
}
