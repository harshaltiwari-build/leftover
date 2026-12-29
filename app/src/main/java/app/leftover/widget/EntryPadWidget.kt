package app.leftover.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import app.leftover.LeftoverApp
import app.leftover.R
import app.leftover.domain.CategoryPick
import app.leftover.domain.KeypadInput
import app.leftover.domain.Money
import app.leftover.ui.Routes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private val digits = mapOf(
    R.id.key_0 to "0", R.id.key_1 to "1", R.id.key_2 to "2", R.id.key_3 to "3", R.id.key_4 to "4", R.id.key_5 to "5", R.id.key_6 to "6",
    R.id.key_7 to "7", R.id.key_8 to "8", R.id.key_9 to "9", R.id.key_point to KeypadInput.POINT, R.id.key_del to KeypadInput.DELETE,
)
private val steps = mapOf(R.id.add_10 to "+10", R.id.add_50 to "+50", R.id.add_100 to "+100", R.id.add_500 to "+500")

/** How a widget is laid out. Each has keys that are easy to hit in the height it's for. */
internal enum class PadShape(val layout: Int, val typed: Boolean, val tileRows: List<Int>) {
    CLASSIC(R.layout.widget_pad, true, listOf(R.id.tiles)),
    SHORT(R.layout.widget_pad_short, true, listOf(R.id.tiles)),
    STEPS(R.layout.widget_tap, false, listOf(R.id.tiles)),
    STEPS_TALL(R.layout.widget_tap_tall, false, listOf(R.id.tiles, R.id.tiles_more));

    val keys: Map<Int, String> get() = if (typed) digits else steps + (R.id.key_clear to PadKeys.CLEAR)
    val labels: Map<Int, String> get() = if (typed) emptyMap() else steps
    val hint: Int get() = if (typed) R.string.widget_pad_hint else R.string.widget_tap_hint
    val first: Int get() = if (typed) R.string.widget_pad_first else R.string.widget_tap_first
}

/**
 * Widgets that save an expense without opening anything: make an amount, tap where it went. They use plain views rather than
 * Glance, because each key has to answer at once and a plain widget can redraw just its amount.
 */
internal enum class PadKind(val receiver: Class<out AppWidgetProvider>, val usualHeight: Int) {
    PAD(PadWidgetReceiver::class.java, 380),
    TAP(TapWidgetReceiver::class.java, 200);

    /** Each layout and the height it needs. The same number of rows is 200 dp on one phone and 300 on another, so the height decides, not the rows. */
    val shapes: Map<Int, PadShape> get() = if (this == TAP) mapOf(0 to PadShape.STEPS, 270 to PadShape.STEPS_TALL) else mapOf(0 to PadShape.STEPS, 280 to PadShape.SHORT, 340 to PadShape.CLASSIC)

    fun shape(heightDp: Int): PadShape = shapes.filterKeys { it <= heightDp }.values.last()
}

class PadWidgetReceiver : EntryPadReceiver()

class TapWidgetReceiver : EntryPadReceiver()

sealed class EntryPadReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = soon { EntryPads.draw(context, ids.toSet()) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) = soon { EntryPads.draw(context, setOf(id)) }

    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { TypedAmounts.clear(context, it); ShownShapes.forget(context, it) }
}

/** The taps on [EntryPadReceiver] widgets. Not exported: only Leftover's own widgets can reach it. */
class PadTapReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tap = intent.data ?: return
        val id = tap.getQueryParameter("widget")?.toIntOrNull()
        val shape = PadShape.entries.firstOrNull { it.name == tap.getQueryParameter("shape") }
        when (tap.host) {
            "key" -> if (!EntryPads.press(context, id ?: return, shape ?: return, tap.getQueryParameter("key") ?: return)) soon { EntryPads.draw(context, setOf(id), shape) }
            "save" -> {
                val widget = id ?: return
                // Taken before anything slow happens, so a second tap finds nothing to save.
                val typed = TypedAmounts.take(context, widget)
                if (KeypadInput.toPaise(typed) <= 0) return soon { EntryPads.draw(context, setOf(widget), shape, shape?.first) }
                soon { EntryPads.save(context, widget, typed, tap.getQueryParameter("category")?.toLongOrNull() ?: -1L, tap.getQueryParameter("place").orEmpty()) }
            }
            "undo" -> soon { EntryPads.undo(context) }
            "redraw" -> soon { EntryPads.draw(context) }
        }
    }
}

