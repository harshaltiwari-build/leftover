package app.leftover.ui.components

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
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
 * copy that stays at the top. When [refresh] changes, the sheet's content dims and comes back.
 */
@Composable
fun InkPage(
    pinned: @Composable ColumnScope.(LeftoverColors) -> Unit, head: @Composable ColumnScope.(LeftoverColors) -> Unit, scroll: ScrollState = rememberScrollState(),
    sheet: Modifier = Modifier, spacing: Dp = 24.dp, bottom: Dp = 140.dp, footer: (@Composable () -> Unit)? = null, peek: Boolean = false, refresh: Any? = Unit, content: @Composable ColumnScope.() -> Unit,
) {
    InkTops.Here()
    val pull = rememberPeek()
    var headHeight by remember { mutableIntStateOf(0) }
    var pinHeight by remember { mutableIntStateOf(0) }
    var room by remember { mutableIntStateOf(0) }
    val big = remember { InkPlaces() }
    val small = remember { InkPlaces() }
    val done = { if (headHeight == 0) 0f else scroll.value / (headHeight - pinHeight).coerceAtLeast(1).toFloat() }
    val distance = { (headHeight - pinHeight).coerceAtLeast(1) * done() }
    val c = Leftover.colors
    Column(Modifier.fillMaxSize().background(c.ground)) {
    Box(Modifier.weight(1f).onSizeChanged { room = it.height }.then(if (peek) Modifier.nestedScroll(pull) else Modifier)) {
        InkGround()
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(scroll)) {
            InkHead(done, distance, big, small, { headHeight = it }, head)
            if (peek) PeekRoom(pull)
            Column(
                // The sheet runs on past its content, so a short page is pale to the bottom, and it's tall enough to reach the small copy.
                sheet.fillMaxWidth().heightIn(min = with(LocalDensity.current) { (room - pinHeight).coerceAtLeast(0).toDp() }).drawBehind { drawRoundRect(c.ground, size = Size(size.width, size.height + 3000.dp.toPx()), cornerRadius = CornerRadius(CORNER.toPx())) }
                    .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = bottom).then(if (footer == null) Modifier.navigationBarsPadding() else Modifier).refreshes(refresh),
                verticalArrangement = Arrangement.spacedBy(spacing), content = content,
            )
        }
        InkPin(done, big, small, { pinHeight = it }, pinned)
    }
    if (footer != null) Box(Modifier.navigationBarsPadding()) { footer() }
    }
}

/** An [InkPage] whose sheet is a long list. Items lay themselves out edge to edge, so each adds its own side padding. */
@Composable
fun InkListPage(
    pinned: @Composable ColumnScope.(LeftoverColors) -> Unit, head: @Composable ColumnScope.(LeftoverColors) -> Unit, state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit,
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
    var short by remember { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        snapshotFlow {
            val seen = state.layoutInfo.visibleItemsInfo
            val end = seen.lastOrNull()?.takeIf { it.key == "ink-end" }
            val top = seen.firstOrNull { it.key == "ink-sheet" }
            if (end == null) null else if (top == null) 0 else (state.layoutInfo.viewportSize.height - state.layoutInfo.afterContentPadding - pinHeight - (end.offset - top.offset)).coerceAtLeast(0)
        }.collect { if (it != null) short = it }
    }
    // Once the sheet's own top has scrolled away there's nothing but sheet behind the list.
    val allSheet by remember { derivedStateOf { state.firstVisibleItemIndex > 1 } }
    Box(Modifier.fillMaxSize().nestedScroll(pull)) {
        if (allSheet) Box(Modifier.fillMaxSize().background(c.ground)) else InkGround()
        LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(bottom = 140.dp)) {
            item(key = "ink-head") { Column { InkHead(done, distance, big, small, { headHeight = it }, head); PeekRoom(pull) } }
            item(key = "ink-sheet") {
                Spacer(Modifier.fillMaxWidth().height(18.dp).drawBehind { drawRoundRect(c.ground, size = Size(size.width, size.height + 3000.dp.toPx()), cornerRadius = CornerRadius(CORNER.toPx())) })
            }
            content()
            item(key = "ink-end") { Spacer(Modifier.height(with(LocalDensity.current) { short.toDp() })) }
        }
        InkPin(done, big, small, { pinHeight = it }, pinned)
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
private fun InkPin(done: () -> Float, big: InkPlaces, small: InkPlaces, onHeight: (Int) -> Unit, pinned: @Composable ColumnScope.(LeftoverColors) -> Unit) = OnTop {
    val c = Leftover.colors
    val clock = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    Column(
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
            .travelRoot(small).statusBarsPadding().padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 10.dp).clearAndSetSemantics {},
    ) { CompositionLocalProvider(LocalInkPlaces provides small) { pinned(c) } }
}
