package app.leftover.domain

/**
 * Bank texts name whoever was billed, not the shop you know: Swiggy arrives as "BUNDL TECHNOLOGIES" or "RAZ*SWIGGY", and
 * Uber as "uberindia". This turns those into the shop's own name, so an entry gets its name, logo and category.
 */
object MerchantNames {
    /** Payment companies that put their own mark in front of the shop's. */
    private val gateway = Regex("(?i)^(?:raz|rzp|razorpay|payu|pyu|paytm|ptm|cca|ccavenue|cashfree|cf|bd|billdesk|easebuzz|www)\\s*[*.]\\s*")

    /** Codes printed on a shop's payment stand. They say nothing about the shop. */
    private val stand = Regex("(?i)^(?:paytmqr|paytm[-. ]?\\d|gpay-?\\d|bharatpe|vyapar|q\\d{5,}|merchant\\d*$)[a-z0-9.\\- ]*$")

    /** Billing names and payment addresses, without spaces or punctuation, by the brand they belong to. */
    private val billed = listOf(
        "swiggyinstamart" to "swiggyinstamart", "swiggy" to "swiggy", "bundltechnologies" to "swiggy",
        "zomato" to "zomato", "eternallimited" to "zomato", "eternalltd" to "zomato", "blinkit" to "blinkit", "blinkcommerce" to "blinkit", "grofers" to "blinkit",
        "zeptonow" to "zepto", "zeptomarketplace" to "zepto", "kiranakart" to "zepto", "bigbasket" to "bigbasket", "innovativeretail" to "bigbasket",
        "amazon" to "amazon", "amzn" to "amazon", "asspl" to "amazon", "flipkart" to "flipkart", "fkrt" to "flipkart", "myntra" to "myntra",
        "meesho" to "meesho", "fashnear" to "meesho", "nykaa" to "nykaa", "fsnecommerce" to "nykaa", "avenuesupermarts" to "dmart", "dmart" to "dmart",
        "uberindia" to "uber", "uberrides" to "uber", "ubertrip" to "uber", "olacabs" to "ola", "anitechnologies" to "ola", "rapidobike" to "rapido", "roppen" to "rapido",
        "irctc" to "irctc", "interglobeaviation" to "indigo", "makemytrip" to "makemytrip", "redbus" to "redbus",
        "bookmyshow" to "bookmyshow", "bigtree" to "bookmyshow", "pvrinox" to "pvr", "netflix" to "netflix", "spotify" to "spotify", "googleplay" to "googleplay",
        "jubilantfood" to "dominos", "dominos" to "dominos", "hardcastle" to "mcdonalds", "mcdonalds" to "mcdonalds", "tatastarbucks" to "starbucks",
        "airtel" to "airtel", "bhartiairtel" to "airtel", "reliancejio" to "jio", "jiorecharge" to "jio", "lenskart" to "lenskart", "pharmeasy" to "pharmeasy", "tata1mg" to "tata1mg",
    ).sortedByDescending { it.first.length }

    /** A bank or wallet in a text is how it was paid, not who was paid. */
    private val carriers = setOf("paytm", "phonepe", "googlepay", "cred", "hdfcbank", "icicibank", "axisbank", "sbi", "kotak", "indusind", "idfcfirst", "hsbc", "americanexpress")

    /** The shop's own name when it's one Leftover knows, else the text's name without the payment company's mark. */
    fun of(raw: String): String {
        val name = raw.trim().replace(gateway, "").trim()
        if (name.isEmpty() || stand.matches(name)) return ""
        return brand(name)?.name ?: name
    }

    private fun brand(name: String): Brand? {
        val joined = name.lowercase().filter { it.isLetterOrDigit() }
        billed.firstOrNull { (start, _) -> joined.startsWith(start) }?.let { return Brands.of(it.second) }
        // Only a name that starts with the brand: "Zepto Andheri" is Zepto, "Rahul Shell" is a person.
        val found = Brands.find(name)?.takeIf { it.key !in carriers } ?: return null
        val words = name.lowercase().replace('\u2019', '\'')
        return found.takeIf { b -> b.words.any { words == it || words.startsWith("$it ") } }
    }
}
