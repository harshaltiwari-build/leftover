package app.leftover.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Two days being picked on a calendar. The next tap sets the start or the end, whichever [settingEnd] says. */
data class DayRange(val start: LocalDate? = null, val end: LocalDate? = null, val settingEnd: Boolean = false) {
    /** One day on its own counts as both ends. */
    val span: Pair<LocalDate, LocalDate>? get() = start?.let { it to (end ?: it) }
    val days: Int get() = span?.let { ChronoUnit.DAYS.between(it.first, it.second).toInt() + 1 } ?: 0

    /** An end before the start begins again from there, so the days are never back to front. */
    fun tap(day: LocalDate): DayRange = when {
        settingEnd && start != null && !day.isBefore(start) -> copy(end = day, settingEnd = false)
        else -> DayRange(day, end?.takeIf { !settingEnd && !it.isBefore(day) }, settingEnd = true)
    }

    operator fun contains(day: LocalDate): Boolean = span?.let { !day.isBefore(it.first) && !day.isAfter(it.second) } == true
}

/** The pay cycles before this one, by the month they start in. */
object CyclePages {
    fun of(current: PayCycle, paydayDay: Int, back: Int): PayCycle {
        var cycle = current
        // Counts from the payday you set, so one on the 31st is still the 31st on the other side of February.
        repeat(back) { cycle = PayCycle.forPayday(paydayDay, cycle.start.minusDays(1)) }
        return cycle
    }

    /** How many cycles back the one starting in [month] is, or null when it hasn't started yet. */
    fun backTo(month: YearMonth, current: PayCycle): Int? = ChronoUnit.MONTHS.between(month, YearMonth.from(current.start)).toInt().takeIf { it >= 0 }
}

/** What one category's money went on: a shop or place, how much, and how many times. */
data class PlaceSpend(val name: String, val spent: Long, val times: Int)

object CategoryPlaces {
    /** Your own share at each place this cycle, the most first. Entries with no name are together under an empty one. */
    fun of(ledger: Ledger, categoryId: Long, cycle: PayCycle = ledger.cycle): List<PlaceSpend> = ledger.transactions
        .filter { it.categoryId == categoryId && !it.excludeFromBudgets && cycle.contains(it.occurredAt.toLocalDate()) }
        .filter { it.type == app.leftover.data.db.TxType.EXPENSE || it.type == app.leftover.data.db.TxType.REFUND }
        .groupBy { CategoryShelf.nameOf(it.merchant).lowercase() }
        .map { (_, list) ->
            val paid = list.filter { it.type == app.leftover.data.db.TxType.EXPENSE }
            PlaceSpend(CategoryShelf.nameOf(list.first().merchant), paid.sumOf { it.amount - it.splitOthers } - list.filter { it.type == app.leftover.data.db.TxType.REFUND }.sumOf { it.amount }, paid.size)
        }
        .filter { it.spent > 0 }.sortedByDescending { it.spent }
}
