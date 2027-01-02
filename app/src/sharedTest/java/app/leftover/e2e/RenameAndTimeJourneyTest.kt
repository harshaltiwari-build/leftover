package app.leftover.e2e

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.NewSharedExpense
import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.EmiEntity
import app.leftover.data.db.GroupEntity
import app.leftover.data.db.GroupKind
import app.leftover.data.db.TemplateEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.EntryTime
import app.leftover.domain.ME
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Everything you named can be named again, and everything you wrote down can be put at the time it happened.
 * One journey a class, so each starts in a fresh process.
 */
@OptIn(ExperimentalTestApi::class)
abstract class RenameAndTimeJourney : JourneyBase() {
    protected fun now() = runBlocking { app.repository.snapshot.first() }
    protected fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime()
    protected val yesterday get() = LocalDate.now().minusDays(1)
    protected fun ms(time: LocalTime) = yesterday.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Waits for [text], and says what was on the page when it never came. */
    protected fun see(text: String) {
        runCatching { waitForText(text, 8_000) }.onFailure {
            val said = compose.onAllNodes(SemanticsMatcher("anything") { true }).fetchSemanticsNodes().flatMap { n ->
                n.config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().map { t -> t.text } + n.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty()
            }
            throw AssertionError("No \"$text\" among $said")
        }
    }

    protected fun go(block: (app.leftover.ui.AppViewModel) -> Unit) = navigate { withViewModel(block) }

