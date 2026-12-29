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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val digits = mapOf(
    R.id.key_0 to "0", R.id.key_1 to "1", R.id.key_2 to "2", R.id.key_3 to "3", R.id.key_4 to "4", R.id.key_5 to "5", R.id.key_6 to "6",
    R.id.key_7 to "7", R.id.key_8 to "8", R.id.key_9 to "9", R.id.key_point to KeypadInput.POINT, R.id.key_del to KeypadInput.DELETE,
)
private val steps = mapOf(R.id.add_10 to "+10", R.id.add_50 to "+50", R.id.add_100 to "+100", R.id.add_500 to "+500")

/** How a widget is laid out. Each has keys that are easy to hit in the space it's for. A [mini] one shows the places in the keys' place, after "Next". */
internal enum class PadShape(val layout: Int, val typed: Boolean, val tileRows: List<Int>, val mini: Boolean = false) {
    CLASSIC(R.layout.widget_pad, true, listOf(R.id.tiles)),
    SHORT(R.layout.widget_pad_short, true, listOf(R.id.tiles)),
    STEPS(R.layout.widget_tap, false, listOf(R.id.tiles)),
    STEPS_TALL(R.layout.widget_tap_tall, false, listOf(R.id.tiles, R.id.tiles_more)),
    NARROW(R.layout.widget_narrow, false, listOf(R.id.tiles)),
    MINI(R.layout.widget_mini, false, listOf(R.id.tiles), mini = true),
    MINI_NAMED(R.layout.widget_mini, false, listOf(R.id.tiles), mini = true);

    val keys: Map<Int, String> get() = if (typed) digits else steps + (R.id.key_clear to PadKeys.CLEAR)
    val labels: Map<Int, String> get() = if (typed) emptyMap() else steps
    val hint: Int get() = if (mini) R.string.widget_mini_hint else if (typed) R.string.widget_pad_hint else R.string.widget_tap_hint
    val first: Int get() = if (typed) R.string.widget_pad_first else R.string.widget_tap_first
}

/** A layout and the least space it needs, in dp. */
internal data class Fit(val wide: Int, val tall: Int, val shape: PadShape)

/**
 * Widgets that save an expense without opening anything: make an amount, tap where it went. They use plain views rather than
 * Glance, because each key has to answer at once and a plain widget can redraw just its amount.
 */
internal enum class PadKind(val receivers: List<Class<out AppWidgetProvider>>, val usualHeight: Int, val fits: List<Fit>) {
    PAD(listOf(PadWidgetReceiver::class.java), 380, listOf(Fit(40, 40, PadShape.STEPS), Fit(40, 280, PadShape.SHORT), Fit(40, 340, PadShape.CLASSIC))),
    TAP(listOf(TapWidgetReceiver::class.java), 200, listOf(Fit(40, 40, PadShape.STEPS), Fit(40, 270, PadShape.STEPS_TALL))),
    BAR(listOf(BarWidgetReceiver::class.java), 100, anySize),
    /** Left to spend and Quick log, while an amount is being added on them. See [Flipped]. */
    FLIPPED(listOf(LeftoverWidgetReceiver::class.java, QuickLogWidgetReceiver::class.java), 200, anySize);

    /**
     * The layout for a space, chosen as Android does: the closest of those that fit. The same number of rows is 200 dp on one
     * phone and 300 on another, so the size decides, not the rows.
     */
    fun shape(heightDp: Int, widthDp: Int = 300): PadShape =
        (fits.filter { it.wide <= widthDp && it.tall <= heightDp }.minByOrNull { (widthDp - it.wide) * (widthDp - it.wide) + (heightDp - it.tall) * (heightDp - it.tall) } ?: fits.first()).shape
}

private val anySize get() = listOf(Fit(40, 40, PadShape.MINI), Fit(40, 130, PadShape.MINI_NAMED), Fit(150, 236, PadShape.NARROW), Fit(230, 196, PadShape.STEPS), Fit(230, 270, PadShape.STEPS_TALL))

class PadWidgetReceiver : EntryPadReceiver()

class TapWidgetReceiver : EntryPadReceiver()

