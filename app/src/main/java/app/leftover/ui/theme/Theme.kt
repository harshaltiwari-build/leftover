package app.leftover.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.leftover.R
import app.leftover.data.Accent
import app.leftover.data.ThemeMode
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue

@Immutable
data class LeftoverColors(
    val ground: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val hairline: Color,
    val border: Color,
    val ink: Color,
    val muted: Color,
    val subtle: Color,
    val lime: Color,
    val limeDeep: Color,
    val onLime: Color,
    val lavender: Color,
    val lavenderInk: Color,
    val lavenderMuted: Color,
    val ember: Color,
    val emberText: Color,
    val emberBg: Color,
    val positive: Color,
    val track: Color,
    val hero: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val heroNumber: Color,
    val chipSelected: Color,
    val onChipSelected: Color,
    val isDark: Boolean,
    /** The other series in a chart, beside [ink]. */
    val second: Color,
    /** The floating tab bar. */
    val barPill: Color = Color(0xFFFFFFFF),
) {
    /** The colours for what's drawn on the page's main card: ink with a lime number, or a raised charcoal card in the dark. */
    fun onHeroCard(): LeftoverColors =
        if (isDark) copy(
            ground = surfaceAlt, surface = hairline, surfaceAlt = hairline, hairline = border, track = border, hero = surfaceAlt, onHero = ink, onHeroMuted = muted, heroNumber = lime,
        ) else copy(
            ground = hero, surface = Color(0xFF2E342A), surfaceAlt = Color(0xFF2E342A), hairline = Color(0xFF3A4033), border = Color(0xFF3A4033), ink = onHero, muted = onHeroMuted, subtle = Color(0xFF7D8374),
            emberText = Color(0xFFF6B08A), emberBg = Color(0xFF3F2A1D), positive = lime, track = Color(0xFF3A4033), chipSelected = lime, onChipSelected = onLime, second = onHeroMuted, isDark = true,
        )

    /** The colours at the top of a main page: ink with a lime number, a step up from the page itself in the dark. */
    fun onTop(): LeftoverColors =
        if (isDark) copy(ground = surface, surface = hairline, surfaceAlt = hairline, hairline = border, track = border, heroNumber = lime, hero = surface, onHero = ink, onHeroMuted = muted) else onHeroCard()

    /** Quieter tones for the parts of a bar, from the strongest, where [ink] or [lime] is the part that matters. */
    val shades: List<Color> get() = if (isDark) listOf(Color(0xFF9E9E99), Color(0xFFB9A8F5), Color(0xFF5B5B57)) else listOf(Color(0xFFE5B04F), Color(0xFFB9A8F5), Color(0xFFCBCDC0))
}

/**
 * Leftover in lime and ink: a pale ivory page, white cards, and one ink card per page for its main number in lime.
 * Categories and features each have a soft tint. Orange means a warning or a number below zero, and nothing else.
 */
val LightColors = LeftoverColors(
    ground = Color(0xFFF8F8F2), surface = Color(0xFFFFFFFF), surfaceAlt = Color(0xFFF1F1E8),
    hairline = Color(0xFFEAE9E0), border = Color(0xFFDCDBD0), ink = Color(0xFF20251B), muted = Color(0xFF5E6356),
    subtle = Color(0xFFA9AD9E), lime = Color(0xFFD6F478), limeDeep = Color(0xFFB7DB3E), onLime = Color(0xFF20251B),
    lavender = Color(0xFFE4DDFB), lavenderInk = Color(0xFF2A2160), lavenderMuted = Color(0xFF564A94),
    ember = Color(0xFFE8692E), emberText = Color(0xFFA83C0C), emberBg = Color(0xFFFCE3D3), positive = Color(0xFF3F6410),
    track = Color(0xFFECEBE2), hero = Color(0xFF20251B), onHero = Color(0xFFF2F2EA), onHeroMuted = Color(0xFFB4B9A8),
    heroNumber = Color(0xFFD6F478), chipSelected = Color(0xFF20251B), onChipSelected = Color(0xFFF8F8F2), isDark = false,
    second = Color(0xFFB7DB3E),
)

