package app.leftover.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Sums on the amount keypad: "450+36" is ₹486. The sum is kept as typed, × and ÷ go before + and −, and the answer is
 * rounded to whole rupees unless paise were typed, so ₹100 ÷ 3 is ₹33 and 99.50 + 20 is ₹119.50.
 */
object AmountCalculator {
    const val DIVIDE = "÷"
    const val TIMES = "×"
    const val MINUS = "−"
    const val PLUS = "+"
    val operators = listOf(DIVIDE, TIMES, MINUS, PLUS)

    private const val MAX_LENGTH = 40
    private val max = BigDecimal(9_999_999)

    private fun isOperator(ch: Char) = ch.toString() in operators

    fun isSum(typed: String): Boolean = typed.any(::isOperator)

    fun press(typed: String, key: String): String {
        val last = typed.takeLastWhile { !isOperator(it) }
        return when {
            key == KeypadInput.DELETE -> typed.dropLast(1)
            key in operators -> when {
                typed.isEmpty() -> typed
                last.isEmpty() -> typed.dropLast(1) + key
                typed.length >= MAX_LENGTH -> typed
                else -> typed + key
            }
            typed.length >= MAX_LENGTH -> typed
            else -> typed.dropLast(last.length) + KeypadInput.press(last, key)
        }
    }

    /** The sum's value in whole rupees. A trailing operator is ignored. Null when it can't be an amount: nothing typed, ÷ 0, below 0, or too big. */
    fun result(typed: String): Long? = total(typed)?.setScale(0, RoundingMode.HALF_UP)?.toLong()

    private fun total(typed: String): BigDecimal? {
        val sum = typed.trimEnd(::isOperator)
        if (sum.isEmpty()) return null
        val numbers = sum.split(*operators.toTypedArray()).map { it.toBigDecimalOrNull() ?: return null }
        val signs = sum.filter(::isOperator).map { it.toString() }
        // × and ÷ fold into the number before them; what's left is only + and −.
        val terms = mutableListOf(numbers.first())
        signs.forEachIndexed { i, sign ->
            val n = numbers[i + 1]
            when (sign) {
                TIMES -> terms[terms.lastIndex] = terms.last().multiply(n, MathContext.DECIMAL64)
                DIVIDE -> { if (n.signum() == 0) return null; terms[terms.lastIndex] = terms.last().divide(n, MathContext.DECIMAL64) }
                MINUS -> terms += n.negate()
                else -> terms += n
            }
        }
        val total = terms.fold(BigDecimal.ZERO, BigDecimal::add)
        return if (total.signum() < 0 || total > max) null else total
    }

    /** What the amount display and Save use: the digits typed, or the answer to a sum ("" when it has none). */
    fun digits(typed: String): String {
        if (!isSum(typed)) return typed
        val paise = '.' in typed
        val answer = total(typed)?.setScale(if (paise) 2 else 0, RoundingMode.HALF_UP)?.takeIf { it.signum() > 0 } ?: return ""
        return if (paise) answer.toPlainString().removeSuffix(".00") else answer.toPlainString()
    }

    /** The sum with spaces and Indian grouping, for the line above the answer: "1,250 + 36". */
    fun display(typed: String): String = Regex("[\\d.]+|[^\\d.]").findAll(typed).joinToString(" ") { m -> if (m.value[0].isDigit()) KeypadInput.display(m.value) else m.value }
}