/** Does [work] off the main thread, and keeps the app alive until it's done. */
private fun BroadcastReceiver.soon(work: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try { work() } catch (e: Exception) { Log.w("Leftover", "Widget couldn't finish", e) } finally { pending?.finish() }
    }
}

/** What's typed on each widget and not saved yet. Digits only, kept so they survive the app being closed. */
internal object TypedAmounts {
    private const val FILE = "widget_typed"
    /** An amount left this long is forgotten when you next type, so yesterday's "24" and today's "50" never make 2450. */
    const val FORGET_MILLIS = 5 * 60 * 1000L

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(context: Context, id: Int): String = prefs(context).getString("$id", "").orEmpty()

    fun press(context: Context, id: Int, key: String, now: Long = System.currentTimeMillis()): String {
        val stale = now - prefs(context).getLong("at$id", 0L) !in 0..FORGET_MILLIS
        val typed = PadKeys.press(if (stale) "" else get(context, id), key)
        put(context, id, typed, now)
        return typed
    }

    fun put(context: Context, id: Int, typed: String, now: Long = System.currentTimeMillis()) = prefs(context).edit().putString("$id", typed).putLong("at$id", now).apply()

    fun take(context: Context, id: Int): String = get(context, id).also { clear(context, id) }

    fun clear(context: Context, id: Int) = prefs(context).edit().remove("$id").remove("at$id").apply()
}

/**
 * The one layout a widget holds while an amount is being typed on it. Otherwise it holds every layout and the home screen picks,
 * and then Android can't redraw just a part.
 */
internal object ShownShapes {
    private fun prefs(context: Context) = context.getSharedPreferences("widget_shape", Context.MODE_PRIVATE)

    fun get(context: Context, id: Int): PadShape? = prefs(context).getString("$id", null)?.let { name -> PadShape.entries.firstOrNull { it.name == name } }

    fun put(context: Context, id: Int, shape: PadShape) = prefs(context).edit().putString("$id", shape.name).apply()

    fun forget(context: Context, id: Int) = prefs(context).edit().remove("$id").apply()
}

internal object EntryPads {
    /** Held while an amount is read or changed and drawn, so a slow redraw can't put an old amount back over a newer key. */
    private val turn = Any()

    private fun manager(context: Context) = AppWidgetManager.getInstance(context)

    private fun ids(context: Context, kind: PadKind): IntArray = manager(context)?.getAppWidgetIds(ComponentName(context, kind.receiver)) ?: IntArray(0)

    /** Draws the widgets named in [only], or all of them. Costs nothing when there are none on the home screen. A tap says which [shape] it was on, and [status] is said in place of the hint. */
    suspend fun draw(context: Context, only: Set<Int>? = null, shape: PadShape? = null, status: Int? = null) {
        val placed = PadKind.entries.flatMap { kind -> ids(context, kind).filter { only == null || it in only }.map { kind to it } }
        if (placed.isEmpty()) return
        val snapshot = (context.applicationContext as LeftoverApp).repository.currentSnapshot()
        val model = PadModel.from(snapshot)
        // Gone from the app since, or edited there: no longer this widget's to undo.
        val saved = LastLogged.fresh(context)?.takeIf { last -> snapshot.transactions.any { it.id == last.id && it.occurredAt == last.at && it.amount == last.amount } }
        val pictures = model.picks.associateWith { picture(context, it) }
        placed.forEach { (kind, id) ->
            val width = widthOf(context, id)
            synchronized(turn) {
                // Undone while this was being worked out: don't offer it again.
                val still = saved?.takeIf { LastLogged.fresh(context)?.id == it.id }
                fun one(shape: PadShape) = views(context, kind, id, model, width, still, shape = shape, status = status) { pictures.getValue(it) }
                val all = shape == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                if (all) ShownShapes.forget(context, id)
                // Some home screens draw a widget taller than they say: 289 dp for 228 on a Motorola. Given every layout, they pick by what they draw.
                if (all) return@synchronized manager(context).updateAppWidget(id, RemoteViews(kind.shapes.entries.associate { (height, it) -> SizeF(40f, height.coerceAtLeast(40).toFloat()) to one(it) }))
                val fits = shape ?: kind.shape(heightOf(context, id, kind))
                manager(context).updateAppWidget(id, one(fits))
                ShownShapes.put(context, id, fits)
            }
        }
    }

