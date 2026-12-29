package app.leftover.e2e

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.EmiEntity
import app.leftover.domain.rupees
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Found on the phone: Recurring counted an EMI as a payment but left it out of both totals, and Plan said "No bills yet". */
@RunWith(AndroidJUnit4::class)
class RecurringTotalsJourneyTest : JourneyBase() {
    @Test fun anEmiCountsOnPlanAndInRecurring() {
        runBlocking { app.repository.addEmi(EmiEntity(name = "Phone", monthlyAmount = rupees(2_500), totalMonths = 12, dueDay = LocalDate.now().dayOfMonth)) }
        launchHome()
        navigate { tab("Plan").performClick() }
        waitForText("EMI, 0 of 12 paid", substring = true)
        navigate { compose.onNodeWithText("All bills").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) }
        waitForText("₹2,500 a month in all", substring = true)
        waitForText("1 payment", substring = true)
    }
}
