package app.leftover.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.leftover.LeftoverApp
import app.leftover.R
import app.leftover.domain.Money

/** The next bills to pay, soonest first. Tapping opens Bills, where a bill is marked paid. Amounts follow "Hide balances". */
class BillsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(Small, Tall))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as LeftoverApp
        val model = BillsWidgetModel.from(app.repository.currentSnapshot())
        provideContent { BillsContent(model) }
    }

    companion object {
        val Small = DpSize(180.dp, 110.dp)
        val Tall = DpSize(180.dp, 220.dp)
    }
}

class BillsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BillsWidget()
}

@Composable
private fun BillsContent(model: BillsWidgetModel) {
    val context = LocalContext.current
    val openBills = actionStartActivity(Widgets.open(context, "bills"))
    val root = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(14.dp).clickable(openBills)
    if (!model.ready) {
        Box(root, contentAlignment = Alignment.Center) {
            Text("Open Leftover to set up", style = TextStyle(color = WidgetColors.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        }
        return
    }
    val rows = if (LocalSize.current.height >= 200.dp) 4 else 2
    Column(root) {
        Text("Bills due", style = TextStyle(color = WidgetColors.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        if (model.lines.isEmpty()) {
            Spacer(GlanceModifier.height(6.dp))
            Text("Nothing due soon", style = TextStyle(color = WidgetColors.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            Text("Add bills in Plan › Bills", style = TextStyle(color = WidgetColors.muted, fontSize = 12.sp))
            return@Column
        }
        Text(
            if (model.dueThisWeek > 0) "${Money.display(model.dueThisWeek, model.hidden)} this week" else "None this week",
            style = TextStyle(color = WidgetColors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(GlanceModifier.height(6.dp))
        model.lines.take(rows).forEach { line ->
            Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Text(line.name, style = TextStyle(color = WidgetColors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text(line.whenText, style = TextStyle(color = if (line.daysAway <= 1) WidgetColors.ember else WidgetColors.muted, fontSize = 11.sp, fontWeight = if (line.daysAway <= 1) FontWeight.Bold else FontWeight.Normal))
                }
                Text(Money.display(line.amount, model.hidden), style = TextStyle(color = WidgetColors.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold))
            }
        }
        val more = model.total - minOf(rows, model.lines.size)
        if (more > 0) Text("+$more more", style = TextStyle(color = WidgetColors.muted, fontSize = 11.sp))
    }
}