    protected fun rename(from: String, to: String) {
        navigate { compose.onNodeWithContentDescription("Rename $from").performClick() }
        see("Save name")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextReplacement(to)
        navigate { compose.onNodeWithText("Save name").performClick() }
    }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class RenameAccountJourneyTest : RenameAndTimeJourney() {
    @Test fun accountsCardsAndPlansCanBeRenamed() {
        val (card, emi, trip) = runBlocking {
            app.repository.addAccount(AccountEntity(name = "Credit card", type = AccountType.CARD, openingBalance = 0, includeInLeft = true))
            app.repository.addEmi(EmiEntity(name = "Phone", monthlyAmount = rupees(1000), totalMonths = 6, dueDay = 5))
            app.repository.addTag("Goa", "sky", null)
            val s = app.repository.snapshot.first { it.tags.isNotEmpty() && it.emis.isNotEmpty() && it.accounts.any { a -> a.type == AccountType.CARD } }
            Triple(s.accounts.first { it.type == AccountType.CARD }.id, s.emis.single().id, s.tags.single().id)
        }
        val other = now().accounts.first { it.id != card }.name
        launchHome()
        go { it.requestRoute(Routes.card(card)) }
        see("Owed on this card")
        // A name that's taken says so and changes nothing.
        navigate { compose.onNodeWithContentDescription("Rename Credit card").performClick() }
        see("Save name")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextReplacement(other)
        compose.onNodeWithText("Save name").performClick()
        see("You already have one called $other")
        compose.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextReplacement("HDFC Regalia")
        navigate { compose.onNodeWithText("Save name").performClick() }
        until { now().accounts.any { it.id == card && it.name == "HDFC Regalia" } }

        go { it.requestRoute(Routes.emi(emi)) }
        see("Still to pay")
        rename("Phone", "iPhone 17")
        until { now().emis.single().name == "iPhone 17" }

        go { it.requestRoute(Routes.tag(trip)) }
        see("Spent so far")
        rename("Goa", "Goa 2027")
        until { now().tags.single().name == "Goa 2027" }
    }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EntryTimeJourneyTest : RenameAndTimeJourney() {
    @Test fun anEntryCanBeMovedToTheTimeItHappened() {
        runBlocking { app.repository.addTransaction(TransactionEntity(type = TxType.EXPENSE, amount = rupees(80), accountId = now().accounts.first().id, merchant = "Chai", occurredAt = ms(LocalTime.of(10, 30)))) }
        val id = now().transactions.single { it.merchant == "Chai" }.id
        launchHome()
        go { it.requestRoute(Routes.tx(id)) }
        see("10:30 am")
        navigate { compose.onNodeWithText("10:30 am").performClick() }
        see("Set 10:30 am")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Evening").performClick()
        see("Set 6:00 pm")
        see("Set 6:00 pm")
        navigate { compose.onNodeWithText("Set 6:00 pm").performScrollTo().performClick() }
        until { at(now().transactions.single { it.id == id }.occurredAt) == yesterday.atTime(18, 0) }
        assertEquals("Time", runBlocking { app.repository.historyOf(id) }.single().what)
    }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AddAtATimeJourneyTest : RenameAndTimeJourney() {
    @Test fun anExpenseIsAddedAtThePickedTime() {
        val before = now().transactions.map { it.id }.toSet()
        launchHome()
        go { it.requestRoute(Routes.ADD) }
        see("Now")
        navigate { compose.onNodeWithContentDescription("Date Today").performClick() }
        navigate { compose.onNodeWithText("Yesterday").performClick() }
        navigate { compose.onNode(hasContentDescription("Time ", substring = true) and hasClickAction()).performClick() }
        see("Night")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Night").performClick()
        see("Set 9:00 pm")
        navigate { compose.onNodeWithText("Set 9:00 pm").performScrollTo().performClick() }
        see("9:00 pm")
        listOf("5", "0").forEach { compose.onNodeWithContentDescription(it).performClick() }
        compose.onNodeWithText("Eating out").performClick()
        compose.onNodeWithText("Save ₹50 · Eating out").performClick()
        until { now().transactions.any { it.id !in before } }
        assertEquals(yesterday.atTime(21, 0), at(now().transactions.first { it.id !in before }.occurredAt))
    }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SplitTimeJourneyTest : RenameAndTimeJourney() {
    @Test fun aSplitBillMovesWithItsEntry() {
        val (friend, account) = runBlocking { app.repository.addPerson("Riya", null, "sky") to now().accounts.first().id }
        val bill = runBlocking {
            app.repository.addSharedExpense(NewSharedExpense(title = "Dinner", total = rupees(900), paidBy = ME, shares = mapOf(ME to rupees(450), friend to rupees(450)), accountId = account, occurredAt = ms(LocalTime.of(20, 15))))
        }
        launchHome()
        go { it.requestRoute(Routes.splitBill(editId = bill)) }
        see("Edit split")
        navigate { compose.onNodeWithContentDescription("Time 8:15 pm").performScrollTo().performClick() }
        see("Afternoon")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Afternoon").performClick()
        see("Set 1:00 pm")
        navigate { compose.onNodeWithText("Set 1:00 pm").performScrollTo().performClick() }
        see("1:00 pm")
        navigate { compose.onNodeWithText("Save changes").performClick() }
        until { at(now().shared.expenses.single().occurredAt) == yesterday.atTime(13, 0) }
        assertEquals(yesterday.atTime(13, 0), at(now().transactions.single { it.merchant == "Dinner" }.occurredAt))
    }
}

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class RenameGroupJourneyTest : RenameAndTimeJourney() {
    @Test fun groupsAndTemplatesCanBeRenamed() {
        val group = runBlocking {
            val friend = app.repository.addPerson("Riya", null, "sky")
            app.repository.addTemplate(TemplateEntity(name = "Chai", amount = rupees(20), categoryId = now().categories.first().id))
            app.repository.addGroup(GroupEntity(name = "Flat", kind = GroupKind.HOME), setOf(friend))
        }
        launchHome()
        go { it.requestRoute(Routes.group(group)) }
        see("Flat")
        navigate { compose.onNodeWithContentDescription("Group options").performClick() }
        navigate { compose.onNodeWithText("Rename").performClick() }
        see("Save name")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextReplacement("Flat 4B")
        navigate { compose.onNodeWithText("Save name").performClick() }
        until { now().shared.groups.single().name == "Flat 4B" }

        go { it.requestRoute(Routes.ADD) }
        see("Chai · ₹20")
        navigate { compose.onNodeWithText("Chai · ₹20").performSemanticsAction(SemanticsActions.OnLongClick) }
        navigate { compose.onNodeWithText("Rename").performClick() }
        see("Save name")
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextReplacement("Cutting chai")
        navigate { compose.onNodeWithText("Save name").performClick() }
        until { now().templates.single().name == "Cutting chai" }
    }
}
