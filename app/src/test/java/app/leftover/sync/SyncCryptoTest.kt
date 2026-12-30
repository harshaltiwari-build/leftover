package app.leftover.sync

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncCryptoTest {
    /** Worked out by the web app (web/test/sync.test.ts has the same two). If these differ, neither can open the other's entries. */
    @Test fun `gives exactly what the web app gives`() {
        assertEquals("SGasle6Hh3DiT-03ZYsJpxgWjd4BzzhEsDpu288GRTg", SyncCrypto.lockOf("Asha@Example.test", "नमस्ते chai 42").auth)
        assertEquals("Aek4m7jAnd5oOasFa2-jdwMevlzJCBjoMW7GogW2SsU", SyncCrypto.nameOf(SyncCrypto.keysOf(ByteArray(32) { it.toByte() }), "bills", "x"))
    }
    @Test fun `opens what it locked, and nothing else does`() {
        val raw = ByteArray(32) { 7 }; val right = SyncCrypto.lockOf("a@b.co", "one two three", iterations = 5); val vault = SyncCrypto.lock(raw, right)
        assertArrayEquals(raw, SyncCrypto.unlock(vault, right))
        assertThrows(WrongPassword::class.java) { SyncCrypto.unlock(vault, SyncCrypto.lockOf("a@b.co", "one two four", iterations = 5)) }
        val k = SyncCrypto.keysOf(raw); val name = SyncCrypto.nameOf(k, "bills", "x"); val blob = SyncCrypto.seal(k, name, "{\"n\":\"चाय ₹20\"}")
        assertEquals("{\"n\":\"चाय ₹20\"}", SyncCrypto.open(k, name, blob)); assertNotEquals(blob, SyncCrypto.seal(k, name, "{\"n\":\"चाय ₹20\"}"))
        assertThrows(Exception::class.java) { SyncCrypto.open(k, SyncCrypto.nameOf(k, "bills", "y"), blob) }
    }
    @Test fun `a code read off paper works however it is typed`() {
        val code = SyncCrypto.newCode(); assertTrue(Regex("([0-9A-HJKMNP-TV-Z]{5}-){4}[0-9A-HJKMNP-TV-Z]{5}").matches(code))
        assertEquals(SyncCrypto.tidyCode(code), SyncCrypto.tidyCode(" " + code.lowercase().replace("-", " ").replace('0', 'o').replace('1', 'l')))
    }
}
