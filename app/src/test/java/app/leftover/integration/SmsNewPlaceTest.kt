package app.leftover.integration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.LeftoverRepository
import app.leftover.data.OnboardingAnswers
import app.leftover.data.SettingsRepository
import app.leftover.data.db.LeftoverDatabase
import app.leftover.data.db.PendingSmsEntity
import app.leftover.domain.SmsPolicy
import app.leftover.domain.rupees
import app.leftover.sms.ReviewAction
import app.leftover.sms.SmsAlerts
import app.leftover.sms.SmsIngestor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A bank text about a place you haven't paid before arrives with the shop's own name and a category to start from, and still asks first. */
@RunWith(AndroidJUnit4::class)
class SmsNewPlaceTest {
    private lateinit var db: LeftoverDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var repo: LeftoverRepository
    private val waiting = mutableListOf<PendingSmsEntity>()
    private var saved = 0
    private val alerts = object : SmsAlerts {
        override fun saved(transactionId: Long, amount: Long, merchant: String, categoryName: String?, hideAmounts: Boolean, todayLine: String?) { saved++ }
        override fun review(pending: PendingSmsEntity, actions: List<ReviewAction>, hideAmounts: Boolean, todayLine: String?) { waiting += pending }
    }

    @Before fun setUp() { runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LeftoverDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsRepository(context)
        settings.clear()
        repo = LeftoverRepository(db, settings)
        repo.completeOnboarding(OnboardingAnswers(null, null, "Salary", rupees(45_000), 1, rupees(10_000), emptyList()))
        settings.setSmsTracking(true)
    } }

    @After fun tearDown() { runBlocking { settings.clear() }; db.close() }

    @Test fun `a new place gets its name and a category, and waits`(): Unit = runBlocking {
        val ingestor = SmsIngestor(repo, alerts)
        ingestor.handle("VM-ICICIT", "Your account is debited for Rs 250.00 on 28-Dec-26; BUNDL TECHNOLOGIES credited. UPI:412345678901. Call 18002662 for dispute.", System.currentTimeMillis())
        ingestor.handle("VM-ICICIT", "Your account is debited for Rs 90.00 on 28-Dec-26; UBER INDIA SYSTEMS credited. UPI:412345678902. Call 18002662 for dispute.", System.currentTimeMillis())
        assertEquals(0, saved)
        assertEquals(listOf("Swiggy", "Uber"), waiting.map { it.merchant })
        val names = repo.currentSnapshot().categories.associate { it.id to it.name }
        assertEquals(listOf("Eating out", "Transport"), waiting.map { names[it.suggestedCategoryId] })
        // A guess is never accepted along with the clear ones.
        assertTrue(waiting.none { SmsPolicy.isClear(it) })
    }
}
