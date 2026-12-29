package app.leftover.widget

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.rupees
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** A widget's column silently drops everything past its tenth child, so the fullest widgets are checked down to their last button. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetSizesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val full = WidgetModel(
        ready = true, hidden = false, left = rupees(12_480), perDay = rupees(615), daysToPayday = 12,
        presets = listOf("Chai", "Uber", "Swiggy", "Metro").mapIndexed { i, name -> QuickPreset(name, rupees(20L + i), 1, 1, name) },
        budgets = listOf("Eating out", "Shopping", "Groceries").map { BudgetLine(it, rupees(100), rupees(300)) },
        last = LastEntry("Uber", -rupees(120)), todaySpent = rupees(230), days = List(30) { rupees(100) }, today = 9,
    )

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun words(size: DpSize, content: @Composable () -> Unit): String {
        val views = runBlocking { GlanceRemoteViews().compose(context, size, content = content).remoteViews }
        fun View.words(): List<String> = if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).words() } else listOfNotNull(contentDescription?.toString())
        return views.apply(context, FrameLayout(context)).words().joinToString("|")
    }

    private fun shows(text: String, vararg wanted: String) = wanted.forEach { assertTrue("$it is missing from $text", it in text) }

    @Test fun `left to spend keeps its buttons at every size`() {
        shows(words(LeftoverWidget.Tiny) { LeftContent(full) }, "₹12,480")
        shows(words(LeftoverWidget.Slim) { LeftContent(full) }, "₹12,480", "+ Add")
        shows(words(LeftoverWidget.Larger) { LeftContent(full) }, "Eating out", "Shopping", "Last: Uber", "Expense", "Income")
        shows(words(LeftoverWidget.Small) { LeftContent(full) }, "+ Add")
        shows(words(LeftoverWidget.Low) { LeftContent(full) }, "Expense")
        shows(words(LeftoverWidget.Medium) { LeftContent(full) }, "Expense", "Income")
        shows(words(LeftoverWidget.Chart) { LeftContent(full) }, "Expense", "Income")
        shows(words(LeftoverWidget.Large) { LeftContent(full) }, "Expense", "Income", "Last: Uber")
        shows(words(LeftoverWidget.Full) { LeftContent(full) }, "Eating out", "Shopping", "Groceries", "Last: Uber", "Expense", "Income")
    }

    /** Found on the phone: with no budgets, half the widget was empty. */
    @Test fun `left to spend fills its room with the chart when there are no budgets`() {
        val chart = "Your spending day by day"
        shows(words(LeftoverWidget.Large) { LeftContent(full.copy(budgets = emptyList())) }, chart, "Last: Uber", "Expense")
        shows(words(LeftoverWidget.Long) { LeftContent(full.copy(budgets = full.budgets.take(1))) }, chart, "Eating out", "Last: Uber", "Expense")
        assertTrue(chart !in words(LeftoverWidget.Large) { LeftContent(full) })
    }

    @Test fun `quick log has a size for each button more`() {
        (1..5).forEach { slots -> shows(words(DpSize(200.dp, heightFor(slots))) { QuickLogContent(full, null) }, "+ Other", *full.presets.take(slots - 1).map { it.label }.toTypedArray()) }
    }

    @Test fun `an empty quick log says how it fills up`() {
        val hint = "Log the same spend twice"
        shows(words(DpSize(110.dp, heightFor(4))) { QuickLogContent(full.copy(presets = emptyList()), null) }, hint, "+ Other")
        assertTrue(hint !in words(DpSize(110.dp, heightFor(4))) { QuickLogContent(full, null) })
    }

    @Test fun `bills keep their ticks, and Undo after one is paid`() {
        val today = java.time.LocalDate.of(2026, 12, 28)
        val model = BillsWidgetModel(true, false, listOf("Rent", "Wi-Fi", "Netflix").mapIndexed { i, n -> BillDueLine(i + 1L, n, rupees(100), today, i) }, rupees(300), 3)
        listOf(180, 230, 290).forEach { wide ->
            shows(words(DpSize(wide.dp, billsHeight(3))) { BillsContent(model) }, "Rent", "Mark Rent paid", "Mark Netflix paid", "₹100")
            shows(words(DpSize(wide.dp, billsHeight(3))) { BillsContent(model, LastLogged.Entry(9, "Rent", 100, 0, 1)) }, "Paid Rent", "Undo", "Mark Wi-Fi paid")
        }
    }

    @Test fun `an amount too long for its space gets smaller, and is never cut`() {
        val short = WidgetText.picture(context, "₹12", 30, 700, 100)
        val long = WidgetText.picture(context, "₹12,34,567.50", 30, 700, 100)
        val density = context.resources.displayMetrics.density
        assertTrue(long.width <= 100 * density && long.height < short.height)
    }

    @Test fun `every word is in the app's font, not the phone's`() {
        fun View.texts(): Int = if (this is ViewGroup) (0 until childCount).sumOf { getChildAt(it).texts() } else if (this is android.widget.TextView) 1 else 0
        val pad = PadModel(true, false, listOf(app.leftover.domain.CategoryPick(app.leftover.data.db.CategoryEntity(1, "Eating out", "food", "sky", app.leftover.data.db.CategoryKind.EXPENSE))))
        val saved = LastLogged.Entry(1, "Uber", 100, 0)
        val drawn = PadKind.entries.map { EntryPads.views(context, it, 77, pad, 300, saved) } + EntryPads.views(context, PadKind.PAD, 78, pad.copy(ready = false), 300, null)
        drawn.forEach { assertEquals(0, it.apply(context, FrameLayout(context)).texts()) }
    }

    @Test fun `quick log keeps Undo and Other beside four spends`() {
        shows(words(DpSize(200.dp, 400.dp)) { QuickLogContent(full, LastLogged.Entry(1, "Uber", 100, 0)) }, "Undo", "Chai", "Uber", "Swiggy", "Metro", "+ Other")
    }

    /** Found on the phone: a three-column number pad drew six tiles, and "Eating out" ran into "Transport". */
    @Test fun `place names never touch their neighbours`() {
        val names = listOf("Eating out", "Transport", "Coffee", "Groceries", "Shopping", "Snacks")
        val picks = names.mapIndexed { i, n -> app.leftover.domain.CategoryPick(app.leftover.data.db.CategoryEntity(i + 1L, n, "food", "sky", app.leftover.data.db.CategoryKind.EXPENSE)) }
        val density = context.resources.displayMetrics.density
        // The launcher says 312 dp here and draws 298.
        listOf(250 to 240, 312 to 298, 400 to 386).forEach { (said, drawn) ->
            val view = EntryPads.views(context, PadKind.PAD, 79, PadModel(true, false, picks), said, null).apply(context, FrameLayout(context))
            view.measure(View.MeasureSpec.makeMeasureSpec((drawn * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((600 * density).toInt(), View.MeasureSpec.EXACTLY))
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            val tiles = view.findViewById<ViewGroup>(app.leftover.R.id.tiles)
            (0 until tiles.childCount).forEach { n ->
                val tile = tiles.getChildAt(n)
                val name = tile.findViewById<android.widget.ImageView>(app.leftover.R.id.name).drawable.intrinsicWidth
                assertTrue("${names[n]} is $name wide in a ${tile.width} tile at $drawn dp", tile.width - name >= 3 * density)
            }
        }
    }

    /** One row of a home screen is anything from 90 to 150 dp, so keys are checked by height, not by rows. */
    @Test fun `every key and place can be hit at any size`() {
        val density = context.resources.displayMetrics.density
        val pad = PadModel(true, false, List(9) { app.leftover.domain.CategoryPick(app.leftover.data.db.CategoryEntity(it + 1L, "Place $it", "food", "sky", app.leftover.data.db.CategoryKind.EXPENSE)) })
        val pads = listOf(200, 230, 270, 280, 288, 305, 340, 380, 457, 600).map { 298 to it }
        val flips = listOf(193 to 100, 193 to 137, 193 to 289, 250 to 196, 298 to 100, 298 to 240, 402 to 137, 402 to 289)
        PadKind.entries.forEach { kind ->
            (if (kind == PadKind.PAD || kind == PadKind.TAP) pads else flips).forEach { (wide, tall) ->
                val shape = kind.shape(tall, wide)
                val what = "$kind $shape at $wide x $tall dp"
                val view = EntryPads.views(context, kind, 80, pad, wide, null, tall).apply(context, FrameLayout(context))
                fun lay() {
                    view.measure(View.MeasureSpec.makeMeasureSpec((wide * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((tall * density).toInt(), View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, view.measuredWidth, view.measuredHeight)
                }
                lay()
                shape.keys.keys.forEach { id -> view.findViewById<View>(id).let { assertTrue("$what: a key is ${it.width / density} x ${it.height / density}", it.height >= 38 * density - 1 && it.width >= 40 * density - 1) } }
                if (shape.mini) { view.findViewById<View>(app.leftover.R.id.steps).visibility = View.GONE; view.findViewById<View>(app.leftover.R.id.tiles).visibility = View.VISIBLE; lay() }
                shape.tileRows.forEach { id -> view.findViewById<ViewGroup>(id).let { row ->
                    assertEquals(what, PadModel.tilesIn(wide), row.childCount)
                    val least = if (shape == PadShape.MINI) 42 else if (shape.mini) 58 else 62
                    assertTrue("$what: places are ${row.height / density} high", row.height >= least * density - 1 && row.bottom <= view.height)
                } }
            }
        }
    }
}
