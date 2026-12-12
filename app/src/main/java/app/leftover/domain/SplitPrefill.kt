package app.leftover.domain

import app.leftover.data.db.SharedExpenseEntity
import app.leftover.data.db.SplitShareEntity

/**
 * The split form's starting values for a bill being edited.
 *
 * How a bill was split isn't stored, only what each person owes. Parts that differ by at most a paisa reopen as
 * "Equally" (the calculator spreads leftover paise that way); anything else reopens as "Exact" with each person's
 * amount, so saving without changes gives back the same bill.
 */
data class SplitPrefill(
    val digits: String,
    val friends: Set<Long>,
    val meIn: Boolean,
    /** Whole rupees per person for "Exact", or null for "Equally". */
    val exact: Map<Long, String>?,
    val accountId: Long?,
) {
    companion object {
        fun from(expense: SharedExpenseEntity, shares: List<SplitShareEntity>, accountId: Long?): SplitPrefill {
            val owed = shares.filter { it.amount > 0 }
            val amounts = owed.map { it.amount }
            val equal = amounts.isEmpty() || amounts.max() - amounts.min() <= 1
            val friends = owed.map { it.personId }.filter { it != ME }.toSet() + listOfNotNull(expense.paidBy.takeIf { it != ME })
            return SplitPrefill(
                digits = (expense.total / 100).takeIf { it > 0 }?.toString().orEmpty(),
                friends = friends,
                meIn = owed.any { it.personId == ME },
                exact = if (equal) null else owed.associate { it.personId to (it.amount / 100).toString() },
                accountId = accountId,
            )
        }
    }
}
