package app.leftover.ui.split

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** The UPI QR on Settle up: drawn on the phone, and saved to the gallery only when you ask. */
object UpiQrImage {
    private const val SIZE = 1080
    private const val CAPTION = 120
    private const val FOLDER = "Pictures/Leftover"

    /** Black on white whatever the theme, with the quiet border scanners need and the payee's name under it. */
    fun draw(link: String, name: String): Bitmap {
        val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4, EncodeHintType.CHARACTER_SET to "UTF-8")
        val matrix = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, SIZE, SIZE, hints)
        val pixels = IntArray(SIZE * SIZE) { i -> if (matrix.get(i % SIZE, i / SIZE)) Color.BLACK else Color.WHITE }
        val bitmap = Bitmap.createBitmap(SIZE, SIZE + CAPTION, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        bitmap.setPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 52f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        var shown = "Pay $name"
        while (shown.length > 1 && paint.measureText(shown) > SIZE - 160f) shown = shown.dropLast(2) + "…"
        Canvas(bitmap).drawText(shown, SIZE / 2f, SIZE + 30f, paint)
        return bitmap
    }

    fun fileName(name: String): String = "upi-" + name.lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), "-").trim('-').ifEmpty { "qr" } + ".png"

    /** Before Android 10, adding to the gallery needs a storage permission; there the system's save screen is used instead. */
    val canSaveToGallery: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Adds the picture to the gallery. Needs no permission: an app may always add its own pictures. */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun saveToGallery(context: Context, bitmap: Bitmap, name: String): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName(name))
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, FOLDER)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return false
        if (!write(context, bitmap, uri)) {
            runCatching { resolver.delete(uri, null, null) }
            return false
        }
        return runCatching { resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) }.isSuccess
    }

    fun write(context: Context, bitmap: Bitmap, uri: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
    }.getOrDefault(false)
}
