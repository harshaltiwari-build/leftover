package app.leftover.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** How the Budgets page counts: by pay cycle (the default), by week (Monday to Sunday) or by calendar month. */
enum class BudgetView(val label: String) { PAYDAY("Payday"), WEEKLY("Weekly"), MONTHLY("Monthly") }

/**
 * The span the Budgets page shows. Limits are set per pay cycle, so for a week or a calendar month they're scaled by
 * the number of days: a ₹6,000 limit over a 30-day cycle is ₹1,400 for a week.
 */
object BudgetPeriod {
    /** The span containing [today]; [back] steps that many spans into the past. Returned as a [PayCycle] so every ledger total works on it. */
    fun of(view: BudgetView, today: LocalDate, payCycle: PayCycle, back: Int = 0): PayCycle = when (view) {
        BudgetView.PAYDAY -> {
            var cycle = payCycle
            repeat(back) { cycle = cycle.previous() }
            cycle
        }
        BudgetView.WEEKLY -> {
            val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(back.toLong())
            PayCycle(start, start.plusDays(6), start.plusDays(7))
        }
        BudgetView.MONTHLY -> {
            val month = YearMonth.from(today).minusMonths(back.toLong())
            PayCycle(month.atDay(1), month.atEndOfMonth(), month.plusMonths(1).atDay(1))
        }
    }

    /** A per-cycle [limit] over [period]'s days, rounded to the rupee. */
    fun scaledLimit(limit: Paise, period: PayCycle, payCycle: PayCycle): Paise =
        if (period == payCycle) limit
        else ((limit.toDouble() * period.totalDays / payCycle.totalDays) / 100).let { Math.round(it) * 100 }

    /** "Since payday", "This week" or "This month". */
    fun title(view: BudgetView): String = when (view) {
        BudgetView.PAYDAY -> "Since payday"
        BudgetView.WEEKLY -> "This week"
        BudgetView.MONTHLY -> "This month"
    }

    /** "Avg last 3 pay months" and so on, for the expanded category row. */
    fun averageLabel(view: BudgetView): String = when (view) {
        BudgetView.PAYDAY -> "Avg last 3 pay months"
        BudgetView.WEEKLY -> "Avg last 3 weeks"
        BudgetView.MONTHLY -> "Avg last 3 months"
    }

    fun parse(name: String?): BudgetView = BudgetView.entries.firstOrNull { it.name == name } ?: BudgetView.PAYDAY
}
