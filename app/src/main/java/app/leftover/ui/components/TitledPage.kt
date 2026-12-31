package app.leftover.ui.components

import androidx.compose.foundation.layout.offset
import app.leftover.domain.Scene
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.util.lerp
import app.leftover.ui.theme.reveal
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leftover.ui.theme.CategoryPalette
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Buzz
import app.leftover.ui.theme.rememberHaptics
import app.leftover.ui.theme.LeftoverIcons
import app.leftover.ui.theme.OnTop
import app.leftover.ui.theme.Radius
import app.leftover.ui.theme.Type
import kotlin.math.roundToInt

/**
 * The top of a page opened from another one: the way back, the title beside it and one [action] across from it, then a line
 * under it and anything else the page puts there. A [label] takes the title's place when the title is a whole question.
 */
@Composable
fun PageHead(
    title: String, onBack: () -> Unit, subtitle: String? = null, close: Boolean = false, label: String? = null,
    action: (@Composable () -> Unit)? = null, folds: (@Composable ColumnScope.() -> Unit)? = null, scene: Scene? = null, more: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val c = Leftover.colors
    val fold = LocalHeadFold.current ?: remember { HeadFold() }
    val large = remember { InkPlaces() }
    val small = remember { InkPlaces() }
    var lines by remember { mutableIntStateOf(1) }
    // A title on one line shrinks into the small one as it folds. A longer one fades, and the small one fades in.
    val shrinks = { lines == 1 && Travels.LABEL in large.at && Travels.LABEL in small.at }
    Column(Modifier.fillMaxWidth().onPlaced { large.root(it); small.root(it) }.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 4.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            BackButton(onBack, if (close) "Close" else "Back", close)
            // Once the large title has scrolled away, a small one takes its place beside the arrow.
            if (label != null) Text(label, style = Type.title, color = c.ink, modifier = Modifier.weight(1f))
            else Text(title, style = Type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).wrapContentWidth(Alignment.Start).onGloballyPositioned { small.place(Travels.LABEL, it) }.graphicsLayer {
                val along = fold.share
                if (!shrinks()) { alpha = ((along - 0.6f) / 0.4f).coerceIn(0f, 1f); return@graphicsLayer }
                val from = large.at.getValue(Travels.LABEL); val to = small.at.getValue(Travels.LABEL)
                alpha = if (along > 0f) 1f else 0f
                transformOrigin = TransformOrigin(0f, 0.5f)
                scaleX = lerp(from.width / to.width, 1f, along); scaleY = scaleX
                // Out past the arrow sooner than up, so the words never cross it.
                val aside = 1f - (1f - along) * (1f - along) * (1f - along)
                translationX = (from.left - to.left) * (1f - aside)
                translationY = (from.center.y - to.center.y) * (1f - along)
            }.clearAndSetSemantics {})
            action?.invoke()
        }
        Column(
            Modifier.fillMaxWidth().drawWithContent {
                // With nothing under it but the sheet, it runs on beneath the sheet instead of ending in mid-air.
                // Out to the sides there is the page's margin, which a character's coin or steam may drift into.
                clipRect(left = -20.dp.toPx(), right = size.width + 20.dp.toPx(), bottom = size.height + if (more == null) 44.dp.toPx() else 0f) { this@drawWithContent.drawContent() }
            }.layout { measurable, limits ->
                val placed = measurable.measure(limits)
                fold.whole = placed.height.toFloat()
                layout(placed.width, (placed.height - fold.gone).roundToInt().coerceAtLeast(0)) { placed.place(0, -fold.gone.roundToInt()) }
            },
        ) {
            // The words fade as they go. Whoever is beside them just goes up with the page, under the row with the arrow.
            val fades = Modifier.graphicsLayer {
                alpha = 1f - (fold.share / HEAD_GONE).coerceIn(0f, 1f)
                // What sits under the title goes up no faster than the title does, so the two never cross.
                if (shrinks()) translationY = (fold.gone - (large.at.getValue(Travels.LABEL).bottom - small.at.getValue(Travels.LABEL).bottom) * fold.share).coerceAtLeast(0f)
            }
            // Whoever suits the page sits on the edge of the sheet, beside the title.
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.Bottom) {
                Column(Modifier.weight(1f).then(fades)) {
                    Text(
                        title, style = Type.h1, color = c.ink, onTextLayout = { lines = it.lineCount },
                        modifier = Modifier.padding(top = 14.dp).semantics { heading() }.onGloballyPositioned { if (fold.gone == 0f) large.place(Travels.LABEL, it) }
                            .graphicsLayer { alpha = if (fold.share > 0f && shrinks()) 0f else 1f },
                    )
                    if (subtitle != null) Text(subtitle, style = Type.body, color = c.muted, modifier = Modifier.padding(top = 6.dp))
                }
                if (scene != null) SceneBuddy(scene, 78.dp, Modifier.offset(y = 8.dp).graphicsLayer { alpha = ((1f - fold.share) * 4f).coerceAtMost(1f) }, shadow = false, title = true)
            }
            if (folds != null) Column(fades, content = folds)
        }
        more?.invoke(this)
    }
}

