package app.leftover.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class GoalStatus { DONE, ON_TRACK, BEHIND, STEADY }

data class GoalProgress(
    val saved: Paise,
    val target: Paise,
    val perCycle: Paise,
    val finishDate: LocalDate?,
    val status: GoalStatus,
    /** How much more per cycle would be needed to hit the target date; 0 when on track or no date. */
    val shortfallPerCycle: Paise,
) {
    val fraction: Float get() = if (target <= 0) 0f else (saved.toFloat() / target).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100).toInt()
}

/** What this goal takes out of every payday: nothing while its set-aside is switched off. */
val app.leftover.data.db.GoalEntity.setAside: Paise get() = if (autoSave) perCycle else 0L

/** A goal changed after it was started. */
object GoalEdit {
    /** Whole rupees each payday that cover [remaining] over [paydays]. */
    fun share(remaining: Paise, paydays: Int): Paise {
        val n = paydays.coerceAtLeast(1)
        return ((remaining.coerceAtLeast(0) + n - 1) / n + 99) / 100 * 100
    }

    /**
     * [goal] with a new name, price, date or colour. A new price or date works out a new share for each payday, so a
     * corrected typo doesn't go on holding back the old amount; anything else leaves the saving as you set it.
     */
    fun of(goal: app.leftover.data.db.GoalEntity, name: String, target: Paise, day: LocalDate?, cover: String, saved: Paise, nextPayday: LocalDate): app.leftover.data.db.GoalEntity {
        val remaining = (target - saved).coerceAtLeast(0)
        val moved = target != goal.target || day?.toEpochDay() != goal.targetEpochDay
        val each = when {
            !moved || remaining == 0L -> goal.perCycle
            day != null -> share(remaining, GoalPace.paydaysUntil(nextPayday, day))
            else -> goal.perCycle.coerceAtMost(remaining)
        }
        return goal.copy(name = name.trim().ifBlank { goal.name }, target = target, targetEpochDay = day?.toEpochDay(), cover = cover, perCycle = each)
    }
}

/** How fast a goal fills up when [perCycle] is set aside on every payday. */
object GoalPace {
    /** Paydays still needed to cover [remaining], or null when nothing is being set aside. */
    fun cyclesNeeded(remaining: Paise, perCycle: Paise): Int? = when {
        remaining <= 0 -> 0
        perCycle <= 0 -> null
        else -> ((remaining + perCycle - 1) / perCycle).toInt()
    }

    /** The first deposit lands on [nextPayday]; each further one a month later. */
    fun finishDate(nextPayday: LocalDate, cycles: Int): LocalDate = nextPayday.plusMonths((cycles - 1).coerceAtLeast(0).toLong())

    fun paydaysUntil(nextPayday: LocalDate, targetDate: LocalDate): Int {
        if (targetDate.isBefore(nextPayday)) return 0
        return (ChronoUnit.MONTHS.between(nextPayday, targetDate) + 1).toInt()
    }

    fun progress(saved: Paise, target: Paise, perCycle: Paise, targetDate: LocalDate?, nextPayday: LocalDate): GoalProgress {
        val remaining = (target - saved).coerceAtLeast(0)
        if (remaining == 0L) return GoalProgress(saved, target, perCycle, null, GoalStatus.DONE, 0)
        val cycles = cyclesNeeded(remaining, perCycle)
        val finish = cycles?.let { finishDate(nextPayday, it) }
        if (targetDate == null) return GoalProgress(saved, target, perCycle, finish, GoalStatus.STEADY, 0)
        val available = paydaysUntil(nextPayday, targetDate).coerceAtLeast(1)
        val neededPerCycle = (remaining + available - 1) / available
        val behind = finish == null || finish.isAfter(targetDate)
        return GoalProgress(saved, target, perCycle, finish, if (behind) GoalStatus.BEHIND else GoalStatus.ON_TRACK, if (behind) (neededPerCycle - perCycle).coerceAtLeast(0) else 0)
    }
}

/** A goal that won't reach its date at the current saving, with the two ways to catch up. */
data class BehindGoal(
    val goal: app.leftover.data.db.GoalEntity,
    val progress: GoalProgress,
) {
    /** Setting aside this much each payday reaches the target by its date. */
    val raiseTo: Paise get() = goal.perCycle + progress.shortfallPerCycle

    /** Whether setting aside [raiseTo] each payday fits in what usually comes in (always, when that isn't known). */
    fun canRaise(usualIncome: Paise): Boolean = usualIncome <= 0 || raiseTo <= usualIncome

    /** When it would be done at the current saving; null when nothing is being set aside. */
    val newDate: LocalDate? get() = progress.finishDate
}

object GoalsBehind {
    /** Dated, unfinished goals that won't make it, biggest gap first. One whose set-aside you switched off isn't behind: you add to it yourself. */
    fun of(ledger: Ledger): List<BehindGoal> = ledger.goals.filter { !it.archived && it.autoSave && it.targetEpochDay != null }
        .map { goal ->
            BehindGoal(goal, GoalPace.progress(ledger.goalSaved(goal.id), goal.target, goal.perCycle, goal.targetEpochDay?.let(LocalDate::ofEpochDay), ledger.cycle.nextPayday))
        }
        .filter { it.progress.status == GoalStatus.BEHIND }
        .sortedByDescending { it.progress.shortfallPerCycle }
}
