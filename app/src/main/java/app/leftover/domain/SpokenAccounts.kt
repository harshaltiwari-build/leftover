package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType

/**
 * Finds the account named in a sentence: "auto 120 cash", "dinner 840 from HDFC", "shoes 2000 on credit card". It only answers
 * when one account fits. [Found.range] covers the small words around the name too, so none of it ends up in the entry's title.
 */
object SpokenAccounts {
    /** [everything] is true for "all cash" and "sab cash": it covers every entry in the sentence. */
    data class Found(val accountId: Long, val range: IntRange, val everything: Boolean)

    /** Words in an account's name that don't tell it apart from others. */
    private val plain = setOf("bank", "account", "accounts", "ac", "card", "credit", "debit", "savings", "saving", "current", "main", "my", "the", "wallet", "cash", "salary", "personal", "joint", "upi", "money", "pay", "app", "new", "old")

    private const val BEFORE = "(?:\\b(?:paid|pay|all|both|everything|sab|sabhi|dono|from|by|with|on|in|via|using|through|my|the)\\s+)*"
    private const val AFTER = "(?:\\s+(?:se|pe|mein|account)\\b)*"
    /** "HDFC loan" and "credit card bill" say what was paid, not what it was paid with. */
    private const val NOT_BILL = "(?!\\s+(?:bill|bills|payment|loan|emi|fees?|charges?|insurance|back|withdrawal|withdraw)\\b)"
    private val all = Regex("\\b(?:all|both|everything|sab|sabhi|dono)\\b")

    fun find(text: String, accounts: List<AccountEntity>): Found? {
        if (accounts.isEmpty()) return null
        val lower = text.lowercase()
        // The longest name wins, so "HDFC Regalia" isn't HDFC. One-word names wait for the next step, which hears "HDFC card" too.
        accounts.sortedByDescending { it.name.length }.forEach { account ->
            val name = account.name.trim().lowercase()
            if (' ' in name && name.split(' ').any { it !in plain }) match(lower, Regex.escape(name)) { account.id }?.let { return it }
        }
        val named = accounts.flatMap { a -> a.name.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.length >= 3 && it !in plain && !VoiceParser.isThing(it) }.map { it to a } }.groupBy({ it.first }, { it.second })
        named.entries.sortedByDescending { it.key.length }.forEach { (word, options) ->
            match(lower, Regex.escape(word) + "(?:\\s+(?:bank|credit card|debit card|card|upi|savings))*") { said ->
                val card = "card" in said && "debit" !in said
                (options.firstOrNull { (it.type == AccountType.CARD) == card } ?: options.first()).id
            }?.let { return it }
        }
        fun only(type: AccountType) = accounts.filter { it.type == type }.singleOrNull()?.id
        accounts.firstOrNull { it.type == AccountType.CASH }?.let { cash -> match(lower, "(?:cash|nakad|naqad)") { cash.id }?.let { return it } }
        match(lower, "credit card") { only(AccountType.CARD) }?.let { return it }
        match(lower, "(?:debit card|upi)") { only(AccountType.BANK) }?.let { return it }
        // "Card" on its own could be a birthday card or a metro card, so it needs to sound like paying.
        Regex("(?:\\b(?:by|with|on|via|using|through)\\s+(?:my\\s+|the\\s+)?|(?<=\\d)\\s+)card\\b$NOT_BILL$AFTER").find(lower)?.let { m -> only(AccountType.CARD)?.let { return Found(it, m.range, all.containsMatchIn(m.value)) } }
        return null
    }

    private fun match(text: String, name: String, pick: (String) -> Long?): Found? {
        val m = Regex("$BEFORE\\b($name)\\b$NOT_BILL$AFTER").find(text) ?: return null
        return pick(m.groupValues[1])?.let { Found(it, m.range, all.containsMatchIn(m.value)) }
    }
}
