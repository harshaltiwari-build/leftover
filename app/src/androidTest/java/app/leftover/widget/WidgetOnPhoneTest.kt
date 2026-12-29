package app.leftover.widget

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.leftover.LeftoverApp
import app.leftover.R
import app.leftover.data.OnboardingAnswers
import app.leftover.data.db.TxSource
import app.leftover.domain.rupees
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The number pad and "Tap and save" through the phone's own widget service, as a home screen shows them: real key presses,
 * real redraws of just the amount, a real save and Undo. Works with the screen locked. Pictures land in files/shots.
 */
@RunWith(AndroidJUnit4::class)
class WidgetOnPhoneTest {
    private val tools = InstrumentationRegistry.getInstrumentation()
    private val app = tools.targetContext.applicationContext as LeftoverApp
    private lateinit var host: AppWidgetHost

    @Before fun setUp() {
        runBlocking {
            app.repository.deleteEverything()
            app.repository.completeOnboarding(OnboardingAnswers(null, null, "Salary", rupees(48_000), 5, rupees(22_000), emptyList()))
        }
        LastLogged.clear(app)
        tools.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.BIND_APPWIDGET)
        tools.runOnMainSync { host = AppWidgetHost(app, 4417).apply { startListening() } }
    }

    @After fun tearDown() {
        tools.runOnMainSync { host.stopListening(); host.deleteHost() }
        tools.uiAutomation.dropShellPermissionIdentity()
    }

    private fun place(receiver: Class<*>, wide: Int, tall: Int): AppWidgetHostView {
        val manager = AppWidgetManager.getInstance(app)
        val id = host.allocateAppWidgetId()
        assertTrue("The phone didn't let the test place the widget", manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, receiver)))
        lateinit var view: AppWidgetHostView
        tools.runOnMainSync {
            view = host.createView(app, id, manager.getAppWidgetInfo(id))
            view.setPadding(0, 0, 0, 0)
            val dp = app.resources.displayMetrics.density
            val w = (wide * dp).toInt(); val h = (tall * dp).toInt()
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
        }
        return view
    }

    private fun shot(view: View, name: String) = tools.runOnMainSync {
        view.measure(View.MeasureSpec.makeMeasureSpec(view.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(view.height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, view.width, view.height)
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(app.filesDir, "shots").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun <T> onMain(read: () -> T): T { var out: Result<T>? = null; tools.runOnMainSync { out = runCatching(read) }; return out!!.getOrThrow() }
    private fun until(what: String, done: () -> Boolean): Long {
        val start = SystemClock.uptimeMillis()
        while (!onMain(done)) { assertTrue("Never happened: $what", SystemClock.uptimeMillis() - start < 10_000); SystemClock.sleep(4) }
        return SystemClock.uptimeMillis() - start
    }

    private fun View.amount() = findViewById<View>(R.id.amount)?.contentDescription?.toString()
    private fun View.savedShows() = findViewById<View>(R.id.saved)?.visibility == View.VISIBLE
    private fun View.tiles() = findViewById<ViewGroup>(R.id.tiles)
    private fun entries() = runBlocking { app.repository.currentSnapshot().transactions.filter { it.source == TxSource.WIDGET } }

    private fun saveAndUndo(view: View, name: String, presses: List<Pair<Int, String>>, amount: Long) {
        until("the tiles") { (view.tiles()?.childCount ?: 0) >= 4 }
        val waits = presses.map { (key, shown) ->
            onMain { view.findViewById<View>(key).performClick() }
            until("$shown on the widget") { view.amount() == shown }
        }
        Log.i("WidgetOnPhone", "$name: key answered in $waits ms")
        shot(view, "${name}_typed")
        val place = onMain { view.tiles().getChildAt(0).contentDescription.removePrefix("Save to ").toString() }
        // Twice, as an impatient thumb would.
        onMain { view.tiles().getChildAt(0).apply { performClick(); performClick() } }
        Log.i("WidgetOnPhone", "$name: saved in ${until("the saved strip") { view.savedShows() }} ms")
        SystemClock.sleep(1_200)
        assertEquals(listOf(amount), entries().map { it.amount })
        assertTrue(onMain { view.savedShows() })
        assertTrue(place in onMain { view.findViewById<View>(R.id.saved_text).contentDescription.toString() })
        shot(view, "${name}_saved")
        onMain { view.findViewById<View>(R.id.undo).performClick() }
        until("Undo") { !view.savedShows() }
        assertTrue(entries().isEmpty())
    }

    @Test fun theNumberPadSavesAndUndoes() = saveAndUndo(
        place(PadWidgetReceiver::class.java, 300, 380), "pad",
        listOf(R.id.key_2 to "₹2", R.id.key_4 to "₹24", R.id.key_0 to "₹240", R.id.key_7 to "₹2,407", R.id.key_del to "₹240"), rupees(240),
    )

    @Test fun tapAndSaveAddsUpSavesAndUndoes() = saveAndUndo(
        place(TapWidgetReceiver::class.java, 300, 200), "tap", listOf(R.id.add_100 to "₹100", R.id.add_50 to "₹150", R.id.add_10 to "₹160"), rupees(160),
    )

    @Test fun theOtherWidgetsDraw() {
        val bar = place(BarWidgetReceiver::class.java, 300, 56)
        until("the bar") { bar.findViewById<View>(R.id.bar_voice)?.hasOnClickListeners() == true }
        shot(bar, "bar")
        listOf(LeftoverWidgetReceiver::class.java to "left", QuickLogWidgetReceiver::class.java to "quick").forEach { (receiver, name) ->
            val view = place(receiver, 300, 200)
            until("$name to draw") { view.text().isNotEmpty() }
            shot(view, name)
        }
    }

    private fun View.text(): String = when (this) {
        is ViewGroup -> (0 until childCount).joinToString("") { getChildAt(it).text() }
        else -> contentDescription?.toString().orEmpty()
    }
}
