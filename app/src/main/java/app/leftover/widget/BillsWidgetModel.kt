package app.leftover.widget

import app.leftover.data.Snapshot
import app.leftover.domain.Paise
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** One upcoming bill on the bills widget. [daysAway] is negative when the bill is overdue. */
data class BillDueLine(val id: Long, val name: String, val amount: Paise, val due: LocalDate, val daysAway: Int) {
    /** "Overdue", "Today", "Tomorrow", "In 5 days" or "On 28 Dec". */
    val whenText: String get() = when {
        daysAway < 0 -> "Overdue"
        daysAway == 0 -> "Today"
        daysAway == 1 -> "Tomorrow"
        daysAway <= 7 -> "In $daysAway days"
        else -> "On ${due.dayOfMonth} ${due.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)}"
    }
}

/** What the bills widget draws: the next unpaid bills, soonest (or overdue) first. */
data class BillsWidgetModel(val ready: Boolean, val hidden: Boolean, val lines: List<BillDueLine>, val dueThisWeek: Paise, val total: Int) {
    companion object {
        const val HORIZON_DAYS = 35L
        val Empty = BillsWidgetModel(false, false, emptyList(), 0, 0)

        fun from(snapshot: Snapshot, limit: Int = 4): BillsWidgetModel =
            of(snapshot.bills, snapshot.ledger, snapshot.settings.onboarded, snapshot.settings.hideBalances, limit)

        fun of(bills: List<app.leftover.data.db.BillEntity>, ledger: app.leftover.domain.Ledger, ready: Boolean, hidden: Boolean, limit: Int = 4): BillsWidgetModel {
            val all = bills.filter { !it.archived }.map { bill ->
                val due = ledger.billNextDue(bill)
                BillDueLine(bill.id, bill.name, bill.amount, due, ChronoUnit.DAYS.between(ledger.today, due).toInt())
            }.filter { it.daysAway <= HORIZON_DAYS }.sortedWith(compareBy<BillDueLine> { it.due }.thenBy { it.name })
            return BillsWidgetModel(
                ready = ready,
                hidden = hidden,
                lines = all.take(limit),
                dueThisWeek = all.filter { it.daysAway <= 7 }.sumOf { it.amount },
                total = all.size,
            )
        }
    }
}
