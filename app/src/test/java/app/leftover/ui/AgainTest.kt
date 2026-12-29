package app.leftover.ui

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxFeeling
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.domain.rupees
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "Again" copies what the entry was, and nothing that belonged to that one payment. */
class AgainTest {
    @Test fun `a repeat is a fresh entry, dated now`() {
        val chai = TransactionEntity(
            id = 9, type = TxType.EXPENSE, amount = rupees(20), categoryId = 3, accountId = 2, merchant = "Chai Point", note = "", occurredAt = 1,
            source = TxSource.SCAN, receiptFile = "r.jpg", feeling = TxFeeling.REGRET,
        )
        val copy = again(chai, now = 500)
        assertEquals(0L, copy.id)
        assertEquals(listOf(chai.amount, chai.categoryId, chai.accountId, chai.merchant, 500L), listOf(copy.amount, copy.categoryId, copy.accountId, copy.merchant, copy.occurredAt))
        assertNull(copy.receiptFile)
        assertNull(copy.feeling)
    }
}