/** "Tap and save" in one row of the home screen. */
class BarWidgetReceiver : EntryPadReceiver()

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
            "open" -> { Flipped.open(context, id ?: return, income = tap.getQueryParameter("income") == "true"); soon { EntryPads.draw(context, setOf(id)) } }
            "key" -> {
                val key = tap.getQueryParameter("key") ?: return
                if (key == PadKeys.CLEAR && Flipped.isOpen(context, id ?: return) && TypedAmounts.get(context, id).isEmpty()) return soon { Widgets.refreshAll(context) }
                if (!EntryPads.press(context, id ?: return, shape ?: return, key)) soon { EntryPads.draw(context, setOf(id), shape) }
            }
            "next" -> if (!EntryPads.next(context, id ?: return)) soon { EntryPads.draw(context, setOf(id), shape); EntryPads.next(context, id) }
            "save" -> {
                val widget = id ?: return
                // Taken before anything slow happens, so a second tap finds nothing to save.
                val typed = TypedAmounts.take(context, widget)
                if (KeypadInput.toPaise(typed) <= 0) return soon { EntryPads.draw(context, setOf(widget), shape, shape?.first) }
                soon { EntryPads.save(context, widget, typed, tap.getQueryParameter("category")?.toLongOrNull() ?: -1L, tap.getQueryParameter("place").orEmpty()) }
            }
            "undo" -> soon { EntryPads.undo(context) }
            "paid" -> soon { BillTaps.pay(context, tap.getQueryParameter("bill")?.toLongOrNull() ?: -1L, tap.getQueryParameter("due")?.toLongOrNull() ?: -1L) }
            // An amount being added stays; that widget is drawn again when it's saved or closed.
            "redraw" -> soon { if (Flipped.any(context)) EntryPads.draw(context) else Widgets.refreshAll(context) }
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

/** Left to spend and Quick log widgets that are showing a pad to add on, in place of what they usually show. */
internal object Flipped {
    private fun prefs(context: Context) = context.getSharedPreferences("widget_flipped", Context.MODE_PRIVATE)

    fun open(context: Context, id: Int, income: Boolean) { TypedAmounts.clear(context, id); prefs(context).edit().putBoolean("$id", income).apply() }

    fun isOpen(context: Context, id: Int): Boolean = prefs(context).contains("$id")

    fun income(context: Context, id: Int): Boolean = prefs(context).getBoolean("$id", false)

    fun any(context: Context): Boolean = prefs(context).all.isNotEmpty()

    /** Closes the pads on [ids], or all of them, and has those widgets draw what they usually show. */
    fun close(context: Context, ids: Collection<Int>? = null) {
        val open = prefs(context).all.keys.filter { ids == null || it.toIntOrNull() in ids }
        if (open.isEmpty()) return
        prefs(context).edit().apply { open.forEach(::remove) }.apply()
        Widgets.changes.update { it.copy(closed = it.closed + 1) }
    }

    /** The tap that opens a pad on widget [id]. */
    fun intent(context: Context, id: Int, income: Boolean): Intent = EntryPads.intent(context, "open", id, "income" to "$income")
}

internal object EntryPads {
    /** Held while an amount is read or changed and drawn, so a slow redraw can't put an old amount back over a newer key. */
    private val turn = Any()

    private fun manager(context: Context) = AppWidgetManager.getInstance(context)

    private fun ids(context: Context, kind: PadKind): List<Int> = kind.receivers.flatMap { manager(context)?.getAppWidgetIds(ComponentName(context, it))?.toList().orEmpty() }.filter { kind != PadKind.FLIPPED || Flipped.isOpen(context, it) }

