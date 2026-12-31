package app.leftover.domain

import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType

/** The category an entry most likely belongs in. [sure] is false when it's only a place to start, so the screen can say so. */
data class Guess(val category: CategoryEntity, val sure: Boolean)

/**
 * Picks a category from what an entry says it was. What you chose for the same name last time always wins; after that the shop
 * or app ([Brands]) or everyday thing ([EntryPictures]) it names decides, and the closest category you have is used.
 */
object CategoryGuess {
    fun of(title: String, income: Boolean, categories: List<CategoryEntity>, history: List<TransactionEntity>, heard: CategoryEntity? = null): Guess? {
        val kind = if (income) CategoryKind.INCOME else CategoryKind.EXPENSE
        val mine = categories.filter { it.kind == kind && !it.hidden }
        lastTime(title, income, mine, history)?.let { return Guess(it, true) }
        heard?.takeIf { it in mine }?.let { return Guess(it, true) }
        if (!income) topic(title)?.let { topic -> closest(topic, mine) }?.let { return Guess(it, true) }
        val start = mine.firstOrNull { it.name.equals(if (income) "Other income" else "Other", true) } ?: mine.firstOrNull { it.icon == "other" } ?: return null
        return Guess(start, false)
    }

    /**
     * The category for something you pay again and again. A bill nobody knows still isn't "Other": it's a bill. The answer can be one
     * of [ideas], with id 0, which is added when the bill is saved.
     */
    fun ofBill(name: String, categories: List<CategoryEntity>, ideas: List<CategoryEntity>, history: List<TransactionEntity>): CategoryEntity? {
        val guess = of(name, income = false, categories, history)
        if (guess?.sure == true) return guess.category
        val mine = categories.filter { it.kind == CategoryKind.EXPENSE && !it.hidden }
        return topic(name)?.let { closest(it, ideas) } ?: closest("bills", mine) ?: closest("bills", ideas) ?: guess?.category
    }

    private fun lastTime(title: String, income: Boolean, mine: List<CategoryEntity>, history: List<TransactionEntity>): CategoryEntity? {
        val name = key(title)
        if (name.isEmpty()) return null
        val type = if (income) TxType.INCOME else TxType.EXPENSE
        val id = history.filter { it.type == type && it.categoryId != null && it.partOf == null && key(it.merchant) == name }.maxByOrNull { it.occurredAt }?.categoryId
        return mine.firstOrNull { it.id == id }
    }

    /** "Zomato order" and "zomato" are the same place. */
    private fun key(text: String) = CategoryShelf.nameOf(text).trim().lowercase()

    /** What kind of thing it is. A shop's own name says more than the words around it. */
    internal fun topic(title: String): String? = Brands.find(title)?.let { byBrand[it.key] } ?: EntryPictures.find(title)?.let { byPicture[it] }

    /** The first of a topic's words, read as [CategoryWords] does, that fits one of your category names. "Subscriptions" is closer than "Fun & subscriptions". */
    private fun closest(topic: String, mine: List<CategoryEntity>): CategoryEntity? =
        names.getValue(topic).split(' ').firstNotNullOfOrNull { token -> mine.filter { CategoryWords.fits(it.name, token) }.minByOrNull { CategoryWords.of(it.name).size } }

    /** For each topic, how categories for it tend to be named, the closest first. */
    internal val names = mapOf(
        "food" to "eat food dining restaurant",
        "coffee" to "coffee chai tea. cafe eat food",
        "groceries" to "grocer kirana ration vegetable supermarket household food",
        "dairy" to "milk dairy grocer kirana ration vegetable supermarket household food",
        "produce" to "vegetable veg. sabzi sabji fruit grocer kirana ration supermarket household food",
        "quick" to "quick grocer kirana ration vegetable supermarket household food",
        "snacks" to "snack sweet eat food",
        "ride" to "auto. rickshaw cab taxi transport commut ride travel",
        "fuel" to "fuel petrol car. bike transport commut travel",
        "trip" to "travel trip holiday vacation flight transport",
        "shopping" to "shop online",
        "clothes" to "cloth fashion apparel shoe shop",
        "beauty" to "beauty groom salon personal care",
        "health" to "health medic pharm doctor personal care",
        "fitness" to "fitness gym sport health personal",
        "movies" to "movie cinema event entertain fun",
        "streaming" to "subscription ott stream fun entertain",
        "games" to "gam fun entertain subscription",
        "bills" to "bill utilit",
        "phone" to "recharge phone mobile internet broadband wifi wi. bill utilit",
        "power" to "electric gas. power. bill utilit",
        "home" to "rent home house-help",
        "help" to "help maid cook. laundry home house rent",
        "learning" to "educat learn school college book stud",
        "gifts" to "gift shop",
        "investing" to "invest saving stock sip.",
        "loans" to "loan emi",
        "insurance" to "insurance bill",
        "pets" to "pet",
        "delivery" to "courier parcel deliver-quick",
        "party" to "social party friend fun entertain",
        "kids" to "kid baby child shop",
    )

