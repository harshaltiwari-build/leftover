package app.leftover.e2e

import android.graphics.Bitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.leftover.data.NewSharedExpense
import app.leftover.data.OnboardingAnswers
import app.leftover.data.ThemeMode
import app.leftover.data.db.BillEntity
import app.leftover.data.db.GoalEntity
import app.leftover.data.db.GroupEntity
import app.leftover.data.db.GroupKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.domain.ME
import app.leftover.domain.rupees
import app.leftover.ui.Routes
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Screenshots for the website, with made-up demo data in the separate "qa" app. Skipped unless run with
 * `-e screenshots true` on a phone; never part of the normal suites. Images land in the qa app's files/shots folder.
 * `WebsitePicturesTest` draws the same pictures on a computer.
 */
@ScreenshotsOnly
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
open class WebsiteScreenshots : JourneyBase() {
    protected open val wanted get() = InstrumentationRegistry.getArguments().getString("screenshots") == "true"

    private val zone = ZoneId.systemDefault()
    private fun at(date: LocalDate, hour: Int) = date.atTime(hour, 10).atZone(zone).toInstant().toEpochMilli()

    private fun seed() = runBlocking {
        val repo = app.repository
        repo.deleteEverything()
        repo.completeOnboarding(OnboardingAnswers(null, null, "Salary", rupees(48_000), 5, rupees(22_000), emptyList()))
        app.settings.setName("Asha")
        app.settings.setSpendingBudget(rupees(15_000))
        val s = repo.snapshot.first()
        val account = s.accounts.first()
        fun cat(name: String) = s.categories.first { it.name == name }.id
        val today = LocalDate.now()
        val spends = listOf(
            Triple("Swiggy", 450L, "Eating out") to 9L, Triple("Zomato", 380L, "Eating out") to 4L,
            Triple("Blue Tokai", 220L, "Coffee") to 6L, Triple("Third Wave Coffee", 260L, "Coffee") to 2L,
            Triple("Blinkit", 455L, "Groceries") to 11L, Triple("Uber", 310L, "Transport") to 5L,
            Triple("Metro", 60L, "Transport") to 3L, Triple("Myntra", 1_499L, "Shopping") to 8L,
            Triple("PVR", 600L, "Fun & subscriptions") to 7L, Triple("Zepto", 384L, "Groceries") to 12L,
            Triple("Swiggy", 520L, "Eating out") to 33L, Triple("Myntra", 2_100L, "Shopping") to 35L,
            Triple("Uber", 280L, "Transport") to 31L, Triple("Blue Tokai", 180L, "Coffee") to 0L, Triple("Uber", 120L, "Transport") to 0L,
            Triple("Blinkit", 540L, "Groceries") to 14L, Triple("Metro", 60L, "Transport") to 15L, Triple("Blue Tokai", 220L, "Coffee") to 16L,
            Triple("Zomato", 340L, "Eating out") to 18L, Triple("Uber", 190L, "Transport") to 19L, Triple("Blinkit", 610L, "Groceries") to 21L,
            Triple("Swiggy", 290L, "Eating out") to 22L, Triple("Metro", 60L, "Transport") to 23L,
            Triple("Blinkit", 1_240L, "Groceries") to 38L, Triple("Zomato", 760L, "Eating out") to 40L, Triple("PVR", 900L, "Fun & subscriptions") to 43L,
            Triple("Uber", 640L, "Transport") to 46L, Triple("Myntra", 1_899L, "Shopping") to 49L, Triple("Blinkit", 980L, "Groceries") to 52L,
        )
        spends.forEachIndexed { i, (s, daysAgo) ->
            repo.addTransaction(
                TransactionEntity(type = TxType.EXPENSE, amount = rupees(s.second), accountId = account.id, categoryId = cat(s.third), merchant = s.first, occurredAt = at(today.minusDays(daysAgo), 9 + i % 10)),
            )
        }
        repo.addTransaction(
            TransactionEntity(
                type = TxType.EXPENSE, amount = rupees(612), accountId = account.id, categoryId = cat("Groceries"), merchant = "Zepto",
                note = "UPI ref 412345678901", source = TxSource.SCAN, occurredAt = at(today.minusDays(1), 18),
            ),
        )
        listOf(Triple("Netflix", 649L, "tv"), Triple("Electricity", 1_280L, "bolt"), Triple("Rent", 9_000L, "home")).forEachIndexed { i, (name, amount, icon) ->
            repo.saveBill(BillEntity(name = name, amount = rupees(amount), dueDay = 3 + i, icon = icon, accountId = account.id))
        }
        val payday = generateSequence(today) { it.minusDays(1) }.first { it.dayOfMonth == 5 }
        repo.addTransaction(TransactionEntity(type = TxType.INCOME, amount = rupees(48_000), accountId = account.id, merchant = "Salary", occurredAt = at(payday, 9)))
        val goa = repo.addGoal(GoalEntity(name = "Goa trip", target = rupees(30_000), perCycle = rupees(3_000), cover = "beach"))
        val savings = repo.goalSavingsAccountId()
        (1L..4L).forEach { months ->
            repo.addTransaction(
                TransactionEntity(
                    type = TxType.GOAL_SAVE, amount = rupees(3_000), accountId = account.id, toAccountId = savings, goalId = goa, merchant = "Goa trip",
                    occurredAt = at(payday.minusMonths(months).plusDays(1), 10),
                ),
            )
        }
        val riya = repo.addPerson("Riya", null, "sky")
        val kabir = repo.addPerson("Kabir", null, "mint")
        val meera = repo.addPerson("Meera", null, "lilac")
        val four = listOf(ME, riya, kabir, meera)
        val flat = repo.addGroup(GroupEntity(name = "Flat 402", kind = GroupKind.HOME), setOf(riya, kabir, meera))
        repo.addSharedExpense(NewSharedExpense("Dinner at home", rupees(2_400), ME, four.associateWith { rupees(600) }, groupId = flat, categoryId = cat("Eating out"), accountId = account.id, occurredAt = at(today.minusDays(3), 20)))
        repo.addSharedExpense(NewSharedExpense("Wi-Fi", rupees(1_200), riya, four.associateWith { rupees(300) }, groupId = flat, categoryId = cat("Other"), occurredAt = at(today.minusDays(6), 11)))
        // Today's balance in the account, whatever the dates above added up to.
        val now = repo.snapshot.first()
        repo.updateAccount(account.copy(openingBalance = account.openingBalance + (rupees(24_000) - now.ledger.balance(account.id))))
    }

