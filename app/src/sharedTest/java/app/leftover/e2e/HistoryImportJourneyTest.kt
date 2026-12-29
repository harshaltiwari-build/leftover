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

/** Histories from other apps, saved to the real database. */
@RunWith(AndroidJUnit4::class)
class HistoryImportJourneyTest : JourneyBase() {
    private fun snapshot() = runBlocking { app.repository.snapshot.first() }

    @Test fun aSplitwiseGroupKeepsItsBalancesAndMovesNoAccounts() = runBlocking {
        val before = snapshot().ledger.balances
        val file = SplitwiseImport.read(CsvImport.parse("""
            Date,Description,Category,Cost,Currency,Asha,Priya,Rahul
            2026-10-01,Dinner,Dining out,900.00,INR,600.00,-300.00,-300.00
            2026-10-02,Cab,Taxi,300.00,INR,-100.00,200.00,-100.00
            2026-10-04,Priya paid Asha,Payment,50.00,INR,-50.00,50.00,0.00
        """.trimIndent()))!!
        // Priya is already a friend; Rahul is new.
        val priya = app.repository.addPerson("Priya", null, "sky")
        val plan = SplitwiseImport.plan(file, 0)
        app.repository.importSplitwise("Goa", null, file.members, 0, mapOf(1 to priya), plan, listOf("mint"))
        val after = snapshot()
        val group = after.shared.groups.single()
        assertEquals(listOf("Priya", "Rahul"), after.shared.people.map { it.name }.sorted())
        val nets = after.shared.summary(group.id)!!.nets
        val rahul = after.shared.people.first { it.name == "Rahul" }.id
        file.members.indices.forEach { i -> assertEquals(file.members[i], file.rows.sumOf { it.nets[i] }, nets[mapOf(0 to ME, 1 to priya, 2 to rahul)[i]] ?: 0L) }
        assertEquals(before, after.ledger.balances)

        // The same file again adds nothing.
        val again = SplitwiseImport.fresh(plan, after.shared, group.id) { mapOf(0 to ME, 1 to priya, 2 to rahul)[it] }
        assertEquals(0, again.bills.size + again.payments.size)
    }

    @Test fun aHistoryAddsCategoriesAndCanLeaveBalancesAlone() = runBlocking {
        val start = snapshot()
        val account = start.accounts.first().id
        fun row(amount: Long, type: TxType, category: String) = TransactionEntity(type = type, amount = rupees(amount), accountId = account, merchant = "x", occurredAt = System.currentTimeMillis(), source = TxSource.IMPORT) to category
        app.repository.importHistory(listOf(row(100, TxType.EXPENSE, "Aquarium"), row(50, TxType.EXPENSE, "aquarium"), row(900, TxType.INCOME, "Tuition")), addCategories = true, keepBalances = true)
        val kept = snapshot()
        assertEquals(start.ledger.balances, kept.ledger.balances)
        assertEquals(1, kept.categories.count { it.name.equals("Aquarium", true) })
        assertTrue(kept.transactions.filter { it.source == TxSource.IMPORT }.all { it.categoryId != null })

        app.repository.importHistory(listOf(row(100, TxType.EXPENSE, "Aquarium")), addCategories = true, keepBalances = false)
        assertEquals(start.ledger.balances.getValue(account) - rupees(100), snapshot().ledger.balances.getValue(account))
    }

    @Test fun undoingAHistoryPutsEverythingBack() = runBlocking {
        val start = snapshot()
        val account = start.accounts.first().id
        fun row(amount: Long, type: TxType, category: String) = TransactionEntity(type = type, amount = rupees(amount), accountId = account, merchant = "x", occurredAt = System.currentTimeMillis(), source = TxSource.IMPORT) to category
        val first = app.repository.importHistory(listOf(row(100, TxType.EXPENSE, "Aquarium"), row(900, TxType.INCOME, "Tuition")), addCategories = true, keepBalances = true)
        val second = app.repository.importHistory(listOf(row(70, TxType.EXPENSE, "Aquarium")), addCategories = true, keepBalances = false)
        // One is removed by hand first; undo takes care of the rest.
        val tuition = snapshot().transactions.first { it.importId == first && it.type == TxType.INCOME }
        app.repository.deleteTransaction(tuition.id)
        val balanceNow = snapshot().ledger.balances.getValue(account)

        app.repository.undoImport(first)
        val afterFirst = snapshot()
        assertEquals(balanceNow, afterFirst.ledger.balances.getValue(account))
        assertEquals(0, afterFirst.transactions.count { it.importId == first })
        // Aquarium was made by the first file but the second one still uses it. Tuition has nothing left.
        assertEquals(1, afterFirst.categories.count { it.name == "Aquarium" })
        assertEquals(0, afterFirst.categories.count { it.name == "Tuition" })

        app.repository.undoImport(second)
        assertEquals(start.transactions.size, snapshot().transactions.size)
        assertEquals(balanceNow + rupees(70), snapshot().ledger.balances.getValue(account))
        assertEquals(emptyList<ImportEntity>(), app.repository.imports.first())
    }

