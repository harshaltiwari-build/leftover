package app.leftover.ui

import app.leftover.data.db.BillEntity
import app.leftover.domain.DueDates
import app.leftover.ui.plan.changed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BillChangeTest {
    private val bill = BillEntity(id = 7, name = "Rent", amount = 900_050, dueDay = 5, icon = "home", accountId = 1)
    private fun BillEntity.on(day: Int) = changed(name, amount, day, accountId, remindDaysBefore, isSubscription)

    // Paid on the 5th, then moved to the 20th of the same month: it must not be asked for again until next month.
    @Test fun `a month that was paid stays paid when the due day moves`() {
        val today = LocalDate.of(2026, 12, 10)
        val moved = bill.copy(paidThroughEpochDay = LocalDate.of(2026, 12, 5).toEpochDay()).on(20)
        assertEquals(LocalDate.of(2027, 1, 20), DueDates.nextUnpaid(moved.dueDay, moved.paidThroughEpochDay?.let(LocalDate::ofEpochDay), today))
        val back = bill.copy(dueDay = 20, paidThroughEpochDay = LocalDate.of(2026, 12, 20).toEpochDay()).on(5)
        assertEquals(LocalDate.of(2027, 1, 5), DueDates.nextUnpaid(back.dueDay, back.paidThroughEpochDay?.let(LocalDate::ofEpochDay), today))
    }

    @Test fun `a bill never paid has nothing to move, and the rest is kept`() {
        val moved = bill.on(31)
        assertNull(moved.paidThroughEpochDay)
        assertEquals(bill.copy(dueDay = 31), moved)
    }

    @Test fun `a new name brings its own icon`() {
        assertEquals("wifi", bill.changed("Wi-Fi", 100, 5, 1, 1, false).icon)
    }
}
