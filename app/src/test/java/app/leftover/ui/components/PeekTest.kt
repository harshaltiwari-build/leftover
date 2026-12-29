package app.leftover.ui.components

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import app.leftover.ui.theme.Buzz
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pulling a page past its top: one click when the character sees you, one tick when you let go, and it stays a moment. */
@OptIn(ExperimentalCoroutinesApi::class)
class PeekTest {
    private val felt = mutableListOf<Buzz>()
    private val clock = BroadcastFrameClock()

    private fun TestScope.peek() = Peek(100f, CoroutineScope(UnconfinedTestDispatcher(testScheduler) + clock), felt::add)
    private fun Peek.pull(by: Float) = onPostScroll(Offset.Zero, Offset(0f, by), NestedScrollSource.UserInput)
    private fun TestScope.frames(ms: Int) = repeat(ms / 16) { advanceTimeBy(16); clock.sendFrame(testScheduler.currentTime * 1_000_000) }

    @Test fun clicksOnceThenTicksOnRelease() = runTest {
        val peek = peek()
        repeat(12) { peek.pull(30f) }
        assertTrue(peek.awake)
        assertEquals(listOf(Buzz.CLICK), felt)
        peek.onPreFling(Velocity.Zero)
        assertEquals(listOf(Buzz.CLICK, Buzz.TICK), felt)
        frames(400)
        assertTrue("left too soon: ${peek.pulled}", peek.awake)
        frames(2_500)
        assertEquals(0f, peek.pulled, 0.5f)
        assertEquals(2, felt.size)
    }

    @Test fun aSmallPullIsSilent() = runTest {
        val peek = peek()
        peek.pull(20f)
        peek.onPreFling(Velocity.Zero)
        frames(1_500)
        assertEquals(0f, peek.pulled, 0.5f)
        assertTrue(felt.isEmpty())
    }

    @Test fun touchingThePageAgainTakesOver() = runTest {
        val peek = peek()
        repeat(12) { peek.pull(30f) }
        peek.onPreFling(Velocity.Zero)
        frames(100)
        peek.onPreScroll(Offset(0f, -500f), NestedScrollSource.UserInput)
        frames(1_000)
        assertEquals(0f, peek.pulled, 0f)
    }
}
