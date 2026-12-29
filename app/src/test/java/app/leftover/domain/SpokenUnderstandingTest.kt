package app.leftover.domain

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.DefaultCategories
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What voice works out beyond the price: the category, the account, and corrections said afterwards. */
class SpokenUnderstandingTest {
    private val categories = DefaultCategories.all.mapIndexed { i, c -> c.copy(id = i + 1L) }
    private fun account(id: Long, name: String, type: AccountType) = AccountEntity(id, name, type, 0, true, null, false, id)
    private val accounts = listOf(account(1, "HDFC", AccountType.BANK), account(2, "Cash", AccountType.CASH), account(3, "ICICI credit card", AccountType.CARD), account(4, "HDFC Regalia card", AccountType.CARD))

    // ---- category ----

    private fun guess(title: String, history: List<TransactionEntity> = emptyList(), mine: List<CategoryEntity> = categories) = CategoryGuess.of(title, false, mine, history)!!.let { it.category.name to it.sure }

    @Test fun shopsAndEverydayThingsFindTheirCategory() {
        for ((title, category) in listOf(
            "Zomato" to "Eating out", "Pizza" to "Eating out", "Chai" to "Coffee", "Blue Tokai" to "Coffee", "Doodh" to "Groceries", "Dmart" to "Groceries", "Auto" to "Transport", "Petrol" to "Transport", "Rapido" to "Transport",
            "Flight" to "Transport", "Shoes" to "Shopping", "Zudio" to "Shopping", "Nykaa" to "Personal care", "Haircut" to "Personal care", "Medicine" to "Personal care", "Netflix" to "Fun & subscriptions", "Movie" to "Fun & subscriptions",
            "Ice Cream" to "Snacks", "Samosa" to "Snacks",
        )) assertEquals(title, category to true, guess(title))
    }

    @Test fun aCloserCategoryOfYoursIsPreferred() {
        val mine = categories + listOf("Rent and home", "Fuel", "Health", "Bills").mapIndexed { i, n -> CategoryEntity(id = 50L + i, name = n, icon = "other", color = "grey", kind = CategoryKind.EXPENSE) }
        assertEquals("Fuel" to true, guess("Petrol", mine = mine))
        assertEquals("Health" to true, guess("Medicine", mine = mine))
        assertEquals("Rent and home" to true, guess("Rent", mine = mine))
        assertEquals("Bills" to true, guess("Airtel", mine = mine))
    }

    @Test fun theNewCategoriesAreFoundOnceYouHaveThem() {
        val mine = categories + CategoryShelf.ideas(categories).filter { it.name != "Delivery" }.mapIndexed { i, c -> c.copy(id = 50L + i) }
        for ((title, category) in listOf(
            "Doodh" to "Milk and dairy", "Country Delight" to "Milk and dairy", "Auto" to "Auto and cab", "Rapido" to "Auto and cab", "Blinkit" to "Quick delivery", "Zepto order" to "Quick delivery",
            "Sabzi" to "Vegetables and fruit", "Petrol" to "Fuel", "Movie" to "Movies", "Rent" to "Rent", "Jio" to "Recharge and Wi-Fi", "Recharge" to "Recharge and Wi-Fi", "Bijli" to "Electricity and gas",
            "Maid" to "House help", "Dhobi" to "House help", "Netflix" to "Subscriptions", "Dmart" to "Groceries",
        )) assertEquals(title, category to true, guess(title, mine = mine))
        assertEquals("a courier isn't ten-minute shopping", "Other" to false, guess("Courier", mine = mine))
    }

    @Test fun nothingToGoOnIsMarkedAsAGuess() {
        assertEquals("Other" to false, guess("Hello"))
        assertEquals("Other" to false, guess(""))
        assertEquals("Other income" to false, CategoryGuess.of("Hello", true, categories, emptyList())!!.let { it.category.name to it.sure })
    }

