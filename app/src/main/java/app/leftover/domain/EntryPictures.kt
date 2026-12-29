package app.leftover.domain

/**
 * A picture for what an entry says it was: "auto" gets the auto-rickshaw, "chai" the cup, "petrol" the pump. Shops and
 * apps have their own logos in [Brands]; this is for everyday things, in English, Hinglish and Hindi.
 */
object EntryPictures {
    /** The emoji for the longest thing named in [text], if any. Whole words only, so "steak" isn't tea. */
    fun find(text: String?): String? {
        val clean = " " + words(text) + " "
        if (clean.isBlank()) return null
        return byLength.firstOrNull { (word, _) -> " $word " in clean }?.second
    }

    // Hindi vowel signs are marks, not letters, and belong to their word.
    private fun words(text: String?) = text.orEmpty().lowercase()
        .map { if (it.isLetterOrDigit() || it.category == CharCategory.NON_SPACING_MARK || it.category == CharCategory.COMBINING_SPACING_MARK) it else ' ' }
        .joinToString("").trim().replace(Regex(" +"), " ")

    private val things = listOf(
        // Food and drink
        "🍵" to "chai|tea|green tea|chai tapri|चाय",
        "☕" to "coffee|cappuccino|latte|espresso|cold coffee|filter coffee|cafe|café|कॉफी",
        "🍕" to "pizza|pizzas",
        "🍔" to "burger|burgers",
        "🥪" to "sandwich|sandwiches",
        "🌯" to "roll|kathi roll|wrap|shawarma|frankie",
        "🥟" to "momo|momos|samosa|samosas|dumplings|समोसा",
        "🍜" to "noodles|maggi|ramen|chowmein|soup",
        "🍛" to "biryani|thali|curry|rice|dal|paneer|dosa|idli|chole bhature|pav bhaji|tiffin|dabba|mess|canteen|बिरयानी|थाली",
        "🍽️" to "lunch|dinner|breakfast|brunch|restaurant|dhaba|buffet|khana|dining|nashta|खाना|नाश्ता",
        "🍗" to "chicken|kebab|tandoori|mutton",
        "🐟" to "fish|seafood|prawns",
        "🥚" to "egg|eggs|anda|ande|अंडा|अंडे",
        "🥛" to "milk|doodh|dahi|curd|lassi|दूध|दही",
        "🍞" to "bread|bakery|pav|toast",
        "🥦" to "vegetables|vegetable|veggies|veg|sabzi|sabji|सब्जी|सब्ज़ी",
        "🍎" to "fruit|fruits|apple|apples|फल",
        "🍌" to "banana|bananas|kela",
        "🥭" to "mango|mangoes|aam",
        "🥤" to "juice|shake|milkshake|soda|cold drink|cold drinks|coke|pepsi|smoothie|nimbu pani|जूस",
        "🍦" to "ice cream|icecream|kulfi|gelato",
        "🎂" to "cake|birthday|birthday cake|pastry",
        "🍫" to "chocolate|chocolates",
        "🍬" to "sweets|mithai|candy|toffee|मिठाई",
        "🍿" to "snacks|snack|popcorn|chips|namkeen",
        "🍺" to "beer|bar|pub|drinks|alcohol|daru",
        "🍷" to "wine",
        "💧" to "water|water bill|water can|bisleri|paani|pani|पानी",
        "🛒" to "groceries|grocery|kirana|ration|supermarket|dmart|किराना|राशन",
        // Getting around
        "🛺" to "auto|autorickshaw|auto rickshaw|rickshaw|e rickshaw|ऑटो|रिक्शा",
        "🚕" to "cab|taxi",
        "🚇" to "metro|metro card|मेट्रो",
        "🚌" to "bus|bus pass|bus ticket|बस",
        "🚆" to "train|train ticket|railway|local train|ट्रेन",
        "✈️" to "flight|flights|airfare|air ticket|airport",
        "⛽" to "petrol|diesel|fuel|cng|petrol pump|पेट्रोल|डीजल",
        "🅿️" to "parking",
        "🛣️" to "toll|fastag",
        "🚲" to "cycle|bicycle",
        "🏍️" to "bike|scooter|scooty|bike service",
        "🚗" to "car|car wash|car service|driver",
        "🏨" to "hotel|resort|hostel|homestay",
        "🧳" to "trip|travel|holiday|vacation|luggage",
        // Home and bills
        "🏠" to "rent|house rent|room rent|maintenance|society|flat|pg|किराया",
        "💡" to "electricity|electricity bill|light bill|bijli|bijli bill|बिजली",
        "🔥" to "gas|gas cylinder|cylinder|lpg|गैस",
        "📶" to "wifi|wi fi|internet|broadband|fiber",
        "📱" to "recharge|mobile|phone|phone bill|mobile recharge|postpaid|रिचार्ज",
        "🧹" to "maid|cleaning|cleaner|househelp|house help|bai|cook",
        "🧺" to "laundry|dhobi|dry cleaning|ironing|press wala",
        "🔧" to "repair|repairs|plumber|electrician|mechanic|service centre|carpenter",
        "🛋️" to "furniture|sofa|mattress|table",
        "📰" to "newspaper|magazine",
        // Shopping
        "👕" to "clothes|shirt|tshirt|t shirt|kurta|jacket|kapde|कपड़े",
        "👖" to "jeans|trousers|pants",
        "👗" to "dress|saree|sari|lehenga",
        "👟" to "shoes|shoe|sneakers|slippers|chappal|जूते",
        "👜" to "bag|handbag|purse|backpack",
        "⌚" to "watch|smartwatch",
        "👓" to "glasses|spectacles|specs|sunglasses|lens|lenses",
        "💍" to "jewellery|jewelry|ring|gold",
        "🎧" to "earphones|headphones|earbuds|airpods|charger",
        "💻" to "laptop|computer|macbook",
        "🪙" to "pocket money|allowance|pocket",
        "💼" to "freelance|freelancing|client|consulting",
        "🎁" to "gift|gifts|present|rakhi|उपहार",
        "💐" to "flowers|flower|bouquet|phool",
        "🧸" to "toy|toys",
        // Health and care
        "💊" to "medicine|medicines|pharmacy|chemist|medical|tablets|dawai|dava|दवा|दवाई",
        "🩺" to "doctor|clinic|consultation|checkup|check up|डॉक्टर",
        "🏥" to "hospital|surgery|lab test|blood test",
        "🦷" to "dentist|dental",
        "💇" to "haircut|salon|parlour|parlor|barber|hair|नाई",
        "💆" to "spa|massage|facial",
        "🧴" to "skincare|shampoo|cosmetics|makeup|toiletries",
        "🏋️" to "gym|gym fees|fitness|workout|protein",
        "🧘" to "yoga|meditation",
        // Learning, fun and giving
        "🎓" to "school fees|college fees|tuition|tuition fees|fees|course|coaching|school|college|exam|फीस",
        "📚" to "book|books|stationery|notebook|किताब",
        "🖨️" to "print|printout|xerox|photocopy",
        "🎬" to "movie|movies|cinema|film|फिल्म",
        "🎤" to "concert|show|gig|karaoke",
        "🎮" to "game|games|gaming",
        "🏏" to "cricket|turf",
        "⚽" to "football",
        "🏸" to "badminton",
        "🏊" to "swimming|pool",
        "🎉" to "party|celebration|outing",
        "💒" to "wedding|shaadi|shadi|शादी",
        "🪔" to "diwali|puja|pooja|दिवाली|पूजा",
        "🛕" to "temple|mandir|मंदिर",
        "🙏" to "donation|charity|daan|दान",
        "🐶" to "dog|pet|pet food|vet",
        "🐱" to "cat|cat food",
        "👶" to "baby|diapers|creche",
        // Money
        "🛡️" to "insurance|premium|lic|बीमा",
        "📈" to "sip|mutual fund|mutual funds|investment|stocks|shares",
        "🏦" to "loan|emi|bank charges|bank fee",
        "🧾" to "tax|gst|fine|challan|income tax",
        "🏧" to "atm|cash withdrawal",
        "💰" to "salary|bonus|stipend|वेतन|सैलरी",
        "🚬" to "cigarette|cigarettes|smokes|sutta",
        "💈" to "shave|shaving",
        "📦" to "courier|parcel|delivery",
    ).flatMap { (emoji, words) -> words.split('|').map { it to emoji } }

    private val byLength = things.sortedByDescending { it.first.length }

    /** Every word it knows, for the tests. */
    internal val all: List<Pair<String, String>> get() = things
}
