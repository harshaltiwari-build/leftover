package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedPaymentTest {
    @Test fun `reads amount and payee from common shared lines`() {
        assertEquals(SharedPayment(rupees(500), "Rohan Sharma"), SharedPaymentParser.parse("Paid ₹500 to Rohan Sharma"))
        assertEquals(SharedPayment(125_000, "Zepto"), SharedPaymentParser.parse("₹1,250.00 sent to Zepto via UPI"))
        assertEquals(SharedPayment(rupees(349), "Jio Prepaid"), SharedPaymentParser.parse("Payment of Rs. 349 to Jio Prepaid on 25 Oct was successful."))
        assertEquals(SharedPayment(rupees(80), "Chai Point"), SharedPaymentParser.parse("INR 80 paid to Chai Point, UPI ref 6123"))
    }

    @Test fun `missing parts stay empty`() {
        assertEquals(SharedPayment(null, ""), SharedPaymentParser.parse(null))
        assertEquals(SharedPayment(rupees(200), ""), SharedPaymentParser.parse("₹200"))
        assertNull(SharedPaymentParser.parse("Check out this screenshot").amount)
        assertEquals("", SharedPaymentParser.parse("₹50 paid to you").payee)
    }

    @Test fun `a bank's own text names the place and says which way the money went`() {
        val paid = SharedPaymentParser.parse("Rs.349.00 debited from A/c XX1234 on 31-12-26 to VPA swiggy@icici SWIGGY. UPI Ref 636512345678")
        assertEquals(SharedPayment(rupees(349), "Swiggy"), paid)
        val received = SharedPaymentParser.parse("Rs.5,000.00 credited to A/c XX1234 on 31-12-26 by VPA rohan@okhdfc. UPI Ref 636512345679")
        assertEquals(rupees(5_000), received.amount)
        assertEquals(true, received.income)
    }
}
