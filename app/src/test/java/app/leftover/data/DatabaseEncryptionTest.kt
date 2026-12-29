package app.leftover.data

import app.leftover.data.db.DatabaseEncryption
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DatabaseEncryptionTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun `a plain SQLite header is recognised, anything else is not`() {
        val plain = folder.newFile("a.db").apply { writeBytes("SQLite format 3\u0000".toByteArray() + ByteArray(100)) }
        val encrypted = folder.newFile("b.db").apply { writeBytes(ByteArray(116) { (it * 37).toByte() }) }
        val short = folder.newFile("c.db").apply { writeBytes("SQLite".toByteArray()) }
        assertTrue(DatabaseEncryption.isPlain(plain))
        assertFalse(DatabaseEncryption.isPlain(encrypted))
        assertFalse(DatabaseEncryption.isPlain(short))
        assertFalse(DatabaseEncryption.isPlain(folder.root.resolve("missing.db")))
    }
}
