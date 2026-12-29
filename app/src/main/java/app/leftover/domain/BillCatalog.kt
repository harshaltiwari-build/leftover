package app.leftover.domain

/** Something people pay for every month. [icon] is its line icon when it has no logo; [usual] is a starting amount in whole rupees, or 0. */
data class BillIdea(val name: String, val icon: String = "", val usual: Long = 0, val subscription: Boolean = false)

/** What you can pick when adding a bill, in groups. Names with a logo are found by [Brands.find]. */
object BillCatalog {
    private fun plans(vararg names: String) = names.map { BillIdea(it, subscription = true) }

    /** An EMI has an end date and its own form, so picking it opens that instead. */
    const val EMI = "EMI"

    val groups: List<Pair<String, List<BillIdea>>> = listOf(
        "Watch" to plans("Netflix", "JioHotstar", "Prime Video", "YouTube Premium", "SonyLIV", "ZEE5", "Apple TV", "Crunchyroll"),
        "Listen" to plans("Spotify", "Apple Music", "YouTube Music", "JioSaavn", "Audible"),
        "Food, rides & shopping" to plans("Swiggy One", "Zomato Gold", "Uber One", "Amazon Prime", "Flipkart Black"),
        "AI & work" to plans("ChatGPT", "Claude", "Gemini", "Perplexity", "Cursor", "Google One", "iCloud+", "Microsoft 365", "Canva", "Adobe", "LinkedIn", "Notion", "GitHub"),
        "Social & games" to plans("X Premium", "Telegram Premium", "Snapchat+", "Discord Nitro", "PlayStation Plus", "Xbox"),
        "Health & learning" to listOf(BillIdea("Gym", "gym", 2000)) + plans("cult.fit", "Strava", "Duolingo") + BillIdea("School fees", "cap"),
        "Phone & internet" to listOf(BillIdea("Jio", usual = 349), BillIdea("Airtel", usual = 349), BillIdea("Vi", usual = 349), BillIdea("Tata Play"), BillIdea("Wi-Fi", "wifi", 799)),
        "Home" to listOf(
            BillIdea("Rent", "home", 9000), BillIdea("Electricity", "bolt"), BillIdea("Cooking gas", "flame"), BillIdea("Water", "drop"), BillIdea("House help", "person"),
            BillIdea("Society", "building"), BillIdea("Milk", "bottle"), BillIdea("Newspaper", "newspaper"),
        ),
        "Money" to listOf(BillIdea(EMI, "bank"), BillIdea("SIP", "trend"), BillIdea("Insurance", "shield")),
    )

    val all: List<BillIdea> = groups.flatMap { it.second }

    /** The first page's twelve: what most people pay for. */
    val popular: List<BillIdea> = listOf(
        "Netflix", "Spotify", "JioHotstar", "YouTube Premium", "Prime Video", "ChatGPT", "iCloud+", "Google One", "Jio", "Airtel", "Rent", "Electricity",
    ).map(::find)

    /** The popular ones you don't have a bill for yet. Two names for one brand count as the same. */
    fun notTracked(names: List<String>): List<BillIdea> {
        fun key(name: String) = Brands.find(name)?.key ?: name.trim().lowercase()
        val have = names.map(::key).toSet()
        return popular.filter { key(it.name) !in have }
    }

    fun find(name: String): BillIdea = all.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } ?: BillIdea(name.trim())

    /** The groups with a match, by the start of any word in a name or group. */
    fun search(query: String): List<Pair<String, List<BillIdea>>> {
        val q = query.trim()
        if (q.isEmpty()) return groups
        fun hit(text: String) = text.startsWith(q, ignoreCase = true) || text.split(' ', '-', '.').any { it.startsWith(q, ignoreCase = true) }
        return groups.mapNotNull { (title, items) -> (if (hit(title)) items else items.filter { hit(it.name) }).takeIf { it.isNotEmpty() }?.let { title to it } }
    }
}
