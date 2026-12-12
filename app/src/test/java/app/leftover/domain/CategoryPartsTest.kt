package app.leftover.domain

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryPartsTest {
    private fun tx(amount: Long = 100_000, type: TxType = TxType.EXPENSE, partOf: Long? = null, splitOthers: Long = 0) =
        TransactionEntity(id = 7, type = type, amount = amount, accountId = 1, occurredAt = 0, partOf = partOf, splitOthers = splitOthers)

    @Test fun `parts that add up can be saved`() =
        assertNull(CategoryParts.problem(100_000, listOf(CategoryPart(1, 60_000), CategoryPart(2, 40_000))))

    @Test fun `parts that fall short or go over say by how much`() {
        assertEquals("₹100 still to place", CategoryParts.problem(100_000, listOf(CategoryPart(1, 60_000), CategoryPart(2, 30_000))))
        assertEquals("₹50 more than was paid", CategoryParts.problem(100_000, listOf(CategoryPart(1, 60_000), CategoryPart(2, 45_000))))
    }

    @Test fun `every part needs a category, an amount, and there must be two`() {
        assertEquals("Pick a category for every part", CategoryParts.problem(100_000, listOf(CategoryPart(1, 60_000), CategoryPart(null, 40_000))))
        assertEquals("Every part needs an amount", CategoryParts.problem(100_000, listOf(CategoryPart(1, 100_000), CategoryPart(2, 0))))
        assertEquals("Add at least two parts", CategoryParts.problem(100_000, listOf(CategoryPart(1, 100_000))))
    }

    @Test fun `only plain expenses and income can be divided`() {
        assertTrue(CategoryParts.canDivide(tx(), linkedToFriends = false))
        assertTrue(CategoryParts.canDivide(tx(type = TxType.INCOME), linkedToFriends = false))
        assertFalse(CategoryParts.canDivide(tx(type = TxType.TRANSFER), linkedToFriends = false))
        assertFalse(CategoryParts.canDivide(tx(partOf = 7), linkedToFriends = false))
        assertFalse(CategoryParts.canDivide(tx(splitOthers = 500), linkedToFriends = false))
        assertFalse(CategoryParts.canDivide(tx(), linkedToFriends = true))
    }

    @Test fun `rupees typed with or without paise`() {
        assertEquals(12_000L, CategoryParts.parseRupees("120"))
        assertEquals(12_050L, CategoryParts.parseRupees("120.5"))
        assertEquals(12_005L, CategoryParts.parseRupees(" 120.05 "))
        assertNull(CategoryParts.parseRupees("12a"))
        assertNull(CategoryParts.parseRupees("1.234"))
        assertEquals("120", CategoryParts.plain(12_000))
        assertEquals("120.05", CategoryParts.plain(12_005))
    }
}
