package app.leftover.domain

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import java.time.LocalDate
import java.time.YearMonth

/** One month of a goal: what went in (less what came out) and how much was saved by its end. */
data class GoalMonth(val month: YearMonth, val added: Paise, val total: Paise)

object GoalMonths {
    /** From the first deposit to this month, oldest first, at most the last [max]. Quiet months are included, so gaps show. */
    fun of(transactions: List<TransactionEntity>, goalId: Long, today: LocalDate, max: Int = 12): List<GoalMonth> {
        val moved = transactions.filter { it.goalId == goalId && (it.type == TxType.GOAL_SAVE || it.type == TxType.GOAL_WITHDRAW) }
            .groupBy { YearMonth.from(it.occurredAt.toLocalDate()) }
            .mapValues { (_, list) -> list.sumOf { if (it.type == TxType.GOAL_SAVE) it.amount else -it.amount } }
        val first = moved.keys.minOrNull() ?: return emptyList()
        val last = maxOf(YearMonth.from(today), moved.keys.max())
        var total = 0L
        return generateSequence(first) { it.plusMonths(1) }.takeWhile { !it.isAfter(last) }
            .map { month -> val added = moved[month] ?: 0L; total += added; GoalMonth(month, added, total) }.toList().takeLast(max)
    }
}
