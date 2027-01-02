package app.leftover

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import app.leftover.domain.CaptureLink
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.leftover.data.ThemeMode
import app.leftover.ui.AppNav
import app.leftover.ui.AppViewModel
import app.leftover.ui.DeepLinks
import app.leftover.ui.lock.LockScreen
import app.leftover.ui.theme.LeftoverTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import android.view.WindowManager

class MainActivity : FragmentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    private fun handleLink(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val image = (if (android.os.Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java) else intent.getParcelableExtra(Intent.EXTRA_STREAM))
                ?.takeIf { intent.type?.startsWith("image/") == true }
            viewModel.captureShared(image, intent.getStringExtra(Intent.EXTRA_TEXT))
            return
        }
        val link = intent?.data ?: return
        if (link.scheme == DeepLinks.SCHEME && link.host == "capture") {
            val entry = CaptureLink.parse(link.getQueryParameter("amount"), link.getQueryParameter("merchant"), link.getQueryParameter("note"), link.getQueryParameter("kind"))
            viewModel.captureFromLink(entry) { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                if (entry != null && message.startsWith("Added")) viewModel.requestRoute(app.leftover.ui.Routes.REVIEW)
            }
            return
        }
        viewModel.requestRoute(DeepLinks.toRoute(link.scheme, link.host, link.getQueryParameter("kind")))
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.onLeftApp()
    }

    /** Blanks the recent-apps preview. Android 13+ has a switch for exactly this; older versions need the secure flag. */
    private fun hideFromRecents(hide: Boolean) {
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!hide)
        else if (hide) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onBackInApp()
        viewModel.onShown(this)
        // An exported CSV only needs to exist while the share sheet is open.
        java.io.File(cacheDir, "leftover-export.csv").delete()
        java.io.File(cacheDir, "leftover-export.xlsx").delete()
        java.io.File(cacheDir, "leftover-report.pdf").delete()
        java.io.File(cacheDir, "leftover-recap.png").delete()
        viewModel.materialiseRecurring()
        viewModel.sweepReceipts()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { viewModel.snapshot.value == null }
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleLink(intent)
        enableEdgeToEdge()
        setContent {
            val snapshot by viewModel.snapshot.collectAsState()
            val locked by viewModel.locked.collectAsState()
            val keepOutOfRecents = snapshot?.settings?.let { it.hideInSwitcher || it.appLock } == true
            LaunchedEffect(keepOutOfRecents) { hideFromRecents(keepOutOfRecents) }
            LeftoverTheme(snapshot?.settings?.themeMode ?: ThemeMode.SYSTEM, snapshot?.settings?.pureBlack == true, snapshot?.settings?.accent ?: app.leftover.data.Accent.LIME) {
                // The clock and icons follow the app's own light or dark choice, not only the phone's, and turn light over an ink top.
                val dark = app.leftover.ui.theme.Leftover.colors.isDark
                val light = dark || (app.leftover.ui.components.InkTops.showing > 0 && !locked)
                LaunchedEffect(dark, light) {
                    val clear = android.graphics.Color.TRANSPARENT
                    val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                    enableEdgeToEdge(statusBarStyle = if (light) SystemBarStyle.dark(clear) else style, navigationBarStyle = style)
                }
                val company = snapshot?.settings?.company ?: app.leftover.domain.BuddyChoice()
                val ledger = snapshot?.ledger
                // Read again as the hour turns, so a page left open still nods off at night.
                val hour by produceState(java.time.LocalTime.now().hour) {
                    while (true) { val now = java.time.LocalTime.now(); value = now.hour; kotlinx.coroutines.delay((60L - now.minute) * 60_000L) }
                }
                // Worked out away from the screen's own thread: it reads every entry.
                val casting by produceState(app.leftover.domain.Casting.Usual, ledger, hour, company.buddy) {
                    if (ledger != null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { app.leftover.domain.Casting.of(ledger, hour, company.buddy) }
                }
                androidx.compose.runtime.LaunchedEffect(Unit) { app.leftover.ui.components.BuddyShapes.warm() }
                androidx.compose.runtime.CompositionLocalProvider(app.leftover.ui.components.LocalBuddy provides company, app.leftover.ui.components.LocalCasting provides casting) {
                Box(Modifier.fillMaxSize()) {
                    // While locked, nothing under the lock screen is drawn for screen readers either.
                    Box(Modifier.fillMaxSize().then(if (locked) Modifier.clearAndSetSemantics {} else Modifier)) { AppNav(viewModel) }
                    if (locked) LockScreen(hasPin = snapshot?.settings?.hasPin == true, onTryPin = { pin, done -> viewModel.tryPin(pin, done) }, onUnlocked = viewModel::unlock)
                }
                }
            }
        }
    }
}
