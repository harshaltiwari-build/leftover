package app.leftover.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.core.graphics.createBitmap
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.unit.ColorProvider
import kotlin.math.ceil

/**
 * Words in the app's own font. A home screen only draws a widget's text in the phone's fonts, so these are pictures of the words:
 * black, for the widget to tint for light or dark, sized with the phone's text size, and described for screen readers.
 */
internal object WidgetText {
    fun picture(context: Context, text: String, sp: Int, weight: Int, maxWidthDp: Int, lines: Int = 1, centred: Boolean = false): Bitmap {
        val metrics = context.resources.displayMetrics
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            typeface = WidgetPictures.figtree(context)
            fontVariationSettings = "'wght' $weight"
            // As in the app: a widget has a set size, so very large text stops growing before it no longer fits.
            textSize = sp * metrics.density * (context.resources.configuration.fontScale).coerceIn(0.85f, 1.3f)
        }
        val most = (maxWidthDp * metrics.density).toInt().coerceAtLeast(1)
        // A line that's too long gets a little smaller before it's cut short. One with money in it is never cut: "₹12,4…" would be wrong.
        if (lines == 1) paint.textSize *= (most * 0.98f / paint.measureText(text).coerceAtLeast(1f)).coerceIn(if ('₹' in text) 0.4f else 0.85f, 1f)
        val width = ceil(paint.measureText(text)).toInt().coerceIn(1, most)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false)
            .setAlignment(if (centred) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL).build()
        return createBitmap(width, layout.height.coerceAtLeast(1)).also { layout.draw(Canvas(it)) }
    }
}

/** Puts [text] in an image of a plain widget, and says it aloud. */
internal fun RemoteViews.setWords(context: Context, view: Int, text: String, sp: Int, weight: Int, maxWidthDp: Int, lines: Int = 1, spoken: String? = text) {
    setImageViewBitmap(view, WidgetText.picture(context, text, sp, weight, maxWidthDp, lines))
    if (spoken != null) setContentDescription(view, spoken)
}

/** Words in a Glance widget, in Figtree. */
@Composable
internal fun Words(text: String, sp: Int, color: ColorProvider, bold: Boolean = false, maxWidthDp: Int = 220, lines: Int = 1, modifier: GlanceModifier = GlanceModifier) {
    Image(
        ImageProvider(WidgetText.picture(LocalContext.current, text, sp, if (bold) 700 else 500, maxWidthDp, lines)), text, modifier,
        colorFilter = ColorFilter.tint(color),
    )
}
