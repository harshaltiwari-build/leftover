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

/** Ticking a bill fills in the amount, and the bill then says it was paid back. */
@RunWith(AndroidJUnit4::class)
class SettleBillsJourneyTest : JourneyBase() {
    @Test fun aPaymentIsForTheBillsYouTick() {
        val (rahul, dinner) = runBlocking {
            val repo = app.repository
            val rahul = repo.addPerson("Rahul", null, "mint")
            val dinner = repo.addSharedExpense(NewSharedExpense("Dinner", rupees(1_200), ME, mapOf(ME to rupees(600), rahul to rupees(600))))
            repo.addSharedExpense(NewSharedExpense("Cab", rupees(400), ME, mapOf(ME to rupees(200), rahul to rupees(200))))
            rahul to dinner
        }
        launchHome()
        withViewModel { it.requestRoute(Routes.settle(rahul)) }
        waitForText("Rahul owes you")
        compose.onNodeWithText("Record ₹800 received").assertExists()
        compose.onNodeWithText("Choose which bills this covers").performScrollTo().performClick()
        waitForText("Which bills is this for?")
        compose.onNodeWithText("Dinner").performScrollTo().performClick()
        waitForText("Record ₹600 received")
        compose.onNodeWithText("Record ₹600 received").performScrollTo().performClick()
        waitForText("Recorded")

        val book = runBlocking { app.repository.snapshot.first { it.shared.settlements.isNotEmpty() } }.shared
        assertEquals(setOf(dinner), book.settlements.single().coveredIds)
        assertEquals(rupees(200), book.balanceWith(rahul))
        withViewModel { it.requestRoute(Routes.person(rahul)) }
        waitForText("paid back", substring = true)
    }
}

/** A cashback rate shows what the card earned; recording what arrived lowers what's owed. */
@RunWith(AndroidJUnit4::class)
class CashbackJourneyTest : JourneyBase() {
    @Test fun cashbackIsEstimatedThenRecorded() {
        val card = runBlocking {
            val repo = app.repository
            val id = repo.addAccount(AccountEntity(name = "Amex", type = AccountType.CARD, openingBalance = 0, includeInLeft = true))
            val before = repo.snapshot.first().cycle.previous().start.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            repo.addTransaction(TransactionEntity(type = TxType.EXPENSE, amount = rupees(20_000), accountId = id, merchant = "Croma", occurredAt = before))
            id
        }
        launchHome()
        withViewModel { it.requestRoute(Routes.card(card)) }
        waitForText("Owed on this card")
        compose.onNodeWithText("Add cashback, limit or fee").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription("Cashback %")).performScrollTo().performTextInput("1.5")
        compose.onAllNodesWithText("Save").onFirst().performScrollTo().performClick()
        waitForText("Record ₹300 cashback")
        compose.onNodeWithText("Record ₹300 cashback").performScrollTo().performClick()
        waitForText("Cashback received is recorded.")
        val s = runBlocking { app.repository.snapshot.first() }
        assertEquals(rupees(19_700), s.ledger.cardOwed(s.accounts.single { it.id == card }))
    }
}

/** A loan is paid down by a transfer: no spending, and Left to spend only drops by what left the bank. */
@RunWith(AndroidJUnit4::class)
class LoanAccountJourneyTest : JourneyBase() {
    @Test fun aLoanCanBeAddedAndIsNotSpendingMoney() {
        launchHome()
        val before = runBlocking { app.repository.snapshot.first() }.ledger.leftToSpend.left
        withViewModel { it.requestRoute(Routes.addAccount()) }
        waitForText("Add an account")
        compose.onNodeWithText("Loan").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription("Name")).performTextInput("Bike loan")
        compose.onNode(hasSetTextAction() and hasContentDescription("Still to pay")).performTextInput("80000")
        compose.onNodeWithText("Count in Left to spend").assertDoesNotExist()
        navigate { compose.onNodeWithText("Add account").performClick() }
        val s = runBlocking { app.repository.snapshot.first { d -> d.accounts.any { it.type == AccountType.LOAN } } }
        val loan = s.accounts.single { it.type == AccountType.LOAN }
        assertEquals(-rupees(80_000), s.ledger.balance(loan.id))
        assertEquals(before, s.ledger.leftToSpend.left)

        runBlocking { app.repository.addTransaction(TransactionEntity(type = TxType.TRANSFER, amount = rupees(5_000), accountId = s.accounts.first { it.type == AccountType.BANK }.id, toAccountId = loan.id, occurredAt = System.currentTimeMillis())) }
        val after = runBlocking { app.repository.snapshot.first { it.ledger.balance(loan.id) == -rupees(75_000) } }
        assertEquals(s.ledger.totalSpent(), after.ledger.totalSpent())
        assertTrue(after.ledger.leftToSpend.left == before - rupees(5_000))
    }
}
