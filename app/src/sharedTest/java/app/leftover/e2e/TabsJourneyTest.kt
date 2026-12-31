package app.leftover.e2e

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.LeftoverApp
import app.leftover.MainActivity
import app.leftover.data.OnboardingAnswers
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.rupees
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class TabsJourneyTest : JourneyBase() {
    @Test fun everyTabOpens() {
        // Search only turns up once there's something to find.
        seedExpense("Swiggy", 450)
        launchHome()
        navigate { tab("Money").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("See reports →"), 10_000)
        compose.onNodeWithContentDescription("Search entries").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Search merchant, note or amount"), 10_000)
        // Found on the phone: Back while searching left Activity. It closes the search first.
        navigate { pressBack() }
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasContentDescription("Search entries"), 10_000)
        compose.onNodeWithText("Search merchant, note or amount").assertDoesNotExist()
        navigate { tab("Plan").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Bills and EMIs"), 10_000)
        navigate { tab("People").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Split with friends"), 10_000)
        navigate { tab("Money").performClick() }
        navigate { compose.onNodeWithText("See reports →").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("Daily average"), 10_000)
        // Found on the phone: tapping Activity here did nothing. It goes back to the tab's own page.
        navigate { tab("Money").performClick() }
        compose.waitUntilAtLeastOneExists(hasText("See reports →"), 10_000)
        navigate { tab("Today").performClick() }
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasContentDescription("Your profile"), 10_000)
    }
}
