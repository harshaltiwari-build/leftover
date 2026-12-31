package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.GoalEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Changing a goal after it was started, and switching its set-aside off. */
class GoalEditTest {
    private val today = LocalDate.of(2026, 11, 15)
    private val payday = LocalDate.of(2026, 12, 1)
    private val feb = LocalDate.of(2027, 2, 1)
    private val bank = AccountEntity(id = 1, name = "HDFC", type = AccountType.BANK, openingBalance = rupees(50_000), includeInLeft = true)
    private val goa = GoalEntity(id = 1, name = "Goa trip", target = rupees(30_000), perCycle = rupees(5_000), cover = "sky", targetEpochDay = feb.toEpochDay())
    private fun left(goal: GoalEntity) = Ledger(listOf(bank), emptyList(), emptyList(), listOf(goal), emptyList(), PayCycle.forPayday(1, today), today).leftToSpend
    private fun edit(goal: GoalEntity = goa, name: String = goal.name, target: Paise = goal.target, day: LocalDate? = goal.targetEpochDay?.let(LocalDate::ofEpochDay), cover: String = goal.cover, saved: Paise = 0) =
        GoalEdit.of(goal, name, target, day, cover, saved, payday)

    @Test fun `with its set-aside off a goal holds nothing back`() {
        assertEquals(rupees(45_000), left(goa).left)
        val off = left(goa.copy(autoSave = false))
        assertEquals(rupees(50_000), off.left)
        assertTrue(off.goals.isEmpty())
        // Switched on again, it's as it was.
        assertEquals(rupees(45_000), left(goa.copy(autoSave = false).copy(autoSave = true)).left)
    }

    @Test fun `a new name or colour leaves the saving as you set it`() {
        assertEquals(goa.copy(name = "Goa", cover = "mint"), edit(name = " Goa ", cover = "mint"))
        assertEquals("Goa trip", edit(name = "  ").name)
    }

    @Test fun `a new price is shared over the paydays that are left`() {
        // 1 Dec, 1 Jan, 1 Feb.
        assertEquals(rupees(4_000), edit(target = rupees(12_000)).perCycle)
        assertEquals(rupees(3_000), edit(target = rupees(12_000), saved = rupees(3_000)).perCycle)
        assertEquals(rupees(3_334), edit(target = rupees(10_000)).perCycle)
    }

    // Attack: three crore typed by mistake, then corrected. The old share must not go on holding everything back.
    @Test fun `a corrected typo stops holding back the old amount`() {
        val typo = goa.copy(target = rupees(30_000_250), perCycle = rupees(5_000_100))
        assertEquals(rupees(10_000), edit(typo, target = rupees(30_000)).perCycle)
        assertEquals(rupees(30_000), edit(typo.copy(targetEpochDay = null), target = rupees(30_000), day = null).perCycle)
    }

    @Test fun `a later date asks for less, and no date keeps your saving`() {
        assertEquals(rupees(5_000), edit(day = LocalDate.of(2027, 5, 1)).perCycle)
        assertEquals(rupees(2_500), edit(day = LocalDate.of(2027, 11, 1)).perCycle)
        val undated = edit(day = null)
        assertEquals(null, undated.targetEpochDay); assertEquals(rupees(5_000), undated.perCycle)
    }

    // Attack: a date before the next payday, and a price below what's already saved.
    @Test fun `edges don't divide by nothing or go below zero`() {
        assertEquals(rupees(30_000), edit(day = LocalDate.of(2026, 11, 20)).perCycle)
        val covered = edit(target = rupees(2_000), saved = rupees(6_000))
        assertEquals(rupees(5_000), covered.perCycle)
        assertEquals(GoalStatus.DONE, GoalPace.progress(rupees(6_000), covered.target, covered.setAside, feb, payday).status)
    }
}