    @Test fun whatYouChoseLastTimeWins() {
        val snacks = categories.first { it.name == "Snacks" }.id; val food = categories.first { it.name == "Eating out" }.id
        fun spend(name: String, category: Long, at: Long) = TransactionEntity(type = TxType.EXPENSE, amount = 100, accountId = 1, categoryId = category, merchant = name, occurredAt = at)
        val history = listOf(spend("chai", food, 1), spend("Chai", snacks, 5), spend("Zomato order", snacks, 2))
        assertEquals("Snacks" to true, guess("Chai", history))
        assertEquals("Snacks" to true, guess("Zomato", history))
        // A hidden category isn't brought back.
        assertEquals("Coffee" to true, guess("Chai", history, categories.map { if (it.id == snacks) it.copy(hidden = true) else it }))
    }

    @Test fun everyBrandAndPictureNamedHereExists() {
        CategoryGuess.byBrand.keys.forEach { Brands.of(it) }
        val pictures = EntryPictures.all.map { it.second }.toSet()
        assertEquals(emptySet<String>(), CategoryGuess.byPicture.keys - pictures)
        assertTrue((CategoryGuess.byBrand.values + CategoryGuess.byPicture.values).all { it in CategoryGuess.names })
    }

    // ---- account ----

    private fun parse(text: String) = VoiceParser.parse(text, categories, accounts)
    private fun said(text: String) = parse(text).let { Triple(it.title, it.amount, it.accountId) }

    @Test fun theAccountIsHeardAndLeftOutOfTheName() {
        assertEquals(Triple("Auto", rupees(120), 2L), said("auto 120 cash"))
        assertEquals(Triple("Auto", rupees(120), 2L), said("auto 120 paid in cash"))
        assertEquals(Triple("Dinner", rupees(840), 1L), said("dinner 840 from HDFC"))
        assertEquals(Triple("Dinner", rupees(840), 1L), said("dinner 840 hdfc bank se"))
        assertEquals(Triple("Shoes", rupees(2000), 4L), said("shoes 2000 on my hdfc credit card"))
        assertEquals(Triple("Shoes", rupees(2000), 4L), said("shoes 2000 regalia"))
        assertEquals(Triple("Shoes", rupees(2000), 3L), said("shoes 2000 by ICICI card"))
        assertEquals(Triple("Chai", rupees(40), 2L), said("चाय ४० रुपये कैश"))
        assertEquals("Blue Tokai", parse("Spent 180 on coffee at Blue Tokai with cash").merchant)
        assertEquals(Triple("Client", rupees(6500), 1L), said("got 6500 from client in hdfc"))
    }

    @Test fun wordsThatOnlySoundLikeAnAccountAreLeftAlone() {
        assertNull(parse("birthday card 50").accountId)
        assertNull(parse("metro card 200").accountId)
        assertNull(parse("hdfc loan 5000").accountId)
        assertNull(parse("credit card bill 5000").accountId)
        assertNull(parse("dinner 840").accountId)
        // Two cards: "card" alone doesn't say which.
        assertNull(parse("dinner 840 by card").accountId)
        assertEquals(3L, VoiceParser.parse("dinner 840 by card", categories, accounts.take(3)).accountId)
        assertNull(VoiceParser.parse("amazon 500", categories, listOf(account(9, "Amazon Pay card", AccountType.CARD))).accountId)
    }

    private fun all(text: String) = VoiceParser.parseAll(text, categories, accounts).map { Triple(it.title, it.amount, it.accountId) }

    @Test fun eachEntryKeepsItsOwnAccount() {
        assertEquals(listOf(Triple("Dinner", rupees(840), 1L), Triple("Auto", rupees(120), 2L)), all("dinner 840 hdfc, auto 120 cash"))
        assertEquals(listOf(Triple("Chai", rupees(30), 2L), Triple("Auto", rupees(120), null)), all("chai 30 cash auto 120"))
        assertEquals(listOf(Triple("Chai", rupees(30), null), Triple("Auto", rupees(120), 2L)), all("chai 30 auto 120 cash"))
        assertEquals(listOf(Triple("Chai", rupees(30), 2L), Triple("Auto", rupees(120), 2L)), all("chai 30, auto 120, all cash"))
    }

