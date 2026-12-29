package app.leftover.domain

import app.leftover.data.db.PersonEntity
import app.leftover.data.db.SharedExpenseEntity
import app.leftover.data.db.SplitShareEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderTextTest {
    @Test fun saysHowMuchWhatForAndWhereToPay() {
        assertEquals(
            "Hi Priya, a small reminder about ₹1,350 for Dinner, Cab and 2 more. You can pay me by UPI at asha@okbank. Thanks!",
            ReminderText.of("Priya Shah", rupees(1350), listOf("Dinner", "Cab", "Tea", "Snacks"), "asha@okbank"),
        )
        assertEquals("Hi Priya, a small reminder about ₹33.50. Thanks!", ReminderText.of("Priya", 3350, emptyList(), null))
        assertEquals("Hi Priya, a small reminder about ₹50 for Dinner and Cab. Thanks!", ReminderText.of("Priya", rupees(50), listOf("Dinner", "Cab", "Dinner"), " "))
    }

    @Test fun namesOnlyTheNewestBillsStillUnpaid() {
        fun bill(id: Long, title: String, paidBy: Long = ME) = SharedExpenseEntity(id = id, title = title, total = rupees(200), paidBy = paidBy, occurredAt = id * 86_400_000L)
        val bills = listOf(bill(1, "Old"), bill(2, "Cab"), bill(3, "Dinner"), bill(4, "Theirs", paidBy = 7))
        val shares = bills.flatMap { listOf(SplitShareEntity(expenseId = it.id, personId = ME, amount = rupees(100)), SplitShareEntity(expenseId = it.id, personId = 7, amount = rupees(100))) }
        val book = SharedBook(listOf(PersonEntity(id = 7, name = "Priya")), emptyList(), emptyList(), bills, shares, emptyList())
        assertEquals(listOf("Dinner", "Cab"), ReminderText.openBills(book, 7, rupees(150)).map { it.title })
        assertEquals(listOf("Dinner"), ReminderText.openBills(book, 7, rupees(100)).map { it.title })
    }
}
