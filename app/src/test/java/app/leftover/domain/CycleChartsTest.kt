package app.leftover.domain

import app.leftover.data.db.BillEntity
import app.leftover.data.db.EmiEntity
import app.leftover.data.db.SharedExpenseEntity
import app.leftover.data.db.SplitShareEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** The bills calendar, the goal's months and the spending-pace lines. */
class CycleChartsTest {
    private val today = LocalDate.of(2026, 10, 15)
    private val cycle = PayCycle.forPayday(5, today)
    private fun at(date: LocalDate) = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun tx(type: TxType, amount: Long, date: LocalDate, goal: Long? = null, others: Long = 0, excluded: Boolean = false) =
        TransactionEntity(type = type, amount = rupees(amount), accountId = 1, goalId = goal, occurredAt = at(date), splitOthers = rupees(others), excludeFromBudgets = excluded)
    private fun ledger(transactions: List<TransactionEntity> = emptyList(), bills: List<BillEntity> = emptyList(), shared: SharedBook = SharedBook.Empty) =
        Ledger(emptyList(), emptyList(), transactions, emptyList(), bills, cycle, today, shared)
    private fun bill(id: Long, day: Int, paid: LocalDate? = null) = BillEntity(id = id, name = "Bill $id", amount = rupees(100), dueDay = day, icon = "wifi", paidThroughEpochDay = paid?.toEpochDay())

    @Test fun eachBillShowsOnItsDayWithItsState() {
        val bills = listOf(bill(1, 8, paid = LocalDate.of(2026, 10, 8)), bill(2, 10, paid = LocalDate.of(2026, 9, 10)), bill(3, 9), bill(4, 15), bill(5, 2))
        val days = BillCalendar.of(bills, emptyList(), cycle, today).associate { it.name to (it.date to it.state) }
        assertEquals(LocalDate.of(2026, 10, 8) to BillDayState.PAID, days["Bill 1"])
        assertEquals(LocalDate.of(2026, 10, 10) to BillDayState.LATE, days["Bill 2"])
        assertEquals(LocalDate.of(2026, 10, 9) to BillDayState.PAST, days["Bill 3"])
        assertEquals(LocalDate.of(2026, 10, 15) to BillDayState.DUE, days["Bill 4"])
        assertEquals(LocalDate.of(2026, 11, 2) to BillDayState.DUE, days["Bill 5"])
    }

    @Test fun paidCountsEveryPaymentOfTheCycle() {
        val bills = listOf(bill(1, 8, paid = LocalDate.of(2026, 10, 8)), bill(2, 10, paid = LocalDate.of(2026, 9, 10)), bill(3, 15))
        assertEquals(1 to 3, BillCalendar.paidOf(bills, emptyList(), cycle, today))
        assertEquals(0 to 0, BillCalendar.paidOf(emptyList(), emptyList(), cycle, today))
        // Added after its day went by: neither paid nor owed this cycle.
        assertEquals(1 to 3, BillCalendar.paidOf(bills + bill(4, 9), emptyList(), cycle, today))
    }

    @Test fun aFinishedEmiLeavesTheCalendar() {
        val done = EmiEntity(name = "Phone", monthlyAmount = rupees(2000), totalMonths = 6, paidMonths = 6, dueDay = 20, paidThroughEpochDay = LocalDate.of(2026, 9, 20).toEpochDay())
        assertTrue(BillCalendar.of(emptyList(), listOf(done), cycle, today).isEmpty())
        assertEquals(1, BillCalendar.of(emptyList(), listOf(done.copy(paidMonths = 5)), cycle, today).size)
    }

    @Test fun weeksStartOnMondayAndHoldTheWholeCycle() {
        val weeks = BillCalendar.weeks(cycle)
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(cycle.totalDays, weeks.flatten().filterNotNull().size)
        weeks.forEach { week -> week.forEachIndexed { i, d -> if (d != null) assertEquals(i + 1, d.dayOfWeek.value) } }
    }

    @Test fun asksAboutTheOldestUnpaidBillOnly() {
        val bills = listOf(bill(1, 15), bill(2, 10, paid = LocalDate.of(2026, 9, 10)), bill(3, 20))
        assertEquals(2L, BillCalendar.toAsk(ledger(bills = bills), bills)?.first?.id)
        assertEquals(1L, BillCalendar.toAsk(ledger(bills = bills), bills, skip = setOf(2L))?.first?.id)
        assertNull(BillCalendar.toAsk(ledger(bills = bills), bills, skip = setOf(1L, 2L)))
    }

    @Test fun goalMonthsKeepARunningTotalAndShowGaps() {
        val txs = listOf(
            tx(TxType.GOAL_SAVE, 3000, LocalDate.of(2026, 7, 1), goal = 1), tx(TxType.GOAL_SAVE, 2000, LocalDate.of(2026, 9, 1), goal = 1),
            tx(TxType.GOAL_WITHDRAW, 500, LocalDate.of(2026, 9, 9), goal = 1), tx(TxType.GOAL_SAVE, 9999, LocalDate.of(2026, 9, 9), goal = 2),
        )
        val months = GoalMonths.of(txs, 1, today)
        assertEquals(listOf(7, 8, 9, 10).map { YearMonth.of(2026, it) }, months.map { it.month })
        assertEquals(listOf(3000L, 0L, 1500L, 0L).map(::rupees), months.map { it.added })
        assertEquals(listOf(3000L, 3000L, 4500L, 4500L).map(::rupees), months.map { it.total })
        assertEquals(rupees(4500), GoalMonths.of(txs, 1, today, max = 1).single().total)
        assertTrue(GoalMonths.of(txs, 3, today).isEmpty())
    }

    @Test fun paceMatchesTheTotalsShownElsewhere() {
        val last = cycle.previous()
        val friendPaid = SharedExpenseEntity(id = 1, title = "Dinner", total = rupees(600), paidBy = 7, occurredAt = at(cycle.start.plusDays(2)))
        val book = SharedBook(emptyList(), emptyList(), emptyList(), listOf(friendPaid), listOf(SplitShareEntity(expenseId = 1, personId = ME, amount = rupees(300))), emptyList())
        val l = ledger(
            listOf(
                tx(TxType.EXPENSE, 500, cycle.start, others = 200), tx(TxType.REFUND, 50, today), tx(TxType.EXPENSE, 700, today, excluded = true), tx(TxType.INCOME, 9000, today),
                tx(TxType.EXPENSE, 400, last.start), tx(TxType.EXPENSE, 900, last.end),
            ),
            shared = book,
        )
        val pace = SpendingPace.of(l)
        assertEquals(cycle.dayOfCycle(today), pace.day)
        assertEquals(l.totalSpent(), pace.spent)
        assertEquals(l.totalSpent(last, upToDayOfCycle = pace.day), pace.spentBefore)
        assertEquals(l.totalSpent(last), pace.before.last())
        assertEquals(rupees(600), pace.now[2])
        // Each day's own bar: ₹300 on the first, the friend's dinner on the third, and a day with only a refund is empty.
        assertEquals(listOf(rupees(300), 0L, rupees(300)), pace.daily.take(3))
        assertEquals(pace.day, pace.daily.size)
        assertEquals(0L, pace.daily.last())
        assertTrue(pace.hasHistory)
        assertFalse(SpendingPace.of(ledger()).hasHistory)
    }
}
