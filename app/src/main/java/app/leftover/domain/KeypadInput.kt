package app.leftover.domain

/** Keypad behaviour shared by every amount entry screen. The amount is kept as the digits the user typed. */
object KeypadInput {
    const val DELETE = "del"
    const val DOUBLE_ZERO = "00"
    const val POINT = "."
    const val MAX_DIGITS = 7

    fun press(current: String, key: String): String = when (key) {
        DELETE -> current.dropLast(1)
        POINT -> if ('.' in current) current else current.ifEmpty { "0" } + POINT
        DOUBLE_ZERO -> if ('.' in current) press(press(current, "0"), "0") else if (current.isEmpty()) current else (current + "00").take(MAX_DIGITS)
        else -> when {
            '.' in current -> if (current.substringAfter('.').length >= 2) current else current + key
            current.length >= MAX_DIGITS -> current
            current == "0" -> key
            else -> current + key
        }
    }

    /** The typed amount as paise, or 0 when nothing is typed. */
    fun toPaise(digits: String): Paise = (digits.substringBefore('.').toLongOrNull() ?: 0L) * 100 + (digits.substringAfter('.', "").take(2).padEnd(2, '0').toLongOrNull() ?: 0L)

    /** Digits grouped the Indian way for display, "0" when empty. */
    fun display(digits: String): String = if (digits.isEmpty()) "0" else Money.groupIndian(digits.substringBefore('.').toLongOrNull() ?: 0L) + if ('.' in digits) "." + digits.substringAfter('.') else ""
}
