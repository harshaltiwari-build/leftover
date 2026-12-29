package app.leftover.domain

import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryShelfTest {
    private fun category(id: Long, name: String, icon: String = "other", kind: CategoryKind = CategoryKind.EXPENSE) = CategoryEntity(id = id, name = name, icon = icon, color = "peach", kind = kind, sortOrder = id.toInt())
    private fun spend(id: Long, merchant: String, categoryId: Long?) = TransactionEntity(id = id, type = TxType.EXPENSE, amount = rupees(100), accountId = 1, categoryId = categoryId, merchant = merchant, occurredAt = id)
    private val food = category(1, "Eating out", "food")
    private val ride = category(2, "Transport", "transport")
    private val fun_ = category(3, "Fun & subscriptions", "fun")

    @Test fun `each category offers the places that belong in it`() {
        assertTrue(CategoryShelf.places(food).containsAll(listOf("Swiggy", "Zomato", "KFC", "Pizza Hut")))
        assertTrue(CategoryShelf.places(ride).containsAll(listOf("Uber", "Ola", "Auto", "Metro")))
        assertTrue("both halves of the name count", CategoryShelf.places(fun_).containsAll(listOf("BookMyShow", "Netflix", "Spotify")))
        assertTrue("renamed, but still the food icon", "Swiggy" in CategoryShelf.places(category(4, "Khaana", "food")))
        assertTrue("theatre isn't eating", "Swiggy" !in CategoryShelf.places(category(5, "Theatre")))
        assertEquals(emptyList<String>(), CategoryShelf.places(category(6, "Gift", "income", CategoryKind.INCOME)))
    }

    @Test fun `a short word only counts when it's the whole word`() {
        val care = CategoryShelf.places(category(12, "Personal care"))
        assertTrue("care isn't a car", "Nykaa" in care && "Shell" !in care && "Petrol" !in care)
        assertTrue("petrol isn't a pet", "Pet food" !in CategoryShelf.places(category(13, "Petrol")))
        assertTrue("cars are cars", "Shell" in CategoryShelf.places(category(14, "Cars")))
        assertTrue("Pet food" in CategoryShelf.places(category(15, "Pets")))
    }

    @Test fun `every place has a logo or a picture, and every shop is on a shelf`() {
        val ideas = CategoryShelf.ideas(emptyList())
        val offered = (ideas + listOf(food, ride, fun_, category(7, "Coffee"), category(8, "Groceries"), category(9, "Shopping"), category(10, "Snacks"), category(11, "Personal care"))).flatMap(CategoryShelf::places).toSet()
        offered.forEach { assertTrue(it, Brands.find(it) != null || EntryPictures.find(it) != null) }
        // Payment apps are how you paid, not where.
        assertEquals(emptyList<String>(), Brands.all.map { it.name } - offered - setOf("Paytm", "PhonePe", "Google Pay"))
    }

    @Test fun `the everyday, weekly and monthly ones come with their own apps and things`() {
        fun places(name: String) = CategoryShelf.places(CategoryShelf.ideas(emptyList()).single { it.name == name })
        fun offers(name: String, vararg wanted: String) = assertEquals(name, emptyList<String>(), wanted.toList() - places(name).toSet())
        offers("Milk and dairy", "Milk", "Country Delight"); offers("Auto and cab", "Auto", "Uber", "Ola", "Rapido"); offers("Quick delivery", "Blinkit", "Zepto", "Instamart")
        offers("Vegetables and fruit", "Vegetables", "Fruit", "BigBasket"); offers("Fuel", "Petrol", "CNG", "IndianOil"); offers("Movies", "BookMyShow", "PVR INOX")
        offers("Rent", "Rent"); offers("Recharge and Wi-Fi", "Recharge", "Jio", "Airtel", "Vi"); offers("Electricity and gas", "Electricity", "Gas", "Tata Power")
        offers("House help", "Maid", "Cook", "Laundry"); offers("Subscriptions", "Netflix", "Spotify"); offers("EMI and SIP", "EMI", "SIP", "Groww")
        assertTrue("no petrol in a cab", "Petrol" !in places("Auto and cab"))
        assertTrue("no couriers in ten-minute shopping", "Courier" !in places("Quick delivery") && "Courier" in places("Delivery"))
        assertTrue("no rent for the maid", "Rent" !in places("House help"))
        assertTrue("no light bill on the phone", "Electricity" !in places("Recharge and Wi-Fi") && "Jio" !in places("Electricity and gas"))
    }

    @Test fun `ideas are grouped by how often they're paid for, each once`() {
        val all = CategoryShelf.ideas(emptyList())
        val groups = CategoryShelf.grouped(all)
        assertEquals(listOf("Every day", "Every week", "Every month", "Now and then"), groups.map { it.first })
        assertEquals(all, groups.flatMap { it.second })
        assertEquals(all.map { it.name }.distinct(), all.map { it.name })
        assertEquals("a group you have all of is gone", listOf("Every week", "Every month", "Now and then"), CategoryShelf.grouped(all - groups.first().second.toSet()).map { it.first })
    }

    @Test fun `ideas leave out what you already have`() {
        val ideas = CategoryShelf.ideas(listOf(category(1, "rent")))
        assertTrue(ideas.none { it.name == "Rent" }); assertTrue(ideas.any { it.name == "Travel" })
        assertTrue(ideas.all { it.id == 0L })
    }

    @Test fun `search finds categories, brands and your own places, each once`() {
        val yours = CategoryShelf.yours(listOf(spend(1, "Sharma Dhaba", 1), spend(2, "ZOMATO ORDER", 1), spend(3, "Zomato", 1)))
        assertEquals(listOf("Zomato", "Sharma Dhaba"), yours[1])
        val mine = listOf(food, ride, fun_)
        val ideas = CategoryShelf.ideas(mine)
        fun names(q: String) = CategoryShelf.search(q, mine, ideas, yours).map { it.place.ifEmpty { it.category.name } }
        assertEquals("Transport", names("tran").first())
        assertEquals(listOf("Zomato"), names("zoma"))
        assertEquals(listOf("Sharma Dhaba"), names("dhaba"))
        // Not in a category of yours yet, so it brings its own.
        assertEquals("Travel", CategoryShelf.search("irctc", mine, ideas, yours).single().category.name)
        assertEquals(emptyList<String>(), names("  "))
    }
}

class QuickPicksTest {
    private fun category(id: Long, name: String) = CategoryEntity(id = id, name = name, icon = "other", color = "peach", kind = CategoryKind.EXPENSE, sortOrder = id.toInt())
    private fun spend(id: Long, merchant: String, categoryId: Long?) = TransactionEntity(id = id, type = TxType.EXPENSE, amount = rupees(100), accountId = 1, categoryId = categoryId, merchant = merchant, occurredAt = id)
    private val categories = (1L..6L).map { category(it, "C$it") }
    private fun names(vararg spends: TransactionEntity) = QuickPicks.of(spends.toList(), categories).map { it.place.ifEmpty { it.category.name } }

    @Test fun `what you use most comes first, then your first categories`() {
        assertEquals(listOf("C1", "C2", "C3", "C4"), names())
        assertEquals(listOf("Auto", "Zomato", "C1", "C2"), names(spend(1, "Zomato", 1), spend(2, "auto", 2), spend(3, "Auto", 2)))
    }

    @Test fun `a shop without a picture counts towards its category`() {
        assertEquals(listOf("C5", "C1", "C2", "C3"), names(spend(1, "Sharma Stores", 5), spend(2, "Gupta General", 5), spend(3, "", 99)))
    }
}
