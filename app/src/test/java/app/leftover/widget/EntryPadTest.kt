package app.leftover.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import androidx.glance.GlanceId
import androidx.glance.action.actionParametersOf
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.LeftoverApp
import app.leftover.R
import app.leftover.data.OnboardingAnswers
import app.leftover.data.db.BillEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.domain.KeypadInput
import app.leftover.domain.rupees
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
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
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/**
 * Robolectric leaves out redrawing part of a widget; a phone draws the part over what's there. And like a home screen, this
 * draws on the main thread, in the order it was asked.
 */
@Implements(AppWidgetManager::class)
class RedrawsParts : ShadowAppWidgetManager() {
    private val main = Handler(Looper.getMainLooper())
    private val whole = java.util.concurrent.ConcurrentHashMap<Int, RemoteViews>()
    @Implementation protected fun partiallyUpdateAppWidget(id: Int, views: RemoteViews) {
        check(sizes(whole[id]) == null) { "Android can't redraw a part of a widget that holds every layout" }
        main.post { super.updateAppWidget(id, views) }
    }
    @Implementation override fun updateAppWidget(id: Int, views: RemoteViews) { whole[id] = views; draw(id, views) }

    /** A drawing left over from the last test can turn up while the next one is still starting. There's no home screen to draw on then. */
    private fun draw(id: Int, views: RemoteViews) = main.post { if (runCatching { ApplicationProvider.getApplicationContext<Context>() }.isSuccess) super.updateAppWidget(id, picked(views)) }

    /** As Android does: by the size the widget is drawn at, whatever the home screen said it would be. */
    private fun picked(views: RemoteViews): RemoteViews =
        ReflectionHelpers.callInstanceMethod(views, "getRemoteViewsToApply", ClassParameter.from(Context::class.java, ApplicationProvider.getApplicationContext()), ClassParameter.from(SizeF::class.java, SizeF(drawnWidth, drawnHeight)))

    private fun sizes(views: RemoteViews?): List<*>? = views?.let { ReflectionHelpers.getField(it, "mSizedRemoteViews") }

