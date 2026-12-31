package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.BillEntity
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.GroupEntity
import app.leftover.data.db.GroupMemberEntity
import app.leftover.data.db.PersonEntity
import app.leftover.data.db.SettleDirection
import app.leftover.data.db.SettleMethod
import app.leftover.data.db.SettlementEntity
import app.leftover.data.db.SharedExpenseEntity
import app.leftover.data.db.SplitShareEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A skipped balance, bills that skip months, what a shared payment filled in, and a friend's page. */
class FirstDaysTest {
    private val today = LocalDate.of(2026, 11, 15)
    private fun at(d: LocalDate) = d.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun bank(rupees: Long, id: Long = 1) = AccountEntity(id = id, name = "HDFC", type = AccountType.BANK, openingBalance = rupees(rupees), includeInLeft = true)
    private fun tx(type: TxType, amount: Long) = TransactionEntity(id = amount, type = type, amount = rupees(amount), accountId = 1, occurredAt = at(today))
    private fun needs(accounts: List<AccountEntity>, vararg txs: TransactionEntity) =
        Ledger(accounts, emptyList(), txs.toList(), emptyList(), emptyList(), PayCycle.forPayday(1, today), today).needsBalance

    @Test fun `a skipped balance is asked for, before and after the first spend`() {
        assertTrue(needs(listOf(bank(0))))
        assertTrue(needs(listOf(bank(0)), tx(TxType.EXPENSE, 20)))
    }

    @Test fun `a balance, or money that came in, is enough to go on`() {
        assertFalse(needs(listOf(bank(500)), tx(TxType.EXPENSE, 900)))
        assertFalse(needs(listOf(bank(0)), tx(TxType.INCOME, 900), tx(TxType.EXPENSE, 20)))
        assertFalse(needs(listOf(bank(0), bank(100, id = 2)), tx(TxType.EXPENSE, 20)))
    }

    private fun bill(every: Int, first: LocalDate, paid: LocalDate? = null) =
        BillEntity(id = 1, name = "Insurance", amount = rupees(12_000), dueDay = first.dayOfMonth, icon = "bill", everyMonths = every, firstDueEpochDay = first.toEpochDay(), paidThroughEpochDay = paid?.toEpochDay())

    @Test fun `a bill that skips months is due only in its own`() {
        val yearly = bill(12, LocalDate.of(2026, 3, 31))
        assertEquals(LocalDate.of(2027, 3, 31), DueDates.nextUnpaid(yearly, today))
        assertEquals(LocalDate.of(2027, 3, 31), DueDates.nextUnpaid(bill(12, LocalDate.of(2026, 3, 31), paid = LocalDate.of(2026, 3, 31)), today))
        // The 31st of a three-monthly bill is the last day where a month is shorter, and comes back after.
        val quarterly = bill(3, LocalDate.of(2026, 8, 31), paid = LocalDate.of(2026, 8, 31))
        assertEquals(LocalDate.of(2026, 11, 30), DueDates.nextUnpaid(quarterly, today))
        assertEquals(LocalDate.of(2027, 2, 28), DueDates.nextUnpaid(quarterly.copy(paidThroughEpochDay = LocalDate.of(2026, 11, 30).toEpochDay()), today))
        assertTrue(DueDates.fallsIn(yearly, YearMonth.of(2027, 3)))
        assertFalse(DueDates.fallsIn(yearly, YearMonth.of(2026, 11)))
        assertFalse(DueDates.fallsIn(yearly, YearMonth.of(2025, 3)))
    }

    @Test fun `bills of different lengths add up by the month and the year`() {
        val yearly = bill(12, today)
        assertEquals(rupees(1_000), yearly.perMonth); assertEquals(rupees(12_000), yearly.perYear)
        assertEquals("Every month", BillEvery.words(1)); assertEquals("Every 3 months", BillEvery.words(3)); assertEquals("Every year", BillEvery.words(12))
    }

    @Test fun `a bill nobody knows still goes under bills, not Other`() {
        fun cat(id: Long, name: String) = CategoryEntity(id = id, name = name, icon = "other", color = "sand", kind = CategoryKind.EXPENSE)
        val mine = listOf(cat(1, "Other"), cat(2, "Bills & recharge"), cat(3, "Rent & home"))
        assertEquals("Bills & recharge", CategoryGuess.ofBill("Zorblax", mine, emptyList(), emptyList())?.name)
        assertEquals("Rent & home", CategoryGuess.ofBill("Rent", mine, emptyList(), emptyList())?.name)
        assertEquals("Bills & utilities", CategoryGuess.ofBill("Zorblax", listOf(cat(1, "Other")), listOf(cat(0, "Bills & utilities")), emptyList())?.name)
    }

    @Test fun `what was filled in is said plainly`() {
        assertEquals("Filled in ₹349 at Swiggy. Check it before saving.", FilledIn.says(rupees(349), "Swiggy", income = false))
        assertEquals("Filled in ₹900 from Asha. Check it before saving.", FilledIn.says(rupees(900), " Asha ", income = true))
        assertEquals("Filled in ₹349. Check it before saving.", FilledIn.says(rupees(349), "", income = false))
        assertEquals("Filled in Swiggy. Type the amount, then check it before saving.", FilledIn.says(null, "Swiggy", income = false))
    }

    @Test fun `a friend's page adds up to what's between you`() {
        val book = SharedBook(
            people = listOf(PersonEntity(id = 1, name = "Asha")),
            groups = listOf(GroupEntity(id = 5, name = "Flat", kind = app.leftover.data.db.GroupKind.HOME), GroupEntity(id = 6, name = "Old trip", kind = app.leftover.data.db.GroupKind.TRIP, archived = true)),
            members = listOf(GroupMemberEntity(groupId = 5, personId = 1), GroupMemberEntity(groupId = 6, personId = 1)),
            expenses = listOf(SharedExpenseEntity(id = 1, title = "Dinner", total = rupees(1_000), paidBy = ME, occurredAt = at(today.minusDays(9))), SharedExpenseEntity(id = 2, title = "Cab", total = rupees(300), paidBy = 1, occurredAt = at(today))),
            shares = listOf(SplitShareEntity(1, 1, ME, rupees(500)), SplitShareEntity(2, 1, 1, rupees(500)), SplitShareEntity(3, 2, ME, rupees(150)), SplitShareEntity(4, 2, 1, rupees(150))),
            settlements = listOf(SettlementEntity(id = 1, personId = 1, amount = rupees(200), direction = SettleDirection.THEY_PAID, method = SettleMethod.UPI, occurredAt = at(today))),
        )
        val page = FriendPage.of(book, 1)
        assertEquals(rupees(500), page.youCovered); assertEquals(rupees(150), page.theyCovered); assertEquals(rupees(200), page.settled)
        assertEquals(page.youCovered - page.theyCovered - page.settled, page.balance)
        assertEquals(2, page.bills); assertEquals(today.minusDays(9), page.since); assertEquals(listOf("Flat"), page.groups.map { it.name })
    }
}
