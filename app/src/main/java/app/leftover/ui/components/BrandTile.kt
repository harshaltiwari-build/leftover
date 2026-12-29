package app.leftover.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.leftover.domain.Brand
import app.leftover.domain.Brands
import app.leftover.domain.EntryPictures
import app.leftover.ui.theme.Leftover
import app.leftover.ui.theme.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * An entry's tile, from its words: the logo of the shop or app its [title] names, else a picture of the thing it names
 * ("auto", "chai"), else the same from its [note], else the category's icon. Money moving between accounts or friends
 * keeps its own arrow.
 */
@Composable
fun EntryTile(title: String?, iconKey: String, colorKey: String, modifier: Modifier = Modifier, size: Dp = 40.dp, note: String = "") {
    val moved = iconKey == "transfer" || iconKey == "moneyback"
    val brand = remember(title) { Brands.find(title) }
    val picture = remember(title, note, moved) { if (moved) null else drawable(EntryPictures.find(title)) }
    // A payment app or bank in the note is how it was paid, not what it was.
    val noted = remember(note, moved) { if (moved) null else Brands.find(note)?.takeIf { it.key !in HOW_PAID } }
    when {
        brand != null -> BrandTile(brand, modifier, size)
        picture != null -> PictureTile(picture, modifier, size, colorKey)
        noted != null -> BrandTile(noted, modifier, size)
        else -> remember(note, moved) { if (moved) null else drawable(EntryPictures.find(note)) }
            .let { if (it != null) PictureTile(it, modifier, size, colorKey) else CategoryTile(iconKey, colorKey, modifier, size) }
    }
}

private val HOW_PAID = setOf("paytm", "phonepe", "googlepay", "cred", "hdfcbank", "icicibank", "axisbank", "sbi", "kotak", "indusind", "idfcfirst", "hsbc", "americanexpress")

/** A name on up to three short lines: "Country / Delight", and long joined ones where the capitals are: "Jio / Hotstar". */
internal fun nameLines(name: String): List<String> =
    (if (' ' !in name && name.length >= 9) name.split(Regex("(?<=[a-z])(?=[A-Z])")) else name.split(' ')).take(3)

/** [emoji] when this phone's font can draw it. Older phones lack the newest ones and would show an empty box. */
fun drawable(emoji: String?): String? = emoji?.takeIf { android.graphics.Paint().hasGlyph(it) }

/** The small logo or picture for some words, or null when they name nothing we know. For fields and chips. */
@Composable
fun WordIcon(text: String, size: Dp, otherwise: @Composable () -> Unit = {}) {
    val brand = remember(text) { Brands.find(text) }
    val picture = remember(text) { drawable(EntryPictures.find(text)) }
    when {
        brand != null -> BrandTile(brand, size = size)
        picture != null -> EmojiText(picture, size * 0.85f)
        else -> otherwise()
    }
}

/**
 * The brands among [names] whose real logo can be shown here, in order: drawn from the bundled set, or the app's own icon
 * when it's on this phone. A name on a coloured tile isn't a logo, so those are left out.
 */
@Composable
fun rememberLogos(names: List<String>): List<Brand> {
    val context = LocalContext.current.applicationContext
    val brands = remember(names) { names.mapNotNull { Brands.find(it) }.distinctBy { it.key } }
    val shown by androidx.compose.runtime.key(brands) {
        produceState(brands.filter { it.bundled || AppIcons.ready.containsKey(it.app.orEmpty()) }) {
            value = withContext(Dispatchers.IO) { brands.filter { it.bundled || (it.app != null && AppIcons.load(context, it.app) != null) } }
        }
    }
    return shown
}

/** Whether its real logo ships with the app, in full colour or as one shape. */
private val Brand.bundled get() = key in BrandPictures.ids || key in BrandLogos.paths

