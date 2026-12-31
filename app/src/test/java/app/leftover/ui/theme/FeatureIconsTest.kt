package app.leftover.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every feature gets its own icon: none missing, none falling back to "Other", no two in one place looking the same. */
class FeatureIconsTest {
    private fun assertDistinct(group: String, icons: Map<String, androidx.compose.ui.graphics.vector.ImageVector>, expected: List<String>) {
        assertEquals("$group labels", expected, icons.keys.toList())
        assertTrue("$group falls back to Other: $icons", icons.values.none { it.name == LeftoverIcons.Other.name })
        val names = icons.values.map { it.name }
        assertEquals("$group repeats an icon: $names", names.size, names.toSet().size)
    }

    @Test fun `tab bar`() = assertDistinct("tabs", FeatureIcons.tabs, listOf("Today", "Money", "Plan", "People"))

    @Test fun `plan sections`() = assertDistinct("plan", FeatureIcons.planTabs, listOf("Budgets", "Goals", "Bills"))

    @Test fun `profile money rhythm`() = assertDistinct("rhythm", FeatureIcons.rhythm, listOf("Payday", "Comes in", "Bills and EMIs", "Spending budget", "Saving"))

    @Test fun `settings rows`() = assertDistinct(
        "settings", FeatureIcons.settings,
        listOf(
            "Payday and income", "Theme", "Colours", "Characters", "Notifications", "Voice language", "App lock", "Hide balance", "Permissions",
            "Sync", "Web app", "Rules and other apps", "Payment screenshots", "Storage and backup", "Bring in your history", "Delete all data", "How Leftover works", "Website and updates", "About Leftover",
        ),
    )

    @Test fun `settings tiles`() = assertDistinct(
        "tiles", FeatureIcons.settingsTiles, listOf("Accounts", "Recurring", "Goals", "Categories", "Reports", "Trips"),
    )

    @Test fun `every bill in the catalog has a logo or an icon of its own`() {
        val plain = app.leftover.domain.BillCatalog.all.filter { app.leftover.domain.Brands.find(it.name) == null }
        plain.forEach { assertNotEquals(it.name, LeftoverIcons.Other.name, LeftoverIcons.forKey(it.icon).name) }
        assertEquals(plain.size, plain.map { LeftoverIcons.forKey(it.icon).name }.toSet().size)
    }

    @Test fun `savings no longer draws the same target as Plan`() {
        assertNotEquals(LeftoverIcons.Target.name, LeftoverIcons.Savings.name)
        assertNotEquals(LeftoverIcons.Target.root.toString(), LeftoverIcons.Savings.root.toString())
    }

    @Test fun `every built-in category key has its own icon`() {
        listOf("food", "coffee", "groceries", "transport", "shopping", "snacks", "fun", "personal", "income", "savings", "bolt", "wifi", "phone", "tv", "music", "gym", "home")
            .forEach { assertNotEquals(it, LeftoverIcons.Other.name, LeftoverIcons.forKey(it).name) }
    }

    @Test fun `a new category gets an icon guessed from its name`() {
        assertEquals("coffee", LeftoverIcons.guessKey("Chai and coffee"))
        assertEquals("transport", LeftoverIcons.guessKey("Uber / Ola"))
        assertEquals("bolt", LeftoverIcons.guessKey("Electricity"))
        assertEquals("other", LeftoverIcons.guessKey("Stuff"))
    }

    @Test fun `every tab has a filled icon for when it is open`() {
        FeatureIcons.tabs.forEach { (label, icon) -> assertNotEquals(label, icon.name, FeatureIcons.tabsSolid.getValue(label).name) }
    }

    @Test fun `every category key that has an icon has its own emoji`() {
        val keys = listOf("food", "coffee", "groceries", "transport", "shopping", "fun", "personal", "snacks", "transfer", "moneyback", "income", "refund", "bank", "cash", "card", "gym", "tv", "music", "phone", "bolt", "wifi", "home", "calendar", "savings", "receipt", "flame", "building", "bottle", "newspaper", "cap", "drop", "person", "trend", "shield", "other")
        assertEquals(keys.size, keys.map(CategoryEmoji::forKey).toSet().size)
    }
}
