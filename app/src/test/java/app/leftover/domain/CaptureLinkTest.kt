package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CaptureLinkTest {
    @Test fun aFutureDebitIsNeverReadAsATransaction() {
        assertNull(SmsParser.parse("Rs 649.00 will be debited on 05-Nov-26 from A/c XX1234 for SPOTIFY via UPI AutoPay"))
    }

    @Test fun captureLinksAreStrict() {
        val ok = CaptureLink.parse("180", "Blue Tokai", "chai", "expense")!!
        assertEquals(SmsKind.DEBIT, ok.kind)
        assertEquals(18000L, ok.amount)
        assertEquals(SmsKind.CREDIT, CaptureLink.parse("1,250.50", null, null, "income")!!.kind)
        assertNull(CaptureLink.parse("0", "x", "", "expense"))
        assertNull(CaptureLink.parse("abc", "x", "", "expense"))
        assertNull(CaptureLink.parse("99999999999", "x", "", "expense"))
        assertNull(CaptureLink.parse("100", "x", "", "transfer"))
        assertEquals(40, CaptureLink.parse("100", "x".repeat(500), "", null)!!.merchant.length)
    }
}
