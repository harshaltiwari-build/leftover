package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class BrandsTest {
    @Test fun `it finds the brand inside a bank's or a person's wording`() {
        assertEquals("Netflix", Brands.find("NETFLIX.COM Mumbai".replace(".COM", " COM"))?.name)
        assertEquals("Swiggy", Brands.find("Swiggy order")?.name)
        assertEquals("McDonald's", Brands.find("McDonald’s, Andheri")?.name)
        assertEquals("BookMyShow", Brands.find("Book My Show")?.name)
    }

    @Test fun `the longer name wins`() {
        assertEquals("Uber Eats", Brands.find("Uber Eats dinner")?.name)
        assertEquals("Instamart", Brands.find("Swiggy Instamart")?.name)
        assertEquals("YouTube Music", Brands.find("YouTube Music")?.name)
        assertEquals("JioHotstar", Brands.find("Jio Hotstar")?.name)
    }

    @Test fun `ordinary words are not brands`() {
        listOf("Olive oil", "Chola bhature", "Zoomed in", "Visage salon", "Coffee", "Rent", "", null).forEach { assertNull(it, Brands.find(it)) }
    }

    @Test fun `a brand picked by name is found again by that name`() {
        Brands.all.forEach { assertEquals(it.name, it.key, Brands.find(it.name)?.key) }
        assertEquals("netflix", Brands.ofIcon("brand:netflix")?.key); assertNull(Brands.ofIcon("tv"))
    }

    @Test fun `keys are unique and the manifest lists exactly the apps that are looked up`() {
        assertEquals(Brands.all.size, Brands.all.map { it.key }.toSet().size)
        val listed = Regex("<package android:name=\"([^\"]+)\"").findAll(File("src/main/AndroidManifest.xml").readText()).map { it.groupValues[1] }.toList()
        assertEquals(Brands.all.mapNotNull { it.app }, listed)
    }
}
