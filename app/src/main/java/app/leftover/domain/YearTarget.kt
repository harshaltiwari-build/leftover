package app.leftover.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What you'd like to have in your accounts on 31 December of [year], and how far along you are. */
data class YearTarget(val year: Int, val target: Paise, val have: Paise, val today: LocalDate) {
    val end: LocalDate get() = LocalDate.of(year, 12, 31)
    val left: Paise get() = (target - have).coerceAtLeast(0)
    val reached: Boolean get() = have >= target
    val fraction: Float get() = if (target <= 0) 0f else (have.toDouble() / target).coerceIn(0.0, 1.0).toFloat()
    val over: Boolean get() = today.isAfter(end)

    /** What closes the gap each month, counting this one, rounded up to a whole rupee. */
    val perMonth: Paise get() {
        if (reached || over) return 0
        val months = ChronoUnit.MONTHS.between(today.withDayOfMonth(1), end.withDayOfMonth(1)) + 1
        return ((left + months - 1) / months + 99) / 100 * 100
    }

    companion object {
        /** The year a new target is for. In December there's too little of this one left, so it's the next. */
        fun yearFor(today: LocalDate): Int = if (today.monthValue == 12) today.year + 1 else today.year
    }
}
