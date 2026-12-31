package app.leftover.domain

import app.leftover.data.db.BillEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * A budgeting cycle that runs from one payday to the day before the next.
 * Budgets, goals and "Left to spend" are all measured against the current cycle instead of calendar months.
 */
data class PayCycle(val start: LocalDate, val end: LocalDate, val nextPayday: LocalDate, /** The payday it was worked out from, which a short month or a weekend can hide in [start]. */ val payday: Int = start.dayOfMonth) {

    val totalDays: Int get() = (ChronoUnit.DAYS.between(start, end) + 1).toInt()

    fun dayOfCycle(today: LocalDate): Int = (ChronoUnit.DAYS.between(start, today) + 1).toInt()

    /** Days left to make the money last, counting today. Never less than 1. */
    fun daysUntilPayday(today: LocalDate): Int = ChronoUnit.DAYS.between(today, nextPayday).toInt().coerceAtLeast(1)

    fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(end)

    /** The same span of days in the previous cycle, used for fair "by day N" comparisons. */
    fun previous(): PayCycle = forPayday(payday, start.minusDays(1))

    companion object {
        /** [paydayDay] is the day of month the user is paid (1–31), where short months use their last day, or [Payday.LAST_WORKING]. */
        fun forPayday(paydayDay: Int, today: LocalDate): PayCycle {
            fun paydayIn(month: YearMonth): LocalDate = Payday.dateIn(paydayDay, month)
            val month = YearMonth.from(today)
            val thisMonthsPayday = paydayIn(month)
            val start = if (today.isBefore(thisMonthsPayday)) paydayIn(month.minusMonths(1)) else thisMonthsPayday
            val next = paydayIn(YearMonth.from(start).plusMonths(1))
            return PayCycle(start = start, end = next.minusDays(1), nextPayday = next, payday = paydayDay)
        }
    }
}

/** The day you're paid, kept as one number: a day of the month, or [LAST_WORKING]. */
object Payday {
    /** The last Monday to Friday of each month. A version that doesn't know it reads it as the last day of the month. */
    const val LAST_WORKING = 32

    fun dateIn(payday: Int, month: YearMonth): LocalDate {
        if (payday < LAST_WORKING) return month.atDay(payday.coerceIn(1, month.lengthOfMonth()))
        val last = month.atEndOfMonth()
        return last.minusDays((last.dayOfWeek.value - 5).coerceAtLeast(0).toLong())
    }

    /** "5th", "Last day" or "Last working day". */
    fun name(payday: Int): String = when {
        payday >= LAST_WORKING -> "Last working day"
        payday >= 29 -> "Last day"
        else -> "$payday" + if (payday in 11..13) "th" else when (payday % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    }
}

/** Monthly due dates for bills and card statements. */
object DueDates {
    fun occurrence(dueDay: Int, month: YearMonth): LocalDate = month.atDay(dueDay.coerceIn(1, month.lengthOfMonth()))

    /**
     * The next due date that has not been paid yet.
     * [paidThrough] is the due date of the last occurrence the user paid; null means no payments recorded,
     * in which case an occurrence earlier this month is assumed to be already handled.
     */
    fun nextUnpaid(dueDay: Int, paidThrough: LocalDate?, today: LocalDate): LocalDate {
        if (paidThrough == null) {
            val thisMonth = occurrence(dueDay, YearMonth.from(today))
            return if (thisMonth.isBefore(today)) occurrence(dueDay, YearMonth.from(today).plusMonths(1)) else thisMonth
        }
        var month = YearMonth.from(paidThrough)
        var candidate = occurrence(dueDay, month)
        while (!candidate.isAfter(paidThrough)) {
            month = month.plusMonths(1)
            candidate = occurrence(dueDay, month)
        }
        return candidate
    }

    /** The months a bill falls in, from the first on. A bill that skips months counts from [first], the day you picked. */
    private fun months(first: LocalDate, every: Int) = generateSequence(YearMonth.from(first)) { it.plusMonths(every.toLong()) }

    fun nextUnpaid(bill: BillEntity, today: LocalDate): LocalDate {
        val paid = bill.paidThroughEpochDay?.let(LocalDate::ofEpochDay)
        val first = bill.firstDueEpochDay?.let(LocalDate::ofEpochDay)
        if (bill.everyMonths <= 1 || first == null) return nextUnpaid(bill.dueDay, paid, today)
        return months(first, bill.everyMonths).map { occurrence(bill.dueDay, it) }.first { if (paid == null) !it.isBefore(today) else it.isAfter(paid) }
    }

    /** Whether [bill] falls in [month] at all. */
    fun fallsIn(bill: BillEntity, month: YearMonth): Boolean {
        val first = bill.firstDueEpochDay?.let(LocalDate::ofEpochDay)
        if (bill.everyMonths <= 1 || first == null) return true
        val gap = ChronoUnit.MONTHS.between(YearMonth.from(first), month)
        return gap >= 0 && gap % bill.everyMonths == 0L
    }
}

/** How often a bill comes: the choices, and how each reads in "Every month on the 5th". */
object BillEvery {
    val choices = listOf(1, 2, 3, 6, 12)
    fun words(months: Int): String = when (months) { 1 -> "Every month"; 12 -> "Every year"; else -> "Every $months months" }
}
