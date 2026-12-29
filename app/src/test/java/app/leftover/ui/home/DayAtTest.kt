package app.leftover.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class DayAtTest {
    @Test fun findsTheDayUnderTheFinger() {
        assertEquals(0, dayAt(0f, 310, 31, 20))
        assertEquals(4, dayAt(45f, 310, 31, 20))
    }

    @Test fun staysOnDaysThatHaveCome() {
        assertEquals(19, dayAt(309f, 310, 31, 20))
        assertEquals(0, dayAt(-40f, 310, 31, 20))
        assertEquals(0, dayAt(200f, 0, 31, 1))
    }
}
