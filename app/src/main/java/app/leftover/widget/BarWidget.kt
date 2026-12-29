package app.leftover.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import app.leftover.R

/** "Add" and "Say it" as two pills. Each opens a small sheet over the home screen, which itself hands over to the app when it's locked or new. */
class BarWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { manager.updateAppWidget(it, views(context)) }

    companion object {
        fun views(context: Context) = RemoteViews(context.packageName, R.layout.widget_bar).apply {
            setWords(context, R.id.bar_add_text, context.getString(R.string.widget_add_expense), 16, 700, 80)
            setWords(context, R.id.bar_voice_text, context.getString(R.string.widget_say_it), 16, 700, 80)
            setOnClickPendingIntent(R.id.bar_add, PendingIntent.getActivity(context, 1, Widgets.add(context, "Expense", locked = false), FLAGS))
            setOnClickPendingIntent(R.id.bar_voice, PendingIntent.getActivity(context, 2, Widgets.say(context, locked = false), FLAGS))
        }

        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    }
}
