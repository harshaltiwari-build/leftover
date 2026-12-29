package app.leftover.e2e

import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Paise on the keypad, a brand found by search in a category you didn't have, and a day from the calendar. */
@RunWith(AndroidJUnit4::class)
class PickBrandAndDateJourneyTest : JourneyBase() {
    @Test fun searchAddsTheCategoryAndTheCalendarSetsTheDay() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        listOf("9", "9", "Point", "5").forEach { compose.onNodeWithContentDescription(it).performClick() }

        compose.onNodeWithContentDescription("All categories").performClick()
        waitForText("What was it for?")
        compose.onNodeWithContentDescription("Find a category or brand").performTextInput("irc")
        waitForText("IRCTC")
        compose.onNodeWithText("IRCTC").performClick()
        waitForText("Save ₹99.50 · Travel")

        val day = LocalDate.now().withDayOfMonth(1).minusMonths(1)
        compose.onNodeWithContentDescription("Date Today").performClick()
        waitForText("Yesterday")
        compose.onNodeWithContentDescription("Earlier month").performClick()
        val label = java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.ENGLISH).format(day)
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithContentDescription(label).onFirst().performClick()
        waitForText("Save ₹99.50 · Travel")
        navigate { compose.onNodeWithText("Save ₹99.50 · Travel").performClick() }

        val s = runBlocking { app.repository.snapshot.first { it.transactions.isNotEmpty() } }
        val tx = s.transactions.single()
        assertEquals(99_50L, tx.amount); assertEquals("IRCTC", tx.merchant); assertEquals(day, tx.occurredAt.toLocalDate())
        assertEquals("Travel", s.categories.single { it.id == tx.categoryId }.name)
    }
}

/** A category made from the picker, with a brand's logo, is picked as soon as it's added. */
@RunWith(AndroidJUnit4::class)
class NewCategoryJourneyTest : JourneyBase() {
    @Test fun aNewCategoryCanWearABrand() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        compose.onNodeWithText("7").performClick()
        compose.onNodeWithContentDescription("All categories").performClick()
        waitForText("What was it for?")
        compose.onNodeWithText("New").performScrollTo().performClick()
        waitForText("New expense category")
        compose.onNodeWithText("Add category").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Category name").performTextInput("groceries")
        waitForText("You already have this one")
        compose.onNodeWithContentDescription("Category name").performTextReplacement("Cricket nights")
        compose.onNodeWithText("Brands").performClick()
        waitForText("Hotstar", substring = true)
        compose.onNodeWithText("JioHotstar").performClick()
        compose.onNodeWithText("Add category").performClick()
        waitForText("Save ₹7 · Cricket nights")
        val made = runBlocking { app.repository.snapshot.first() }.categories.single { it.name == "Cricket nights" }
        assertEquals("brand:hotstar", made.icon)
    }
}
