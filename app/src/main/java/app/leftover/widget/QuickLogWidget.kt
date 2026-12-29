package app.leftover.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.GlanceAppWidgetManager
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
import androidx.glance.layout.width
import app.leftover.R
import app.leftover.domain.Money
import app.leftover.ui.Routes

/**
 * One-tap logging for the spends you repeat. Buttons are built from your own history (see [QuickPresets]), so a new
 * user just sees "+ Other". After a tap the widget offers a real Undo for ten minutes.
 */
class QuickLogWidget : GlanceAppWidget() {
    // A size for each button more. Not the size the home screen says, which can be less than it draws. Android takes 16 at most.
    override val sizeMode = SizeMode.Responsive((1..7).flatMap { slots -> listOf(110.dp, 180.dp).map { DpSize(it, heightFor(slots)) } }.toSet())

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widget = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val latest = Latest { Widgets.model(context) to LastLogged.fresh(context) }
        val first = latest.at(Widgets.changes.value.data)
        provideContent { UpToDate(first, latest) { (model, logged) -> QuickLogContent(model, logged, widget) } }
    }
}

/** The title takes about 24 dp, the edges 24, and each button 50 with its gap. */
internal fun heightFor(slots: Int) = 48.dp + 50.dp * slots

class QuickLogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickLogWidget()

    // Both draw what it usually shows over a pad that's open.
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Flipped.close(context, appWidgetIds.toList())
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        Flipped.close(context, listOf(appWidgetId))
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    }
}

@Composable
internal fun QuickLogContent(model: WidgetModel, logged: LastLogged.Entry?, widget: Int = 0) {
    val context = LocalContext.current
    val size = LocalSize.current
    val root = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).padding(12.dp)

    if (!model.ready) {
        Box(root.clickable(actionStartActivity(Widgets.open(context, Routes.HOME))), contentAlignment = Alignment.Center) {
            Words("Open Leftover to set up", 14, WidgetColors.ink, bold = true)
        }
        return
    }

    // Undo takes a row of its own. Always keep room for "+ Other".
    val slots = (((size.height - 24.dp - 24.dp) / 50.dp).toInt() - if (logged != null) 1 else 0).coerceAtLeast(1)
    val presets = model.presets.take((slots - 1).coerceAtLeast(0))

    Column(root) {
        Words("Quick log", 12, WidgetColors.muted, bold = true)
        Spacer(GlanceModifier.height(6.dp))
        if (logged != null) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Words("Logged ${Money.format(logged.amount)}", 13, WidgetColors.positive, bold = true, maxWidthDp = size.width.value.toInt() - 104)
                    Words(logged.label, 12, WidgetColors.muted, maxWidthDp = size.width.value.toInt() - 104)
                }
                Spacer(GlanceModifier.width(8.dp))
                Pill("Undo", R.drawable.widget_btn_quiet, WidgetColors.ink, actionRunCallback<UndoLoggedAction>(), GlanceModifier.width(72.dp))
            }
            Spacer(GlanceModifier.height(6.dp))
        }
        if (presets.isEmpty() && logged == null && slots >= 3) {
            Words("Log the same spend twice and it gets a button here.", 12, WidgetColors.muted, maxWidthDp = size.width.value.toInt() - 24, lines = 4)
            Spacer(GlanceModifier.height(10.dp))
        }
        presets.forEach { preset ->
            val action = actionRunCallback<LogPresetAction>(
                actionParametersOf(
                    WidgetKeys.amount to preset.amount, WidgetKeys.account to preset.accountId, WidgetKeys.category to (preset.categoryId ?: -1L),
                    WidgetKeys.label to preset.label, WidgetKeys.merchant to preset.merchant,
                ),
            )
            // In a column of its own: a widget's column shows ten things at most and drops the rest, "+ Other" first.
            Column(GlanceModifier.fillMaxWidth()) {
                Pill("${preset.label} ${Money.format(preset.amount)}", R.drawable.widget_btn_primary, WidgetColors.onPrimary, action, picture = WidgetPictures.tile(context, preset.merchant, preset.icon, preset.category), maxWidthDp = (size.width.value.toInt() - 74).coerceAtLeast(40))
                Spacer(GlanceModifier.height(6.dp))
            }
        }
        Pill("+ Other", R.drawable.widget_btn_quiet, WidgetColors.ink, actionSendBroadcast(Flipped.intent(context, widget, income = false)))
    }
}
