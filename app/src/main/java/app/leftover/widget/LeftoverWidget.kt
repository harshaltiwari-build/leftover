package app.leftover.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ColorFilter
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.unit.ColorProvider
import app.leftover.R
import app.leftover.domain.Money
import app.leftover.ui.Routes

/**
 * "Left to spend" on the home screen. One widget, laid out by size: one row (the number and
 * an add button), medium (adds Expense / Income buttons), then a chart of your days, budgets and the last entry as it grows.
 * Amounts follow the in-app "Hide balances" setting.
 */
class LeftoverWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(Tiny, Slim, Small, Low, LowWide, Medium, MediumWide, Chart, Large, Long, Larger, Full))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = Widgets.model(context)
        provideContent { LeftContent(model) }
    }

    companion object {
        val Tiny = DpSize(110.dp, 84.dp)
        val Slim = DpSize(250.dp, 84.dp)
        val Small = DpSize(110.dp, 110.dp)
        val Low = DpSize(250.dp, 110.dp)
        val LowWide = DpSize(300.dp, 110.dp)
        val Medium = DpSize(250.dp, 126.dp)
        val MediumWide = DpSize(300.dp, 126.dp)
        val Chart = DpSize(250.dp, 190.dp)
        val Large = DpSize(250.dp, 250.dp)
        val Long = DpSize(250.dp, 268.dp)
        val Larger = DpSize(250.dp, 298.dp)
        val Full = DpSize(250.dp, 340.dp)
    }
}

class LeftoverWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LeftoverWidget()
}

@Composable
internal fun LeftContent(model: WidgetModel) {
    val context = LocalContext.current
    val size = LocalSize.current
    val openHome = actionStartActivity(Widgets.open(context, Routes.HOME))
    val root = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(14.dp)

    if (!model.ready) {
        Box(root.clickable(openHome), contentAlignment = Alignment.Center) {
            Words("Open Leftover to set up", 14, WidgetColors.ink, bold = true)
        }
        return
    }

    val addExpense = actionStartActivity(Widgets.add(context, "Expense", model.locked))
    val addIncome = actionStartActivity(Widgets.add(context, "Income", model.locked))
    val wide = size.width >= 220.dp
    // Too low for two buttons, or a fourth line.
    val low = size.height < 126.dp
    val tall = size.height >= 220.dp
    val budgets = model.budgets.take(if (size.height >= 330.dp) 3 else 2)
    // Under it when tall: 33 dp for each budget, and 232 for the rest with the chart.
    val chart = wide && model.days.isNotEmpty() && (if (tall) size.height >= 232.dp + 33.dp * budgets.size else size.height >= 180.dp)

    if (size.height < 110.dp) {
        // One row of the home screen: the number, and a way to add beside it.
        val room = size.width.value.toInt() - 28 - if (wide) 102 else 0
        Row(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().clickable(openHome)) {
                Words("Left to spend", 12, WidgetColors.muted, bold = true, maxWidthDp = room)
                Words(Money.display(model.left, model.hidden), 28, WidgetColors.ink, bold = true, maxWidthDp = room)
            }
            if (wide) Pill("+ Add", R.drawable.widget_btn_primary, WidgetColors.onPrimary, addExpense, GlanceModifier.width(92.dp))
        }
        return
    }

    Column(root, verticalAlignment = if (wide && !tall && !chart) Alignment.CenterVertically else Alignment.Top) {
        if (wide) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight().clickable(openHome)) { Summary(model, short = low || (chart && !tall), beside = !tall && !chart) }
                Spacer(GlanceModifier.width(10.dp))
                if (!tall && !chart) {
                    Column(GlanceModifier.width(112.dp)) {
                        Pill("− Expense", R.drawable.widget_btn_primary, WidgetColors.onPrimary, addExpense)
                        if (!low) {
                            Spacer(GlanceModifier.height(8.dp))
                            Pill("+ Income", R.drawable.widget_btn_quiet, WidgetColors.ink, addIncome)
                        }
                    }
                }
            }
        } else {
            Column(GlanceModifier.defaultWeight().clickable(openHome)) { Summary(model) }
            Pill("+ Add", R.drawable.widget_btn_primary, WidgetColors.onPrimary, addExpense)
        }

        if (chart) {
            Spacer(GlanceModifier.height(8.dp))
            DayBars(model)
        }
        if (chart && !tall) {
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth()) {
                Pill("+ Add", R.drawable.widget_btn_primary, WidgetColors.onPrimary, addExpense, GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(8.dp))
                Pill("Say it", R.drawable.widget_btn_quiet, WidgetColors.ink, actionStartActivity(Widgets.say(context, model.locked)), GlanceModifier.defaultWeight())
            }
        }
        if (tall) {
            Spacer(GlanceModifier.height(10.dp))
            // Each in a column of its own: a widget's column shows ten things at most and drops the rest.
            budgets.forEach { line ->
                Column(GlanceModifier.fillMaxWidth()) {
                    Row(GlanceModifier.fillMaxWidth()) {
                        Box(GlanceModifier.defaultWeight()) { Words(line.name, 12, WidgetColors.ink, bold = true, maxWidthDp = 130) }
                        val over = line.spent > line.limit
                        Words(
                            if (model.hidden) Money.HIDDEN else if (over) "${Money.format(line.spent - line.limit)} over" else "${Money.format(line.limit - line.spent)} left",
                            12, if (over) WidgetColors.ember else WidgetColors.ink, bold = true,
                        )
                    }
                    Spacer(GlanceModifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = (line.spent.toFloat() / line.limit).coerceIn(0f, 1f), modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                        color = if (line.spent > line.limit) WidgetColors.ember else WidgetColors.ink, backgroundColor = WidgetColors.track,
                    )
                    Spacer(GlanceModifier.height(8.dp))
                }
            }
            model.last?.let { last ->
                Row(GlanceModifier.fillMaxWidth()) {
                    Box(GlanceModifier.defaultWeight()) { Words("Last: ${last.title}", 12, WidgetColors.muted, maxWidthDp = 140) }
                    Words(Money.display(last.amount, model.hidden, signed = true), 12, WidgetColors.ink, bold = true)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth()) {
                Pill("− Expense", R.drawable.widget_btn_primary, WidgetColors.onPrimary, addExpense, GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(8.dp))
                Pill("+ Income", R.drawable.widget_btn_quiet, WidgetColors.ink, addIncome, GlanceModifier.defaultWeight())
            }
        }
    }
}

