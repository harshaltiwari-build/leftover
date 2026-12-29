package app.leftover.widget

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.BillEntity
import app.leftover.domain.Ledger
import app.leftover.domain.PayCycle
import app.leftover.domain.rupees
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BillsWidgetModelTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val bank = AccountEntity(id = 1, name = "HDFC", type = AccountType.BANK, openingBalance = rupees(10000), includeInLeft = true)
    private val ledger = Ledger(listOf(bank), emptyList(), emptyList(), emptyList(), emptyList(), PayCycle.forPayday(1, today), today)

    private fun bill(id: Long, name: String, amount: Long, dueDay: Int, paidThrough: LocalDate? = null, archived: Boolean = false) =
        BillEntity(id = id, name = name, amount = rupees(amount), dueDay = dueDay, icon = "bolt", paidThroughEpochDay = paidThrough?.toEpochDay(), archived = archived)

    @Test fun `bills come soonest first, with overdue ones on top`() {
        val model = BillsWidgetModel.of(
            listOf(
                bill(1, "Rent", 15_000, 5), // next 5 Jan
                bill(2, "Wi-Fi", 799, 13), // tomorrow
                bill(3, "Electricity", 1_200, 10, paidThrough = LocalDate.of(2026, 11, 10)), // 10 Dec, unpaid: overdue
                bill(4, "Gym", 1_500, 12), // today
                bill(5, "Old", 100, 14, archived = true),
            ),
            ledger, ready = true, hidden = false,
        )
        assertEquals(listOf("Electricity", "Gym", "Wi-Fi", "Rent"), model.lines.map { it.name })
        assertEquals(listOf("Overdue", "Today", "Tomorrow", "On 5 Jan"), model.lines.map { it.whenText })
        assertEquals(rupees(1_200 + 1_500 + 799), model.dueThisWeek)
        assertEquals(4, model.total)
    }

    @Test fun `only the first few are listed, but all are counted`() {
        val model = BillsWidgetModel.of((1..6).map { bill(it.toLong(), "Bill $it", 100, 13 + it) }, ledger, ready = true, hidden = false, limit = 2)
        assertEquals(2, model.lines.size)
        assertEquals(6, model.total)
        assertEquals("In 2 days", model.lines.first().whenText)
    }

    @Test fun `no bills means an empty list, not an error`() {
        val model = BillsWidgetModel.of(emptyList(), ledger, ready = true, hidden = true)
        assertEquals(0, model.total)
        assertEquals(0L, model.dueThisWeek)
    }
}
