package app.leftover.data.db

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The database file is encrypted with SQLCipher (AES-256). Its passphrase is 32 random bytes made on this phone, stored
 * only wrapped by a key that never leaves Android Keystore, so the file is unreadable if it's copied off the phone.
 * The app has allowBackup="false", so the wrapped passphrase and the file are never restored without each other.
 */
object DatabaseEncryption {
    const val NAME = "leftover.db"
    private const val ALIAS = "leftover_db_wrap"
    private const val PREFS = "db_key"
    private const val WRAPPED = "wrapped"
    private val PLAIN_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /** Robolectric has neither Keystore nor the SQLCipher library; JVM tests use the plain in-memory database. */
    val available: Boolean get() = Build.FINGERPRINT != "robolectric"

    /** Whether [file] is an ordinary, unencrypted SQLite file. */
    fun isPlain(file: File): Boolean {
        if (!file.exists() || file.length() < PLAIN_HEADER.size) return false
        val head = ByteArray(PLAIN_HEADER.size)
        file.inputStream().use { if (it.read(head) != head.size) return false }
        return head.contentEquals(PLAIN_HEADER)
    }

    /** This phone's database passphrase, made the first time it's needed. */
    fun passphrase(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(WRAPPED, null)?.let { wrapped ->
            return unwrap(wrapped) ?: error("The database key can't be opened on this phone.")
        }
        val raw = ByteArray(32).also(SecureRandom()::nextBytes)
        val passphrase = raw.joinToString("") { "%02x".format(it) }.toByteArray(Charsets.US_ASCII)
        // commit(), not apply(): the key must be on disk before anything is encrypted with it.
        check(prefs.edit().putString(WRAPPED, wrap(passphrase)).commit()) { "Couldn't save the database key" }
        return passphrase
    }

    /**
     * Before Room opens the database: finishes a conversion that was interrupted, and converts a plain file from an
     * older version into an encrypted one. The plain file is only removed once the encrypted copy has been checked.
     */
    fun prepare(context: Context, passphrase: ByteArray) = prepare(context.getDatabasePath(NAME), passphrase)

    fun prepare(file: File, passphrase: ByteArray) {
        System.loadLibrary("sqlcipher")
        val fresh = File(file.parentFile, file.nameWithoutExtension + "-encrypting.db")
        val old = File(file.parentFile, file.nameWithoutExtension + "-plain.db")
        // Recover from a stop between the two renames below.
        if (!file.exists() && fresh.exists() && old.exists()) fresh.renameTo(file)
        if (file.exists() && !isPlain(file)) {
            fresh.delete(); old.delete()
            return
        }
        if (!file.exists()) {
            // A stop before the first rename left the plain file in place; only a leftover copy may remain.
            fresh.delete()
            if (old.exists() && isPlain(old)) old.renameTo(file) else return
        }
        encryptCopy(file, fresh, passphrase)
        sidecars(file).forEach { it.delete() }
        check(file.renameTo(old)) { "Couldn't move the old database aside" }
        check(fresh.renameTo(file)) { "Couldn't put the encrypted database in place" }
        old.delete()
        sidecars(old).forEach { it.delete() }
    }

    private fun encryptCopy(plain: File, target: File, passphrase: ByteArray) {
        target.delete()
        sidecars(target).forEach { it.delete() }
        val key = String(passphrase, Charsets.US_ASCII)
        val counts: Map<String, Long>
        val version: Int
        // ATTACH creates the new file using the main connection's flags, so the plain file must be opened with CREATE too.
        val flags = net.zetetic.database.sqlcipher.SQLiteDatabase.OPEN_READWRITE or net.zetetic.database.sqlcipher.SQLiteDatabase.CREATE_IF_NECESSARY
        net.zetetic.database.sqlcipher.SQLiteDatabase.openDatabase(plain.path, "", null, flags, null).use { db ->
            version = db.version
            counts = tableCounts(db)
            db.execSQL("ATTACH DATABASE ? AS encrypted KEY ?", arrayOf<Any>(target.path, key))
            db.rawQuery("SELECT sqlcipher_export('encrypted')", null).use { it.moveToFirst() }
            db.execSQL("PRAGMA encrypted.user_version = $version")
            db.execSQL("DETACH DATABASE encrypted")
        }
        net.zetetic.database.sqlcipher.SQLiteDatabase.openDatabase(target.path, key, null, net.zetetic.database.sqlcipher.SQLiteDatabase.OPEN_READONLY, null).use { db ->
            check(db.version == version) { "Encrypted copy has the wrong version" }
            check(tableCounts(db) == counts) { "Encrypted copy doesn't match" }
        }
    }

    private fun tableCounts(db: net.zetetic.database.sqlcipher.SQLiteDatabase): Map<String, Long> {
        val tables = mutableListOf<String>()
        db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'", null).use { while (it.moveToNext()) tables += it.getString(0) }
        return tables.associateWith { table -> db.rawQuery("SELECT COUNT(*) FROM \"$table\"", null).use { it.moveToFirst(); it.getLong(0) } }
    }

    private fun sidecars(file: File) = listOf("-wal", "-shm", "-journal").map { File(file.path + it) }

    private fun wrappingKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun wrap(secret: ByteArray): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey())
        return Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(secret))
    }

    private fun unwrap(text: String): ByteArray? = runCatching {
        val raw = Base64.getDecoder().decode(text)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, wrappingKey(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        cipher.doFinal(raw, 12, raw.size - 12)
    }.getOrNull()
}
