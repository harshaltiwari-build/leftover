package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** Which app or place a bank text says was paid, in the wording different banks use. The texts are made up. */
class SmsPlacesTest {
    private fun place(text: String): String { val p = SmsParser.parse(text); assertNotNull(text, p); return MerchantNames.of(p!!.merchant) }

    @Test fun eachBanksWordingNamesThePlace() {
        assertEquals("Zomato", place("Sent Rs.250.00 From HDFC Bank A/C *1234 To ZOMATO On 28/12/26 Ref 629912345678 Not You? Call 18002586161/SMS BLOCK UPI to 7308080808"))
        assertEquals("Zomato", place("ICICI Bank Acct XX123 debited for Rs 250.00 on 28-Dec-26; ZOMATO credited. UPI:629912345678. Call 18002662 for dispute. SMS BLOCK 123 to 9215676766."))
        assertEquals("Zomato", place("INR 250.00 debited A/c no. XX1234 28-12-26, 19:02:11 UPI/P2M/629912345678/ZOMATO Not you? SMS BLOCKUPI Cust ID to 919951860002 Axis Bank"))
        assertEquals("Zomato", place("Dear UPI user A/C X1234 debited by 250.0 on date 28Dec26 trf to ZOMATO Refno 629912345678. If not u? call 1800111109. -SBI"))
        assertEquals("Zomato", place("Rs.250 Dr. from A/C XXXXXX1234 and Cr. to zomato@icici. Ref:629912345678. AvlBal:Rs5000.00(2026:12:28 19:02:11). Not you? Call 18005700 -BOB"))
        assertEquals("Zomato", place("Sent Rs.250.00 from Kotak Bank AC X1234 to zomato-order@ptybl on 28-12-26.UPI Ref 629912345678. Not you, kotak.com/fraud"))
        assertEquals("Amazon", place("INR 450.00 spent using ICICI Bank Card XX4321 on 28-Dec-26 on AMAZON. Avl Limit: INR 85,000.00. If not you, call 1800 2662/SMS BLOCK 4321 to 9215676766."))
        assertEquals("Swiggy", place("Spent INR 450 Axis Bank Card no. XX4321 28-12-26 19:02:11 IST SWIGGY Avl Limit: INR 85000 Not you? SMS BLOCK 4321 to 919951860002"))
        assertEquals("Uber", place("Rs.236.00 spent on your SBI Credit Card ending 4321 at UBER INDIA on 28/12/26. Trxn. not done by you? Report at https://sbicard.com/Dispute"))
    }

    @Test fun billingNamesBecomeTheShopYouKnow() {
        mapOf(
            "Bundl Technologies" to "Swiggy", "RAZ*SWIGGY" to "Swiggy", "swiggyinstamart" to "Instamart", "Kiranakart Technologies" to "Zepto", "PYU*Zepto" to "Zepto",
            "uberindia" to "Uber", "Ani Technologies" to "Ola", "Amazon Pay India" to "Amazon", "Avenue Supermarts" to "DMart", "Bigtree Entertainment" to "BookMyShow",
            "Dominos Pizza Andheri" to "Domino's", "Blue Tokai" to "Blue Tokai",
        ).forEach { (raw, shop) -> assertEquals(raw, shop, MerchantNames.of(raw)) }
    }

    @Test fun peopleAndUnknownShopsKeepTheirOwnName() {
        listOf("Rahul Kumar", "Tea Point", "Rahul Shell", "Sharma Medium Works", "Atm Mg Road", "Sri Sai Fruits").forEach { assertEquals(it, MerchantNames.of(it)) }
    }

    @Test fun aPaymentStandsCodeIsNotAName() {
        listOf("paytmqr281005050101", "gpay-11234567890", "bharatpe", "q123456789").forEach { assertEquals(it, "", MerchantNames.of(it)) }
        assertEquals("", place("Sent Rs.40.00 From HDFC Bank A/C *1234 To paytmqr2810050501@paytm On 28/12/26 Ref 629912345678"))
    }

    @Test fun aSharedBankTextIsReadToo() {
        val p = SharedPaymentParser.parse("ICICI Bank Acct XX123 debited for Rs 250.00 on 28-Dec-26; ZOMATO credited. UPI:629912345678. Call 18002662 for dispute.")
        assertEquals(25000L, p.amount); assertEquals("Zomato", p.payee)
    }
}
