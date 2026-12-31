package app.leftover.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import app.leftover.domain.Buddy

/**
 * A page's one place for a character. The one beside the title always has it; without one, the first to turn up further down does,
 * and nobody else comes. Your own picture doesn't take the place, but if it's a character the same one never turns up again beside it.
 */
@Stable
class Seat {
    private var holder by mutableStateOf<Any?>(null)
    private var pictured by mutableStateOf<Buddy?>(null)

    /** Whether the one here sits beside the title. */
    var titled by mutableStateOf(false)
        private set
    val free: Boolean get() = holder == null

    /** A picture of several has the page to itself: nobody looks over the sheet either. */
    private var crowded by mutableStateOf(false)
    fun several(here: Boolean) { crowded = here; if (here) holder = this else if (holder === this && !titled) holder = null }
    fun title() { titled = true; if (holder !== this) holder = this }
    fun picture(buddy: Buddy) { if (pictured != buddy) pictured = buddy }
    fun suits(buddy: Buddy): Boolean = pictured != buddy
    fun take(who: Any): Boolean { if (holder == null) holder = who; return holder === who }
    fun leave(who: Any) { if (holder === who) holder = null }

    /** Whether somebody may look over the sheet's edge. The one beside the title may: it leaves its place to do it. */
    fun lets(buddy: Buddy): Boolean = !crowded && (free || titled) && suits(buddy)
}

/** The page's [Seat], or null outside a page, where nothing is kept count of. */
val LocalSeat = staticCompositionLocalOf<Seat?> { null }

/** True when [buddy] may stand here: nobody else is on the page, or there's no page to speak of. */
@Composable
fun seated(buddy: Buddy): Boolean {
    val seat = LocalSeat.current ?: return true
    val me = remember { Any() }
    DisposableEffect(seat) { onDispose { seat.leave(me) } }
    return seat.suits(buddy) && seat.take(me)
}
