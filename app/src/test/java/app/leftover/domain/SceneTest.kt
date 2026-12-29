package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SceneTest {
    @Test fun `everyone has somewhere to turn up`() {
        // Penny is who you start with, on Today and in the tips.
        assertEquals(setOf(Buddy.PENNY), Buddy.entries.toSet() - Scene.entries.map { it.buddy }.toSet())
    }

    @Test fun `the one that suits the page comes, or yours when the others stay home`() {
        val mine = BuddyChoice(Buddy.LADDU)
        assertEquals(Buddy.GHADI, mine.at(Scene.BILLS))
        assertEquals(Buddy.LADDU, mine.copy(others = false).at(Scene.BILLS))
    }

    @Test fun `nobody comes once characters are off`() {
        Scene.entries.forEach {
            assertNull(BuddyChoice(null).at(it))
            assertNull(BuddyChoice(onEmptyPages = false).at(it))
        }
    }
}
