package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The picture follows the words: what an entry says it was decides its icon. */
class EntryPicturesTest {
    @Test fun `everyday words get their own picture`() {
        mapOf("Auto" to "🛺", "Chai with Ravi" to "🍵", "petrol" to "⛽", "Doctor visit" to "🩺", "Haircut" to "💇", "House rent, Dec" to "🏠", "Dinner" to "🍽️")
            .forEach { (text, picture) -> assertEquals(text, picture, EntryPictures.find(text)) }
    }

    @Test fun `Hindi and Hinglish words work too`() {
        mapOf("चाय" to "🍵", "sabzi" to "🥦", "बिजली का बिल" to "💡", "दवाई" to "💊", "doodh" to "🥛").forEach { (text, picture) -> assertEquals(text, picture, EntryPictures.find(text)) }
    }

    @Test fun `the longer name wins`() {
        assertEquals("💧", EntryPictures.find("Water bill"))
        assertEquals("🎂", EntryPictures.find("Birthday cake"))
        assertEquals("🏍️", EntryPictures.find("Bike service"))
    }

    @Test fun `words inside other words don't count`() {
        listOf("Steak house", "Automation", "Business", "Carpet", "Ravi Kumar", "Transport", "", null).forEach { assertNull(it, EntryPictures.find(it)) }
    }

    @Test fun `no word is listed twice`() {
        val words = EntryPictures.all.map { it.first }
        assertEquals(words.groupBy { it }.filter { it.value.size > 1 }.keys, emptySet<String>())
    }
}
