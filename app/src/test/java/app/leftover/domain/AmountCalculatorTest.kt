package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountCalculatorTest {
    private fun type(vararg keys: String) = keys.fold("") { typed, key -> AmountCalculator.press(typed, key) }

    @Test fun addsWhatWasTyped() {
        val typed = type("4", "5", "0", "+", "3", "6")
        assertEquals("450+36", typed)
        assertEquals("486", AmountCalculator.digits(typed))
        assertEquals("1,250 + 36", AmountCalculator.display("1250+36"))
    }

    @Test fun multiplyAndDivideGoFirst() {
        assertEquals(110L, AmountCalculator.result("50+20×3"))
        assertEquals(400L, AmountCalculator.result("500−300÷3"))
        assertEquals(24L, AmountCalculator.result("2×3×4"))
    }

    @Test fun theAnswerRoundsToWholeRupees() {
        assertEquals(333L, AmountCalculator.result("1000÷3"))
        assertEquals(1000L, AmountCalculator.result("1000÷3×3"))
        assertEquals(3L, AmountCalculator.result("5÷2"))
    }

    @Test fun aPlainAmountWorksAsBefore() {
        assertEquals("180", type("1", "8", "0"))
        assertEquals("180", AmountCalculator.digits("180"))
        assertEquals("500", type("5", KeypadInput.DOUBLE_ZERO))
        assertEquals("", AmountCalculator.digits(""))
    }

    @Test fun operatorsNeedANumberAndReplaceEachOther() {
        assertEquals("", type("+"))
        assertEquals("5×", type("5", "+", "×"))
        assertEquals(5L, AmountCalculator.result("5×"))
        assertEquals("5", type("5", "+", KeypadInput.DELETE))
        assertEquals("5+", type("5", "+", KeypadInput.DOUBLE_ZERO))
    }

    @Test fun answersThatCannotBeAnAmountGiveNone() {
        assertNull(AmountCalculator.result("5÷0"))
        assertNull(AmountCalculator.result("5−9"))
        assertNull(AmountCalculator.result("9999999×9"))
        assertEquals("", AmountCalculator.digits("5−5"))
    }

    @Test fun `paise are kept when they're typed`() {
        assertEquals("119.50", AmountCalculator.digits("99.50+20"))
        assertEquals("120", AmountCalculator.digits("99.50+20.50"))
        assertEquals("33", AmountCalculator.digits("100÷3"))
        assertEquals("1,250.5 + 36", AmountCalculator.display("1250.5+36"))
        assertEquals("5+0.", type("5", "+", KeypadInput.POINT))
    }
}
