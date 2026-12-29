package app.leftover.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionSendBroadcast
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
import androidx.glance.layout.size
import androidx.glance.layout.width
import app.leftover.LeftoverApp
import app.leftover.R
import app.leftover.data.db.canSpend
import app.leftover.domain.Money
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The next bills to pay, soonest first. A tick marks one paid, with Undo for ten minutes. Amounts follow "Hide balances". */
class BillsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive((1..5).flatMap { rows -> listOf(180.dp, 230.dp, 290.dp).map { DpSize(it, billsHeight(rows)) } }.toSet())

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as LeftoverApp
        val latest = Latest { BillsWidgetModel.from(app.repository.currentSnapshot()) to LastLogged.fresh(context)?.takeIf { it.bill >= 0 } }
        val first = latest.at(Widgets.changes.value.data)
        provideContent { UpToDate(first, latest) { (model, paid) -> BillsContent(model, paid) } }
    }
}

/** The edges, the heading and the total take 72 dp, and each bill 40. */
internal fun billsHeight(rows: Int) = 72.dp + 40.dp * rows

/** Marks a bill paid from its widget. */
internal object BillTaps {
    private val one = Mutex()

    /** [due] is the date shown beside the tick, so a second tap can't pay the month after. */
    suspend fun pay(context: Context, id: Long, due: Long) {
        one.withLock {
            val repository = (context.applicationContext as LeftoverApp).repository
            val snapshot = repository.currentSnapshot()
            val bill = snapshot.bills.firstOrNull { it.id == id && !it.archived } ?: return@withLock
            val date = snapshot.ledger.billNextDue(bill)
            val from = snapshot.accounts.filter { !it.archived }.let { all -> all.firstOrNull { it.id == bill.accountId } ?: all.firstOrNull { it.type.canSpend } } ?: return@withLock
            if (date.toEpochDay() != due) return@withLock
            val entry = repository.markBillPaid(bill, date, from.id)
            LastLogged.save(context, LastLogged.Entry(entry, bill.name, bill.amount, System.currentTimeMillis(), bill.id, bill.paidThroughEpochDay))
        }
        Widgets.refreshAll(context)
    }

    fun intent(context: Context, line: BillDueLine) = EntryPads.intent(context, "paid", 0, "bill" to "${line.id}", "due" to "${line.due.toEpochDay()}")
}

class BillsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BillsWidget()
}

@Composable
internal fun BillsContent(model: BillsWidgetModel, paid: LastLogged.Entry? = null) {
    val context = LocalContext.current
    val root = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(14.dp)
    if (!model.ready) {
        Box(root.clickable(actionStartActivity(Widgets.open(context, "bills"))), contentAlignment = Alignment.Center) {
            Words("Open Leftover to set up", 14, WidgetColors.ink, bold = true)
        }
        return
    }
    val room = LocalSize.current.width.value.toInt() - 28
    // A column shows ten things at most: the heading, Undo and five bills. Undo takes the room of a bill, where there's more than one.
    val rows = ((LocalSize.current.height - 72.dp) / 40.dp).toInt().coerceIn(1, 5) - if (paid != null) 1 else 0
    // Too narrow for a column of amounts: they go under the name.
    val narrow = room < 200
    val names = room - if (narrow) 48 else 114
    Column(root) {
        Row(GlanceModifier.fillMaxWidth()) {
            Box(GlanceModifier.defaultWeight()) { Words("Bills due", 12, WidgetColors.muted, bold = true) }
            if (model.lines.isNotEmpty() && !narrow) Words("Tick when paid", 12, WidgetColors.muted, maxWidthDp = 90)
        }
        if (paid != null) {
            Row(GlanceModifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.defaultWeight()) { Words("Paid ${paid.label}", 14, WidgetColors.positive, bold = true, maxWidthDp = room - 80) }
                Pill("Undo", R.drawable.widget_btn_quiet, WidgetColors.ink, actionRunCallback<UndoLoggedAction>(), GlanceModifier.width(72.dp))
            }
        }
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
            Row(GlanceModifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Words(line.name, 13, WidgetColors.ink, bold = true, maxWidthDp = names)
                    Words(if (narrow) "${Money.display(line.amount, model.hidden)} · ${line.whenText}" else line.whenText, 12, if (line.daysAway <= 1) WidgetColors.ember else WidgetColors.muted, bold = line.daysAway <= 1, maxWidthDp = names)
                }
                if (!narrow) Words(Money.display(line.amount, model.hidden), 13, WidgetColors.ink, bold = true, maxWidthDp = 68)
                // The space beside the tick belongs to it, so it's easy to hit.
                Box(GlanceModifier.width(44.dp).height(40.dp).clickable(actionSendBroadcast(BillTaps.intent(context, line))), contentAlignment = Alignment.CenterEnd) {
                    Box(GlanceModifier.size(34.dp).background(ImageProvider(R.drawable.widget_btn_quiet)), contentAlignment = Alignment.Center) {
                        Image(ImageProvider(R.drawable.widget_tick), "Mark ${line.name} paid", GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(WidgetColors.ink))
                    }
                }
            }
        }
    }
}
