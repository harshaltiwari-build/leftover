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
import app.leftover.ui.AppViewModel
import androidx.lifecycle.ViewModelProvider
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

/**
 * Shared set-up for whole journeys through the real app, as a person would take them. Each journey is its own class
 * so it starts in a fresh process on the JVM, like a phone after a cold start. The same classes run on a phone, where
 * they use the separate "qa" app so real data is never touched.
 */
@OptIn(ExperimentalTestApi::class)
abstract class JourneyBase {
    @get:Rule val compose = createEmptyComposeRule()
    protected val app get() = ApplicationProvider.getApplicationContext<LeftoverApp>()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun freshUser() {
        runBlocking {
            app.repository.deleteEverything()
            app.repository.completeOnboarding(OnboardingAnswers(null, null, "Salary", rupees(45_000), 1, rupees(10_000), emptyList()))
            app.settings.setName("Asha")
        }
    }

    @After fun close() {
        scenario?.close()
        runBlocking { app.repository.deleteEverything() }
    }

    /** Runs [block] with the app's view model, as the screens use it. */
    protected fun withViewModel(block: (AppViewModel) -> Unit) {
        scenario!!.onActivity { block(ViewModelProvider(it)[AppViewModel::class.java]) }
    }

    /** A tab in the bar, by its name; the same word can be on the page too. */
    protected fun tab(label: String) = compose.onNode(hasText(label) and androidx.compose.ui.test.isSelectable())

    /** The phone's own Back. */
    protected fun pressBack() {
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    }

    /** Opens the app without waiting for any particular screen. */
    protected fun launchApp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    /** Waits until [text] is on screen; safe to call before the first frame exists. */
    protected fun waitForText(text: String, timeout: Long = 20_000, substring: Boolean = false) {
        compose.waitUntil(timeout) {
            runCatching { compose.onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty() }.getOrDefault(false)
        }
    }

    protected fun launchHome() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        // A cold start on a phone can take a moment before the first frame exists; until then there's nothing to query.
        compose.waitUntil(20_000) {
            // The profile button is on Home every day; the card's title changes (payday, over, no balance).
            runCatching { compose.onAllNodes(hasContentDescription("Your profile")).fetchSemanticsNodes().isNotEmpty() }.getOrDefault(false)
        }
    }

    /** Waits for something saved to be so. Saving finishes on the app's own thread, so that gets its turn before each look. */
    protected fun until(check: () -> Boolean) = compose.waitUntil(10_000) { compose.waitForIdle(); check() }

    /** From the welcome page to the first question, leaving the tour and the choice of character as they are. */
    protected fun passTheTour() {
        waitForText("Get started")
        navigate { compose.onNodeWithText("Get started").performClick() }
        waitForText("Know what's really left")
        navigate { compose.onNodeWithText("Skip").performClick() }
        waitForText("Who keeps you company?")
        navigate { compose.onNodeWithText("Skip").performClick() }
    }

    /** A tap that changes screen. Screen changes animate, so the test clock is moved past the transition. */
    protected fun navigate(tap: () -> Unit) {
        tap()
        compose.mainClock.advanceTimeBy(1_000)
    }

    protected fun seedExpense(merchant: String, rupees: Long): Unit = runBlocking {
        val s = app.repository.snapshot.first()
        app.repository.addTransaction(
            TransactionEntity(
                type = TxType.EXPENSE, amount = rupees(rupees), accountId = s.accounts.first().id,
                categoryId = s.categories.first { it.name == "Eating out" }.id, merchant = merchant, occurredAt = System.currentTimeMillis(),
            ),
        )
        Unit
    }
}
