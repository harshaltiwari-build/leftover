package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.BillEntity
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.GoalEntity
import app.leftover.data.db.PersonEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Who turns up, and what they do, follows what's going on with the money. */
class CastingTest {
    private val today = LocalDate.of(2026, 11, 15)
    private fun at(d: LocalDate, hour: Int = 12) = d.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val food = CategoryEntity(id = 1, name = "Eating out", icon = "food", color = "peach", kind = CategoryKind.EXPENSE)
    private val transport = CategoryEntity(id = 2, name = "Transport", icon = "transport", color = "sky", kind = CategoryKind.EXPENSE)
    private val bank = AccountEntity(id = 1, name = "HDFC", type = AccountType.BANK, openingBalance = rupees(50_000), includeInLeft = true)
    private fun spend(id: Long, name: String, amount: Long, on: LocalDate = today, category: Long = 1, hour: Int = 12) =
        TransactionEntity(id = id, type = TxType.EXPENSE, amount = rupees(amount), accountId = 1, categoryId = category, merchant = name, occurredAt = at(on, hour))
    private fun ledger(txs: List<TransactionEntity>, bills: List<BillEntity> = emptyList(), goals: List<GoalEntity> = emptyList(), day: LocalDate = today, accounts: List<AccountEntity> = listOf(bank), categories: List<CategoryEntity> = listOf(food, transport), shared: SharedBook = SharedBook.Empty) =
        Ledger(accounts, categories, txs, goals, bills, PayCycle.forPayday(1, day), day, shared)
    private fun cue(scene: Scene, ledger: Ledger, hour: Int = 14, mine: Buddy? = Buddy.PENNY) = Casting.of(ledger, hour, mine).at(scene)!!
    private val older = spend(90, "Old", 100, today.minusDays(6))

    @Test fun `a new app says hello`() {
        val none = ledger(emptyList())
        assertNull(cue(Scene.TODAY, none).buddy)
        listOf(Scene.TODAY, Scene.MONEY, Scene.PEOPLE).forEach { assertEquals(it.name, BuddyAct.HELLO, cue(it, none).act) }
        assertEquals(Buddy.LADDU, BuddyChoice(Buddy.LADDU).at(Scene.TODAY, Casting.of(none, 14)))
    }

    @Test fun `the latest spend brings whoever goes with it`() {
        mapOf("Chai" to Buddy.CUTTING, "Swiggy" to Buddy.PAV, "Uber" to Buddy.AUTO, "BookMyShow" to Buddy.TIKAT, "Blinkit" to Buddy.JHOLA, "Airtel" to Buddy.RING).forEach { (name, who) ->
            val now = cue(Scene.TODAY, ledger(listOf(older, spend(1, "Something", 50, hour = 9), spend(2, name, 50, hour = 13))))
            assertEquals(name, who, now.buddy)
            assertEquals("Your latest was $name", now.why)
        }
    }

    @Test fun `a spend nobody knows goes by its category`() =
        assertEquals(Buddy.AUTO, cue(Scene.TODAY, ledger(listOf(older, spend(1, "Raju bhai", 60, category = 2)))).buddy)

    @Test fun `being over comes before anything else, and worries them`() {
        val now = cue(Scene.TODAY, ledger(listOf(spend(1, "Chai", 60_000)), listOf(BillEntity(id = 1, name = "Gas", amount = rupees(900), dueDay = 15, icon = "gas"))))
        assertEquals(Buddy.MIRCHI, now.buddy)
        assertEquals(Mood.WORRIED, now.mood)
    }

    @Test fun `payday is a party`() {
        val payday = LocalDate.of(2026, 12, 1)
        val now = cue(Scene.TODAY, ledger(listOf(spend(1, "Chai", 20, payday.minusDays(4))), day = payday))
        assertEquals(Buddy.LADDU, now.buddy)
        assertEquals(BuddyAct.CHEER, now.act)
    }

