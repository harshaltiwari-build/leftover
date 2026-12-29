package app.leftover.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ContextThemeWrapper
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.domain.CategoryPick
import app.leftover.domain.rupees
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Draws every widget with made-up numbers, for the phone's widget list (`drawable-nodpi/preview_*`) and to look over.
 * Skipped unless LEFTOVER_WIDGET_SHOTS names a folder to put them in.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetPreviewPictures {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun pick(name: String, icon: String, place: String = "") = CategoryPick(CategoryEntity(id = name.hashCode().toLong(), name = name, icon = icon, color = "sky", kind = CategoryKind.EXPENSE), place)
    private val picks = listOf(pick("Eating out", "food", "Swiggy"), pick("Transport", "transport", "Uber"), pick("Groceries", "groceries", "Blinkit"), pick("Coffee", "coffee"), pick("Shopping", "shopping", "Myntra"), pick("Fun", "fun"))
    private val pad = PadModel(true, false, picks)
    private val left = WidgetModel(
        ready = true, hidden = false, left = rupees(12_480), perDay = rupees(615), daysToPayday = 12,
        presets = listOf(
            QuickPreset("Chai", rupees(20), 1, 1, "Chai", "coffee", "Coffee"), QuickPreset("Uber", rupees(120), 2, 1, "Uber", "transport", "Transport"),
            QuickPreset("Swiggy", rupees(240), 3, 1, "Swiggy", "food", "Eating out"),
        ),
        budgets = listOf(BudgetLine("Eating out", rupees(2_100), rupees(3_000)), BudgetLine("Shopping", rupees(1_200), rupees(4_000))),
        last = LastEntry("Uber", -rupees(120)), todaySpent = rupees(230), safe = "₹385 of ₹615 safe today",
        days = listOf(300, 120, 640, 90, 410, 980, 200, 60, 520, 310, 150, 760, 240, 430, 80, 350, 610, 230, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0).map { rupees(it.toLong()) }, today = 17,
    )

    private fun draw(name: String, wide: Int, tall: Int, views: RemoteViews) {
        val themed = ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_DayNight)
        val dp = context.resources.displayMetrics.density
        val view = views.apply(themed, FrameLayout(themed))
        ShadowLooper.idleMainLooper()
        val w = (wide * dp).toInt(); val h = (tall * dp).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(folder!!, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val folder: String? = System.getenv("LEFTOVER_WIDGET_SHOTS")

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun glance(wide: Int, tall: Int, content: @androidx.compose.runtime.Composable () -> Unit): RemoteViews =
        runBlocking { GlanceRemoteViews().compose(context, DpSize(wide.dp, tall.dp), content = content).remoteViews }

    private fun all(suffix: String) {
        assumeTrue(folder != null)
        TypedAmounts.put(context, 1, "240")
        draw("preview_widget_pad$suffix", 300, 380, EntryPads.views(context, PadKind.PAD, 1, pad, 300, null))
        TypedAmounts.clear(context, 1)
        draw("pad_saved$suffix", 300, 380, EntryPads.views(context, PadKind.PAD, 1, pad, 300, LastLogged.Entry(1, "Uber", rupees(240), 0)))
        draw("pad_empty_small$suffix", 250, 344, EntryPads.views(context, PadKind.PAD, 1, pad, 250, null))
        TypedAmounts.put(context, 2, "150")
        draw("preview_widget_tap$suffix", 300, 200, EntryPads.views(context, PadKind.TAP, 2, pad, 300, null))
        draw("preview_widget_bar$suffix", 300, 100, EntryPads.views(context, PadKind.BAR, 2, pad, 300, null, 100))
        draw("cells_bar_4x1$suffix", 402, 137, EntryPads.views(context, PadKind.BAR, 2, pad, 402, null, 137))
        draw("cells_bar_2x1$suffix", 193, 137, EntryPads.views(context, PadKind.BAR, 2, pad, 193, null, 137))
        draw("bar_saved_2x1$suffix", 193, 137, EntryPads.views(context, PadKind.BAR, 1, pad, 193, LastLogged.Entry(1, "Uber", rupees(240), 0), 137))
        draw("cells_flipped_2x2$suffix", 193, 289, EntryPads.views(context, PadKind.FLIPPED, 2, pad, 193, null, 289))
        draw("cells_flipped_4x2$suffix", 402, 289, EntryPads.views(context, PadKind.FLIPPED, 2, pad, 402, null, 289))
        draw("preview_widget_left$suffix", 300, 200, glance(250, 190) { LeftContent(left) })
        draw("left_low_wide$suffix", 330, 110, glance(300, 110) { LeftContent(left) })
        draw("left_low$suffix", 250, 110, glance(250, 110) { LeftContent(left) })
        draw("left_medium$suffix", 250, 126, glance(250, 126) { LeftContent(left) })
        val today = java.time.LocalDate.of(2026, 12, 28)
        val bills = listOf(BillDueLine(1, "Rent", rupees(12_000), today, 1), BillDueLine(2, "Netflix", rupees(199), today, 4), BillDueLine(3, "Wi-Fi", rupees(699), today, 6))
        draw("preview_widget_bills$suffix", 240, 200, glance(230, 192) { BillsContent(BillsWidgetModel(true, false, bills, rupees(12_898), 3)) })
        draw("quick_logged$suffix", 200, 340, glance(200, 340) { QuickLogContent(left, LastLogged.Entry(1, "Uber", rupees(120), 0)) })
        draw("left_full$suffix", 300, 400, glance(250, 340) { LeftContent(left) })
        // As a tall phone's home screen gives them: 104 dp across and 152 dp down for each cell.
        TypedAmounts.put(context, 1, "240")
        draw("cells_pad_3x2$suffix", 298, 305, EntryPads.views(context, PadKind.PAD, 1, pad, 312, null, 305))
        draw("cells_pad_3x3$suffix", 298, 457, EntryPads.views(context, PadKind.PAD, 1, pad, 312, null, 457))
        draw("cells_tap_4x2$suffix", 402, 305, EntryPads.views(context, PadKind.TAP, 2, pad.copy(picks = picks + listOf(pick("Snacks", "snacks"), pick("Personal", "personal"), pick("Other", "other"))), 416, null, 305))
        draw("cells_left_4x2$suffix", 402, 305, glance(250, 298) { LeftContent(left) })
        draw("cells_left_4x1$suffix", 402, 152, glance(300, 126) { LeftContent(left) })
        draw("cells_left_slim$suffix", 330, 90, glance(250, 84) { LeftContent(left) })
        draw("cells_bills_3x2$suffix", 298, 305, glance(290, 272) { BillsContent(BillsWidgetModel(true, false, bills + bills, rupees(12_898), 7)) })
        draw("cells_bills_paid$suffix", 298, 289, glance(290, 272) { BillsContent(BillsWidgetModel(true, false, bills, rupees(12_898), 3), LastLogged.Entry(1, "Rent", rupees(12_000), 0, 1)) })
        draw("cells_bills_2x2$suffix", 193, 289, glance(180, 272) { BillsContent(BillsWidgetModel(true, false, bills, rupees(12_898), 3)) })
        draw("cells_left_undo$suffix", 402, 289, glance(250, 250) { LeftContent(left.copy(budgets = emptyList()), 1, LastLogged.Entry(1, "Uber", rupees(240), 0)) })
        draw("quick_empty$suffix", 193, 289, glance(180, 248) { QuickLogContent(left.copy(presets = emptyList()), null) })
        draw("preview_widget_quick$suffix", 200, 250, glance(200, 250) { QuickLogContent(left, null) })
    }

    @Test fun light() = all("")

    @Test @Config(qualifiers = "+night") fun dark() = all("_dark")
}