    private fun lookup(vararg groups: Pair<String, String>) = groups.flatMap { (topic, keys) -> keys.split(' ').map { it to topic } }.toMap()

    internal val byBrand = lookup(
        "food" to "swiggy zomato dominos mcdonalds kfc pizzahut burgerking subway tacobell eatsure wowmomo haldirams magicpin dineout ubereats",
        "coffee" to "starbucks ccd chaayos thirdwave bluetokai",
        "quick" to "blinkit zepto swiggyinstamart",
        "dairy" to "countrydelight",
        "groceries" to "bigbasket jiomart dmart reliancefresh licious",
        "snacks" to "baskinrobbins",
        "ride" to "uber ola rapido nammayatri indrive",
        "fuel" to "indianoil bharatpetroleum hindustanpetroleum shell ather",
        "trip" to "irctc makemytrip indigo airindia akasaair spicejet redbus goibibo ixigo cleartrip easemytrip oyo airbnb bookingdotcom agoda blablacar tripadvisor",
        "shopping" to "amazon flipkart meesho tatacliq snapdeal croma reliancedigital apple samsung oneplus xiaomi boat decathlon lenskart ikea pepperfry wakefit homecentre",
        "clothes" to "myntra ajio zara hm uniqlo zudio westside levis souledstore bewakoof nike adidas puma reebok newbalance bata",
        "beauty" to "nykaa purplle tira mamaearth urbancompany",
        "health" to "tata1mg pharmeasy apollo netmeds practo",
        "fitness" to "cultfit strava healthifyme headspace playo hudle",
        "movies" to "bookmyshow district pvr cinepolis insider",
        "streaming" to "netflix primevideo hotstar sonyliv youtube spotify zee5 applemusic youtubemusic jiosaavn gaana crunchyroll appletv mubi audible kindle icloud googleone googleplay chatgpt claude gemini perplexity cursor notion figma github canva dropbox linkedin telegram microsoft365 adobe x snapchat reddit discord patreon medium substack grammarly protonvpn nordvpn surfshark replit elevenlabs zoom hostinger godaddy",
        "games" to "playstation xbox steam roblox twitch dream11",
        "phone" to "airtel jio vi bsnl actfibernet hathway tataplay dishtv sundirect",
        "power" to "tatapower adani indane",
        "home" to "nobroker mygate housing",
        "learning" to "udemy coursera duolingo byjus unacademy physicswallah skillshare leetcode",
        "gifts" to "fnp igp archies",
        "investing" to "zerodha groww upstox indmoney",
        "pets" to "supertails",
        "delivery" to "porter bluedart dhl",
        "kids" to "firstcry",
    )

    internal val byPicture = lookup(
        "food" to "🍕 🍔 🥪 🌯 🍜 🍛 🍽️ 🍗 🐟",
        "coffee" to "🍵 ☕",
        "dairy" to "🥛 🥚 🍞",
        "produce" to "🥦 🍎 🍌 🥭",
        "groceries" to "💧 🛒",
        "snacks" to "🥟 🥤 🍦 🎂 🍫 🍬 🍿",
        "ride" to "🛺 🚕 🚇 🚌 🚆 🅿️ 🛣️ 🚲",
        "fuel" to "⛽ 🏍️ 🚗",
        "trip" to "✈️ 🏨 🧳",
        "shopping" to "🛋️ 👜 ⌚ 👓 💍 🎧 💻",
        "clothes" to "👕 👖 👗 👟",
        "beauty" to "💇 💆 🧴 💈",
        "health" to "💊 🩺 🏥 🦷",
        "fitness" to "🏋️ 🧘 🏏 ⚽ 🏸 🏊",
        "movies" to "🎬 🎤",
        "games" to "🎮",
        "bills" to "📰",
        "phone" to "📶 📱",
        "power" to "💡 🔥",
        "home" to "🏠 🔧",
        "help" to "🧹 🧺",
        "learning" to "🎓 📚 🖨️",
        "gifts" to "🎁 💐 💒",
        "investing" to "📈",
        "loans" to "🏦",
        "insurance" to "🛡️",
        "pets" to "🐶 🐱",
        "delivery" to "📦",
        "party" to "🎉 🍺 🍷",
        "kids" to "🧸 👶",
    )
}