@Composable
private fun Summary(model: WidgetModel, short: Boolean = false, beside: Boolean = false) {
    // The edges, and the buttons when they're beside it.
    val room = LocalSize.current.width.value.toInt() - 28 - if (beside) 122 else 0
    Words("Left to spend", 12, WidgetColors.muted, bold = true)
    Words(Money.display(model.left, model.hidden), 30, WidgetColors.ink, bold = true, maxWidthDp = room)
    Words(
        model.safe.removeSuffix(if (room < 130) " today" else "").ifEmpty { if (model.hidden) "Hidden · tap to open" else "${model.daysToPayday} ${if (model.daysToPayday == 1) "day" else "days"} to payday" },
        12, WidgetColors.muted, maxWidthDp = room,
    )
    if (!short && !model.hidden && model.todaySpent > 0) {
        Words("Today ${Money.format(model.todaySpent)} spent", 12, WidgetColors.ink, bold = true, maxWidthDp = room)
    }
}

@Composable
internal fun Pill(label: String, background: Int, textColor: ColorProvider, action: Action, modifier: GlanceModifier = GlanceModifier.fillMaxWidth(), picture: Bitmap? = null, maxWidthDp: Int = 130) {
    Box(
        modifier.height(44.dp).background(ImageProvider(background)).clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (picture != null) {
                Image(ImageProvider(picture), null, GlanceModifier.size(26.dp))
                Spacer(GlanceModifier.width(8.dp))
            }
            Words(label, 13, textColor, bold = true, maxWidthDp = maxWidthDp)
        }
    }
}

/** What you spent on each day of the cycle, today picked out, and dots for the days to come. */
@Composable
private fun DayBars(model: WidgetModel) = Box(GlanceModifier.fillMaxWidth().height(40.dp)) {
    val drawn = GlanceModifier.fillMaxSize()
    Image(ImageProvider(WidgetPictures.bars(model.days, model.today, only = false)), "Your spending day by day", drawn, ContentScale.FillBounds, ColorFilter.tint(WidgetColors.muted))
    Image(ImageProvider(WidgetPictures.bars(model.days, model.today, only = true)), null, drawn, ContentScale.FillBounds, ColorFilter.tint(WidgetColors.positive))
}
