package app.leftover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPasswordTest {
    @Test fun `long and unusual is good`() { assertNull(SyncPassword.problem("river lamp seven", "asha@example.test")); assertNull(SyncPassword.problem("नमस्ते chai 42")) }
    @Test fun `short, repeated, common or your own name is not`() = listOf("short", "aaaaaaaaaaaaa", "1234567890123", "password12345", "Leftover2026!", "ashasharma-99").forEach { assertNotNull(it, SyncPassword.problem(it, "ashasharma@example.test")) }
    @Test fun `addresses and codes`() {
        assertTrue(SyncPassword.isEmail(" a@b.co ")); assertFalse(SyncPassword.isEmail("a@b")); assertFalse(SyncPassword.isEmail("a b@c.de"))
        assertTrue(SyncPassword.isCode("ABCDE-12345-FGHJK-67890-MNPQR")); assertFalse(SyncPassword.isCode("ABCDE-12345"))
    }
    @Test fun `how long ago`() { val now = 10L * 86_400_000; assertEquals(listOf("just now", "5 min ago", "3 h ago", "yesterday", "4 days ago"), listOf(10_000L, 300_000L, 3 * 3_600_000L, 30 * 3_600_000L, 4 * 86_400_000L).map { SyncPassword.ago(now - it, now) }) }
}