/** How much of a page's large title has been scrolled away. The page's own scroll folds it first, and opens it again at the top. */
internal class HeadFold(start: Float = 0f) : NestedScrollConnection {
    var gone by mutableFloatStateOf(start)
        private set
    var whole = 0f
    val share: Float get() = if (whole <= 0f) 0f else (gone / whole).coerceIn(0f, 1f)

    private fun move(by: Float): Offset {
        val before = gone
        gone = (gone - by).coerceIn(0f, whole)
        return Offset(0f, before - gone)
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = if (available.y < 0f) move(available.y) else Offset.Zero
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = if (available.y > 0f) move(available.y) else Offset.Zero
}

private val LocalHeadFold = compositionLocalOf<HeadFold?> { null }

/**
 * A page opened from another one: its [head] on ink that reaches the top edge, and a pale sheet with round corners under it.
 * The large title folds away as the sheet scrolls. The arrow and anything else in the head stay, so a search in it is always in reach.
 */
@Composable
fun SheetPage(head: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    InkTops.Here()
    // Kept while another page is open over this one, so coming back finds the page where it was left.
    val fold = androidx.compose.runtime.saveable.rememberSaveable(saver = androidx.compose.runtime.saveable.Saver<HeadFold, Float>({ it.gone }, { HeadFold(it) })) { HeadFold() }
    val seat = remember { Seat() }
    CompositionLocalProvider(LocalSeat provides seat, LocalPeek provides null) { Box(Modifier.fillMaxSize()) {
        InkGround()
        Column(Modifier.fillMaxSize().statusBarsPadding().nestedScroll(fold)) {
            OnTop { CompositionLocalProvider(LocalHeadFold provides fold) { Box(Modifier.padding(bottom = 16.dp)) { head() } } }
            Column(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Leftover.colors.ground), content = content)
        }
    } }
}

/** A [SheetPage] with a [PageHead], its content, and a button that stays at the bottom if it has one. */
@Composable
fun TitledPage(
    title: String, onBack: () -> Unit, subtitle: String? = null, close: Boolean = false, label: String? = null,
    action: (@Composable () -> Unit)? = null, head: (@Composable ColumnScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null, spacing: Dp = 16.dp, scene: Scene? = null, content: @Composable ColumnScope.() -> Unit,
) = SheetPage({ PageHead(title, onBack, subtitle, close, label, action, head, scene = scene) }) {
    Column(Modifier.weight(1f).imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).then(if (footer == null) Modifier.navigationBarsPadding() else Modifier)
                .padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(spacing), content = content,
        )
        if (footer != null) PageFooter(footer)
    }
}

