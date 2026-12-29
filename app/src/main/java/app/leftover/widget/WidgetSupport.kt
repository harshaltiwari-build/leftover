package app.leftover.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.glance.appwidget.updateAll
import androidx.glance.color.ColorProvider
import app.leftover.LeftoverApp
import app.leftover.MainActivity
import app.leftover.ui.DeepLinks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Colours for the widgets: one value for light and one for dark, chosen by the system. */
internal object WidgetColors {
    val ink = ColorProvider(day = Color(0xFF20251B), night = Color(0xFFF4F4F0))
    val muted = ColorProvider(day = Color(0xFF5E6357), night = Color(0xFFADADA8))
    val onPrimary = ColorProvider(day = Color(0xFFF8F8F2), night = Color(0xFF20251B))
    val track = ColorProvider(day = Color(0xFFECECE3), night = Color(0xFF2E2E2C))
    val ember = ColorProvider(day = Color(0xFFA8360A), night = Color(0xFFF6B08A))
    val positive = ColorProvider(day = Color(0xFF3F5A0B), night = Color(0xFFC5E86B))
}

/** Shows what [load] finds, and again after each of [Widgets.changes]. [first] is what it found before drawing began. */
@Composable
internal fun <T> UpToDate(first: T, load: suspend () -> T, content: @Composable (T) -> Unit) {
    val now by Widgets.changes.collectAsState()
    val began = remember { now }
    val shown by produceState(began to first, now) { if (now != began) value = now to load() }
    // A new key draws it even when nothing in it changed, to take the place of a pad.
    key(shown.first) { content(shown.second) }
}

/** Lets the quick-entry sheet hand over to the full app. */
object WidgetIntents {
    fun openApp(context: Context, route: String): Intent = Widgets.open(context, route)
}

internal object Widgets {
    /** An intent that opens Leftover on a specific screen, for example `add?kind=Income` or `voice`. */
    fun open(context: Context, route: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(DeepLinks.uri(route)), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    /** Goes up by one each time what widgets show may have changed. A widget that's still awake only draws again when it sees this. */
    val changes = MutableStateFlow(0)

    /** Draws every widget again. One that was being added on goes back to what it usually shows. */
    suspend fun refreshAll(context: Context) {
        Flipped.close(context)
        changes.update { it + 1 }
        LeftoverWidget().updateAll(context)
        QuickLogWidget().updateAll(context)
        BillsWidget().updateAll(context)
        EntryPads.draw(context)
    }

    suspend fun model(context: Context): WidgetModel {
        val app = context.applicationContext as LeftoverApp
        return WidgetModel.from(app.repository.currentSnapshot())
    }
}

/** The last entry logged from a widget, so a short-lived "Undo" can be offered. */
object LastLogged {
    private const val FILE = "widget_state"
    internal const val FRESH_MILLIS = 10 * 60 * 1000L

    data class Entry(val id: Long, val label: String, val amount: Long, val at: Long, /** The bill it paid, and how far that bill was paid before. */ val bill: Long = -1, val paidBefore: Long? = null)

    fun save(context: Context, entry: Entry) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putLong("id", entry.id).putString("label", entry.label).putLong("amount", entry.amount).putLong("at", entry.at)
            .putLong("bill", entry.bill).putLong("before", entry.paidBefore ?: -1L).apply()
    }

    fun clear(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().clear().apply()

    /** The entry if it was logged in the last ten minutes, otherwise null. */
    fun fresh(context: Context, now: Long = System.currentTimeMillis()): Entry? {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val id = prefs.getLong("id", -1L)
        val at = prefs.getLong("at", 0L)
        if (id < 0 || now - at > FRESH_MILLIS) return null
        return Entry(id, prefs.getString("label", "") ?: "", prefs.getLong("amount", 0L), at, prefs.getLong("bill", -1L), prefs.getLong("before", -1L).takeIf { it >= 0 })
    }
}
