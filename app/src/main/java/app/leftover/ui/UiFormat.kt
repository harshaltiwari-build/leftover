package app.leftover.ui

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.Ledger
import app.leftover.domain.toLocalDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object UiFormat {
    /** 1st, 2nd, 3rd, 4th, 11th, 22nd. */
    fun ordinal(day: Int): String = "$day" + if (day in 11..13) "th" else when (day % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }

    private val weekdayDayMonth = DateTimeFormatter.ofPattern("EEE d MMM")
    private val weekdayDate = DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val time = DateTimeFormatter.ofPattern("h:mm a")

    /** "Today · Sun 25 Oct", "Yesterday", or "Fri 23 Oct". */
    fun dayHeader(date: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(date, today)) {
        0L -> "Today · ${date.format(weekdayDayMonth)}"
        1L -> "Yesterday"
        else -> date.format(weekdayDayMonth)
    }

    fun shortDay(date: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, date)) {
        0L -> "Today"
        1L -> "Tomorrow"
        in 2L..6L -> "In ${ChronoUnit.DAYS.between(today, date)} days"
        else -> date.format(dayMonth)
    }

    /** "In 3 days · 10 Jan", or only "10 Jan" when it's further off. */
    fun dayAndDate(date: LocalDate, today: LocalDate): String = listOf(shortDay(date, today), dayMonth(date)).distinct().joinToString(" · ")

    fun pastDay(date: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(date, today)) {
        0L -> "Today"
        1L -> "Yesterday"
        else -> date.format(dayMonth)
    }

    fun clock(at: java.time.LocalTime): String = at.format(time).lowercase()

    fun clock(epochMillis: Long): String =
        java.time.Instant.ofEpochMilli(epochMillis).atZone(java.time.ZoneId.systemDefault()).format(time).lowercase()

    /** A cycle after a word like "Spent": "in November" when it is the calendar month, else "28 Oct – 27 Nov". */
    fun cycle(cycle: app.leftover.domain.PayCycle): String =
        if (cycle.start.dayOfMonth == 1) "in " + cycle.start.format(java.time.format.DateTimeFormatter.ofPattern("MMMM", java.util.Locale.ENGLISH)) else "${dayMonth(cycle.start)} – ${dayMonth(cycle.end)}"

    /** The headline over what's gone since payday. Paid on the 1st, that's simply this month. */
    fun spentSince(cycle: app.leftover.domain.PayCycle): String = if (cycle.start.dayOfMonth == 1) "Spent this month" else "Spent since payday"

    fun dayMonth(date: LocalDate): String = date.format(dayMonth)

    /** "Fri 29 Jan", where which day of the week it is matters. */
    fun weekdayDate(date: LocalDate): String = date.format(weekdayDate)

    /** The heading over a month of entries: "This month", "October", or "October 2025" once the year is another one. */
    fun month(date: LocalDate, today: LocalDate): String = when {
        date.year == today.year && date.month == today.month -> "This month"
        else -> date.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + if (date.year == today.year) "" else " ${date.year}"
    }

    /** With the year, for dates far enough off to need it. */
    fun dayMonthYear(date: LocalDate): String = date.format(dayMonthYear)

    /** "1 payment", "2 payments": the right plural for a count. */
    fun count(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"

    fun greeting(hour: Int): String = when {
        hour < 12 -> "Morning"
        hour < 17 -> "Afternoon"
        else -> "Evening"
    }

    /** The label for a transaction row: merchant, or the category, or the type as a last resort. */
    fun title(tx: TransactionEntity, ledger: Ledger): String = when {
        tx.merchant.isNotBlank() -> tx.merchant
        tx.type == TxType.TRANSFER -> "${ledger.accountName(tx.accountId) ?: "Account"} → ${ledger.accountName(tx.toAccountId) ?: "Account"}"
        else -> ledger.category(tx.categoryId)?.name ?: tx.type.label()
    }

    /** A short label for entries that aren't ordinary spending or income, so they can't be mistaken for it. */
    fun tag(tx: TransactionEntity, ledger: Ledger): String? = when (tx.type) {
        TxType.REFUND -> "Refund"
        TxType.REPAYMENT -> "Repayment"
        TxType.TRANSFER -> when (ledger.account(tx.toAccountId)?.type) {
            app.leftover.data.db.AccountType.CARD -> "Card payment"
            app.leftover.data.db.AccountType.LOAN -> "Loan payment"
            app.leftover.data.db.AccountType.INVESTMENT -> "Invested"
            else -> "Not spending"
        }
        TxType.SETTLE_OUT -> "Not spending"
        else -> null
    }

    fun subtitle(tx: TransactionEntity, ledger: Ledger): String {
        val account = ledger.accountName(tx.accountId)
        // An entry with no merchant already has its category as the title; don't say it twice.
        val category = ledger.category(tx.categoryId)?.name?.takeIf { it != title(tx, ledger) }
        return when (tx.type) {
            TxType.TRANSFER -> "Own accounts"
            TxType.REPAYMENT -> "Money back · not income"
            TxType.SETTLE_OUT -> "Paid a friend · not spending"
            TxType.REFUND -> listOfNotNull("Refund", category, account).joinToString(" · ")
            else -> listOfNotNull(category, account).joinToString(" · ")
        }
    }

    fun TxType.label(): String = when (this) {
        TxType.EXPENSE -> "Expense"
        TxType.INCOME -> "Income"
        TxType.TRANSFER -> "Transfer"
        TxType.REFUND -> "Refund"
        TxType.REPAYMENT -> "Repayment"
        TxType.SETTLE_OUT -> "Paid back"
        TxType.GOAL_SAVE -> "Saved to goal"
        TxType.GOAL_WITHDRAW -> "Taken from goal"
    }

    /** Sign shown in front of the amount: money out is negative, money in positive, transfers neutral. */
    fun signed(tx: TransactionEntity): Long = when (tx.type) {
        TxType.EXPENSE, TxType.GOAL_SAVE, TxType.SETTLE_OUT -> -tx.amount
        TxType.INCOME, TxType.REFUND, TxType.REPAYMENT, TxType.GOAL_WITHDRAW -> tx.amount
        TxType.TRANSFER -> tx.amount
    }

    fun iconKey(tx: TransactionEntity, ledger: Ledger): String = when (tx.type) {
        TxType.TRANSFER, TxType.GOAL_SAVE, TxType.GOAL_WITHDRAW -> "transfer"
        TxType.REPAYMENT, TxType.SETTLE_OUT -> "moneyback"
        TxType.REFUND -> "refund"
        TxType.INCOME -> "income"
        TxType.EXPENSE -> ledger.category(tx.categoryId)?.icon ?: "other"
    }

    fun colorKey(tx: TransactionEntity, ledger: Ledger): String = when (tx.type) {
        TxType.TRANSFER, TxType.GOAL_SAVE, TxType.GOAL_WITHDRAW, TxType.REPAYMENT, TxType.SETTLE_OUT -> "grey"
        TxType.INCOME -> "lime"
        else -> ledger.category(tx.categoryId)?.color ?: "grey"
    }

    fun date(tx: TransactionEntity): LocalDate = tx.occurredAt.toLocalDate()
}