    /** Draws the widgets named in [only], or all of them. Costs nothing when there are none on the home screen. A tap says which [shape] it was on, and [status] is said in place of the hint. */
    suspend fun draw(context: Context, only: Set<Int>? = null, shape: PadShape? = null, status: Int? = null) {
        val placed = PadKind.entries.flatMap { kind -> ids(context, kind).filter { only == null || it in only }.map { kind to it } }
        if (placed.isEmpty()) return
        val snapshot = (context.applicationContext as LeftoverApp).repository.currentSnapshot()
        val spends = PadModel.from(snapshot)
        val incomes by lazy { PadModel.from(snapshot, income = true) }
        fun model(id: Int) = if (Flipped.income(context, id)) incomes else spends
        // Gone from the app since, or edited there: no longer this widget's to undo.
        val saved = LastLogged.fresh(context)?.takeIf { last -> snapshot.transactions.any { it.id == last.id && it.occurredAt == last.at && it.amount == last.amount } }
        val pictures = placed.flatMap { (_, id) -> model(id).picks }.distinct().associateWith { picture(context, it) }
        placed.forEach { (kind, id) ->
            val width = widthOf(context, id)
            synchronized(turn) {
                // Closed while this was being worked out.
                if (kind == PadKind.FLIPPED && !Flipped.isOpen(context, id)) return@synchronized
                // Undone while this was being worked out: don't offer it again.
                val still = saved?.takeIf { LastLogged.fresh(context)?.id == it.id }
                fun one(shape: PadShape) = views(context, kind, id, model(id), width, still, shape = shape, status = status) { pictures.getValue(it) }
                val all = shape == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                if (all) ShownShapes.forget(context, id)
                // Some home screens draw a widget taller than they say: 289 dp for 228 on a Motorola. Given every layout, they pick by what they draw.
                if (all) return@synchronized manager(context).updateAppWidget(id, RemoteViews(kind.fits.associate { SizeF(it.wide.toFloat(), it.tall.toFloat()) to one(it.shape) }))
                val fits = shape ?: kind.shape(heightOf(context, id, kind), width)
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
        shape: PadShape = kind.shape(heightDp, widthDp), status: Int? = null, pictureOf: (CategoryPick) -> Bitmap = { picture(context, it) },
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
        if (shape.mini) {
            views.setWords(context, R.id.next, context.getString(R.string.widget_next), 14, 700, 52)
            views.setOnClickPendingIntent(R.id.next, tap(context, "next", id, "shape" to shape.name))
        }
        val tiles = PadModel.tilesIn(widthDp)
        val tile = if (shape == PadShape.MINI) R.layout.widget_tile_small else R.layout.widget_tile
        shape.tileRows.forEachIndexed { row, tilesRow ->
            views.removeAllViews(tilesRow)
            val picks = model.picks.drop(row * tiles).take(tiles)
            picks.forEach { pick ->
                val name = pick.place.ifEmpty { pick.category.name }
                views.addView(tilesRow, RemoteViews(context.packageName, tile).apply {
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
        val face = Face(id, shape, widthDp)
        if (typed.isEmpty() && saved != null && status == null) { showAmount(context, views, face, ""); showSaved(context, views, face, saved, model.hidden) } else showAmount(context, views, face, typed, status)
        return views
    }

    /** A key. Only the amount is redrawn, so it answers at once. False when the whole widget has to be drawn first, on the first key of an amount. */
    fun press(context: Context, id: Int, shape: PadShape, key: String): Boolean = synchronized(turn) {
        val typed = TypedAmounts.press(context, id, key)
        change(context, id) { face, views -> showAmount(context, views, face, typed) }
    }

    /** From the amount to the places, on a widget that shows one at a time. False as for [press]. */
    fun next(context: Context, id: Int) = change(context, id) { _, views ->
        if (TypedAmounts.get(context, id).isNotEmpty()) {
            views.setViewVisibility(R.id.steps, View.GONE)
            views.setViewVisibility(R.id.tiles, View.VISIBLE)
            views.setViewVisibility(R.id.next, View.GONE)
            views.setWords(context, R.id.status, context.getString(R.string.widget_mini_where), 12, 500, 130)
        }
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
        change(context, id) { face, views -> if (TypedAmounts.get(context, id).isEmpty()) { showAmount(context, views, face, ""); showSaved(context, views, face, logged.first, logged.second) } }
        // Undo lasts ten minutes; then the widget goes back to its hint. Not exact, and never wakes the phone.
        context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, now + LastLogged.FRESH_MILLIS + 1_000, tap(context, "redraw", 0))
        Widgets.refreshAll(context)
    }

    /** Takes back the last thing saved on a widget. A bill marked paid is due again. */
    suspend fun undo(context: Context) {
        val app = context.applicationContext as LeftoverApp
        LastLogged.fresh(context)?.let { last ->
            app.repository.deleteTransaction(last.id)
            app.repository.currentSnapshot().bills.firstOrNull { it.id == last.bill }?.let { app.repository.saveBill(it.copy(paidThroughEpochDay = last.paidBefore)) }
        }
        LastLogged.clear(context)
        Widgets.refreshAll(context)
    }

    /** A widget and how it's laid out now. */
    private data class Face(val id: Int, val shape: PadShape, val wide: Int)

    /** Redraws a part. Does nothing, and says so, when the widget holds every layout. */
    private fun change(context: Context, id: Int, edit: (Face, RemoteViews) -> Unit): Boolean = synchronized(turn) {
        val shape = ShownShapes.get(context, id) ?: return@synchronized false
        manager(context).partiallyUpdateAppWidget(id, RemoteViews(context.packageName, shape.layout).also { edit(Face(id, shape, widthOf(context, id)), it) })
        true
    }

    private fun showAmount(context: Context, views: RemoteViews, face: Face, typed: String, status: Int? = null) {
        val flipped = Flipped.isOpen(context, face.id)
        val income = flipped && Flipped.income(context, face.id)
        views.setViewVisibility(R.id.typing, View.VISIBLE)
        views.setViewVisibility(R.id.saved, View.GONE)
        val amount = "₹" + KeypadInput.display(typed)
        views.setImageViewBitmap(R.id.amount, WidgetPictures.number(context, amount))
        views.setInt(R.id.amount, "setImageAlpha", if (typed.isEmpty()) 90 else 255)
        views.setContentDescription(R.id.amount, if (typed.isEmpty()) context.getString(R.string.widget_no_amount) else amount)
        val hint = if (income && !face.shape.mini) R.string.widget_income_hint else face.shape.hint
        val then = if (face.shape.mini) R.string.widget_mini_next else if (income) R.string.widget_income_where else R.string.widget_where
        val words = if (status == R.string.widget_not_saved) status else if (typed.isEmpty()) status ?: hint else then
        views.setWords(context, R.id.status, context.getString(words), 12, 500, if (face.shape.mini) (face.wide - 130).coerceAtLeast(60) else face.wide - 56)
        if (face.shape.mini) {
            views.setViewVisibility(R.id.next, if (typed.isEmpty()) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.steps, View.VISIBLE)
            views.setViewVisibility(R.id.tiles, View.GONE)
        }
        if (flipped) {
            // The same key clears an amount, and closes the pad when there's none.
            views.setImageViewResource(R.id.key_clear, if (typed.isEmpty()) R.drawable.widget_close else R.drawable.widget_delete)
            views.setContentDescription(R.id.key_clear, context.getString(if (typed.isEmpty()) R.string.widget_close else R.string.widget_clear))
        }
    }

    private fun showSaved(context: Context, views: RemoteViews, face: Face, saved: LastLogged.Entry, hidden: Boolean) {
        views.setViewVisibility(R.id.typing, View.GONE)
        views.setViewVisibility(R.id.saved, View.VISIBLE)
        val amount = Money.format(saved.amount, showPaise = true)
        val words = if (hidden) "Saved · ${saved.label}" else "Saved $amount · ${saved.label}"
        // What's left beside Undo and the edges.
        views.setWords(context, R.id.saved_text, words, if (face.shape.mini) 12 else 14, 600, face.wide - if (face.shape.mini) 126 else 118, lines = 2)
    }

    /** Everything a tap means is in its address, so an old tile can never save to a new tile's place. */
    fun intent(context: Context, what: String, id: Int, vararg more: Pair<String, String>): Intent {
        val address = Uri.Builder().scheme("leftover-widget").authority(what).appendQueryParameter("widget", "$id").apply { more.forEach { (k, v) -> appendQueryParameter(k, v) } }.build()
        return Intent(context, PadTapReceiver::class.java).setData(address).addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
    }

    private fun tap(context: Context, what: String, id: Int, vararg more: Pair<String, String>): PendingIntent =
        PendingIntent.getBroadcast(context, 0, intent(context, what, id, *more), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
