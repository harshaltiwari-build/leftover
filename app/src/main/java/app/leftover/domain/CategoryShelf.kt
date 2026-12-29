package app.leftover.domain

import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity

/** A category, and maybe one place in it: "Transport", or "Uber" in Transport. A category with id 0 isn't one of yours yet. */
data class CategoryPick(val category: CategoryEntity, val place: String = "")

/** What the category picker offers: the places in each category, more categories you could add, and search over all of it. */
object CategoryShelf {
    /** [words] are how a category's name can start one of its words, or a whole word when it ends in a dot; [icons] catch a category you've renamed. */
    private class Shelf(words: String, icons: String, brands: String, things: String = "") {
        val words = words.split(' ')
        val icons = icons.split(' ')
        val places = things.split(',').filter { it.isNotEmpty() } + brands.split(' ').filter { it.isNotEmpty() }.map { Brands.of(it).name }
    }

    private val shelves = listOf(
        Shelf("eat food dinner lunch restaurant dining", "food 🍽️ 🍛 🍕 🍔", "swiggy zomato dominos mcdonalds kfc pizzahut burgerking subway tacobell eatsure wowmomo haldirams magicpin dineout ubereats"),
        Shelf("coffee chai tea. cafe café", "coffee 🍵", "starbucks ccd chaayos thirdwave bluetokai", "Chai"),
        Shelf("grocer kirana ration vegetable supermarket", "groceries", "blinkit zepto swiggyinstamart bigbasket jiomart dmart reliancefresh countrydelight licious", "Vegetables,Milk,Fruit"),
        Shelf("snack sweet", "snacks 🍫 🍦", "haldirams baskinrobbins wowmomo", "Ice cream,Juice"),
        Shelf("transport commut cab taxi ride travel", "transport", "uber ola rapido nammayatri indrive ather", "Auto,Metro,Bus,Petrol,Parking"),
        Shelf("fuel petrol diesel car. bike", "⛽ 🚗 🏍️", "indianoil bharatpetroleum hindustanpetroleum shell ather", "Petrol,Diesel,CNG,Toll"),
        Shelf("travel trip holiday vacation flight hotel", "✈️ 🧳 🏨", "irctc makemytrip indigo airindia akasaair spicejet redbus goibibo ixigo cleartrip easemytrip oyo airbnb bookingdotcom agoda blablacar tripadvisor"),
        Shelf("shop online", "shopping", "amazon flipkart meesho myntra ajio nykaa tatacliq snapdeal croma reliancedigital apple samsung oneplus xiaomi boat decathlon lenskart firstcry"),
        Shelf("cloth apparel fashion shoe", "👕 👗 👟 👖", "myntra ajio zara hm uniqlo zudio westside levis souledstore bewakoof nike adidas puma reebok newbalance bata"),
        Shelf("beauty personal care salon groom", "personal 💄 💇 🧴", "nykaa purplle tira mamaearth urbancompany", "Haircut,Salon"),
        Shelf("health medic pharm doctor", "💊 🩺 🏥", "tata1mg pharmeasy apollo netmeds practo", "Medicine,Doctor"),
        Shelf("fitness gym sport yoga", "gym 🧘 🏏", "cultfit strava healthifyme headspace playo hudle decathlon", "Gym"),
        Shelf("movie event cinema film concert culture fun entertain", "fun 🎬 🎤 🎟️ 🖼️", "bookmyshow district pvr cinepolis insider", "Concert"),
        Shelf("subscription ott stream app", "fun tv music", "netflix primevideo hotstar sonyliv youtube spotify zee5 applemusic youtubemusic jiosaavn gaana crunchyroll appletv mubi audible kindle chatgpt claude gemini perplexity googleone icloud googleplay microsoft365 adobe canva notion figma github cursor replit elevenlabs grammarly linkedin x telegram snapchat discord reddit medium substack patreon zoom dropbox nordvpn surfshark protonvpn hostinger godaddy"),
        Shelf("game gaming", "🎮", "playstation xbox steam roblox twitch discord dream11"),
        Shelf("bill utilit recharge phone internet wifi electric mobile gas", "receipt bolt wifi phone 🧾 💡 📱 📶", "airtel jio vi bsnl actfibernet hathway tataplay dishtv sundirect tatapower adani indane", "Electricity,Water bill,Gas,Wi-Fi"),
        Shelf("rent home house household furniture", "home 🏠 🛋️ 🪑", "nobroker mygate housing ikea pepperfry wakefit homecentre urbancompany", "Rent,Maid,Laundry,Repair"),
        Shelf("educat learn course school college book stud", "🎓 📚", "udemy coursera duolingo byjus unacademy physicswallah skillshare leetcode kindle", "Books,Tuition fees"),
        Shelf("gift", "🎁 💐", "fnp igp archies amazon", "Flowers,Cake"),
        Shelf("invest saving sip stock", "savings 📈", "zerodha groww upstox indmoney", "SIP,Gold"),
        Shelf("loan emi card fee", "🏦", "hdfcbank icicibank axisbank sbi kotak indusind idfcfirst hsbc americanexpress cred", "EMI"),
        Shelf("pet. dog. cat.", "🐶 🐱", "supertails", "Pet food,Vet"),
        Shelf("deliver courier parcel", "📦", "porter bluedart dhl", "Courier"),
        Shelf("social party friend", "🎉", "", "Party,Drinks"),
        Shelf("kid baby child", "👶 🧸", "firstcry", "Diapers,Toys"),
    )

