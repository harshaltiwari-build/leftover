package app.leftover.domain

import app.leftover.data.db.BillEntity
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What one "Needs you" tile on Today is about. Listed most urgent first. */
enum class NeedKind { BACKUP_FAILED, REVIEW, BILL, OVER_PACE, CATCH_UP, OWED, MANDATES }

/** One tile: a short label, the headline, and whether it's drawn filled in (things waiting on a tap). */
data class Need(val kind: NeedKind, val label: String, val headline: String, val highlighted: Boolean = false, val id: Long? = null)

/**
 * The few things on Today that want the user's attention, most urgent first, at most [MAX]. Replaces the stack of
 * banners, the bill list and the insight card on the old Home: if nothing needs you, the list is empty.
 */
object TodayNeeds {
    const val MAX = 4
    const val BILL_DAYS = 7

    data class Inputs(
        val ledger: Ledger,
        val bills: List<BillEntity>,
        val pendingTexts: Int,
        val newMandates: Int,
        val catchUpSince: LocalDate?,
        val backupFailed: Boolean,
        val hidden: Boolean,
        /** A bill already asked about in its own card, so it isn't listed twice. */
        val askedBill: Long? = null,
    )

    fun of(input: Inputs): List<Need> {
        val ledger = input.ledger
        val needs = mutableListOf<Need>()
        if (input.backupFailed) needs += Need(NeedKind.BACKUP_FAILED, "Backup", "Didn't save", highlighted = true)
        if (input.pendingTexts > 0) needs += Need(NeedKind.REVIEW, "To review", "${input.pendingTexts} ${if (input.pendingTexts == 1) "text" else "texts"}", highlighted = true)
        input.bills.filter { !it.archived && it.id != input.askedBill }
            .map { it to ledger.billNextDue(it) }
            .filter { (_, due) -> ChronoUnit.DAYS.between(ledger.today, due) <= BILL_DAYS }
            .sortedBy { it.second }
            .take(2)
            .forEach { (bill, due) -> needs += Need(NeedKind.BILL, bill.name, whenDue(due, ledger.today), id = bill.id) }
        PaceWarning.worst(ledger)?.let { w ->
            needs += Need(NeedKind.OVER_PACE, w.category.name, if (w.alreadyOver) "Over limit" else "Over pace")
        }
        input.catchUpSince?.let { needs += Need(NeedKind.CATCH_UP, "Bank texts", "Catch up", highlighted = true) }
        if (input.newMandates > 0) needs += Need(NeedKind.MANDATES, "AutoPay", "${input.newMandates} new")
        val owed = ledger.leftToSpend.comingBack
        if (owed > 0) needs += Need(NeedKind.OWED, "Friends owe", Money.display(owed, input.hidden))
        return needs.take(MAX)
    }

    /** "Overdue", "Today", "Tomorrow" or "In 3 days". */
    fun whenDue(due: LocalDate, today: LocalDate): String = when (val days = ChronoUnit.DAYS.between(today, due)) {
        in Long.MIN_VALUE..-1 -> "Overdue"
        0L -> "Today"
        1L -> "Tomorrow"
        else -> "In $days days"
    }
}
