package app.leftover.ui.components

import app.leftover.domain.Buddy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatTest {
    private val seat = Seat()

    @Test fun `the one beside the title is the only one`() {
        seat.title()
        assertFalse(seat.take("goals")); assertFalse(seat.free)
        // Scrolled away or not, nobody takes its place.
        seat.leave("goals"); assertFalse(seat.take("bills"))
        assertTrue(seat.lets(Buddy.NAKSHA))
    }

    @Test fun `with nobody beside the title the first one stays, until it goes`() {
        assertTrue(seat.free); assertTrue(seat.take("empty")); assertTrue(seat.take("empty"))
        assertFalse(seat.take("another")); assertFalse(seat.lets(Buddy.PENNY))
        seat.leave("another"); assertFalse(seat.free)
        seat.leave("empty"); assertTrue(seat.take("another"))
    }

    @Test fun `a picture of several friends has the page to itself, until it goes`() {
        seat.several(true)
        assertFalse(seat.lets(Buddy.NOTE)); assertFalse(seat.take("empty"))
        seat.several(false)
        assertTrue(seat.lets(Buddy.NOTE)); assertTrue(seat.take("empty"))
    }

    @Test fun `your picture never meets itself`() {
        seat.picture(Buddy.PENNY)
        assertFalse(seat.lets(Buddy.PENNY)); assertTrue(seat.lets(Buddy.SAMOSA)); assertTrue(seat.free)
    }
}
