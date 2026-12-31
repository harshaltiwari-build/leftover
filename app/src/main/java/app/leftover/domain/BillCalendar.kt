package app.leftover.domain

import app.leftover.data.db.BillEntity
import app.leftover.data.db.EmiEntity
import java.time.LocalDate
import java.time.YearMonth

/** PAST is a day that went by before Leftover knew of any payment for the bill, so it can't say paid or late. */
enum class BillDayState { PAID, PAST, LATE, DUE }

data class BillOnDay(val name: String, val icon: String, val amount: Paise, val date: LocalDate, val state: BillDayState)

/** Every bill and EMI of a pay cycle on the day it falls. */
object BillCalendar {
    fun of(bills: List<BillEntity>, emis: List<EmiEntity>, cycle: PayCycle, today: LocalDate): List<BillOnDay> {
        val fromBills = bills.filter { !it.archived }.flatMap { b ->
            val paid = b.paidThroughEpochDay?.let(LocalDate::ofEpochDay)
            days(b.dueDay, cycle).filter { DueDates.fallsIn(b, YearMonth.from(it)) }.map { BillOnDay(b.name, b.icon, b.amount, it, state(it, paid, today)) }
        }
        val fromEmis = emis.filter { !it.archived }.flatMap { e ->
            val paid = e.paidThroughEpochDay?.let(LocalDate::ofEpochDay)
            val last = EmiSchedule.summary(e, today).lastDue ?: paid
            days(e.dueDay, cycle).filter { last != null && !it.isAfter(last) }.map { BillOnDay(e.name, "bank", e.monthlyAmount, it, state(it, paid, today)) }
        }
        return (fromBills + fromEmis).sortedWith(compareBy({ it.date }, { it.name }))
    }

    /** How many of the cycle's payments are marked paid, out of all of them but the days it can't speak for. */
    fun paidOf(bills: List<BillEntity>, emis: List<EmiEntity>, cycle: PayCycle, today: LocalDate): Pair<Int, Int> {
        val all = of(bills, emis, cycle, today).filter { it.state != BillDayState.PAST }
        return all.count { it.state == BillDayState.PAID } to all.size
    }

    /** The cycle in weeks from Monday, with null where a week runs outside it. */
    fun weeks(cycle: PayCycle): List<List<LocalDate?>> {
        val lead = List<LocalDate?>(cycle.start.dayOfWeek.value - 1) { null }
        val days = generateSequence(cycle.start) { it.plusDays(1) }.takeWhile { !it.isAfter(cycle.end) }.toList()
        return (lead + days).chunked(7).map { week -> week + List(7 - week.size) { null } }
    }

    /** The bill to ask "Did you pay?" about: due today or earlier and not marked paid, oldest first. */
    fun toAsk(ledger: Ledger, bills: List<BillEntity>, skip: Set<Long> = emptySet()): Pair<BillEntity, LocalDate>? = bills
        .filter { !it.archived && it.id !in skip }
        .map { it to ledger.billNextDue(it) }
        .filter { !it.second.isAfter(ledger.today) }
        .minByOrNull { it.second }

    private fun days(dueDay: Int, cycle: PayCycle): List<LocalDate> =
        generateSequence(YearMonth.from(cycle.start)) { it.plusMonths(1) }.takeWhile { !it.isAfter(YearMonth.from(cycle.end)) }
            .map { DueDates.occurrence(dueDay, it) }.filter(cycle::contains).toList()

    private fun state(date: LocalDate, paidThrough: LocalDate?, today: LocalDate) = when {
        paidThrough != null && !date.isAfter(paidThrough) -> BillDayState.PAID
        !date.isBefore(today) -> BillDayState.DUE
        paidThrough == null -> BillDayState.PAST
        else -> BillDayState.LATE
    }
}
