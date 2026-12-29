package app.leftover.domain

import app.leftover.data.db.TxType

/**
 * Spending added up day by day: this cycle so far against the whole of the last one. Counts exactly what
 * [Ledger.totalSpent] counts, so the end of each line is the number shown elsewhere.
 */
data class SpendingPace(val now: List<Paise>, val before: List<Paise>, val totalDays: Int) {
    val day: Int get() = now.size

    /** What went out on each day so far. A day that only got money back counts as nothing. */
    val daily: List<Paise> get() = now.mapIndexed { i, total -> (total - (now.getOrNull(i - 1) ?: 0L)).coerceAtLeast(0L) }
    val spent: Paise get() = now.lastOrNull() ?: 0L

    /** Last cycle's spending by this same day of the cycle. */
    val spentBefore: Paise get() = before.getOrNull(day - 1) ?: before.lastOrNull() ?: 0L
    val hasHistory: Boolean get() = before.any { it > 0 }

    companion object {
        fun of(ledger: Ledger): SpendingPace {
            val today = ledger.cycle.dayOfCycle(ledger.today).coerceIn(1, ledger.cycle.totalDays)
            val previous = ledger.cycle.previous()
            return SpendingPace(cumulative(ledger, ledger.cycle).take(today), cumulative(ledger, previous), ledger.cycle.totalDays)
        }

        /** A cycle that's over, all of its days. */
        fun of(ledger: Ledger, cycle: PayCycle): SpendingPace = SpendingPace(cumulative(ledger, cycle), cumulative(ledger, cycle.previous()), cycle.totalDays)

        private fun cumulative(ledger: Ledger, cycle: PayCycle): List<Paise> {
            val perDay = LongArray(cycle.totalDays)
            for (tx in ledger.transactions) {
                val amount = when (tx.type) { TxType.EXPENSE -> tx.amount - tx.splitOthers; TxType.REFUND -> -tx.amount; else -> continue }
                val date = tx.occurredAt.toLocalDate()
                if (!tx.excludeFromBudgets && cycle.contains(date)) perDay[cycle.dayOfCycle(date) - 1] += amount
            }
            for (bill in ledger.shared.expenses) {
                val date = bill.occurredAt.toLocalDate()
                if (bill.paidBy != ME && cycle.contains(date)) perDay[cycle.dayOfCycle(date) - 1] += ledger.shared.shareOf(bill.id, ME)
            }
            return perDay.runningReduce(Long::plus)
        }
    }
}
