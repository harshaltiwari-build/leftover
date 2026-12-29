package app.leftover.ui.split

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.UpiLink
import app.leftover.domain.rupees
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UpiQrImageTest {
    private fun read(bitmap: Bitmap): String {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width, bitmap.height, pixels)))).text
    }

    @Test fun `the picture scans back to the same payment`() {
        val link = UpiLink.build("kabir@okaxis", "Kabir S", rupees(860), "Leftover settle up")!!
        assertEquals(link, read(UpiQrImage.draw(link, "Kabir S")))
    }

    @Test fun `a long name in another script still scans`() {
        val name = "कबीर शर्मा और उनके बहुत सारे दोस्त"
        val link = UpiLink.build("kabir@okaxis", name, rupees(2_000), "Leftover settle up")!!
        assertEquals(link, read(UpiQrImage.draw(link, name)))
    }

    @Test fun `file names are safe`() {
        assertEquals("upi-kabir-s.png", UpiQrImage.fileName("Kabir/S."))
        assertEquals("upi-qr.png", UpiQrImage.fileName("🙂"))
    }
}
