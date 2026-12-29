package app.leftover.domain

import java.net.URLEncoder

/**
 * Builds the `upi://pay` text a UPI QR carries, with the payee, amount and note filled in. It is only ever drawn as a QR,
 * never opened as a link: NPCI doesn't allow payments between people that another app starts by link.
 */
object UpiLink {
    private val validId = Regex("^[a-zA-Z0-9._-]{2,256}@[a-zA-Z0-9]{2,64}$")

    /** The most a UPI app accepts between people from a QR picked out of the gallery: ₹2,000. */
    const val GALLERY_QR_LIMIT: Paise = 2_000_00

    fun fitsGalleryQr(amount: Paise): Boolean = amount in 1..GALLERY_QR_LIMIT

    fun isValidId(id: String): Boolean = validId.matches(id.trim())

    /** Returns null when [upiId] isn't a plausible UPI address or the amount isn't positive. */
    fun build(upiId: String, name: String, amount: Paise, note: String): String? {
        val id = upiId.trim()
        if (!isValidId(id) || amount <= 0) return null
        fun enc(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        val rupees = "%d.%02d".format(amount / 100, amount % 100)
        return "upi://pay?pa=${enc(id)}&pn=${enc(name.ifBlank { id })}&am=$rupees&cu=INR&tn=${enc(note.take(50))}"
    }
}
