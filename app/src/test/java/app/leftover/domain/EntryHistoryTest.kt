package app.leftover.domain

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What an entry's history says changed. */
class EntryHistoryTest {
    private val entry = TransactionEntity(id = 7, type = TxType.EXPENSE, amount = 3_000, accountId = 1, categoryId = 1, merchant = "Chai", note = "", occurredAt = 1_798_000_000_000)
    private fun said(after: TransactionEntity) = EntryHistory.changes(entry, after, { if (it == 1L) "HDFC" else "Cash" }, { if (it == 1L) "Coffee" else null }, 99, ZoneOffset.UTC).map { Triple(it.what, it.was, it.now) }

    @Test fun `nothing changed says nothing`() = assertTrue(said(entry).isEmpty())

    @Test fun `each thing that changed is said once, in words`() = assertEquals(
        listOf(Triple("Amount", "₹30", "₹300.50"), Triple("Category", "Coffee", "None"), Triple("Account", "HDFC", "Cash"), Triple("Note", "None", "with Riya")),
        said(entry.copy(amount = 30_050, accountId = 2, categoryId = null, note = "with Riya")),
    )

    @Test fun `another time on the same day is a change, and seconds aren't`() {
        assertEquals(listOf("Time"), said(entry.copy(occurredAt = entry.occurredAt + 3_600_000)).map { it.first })
        assertTrue(said(entry.copy(occurredAt = entry.occurredAt / 60_000 * 60_000)).isEmpty())
    }

    @Test fun `what only its own page shows isn't in the history`() = assertTrue(said(entry.copy(receiptFile = "a.jpg", excludeFromBudgets = true)).isEmpty())

    @Test fun `a change belongs to its entry and its moment`() = assertEquals(7L to 99L, EntryHistory.changes(entry, entry.copy(amount = 1), { null }, { null }, 99).single().let { it.transactionId to it.at })

    @Test fun `every way in has words`() = TxSource.entries.forEach { assertTrue(EntryHistory.origin(it).isNotBlank()) }
}
