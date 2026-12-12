package app.leftover.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Attacks on the screenshot reader, each stating what was tried. */
class AttackTest {
    @Test fun `hostile screenshot text is read in bounded time`() {
        val today = LocalDate.of(2026, 11, 2)
        val nasty = listOf(
            "₹" + "9".repeat(200_000), "1," .repeat(100_000), ("To " + "a".repeat(50) + "\n").repeat(20_000), "\n".repeat(500_000),
            ("31 Oct 2026, 10:" + "5".repeat(10) + " pm\n").repeat(20_000), "UPI transaction ID\n" + "1".repeat(300_000), "*" + "1,".repeat(100_000),
            (("+91\n" + "1234\n").repeat(20_000)), "Rs." + " ".repeat(300_000) + "5",
        )
        nasty.forEach { text ->
            val start = System.nanoTime()
            runCatching { PaymentScreenshotParser.parse(text, today) }
            val ms = (System.nanoTime() - start) / 1_000_000
            assertTrue("took $ms ms on ${text.take(20)}", ms < 3_000)
        }
    }

    // Tried: absurd amounts in a receipt must never become an entry for billions.
    @Test fun `absurd amounts are refused not saved`() {
        assertNull(PaymentScreenshotParser.parse("To Rohan\n₹99,99,99,99,99,999\nCompleted", LocalDate.of(2026, 11, 2)).amount)
        assertNull(PaymentScreenshotParser.parse("To Rohan\n₹0\nCompleted", LocalDate.of(2026, 11, 2)).amount)
        assertNull(PaymentScreenshotParser.parse("To Rohan\n₹-500\nCompleted", LocalDate.of(2026, 11, 2)).amount)
    }
}
