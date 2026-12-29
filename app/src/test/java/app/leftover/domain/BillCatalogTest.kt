package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillCatalogTest {
    @Test fun `no name is listed twice`() = assertEquals(BillCatalog.all.size, BillCatalog.all.map { it.name.lowercase() }.toSet().size)

    @Test fun `the first page is twelve things from the catalog`() {
        assertEquals(12, BillCatalog.popular.size)
        assertTrue(BillCatalog.all.containsAll(BillCatalog.popular))
    }

    @Test fun `everything is either a brand or has an icon`() =
        BillCatalog.all.forEach { assertTrue(it.name, it.icon.isNotEmpty() || Brands.find(it.name) != null) }

    @Test fun `names fit the name field`() = BillCatalog.all.forEach { assertTrue(it.name, it.name.length <= BillDrafts.MAX_NAME) }

    @Test fun `search finds a name by any word, or a whole group`() {
        assertEquals(listOf("Rent"), BillCatalog.search("ren").flatMap { it.second }.map { it.name })
        assertEquals(listOf("YouTube Premium", "YouTube Music"), BillCatalog.search("you").flatMap { it.second }.map { it.name })
        assertEquals(BillCatalog.groups.first { it.first == "Home" }.second, BillCatalog.search("home").single().second)
        assertEquals(BillCatalog.groups, BillCatalog.search("  "))
        assertTrue(BillCatalog.search("zzz").isEmpty())
    }

    @Test fun `what you already pay for isn't offered again`() {
        assertEquals(BillCatalog.popular, BillCatalog.notTracked(emptyList()))
        val left = BillCatalog.notTracked(listOf("netflix", "Hotstar", " Rent ", "Dabba")).map { it.name }
        assertEquals(BillCatalog.popular.map { it.name } - setOf("Netflix", "JioHotstar", "Rent"), left)
    }

    @Test fun `your own bill keeps the name you gave it`() = assertEquals(BillIdea("Dabba"), BillCatalog.find(" Dabba "))
}
