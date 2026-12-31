package app.leftover.ui.components

import app.leftover.domain.Mood
import app.leftover.ui.theme.LeftoverIcons
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import app.leftover.ui.theme.rememberReduceMotion
import app.leftover.domain.Scene
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.LeftoverColors
import app.leftover.ui.theme.OnTop
import app.leftover.ui.theme.Type
import app.leftover.ui.theme.refreshes
import app.leftover.ui.theme.reveal

/** How round the sheet's top corners are on a main page. */
private val CORNER = 28.dp

private val SETTLE = spring<Float>(dampingRatio = 0.9f, stiffness = 260f)

/** Whether a page with an ink top is showing, so the phone's clock and icons turn light over it. */
object InkTops {
    var showing by mutableIntStateOf(0)
        private set

    @Composable
    fun Here() = DisposableEffect(Unit) { showing++; onDispose { showing-- } }
}

/**
 * A main page: its big number on ink that reaches the top edge, and everything else on a pale sheet with round corners
 * below it. Scrolling carries the sheet up over the [head], while the parts marked with [travels] shrink into [pinned], the small
 * copy that stays at the top. When [refresh] changes, the sheet's content dims and comes back. A page with an [end] folds its head
 * however little is on it, and the room that leaves underneath holds a character and those words; any other page stops where it ends.
 * A page opened from another one keeps its way back ([onBack]) in the small copy.
 */
@Composable
fun InkPage(
    pinned: @Composable ColumnScope.(LeftoverColors) -> Unit, head: @Composable ColumnScope.(LeftoverColors) -> Unit, scroll: ScrollState = rememberScrollState(),
    sheet: Modifier = Modifier, spacing: Dp = 24.dp, bottom: Dp = 140.dp, footer: (@Composable () -> Unit)? = null, peek: Boolean = false, end: String? = null, refresh: Any? = Unit, onBack: (() -> Unit)? = null, scene: Scene? = null, content: @Composable ColumnScope.() -> Unit,
) {
    InkTops.Here()
    val pull = rememberPeek()
    var headHeight by remember { mutableIntStateOf(0) }
    var pinHeight by remember { mutableIntStateOf(0) }
    var room by remember { mutableIntStateOf(0) }
    val big = remember { InkPlaces() }
    val small = remember { InkPlaces() }
    // A page too short to fold its head all the way just scrolls, or it would stop with the head half gone.
    val done = { (headHeight - pinHeight).coerceAtLeast(1).let { way -> if (headHeight == 0 || scroll.maxValue < way) 0f else scroll.value / way.toFloat() } }
    val distance = { (headHeight - pinHeight).coerceAtLeast(1) * done() }
    // Fills the screen and no more, so a short page has nothing empty to scroll to. If it gets shorter while it's scrolled, it stays where it is.
    val held by remember { derivedStateOf { scroll.value.coerceAtMost((headHeight - pinHeight).coerceAtLeast(0)) } }
    SettleHead(scroll) { (headHeight - pinHeight).takeIf { it in 1..scroll.maxValue } }
    val c = Leftover.colors
    val seat = remember { Seat() }
    CompositionLocalProvider(LocalSeat provides seat, LocalPeek provides pull.takeIf { peek }) {
    Column(Modifier.fillMaxSize().background(c.ground)) {
    Box(Modifier.weight(1f).onSizeChanged { room = it.height }.then(if (peek) Modifier.nestedScroll(pull) else Modifier)) {
        InkGround()
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(scroll)) {
            InkHead(done, distance, big, small, { headHeight = it }, head)
            if (peek) PeekRoom(pull, scene)
            val bar = with(LocalDensity.current) { bottom.roundToPx() } + if (footer == null) WindowInsets.navigationBars.getBottom(LocalDensity.current) else 0
            Layout(
                {
                    Column(
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = bottom).then(if (footer == null) Modifier.navigationBarsPadding() else Modifier).refreshes(refresh),
                        verticalArrangement = Arrangement.spacedBy(spacing), content = content,
                    )
                    if (end != null) PageEnd(end, scene, done)
                },
                // The sheet runs on past its content, so a short page is pale to the bottom.
                sheet.fillMaxWidth().drawBehind { drawRoundRect(c.ground, size = Size(size.width, size.height + 3000.dp.toPx()), cornerRadius = CornerRadius(CORNER.toPx())) },
            ) { parts, limits ->
                val whole = parts[0].measure(limits.copy(minHeight = 0))
                val high = maxOf(whole.height, if (end != null) room - pinHeight else room - headHeight + held)
                val spare = high - whole.height
                val note = parts.getOrNull(1)?.measure(limits.copy(minHeight = 0))?.takeIf { it.height <= spare }
                layout(whole.width, high) { whole.place(0, 0); note?.place(0, whole.height - bar + (spare - note.height) / 2) }
            }
        }
        InkPin(done, big, small, { pinHeight = it }, pinned, onBack)
    }
    if (footer != null) Box(Modifier.navigationBarsPadding()) { footer() }
    }
    }
}

