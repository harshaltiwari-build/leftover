package app.leftover.sync

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.BackupCodec
import app.leftover.data.LeftoverRepository
import app.leftover.data.NewSharedExpense
import app.leftover.data.OnboardingAnswers
import app.leftover.data.SettingsRepository
import app.leftover.data.db.BillEntity
import app.leftover.data.db.LeftoverDatabase
import app.leftover.data.db.SettleDirection
import app.leftover.data.db.SettleMethod
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.domain.ME
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/** Two phones and one account. Each has its own database and settings, as two real phones would. */
@RunWith(AndroidJUnit4::class)
class SyncDevicesTest {
    private val server = StandInServer()
    private val phones = ArrayList<Phone>()
    @After fun close() { phones.forEach { it.close() }; server.close() }

    inner class Phone(address: String = server.address) {
        val app: Application = ApplicationProvider.getApplicationContext()
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val file = File(app.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        val db = Room.inMemoryDatabaseBuilder(app, LeftoverDatabase::class.java).allowMainThreadQueries().build()
        val settings = SettingsRepository(app, PreferenceDataStoreFactory.create(scope = scope) { file })
        val repo = LeftoverRepository(db, settings)
        val book = SyncBook(db, repo, settings)
        val account = SyncAccount(app, db, book, SyncServer({ address }, "test"), settings, scope)
        init { phones += this; account.begin() }
        suspend fun setUp(name: String, balance: Long = 25_000_00) { repo.ensureCategories(); repo.completeOnboarding(OnboardingAnswers(null, null, "Salary", 52_000_00, 1, balance, emptyList())); settings.setName(name) }
        suspend fun spend(amount: Long, where: String, category: String = "Eating out") = repo.addTransaction(TransactionEntity(type = TxType.EXPENSE, amount = amount, accountId = db.accounts().all().first().id, categoryId = db.categories().idByName(category), merchant = where, occurredAt = System.currentTimeMillis()))
        /** Syncs until nothing here is new, whatever the automatic syncing is doing meanwhile. */
        suspend fun sync() { book.scan(); assertTrue("synced, but ${account.view.value}", account.run()) }
        suspend fun shops() = db.transactions().all().map { it.merchant }.sorted()
        /** Everything here, in words and shared ids only, so two phones can be compared. */
        suspend fun all(): Set<String> { book.scan(); return db.sync().rows().filter { it.mine != null }.map { "${it.key} ${it.mine}" }.toSet() }
        fun close() { scope.cancel(); db.close(); file.delete() }
    }
    private val email = "asha@example.test"; private val password = "river lamp seven"

    @Test fun `a new phone gets everything, and both stay the same`() = runBlocking {
        val a = Phone().apply { setUp("Asha") }; full(a)
        val code = a.account.create(email, password); assertEquals(29, code.length); assertEquals(SyncState.SYNCED, a.account.view.value.state)
        val b = Phone(); b.repo.ensureCategories(); b.account.signIn("ASHA@Example.test ", password)
        assertEquals(SyncState.SYNCED, b.account.view.value.state); assertTrue("skips setting up", b.settings.settings.first().onboarded); assertEquals("Asha", b.settings.settings.first().name)
        assertEquals(a.all(), b.all()); assertEquals("starter categories aren't doubled", a.db.categories().all().size, b.db.categories().all().size)
        val (left, right) = a.repo.currentSnapshot() to b.repo.currentSnapshot()
        assertEquals(left.ledger.totalSpent(left.cycle), right.ledger.totalSpent(right.cycle)); assertEquals(left.accounts.map { left.ledger.balance(it.id) }.sorted(), right.accounts.map { right.ledger.balance(it.id) }.sorted())
        assertEquals("nothing left to send", 0, b.book.waiting())
        for (word in listOf("Swiggy", "Asha", "Rohan", "52000", password, code)) assertFalse("the server saw $word", server.heard.contains(word))
    }

    private suspend fun full(p: Phone) {
        val account = p.db.accounts().all().first().id; val food = p.db.categories().idByName("Eating out")
        val tx = p.spend(240_00, "Swiggy"); p.repo.addTag("Goa", "sky", 5_000_00); p.repo.setTransactionTags(tx, setOf(p.db.more().allTags().first().id))
        p.repo.updateTransaction(p.db.transactions().get(tx)!!.copy(amount = 260_00)) // Leaves a line in its history.
        p.db.bills().insertAll(listOf(BillEntity(name = "Netflix", amount = 649_00, dueDay = 5, icon = "tv", categoryId = food, accountId = account)))
        val rohan = p.repo.addPerson("Rohan", null, "sky"); val group = p.repo.addGroup(app.leftover.data.db.GroupEntity(name = "Flat 402", kind = app.leftover.data.db.GroupKind.HOME), setOf(rohan))
        val bill = p.repo.addSharedExpense(NewSharedExpense("Dinner", 1001_00, ME, mapOf(ME to 500_50, rohan to 500_50), group, food, account))
        p.repo.addSettlement(rohan, 200_00, SettleDirection.THEY_PAID, SettleMethod.UPI, account, group, covers = setOf(bill))
    }

    @Test fun `adding, changing and deleting reach the other phone by themselves`() = runBlocking {
        val (a, b) = pair(); val id = a.spend(99_00, "Starbucks", "Coffee")
        until("arrived without being asked") { a.account.view.value.waiting == 0 && a.db.sync().dirty().isEmpty() && a.db.sync().rows().any { it.shared?.contains("Starbucks") == true && it.rev > 0 } }
        b.sync(); val there = b.db.transactions().all().single { it.merchant == "Starbucks" }; assertEquals("Coffee", b.db.categories().all().single { it.id == there.categoryId }.name)
        b.repo.updateTransaction(there.copy(amount = 120_00)); b.sync(); a.sync(); assertEquals(120_00L, a.db.transactions().get(id)!!.amount)
        a.repo.deleteTransaction(id); a.sync(); b.sync(); assertFalse("Starbucks" in b.shops()); assertEquals(a.all(), b.all())
    }

    @Test fun `changes to different parts of one entry are both kept`() = runBlocking {
        val (a, b) = pair(); val id = a.spend(50_00, "Chai"); a.sync(); b.sync(); val there = b.db.transactions().all().single { it.merchant == "Chai" }
        // The other phone's change lands while this one has an unsent change of its own that sync hasn't looked at yet.
        b.repo.updateTransaction(there.copy(note = "with Rohan")); b.sync()
        a.db.transactions().update(a.db.transactions().get(id)!!.copy(amount = 60_00))
        val arrived = b.db.sync().row(b.db.sync().rows().single { it.localId == there.id && it.kind == "transactions" }.key)!!
        a.book.take(listOf(SyncBook.Arrival("transactions", arrived.sharedId, JSONObject(arrived.shared!!), arrived.at, arrived.rev)), null); a.book.apply()
        a.sync(); b.sync(); val (x, y) = a.db.transactions().get(id)!! to b.db.transactions().get(there.id)!!
        assertEquals(60_00L to "with Rohan", x.amount to x.note); assertEquals(60_00L to "with Rohan", y.amount to y.note)
    }

    @Test fun `without internet everything waits, then both catch up`() = runBlocking {
        val (a, b) = pair(); server.down = true; a.spend(45_00, "Samosa"); b.spend(500_00, "Petrol", "Transport"); a.book.scan(); assertFalse(a.account.run()); assertTrue(a.book.waiting() > 0); assertTrue(a.account.view.value.on)
        server.down = false; a.sync(); b.sync(); a.sync(); assertEquals(listOf("Petrol", "Samosa"), a.shops()); assertEquals(a.all(), b.all())
    }

    @Test fun `a change made while another is on its way still goes`() = runBlocking {
        val (a, b) = pair(); val id = a.spend(10_00, "Lassi"); server.beforePush = { runBlocking { a.db.transactions().update(a.db.transactions().get(id)!!.copy(amount = 30_00)) } }
        a.sync(); a.sync(); b.sync(); assertEquals(30_00L, b.db.transactions().all().single { it.merchant == "Lassi" }.amount)
    }

    @Test fun `asks before mixing two sets of entries`() = runBlocking {
        val a = Phone().apply { setUp("Asha"); spend(10_00, "Chai"); account.create(email, password) }
        val b = Phone().apply { setUp("Old phone"); spend(20_00, "Dosa") }; b.account.signIn(email, password); assertEquals(SyncState.CHOOSE, b.account.view.value.state); assertEquals(listOf("Dosa"), b.shops())
        b.account.dontChoose(); assertEquals(SyncState.OFF, b.account.view.value.state); assertEquals(listOf("Dosa"), b.shops())
        b.account.signIn(email, password); b.account.choose(keep = true); a.sync(); assertEquals(listOf("Chai", "Dosa"), a.shops()); assertEquals("the account's name wins", "Asha", b.settings.settings.first().name); assertEquals(a.all(), b.all())
        val d = Phone().apply { setUp("Third"); spend(30_00, "Idli") }; d.account.signIn(email, password); d.account.choose(keep = false); assertEquals(listOf("Chai", "Dosa"), d.shops()); a.sync(); assertEquals(listOf("Chai", "Dosa"), a.shops()); assertEquals(a.all(), d.all())
    }

    @Test fun `passwords and codes`() = runBlocking {
        val a = Phone().apply { setUp("Asha"); spend(10_00, "Chai") }; val code = a.account.create(email, password); val b = Phone(); b.account.signIn(email, password)
        assertEquals("There's already an account with this email. Sign in instead.", assertThrows(SyncException::class.java) { runBlocking { Phone().account.create(email, "another one here") } }.message)
        assertEquals("That email and password don't match.", assertThrows(SyncException::class.java) { runBlocking { Phone().account.signIn(email, "not this one") } }.message)
        assertEquals("That's not your password.", assertThrows(SyncException::class.java) { runBlocking { a.account.newPassword("not this one", "brand new words") } }.message)
        a.account.newPassword(password, "brand new words"); b.account.run(); assertEquals(SyncState.SIGNED_OUT, b.account.view.value.state); b.spend(5_00, "Toffee")
        b.account.signIn(email, "brand new words"); a.sync(); assertEquals("kept what was added while signed out", listOf("Chai", "Toffee"), a.shops())
        val c = Phone(); val next = c.account.recover(email, code.lowercase(), "found my way back"); assertEquals(listOf("Chai", "Toffee"), c.shops())
        assertThrows(SyncException::class.java) { runBlocking { Phone().account.recover(email, code, "used it already") } }
        val fresh = c.account.newRecoveryCode("found my way back"); assertThrows(SyncException::class.java) { runBlocking { Phone().account.recover(email, next, "used it already") } }; val d = Phone(); d.account.recover(email, fresh, "and back again"); assertEquals(listOf("Chai", "Toffee"), d.shops())
    }

    @Test fun `starting again from a phone that is still in`() = runBlocking {
        val (a, b) = pair(); a.spend(10_00, "Chai"); a.sync(); b.sync(); a.account.startAgain("a whole new password"); assertEquals(SyncState.SYNCED, a.account.view.value.state)
        b.account.run(); assertEquals(SyncState.SIGNED_OUT, b.account.view.value.state); b.account.signIn(email, "a whole new password"); assertEquals(listOf("Chai"), b.shops()); a.sync(); assertEquals(a.all(), b.all())
    }

    @Test fun `deleting all data here leaves the synced copy alone`() = runBlocking {
        val (a, b) = pair(); a.spend(10_00, "Chai"); a.sync(); b.sync()
        b.account.apart { b.repo.deleteEverything() }; assertEquals(SyncState.OFF, b.account.view.value.state); assertTrue(b.shops().isEmpty()); assertNull(b.book.fact("token")); assertTrue(b.db.sync().rows().isEmpty())
        a.sync(); assertEquals(listOf("Chai"), a.shops()); b.account.signIn(email, password); assertEquals(listOf("Chai"), b.shops())
    }

    @Test fun `restoring a backup reaches the other phone`() = runBlocking {
        val (a, b) = pair(); a.spend(10_00, "Chai"); val saved = a.repo.exportBackup(); a.spend(20_00, "Dosa"); a.sync(); b.sync(); assertEquals(2, b.shops().size)
        a.repo.restoreBackup(BackupCodec.decode(saved)); a.sync(); b.sync(); assertEquals(listOf("Chai"), b.shops()); assertEquals(a.all(), b.all())
    }

    @Test fun `stopping keeps entries, and coming back carries on`() = runBlocking {
        val (a, b) = pair(); b.account.signOut(); assertEquals(SyncState.OFF, b.account.view.value.state); b.spend(20_00, "Dosa"); a.spend(10_00, "Chai"); a.sync()
        b.account.signIn(email, password); assertEquals("no question this time", SyncState.SYNCED, b.account.view.value.state); a.sync(); assertEquals(listOf("Chai", "Dosa"), a.shops()); assertEquals(a.all(), b.all())
        a.account.deleteSynced(); assertEquals(SyncState.OFF, a.account.view.value.state); assertEquals(2, a.shops().size); b.account.run(); assertEquals(SyncState.SIGNED_OUT, b.account.view.value.state); assertEquals(2, b.shops().size)
    }

    @Test fun `never goes online without an account`() = runBlocking {
        val a = Phone().apply { setUp("Asha"); spend(10_00, "Chai") }; a.account.run(); delay(1_200); assertEquals(0, server.asked); assertTrue(a.db.sync().rows().isEmpty()); assertTrue(a.db.sync().facts().isEmpty())
    }

    @Test fun `something from a newer Leftover is left alone`() = runBlocking {
        val (a, b) = pair(); val id = a.spend(10_00, "Chai"); a.sync(); val row = a.db.sync().rows().single { it.kind == "transactions" && it.localId == id }
        a.book.take(listOf(SyncBook.Arrival("transactions", row.sharedId, JSONObject(row.shared!!).put("mood", "great"), row.at + 1, row.rev + 1), SyncBook.Arrival("stickers", "s1", JSONObject().put("x", 1), 1, 99)), null); a.book.apply()
        a.db.transactions().update(a.db.transactions().get(id)!!.copy(amount = 11_00)); a.book.scan()
        val now = JSONObject(a.db.sync().row(row.key)!!.shared!!); assertEquals("great", now.getString("mood")); assertEquals(11_00L, now.getLong("amount")); assertTrue(a.db.sync().rows().none { it.kind == "stickers" }); b.sync()
    }

    @Test fun `updating a phone takes in what a newer one set, and keeps it`() = runBlocking {
        val (a, b) = pair()
        suspend fun bill(p: Phone, name: String) = p.db.bills().observeAll().first().single { it.name == name }
        for (name in listOf("Insurance", "Domain", "Rent")) a.repo.saveBill(BillEntity(name = name, amount = 12_000_00, dueDay = 9, icon = "bill"))
        a.sync(); b.sync()
        for (name in listOf("Insurance", "Domain")) a.repo.saveBill(bill(a, name).copy(everyMonths = 12, firstDueEpochDay = 20_800))
        a.sync(); b.sync()
        // What 0.12.0 leaves behind on b: it kept the new fields for the others, but didn't know them itself.
        for (name in listOf("Insurance", "Domain", "Rent")) {
            val it = bill(b, name); b.db.bills().upsert(it.copy(everyMonths = 1, firstDueEpochDay = null))
            val row = b.db.sync().rows().single { r -> r.kind == "bills" && r.localId == it.id }
            b.db.sync().save(listOf(row.copy(mine = SyncBook.canon(JSONObject(row.mine!!).apply { remove("everyMonths"); remove("firstDueEpochDay") }))))
        }
        b.db.bills().upsert(bill(b, "Domain").copy(amount = 900_00)) // Changed on b just before.
        b.sync(); a.sync(); b.sync()
        for (p in listOf(a, b)) {
            assertEquals(12 to 20_800L, bill(p, "Insurance").let { it.everyMonths to it.firstDueEpochDay })
            assertEquals(Triple(12, 20_800L, 900_00L), bill(p, "Domain").let { Triple(it.everyMonths, it.firstDueEpochDay, it.amount) })
            assertEquals(1, bill(p, "Rent").everyMonths)
        }
        assertEquals(a.all(), b.all())
    }

    /** The other half of `web/test/pair.test.ts`, which makes the account, starts this, and then compares both ways. */
    @Test fun `shares an account with the web app`() = runBlocking {
        val (address, who, word, dir) = (System.getenv("LEFTOVER_PAIR") ?: return@runBlocking).split('|')
        val p = Phone(address); p.repo.ensureCategories(); p.account.signIn(who, word); assertEquals(SyncState.SYNCED, p.account.view.value.state)
        assertEquals("every record found its place", 0, p.db.sync().arrivedCount()); assertEquals("nothing goes back changed", 0, p.book.waiting())
        val web = JSONObject(File(dir, "web.json").readText()); val here = sums(p); for (k in web.keys()) assertEquals(k, web.get(k).toString(), here.get(k).toString())
        val bank = p.db.accounts().all().first { it.name == "Main account" }.id; val food = p.db.categories().idByName("Eating out")
        val tx = p.spend(77_50, "From Android", "Snacks"); p.db.transactions().all().first { it.merchant == "Auto" }.let { p.repo.deleteTransaction(it.id) }
        p.repo.addTag("Goa", "sky", 5_000_00); p.repo.setTransactionTags(tx, setOf(p.db.more().allTags().first().id)); p.repo.updateTransaction(p.db.transactions().get(tx)!!.copy(amount = 80_00))
        val rent = p.db.bills().all().first { it.name == "Rent" }; p.repo.markBillPaid(rent, p.repo.currentSnapshot().ledger.billNextDue(rent), bank)
        val sam = p.repo.addPerson("Sam", "sam@upi", "mint"); p.repo.addSharedExpense(NewSharedExpense("Movie", 1001_00, ME, mapOf(ME to 500_50L, sam to 500_50L), null, food, bank)); p.repo.addSettlement(sam, 200_00, SettleDirection.THEY_PAID, SettleMethod.CASH, bank)
        p.sync(); assertEquals(0, p.book.waiting()); File(dir, "android.json").writeText(sums(p).toString())
    }

    private suspend fun sums(p: Phone): JSONObject {
        val s = p.repo.currentSnapshot(); val l = s.ledger; val people = s.shared.people; val groups = p.db.shared().allGroups()
        fun list(x: List<String>) = org.json.JSONArray(x.sorted())
        return JSONObject().put("spent", l.totalSpent()).put("income", l.income()).put("left", l.leftToSpend.left).put("safe", app.leftover.domain.SafeToday.of(l).target)
            .put("budget", s.settings.spendingBudget ?: 0).put("name", s.settings.name).put("payday", s.settings.paydayDay)
            .put("accounts", list(l.accounts.map { "${it.name} ${l.balance(it.id)}" })).put("friends", list(people.map { "${it.name} ${s.shared.balanceWith(it.id)}" }))
            .put("goals", list(l.goals.map { "${it.name} ${l.goalSaved(it.id)}" })).put("bills", list(l.bills.map { "${it.name} ${l.billNextDue(it).toEpochDay()}" }))
            .put("categories", list(l.categories.map { it.name to l.spent(it.id) }.filter { it.second > 0 }.map { "${it.first} ${it.second}" }))
            .put("entries", list(l.transactions.map { "${it.type} ${it.merchant} ${it.amount} ${it.note}" }))
            .put("members", list(p.db.shared().allMembers().map { m -> "${groups.first { it.id == m.groupId }.name}: ${people.first { it.id == m.personId }.name}" }))
            .put("tags", s.tags.size + s.txTags.size).put("changes", p.db.more().allChanges().size)
    }

    private suspend fun pair(): Pair<Phone, Phone> { val a = Phone().apply { setUp("Asha"); account.create(email, password) }; val b = Phone().apply { repo.ensureCategories(); account.signIn(email, password) }; return a to b }
    private suspend fun until(what: String, ok: suspend () -> Boolean) { repeat(100) { if (ok()) return; delay(100) }; assertTrue(what, ok()) }
}
