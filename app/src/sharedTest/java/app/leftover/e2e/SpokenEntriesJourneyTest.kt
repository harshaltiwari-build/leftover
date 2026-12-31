package app.leftover.e2e

import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.*
import app.leftover.data.db.*
import app.leftover.domain.*
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** One sentence can hold several entries: they're reviewed together, saved together and undone together. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SpokenEntriesJourneyTest : JourneyBase() {
    @Test fun twoEntriesFromOneSentence() {
        launchHome()
        withViewModel { it.requestRoute(Routes.VOICE) }
        waitForText("Or type an entry")
        compose.onNodeWithContentDescription("Type an entry").performTextInput("Dinner 840, auto 120")
        compose.onNodeWithContentDescription("Understand it").performClick()
        waitForText("Save 2 entries")
        // Unticking one leaves it out; ticking brings it back.
        compose.onNodeWithContentDescription("Keep Auto", ignoreCase = true).performClick()
        waitForText("Save 1 entry")
        compose.onNodeWithContentDescription("Keep Auto", ignoreCase = true).performClick()
        navigate { compose.onNodeWithText("Save 2 entries").performClick() }
        waitForText("Undo")
        assertEquals(listOf(rupees(120), rupees(840)), amounts())
        // The page stays for the next thing you remember, and each save has its own Undo.
        waitForText("Anything else?")
        compose.onNodeWithContentDescription("Type an entry").performTextInput("chai 30")
        compose.onNodeWithContentDescription("Understand it").performClick()
        waitForText("Save ₹30")
        // Leaving now would lose it, so it asks first.
        compose.onNodeWithContentDescription("Close").performClick()
        waitForText("Discard what you entered?")
        compose.onNodeWithText("Keep editing").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Save ₹30").performClick()
        compose.waitUntil(10_000) { compose.waitForIdle(); amounts() == listOf(rupees(30), rupees(120), rupees(840)) }
        waitForText("Anything else?")
        compose.onAllNodesWithText("Undo")[1].performClick()
        compose.waitUntil(10_000) { compose.waitForIdle(); amounts() == listOf(rupees(30)) }
        navigate { compose.onNodeWithText("Done").performClick() }
        waitForText("Recent entries")
    }

    private fun amounts() = runBlocking { app.repository.snapshot.first().transactions.filter { it.type == TxType.EXPENSE }.map { it.amount }.sorted() }
}

/** One entry looks just like several: a logo, a category already picked, and the account that was named. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SpokenSingleEntryJourneyTest : JourneyBase() {
    @Test fun aSingleEntryArrivesFilledIn() {
        runBlocking { app.repository.addAccount(AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = rupees(500), includeInLeft = true)) }
        launchHome()
        withViewModel { it.requestRoute(Routes.VOICE) }
        waitForText("Or type an entry")
        compose.onNodeWithContentDescription("Type an entry").performTextInput("zomato 240 cash")
        compose.onNodeWithContentDescription("Understand it").performClick()
        waitForText("Save ₹240")
        compose.onNodeWithText("Zomato", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Eating out", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Today · Cash", useUnmergedTree = true).assertExists()
        navigate { compose.onNodeWithText("Save ₹240").performClick() }
        waitForText("Undo")
        val saved = runBlocking { app.repository.snapshot.first() }.let { s -> s.transactions.single { it.type == TxType.EXPENSE }.let { t -> Triple(t.amount, s.ledger.category(t.categoryId)?.name, s.accounts.first { it.id == t.accountId }.type) } }
        assertEquals(Triple(rupees(240), "Eating out", AccountType.CASH), saved)
    }
}

/** Nothing recognisable still gets a place to start, marked as a guess, and the missing price is asked for. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SpokenWithoutPriceJourneyTest : JourneyBase() {
    @Test fun wordsWithNoPriceAskForOne() {
        launchHome()
        withViewModel { it.requestRoute(Routes.VOICE) }
        waitForText("Or type an entry")
        compose.onNodeWithContentDescription("Type an entry").performTextInput("hello")
        compose.onNodeWithContentDescription("Understand it").performClick()
        waitForText("Other?")
        waitForText("No amount heard")
        compose.onNodeWithText("Nothing ready to save yet").assertIsNotEnabled()
        compose.onNodeWithText("Add amount").performClick()
        compose.onNodeWithContentDescription("Amount for Hello").performTextInput("30")
        waitForText("Save ₹30")
        compose.onNodeWithContentDescription("Start over").performClick()
        waitForText("Or type an entry")
    }
}
