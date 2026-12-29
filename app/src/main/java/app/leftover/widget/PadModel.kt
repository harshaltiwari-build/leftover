package app.leftover.widget

import app.leftover.data.Snapshot
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import app.leftover.data.db.canSpend
import app.leftover.domain.CategoryPick
import app.leftover.domain.KeypadInput
import app.leftover.domain.Paise
import app.leftover.domain.QuickPicks

/** What the number pad and "Tap and save" draw. [picks] are the places you use most, the same tiles as on the Add page. */
data class PadModel(val ready: Boolean, val hidden: Boolean, val picks: List<CategoryPick>) {
    companion object {
        const val MOST_TILES = 6
        /** Two rows of them. */
        const val MOST_PICKS = 12

        fun from(snapshot: Snapshot, income: Boolean = false): PadModel {
            val categories = snapshot.categories.filter { !it.hidden && it.kind == if (income) CategoryKind.INCOME else CategoryKind.EXPENSE }
            // With app lock on, the home screen shows plain categories, not where you've been spending.
            val history = if (snapshot.settings.appLock) emptyList() else snapshot.transactions
            return PadModel(snapshot.settings.onboarded, snapshot.settings.hideBalances, QuickPicks.of(history, categories, MOST_PICKS))
        }

        /** How many tiles fit across, with room for names like "Eating out" side by side. */
        fun tilesIn(widthDp: Int): Int = ((widthDp - 24) / 56).coerceIn(3, MOST_TILES)

        /** The entry a tile saves, or null when its category or every account to pay from is gone. */
        fun entry(snapshot: Snapshot, amount: Paise, categoryId: Long, place: String, now: Long): TransactionEntity? {
            if (amount <= 0) return null
            val category = snapshot.categories.firstOrNull { it.id == categoryId } ?: return null
            val account = snapshot.accounts.firstOrNull { !it.archived && it.type.canSpend } ?: return null
            return TransactionEntity(
                type = if (category.kind == CategoryKind.INCOME) TxType.INCOME else TxType.EXPENSE, amount = amount, accountId = account.id, categoryId = category.id,
                merchant = place, occurredAt = now, source = TxSource.WIDGET,
            )
        }
    }
}

/** The amount after a key on a widget: a digit, the point, delete, clear, or "+50" to add ₹50 to what's there. */
object PadKeys {
    const val CLEAR = "clear"
    private const val MOST = 9_999_999L

    fun press(typed: String, key: String): String = when {
        key == CLEAR -> ""
        key.startsWith("+") -> ((typed.substringBefore('.').toLongOrNull() ?: 0L) + (key.drop(1).toLongOrNull() ?: 0L)).coerceAtMost(MOST).toString()
        else -> KeypadInput.press(typed, key)
    }
}
