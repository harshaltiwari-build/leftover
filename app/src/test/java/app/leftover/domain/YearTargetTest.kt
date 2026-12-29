package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class YearTargetTest {
    private fun target(target: Long, have: Long, today: String, year: Int = 2027) = YearTarget(year, rupees(target), rupees(have), LocalDate.parse(today))

    @Test fun `the gap is spread over the months left, this one included`() {
        assertEquals(rupees(10_000), target(1_20_000, 0, "2027-01-15").perMonth)
        assertEquals(rupees(45_000), target(1_00_000, 10_000, "2027-11-30").perMonth)
        assertEquals(rupees(90_000), target(1_00_000, 10_000, "2027-12-31").perMonth)
    }

    @Test fun `a month's share is rounded up, so the target is reached`() {
        val t = target(1_00_000, 0, "2027-01-01")
        assertEquals(rupees(8_334), t.perMonth)
        assertTrue(t.perMonth * 12 >= t.target)
    }

    @Test fun `reached or past asks for nothing`() {
        assertTrue(target(50_000, 50_000, "2027-06-01").reached)
        assertEquals(0L, target(50_000, 60_000, "2027-06-01").perMonth)
        assertEquals(1f, target(50_000, 60_000, "2027-06-01").fraction)
        val past = target(50_000, 0, "2028-01-01")
        assertTrue(past.over); assertEquals(0L, past.perMonth)
    }

    @Test fun `an overdrawn account counts against it`() {
        val t = target(10_000, -2_000, "2027-12-01")
        assertEquals(rupees(12_000), t.perMonth); assertEquals(0f, t.fraction); assertFalse(t.reached)
    }

    @Test fun `in December a new target is for next year`() {
        assertEquals(2027, YearTarget.yearFor(LocalDate.parse("2026-12-01")))
        assertEquals(2026, YearTarget.yearFor(LocalDate.parse("2026-11-30")))
    }
}
