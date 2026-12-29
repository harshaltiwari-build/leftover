package app.leftover.ui.components

import androidx.compose.ui.graphics.vector.addPathNodes
import app.leftover.domain.Brands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BrandLogosTest {
    @Test fun `every logo belongs to a brand and can be drawn`() {
        val keys = Brands.all.map { it.key }.toSet()
        BrandLogos.paths.forEach { (key, path) ->
            assertTrue(key, key in keys)
            assertTrue(key, addPathNodes(path).size > 2)
        }
    }

    /** SVG lets an arc's two flags run into the next number ("0 01.5"). Compose reads that as one number and garbles the logo. */
    @Test fun `arc flags stand on their own`() {
        val number = Regex("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)")
        BrandLogos.paths.forEach { (key, path) ->
            Regex("[aA]([^a-zA-Z]*)").findAll(path).forEach { arc ->
                val parts = number.findAll(arc.groupValues[1]).map { it.value }.toList()
                assertEquals(key, 0, parts.size % 7)
                parts.forEachIndexed { i, part -> if (i % 7 == 3 || i % 7 == 4) assertTrue(key, part == "0" || part == "1") }
            }
        }
    }

    @Test fun `every full-colour logo belongs to a brand, has its file and is credited`() {
        val brands = Brands.all.associateBy { it.key }
        val credits = File("../docs/LOGO_CREDITS.md").readText()
        BrandPictures.ids.keys.forEach { key ->
            assertTrue(key, key in brands)
            assertTrue(key, File("src/main/res/drawable-nodpi/brand_$key.webp").length() > 100)
            assertTrue(key, "| ${brands.getValue(key).name} |" in credits)
        }
        assertEquals(BrandPictures.ids.keys.map { "brand_$it.webp" }.sorted(), File("src/main/res/drawable-nodpi").list()!!.filter { it.startsWith("brand_") }.sorted())
        assertTrue(BrandPictures.ids.keys.containsAll(BrandPictures.onWhite))
        assertTrue("one logo per brand", (BrandPictures.ids.keys intersect BrandLogos.paths.keys).isEmpty())
    }
}
