package app.leftover.domain

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType

/** One share of a payment divided across categories. */
data class CategoryPart(val categoryId: Long?, val amount: Paise)

/**
 * Dividing one payment across categories, such as a supermarket bill that was part groceries and part household.
 * The payment becomes linked entries (see [TransactionEntity.partOf]) that always add up to what was paid.
 */
object CategoryParts {
    const val MAX_PARTS = 6

    /** Whether this entry can be divided: an expense or income of its own, not already divided or shared with friends. */
    fun canDivide(tx: TransactionEntity, linkedToFriends: Boolean): Boolean =
        (tx.type == TxType.EXPENSE || tx.type == TxType.INCOME) && tx.partOf == null && tx.splitOthers == 0L && !linkedToFriends && tx.amount >= 2

    /** What's still to be placed: positive when parts fall short of [total], negative when they go over. */
    fun remaining(total: Paise, parts: List<CategoryPart>): Paise = total - parts.sumOf { it.amount }

    /** Why these parts can't be saved yet, or null when they can. */
    fun problem(total: Paise, parts: List<CategoryPart>): String? {
        val left = remaining(total, parts)
        return when {
            parts.size < 2 -> "Add at least two parts"
            parts.size > MAX_PARTS -> "At most $MAX_PARTS parts"
            parts.any { it.amount <= 0 } -> "Every part needs an amount"
            parts.any { it.categoryId == null } -> "Pick a category for every part"
            left > 0 -> "${Money.format(left, showPaise = true)} still to place"
            left < 0 -> "${Money.format(-left, showPaise = true)} more than was paid"
            else -> null
        }
    }

    /** The other entries of the same payment, first part first, including [tx] itself. Empty when it isn't divided. */
    fun family(tx: TransactionEntity, all: List<TransactionEntity>): List<TransactionEntity> =
        tx.partOf?.let { first -> all.filter { it.partOf == first }.sortedBy { it.id } }.orEmpty()

    /** Paise as typed rupees: "120" or "120.50", no symbol or separators. */
    fun plain(amount: Paise): String = if (amount % 100 == 0L) (amount / 100).toString() else "%d.%02d".format(amount / 100, amount % 100)

    /** "120", "120.5" or "120.50" in rupees, as paise; null for anything else. */
    fun parseRupees(text: String): Paise? {
        val t = text.trim()
        if (!Regex("""\d{1,8}(\.\d{0,2})?""").matches(t)) return null
        val whole = t.substringBefore('.').toLong()
        val decimals = t.substringAfter('.', "").padEnd(2, '0').take(2).toLong()
        return whole * 100 + decimals
    }
}
