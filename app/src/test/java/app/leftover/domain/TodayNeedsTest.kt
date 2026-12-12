package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.BillEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TodayNeedsTest {
    private val today = LocalDate.of(2026, 12, 12)
    private val bank = AccountEntity(id = 1, name = "HDFC", type = AccountType.BANK, openingBalance = rupees(10000), includeInLeft = true)
    private val ledger = Ledger(listOf(bank), emptyList(), emptyList(), emptyList(), emptyList(), PayCycle.forPayday(1, today), today)
    private fun bill(id: Long, name: String, dueDay: Int) = BillEntity(id = id, name = name, amount = rupees(500), dueDay = dueDay, icon = "bolt")
    private fun inputs(bills: List<BillEntity> = emptyList(), pending: Int = 0, mandates: Int = 0, catchUp: LocalDate? = null, backupFailed: Boolean = false) =
        TodayNeeds.Inputs(ledger, bills, pending, mandates, catchUp, backupFailed, hidden = false)

    @Test fun `nothing needs you on a quiet day`() = assertTrue(TodayNeeds.of(inputs()).isEmpty())

    @Test fun `most urgent first, and at most four`() {
        val needs = TodayNeeds.of(inputs(bills = listOf(bill(1, "Wi-Fi", 13), bill(2, "Gym", 12), bill(3, "Rent", 5)), pending = 2, mandates = 1, catchUp = today, backupFailed = true))
        assertEquals(listOf(NeedKind.BACKUP_FAILED, NeedKind.REVIEW, NeedKind.BILL, NeedKind.BILL), needs.map { it.kind })
        assertEquals(listOf("Gym" to "Today", "Wi-Fi" to "Tomorrow"), needs.filter { it.kind == NeedKind.BILL }.map { it.label to it.headline })
    }

    @Test fun `bills more than a week away wait`() {
        assertTrue(TodayNeeds.of(inputs(bills = listOf(bill(1, "Rent", 5)))).isEmpty())
        assertEquals("In 7 days", TodayNeeds.of(inputs(bills = listOf(bill(1, "Insurance", 19)))).single().headline)
    }

    @Test fun `waiting texts and catch-up are lime`() {
        val needs = TodayNeeds.of(inputs(pending = 1, catchUp = today))
        assertEquals(listOf("1 text", "Catch up"), needs.map { it.headline })
        assertTrue(needs.all { it.highlighted })
    }
}