    private val wordBreak = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private fun words(text: String) = text.lowercase().split(wordBreak).filter { it.isNotEmpty() }

    /** Well-known places for a category, by its name, or by its icon when the name says nothing. */
    fun places(category: CategoryEntity): List<String> {
        if (category.kind != CategoryKind.EXPENSE) return emptyList()
        val named = words(category.name)
        val found = shelves.filter { shelf -> named.any { word -> shelf.words.any { if (it.endsWith('.')) word == it.dropLast(1) || word == it.dropLast(1) + "s" else word.startsWith(it) } } }.ifEmpty { shelves.filter { category.icon in it.icons } }
        return found.flatMap { it.places }.distinct()
    }

    /** Where you've spent in each category, the most used first, named the way their tile shows them. */
    fun yours(transactions: List<TransactionEntity>, limit: Int = 7): Map<Long, List<String>> =
        transactions.filter { it.categoryId != null && it.merchant.isNotBlank() }.sortedByDescending { it.occurredAt }.groupBy { it.categoryId!! }.mapValues { (_, spends) ->
            spends.groupBy { nameOf(it.merchant).lowercase() }.values.sortedByDescending { it.size }.map { nameOf(it.first().merchant) }.take(limit)
        }

    /** "Zomato order" is Zomato; anywhere else keeps its own name. */
    fun nameOf(merchant: String): String = Brands.find(merchant)?.name ?: merchant.trim()

    /** Categories worth having that aren't there yet. Picking one adds it. */
    fun ideas(categories: List<CategoryEntity>): List<CategoryEntity> =
        more.filter { idea -> categories.none { it.kind == idea.kind && it.name.equals(idea.name, ignoreCase = true) } }

    private val more = listOf(
        "Bills" to ("🧾" to "butter"), "Rent" to ("home" to "sand"), "Fuel" to ("⛽" to "peach"), "Health" to ("💊" to "mint"),
        "Travel" to ("✈️" to "sky"), "Movies" to ("🎟️" to "rose"), "Subscriptions" to ("tv" to "lavender"), "Clothes" to ("👕" to "sky"),
        "Education" to ("📚" to "sand"), "Fitness" to ("gym" to "pistachio"), "Household" to ("🛋️" to "butter"), "Gifts" to ("🎁" to "rose"),
        "Social life" to ("🎉" to "lavender"), "Gaming" to ("🎮" to "sky"), "Kids" to ("👶" to "peach"), "Pets" to ("🐶" to "sand"),
        "Investments" to ("📈" to "mint"), "Loans and cards" to ("🏦" to "grey"), "Insurance" to ("🛡️" to "sky"), "Delivery" to ("📦" to "sand"),
    ).mapIndexed { i, (name, look) -> CategoryEntity(name = name, icon = look.first, color = look.second, kind = CategoryKind.EXPENSE, sortOrder = 40 + i) }

    /** Categories first, then places, by the start of any word. A place turns up once, in your own category when one fits. */
    fun search(query: String, categories: List<CategoryEntity>, ideas: List<CategoryEntity>, yours: Map<Long, List<String>>): List<CategoryPick> {
        val q = words(query).joinToString(" ")
        if (q.isEmpty()) return emptyList()
        fun hit(text: String): Boolean { val w = words(text); return w.indices.any { w.drop(it).joinToString(" ").startsWith(q) } }
        val all = categories + ideas
        val places = categories.flatMap { cat -> yours[cat.id].orEmpty().map { CategoryPick(cat, it) } } + all.flatMap { cat -> places(cat).map { CategoryPick(cat, it) } }
        return all.filter { hit(it.name) }.map { CategoryPick(it) } +
            places.filter { pick -> hit(pick.place) || Brands.find(pick.place)?.words?.any { it.startsWith(q) } == true }.distinctBy { it.place.lowercase() }
    }
}

/** The four tiles above the keypad: what you've picked most lately, filled up with your first categories. */
object QuickPicks {
    fun of(transactions: List<TransactionEntity>, categories: List<CategoryEntity>, limit: Int = 4): List<CategoryPick> {
        val byId = categories.associateBy { it.id }
        val yours = transactions.filter { it.categoryId in byId }.sortedByDescending { it.occurredAt }.take(LATELY)
            .groupBy { CategoryPick(byId.getValue(it.categoryId!!), placeOf(it.merchant)) }.entries.sortedByDescending { it.value.size }.map { it.key }
        return (yours + categories.sortedBy { it.sortOrder }.map { CategoryPick(it) }).distinct().take(limit)
    }

    /** Only places with a logo or picture of their own get a tile; the rest count towards their category. */
    private fun placeOf(merchant: String): String = Brands.find(merchant)?.name ?: merchant.trim().takeIf { it.length <= 14 && EntryPictures.find(it) != null }.orEmpty().replaceFirstChar(Char::titlecase)

    private const val LATELY = 60
}
