package app.leftover.e2e

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Tapping the account while adding opens a list of every account with its balance; picking one closes it. */
@RunWith(AndroidJUnit4::class)
class PickAccountJourneyTest : JourneyBase() {
    private fun shows(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    @Test fun accountsOpenInASheet() {
        runBlocking { app.repository.addAccount(AccountEntity(name = "Pocket cash", type = AccountType.CASH, openingBalance = rupees(640), includeInLeft = true)) }
        launchHome()
        withViewModel { it.requestRoute(Routes.add("Expense")) }
        waitForText("Add a note, like lunch with Riya")
        val pill = hasContentDescription("Paid from", substring = true)
        navigate { compose.onNode(pill).performClick() }
        waitForText("Add another account")
        assertTrue("balances", shows("₹640"))
        assertTrue("the one in use", compose.onAllNodes(isSelected() and hasText("₹10,000", substring = true)).fetchSemanticsNodes().size == 1)
        navigate { compose.onNodeWithText("Pocket cash").performClick() }
        compose.waitUntil(5_000) { !shows("Add another account") }
        compose.onNodeWithContentDescription("Paid from Pocket cash").assertExists()

        // A new account can be added on the way, and the entry is still there afterwards.
        compose.onNodeWithText("7").performClick()
        navigate { compose.onNode(pill).performClick() }
        waitForText("Add another account")
        navigate { compose.onNodeWithText("Add another account").performClick() }
        waitForText("Add an account")
        pressBack()
        waitForText("Add a note, like lunch with Riya")
        // The amount, and the key it was typed with.
        assertTrue("what was typed", compose.onAllNodes(hasText("7")).fetchSemanticsNodes().size == 2)
    }
}
