package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountTotalsTest {
    private val balances = mapOf(1L to rupees(20_000), 2L to rupees(-2_600), 3L to rupees(-5_000), 4L to rupees(-3_00_000), 5L to rupees(40_000), 6L to rupees(700))
    private fun account(id: Long, type: AccountType) = AccountEntity(id = id, name = "$id", type = type, openingBalance = 0, includeInLeft = true)

    @Test fun `what you have and what you owe are kept apart`() {
        val all = listOf(account(1, AccountType.BANK), account(2, AccountType.CASH), account(3, AccountType.CARD), account(4, AccountType.LOAN), account(5, AccountType.INVESTMENT))
        val totals = AccountTotals.of(all, balances::getValue, rupees(17_400))
        assertEquals(rupees(57_400), totals.have)
        assertEquals(rupees(3_05_000), totals.owe)
        assertEquals(rupees(17_400), totals.toSpend)
    }

    @Test fun `an overpaid card doesn't hide what you owe on another`() =
        assertEquals(rupees(5_000), AccountTotals.of(listOf(account(3, AccountType.CARD), account(6, AccountType.CARD)), balances::getValue, 0).owe)

    @Test fun `every kind of account has one place in the list`() =
        assertEquals(AccountType.entries.toList(), AccountTotals.sections.flatMap { it.second }.sortedBy { it.ordinal })

    @Test fun `amounts are grouped the Indian way as you type`() {
        assertEquals("", AccountForm.grouped(""))
        assertEquals("999", AccountForm.grouped("999"))
        assertEquals("1,000", AccountForm.grouped("1000"))
        assertEquals("12,34,567", AccountForm.grouped("1234567"))
        assertEquals("-2,600", AccountForm.grouped("-2600"))
    }
}