/** Dark mode is plain charcoal, with no tint, so lime stays for what you tap and the number that matters. */
val DarkColors = LeftoverColors(
    ground = Color(0xFF121212), surface = Color(0xFF1D1D1C), surfaceAlt = Color(0xFF262625),
    hairline = Color(0xFF2E2E2C), border = Color(0xFF403F3C), ink = Color(0xFFF4F4F0), muted = Color(0xFFADADA8),
    subtle = Color(0xFF797975), lime = Color(0xFFD6F478), limeDeep = Color(0xFFD6F478), onLime = Color(0xFF20251B),
    lavender = Color(0xFF2A2540), lavenderInk = Color(0xFFE9E3FF), lavenderMuted = Color(0xFFC9BEFA),
    ember = Color(0xFFF07F45), emberText = Color(0xFFF6B08A), emberBg = Color(0xFF3A2418), positive = Color(0xFFC5E86B),
    track = Color(0xFF2E2E2C), hero = Color(0xFFD6F478), onHero = Color(0xFF20251B), onHeroMuted = Color(0xFF3F4636),
    heroNumber = Color(0xFF20251B), chipSelected = Color(0xFFD6F478), onChipSelected = Color(0xFF20251B), isDark = true,
    second = Color(0xFF8F8F8A), barPill = Color(0xFF1D1D1C),
)

/** Dark mode on true black, for OLED screens: the page goes to #000 and the cards step up from it. */
val BlackColors = DarkColors.copy(
    ground = Color(0xFF000000), surface = Color(0xFF121211), surfaceAlt = Color(0xFF1B1B1A),
    hairline = Color(0xFF232322), border = Color(0xFF2E2E2C), track = Color(0xFF232322), barPill = Color(0xFF181817),
)

/** The colour each category has: [of] in charts and budgets, and the soft [tile] behind its icon. */
object CategoryPalette {
    private class Tone(val tile: Color, val bar: Color)

    private val tones = linkedMapOf(
        "peach" to Tone(Color(0xFFFCE3D3), Color(0xFFF2A97E)), "sand" to Tone(Color(0xFFF1EAD8), Color(0xFFC9B48A)),
        "mint" to Tone(Color(0xFFDDF1E6), Color(0xFF8CC9A6)), "sky" to Tone(Color(0xFFDCEBF7), Color(0xFF8DB8DE)),
        "lavender" to Tone(Color(0xFFE4DDFB), Color(0xFFB9A8F5)), "pistachio" to Tone(Color(0xFFE3F0C9), Color(0xFFA9CC5E)),
        "rose" to Tone(Color(0xFFF8DDE6), Color(0xFFE79AB3)), "butter" to Tone(Color(0xFFFBE9B7), Color(0xFFE5C04F)),
        "grey" to Tone(Color(0xFFECECE3), Color(0xFFB9BDB0)), "lime" to Tone(Color(0xFFD6F478), Color(0xFFB7DB3E)),
    )
    val keys: List<String> = tones.keys.toList()

    private fun tone(key: String) = tones[key] ?: tones.getValue("grey")
    fun of(key: String): Color = tone(key).bar
    fun tile(key: String, dark: Boolean): Color = if (dark) tone(key).bar.copy(alpha = 0.22f) else tone(key).tile

    /** A soft tint for a feature's icon, always the same one for the same [name]. */
    fun forName(name: String): String = FEATURES[Math.floorMod(name.hashCode(), FEATURES.size)]
    private val FEATURES = listOf("sky", "butter", "mint", "peach", "lavender", "pistachio", "sand", "rose")
}

