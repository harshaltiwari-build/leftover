package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.CategoryEntity

/** A correction said out loud, "sorry, entry one, ten rupees". Only what was said is filled in; the rest stays as it was. */
data class SpokenFix(
    val entries: List<Int>,
    val amount: Paise? = null,
    val category: CategoryEntity? = null,
    val accountId: Long? = null,
    val title: String? = null,
    val daysAgo: Int? = null,
    val remove: Boolean = false,
) {
    val changesSomething get() = amount != null || category != null || accountId != null || title != null || daysAgo != null || remove
}

object SpokenFixes {
    /** An entry on screen, as far as a correction needs to know it. */
    data class Entry(val title: String, val category: String?)

    // With the words speech often writes down instead: "tree" for three, "won" for one.
    private val order = listOf(
        listOf("1", "one", "won", "ek", "first", "1st", "pehla", "pehli"), listOf("2", "two", "do", "to", "too", "second", "2nd", "doosra", "doosri", "dusra", "dusri"),
        listOf("3", "three", "tree", "free", "teen", "third", "3rd", "teesra", "teesri", "tisra"), listOf("4", "four", "for", "fore", "char", "fourth", "4th", "chautha"), listOf("5", "five", "paanch", "panch", "fifth", "5th"),
        listOf("6", "six", "sixth", "6th"), listOf("7", "seven", "seventh", "7th"), listOf("8", "eight", "ate", "eighth", "8th"), listOf("9", "nine", "ninth", "9th"), listOf("10", "ten", "tenth", "10th"),
    )
    private fun position(word: String) = order.indexOfFirst { word in it }.takeIf { it >= 0 }

    private val numbered = Regex("\\b(?:entry|entries|item|number)\\s+(?:number\\s+)?(\\d+|[a-z]+)\\b")
    private val ranked = Regex("\\b(first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth|\\d+(?:st|nd|rd|th)|last|pehla|pehli|doosra|doosri|dusra|dusri|teesra|teesri|tisra|chautha|aakhri|akhri)\\b(?:\\s+(?:one|entry|wala|wali))?")
    private val every = Regex("\\b(?:all|both|everything|sab|sabhi|dono)\\b(?:\\s+(?:of\\s+them|entries))?")
    private val away = Regex("\\b(?:remove|delete|discard|cancel|drop|hatao|hata\\s+do|hata)\\b")
    private val number = "(?:rs\\.?\\s*|₹\\s*)?(?:\\d[\\d,]*|(?:one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|thirteen|fourteen|fifteen|sixteen|seventeen|eighteen|nineteen|twenty|thirty|forty|fifty|sixty|seventy|eighty|ninety|hundred|thousand)\\b(?:\\s+(?:hundred|thousand))?)"
    /** "Not 120" and "instead of 120" name the old price. */
    private val old = Regex("\\b(?:not|instead\\s+of|nahi|nahin)\\s+$number(?:\\s*(?:rupees?|rs))?")
    private val chatter = Regex("\\b(?:sorry|oops|no|nahi|nahin|wait|actually|i\\s+mean(?:t)?|i\\s+said|please|kar\\s+do|kardo|karo|change|correct|fix|make|set|update|should\\s+be|must\\s+be|it's|its|it|is|was|were|be|that|this|hai|tha|thi)\\b")

    /** What the correction means, or null when it doesn't say which entry or what to change. */
    fun parse(text: String, entries: List<Entry>, categories: List<CategoryEntity>, accounts: List<AccountEntity>): SpokenFix? {
        if (entries.isEmpty()) return null
        var said = " " + VoiceParser.normalise(text).replace(Regex("[,.!?](?!\\d)"), " ") + " "
        said = chatter.replace(old.replace(said, " "), " ").replace(Regex("\\s+"), " ")
        val remove = away.containsMatchIn(said)
        if (remove) said = away.replace(said, " ")

        var which: List<Int>? = null
        numbered.find(said)?.let { m ->
            val word = m.groupValues[1]
            val at = position(word)
            // Speech can run "entry one, ten" together as "entry 110".
            val joined = if (at == null && word.length > 1 && word.all(Char::isDigit)) (word[0] - '1').takeIf { it in entries.indices && word.drop(1).trimStart('0').isNotEmpty() } else null
            if (at != null || joined != null) { which = listOf(at ?: joined!!); said = said.replaceRange(m.range, if (joined != null) " ${word.drop(1)} " else " ") }
            // "Entry" and a word that isn't a number was misheard. It's never the entry's new name.
            else if (word.none(Char::isDigit) && m.value.trim().startsWith("entr")) { which = listOf(if (entries.size == 1) 0 else -1); said = said.replaceRange(m.range, " ") }
        }
        if (which == null) ranked.find(said)?.let { m ->
            which = listOf(if (m.groupValues[1] in setOf("last", "aakhri", "akhri")) entries.lastIndex else position(m.groupValues[1]) ?: -1)
            said = said.replaceRange(m.range, " ")
        }
        if (which == null && every.containsMatchIn(said)) { which = entries.indices.toList(); said = every.replace(said, " ") }

        val heard = VoiceParser.parse(said, categories, accounts)
        var words = heard.title?.lowercase()?.split(' ').orEmpty()
        if (which == null) {
            // "Auto 150": the entry called Auto. One word has to point at one entry.
            val named = entries.indices.filter { i -> val own = (entries[i].title + " " + entries[i].category.orEmpty()).lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")); words.any { it in own } }
            if (named.size == 1) {
                val own = (entries[named[0]].title + " " + entries[named[0]].category.orEmpty()).lowercase()
                which = named; words = words.filter { it !in own }
            } else if (entries.size == 1) which = listOf(0)
        }
        val targets = which?.takeIf { list -> list.isNotEmpty() && list.all { it in entries.indices } } ?: return null
        if (remove) return SpokenFix(targets, remove = true)

        val name = words.joinToString(" ")
        val category = categories.firstOrNull { !it.hidden && it.name.equals(name, ignoreCase = true) }
        val fix = SpokenFix(
            targets, amount = heard.amount, category = category ?: heard.category.takeIf { name.isNotEmpty() }, accountId = heard.accountId,
            title = if (category != null || name.isEmpty()) null else name.split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } },
            daysAgo = heard.daysAgo.takeIf { VoiceParser.saysDay(said) },
        )
        return fix.takeIf { it.changesSomething }
    }
}
