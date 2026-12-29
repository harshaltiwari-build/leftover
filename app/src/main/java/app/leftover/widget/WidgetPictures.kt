package app.leftover.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import app.leftover.R
import app.leftover.domain.Brand
import app.leftover.domain.Brands
import app.leftover.domain.EntryPictures
import app.leftover.ui.components.BrandLogos
import app.leftover.ui.components.BrandPictures
import app.leftover.ui.components.drawable
import app.leftover.ui.components.nameLines
import app.leftover.ui.theme.CategoryEmoji

/** Pictures for widgets, which can't draw Compose or use the app's own font: the same logos, emoji and big numbers as in the app. */
internal object WidgetPictures {
    private const val PX = 132

    /** The square for a place or category: its logo, or its emoji on nothing, for a tile that has its own colour behind it. */
    fun tile(context: Context, place: String, iconKey: String, category: String): Bitmap {
        val bitmap = createBitmap(PX, PX)
        val canvas = Canvas(bitmap)
        val brand = Brands.find(place) ?: Brands.ofIcon(iconKey)
        if (brand != null) logo(context, canvas, brand) else emoji(canvas, emojiFor(place, iconKey, category))
        return bitmap
    }

    fun emojiFor(place: String, iconKey: String, category: String): String =
        drawable(EntryPictures.find(place).takeIf { place.isNotEmpty() })
            ?: (if (iconKey == "other" || iconKey == "income") drawable(EntryPictures.find(category)) else null)
            ?: CategoryEmoji.forKey(iconKey)

    private fun emoji(canvas: Canvas, text: String) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = PX * 0.52f; textAlign = Paint.Align.CENTER }
        canvas.drawText(text, PX / 2f, PX / 2f - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun logo(context: Context, canvas: Canvas, brand: Brand) {
        val box = RectF(0f, 0f, PX.toFloat(), PX.toFloat())
        val round = PX * 0.27f
        val shape = Path().apply { addRoundRect(box, round, round, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(shape)
        canvas.drawColor(opaque(brand.tile))
        val picture = BrandPictures.ids[brand.key]
        val path = BrandLogos.paths[brand.key]
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = opaque(brand.mark) }
        when {
            picture != null -> ContextCompat.getDrawable(context, picture)?.apply { setBounds(0, 0, PX, PX); draw(canvas) }
            path != null -> {
                canvas.translate(PX * 0.2f, PX * 0.2f)
                canvas.scale(PX * 0.6f / 24f, PX * 0.6f / 24f)
                canvas.drawPath(PathParser.createPathFromPathData(path), ink)
            }
            else -> {
                val lines = nameLines(brand.name)
                ink.typeface = figtree(context)
                ink.textAlign = Paint.Align.CENTER
                ink.textSize = minOf(PX * 0.28f, PX * 1.3f / lines.maxOf { it.length }.coerceAtLeast(3), PX * 0.68f / lines.size)
                val step = ink.textSize * 1.05f
                val top = PX / 2f - step * lines.size / 2 + step * 0.78f
                lines.forEachIndexed { i, line -> canvas.drawText(line, PX / 2f, top + i * step, ink) }
            }
        }
        canvas.restore()
        // A white logo needs an edge on a light home screen, and a black one on a dark one.
        canvas.drawRoundRect(RectF(1.5f, 1.5f, PX - 1.5f, PX - 1.5f), round, round, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.argb(46, 128, 132, 118) })
    }

    /** [text] in the app's font, black so the layout can tint it for light or dark. Shrinks to stay under [maxWidthDp]. */
    fun number(context: Context, text: String, heightDp: Int = 32, maxWidthDp: Int = 220): Bitmap {
        val dp = context.resources.displayMetrics.density
        val height = heightDp * dp
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = figtree(context)
            fontVariationSettings = "'wght' 800"
            letterSpacing = -0.02f
            textSize = height
        }
        paint.textSize = minOf(height, height * maxWidthDp * dp / paint.measureText(text).coerceAtLeast(1f))
        val bitmap = createBitmap(paint.measureText(text).toInt() + 2, height.toInt())
        Canvas(bitmap).drawText(text, 0f, height / 2 + paint.textSize * 0.35f, paint)
        return bitmap
    }

    /** A bar for each day of the cycle, black for tinting. Days still to come are dots; [only] draws just that one. */
    fun bars(days: List<Long>, today: Int, only: Boolean): Bitmap {
        val w = 720
        val h = 132
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        val step = w / days.size.coerceAtLeast(1).toFloat()
        val wide = (step * 0.52f).coerceAtMost(26f)
        val most = days.max().coerceAtLeast(1)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        days.forEachIndexed { i, spent ->
            if (only != (i == today)) return@forEachIndexed
            val tall = if (i > today) wide * 0.6f else (h * spent.coerceAtLeast(0) / most.toFloat()).coerceAtLeast(wide)
            paint.alpha = if (i > today) 70 else if (only) 255 else 150
            val left = i * step + (step - wide) / 2
            canvas.drawRoundRect(left, h - tall, left + wide, h.toFloat(), wide / 2, wide / 2, paint)
        }
        return bitmap
    }

    fun figtree(context: Context): Typeface = runCatching { ResourcesCompat.getFont(context, R.font.figtree) }.getOrNull() ?: Typeface.DEFAULT_BOLD

    private fun opaque(rgb: Int) = Color.rgb(rgb shr 16 and 0xFF, rgb shr 8 and 0xFF, rgb and 0xFF)
}