    @Test fun undoingAHistoryThatKeptBalancesLeavesThemExactlyAsTheyWere() = runBlocking {
        val start = snapshot()
        val rows = start.accounts.take(1).flatMap { a -> listOf(TxType.EXPENSE to 1234L, TxType.INCOME to 99L, TxType.REFUND to 5L).map { (type, amount) -> TransactionEntity(type = type, amount = amount, accountId = a.id, occurredAt = System.currentTimeMillis(), source = TxSource.IMPORT) to null } }
        val id = app.repository.importHistory(rows, addCategories = false, keepBalances = true)
        app.repository.divideTransaction(snapshot().transactions.first { it.importId == id && it.type == TxType.EXPENSE }.id, start.categories.filter { it.kind == CategoryKind.EXPENSE }.take(2).mapIndexed { i, cat -> CategoryPart(cat.id, if (i == 0) 1000L else 234L) })
        assertEquals(start.ledger.balances, snapshot().ledger.balances)
        app.repository.undoImport(id)
        val end = snapshot()
        assertEquals(start.ledger.balances, end.ledger.balances)
        assertEquals(start.accounts.map { it.openingBalance }, end.accounts.map { it.openingBalance })
        assertEquals(start.transactions, end.transactions)
    }

    @Test fun undoingASplitwiseGroupKeepsFriendsYouAlreadyHad() = runBlocking {
        val file = SplitwiseImport.read(CsvImport.parse("""
            Date,Description,Category,Cost,Currency,Asha,Priya,Rahul,Sam
            2026-10-01,Dinner,Dining out,900.00,INR,675.00,-225.00,-225.00,-225.00
            2026-10-04,Priya paid Asha,Payment,50.00,INR,-50.00,50.00,0.00,0.00
        """.trimIndent()))!!
        val priya = app.repository.addPerson("Priya", null, "sky")
        val id = app.repository.importSplitwise("Goa", null, file.members, 0, mapOf(1 to priya), SplitwiseImport.plan(file, 0), listOf("mint"))
        // You've since shared something else with Sam, so Sam stays.
        val sam = snapshot().shared.people.first { it.name == "Sam" }.id
        app.repository.addSharedExpense(NewSharedExpense("Tea", 4000, ME, mapOf(ME to 2000L, sam to 2000L)))

        app.repository.undoImport(id)
        val after = snapshot()
        assertEquals(listOf("Priya", "Sam"), after.shared.people.map { it.name }.sorted())
        assertEquals(emptyList<GroupEntity>(), after.shared.groups)
        assertEquals(listOf("Tea"), after.shared.expenses.map { it.title })
        assertEquals(0L, after.shared.balanceWith(priya))
        assertEquals(2000L, after.shared.balanceWith(sam))
    }

    @Test fun undoWorksFromTheImportPage() {
        val before = snapshot().transactions.size
        val account = snapshot().accounts.first().id
        runBlocking { app.repository.importTransactions(List(3) { TransactionEntity(type = TxType.EXPENSE, amount = rupees(10L + it), accountId = account, merchant = "Row $it", occurredAt = System.currentTimeMillis(), source = TxSource.IMPORT) }, "HDFC October") }
        launchHome()
        withViewModel { it.requestRoute(Routes.IMPORT_CSV) }
        waitForText("Brought in before")
        compose.onNodeWithText("HDFC October").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("Undo the import HDFC October").performScrollTo().performClick()
        compose.onNodeWithText("Remove 3 entries").performScrollTo().performClick()
        waitForText("Import undone")
        assertEquals(before, snapshot().transactions.size)
    }
}
