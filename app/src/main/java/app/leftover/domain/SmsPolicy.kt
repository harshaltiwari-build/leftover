package app.leftover.domain

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType

/** Why a parsed text waits for the user instead of being saved on its own. */
enum class PendingReason { NEW_SENDER, NEW_MERCHANT, NEW_ACCOUNT, POSSIBLE_TRANSFER, POSSIBLE_DUPLICATE, UNSURE, CREDIT, FROM_APP, ASK_FIRST }

/** What a payment's name says about its category, from your rules and from what you filed before. */
object SmsPolicy {
    /** Safe to accept along with the others: a plain spend at a place already filed before. A new place's category is only a guess. */
    fun isClear(pending: app.leftover.data.db.PendingSmsEntity): Boolean = pending.kind == SmsKind.DEBIT && pending.accountId != null && pending.suggestedCategoryId != null &&
        pending.reason !in setOf(PendingReason.POSSIBLE_TRANSFER, PendingReason.POSSIBLE_DUPLICATE, PendingReason.NEW_MERCHANT)

    private fun normal(name: String) = name.lowercase().filter { it.isLetterOrDigit() }

    /** The category of the first rule whose text appears in the merchant's name, ignoring case and punctuation. */
    fun ruleCategory(merchant: String, rules: List<Pair<String, Long>>): Long? {
        val name = normal(merchant)
        if (name.isEmpty()) return null
        return rules.firstOrNull { (pattern, _) -> normal(pattern).let { it.isNotEmpty() && name.contains(it) } }?.second
    }

    /** The category the user most recently gave to this merchant, so a repeat merchant needs no question. */
    fun categoryFor(merchant: String, history: List<TransactionEntity>): Long? {
        val key = normal(merchant)
        if (key.isEmpty()) return null
        return history.filter { it.type == TxType.EXPENSE && it.categoryId != null && normal(it.merchant) == key }
            .maxByOrNull { it.occurredAt }?.categoryId
    }
}
