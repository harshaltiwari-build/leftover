package app.leftover.ui.components

import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import app.leftover.domain.Paise
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.util.lerp

/** The words and the number that travel from a page's head to the small copy at its top. */
enum class Travels { LABEL, NUMBER }

/** Where the travelling parts of one end sit, measured from that end's own top left corner. */
internal class InkPlaces {
    private var root: LayoutCoordinates? = null
    val at = mutableStateMapOf<Travels, Rect>()

    /** The character beside the title, drawn on its own: it goes up with the page, while the rest of the head fades. */
    var rider: GraphicsLayer? by mutableStateOf(null)
    var riderAt = Offset.Zero
        private set
    /** On while the head is being drawn without it. */
    var riding = false

    fun rider(coordinates: LayoutCoordinates) { root?.takeIf { it.isAttached }?.let { riderAt = it.localPositionOf(coordinates, Offset.Zero) } }

    fun root(coordinates: LayoutCoordinates) { root = coordinates }

    fun place(part: Travels, coordinates: LayoutCoordinates) {
        val from = root?.takeIf { it.isAttached } ?: return
        val now = from.localBoundingBoxOf(coordinates, clipBounds = false)
        if (now.width > 0f && at[part] != now) at[part] = now
    }
}

internal val LocalInkPlaces = staticCompositionLocalOf<InkPlaces?> { null }

/** Marks the [part] that travels. The same part is marked in the head and in its small copy; give it no more room than its words. */
@Composable
fun Modifier.travels(part: Travels): Modifier {
    val places = LocalInkPlaces.current ?: return this
    return onGloballyPositioned { places.place(part, it) }
}

/** For the character in a page's head. On a page whose head doesn't fold there's nothing to do. */
@Composable
internal fun Modifier.rides(): Modifier {
    val places = LocalInkPlaces.current ?: return this
    val layer = rememberGraphicsLayer()
    DisposableEffect(places, layer) { places.rider = layer; onDispose { if (places.rider === layer) places.rider = null } }
    return onGloballyPositioned { places.rider(it) }.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        if (!places.riding) drawLayer(layer)
    }
}

/** For the character on a page whose title stays while the rest scrolls: it goes up [by] as much as the page has. The page cuts it off under the clock. */
internal fun Modifier.scrollsAway(by: () -> Int): Modifier = graphicsLayer { translationY = -by().toFloat() }

/** For a title beside the way back: it keeps its place in the row, but only its words travel. */
@Composable
fun Modifier.travelsAsTitle(): Modifier = wrapContentWidth(Alignment.Start).travels(Travels.LABEL)

/** The small copy of a page whose head is a name and one big number. */
@Composable
fun PinnedNumber(name: String, value: Paise, hidden: Boolean, color: Color = Leftover.colors.heroNumber, showPaise: Boolean = false) {
    Text(name, style = Type.captionBold, color = Leftover.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.travels(Travels.LABEL))
    Amount(value, hidden, Type.h2, Modifier.travels(Travels.NUMBER), color = color, showPaise = showPaise)
}

internal fun Modifier.travelRoot(places: InkPlaces): Modifier = onPlaced { places.root(it) }

/**
 * Draws a page's head as it scrolls away. The marked parts shrink into their small copies at the top; everything else fades,
 * moving slower than the sheet that slides over it. The character is the exception: it goes up with the page.
 */
internal fun Modifier.leaves(done: () -> Float, distance: () -> Float, big: InkPlaces, small: InkPlaces): Modifier = drawWithContent {
    val along = done().coerceIn(0f, 1f)
    if (along == 0f) { drawContent(); return@drawWithContent }
    val scrolled = distance()
    big.riding = true
    val moving = big.at.filterKeys { it in small.at }
    val rest = 1f - (along / HEAD_GONE).coerceIn(0f, 1f)
    // What sits under the number goes up no faster than the number does, so the two never cross.
    val lift = moving.maxOfOrNull { (part, from) -> from.bottom - small.at.getValue(part).bottom } ?: 0f
    if (rest > 0f) translate(top = maxOf(scrolled * SLOWER, scrolled - lift * along)) {
        drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), Paint().apply { alpha = rest }) }
        var draw: () -> Unit = { this@drawWithContent.drawContent() }
        moving.values.forEach { place ->
            val inner = draw
            draw = { clipRect(place.left, place.top, place.right, place.bottom, ClipOp.Difference) { inner() } }
        }
        draw()
        drawIntoCanvas { it.restore() }
    }
    // At the end of the way the small copy itself is showing.
    if (along < 1f) moving.forEach { (part, from) ->
        val to = small.at.getValue(part)
        val scale = lerp(1f, to.width / from.width, along)
        val left = lerp(from.left, to.left, along)
        val middle = lerp(from.center.y, to.center.y, along) + scrolled
        withTransform({
            translate(left, middle - from.height * scale / 2)
            scale(scale, scale, Offset.Zero)
            translate(-from.left, -from.top)
            clipRect(from.left, from.top, from.right, from.bottom)
        }) { this@drawWithContent.drawContent() }
    }
    big.riding = false
    if (along < 1f) big.rider?.let { layer -> translate(big.riderAt.x, big.riderAt.y) { drawLayer(layer) } }
}

/** How far along the scroll everything but the travelling parts is gone. */
internal const val HEAD_GONE = 0.5f

/** The least of the scroll the head holds back, so the sheet seems to slide over it. */
private const val SLOWER = 0.4f
