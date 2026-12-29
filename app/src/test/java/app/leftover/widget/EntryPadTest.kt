package app.leftover.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.LeftoverApp
import app.leftover.R
import app.leftover.data.OnboardingAnswers
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.domain.KeypadInput
import app.leftover.domain.rupees
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAppWidgetManager
import org.robolectric.shadows.ShadowLooper

/**
 * Robolectric leaves out redrawing part of a widget; a phone draws the part over what's there. And like a home screen, this
 * draws on the main thread, in the order it was asked.
 */
@Implements(AppWidgetManager::class)
class RedrawsParts : ShadowAppWidgetManager() {
    private val main = Handler(Looper.getMainLooper())
    @Implementation protected fun partiallyUpdateAppWidget(id: Int, views: RemoteViews) = updateAppWidget(id, views)
    @Implementation override fun updateAppWidget(id: Int, views: RemoteViews) { main.post { super.updateAppWidget(id, views) } }
}

/** The widgets that save on the home screen, tapped as a person would: nothing here opens the app. */
@RunWith(AndroidJUnit4::class)
@Config(shadows = [RedrawsParts::class])
class EntryPadTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val app get() = context as LeftoverApp
    private val widgets = Shadow.extract<ShadowAppWidgetManager>(AppWidgetManager.getInstance(context))

    @Before fun setUp() = runBlocking {
        app.repository.deleteEverything()
        app.repository.completeOnboarding(OnboardingAnswers(null, null, "Salary", rupees(48_000), 5, rupees(22_000), emptyList()))
        LastLogged.clear(context)
    }

    @After fun nothingOpened() = assertNull("A tap on the widget opened something", shadowOf(app).nextStartedActivity)

    private fun place(kind: PadKind): Int = widgets.createWidget(kind.receiver, kind.shape(kind.usualHeight).layout).also { draw() }
    private fun draw() = runBlocking { EntryPads.draw(context); ShadowLooper.idleMainLooper() }
    private fun view(id: Int): View = widgets.getViewFor(id)
    private fun tap(id: Int, vararg views: Int) = views.forEach { view(id).findViewById<View>(it).performClick(); ShadowLooper.idleMainLooper() }
    private fun tiles(id: Int) = view(id).findViewById<ViewGroup>(R.id.tiles).let { group -> List(group.childCount) { group.getChildAt(it) } }
    private fun tapTile(id: Int, name: String) { tiles(id).first { it.contentDescription == "Save to $name" }.performClick(); ShadowLooper.idleMainLooper() }
    private fun amount(id: Int) = view(id).findViewById<View>(R.id.amount).contentDescription.toString()
    private fun text(id: Int, view: Int) = view(id).findViewById<View>(view).contentDescription.toString()
    private fun savedShows(id: Int) = view(id).findViewById<View>(R.id.saved).visibility == View.VISIBLE
    private fun entries(): List<TransactionEntity> = runBlocking { app.repository.currentSnapshot().transactions.filter { it.source == TxSource.WIDGET } }
    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) { assertTrue("Never happened: $what", System.currentTimeMillis() < end); Thread.sleep(20); ShadowLooper.idleMainLooper() }
    }
    private fun firstTile(id: Int) = tiles(id).first().contentDescription.removePrefix("Save to ").toString()

    @Test fun `typing an amount and tapping a place saves it once, and Undo takes it back`() {
        val id = place(PadKind.PAD)
        tap(id, R.id.key_2, R.id.key_4, R.id.key_0, R.id.key_point, R.id.key_5)
        assertEquals("₹240.5", amount(id))
        val place = firstTile(id)
        tapTile(id, place); tapTile(id, place)
        until("the saved strip") { savedShows(id) }
        assertEquals(24_050L, entries().single().amount)
        assertEquals("Saved ₹240.50 · $place", text(id, R.id.saved_text))
        tap(id, R.id.undo)
        until("Undo") { entries().isEmpty() && !savedShows(id) }
        assertEquals("No amount yet", amount(id))
    }

    @Test fun `a place without an amount asks for one and saves nothing`() {
        val id = place(PadKind.PAD)
        tapTile(id, firstTile(id))
        assertEquals("Type an amount first", text(id, R.id.status))
        assertTrue(entries().isEmpty())
    }

    @Test fun `amounts add up on tap and save, and clear starts again`() {
        val id = place(PadKind.TAP)
        tap(id, R.id.add_100, R.id.add_50, R.id.add_10, R.id.add_10)
        assertEquals("₹170", amount(id))
        tap(id, R.id.key_clear)
        assertEquals("No amount yet", amount(id))
        tap(id, R.id.add_500)
        tapTile(id, firstTile(id))
        until("the save") { entries().size == 1 }
        assertEquals(rupees(500), entries().single().amount)
        until("the saved strip") { savedShows(id) }
    }

    @Test fun `typing again after a save starts a new amount`() {
        val id = place(PadKind.PAD)
        tap(id, R.id.key_5)
        tapTile(id, firstTile(id))
        until("the saved strip") { savedShows(id) }
        tap(id, R.id.key_9)
        assertEquals("₹9", amount(id))
        assertFalse(savedShows(id))
    }

    @Test fun `what's shown is what's stored, however redraws and keys overlap`() {
        val id = place(PadKind.PAD)
        repeat(15) {
            tap(id, R.id.key_del)
            val redraws = List(3) { Thread { runBlocking { EntryPads.draw(context) } }.apply { start() } }
            repeat(4) { tap(id, R.id.key_6); Thread.sleep(3) }
            redraws.forEach { it.join() }
            ShadowLooper.idleMainLooper()
            assertEquals("₹" + KeypadInput.display(TypedAmounts.get(context, id)), amount(id))
            TypedAmounts.clear(context, id)
        }
    }

    @Test fun `each widget keeps its own amount, and a redraw doesn't lose it`() {
        val one = place(PadKind.PAD); val two = place(PadKind.PAD)
        tap(one, R.id.key_7)
        tap(two, R.id.key_3, R.id.key_3)
        draw()
        assertEquals("₹7", amount(one)); assertEquals("₹33", amount(two))
    }

    @Test fun `an amount left for long is forgotten by the next key`() {
        TypedAmounts.press(context, 900, "2", now = 1_000); TypedAmounts.press(context, 900, "4", now = 2_000)
        assertEquals("245", TypedAmounts.press(context, 900, "5", now = 3_000))
        assertEquals("5", TypedAmounts.press(context, 900, "5", now = 3_000 + TypedAmounts.FORGET_MILLIS + 1))
    }

    @Test fun `a category that's gone saves nothing and gives the amount back`() {
        val id = place(PadKind.PAD)
        TypedAmounts.clear(context, id)
        runBlocking { EntryPads.save(context, id, "240", 987_654L, "Uber") }
        ShadowLooper.idleMainLooper()
        assertTrue(entries().isEmpty())
        assertEquals("₹240", amount(id))
        assertEquals("Couldn't save. Open Leftover and check", text(id, R.id.status))
    }

    @Test fun `hidden balances keep the saved amount off the home screen`() {
        runBlocking { app.settings.setHideBalances(true) }
        try {
            val id = place(PadKind.PAD)
            tap(id, R.id.key_8)
            val place = firstTile(id)
            tapTile(id, place)
            until("the saved strip") { savedShows(id) }
            assertEquals("Saved · $place", text(id, R.id.saved_text))
        } finally { runBlocking { app.settings.setHideBalances(false) } }
    }

    @Test fun `with app lock on, the tiles are plain categories`() = runBlocking {
        val snapshot = app.repository.currentSnapshot()
        val category = snapshot.categories.first { it.name == "Transport" }
        app.repository.addTransaction(TransactionEntity(type = TxType.EXPENSE, amount = 100, accountId = snapshot.accounts.first().id, categoryId = category.id, merchant = "Uber", occurredAt = System.currentTimeMillis()))
        val now = app.repository.currentSnapshot()
        assertTrue(PadModel.from(now).picks.any { it.place == "Uber" })
        assertTrue(PadModel.from(now.copy(settings = now.settings.copy(appLock = true))).picks.none { it.place.isNotEmpty() })
    }

    @Test fun `before setup it only offers to open Leftover`() {
        val views = EntryPads.views(context, PadKind.PAD, 5, PadModel(false, false, emptyList()), 250, null)
        assertEquals(R.layout.widget_setup, views.layoutId)
    }

    @Test fun `tiles stay at least 44 dp wide`() {
        listOf(220, 250, 300, 340, 400).forEach { assertTrue((it - 24) / PadModel.tilesIn(it) >= 44) }
    }

    @Test fun `from three columns up, each tile has room for its name beside the next`() {
        listOf(250, 312, 340, 400).forEach { assertTrue("$it dp", (it - 24) / PadModel.tilesIn(it) >= 56) }
    }
}