/** Up to [limit] logos in a row, and how many more there are of [of] when that's worth saying. */
@Composable
fun LogoRow(brands: List<Brand>, size: Dp, limit: Int, modifier: Modifier = Modifier, of: Int = 0) {
    val shown = brands.take(limit)
    Row(modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        shown.forEach { BrandTile(it, size = size) }
        if (shown.isNotEmpty() && of > shown.size) Text("+${of - shown.size}", style = Type.smallBold, color = Leftover.colors.muted, modifier = Modifier.padding(start = 1.dp))
    }
}

/**
 * A brand's logo as a rounded app icon: the app's own icon when it's on this phone, else its own full-colour logo, else
 * the logo drawn in the brand's colours, else its name in those colours, or the first letter when the tile is too small to read it. Everything is on
 * the phone already; nothing is fetched.
 */
@Composable
fun BrandTile(brand: Brand, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    // Each brand gets a tile of its own: when a list moves up, the icon already loaded here belongs to the one that left.
    androidx.compose.runtime.key(brand.key) { LogoTile(brand, modifier, size) }
}

@Composable
private fun LogoTile(brand: Brand, modifier: Modifier, size: Dp) {
    val context = LocalContext.current.applicationContext
    val installed by produceState(brand.app?.let(AppIcons.ready::get), brand) {
        if (value == null && brand.app != null) value = withContext(Dispatchers.IO) { AppIcons.load(context, brand.app) }
    }
    val shape = RoundedCornerShape(size * 0.27f)
    // A white logo needs an edge to stand out from a light page, and a black one (Nike, Uber) from a dark page.
    val c = Leftover.colors
    val light = brand.tile == 0xFFFFFF || (installed == null && brand.key in BrandPictures.onWhite)
    val edge = if (c.isDark) c.ink.copy(alpha = 0.14f) else if (light) c.hairline else Color.Transparent
    Box(
        modifier.size(size).clip(shape).background(rgb(brand.tile)).border(1.dp, edge, shape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        val icon = installed
        val picture = BrandPictures.ids[brand.key]
        val logo = remember(brand) { BrandLogos.paths[brand.key]?.let { path -> vector(brand.key, path) } }
        when {
            icon != null -> Image(icon, null, Modifier.fillMaxSize())
            picture != null -> Image(painterResource(picture), null, Modifier.fillMaxSize())
            logo != null -> Icon(logo, null, tint = rgb(brand.mark), modifier = Modifier.size(size * 0.6f))
            else -> {
                val lines = remember(brand) { nameLines(brand.name) }
                val fits = minOf(size * 0.28f, size * 1.3f / lines.maxOf { it.length }.coerceAtLeast(3), size * 0.68f / lines.size)
                val whole = fits >= 7.dp
                val font = with(LocalDensity.current) { (if (whole) fits else size * 0.5f).toSp() }
                Text(
                    if (whole) lines.joinToString("\n") else brand.name.take(1), style = Type.bodyExtra.copy(fontSize = font, lineHeight = font * 1.05f, letterSpacing = 0.sp), color = rgb(brand.mark),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, softWrap = false,
                )
            }
        }
    }
}

private fun rgb(value: Int) = Color(0xFF000000 or value.toLong())

private fun vector(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build()

/** Icons of the listed apps that are on this phone, squared off so they all share the tile's shape. */
private object AppIcons {
    val ready = ConcurrentHashMap<String, ImageBitmap>()
    private val missing = ConcurrentHashMap.newKeySet<String>()

    fun load(context: Context, app: String): ImageBitmap? {
        ready[app]?.let { return it }
        if (app in missing) return null
        val icon = runCatching { context.packageManager.getApplicationIcon(app) }.getOrNull()
        if (icon == null) { missing += app; return null }
        val bitmap = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (icon is AdaptiveIconDrawable) {
            // The layers are half as big again as what shows. Drawing them past the edges skips the launcher's own shape.
            val out = PX / 4
            listOfNotNull(icon.background, icon.foreground).forEach { it.setBounds(-out, -out, PX + out, PX + out); it.draw(canvas) }
        } else {
            icon.setBounds(0, 0, PX, PX)
            icon.draw(canvas)
        }
        return bitmap.asImageBitmap().also { ready[app] = it }
    }

    private const val PX = 168
}
