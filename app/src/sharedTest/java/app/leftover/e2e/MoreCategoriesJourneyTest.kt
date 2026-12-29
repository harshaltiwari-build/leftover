package app.leftover.e2e

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.ui.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The everyday, weekly and monthly categories: picked while adding, and added from the Categories page. */
@RunWith(AndroidJUnit4::class)
class MoreCategoriesJourneyTest : JourneyBase() {
    @Test fun pickOneWhileAddingAndAddAnotherFromItsPage() {
        launchHome()
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        listOf("6", "4", "9").forEach { compose.onNodeWithContentDescription(it).performClick() }
        compose.onNodeWithContentDescription("All categories").performClick()
        waitForText("What was it for?")
        waitForText("Every month")
        compose.onNodeWithText("Electricity and gas").performScrollTo().performClick()
        waitForText("Electricity")
        compose.onNodeWithText("Electricity").performScrollTo().performClick()
        waitForText("Save ₹649 · Electricity and gas")
        navigate { compose.onNodeWithText("Save ₹649 · Electricity and gas").performClick() }
        val s = runBlocking { app.repository.snapshot.first { it.transactions.isNotEmpty() } }
        assertEquals("Electricity", s.transactions.single().merchant)
        assertEquals("Electricity and gas", s.categories.single { it.id == s.transactions.single().categoryId }.name)

        withViewModel { it.requestRoute(Routes.CATEGORIES) }
        waitForText("More you can add")
        compose.onNodeWithText("Milk and dairy").performScrollTo().performClick()
        until { runBlocking { app.repository.snapshot.first() }.categories.count { it.name == "Milk and dairy" } == 1 }
    }
}