/** An [InkPage] whose sheet is a long list. Items lay themselves out edge to edge, so each adds its own side padding. */
@Composable
fun InkListPage(
    pinned: @Composable ColumnScope.(LeftoverColors) -> Unit, head: @Composable ColumnScope.(LeftoverColors) -> Unit, state: LazyListState = rememberLazyListState(), end: String? = null, scene: Scene? = null, content: LazyListScope.() -> Unit,
) {
    InkTops.Here()
    val pull = rememberPeek()
    var headHeight by remember { mutableIntStateOf(0) }
    var pinHeight by remember { mutableIntStateOf(0) }
    val done = {
        when {
            state.firstVisibleItemIndex > 0 -> 2f
            headHeight == 0 -> 0f
            else -> state.firstVisibleItemScrollOffset / (headHeight - pinHeight).coerceAtLeast(1).toFloat()
        }
    }
    val distance = { (headHeight - pinHeight).coerceAtLeast(1) * done() }
    val big = remember { InkPlaces() }
    val small = remember { InkPlaces() }
    val c = Leftover.colors
    // Room after a short list, so its sheet can still slide all the way up.
    var spare by remember { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        snapshotFlow {
            val seen = state.layoutInfo.visibleItemsInfo
            val last = seen.lastOrNull()?.takeIf { it.key == "ink-end" }
            val top = seen.firstOrNull { it.key == "ink-sheet" }
            if (last == null) null else if (top == null) 0 else (state.layoutInfo.viewportSize.height - state.layoutInfo.afterContentPadding - pinHeight - (last.offset - top.offset)).coerceAtLeast(0)
        }.collect { if (it != null) spare = it }
    }
    SettleHead(state) { (headHeight - pinHeight).takeIf { it > 0 && state.firstVisibleItemIndex == 0 } }
    // Once the sheet's own top has scrolled away there's nothing but sheet behind the list.
    val allSheet by remember { derivedStateOf { state.firstVisibleItemIndex > 1 } }
    val seat = remember { Seat() }
    CompositionLocalProvider(LocalSeat provides seat, LocalPeek provides pull) {
    Box(Modifier.fillMaxSize().nestedScroll(pull)) {
        if (allSheet) Box(Modifier.fillMaxSize().background(c.ground)) else InkGround()
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(bottom = 140.dp)) {
            item(key = "ink-head") { Column { InkHead(done, distance, big, small, { headHeight = it }, head); PeekRoom(pull, scene) } }
            item(key = "ink-sheet") {
                Spacer(Modifier.fillMaxWidth().height(18.dp).drawBehind { drawRoundRect(c.ground, size = Size(size.width, size.height + 3000.dp.toPx()), cornerRadius = CornerRadius(CORNER.toPx())) })
            }
            content()
            item(key = "ink-end") {
                Layout({ if (end != null) PageEnd(end, scene, done) }, Modifier.fillMaxWidth()) { parts, limits ->
                    val note = parts.firstOrNull()?.measure(limits.copy(minHeight = 0))?.takeIf { it.height <= spare }
                    // Words on their own sit nearer the bar, like the foot of a page.
                    layout(limits.maxWidth, spare) { note?.place(0, (spare - note.height) * 3 / 5) }
                }
            }
        }
        InkPin(done, big, small, { pinHeight = it }, pinned)
    }
    }
}

