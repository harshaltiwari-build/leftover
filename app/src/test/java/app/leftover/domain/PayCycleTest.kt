package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PayCycleTest {
    @Test fun cycleBeforePaydayStartsLastMonth() {
        val cycle = PayCycle.forPayday(28, LocalDate.of(2026, 10, 25))
        assertEquals(LocalDate.of(2026, 9, 28), cycle.start)
        assertEquals(LocalDate.of(2026, 10, 27), cycle.end)
        assertEquals(3, cycle.daysUntilPayday(LocalDate.of(2026, 10, 25)))
        assertEquals(28, cycle.dayOfCycle(LocalDate.of(2026, 10, 25)))
    }

    @Test fun paydayItselfStartsANewCycle() {
        val cycle = PayCycle.forPayday(28, LocalDate.of(2026, 10, 28))
        assertEquals(LocalDate.of(2026, 10, 28), cycle.start)
        assertEquals(LocalDate.of(2026, 11, 28), cycle.nextPayday)
    }

    @Test fun shortMonthsUseTheirLastDay() {
        val cycle = PayCycle.forPayday(31, LocalDate.of(2026, 2, 15))
        assertEquals(LocalDate.of(2026, 1, 31), cycle.start)
        assertEquals(LocalDate.of(2026, 2, 28), cycle.nextPayday)
    }

    @Test fun `the last working day is the last Monday to Friday of each month`() {
        fun last(y: Int, m: Int) = Payday.dateIn(Payday.LAST_WORKING, YearMonth.of(y, m))
        assertEquals("ends on a Sunday", LocalDate.of(2027, 1, 29), last(2027, 1))
        assertEquals("28 days, ends on a Sunday", LocalDate.of(2027, 2, 26), last(2027, 2))
        assertEquals("29 days", LocalDate.of(2028, 2, 29), last(2028, 2))
        assertEquals("30 days", LocalDate.of(2026, 9, 30), last(2026, 9))
        assertEquals("ends on a Saturday", LocalDate.of(2026, 10, 30), last(2026, 10))
        assertEquals("31 days, a Thursday", LocalDate.of(2026, 12, 31), last(2026, 12))
        // Every month for twenty years: a weekday, and nothing but a weekend after it.
        generateSequence(YearMonth.of(2020, 1)) { it.plusMonths(1) }.take(240).forEach { month ->
            val day = Payday.dateIn(Payday.LAST_WORKING, month)
            assertTrue("$day", day.dayOfWeek.value <= 5 && YearMonth.from(day) == month)
            assertTrue("$day", generateSequence(day.plusDays(1)) { it.plusDays(1) }.takeWhile { YearMonth.from(it) == month }.all { it.dayOfWeek.value > 5 })
            assertTrue("a bill due before payday is", BillDrafts.dayBeforePayday(Payday.LAST_WORKING) < day.dayOfMonth)
        }
    }

    @Test fun `months run from one last working day to the next, forwards and back`() {
        val before = PayCycle.forPayday(Payday.LAST_WORKING, LocalDate.of(2026, 12, 30))
        assertEquals(LocalDate.of(2026, 11, 30), before.start)
        assertEquals(LocalDate.of(2026, 12, 31), before.nextPayday)
        val paid = PayCycle.forPayday(Payday.LAST_WORKING, LocalDate.of(2026, 12, 31))
        assertEquals(LocalDate.of(2026, 12, 31), paid.start)
        assertEquals(LocalDate.of(2027, 1, 29), paid.nextPayday)
        // The weekend after payday is already the new one.
        assertEquals(LocalDate.of(2027, 1, 29), PayCycle.forPayday(Payday.LAST_WORKING, LocalDate.of(2027, 1, 31)).start)
        val starts = generateSequence(PayCycle.forPayday(Payday.LAST_WORKING, LocalDate.of(2027, 3, 10))) { it.previous() }.take(5).toList()
        assertEquals(listOf(LocalDate.of(2027, 2, 26), LocalDate.of(2027, 1, 29), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 10, 30)), starts.map { it.start })
        starts.zipWithNext { later, earlier -> assertEquals(later.start.minusDays(1), earlier.end) }
    }

    @Test fun `a 31st payday is still the 31st after a short month`() {
        val march = PayCycle.forPayday(31, LocalDate.of(2026, 3, 5))
        assertEquals(LocalDate.of(2026, 2, 28), march.start)
        assertEquals(LocalDate.of(2026, 1, 31), march.previous().start)
        assertEquals(LocalDate.of(2025, 12, 31), march.previous().previous().start)
    }

    @Test fun `paydays have names`() = assertEquals(listOf("1st", "12th", "22nd", "28th", "Last day", "Last working day"), listOf(1, 12, 22, 28, 31, Payday.LAST_WORKING).map(Payday::name))

    @Test fun nextUnpaidBillSkipsPaidOccurrences() {
        val today = LocalDate.of(2026, 10, 25)
        assertEquals(LocalDate.of(2026, 10, 27), DueDates.nextUnpaid(27, null, today))
        assertEquals(LocalDate.of(2026, 11, 20), DueDates.nextUnpaid(20, null, today))
        assertEquals(LocalDate.of(2026, 11, 27), DueDates.nextUnpaid(27, LocalDate.of(2026, 10, 27), today))
        assertEquals(LocalDate.of(2026, 10, 20), DueDates.nextUnpaid(20, LocalDate.of(2026, 9, 20), today))
    }
}
