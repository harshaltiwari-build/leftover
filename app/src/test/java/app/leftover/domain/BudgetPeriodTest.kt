package app.leftover.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetPeriodTest {
    private val today = LocalDate.of(2026, 12, 12) // a Saturday
    private val payCycle = PayCycle.forPayday(1, today) // 1–31 Dec, 31 days

    @Test fun `payday view is the pay cycle itself`() {
        assertEquals(payCycle, BudgetPeriod.of(BudgetView.PAYDAY, today, payCycle))
        assertEquals(LocalDate.of(2026, 11, 1), BudgetPeriod.of(BudgetView.PAYDAY, today, payCycle, back = 1).start)
    }

    @Test fun `weekly view runs Monday to Sunday`() {
        val week = BudgetPeriod.of(BudgetView.WEEKLY, today, payCycle)
        assertEquals(LocalDate.of(2026, 12, 7), week.start)
        assertEquals(LocalDate.of(2026, 12, 13), week.end)
        assertEquals(7, week.totalDays)
        assertEquals(LocalDate.of(2026, 11, 30), BudgetPeriod.of(BudgetView.WEEKLY, today, payCycle, back = 1).start)
    }

    @Test fun `monthly view is the calendar month even with a mid-month payday`() {
        val midCycle = PayCycle.forPayday(25, today) // 25 Nov – 24 Dec
        val month = BudgetPeriod.of(BudgetView.MONTHLY, today, midCycle)
        assertEquals(LocalDate.of(2026, 12, 1), month.start)
        assertEquals(LocalDate.of(2026, 12, 31), month.end)
        assertEquals(LocalDate.of(2026, 10, 1), BudgetPeriod.of(BudgetView.MONTHLY, today, midCycle, back = 2).start)
    }

    @Test fun `limits scale by days and round to the rupee`() {
        val week = BudgetPeriod.of(BudgetView.WEEKLY, today, payCycle)
        assertEquals(rupees(6_200), BudgetPeriod.scaledLimit(rupees(6_200), payCycle, payCycle))
        assertEquals(rupees(1_400), BudgetPeriod.scaledLimit(rupees(6_200), week, payCycle))
        assertEquals(rupees(1_355), BudgetPeriod.scaledLimit(rupees(6_000), week, payCycle)) // 6000 × 7 / 31 = 1354.8
    }

    @Test fun `an unknown stored view falls back to payday`() {
        assertEquals(BudgetView.PAYDAY, BudgetPeriod.parse(null))
        assertEquals(BudgetView.PAYDAY, BudgetPeriod.parse("FORTNIGHTLY"))
        assertEquals(BudgetView.WEEKLY, BudgetPeriod.parse("WEEKLY"))
    }
}