/** What's left under a short page once its head has folded: a word to say that's all there is, with someone asleep over it if the page has nobody yet. It fades in as the head goes. */
@Composable
private fun PageEnd(text: String, scene: Scene?, done: () -> Float) = Column(Modifier.fillMaxWidth().graphicsLayer { alpha = ((done() - 0.3f) / 0.7f).coerceIn(0f, 1f) }.padding(horizontal = 24.dp, vertical = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
    LocalCasting.current.let { casting -> LocalBuddy.current.let { if (scene == null) it.keeping else it.at(scene, casting) } }?.takeIf { LocalSeat.current.let { seat -> seat == null || seat.free && seat.suits(it) } }?.let { BuddyView(it, 82.dp, mood = Mood.ASLEEP) }
    Text(text, style = Type.caption, color = Leftover.colors.muted, textAlign = TextAlign.Center)
}

/** Let go with the head half folded and it finishes on its own, whichever way is nearer. [way] is how far a full fold is, or null when there's nothing to finish. */
@Composable
private fun SettleHead(scroll: ScrollableState, way: () -> Int?) {
    val still = rememberReduceMotion()
    val far by rememberUpdatedState(way)
    LaunchedEffect(scroll, still) {
        if (still) return@LaunchedEffect
        var moved = false
        snapshotFlow { scroll.isScrollInProgress }.collectLatest { moving ->
            if (moving) { moved = true; return@collectLatest }
            if (!moved) return@collectLatest
            val whole = far() ?: return@collectLatest
            val at = when (scroll) { is ScrollState -> scroll.value; is LazyListState -> scroll.firstVisibleItemScrollOffset; else -> return@collectLatest }
            if (at <= 0 || at >= whole) return@collectLatest
            // On its own, so touching the page again only stops this one.
            launch { scroll.animateScrollBy((if (at * 5 > whole * 2) whole - at else -at).toFloat(), SETTLE) }
        }
    }
}

/** The title on a main page's ink, where there's no number to show instead. */
@Composable
fun InkTitle(text: String, travels: Boolean = true) = Text(text, style = Type.h1, color = Leftover.colors.ink, modifier = if (travels) Modifier.travels(Travels.LABEL) else Modifier)

/** One part of a sheet: straight on the page, with no card round it. */
@Composable
fun Section(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.reveal().fillMaxWidth(), content = content)

@Composable
fun InkGround() = OnTop { Box(Modifier.fillMaxSize().background(Leftover.colors.ground)) }

@Composable
private fun InkHead(done: () -> Float, distance: () -> Float, big: InkPlaces, small: InkPlaces, onHeight: (Int) -> Unit, head: @Composable ColumnScope.(LeftoverColors) -> Unit) = OnTop {
    val c = Leftover.colors
    Column(
        Modifier.fillMaxWidth().onSizeChanged { onHeight(it.height) }.leaves(done, distance, big, small).travelRoot(big)
            .statusBarsPadding().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 20.dp),
    ) { CompositionLocalProvider(LocalInkPlaces provides big) { head(c) } }
}

/** The small copy at the top. It's for the eye only, so a screen reader doesn't hear the number twice. */
@Composable
private fun InkPin(done: () -> Float, big: InkPlaces, small: InkPlaces, onHeight: (Int) -> Unit, pinned: @Composable ColumnScope.(LeftoverColors) -> Unit, onBack: (() -> Unit)? = null) = OnTop {
    val c = Leftover.colors
    // Until the copy shows, the arrow in the page's own head is the one to touch.
    val folded by remember { derivedStateOf { done() >= 1f } }
    val clock = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    Row(
        Modifier.fillMaxWidth().onSizeChanged { onHeight(it.height) }
            .drawBehind {
                // Nothing on the page slides under the phone's clock.
                if (done() < 1f) { drawRect(c.ground, size = Size(size.width, clock)); return@drawBehind }
                // Ink behind the copy, and in the corners just under it, so the sheet keeps its round top while it scrolls.
                val round = CORNER.toPx()
                drawRect(c.ground)
                val under = Rect(Offset(0f, size.height - 0.5f), Size(size.width, round))
                val corner = CornerRadius(round)
                drawPath(Path.combine(PathOperation.Difference, Path().apply { addRect(under) }, Path().apply { addRoundRect(RoundRect(Rect(under.topLeft, Size(size.width, round * 3)), corner, corner)) }), c.ground)
            }
            .graphicsLayer {
                // Where something travels here, it takes over at the end of the way. A copy with nothing to travel fades in.
                val travelling = small.at.keys.any { it in big.at }
                alpha = if (travelling) (if (done() >= 1f) 1f else 0f) else ((done() - HEAD_GONE) / (1f - HEAD_GONE)).coerceIn(0f, 1f)
            }
            .travelRoot(small).statusBarsPadding().padding(end = 20.dp).clearAndSetSemantics {}.height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The whole left end of the bar takes the tap, not just the arrow.
        if (onBack != null) Box(
            Modifier.fillMaxHeight().width(56.dp).then(if (folded) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onBack) else Modifier).padding(start = 20.dp, top = 6.dp, bottom = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) { Icon(LeftoverIcons.Back, null, tint = c.ink, modifier = Modifier.size(22.dp)) }
        Column(Modifier.weight(1f).padding(start = if (onBack == null) 20.dp else 0.dp, top = 6.dp, bottom = 10.dp)) { CompositionLocalProvider(LocalInkPlaces provides small) { pinned(c) } }
    }
}
