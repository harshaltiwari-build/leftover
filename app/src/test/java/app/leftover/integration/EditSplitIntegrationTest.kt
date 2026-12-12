package app.leftover.integration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.LeftoverRepository
import app.leftover.data.NewSharedExpense
import app.leftover.data.OnboardingAnswers
import app.leftover.data.SettingsRepository
import app.leftover.data.db.LeftoverDatabase
import app.leftover.data.db.GroupEntity
import app.leftover.data.db.GroupKind
import app.leftover.data.db.PersonEntity
import app.leftover.data.db.TxFeeling
import app.leftover.domain.ME
import app.leftover.domain.rupees
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Editing a split bill keeps the bill, its transaction and the ledger in step. */
@RunWith(AndroidJUnit4::class)
class EditSplitIntegrationTest {
    private lateinit var db: LeftoverDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var repo: LeftoverRepository
    private var friend = 0L
    private var account = 0L

    @Before fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LeftoverDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsRepository(context)
        settings.clear()
        repo = LeftoverRepository(db, settings)
        repo.completeOnboarding(OnboardingAnswers(null, null, "Salary", rupees(45_000), 1, rupees(10_000), emptyList()))
        friend = db.shared().insertPerson(PersonEntity(name = "Asha"))
        account = repo.snapshot.first().accounts.first().id
    }

    @After fun tearDown() = runBlocking { settings.clear(); db.close() }

    private fun bill(total: Long, paidBy: Long = ME, shares: Map<Long, Long>) =
        NewSharedExpense(title = "Dinner", total = total, paidBy = paidBy, shares = shares, accountId = account.takeIf { paidBy == ME }, occurredAt = 1_700_000_000_000)

    @Test fun `editing the amount updates the same transaction and keeps what was on it`() = runBlocking {
        val id = repo.addSharedExpense(bill(rupees(600), shares = mapOf(ME to rupees(300), friend to rupees(300))))
        val txId = db.shared().expense(id)!!.transactionId!!
        repo.updateTransaction(db.transactions().get(txId)!!.copy(feeling = TxFeeling.REGRET))

        repo.updateSharedExpense(id, bill(rupees(900), shares = mapOf(ME to rupees(300), friend to rupees(600))).copy(title = "Dinner + dessert"))

        val expense = db.shared().expense(id)!!
        assertEquals(txId, expense.transactionId)
        assertEquals(rupees(900), expense.total)
        val tx = db.transactions().get(txId)!!
        assertEquals(rupees(900), tx.amount)
        assertEquals(rupees(600), tx.splitOthers)
        assertEquals("Dinner + dessert", tx.merchant)
        assertEquals(TxFeeling.REGRET, tx.feeling)
        assertEquals(mapOf(ME to rupees(300), friend to rupees(600)), repo.snapshot.first().shared.sharesOf(id).associate { it.personId to it.amount })
        assertEquals(1, db.transactions().all().size)
    }

    @Test fun `switching who paid removes or adds your transaction`() = runBlocking {
        val id = repo.addSharedExpense(bill(rupees(400), shares = mapOf(ME to rupees(200), friend to rupees(200))))
        repo.updateSharedExpense(id, bill(rupees(400), paidBy = friend, shares = mapOf(ME to rupees(200), friend to rupees(200))))
        assertNull(db.shared().expense(id)!!.transactionId)
        assertEquals(0, db.transactions().all().size)

        repo.updateSharedExpense(id, bill(rupees(400), shares = mapOf(ME to rupees(200), friend to rupees(200))))
        val txId = db.shared().expense(id)!!.transactionId!!
        assertEquals(rupees(400), db.transactions().get(txId)!!.amount)
        assertEquals(1, db.transactions().all().size)
    }

    @Test fun `deleting a group keeps its bills and every balance`() = runBlocking {
        val group = repo.addGroup(GroupEntity(name = "Goa", kind = GroupKind.TRIP), setOf(friend))
        val id = repo.addSharedExpense(bill(rupees(1_000), shares = mapOf(ME to rupees(500), friend to rupees(500))).copy(groupId = group))
        val before = repo.snapshot.first()
        val owedBefore = before.shared.sharesOf(id).sumOf { it.amount }
        val leftBefore = before.ledger.leftToSpend.left

        repo.deleteGroup(group)

        val after = repo.snapshot.first()
        assertEquals(true, after.shared.groups.none { it.id == group })
        assertNull(db.shared().expense(id)!!.groupId)
        assertEquals(owedBefore, after.shared.sharesOf(id).sumOf { it.amount })
        assertEquals(leftBefore, after.ledger.leftToSpend.left)
        assertEquals(0, db.shared().allMembers().count { it.groupId == group })
        assertEquals(0, db.shared().allGroups().count { it.id == group })
    }

    @Test fun `account digits link texts to the account, move between accounts and can be removed`() = runBlocking {
        val other = repo.addAccount(app.leftover.data.db.AccountEntity(name = "SBI", type = app.leftover.data.db.AccountType.BANK, openingBalance = 0, includeInLeft = true))
        repo.setAccountDigits(account, isCard = false, digits = "4321")
        assertEquals(account, repo.linkedAccount("acct:4321"))
        assertEquals("4321", repo.accountDigits(account, isCard = false))
        assertNull(repo.accountDigits(account, isCard = true))

        repo.setAccountDigits(account, isCard = false, digits = "9999")
        assertNull(repo.linkedAccount("acct:4321"))

        repo.setAccountDigits(other, isCard = false, digits = "9999")
        assertEquals(other, repo.linkedAccount("acct:9999"))
        assertNull(repo.accountDigits(account, isCard = false))

        repo.setAccountDigits(other, isCard = false, digits = null)
        assertNull(repo.linkedAccount("acct:9999"))
    }
}
