package app.leftover.domain

/** The shelves the characters are kept on. */
enum class BuddyShelf(val label: String) { MONEY("Money"), FOOD("Food and shopping"), OUT("Out and about"), HOME("Around the house") }

/** Leftover's own characters: the things money goes in and out of. One keeps you company around the app; you choose which, or none. */
enum class Buddy(val label: String, val about: String, val shelf: BuddyShelf) {
    PENNY("Penny", "A bright little coin who counts every rupee.", BuddyShelf.MONEY),
    GULLAK("Gullak", "A clay money pot, happiest when you save.", BuddyShelf.MONEY),
    NOTE("Note", "A folded note who remembers who owes whom.", BuddyShelf.MONEY),
    BATUA("Batua", "A wallet who likes to feel full.", BuddyShelf.MONEY),
    KHATA("Khata", "An old account book. Never misses a line.", BuddyShelf.MONEY),
    PARCHI("Parchi", "A receipt who was there when you bought it.", BuddyShelf.MONEY),
    SWIPE("Swipe", "A card who always asks about the due date.", BuddyShelf.MONEY),
    TIJORI("Tijori", "A safe who keeps your secrets on this phone.", BuddyShelf.MONEY),
    HISAAB("Hisaab", "A calculator who shows the working.", BuddyShelf.MONEY),
    CHITTHI("Chitthi", "An envelope full of old entries.", BuddyShelf.MONEY),

    DABBA("Dabba", "A tiffin box who loves what's left over.", BuddyShelf.FOOD),
    CUTTING("Cutting", "Half a glass of chai, and full of energy.", BuddyShelf.FOOD),
    SAMOSA("Samosa", "Small spend, big smile.", BuddyShelf.FOOD),
    PAV("Pav", "The best thing ₹20 ever bought.", BuddyShelf.FOOD),
    LADDU("Laddu", "Turns up whenever there's good news.", BuddyShelf.FOOD),
    KULFI("Kulfi", "Stays cool when the month gets tight.", BuddyShelf.FOOD),
    BHUTTA("Bhutta", "Only comes out when it rains.", BuddyShelf.FOOD),
    MIRCHI("Mirchi", "Small, sharp, and quick to notice a price rise.", BuddyShelf.FOOD),
    NIMBU("Nimbu", "Squeezes the most out of every rupee.", BuddyShelf.FOOD),
    AAM("Aam", "Waits all year for one good season.", BuddyShelf.FOOD),
    NARIYAL("Nariyal", "Hard outside, soft about savings.", BuddyShelf.FOOD),
    JHOLA("Jhola", "A shopping bag who sticks to the list.", BuddyShelf.FOOD),

    AUTO("Auto", "Goes by the meter. Always.", BuddyShelf.OUT),
    TIKAT("Tikat", "A ticket who never misses the first show.", BuddyShelf.OUT),
    SAFAR("Safar", "Packed since last month for that trip.", BuddyShelf.OUT),
    PATANG("Patang", "A kite who keeps your goals up high.", BuddyShelf.OUT),
    NAKSHA("Naksha", "A map who knows the way to payday.", BuddyShelf.OUT),
    DHOL("Dhol", "Loudest when the whole group is in.", BuddyShelf.OUT),

    BIJLI("Bijli", "A bulb who switches off when you leave.", BuddyShelf.HOME),
    BOOND("Boond", "Knows that drops fill a bucket.", BuddyShelf.HOME),
    CYLINDER("Cylinder", "Runs out at the worst time, but tells you first.", BuddyShelf.HOME),
    RING("Ring", "A phone who remembers recharge day.", BuddyShelf.HOME),
    GHADI("Ghadi", "Counts the days to payday.", BuddyShelf.HOME),
    PAUDHA("Paudha", "Grows a little every time you save.", BuddyShelf.HOME),
    DIYA("Diya", "A small light for lean days.", BuddyShelf.HOME),
    POTLI("Potli", "A pouch of coins for festival days.", BuddyShelf.HOME),
    KHOJI("Khoji", "A magnifying glass who finds where it all went.", BuddyShelf.HOME),
    PANCHANG("Panchang", "A calendar who circles every due date.", BuddyShelf.HOME),
    SEEDHI("Seedhi", "A ladder. One step at a time gets there.", BuddyShelf.HOME),
    TALA("Tala", "A lock who only opens for you.", BuddyShelf.HOME),
    RANG("Rang", "A paint palette with a colour for every mood.", BuddyShelf.HOME),
    GHANTI("Ghanti", "A bell who rings once, then lets you be.", BuddyShelf.HOME),
    JHADU("Jhadu", "A broom who leaves nothing behind.", BuddyShelf.HOME),
    NAL("Nal", "A tap who drips a little every month.", BuddyShelf.HOME),
}

/** How a character looks right now. */
enum class Mood { HAPPY, CALM, CHEERING, WORRIED, ASLEEP }

/** Which character, and where it turns up. */
data class BuddyChoice(
    val buddy: Buddy? = Buddy.PENNY,
    /** Looks over the edge when a page is pulled down. */
    val peeks: Boolean = true,
    /** Turns up on pages with nothing on them yet, and when something is done. */
    val onEmptyPages: Boolean = true,
    /** Stands in for your picture until you add a photo. */
    val asPicture: Boolean = false,
    /** Leftover picks who turns up from the page and what's going on with your money. Off, the one you chose does it all. */
    val others: Boolean = true,
) {
    val peeking: Buddy? get() = buddy.takeIf { peeks }
    /** Who looks over the edge on a page: whoever suits [scene], or yours where nobody else does. */
    fun peekingAt(scene: Scene?, casting: Casting = Casting.Usual): Buddy? = peeking?.let { suited(it, scene, casting) }
    val keeping: Buddy? get() = buddy.takeIf { onEmptyPages }
    val picture: Buddy? get() = buddy.takeIf { asPicture }

    /** Who turns up for [scene], if anyone may. */
    fun at(scene: Scene, casting: Casting = Casting.Usual): Buddy? = keeping?.let { suited(it, scene, casting) }

    private fun suited(mine: Buddy, scene: Scene?, casting: Casting): Buddy {
        if (!others || scene == null) return mine
        val cue = casting.at(scene)
        return if (cue != null) cue.buddy ?: mine else if (scene == Scene.TODAY) mine else scene.buddy
    }
}
