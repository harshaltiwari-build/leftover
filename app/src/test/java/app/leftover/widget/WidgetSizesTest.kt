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
        shows(words(LeftoverWidget.Small) { LeftContent(full) }, "+ Add")
        shows(words(LeftoverWidget.Low) { LeftContent(full) }, "Expense")
        shows(words(LeftoverWidget.Medium) { LeftContent(full) }, "Expense", "Income")
        shows(words(LeftoverWidget.Chart) { LeftContent(full) }, "+ Add", "Say it")
        shows(words(LeftoverWidget.Large) { LeftContent(full) }, "Expense", "Income", "Last: Uber")
        shows(words(LeftoverWidget.Full) { LeftContent(full) }, "Eating out", "Shopping", "Groceries", "Last: Uber", "Expense", "Income")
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
        val drawn = PadKind.entries.map { EntryPads.views(context, it, 77, pad, 300, saved) } + EntryPads.views(context, PadKind.PAD, 78, pad.copy(ready = false), 300, null) + BarWidgetReceiver.views(context)
        drawn.forEach { assertEquals(0, it.apply(context, FrameLayout(context)).texts()) }
    }

    @Test fun `quick log keeps Undo and Other beside four spends`() {
        shows(words(DpSize(200.dp, 400.dp)) { QuickLogContent(full, LastLogged.Entry(1, "Uber", 100, 0)) }, "Undo", "Chai", "Uber", "Swiggy", "Metro", "+ Other")
    }
}
