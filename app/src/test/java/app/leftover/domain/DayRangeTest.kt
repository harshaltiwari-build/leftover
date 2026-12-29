package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayRangeTest {
    private fun d(day: Int, month: Int = 10) = LocalDate.of(2026, month, day)

    @Test fun `first tap is the start, second is the end`() {
        val one = DayRange().tap(d(5))
        assertEquals(1, one.days); assertTrue(one.settingEnd)
        val two = one.tap(d(9))
        assertEquals(d(5) to d(9), two.span); assertEquals(5, two.days); assertFalse(two.settingEnd)
        assertTrue(d(7) in two); assertFalse(d(10) in two)
    }

    @Test fun `the same day twice is one day`() = assertEquals(1, DayRange().tap(d(5)).tap(d(5)).days)

    @Test fun `an end before the start begins again`() {
        val again = DayRange().tap(d(9)).tap(d(5))
        assertEquals(d(5) to d(5), again.span); assertTrue(again.settingEnd)
    }

    @Test fun `moving only the start keeps a later end`() {
        assertEquals(d(3) to d(9), DayRange(d(5), d(9)).tap(d(3)).span)
        assertEquals("past the end, so it starts over", d(12) to d(12), DayRange(d(5), d(9)).tap(d(12)).span)
    }

    @Test fun `nothing picked is no days`() { assertNull(DayRange().span); assertEquals(0, DayRange().days) }

    @Test fun `cycles page back month by month and keep a payday on the 31st`() {
        val now = PayCycle.forPayday(31, LocalDate.of(2026, 4, 10))
        assertEquals(now, CyclePages.of(now, 31, 0))
        val starts = (0..3).map { CyclePages.of(now, 31, it) }
        assertEquals(listOf(LocalDate.of(2026, 3, 31), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 1, 31), LocalDate.of(2025, 12, 31)), starts.map { it.start })
        starts.zipWithNext().forEach { (later, earlier) -> assertEquals(later.start.minusDays(1), earlier.end) }
        assertEquals(3, CyclePages.backTo(YearMonth.of(2025, 12), now)); assertNull(CyclePages.backTo(YearMonth.of(2026, 4), now))
    }

    private val zone = ZoneId.systemDefault()
    private fun tx(id: Long, merchant: String, amount: Long, day: LocalDate = d(9), type: TxType = TxType.EXPENSE, others: Long = 0, category: Long = 1) =
        TransactionEntity(id = id, type = type, amount = rupees(amount), accountId = 1, categoryId = category, merchant = merchant, splitOthers = rupees(others), occurredAt = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli())

    private fun ledger(vararg txs: TransactionEntity) = Ledger(
        listOf(AccountEntity(id = 1, name = "Bank", type = AccountType.BANK, openingBalance = 0, includeInLeft = true)), emptyList(), txs.toList(), emptyList(), emptyList(), PayCycle.forPayday(1, d(15)), d(15),
    )

    @Test fun `a category's places add up your own share`() {
        val l = ledger(tx(1, "Zomato", 300), tx(2, "Zomato order", 500, others = 200), tx(3, "Dhaba", 700), tx(4, "Dhaba", 100, type = TxType.REFUND), tx(5, "Swiggy", 900, day = d(9, 9)), tx(6, "Uber", 50, category = 2), tx(7, "", 40))
        assertEquals(listOf(PlaceSpend("Zomato", rupees(600), 2), PlaceSpend("Dhaba", rupees(600), 1), PlaceSpend("", rupees(40), 1)), CategoryPlaces.of(l, 1))
        assertEquals(listOf(3L, 1L), RangeReport.build(l, DateSpan(l.cycle.start, l.cycle.end)).biggest(2).map { it.id })
    }

    @Test fun `short amounts never say more than was spent`() {
        assertEquals(listOf("₹0", "₹950", "₹1K", "₹4.4K", "₹99.9K", "₹1.2L", "₹1.5L", "₹3Cr"), listOf(0L, 950, 1_000, 4_496, 99_999, 1_25_000, 1_50_000, 3_00_00_000).map { Money.compact(rupees(it)) })
        assertEquals("−₹2.4K", Money.compact(rupees(-2_400)))
    }
}
