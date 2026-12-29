package app.leftover.ui.components

import androidx.compose.ui.graphics.vector.PathParser
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.domain.Buddy
import app.leftover.domain.BuddyShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Every character can be drawn: its shapes parse and stay on their square, and it has a face, two arms and two feet. */
@RunWith(AndroidJUnit4::class)
class BuddyArtTest {
    @Test fun everyCharacterIsWhole() {
        assertTrue(Buddy.entries.size >= 30)
        Buddy.entries.forEach { buddy ->
            val art = BuddyArt.of(buddy)
            assertEquals(buddy.label, 2, art.feet.size)
            assertEquals(buddy.label, 2, art.cheeks.size)
            assertTrue(buddy.label, art.body.size >= 2)
            (art.feet + art.body + art.cheeks).forEach { piece ->
                val box = PathParser().parsePathString(piece.path).toPath().getBounds()
                assertFalse("${buddy.label}: ${piece.path}", box.isEmpty && piece.line == 0f)
                assertTrue("${buddy.label} leaves its square: ${piece.path}", box.left >= -4f && box.right <= 104f && box.top >= -4f && box.bottom <= 104f)
            }
            assertTrue(buddy.label, art.leftEye < art.rightEye && art.eyeY < art.mouthY && art.leftArm < art.rightArm)
        }
    }

    @Test fun namesAreUniqueAndEveryShelfHasSomeone() {
        assertEquals(Buddy.entries.size, Buddy.entries.map { it.label }.toSet().size)
        assertEquals(Buddy.entries.size, Buddy.entries.map { it.about }.toSet().size)
        BuddyShelf.entries.forEach { shelf -> assertTrue(shelf.label, Buddy.entries.any { it.shelf == shelf }) }
    }
}
