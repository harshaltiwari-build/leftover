package app.leftover.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import app.leftover.LeftoverApp
import app.leftover.R
import app.leftover.domain.Money

/** The next bills to pay, soonest first. Tapping opens Bills, where a bill is marked paid. Amounts follow "Hide balances". */
class BillsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(Small, Tall, Taller, Tallest))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as LeftoverApp
        val model = BillsWidgetModel.from(app.repository.currentSnapshot())
        provideContent { BillsContent(model) }
    }

    companion object {
        val Small = DpSize(180.dp, 110.dp)
        val Tall = DpSize(180.dp, 220.dp)
        val Taller = DpSize(180.dp, 280.dp)
        val Tallest = DpSize(180.dp, 360.dp)
    }
}

class BillsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BillsWidget()
}

@Composable
internal fun BillsContent(model: BillsWidgetModel) {
    val context = LocalContext.current
    val openBills = actionStartActivity(Widgets.open(context, "bills"))
    val root = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(14.dp).clickable(openBills)
    if (!model.ready) {
        Box(root, contentAlignment = Alignment.Center) {
            Words("Open Leftover to set up", 14, WidgetColors.ink, bold = true)
        }
        return
    }
    val room = LocalSize.current.width.value.toInt() - 28
    // A column shows ten things at most: the heading, six bills and "more".
    val rows = LocalSize.current.height.let { if (it >= 360.dp) 6 else if (it >= 280.dp) 5 else if (it >= 200.dp) 4 else 2 }
    Column(root) {
        Words("Bills due", 12, WidgetColors.muted, bold = true)
        if (model.lines.isEmpty()) {
            Spacer(GlanceModifier.height(6.dp))
            Words("Nothing due soon", 16, WidgetColors.ink, bold = true)
            Words("Add bills in Plan › Bills", 12, WidgetColors.muted)
            return@Column
        }
        Words(
            if (model.dueThisWeek > 0) "${Money.display(model.dueThisWeek, model.hidden)} this week" else "None this week",
            18, WidgetColors.ink, bold = true, maxWidthDp = room,
        )
        Spacer(GlanceModifier.height(6.dp))
        model.lines.take(rows).forEach { line ->
            Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Words(line.name, 13, WidgetColors.ink, bold = true, maxWidthDp = room - 74)
                    Words(line.whenText, 12, if (line.daysAway <= 1) WidgetColors.ember else WidgetColors.muted, bold = line.daysAway <= 1, maxWidthDp = room - 74)
                }
                Words(Money.display(line.amount, model.hidden), 13, WidgetColors.ink, bold = true)
            }
        }
        val more = model.total - minOf(rows, model.lines.size)
        if (more > 0) Words("+$more more", 12, WidgetColors.muted)
    }
}