/** The page's main button, under a hairline at the bottom. */
@Composable
fun PageFooter(content: @Composable ColumnScope.() -> Unit) {
    val c = Leftover.colors
    Divider()
    Column(
        Modifier.fillMaxWidth().background(c.ground).navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), content = content,
    )
}

/** Rows under a heading, straight on the page, with a hairline between them that starts where the words do. */
@Composable
fun PlainGroup(title: String, vararg rows: @Composable () -> Unit) {
    val c = Leftover.colors
    Column(Modifier.reveal(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = Type.title, color = c.ink, modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() })
        RowsCard(*rows)
    }
}

/** The rows of a [PlainGroup], on their own. */
@Composable
fun RowsCard(vararg rows: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
    rows.forEachIndexed { index, row ->
        if (index > 0) Divider(Modifier.padding(start = 38.dp))
        row()
    }
}

/** A feature's icon on its own soft tint. */
@Composable
fun TintedIcon(icon: ImageVector, size: Dp = 38.dp) =
    IconBadge(icon, CategoryPalette.tile(CategoryPalette.forName(icon.name), Leftover.colors.isDark), Leftover.colors.ink, size)

/** One line of a [PlainGroup]: its icon, its name, and what it's set to. Tappable when there's somewhere to go. */
@Composable
fun PlainRow(
    icon: ImageVector, title: String, onClick: (() -> Unit)? = null, helper: String? = null, value: String? = null,
    warning: Boolean = false, trailing: ImageVector? = if (onClick != null) LeftoverIcons.Chevron else null, end: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = Leftover.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FeatureIcon(icon, c.ink, 22.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyStrong, color = c.ink)
            if (helper != null) Text(helper, style = Type.caption, color = c.muted)
        }
        if (value != null) Text(value, style = Type.caption, color = if (warning) c.emberText else c.muted, textAlign = TextAlign.End)
        end?.invoke(this)
        if (trailing != null) Icon(trailing, null, tint = c.muted, modifier = Modifier.size(18.dp))
    }
}

/** A [PlainRow] that switches something on or off. */
@Composable
fun PlainToggle(icon: ImageVector, title: String, helper: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Leftover.colors
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).toggleable(checked, role = Role.Switch, onValueChange = { haptics.play(Buzz.TICK); onChange(it) }).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FeatureIcon(icon, c.ink, 22.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.bodyStrong, color = c.ink)
            if (helper != null) Text(helper, style = Type.caption, color = c.muted)
        }
        LSwitch(checked, onChange, title, decorative = true)
    }
}

/** A soft square with one icon or picture in it and its name underneath: the grids on bills and goals. */
@Composable
fun GridTile(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, muted: Boolean = false, size: Dp = 58.dp, bare: Boolean = false, content: @Composable () -> Unit) {
    val c = Leftover.colors
    Column(
        modifier.clip(Radius.md).clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(size).then(if (bare) Modifier else Modifier.clip(Radius.md).background(c.track)),
            contentAlignment = Alignment.Center,
        ) { content() }
        Text(label, style = Type.caption, color = if (muted) c.muted else c.ink, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.fillMaxWidth())
    }
}

/** Tiles in rows of [columns], each the same width; the last row is padded out so nothing stretches. */
@Composable
fun <T> TileGrid(items: List<T>, columns: Int = 4, rowGap: Dp = 14.dp, tile: @Composable RowScope.(T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { tile(it) }
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** The field you type in to find something. */
@Composable
fun SearchPill(query: String, onQuery: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val c = Leftover.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(Radius.md).background(c.surface).border(1.dp, c.hairline, Radius.md).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(LeftoverIcons.Search, null, tint = c.muted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(hint, style = Type.body, color = c.muted)
            BasicTextField(
                query, { onQuery(it.take(40)) }, singleLine = true, textStyle = Type.body.copy(color = c.ink), cursorBrush = SolidColor(c.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        if (query.isNotEmpty()) IconTile(LeftoverIcons.Close, { onQuery("") }, "Clear search", size = 40.dp)
    }
}