    protected open fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(900)
        val full = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val res = app.resources
        fun dimen(n: String) = res.getIdentifier(n, "dimen", "android").takeIf { it != 0 }?.let(res::getDimensionPixelSize) ?: 0
        val top = dimen("status_bar_height")
        val bottom = dimen("navigation_bar_height")
        val cropped = Bitmap.createBitmap(full, 0, top, full.width, full.height - top - bottom)
        val dir = File(app.getExternalFilesDir(null), "shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Opens a page by its route, so the pictures don't depend on where a button sits this month. */
    private fun open(route: String, ready: String, name: String) {
        withViewModel { it.requestRoute(route) }
        compose.mainClock.advanceTimeBy(1_500)
        waitForText(ready, substring = true)
        shot(name)
    }

    private fun tour(theme: String) {
        val zepto = runBlocking { app.repository.snapshot.first().transactions.first { it.source == TxSource.SCAN }.id }
        open(Routes.HOME, "Safe to spend today", "home-$theme")
        open(Routes.TIMELINE, "Until payday", "timeline-$theme")
        open(Routes.PLAN, "Goa trip", "plan-$theme")
        open(Routes.REPORTS, "Reports", "insights-$theme")
        open(Routes.ACTIVITY, "Blue Tokai", "activity-$theme")
        open(Routes.tx(zepto), "Read from your screenshot", "detail-$theme")
        open(Routes.BILLS, "Netflix", "bills-$theme")
        open(Routes.GOALS, "Goa trip", "goals-$theme")
        open(Routes.SPLIT, "Riya", "split-$theme")
        withViewModel { it.requestRoute(Routes.AFFORD) }
        compose.mainClock.advanceTimeBy(1_500)
        waitForText("more than today's safe amount", substring = true)
        compose.onNodeWithText("more than today's safe amount", substring = true).performScrollTo()
        shot("afford-$theme")
    }

    @Test fun captureWebsiteScreens() {
        assumeTrue("Only when asked for", wanted)
        seed()
        runBlocking { app.settings.setThemeMode(ThemeMode.LIGHT) }
        launchHome()
        tour("light")
        add("light")
        runBlocking { app.settings.setThemeMode(ThemeMode.DARK) }
        compose.waitForIdle()
        Thread.sleep(800)
        tour("dark")
        add("dark")
    }

    private fun add(theme: String) {
        withViewModel { it.requestRoute(Routes.HOME) }
        compose.mainClock.advanceTimeBy(1_500)
        waitForText("Safe to spend today")
        navigate { compose.onNodeWithContentDescription("Add an expense").performClick() }
        waitForText("Add a note, like lunch with Riya")
        listOf("2", "4", "0").forEach { compose.onNodeWithText(it).performClick() }
        compose.onNode(hasText("Uber") and hasClickAction()).performClick()
        shot("add-$theme")
        navigate { compose.onNodeWithContentDescription("Close").performClick() }
    }
}
