package app.leftover

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.leftover.data.db.DatabaseEncryption
import app.leftover.data.db.LeftoverDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** On a real phone: an older, plain database becomes an encrypted one with every row kept, and Room can open it. */
@RunWith(AndroidJUnit4::class)
class DatabaseEncryptionOnPhoneTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val name = "encryption-test.db"
    private lateinit var file: File

    @Before fun clean() {
        file = context.getDatabasePath(name)
        context.deleteDatabase(name)
        File(file.parentFile, "encryption-test-plain.db").delete()
        File(file.parentFile, "encryption-test-encrypting.db").delete()
    }

    @After fun tidy() { context.deleteDatabase(name) }

    @Test fun aPlainDatabaseIsEncryptedWithEveryRowKept() = runBlocking {
        // An older app version's file: a plain Room database with one account and two entries.
        Room.databaseBuilder(context, LeftoverDatabase::class.java, name).build().apply {
            accounts().insert(app.leftover.data.db.AccountEntity(name = "HDFC", type = app.leftover.data.db.AccountType.BANK, openingBalance = 100_000, includeInLeft = true))
            transactions().insert(app.leftover.data.db.TransactionEntity(type = app.leftover.data.db.TxType.EXPENSE, amount = 12_000, accountId = 1, occurredAt = 1))
            transactions().insert(app.leftover.data.db.TransactionEntity(type = app.leftover.data.db.TxType.EXPENSE, amount = 30_000, accountId = 1, occurredAt = 2))
            close()
        }
        assertTrue(DatabaseEncryption.isPlain(file))

        val passphrase = DatabaseEncryption.passphrase(context)
        DatabaseEncryption.prepare(file, passphrase)
        assertFalse("the file on disk is no longer readable SQLite", DatabaseEncryption.isPlain(file))
        assertFalse(File(file.parentFile, "encryption-test-plain.db").exists())
        val plainOpen = runCatching { SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { it.rawQuery("SELECT COUNT(*) FROM transactions", null).use { c -> c.moveToFirst() } } }
        assertTrue("plain SQLite can't read it", plainOpen.isFailure)

        val db = Room.databaseBuilder(context, LeftoverDatabase::class.java, name)
            .openHelperFactory(net.zetetic.database.sqlcipher.SupportOpenHelperFactory(passphrase)).build()
        assertEquals(listOf(12_000L, 30_000L), db.transactions().all().map { it.amount }.sorted())
        assertEquals("HDFC", db.accounts().all().single().name)
        db.close()

        // Running again is a no-op on an encrypted file.
        DatabaseEncryption.prepare(file, passphrase)
        assertFalse(DatabaseEncryption.isPlain(file))
    }

    @Test fun theSamePassphraseComesBackEveryTime() {
        assertTrue(DatabaseEncryption.passphrase(context).contentEquals(DatabaseEncryption.passphrase(context)))
    }
}
