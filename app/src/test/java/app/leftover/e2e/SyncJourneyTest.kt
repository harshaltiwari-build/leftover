package app.leftover.e2e

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.TestLeftoverApp
import app.leftover.sync.StandInServer
import app.leftover.sync.SyncState
import app.leftover.ui.Routes
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sync as a person sets it up: an account and its code, a wrong password, stopping, then a new phone that signs in from the welcome page. */
abstract class SyncJourneyBase : JourneyBase() {
    private val server = StandInServer()
    @Before fun point() { TestLeftoverApp.syncServer = server.address }
    @After fun stop() { runBlocking { app.sync.apart { } }; server.close() }

    protected fun settle() { compose.mainClock.advanceTimeBy(1_500); compose.waitForIdle() }
    protected fun shot(name: String) { settle(); System.getenv("LEFTOVER_SYNC_SHOTS")?.let { folder -> File(folder, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        val roots = compose.onAllNodes(isRoot()).fetchSemanticsNodes().size; if (roots > 1) File(folder, "$name-sheet.png").outputStream().use { compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    protected fun type(field: String, text: String) = compose.onAllNodes(hasSetTextAction() and hasContentDescription(field)).onLast().run { performScrollTo(); performTextInput(text) }
    protected fun tap(text: String) { settle(); compose.onAllNodes(hasText(text)).onLast().run { runCatching { performScrollTo() }; performClick() }; settle() }
    protected fun shut(title: String) { compose.onAllNodes(hasContentDescription("Close $title")).onLast().performClick(); settle() }
    protected val state get() = app.sync.view.value.state
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w432dp-h960dp-xhdpi")
class SyncJourneyTest : SyncJourneyBase() {
    @Test fun settingItUpThenANewPhone() {
        seedExpense("Zomato", 700); launchHome(); withViewModel { it.requestRoute(Routes.SETTINGS) }; waitForText("Sync"); shot("settings")
        tap("Sync"); waitForText("Create account and sync"); shot("new")
        type("Email", "asha@example.test"); type("Password", "short"); shot("short"); type("Password", " but now it is long"); shot("ready"); tap("Create account and sync")
        waitForText("Save your recovery code"); assertEquals(SyncState.SYNCED, state); shot("code"); tap("Copy the code"); waitForText("Copied"); tap("I've saved it")
        waitForText("Your devices"); waitForText("Synced", substring = true); shot("synced")
        tap("Change password"); waitForText("Save new password"); shot("password"); type("Password now", "not my password"); type("New password", "four other plain words"); tap("Save new password")
        waitForText("That's not your password."); shut("Change password")
        tap("I forgot my password"); waitForText("Set it and start again"); shot("forgot"); shut("Set a new password")
        tap("Stop syncing this phone"); waitForText("Stop syncing"); shot("stop"); tap("Stop syncing"); until { state == SyncState.OFF }
        close(); runBlocking { app.sync.apart { app.repository.deleteEverything() } }

        launchApp(); waitForText("I already have an account"); settle(); shot("welcome"); navigate { compose.onNodeWithText("I already have an account").performClick() }
        waitForText("Sign in and sync"); type("Email", "asha@example.test"); type("Password", "wrong words"); tap("Sign in and sync"); waitForText("That email and password don't match."); shot("wrong")
        compose.onAllNodes(hasSetTextAction() and hasContentDescription("Password")).onFirst().performTextReplacement("short but now it is long"); tap("Sign in and sync")
        compose.waitUntil(20_000) { settle(); compose.onAllNodes(hasContentDescription("Your profile")).fetchSemanticsNodes().isNotEmpty() }; shot("home")
        assertTrue(runBlocking { app.settings.settings.first().onboarded }); assertEquals(listOf("Zomato"), runBlocking { app.repository.snapshot.first().transactions.map { it.merchant } })
    }
}

/** A phone and an account that both have entries: nothing is mixed or replaced until the person says so. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w432dp-h960dp-xhdpi")
class SyncChoiceJourneyTest : SyncJourneyBase() {
    @Test fun choosingWhatToKeep() {
        seedExpense("Zomato", 700); runBlocking { app.sync.create("asha@example.test", "four plain test words"); app.sync.signOut(); app.repository.deleteEverything(); app.sync.apart { } }
        freshUser(); seedExpense("Uber", 120); runBlocking { app.sync.signIn("asha@example.test", "four plain test words") }; assertEquals(SyncState.CHOOSE, state)
        launchHome(); withViewModel { it.requestRoute(Routes.SYNC) }; waitForText("Both have entries"); shot("choose"); tap("Use the synced copy here"); waitForText("Yes, replace this phone's entries"); shot("sure"); tap("Yes, replace this phone's entries")
        until { state == SyncState.SYNCED }; assertEquals(listOf("Zomato"), runBlocking { app.repository.snapshot.first().transactions.map { it.merchant } })
    }
}