object Radius {
    val button = RoundedCornerShape(percent = 50)
    val xs = RoundedCornerShape(8.dp)
    val sm = RoundedCornerShape(12.dp)
    val md = RoundedCornerShape(16.dp)
    val lg = RoundedCornerShape(22.dp)
    val xl = RoundedCornerShape(28.dp)
    val pill = RoundedCornerShape(percent = 50)
}

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) = Font(
    res,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private fun family(res: Int) = FontFamily(variable(res, 400), variable(res, 500), variable(res, 600), variable(res, 700), variable(res, 800))

val Figtree = family(R.font.figtree)

/** Type scale: 12 · 13 · 15 · 17 · 20 · 26 · 36 · 48 · 64, all in Figtree with tabular figures, so amounts line up. 12 is only for short bold labels; anything read as a sentence is 13 or more. Size sets things apart more than weight does. */
object Type {
    private fun style(size: Int, weight: Int, tracking: Double = 0.0, line: Double? = null) = TextStyle(
        fontFamily = Figtree,
        fontSize = size.sp,
        fontWeight = FontWeight(weight),
        letterSpacing = tracking.em,
        lineHeight = line?.let { (size * it).sp } ?: TextStyle.Default.lineHeight,
        fontFeatureSettings = "tnum",
    )

    val display64 = style(64, 600, -0.045, 1.0)
    val display48 = style(48, 600, -0.04, 1.05)
    val display36 = style(36, 600, -0.035, 1.08)
    val h1 = style(26, 700, -0.02, 1.2)
    val h2 = style(20, 700, -0.01, 1.25)
    val title = style(17, 700, -0.005, 1.3)
    val body = style(15, 500, line = 1.45)
    val bodyStrong = style(15, 600, line = 1.4)
    val caption = style(13, 500, line = 1.4)
    val captionBold = style(13, 600, line = 1.4)
    val bodyExtra = style(15, 600, line = 1.4)
    val small = style(13, 500, line = 1.35)
    val smallBold = style(13, 600, line = 1.35)
    /** Names under the tab bar's icons, and choices when four or more share a row. */
    val tab = style(12, 600, line = 1.35)
    val label = style(12, 700, 0.08, 1.3)
    val keypad = style(26, 500)

    /** The add page's own sizes: a calmer amount, and bigger keys and choices to hit with a thumb. */
    val addAmount = style(57, 600, -0.03, 1.0)
    val addKey = style(28, 500)
    val addTab = style(16, 600, line = 1.3)
    val addPick = style(15, 500, line = 1.4)
    val addNote = style(16, 500, line = 1.4)
    val addSave = style(17, 700, line = 1.3)
}

/** The accent swaps the highlight only: the big number, main buttons, rings and selected tabs. Meaning colours never change. */
data class AccentColor(val fill: Color, val deep: Color)

fun accentOf(accent: Accent): AccentColor = when (accent) {
    Accent.LIME -> AccentColor(Color(0xFFD6F478), Color(0xFFB7DB3E))
    Accent.LAVENDER -> AccentColor(Color(0xFFC9BEFA), Color(0xFF9F8DF2))
    Accent.PEACH -> AccentColor(Color(0xFFF6C2A0), Color(0xFFEB9A66))
    Accent.SKY -> AccentColor(Color(0xFFAFCFEA), Color(0xFF7FAEDB))
}

private fun LeftoverColors.withAccent(accent: Accent): LeftoverColors {
    if (accent == Accent.LIME) return this
    val a = accentOf(accent)
    // The add button is the accent itself in the dark; in light it's ink with an accent plus.
    return copy(
        lime = a.fill, limeDeep = if (isDark) a.fill else a.deep, second = if (isDark) second else a.deep,
        hero = if (isDark) a.fill else hero, heroNumber = if (isDark) heroNumber else a.fill, chipSelected = if (isDark) a.fill else chipSelected,
    )
}

private val LocalColors = staticCompositionLocalOf { LightColors }

/** Draws [content] in the colours that read on a hero card. */
@Composable
fun OnHero(content: @Composable () -> Unit) {
    val page = LocalColors.current
    CompositionLocalProvider(LocalColors provides remember(page) { page.onHeroCard() }, content = content)
}

/** Draws [content] in the colours that read at the top of a main page. */
@Composable
fun OnTop(content: @Composable () -> Unit) {
    val page = LocalColors.current
    CompositionLocalProvider(LocalColors provides remember(page) { page.onTop() }, content = content)
}

object Leftover {
    val colors: LeftoverColors @Composable get() = LocalColors.current
}

@Composable
fun LeftoverTheme(mode: ThemeMode = ThemeMode.SYSTEM, pureBlack: Boolean = false, accent: Accent = Accent.LIME, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = (if (dark) (if (pureBlack) BlackColors else DarkColors) else LightColors).withAccent(accent)
    val scheme = if (dark) {
        darkColorScheme(primary = colors.lime, onPrimary = colors.onLime, background = colors.ground, surface = colors.surface, onSurface = colors.ink, onBackground = colors.ink)
    } else {
        lightColorScheme(primary = colors.ink, onPrimary = colors.ground, background = colors.ground, surface = colors.surface, onSurface = colors.ink, onBackground = colors.ink)
    }
    CompositionLocalProvider(LocalColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
