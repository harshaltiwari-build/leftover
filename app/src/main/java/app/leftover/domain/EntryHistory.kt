package app.leftover.domain

import app.leftover.data.db.EntryChangeEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What changed between two versions of an entry, in the words its page uses. */
object EntryHistory {
    const val AMOUNT = "Amount"
    private const val NONE = "None"
    private val time = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val day = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun changes(
        before: TransactionEntity, after: TransactionEntity, account: (Long?) -> String?, category: (Long?) -> String?, at: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<EntryChangeEntity> {
        fun date(tx: TransactionEntity) = Instant.ofEpochMilli(tx.occurredAt).atZone(zone).toLocalDate().format(day)
        fun clock(tx: TransactionEntity) = Instant.ofEpochMilli(tx.occurredAt).atZone(zone).format(time).lowercase()
        return listOf(
            Triple(AMOUNT, before.amount, after.amount) to Pair(Money.format(before.amount, showPaise = true), Money.format(after.amount, showPaise = true)),
            Triple("Type", before.type, after.type) to Pair(before.type.word(), after.type.word()),
            Triple("Category", before.categoryId, after.categoryId) to Pair(category(before.categoryId) ?: NONE, category(after.categoryId) ?: NONE),
            Triple("Account", before.accountId, after.accountId) to Pair(account(before.accountId) ?: NONE, account(after.accountId) ?: NONE),
            Triple("To", before.toAccountId, after.toAccountId) to Pair(account(before.toAccountId) ?: NONE, account(after.toAccountId) ?: NONE),
            Triple("Date", date(before), date(after)) to Pair(date(before), date(after)),
            Triple("Time", clock(before), clock(after)) to Pair(clock(before), clock(after)),
            Triple("Place", before.merchant, after.merchant) to Pair(before.merchant.ifBlank { NONE }, after.merchant.ifBlank { NONE }),
            Triple("Note", before.note, after.note) to Pair(before.note.ifBlank { NONE }, after.note.ifBlank { NONE }),
        ).filter { (field, _) -> field.second != field.third }.map { (field, words) -> EntryChangeEntity(transactionId = after.id, at = at, what = field.first, was = words.first, now = words.second) }
    }

    /** How an entry got here: "by voice", "from a bank text". */
    fun origin(source: TxSource): String = when (source) {
        TxSource.MANUAL -> "by hand"
        TxSource.VOICE -> "by voice"
        TxSource.SCAN -> "from a screenshot"
        TxSource.SMS -> "from a bank text"
        TxSource.IMPORT -> "from a file"
        TxSource.WIDGET -> "from a widget"
        TxSource.NOTIFICATION -> "from another app"
    }

    private fun TxType.word() = when (this) {
        TxType.EXPENSE -> "Expense"
        TxType.INCOME -> "Income"
        TxType.TRANSFER -> "Transfer"
        TxType.REFUND -> "Refund"
        TxType.REPAYMENT -> "Repayment"
        TxType.SETTLE_OUT -> "Paid back"
        TxType.GOAL_SAVE -> "Saved to goal"
        TxType.GOAL_WITHDRAW -> "Taken from goal"
    }
}