    // ---- corrections ----

    private val two = listOf(SpokenFixes.Entry("Chai", "Coffee"), SpokenFixes.Entry("Auto", "Transport"))
    private fun fix(text: String, entries: List<SpokenFixes.Entry> = two) = SpokenFixes.parse(text, entries, categories, accounts)

    /** Found on the phone: "entry three" was written down as "entry tree" and became the entry's name. */
    @Test fun aMisheardEntryNumberNeverBecomesTheName() {
        val three = two + SpokenFixes.Entry("Petrol", "Transport")
        assertEquals(SpokenFix(listOf(2), amount = rupees(50)), fix("entry tree 50 rupees", three))
        assertEquals(SpokenFix(listOf(0), amount = rupees(50)), fix("entry won 50"))
        assertEquals(SpokenFix(listOf(0), amount = rupees(50)), fix("entry blue 50 rupees", two.take(1)))
        assertEquals(null, fix("entry blue 50 rupees"))
        assertEquals(null, fix("entry tree 50 rupees", two.take(1)))
    }

    @Test fun anEntryIsFixedByItsNumber() {
        assertEquals(SpokenFix(listOf(0), amount = rupees(10)), fix("sorry, entry one, ten rupees"))
        assertEquals(SpokenFix(listOf(0), amount = rupees(10)), fix("Sorry entry 1 ₹10"))
        assertEquals(SpokenFix(listOf(1), amount = rupees(150)), fix("entry two should be 150"))
        assertEquals(SpokenFix(listOf(1), amount = rupees(150)), fix("entry to 150"))
        assertEquals(SpokenFix(listOf(1), amount = rupees(150)), fix("the second one was 150 not 120"))
        assertEquals(SpokenFix(listOf(1), accountId = 2), fix("last one cash"))
        assertEquals(SpokenFix(listOf(0), daysAgo = 1), fix("entry one yesterday"))
        assertEquals(SpokenFix(listOf(1), amount = rupees(50)), fix("dusra pachas rupaye"))
        // Speech ran the two numbers together.
        assertEquals(SpokenFix(listOf(0), amount = rupees(10)), fix("entry 110"))
    }

    @Test fun orByItsName() {
        assertEquals(SpokenFix(listOf(1), amount = rupees(150)), fix("auto was 150"))
        assertEquals(SpokenFix(listOf(0), amount = rupees(40)), fix("no, chai 40"))
        assertEquals(SpokenFix(listOf(0, 1), accountId = 2), fix("all cash"))
    }

    @Test fun whatItWasCanChangeToo() {
        val petrol = fix("entry two was petrol")!!
        assertEquals(listOf(1), petrol.entries); assertEquals("Petrol", petrol.title); assertEquals("Transport", petrol.category?.name); assertNull(petrol.amount)
        val group = fix("entry two groceries")!!
        assertNull(group.title); assertEquals("Groceries", group.category?.name)
    }

    @Test fun entriesCanBeTakenOut() {
        assertEquals(SpokenFix(listOf(1), remove = true), fix("remove entry two"))
        assertEquals(SpokenFix(listOf(0), remove = true), fix("delete the chai"))
    }

    @Test fun oneEntryNeedsNoNumber() {
        assertEquals(SpokenFix(listOf(0), amount = rupees(150)), fix("make it 150", two.take(1)))
        assertEquals(SpokenFix(listOf(0), accountId = 2), fix("cash", two.take(1)))
    }

    @Test fun anythingUnclearChangesNothing() {
        assertNull(fix("150"))
        assertNull(fix("entry five 200"))
        assertNull(fix("entry one"))
        assertNull(fix("umm"))
    }
}
