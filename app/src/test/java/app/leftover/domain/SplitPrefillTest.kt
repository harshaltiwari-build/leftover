package app.leftover.domain

import app.leftover.data.db.SharedExpenseEntity
import app.leftover.data.db.SplitShareEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitPrefillTest {
    private fun expense(total: Long, paidBy: Long = ME) = SharedExpenseEntity(id = 1, title = "Cab", total = total, paidBy = paidBy, occurredAt = 0)
    private fun share(person: Long, amount: Long) = SplitShareEntity(expenseId = 1, personId = person, amount = amount)

    @Test fun `an equal split with a stray paisa reopens as equally`() {
        val p = SplitPrefill.from(expense(100), listOf(share(ME, 34), share(2, 33), share(3, 33)), accountId = 5)
        assertNull(p.exact)
        assertEquals("1", p.digits)
        assertEquals(setOf(2L, 3L), p.friends)
        assertEquals(true, p.meIn)
        assertEquals(5L, p.accountId)
    }

    @Test fun `an uneven split reopens as exact amounts`() {
        val p = SplitPrefill.from(expense(rupees(500)), listOf(share(ME, rupees(100)), share(2, rupees(400))), null)
        assertEquals(mapOf(ME to "100", 2L to "400"), p.exact)
    }

    @Test fun `a friend who paid but owes nothing stays in the split`() {
        val p = SplitPrefill.from(expense(rupees(300), paidBy = 7), listOf(share(ME, rupees(300))), null)
        assertEquals(setOf(7L), p.friends)
        assertEquals(true, p.meIn)
    }
}