    companion object {
        var drawnHeight = 380f
        var drawnWidth = 300f
    }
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
        RedrawsParts.drawnHeight = 380f
        RedrawsParts.drawnWidth = 300f
        Flipped.close(context)
    }

    @After fun nothingOpened() = assertNull("A tap on the widget opened something", shadowOf(app).nextStartedActivity)

    private fun place(kind: PadKind, drawn: Int = kind.usualHeight): Int { RedrawsParts.drawnHeight = drawn.toFloat(); return widgets.createWidget(kind.receivers.first(), kind.shape(drawn).layout).also { draw() } }
    private fun draw() = runBlocking { EntryPads.draw(context); ShadowLooper.idleMainLooper() }
    private fun view(id: Int): View = widgets.getViewFor(id)
    private fun tap(id: Int, vararg views: Int) = views.forEach { view(id).findViewById<View>(it).performClick(); ShadowLooper.idleMainLooper(); until("the key") { TypedAmounts.get(context, id).let { it.isEmpty() || amount(id) == "₹" + KeypadInput.display(it) } } }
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
        until("the question") { text(id, R.id.status) == "Type an amount first" }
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

    /** Found on the phone: the home screen said 228 dp and drew 288.8, so the number pad had no numbers. */
    @Test fun `the layout fits what's drawn, not what the home screen says`() {
        val id = place(PadKind.PAD, drawn = 288)
        AppWidgetManager.getInstance(context).updateAppWidgetOptions(id, android.os.Bundle().apply { putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 228); putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 312) })
        draw()
        tap(id, R.id.key_4, R.id.key_2)
        assertEquals("₹42", amount(id))
        until("one layout while typing") { ShownShapes.get(context, id) == PadShape.SHORT }
        tapTile(id, firstTile(id))
        until("the save") { entries().singleOrNull()?.amount == rupees(42) }
        until("every layout again") { ShownShapes.get(context, id) == null }
        val tap = place(PadKind.TAP, drawn = 288)
        // The save above may still redraw everything after a tap. The next tap picks the layout again.
        until("the taller layout") { tap(tap, R.id.add_50); ShownShapes.get(context, tap) == PadShape.STEPS_TALL }
    }

    @Test fun `the add bar goes from amounts to places in one row, and saves`() {
        RedrawsParts.drawnWidth = 193f
        val id = place(PadKind.BAR, drawn = 137)
        fun shows(view: Int) = view(id).findViewById<View>(view).visibility == View.VISIBLE
        assertTrue(shows(R.id.steps) && !shows(R.id.tiles) && !shows(R.id.next))
        tap(id, R.id.add_100, R.id.add_50)
        until("Next") { shows(R.id.next) }
        draw() // The app changed something meanwhile: every layout again, with the amount kept.
        view(id).findViewById<View>(R.id.next).performClick()
        until("the places") { shows(R.id.tiles) && !shows(R.id.steps) }
        assertEquals("₹150", amount(id))
        tapTile(id, firstTile(id))
        until("the save") { entries().singleOrNull()?.amount == rupees(150) && savedShows(id) }
        assertTrue(shows(R.id.steps) && !shows(R.id.tiles))
    }

    @Test fun `income is added on Left to spend itself, which then shows what it usually does`() {
        RedrawsParts.drawnWidth = 402f; RedrawsParts.drawnHeight = 289f
        val id = 700
        shadowOf(AppWidgetManager.getInstance(context)).addBoundWidget(id, android.appwidget.AppWidgetProviderInfo().apply { provider = android.content.ComponentName(context, LeftoverWidgetReceiver::class.java) })
        draw()
        assertNull("Nothing is drawn over it until it's asked", ShownShapes.get(context, id))
        PadTapReceiver().onReceive(context, Flipped.intent(context, id, income = true))
        assertTrue(Flipped.isOpen(context, id))
        val snapshot = runBlocking { app.repository.currentSnapshot() }
        val gift = PadModel.from(snapshot, income = true).picks.first()
        PadTapReceiver().onReceive(context, EntryPads.intent(context, "key", id, "key" to "+500", "shape" to PadShape.STEPS_TALL.name))
        PadTapReceiver().onReceive(context, EntryPads.intent(context, "save", id, "category" to "${gift.category.id}", "place" to "", "shape" to PadShape.STEPS_TALL.name))
        until("the save") { entries().size == 1 && !Flipped.isOpen(context, id) }
        assertEquals(TxType.INCOME, entries().single().type)
        runBlocking { EntryPads.undo(context) }
        assertTrue(entries().isEmpty())
    }

    @Test fun `closing a pad saves nothing and leaves no amount behind`() {
        Flipped.open(context, 701, income = false)
        fun clear() = PadTapReceiver().onReceive(context, EntryPads.intent(context, "key", 701, "key" to PadKeys.CLEAR, "shape" to PadShape.MINI.name))
        EntryPads.press(context, 701, PadShape.MINI, "+50")
        clear()
        assertTrue("The first press clears the amount", Flipped.isOpen(context, 701) && TypedAmounts.get(context, 701).isEmpty())
        clear()
        until("the pad to close") { !Flipped.isOpen(context, 701) }
        assertTrue(entries().isEmpty())
    }

    @Test fun `a tick pays a bill once, and Undo makes it due again`() = runBlocking {
        app.repository.saveBill(BillEntity(name = "Rent", amount = rupees(9_000), dueDay = 4, icon = "home"))
        val before = app.repository.currentSnapshot()
        val line = BillsWidgetModel.from(before).lines.single()
        val had = before.transactions.size
        listOf(1, 2).map { Thread { runBlocking { BillTaps.pay(context, line.id, line.due.toEpochDay()) } }.apply { start() } }.forEach { it.join() }
        val after = app.repository.currentSnapshot()
        assertEquals(had + 1, after.transactions.size)
        assertTrue(after.ledger.billNextDue(after.bills.single { it.id == line.id }) > line.due)
        EntryPads.undo(context)
        val undone = app.repository.currentSnapshot()
        assertEquals(had, undone.transactions.size)
        assertEquals(line.due, undone.ledger.billNextDue(undone.bills.single { it.id == line.id }))
    }

    @Test fun `a double tap on a saved button logs it once, and a later tap logs it again`() = runBlocking {
        val account = app.repository.currentSnapshot().accounts.first().id
        val pressed = actionParametersOf(WidgetKeys.amount to 5_000L, WidgetKeys.account to account, WidgetKeys.label to "Coffee", WidgetKeys.merchant to "Coffee")
        // Not a real widget: the button doesn't look at which it is.
        val nowhere = object : GlanceId {}
        listOf(launch(Dispatchers.Default) { LogPresetAction().onAction(context, nowhere, pressed) }, launch(Dispatchers.Default) { LogPresetAction().onAction(context, nowhere, pressed) }).joinAll()
        assertEquals(1, entries().size)
        LastLogged.save(context, LastLogged.fresh(context)!!.let { it.copy(at = it.at - 2_000) })
        LogPresetAction().onAction(context, nowhere, pressed)
        assertEquals(2, entries().size)
    }

    @Test fun `all sizes of a widget share one read for each change`() = runBlocking {
        val reads = AtomicInteger()
        val latest = Latest { delay(20); reads.incrementAndGet() }
        assertEquals(listOf(1), List(15) { async(Dispatchers.Default) { latest.at(1) } }.awaitAll().distinct())
        assertEquals(2, latest.at(2))
        assertEquals(2, reads.get())
    }

    @Test fun `keys pressed before the first one is drawn are all kept, in order`() {
        val id = place(PadKind.PAD)
        val keys = view(id).let { v -> listOf(R.id.key_1, R.id.key_2, R.id.key_3).map { v.findViewById<View>(it) } }
        keys.forEach { it.performClick() }
        until("all three") { ShadowLooper.idleMainLooper(); amount(id) == "₹123" }
        assertEquals("123", TypedAmounts.get(context, id))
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
