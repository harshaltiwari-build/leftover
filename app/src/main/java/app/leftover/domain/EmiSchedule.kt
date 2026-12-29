package app.leftover.domain

import app.leftover.data.db.EmiEntity
import java.time.LocalDate
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong

/** What is left on an EMI, and what paying some of it off early would change. */
data class EmiSummary(
    val remainingMonths: Int,
    val remainingToPay: Paise,
    /** The part of what is left that is still loan principal; equals [remainingToPay] when no rate is known. */
    val outstanding: Paise,
    val nextDue: LocalDate?,
    val lastDue: LocalDate?,
)

object EmiSchedule {
    fun running(emis: List<EmiEntity>): List<EmiEntity> = emis.filter { !it.archived && it.remainingMonths > 0 }

    /** What the plans still running take each month. */
    fun monthly(emis: List<EmiEntity>): Paise = running(emis).sumOf { it.monthlyAmount }

    /** The plans whose next instalment falls on or before [last], with the day it does. */
    fun dueBy(emis: List<EmiEntity>, today: LocalDate, last: LocalDate): List<Pair<EmiEntity, LocalDate>> =
        running(emis).mapNotNull { emi -> summary(emi, today).nextDue?.takeIf { !it.isAfter(last) }?.let { emi to it } }

    fun monthlyRate(annualRateBps: Int?): Double = (annualRateBps ?: 0) / 10_000.0 / 12.0

    /** Principal still owed: the value today of the instalments left, at the monthly interest rate. */
    fun outstanding(monthly: Paise, months: Int, annualRateBps: Int?): Paise {
        if (months <= 0) return 0
        val r = monthlyRate(annualRateBps)
        if (r <= 0.0) return monthly * months
        return (monthly * (1 - (1 + r).pow(-months)) / r).roundToLong()
    }

    fun summary(emi: EmiEntity, today: LocalDate): EmiSummary {
        val left = emi.remainingMonths
        if (left == 0) return EmiSummary(0, 0, 0, null, null)
        val next = DueDates.nextUnpaid(emi.dueDay, emi.paidThroughEpochDay?.let(LocalDate::ofEpochDay), today)
        return EmiSummary(
            remainingMonths = left,
            remainingToPay = emi.monthlyAmount * left,
            outstanding = outstanding(emi.monthlyAmount, left, emi.annualRateBps),
            nextDue = next,
            lastDue = next.plusMonths((left - 1).toLong()),
        )
    }
}