    private fun widthOf(context: Context, id: Int): Int = manager(context).getAppWidgetOptions(id)?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)?.takeIf { it > 0 } ?: 250

    /** Upright, a widget is as tall as the most it's told. */
    private fun heightOf(context: Context, id: Int, kind: PadKind): Int = manager(context).getAppWidgetOptions(id)?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)?.takeIf { it > 0 } ?: kind.usualHeight

    private fun picture(context: Context, pick: CategoryPick) = WidgetPictures.tile(context, pick.place, pick.category.icon, pick.category.name)

    fun views(
        context: Context, kind: PadKind, id: Int, model: PadModel, widthDp: Int, saved: LastLogged.Entry?, heightDp: Int = kind.usualHeight,
        shape: PadShape = kind.shape(heightDp), status: Int? = null, pictureOf: (CategoryPick) -> Bitmap = { picture(context, it) },
    ): RemoteViews {
        if (!model.ready) return RemoteViews(context.packageName, R.layout.widget_setup).apply {
            setWords(context, R.id.setup, context.getString(R.string.widget_setup), 14, 700, widthDp - 32)
            setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(context, 0, Widgets.open(context, Routes.HOME), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
        val views = RemoteViews(context.packageName, shape.layout)
        shape.keys.forEach { (view, key) -> views.setOnClickPendingIntent(view, tap(context, "key", id, "key" to key, "shape" to shape.name)) }
        shape.labels.forEach { (view, label) -> views.setWords(context, view, label, 15, 600, 56, spoken = null) }
        views.setOnClickPendingIntent(R.id.undo, tap(context, "undo", id))
        views.setWords(context, R.id.undo, context.getString(R.string.widget_undo), 14, 700, 64)
        val tiles = PadModel.tilesIn(widthDp)
        shape.tileRows.forEachIndexed { row, tilesRow ->
            views.removeAllViews(tilesRow)
            val picks = model.picks.drop(row * tiles).take(tiles)
            picks.forEach { pick ->
                val name = pick.place.ifEmpty { pick.category.name }
                views.addView(tilesRow, RemoteViews(context.packageName, R.layout.widget_tile).apply {
                    setImageViewBitmap(R.id.picture, pictureOf(pick))
                    setWords(context, R.id.name, name, 11, 500, (widthDp - 24) / tiles - 6, spoken = null)
                    setContentDescription(R.id.tile, "Save to $name")
                    setOnClickPendingIntent(R.id.tile, tap(context, "save", id, "category" to pick.category.id.toString(), "place" to pick.place, "shape" to shape.name))
                })
            }
            // Keeps a second row that isn't full in line with the first.
            if (row > 0) repeat(tiles - picks.size) { views.addView(tilesRow, RemoteViews(context.packageName, R.layout.widget_tile).apply { setViewVisibility(R.id.tile, View.INVISIBLE) }) }
        }
        val typed = TypedAmounts.get(context, id)
        if (typed.isEmpty() && saved != null && status == null) showSaved(context, views, saved, model.hidden, widthDp) else showAmount(context, views, typed, context.getString(status ?: shape.hint))
        return views
    }

    /** A key. Only the amount is redrawn, so it answers at once. False when the whole widget has to be drawn first, on the first key of an amount. */
    fun press(context: Context, id: Int, shape: PadShape, key: String): Boolean = synchronized(turn) {
        val typed = TypedAmounts.press(context, id, key)
        change(context, id) { views -> showAmount(context, views, typed, context.getString(shape.hint)) }
    }

    suspend fun save(context: Context, id: Int, typed: String, categoryId: Long, place: String) {
        val repository = (context.applicationContext as LeftoverApp).repository
        val now = System.currentTimeMillis()
        val logged = try {
            val snapshot = repository.currentSnapshot()
            PadModel.entry(snapshot, KeypadInput.toPaise(typed), categoryId, place, now)?.let { tx ->
                val label = place.ifEmpty { snapshot.categories.first { it.id == categoryId }.name }
                LastLogged.Entry(repository.addTransaction(tx), label, tx.amount, now) to snapshot.settings.hideBalances
            }
        } catch (e: Exception) {
            Log.w("Leftover", "Couldn't save from the widget", e)
            null
        }
        if (logged == null) {
            // Nothing was saved, so what was typed comes back, unless something new is there already.
            synchronized(turn) { if (TypedAmounts.get(context, id).isEmpty()) TypedAmounts.put(context, id, typed) }
            return draw(context, setOf(id), status = R.string.widget_not_saved)
        }
        LastLogged.save(context, logged.first)
        change(context, id) { views -> if (TypedAmounts.get(context, id).isEmpty()) showSaved(context, views, logged.first, logged.second, widthOf(context, id)) }
        // Undo lasts ten minutes; then the widget goes back to its hint. Not exact, and never wakes the phone.
        context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, now + LastLogged.FRESH_MILLIS + 1_000, tap(context, "redraw", 0))
        Widgets.refreshAll(context)
    }

    suspend fun undo(context: Context) {
        val app = context.applicationContext as LeftoverApp
        LastLogged.fresh(context)?.let { app.repository.deleteTransaction(it.id) }
        LastLogged.clear(context)
        Widgets.refreshAll(context)
    }

    /** Redraws a part. Does nothing, and says so, when the widget holds every layout. */
    private fun change(context: Context, id: Int, edit: (RemoteViews) -> Unit): Boolean = synchronized(turn) {
        val shape = ShownShapes.get(context, id) ?: return@synchronized false
        manager(context).partiallyUpdateAppWidget(id, RemoteViews(context.packageName, shape.layout).also(edit))
        true
    }

    private fun showAmount(context: Context, views: RemoteViews, typed: String, status: String) {
        views.setViewVisibility(R.id.typing, View.VISIBLE)
        views.setViewVisibility(R.id.saved, View.GONE)
        val amount = "₹" + KeypadInput.display(typed)
        views.setImageViewBitmap(R.id.amount, WidgetPictures.number(context, amount))
        views.setInt(R.id.amount, "setImageAlpha", if (typed.isEmpty()) 90 else 255)
        views.setContentDescription(R.id.amount, if (typed.isEmpty()) context.getString(R.string.widget_no_amount) else amount)
        views.setWords(context, R.id.status, if (typed.isEmpty() || status == context.getString(R.string.widget_not_saved)) status else context.getString(R.string.widget_where), 12, 500, 260)
    }

    private fun showSaved(context: Context, views: RemoteViews, saved: LastLogged.Entry, hidden: Boolean, widthDp: Int) {
        views.setViewVisibility(R.id.typing, View.GONE)
        views.setViewVisibility(R.id.saved, View.VISIBLE)
        val words = if (hidden) "Saved · ${saved.label}" else "Saved ${Money.format(saved.amount, showPaise = true)} · ${saved.label}"
        // What's left beside Undo and the edges.
        views.setWords(context, R.id.saved_text, words, 14, 600, widthDp - 118, lines = 2)
    }

    /** Everything a tap means is in its address, so an old tile can never save to a new tile's place. */
    private fun tap(context: Context, what: String, id: Int, vararg more: Pair<String, String>): PendingIntent {
        val address = Uri.Builder().scheme("leftover-widget").authority(what).appendQueryParameter("widget", "$id").apply { more.forEach { (k, v) -> appendQueryParameter(k, v) } }.build()
        val intent = Intent(context, PadTapReceiver::class.java).setData(address).addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