    @Test fun `a payment that's nearly due sends its own one`() {
        fun bill(name: String, day: Int) = BillEntity(id = 1, name = name, amount = rupees(900), dueDay = day, icon = "bill")
        assertEquals(Cue(Buddy.CYLINDER, Mood.HAPPY, "Indane gas is due tomorrow"), cue(Scene.TODAY, ledger(listOf(older), listOf(bill("Indane gas", 16)))))
        assertEquals(Buddy.NAL, cue(Scene.TODAY, ledger(listOf(older), listOf(bill("Water", 15)))).buddy)
        assertEquals(Buddy.BIJLI, cue(Scene.TODAY, ledger(listOf(older), listOf(bill("Electricity", 17)))).buddy)
        assertNull(cue(Scene.TODAY, ledger(listOf(older), listOf(bill("Electricity", 25)))).buddy)
    }

    @Test fun `a late payment worries them`() {
        val late = BillEntity(id = 1, name = "Airtel", amount = rupees(500), dueDay = 13, icon = "bill", paidThroughEpochDay = LocalDate.of(2026, 10, 13).toEpochDay())
        val now = cue(Scene.TODAY, ledger(listOf(older), listOf(late)))
        assertEquals(Cue(Buddy.RING, Mood.WORRIED, "Airtel is late"), now)
    }

    @Test fun `reaching a goal brings a cheer`() {
        val phone = GoalEntity(id = 7, name = "Phone", target = rupees(5_000), perCycle = rupees(500), cover = "phone")
        val saved = TransactionEntity(id = 3, type = TxType.GOAL_SAVE, amount = rupees(5_000), accountId = 1, goalId = 7, occurredAt = at(today))
        assertEquals(Cue(Buddy.PAUDHA, Mood.CHEERING, "You reached Phone"), cue(Scene.TODAY, ledger(listOf(older, saved), goals = listOf(phone))))
    }

    @Test fun `an evening with nothing spent is worth a cheer`() {
        assertEquals(Buddy.DABBA, cue(Scene.TODAY, ledger(listOf(older)), hour = 21).buddy)
        assertNull(cue(Scene.TODAY, ledger(listOf(older)), hour = 14).buddy)
    }

    @Test fun `they sleep late at night, unless something is wrong`() {
        assertEquals(BuddyAct.DOZE, cue(Scene.TODAY, ledger(listOf(older)), hour = 0).act)
        assertEquals(Mood.WORRIED, cue(Scene.TODAY, ledger(listOf(spend(1, "Chai", 60_000))), hour = 0).mood)
    }

    @Test fun `a limit that's passed shows on Plan`() {
        val now = cue(Scene.PLAN, ledger(listOf(spend(1, "Dinner", 900)), categories = listOf(food.copy(budgetLimit = rupees(500)), transport)))
        assertEquals(Cue(Buddy.MIRCHI, Mood.WORRIED, "Eating out is over its limit"), now)
    }

    @Test fun `the reason is true when the first choice is already on Today`() {
        val rides = cue(Scene.MONEY, ledger(listOf(older, spend(1, "Uber", 300, category = 2), spend(2, "Dinner", 100, today.minusDays(1)))))
        assertEquals(Buddy.PAV to "You spent on Eating out this month", rides.buddy to rides.why)
        assertEquals("Most went to Eating out this month", cue(Scene.MONEY, ledger(listOf(older, spend(1, "Uber", 60, category = 2)))).why)
    }

    @Test fun `the main pages never share a character`() {
        val gas = BillEntity(id = 1, name = "Gas", amount = rupees(900), dueDay = 16, icon = "gas")
        val busy = ledger(listOf(older, spend(1, "Uber", 300, category = 2), spend(2, "Dinner", 100)), listOf(gas), shared = SharedBook(listOf(PersonEntity(id = 1, name = "Asha")), emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
        val casting = Casting.of(busy, 14, Buddy.PENNY)
        assertEquals(4, Casting.pages.map { BuddyChoice(Buddy.PENNY).peekingAt(it, casting) }.toSet().size)
    }

    @Test fun `only yours comes when you'd rather pick, but it still does what fits`() {
        val casting = Casting.of(ledger(listOf(older, spend(1, "Chai", 60_000))), 14, Buddy.KULFI)
        assertEquals(Buddy.KULFI, BuddyChoice(Buddy.KULFI, others = false).at(Scene.TODAY, casting))
        assertEquals(Mood.WORRIED, casting.at(Scene.TODAY)!!.mood)
        assertNull(BuddyChoice(null).at(Scene.TODAY, casting))
    }
}
