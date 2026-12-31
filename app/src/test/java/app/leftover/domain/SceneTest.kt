package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SceneTest {
    @Test fun `everyone has somewhere to turn up`() {
        assertEquals(emptySet<Buddy>(), Buddy.entries.toSet() - Scene.entries.map { it.buddy }.toSet())
    }

    @Test fun `no two pages have the same one beside their title`() {
        val pages = Scene.entries.filter { it.page }
        assertEquals(emptyList<Scene>(), pages.filter { page -> pages.count { it.buddy == page.buddy } > 1 })
    }

    @Test fun `the page's own one looks over the edge, or yours`() {
        val mine = BuddyChoice(Buddy.LADDU)
        assertEquals(Buddy.NAKSHA, mine.peekingAt(Scene.PLAN))
        assertEquals(Buddy.LADDU, mine.peekingAt(null))
        assertEquals(Buddy.LADDU, mine.copy(others = false).peekingAt(Scene.PLAN))
        assertNull(mine.copy(peeks = false).peekingAt(Scene.PLAN))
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
