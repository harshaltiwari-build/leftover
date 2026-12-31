package app.leftover.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.navigation.FloatingWindow
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavOptions
import androidx.navigation.Navigator
import androidx.navigation.compose.LocalOwnersProvider
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Motion
import app.leftover.ui.theme.Radius
import kotlinx.coroutines.launch

private const val DOWN_MS = 260

/**
 * Pages that open as a sheet over the one you were on, which stays where it is underneath. They're ordinary routes:
 * opened with navigate, closed with popBackStack, and kept in the back stack like the rest.
 */
@Navigator.Name("sheet")
class SheetNavigator : Navigator<SheetNavigator.Destination>() {
    class Destination(navigator: SheetNavigator, val content: @Composable (NavBackStackEntry) -> Unit) : NavDestination(navigator), FloatingWindow

    internal val open get() = state.backStack
    internal val moving get() = state.transitionsInProgress

    override fun createDestination() = Destination(this) {}
    override fun navigate(entries: List<NavBackStackEntry>, navOptions: NavOptions?, navigatorExtras: Extras?) = entries.forEach { state.push(it) }
    override fun popBackStack(popUpTo: NavBackStackEntry, savedState: Boolean) = state.popWithTransition(popUpTo, savedState)
    internal fun settled(entry: NavBackStackEntry) = state.markTransitionComplete(entry)
}

/** Draws the open [SheetNavigator] pages, and the ones still sliding away. */
@Composable
fun SheetHost(navigator: SheetNavigator, onDismiss: () -> Unit) {
    if (!navigator.isAttached) return
    val holder = rememberSaveableStateHolder()
    val open by navigator.open.collectAsState()
    val moving by navigator.moving.collectAsState()
    LaunchedEffect(open, moving) { moving.filter { it in open }.forEach(navigator::settled) }
    (open + moving).distinct().forEachIndexed { i, entry ->
        key(entry.id) {
            RisingSheet(entry in open, onDismiss, onGone = { navigator.settled(entry) }, dim = i == 0) {
                entry.LocalOwnersProvider(holder) { (entry.destination as SheetNavigator.Destination).content(entry) }
            }
        }
    }
}

/**
 * A sheet that rises over a dimmed page and slides away again when [open] turns false. Tap outside, press back or pull
 * it down to close it; pulling also works from inside its own list once that's at the top.
 */
@Composable
fun RisingSheet(open: Boolean, onDismiss: () -> Unit, onGone: () -> Unit = {}, dim: Boolean = true, title: String = "Details", content: @Composable () -> Unit) {
    val c = Leftover.colors
    val up = remember { Animatable(0f) }
    var pulled by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val far = with(density) { 110.dp.toPx() }
    val fast = with(density) { 900.dp.toPx() }
    val close by rememberUpdatedState(onDismiss)
    val gone by rememberUpdatedState(onGone)
    LaunchedEffect(open) {
        if (open) { repeat(2) { withFrameNanos {} }; up.animateTo(1f, tween(Motion.ENTER_MS, easing = Motion.settle)) }
        else { up.animateTo(0f, tween(DOWN_MS)); gone() }
    }
    if (open) BackHandler { close() }
    fun letGo(speed: Float) {
        if (pulled > far || (speed > fast && pulled > 0f)) close()
        else scope.launch { animate(pulled, 0f, animationSpec = tween(240, easing = Motion.settle)) { v, _ -> pulled = v } }
    }
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pulled <= 0f || available.y >= 0f) return Offset.Zero
                val used = maxOf(available.y, -pulled)
                pulled += used
                return Offset(0f, used)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                pulled += available.y
                return Offset(0f, available.y)
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled <= 0f) return Velocity.Zero
                letGo(available.y)
                return available
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().drawBehind { if (dim) drawRect(Color.Black, alpha = 0.55f * up.value) }
                .pointerInput(open) { if (open) detectTapGestures { close() } },
        )
        Column(
            // A strip of the page always shows above, so it's clear where you'll be when this closes.
            Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 72.dp).imePadding()
                .graphicsLayer { translationY = size.height * (1f - up.value) + pulled }
                .fillMaxWidth().sheet().nestedScroll(pull)
                .draggable(rememberDraggableState { pulled = maxOf(0f, pulled + it) }, Orientation.Vertical, onDragStopped = { letGo(it) })
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { paneTitle = title; dismiss { close(); true } },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SheetHandle(Modifier.padding(top = 10.dp, bottom = 6.dp))
            // A sheet is a page of its own.
            val seat = remember { Seat() }
            androidx.compose.runtime.CompositionLocalProvider(LocalSeat provides seat, LocalPeek provides null, content = content)
        }
    }
}

/** The short bar at the top of a sheet. */
@Composable
fun SheetHandle(modifier: Modifier = Modifier) = Box(modifier.size(width = 38.dp, height = 4.dp).background(Leftover.colors.ink.copy(alpha = 0.16f), Radius.pill))

/** A [RisingSheet] for part of a page: there while [open], and until it has slid away again. */
@Composable
fun SheetWhile(open: Boolean, onDismiss: () -> Unit, title: String, content: @Composable () -> Unit) {
    var drawn by remember { mutableStateOf(open) }
    if (open) drawn = true
    if (drawn) RisingSheet(open, onDismiss, onGone = { drawn = false }, title = title, content = content)
}
