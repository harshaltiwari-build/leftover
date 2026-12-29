package app.leftover.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import app.leftover.LeftoverApp
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object WidgetKeys {
    val amount = ActionParameters.Key<Long>("amount")
    val category = ActionParameters.Key<Long>("category")
    val account = ActionParameters.Key<Long>("account")
    val label = ActionParameters.Key<String>("label")
    val merchant = ActionParameters.Key<String>("merchant")
}

/** Logs a repeat spend with one tap and remembers it so it can be undone. */
class LogPresetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as LeftoverApp
        val amount = parameters[WidgetKeys.amount] ?: return
        val account = parameters[WidgetKeys.account] ?: return
        val category = parameters[WidgetKeys.category]?.takeIf { it >= 0 }
        val label = parameters[WidgetKeys.label].orEmpty()
        one.withLock {
            val now = System.currentTimeMillis()
            // The widget takes a moment to show it's logged, so a double tap counts once.
            if (LastLogged.fresh(context, now)?.let { it.label == label && it.amount == amount && now - it.at < DOUBLE_TAP } == true) return
            val id = app.repository.addTransaction(
                TransactionEntity(
                    type = TxType.EXPENSE, amount = amount, accountId = account, categoryId = category,
                    merchant = parameters[WidgetKeys.merchant].orEmpty(), occurredAt = now, source = TxSource.WIDGET,
                ),
            )
            LastLogged.save(context, LastLogged.Entry(id, label, amount, now))
        }
        Widgets.refreshAll(context)
    }

    private companion object {
        val one = Mutex()
        const val DOUBLE_TAP = 1_500L
    }
}

/** Deletes the entry that was just logged from the widget. */
class UndoLoggedAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = EntryPads.undo(context)
}
