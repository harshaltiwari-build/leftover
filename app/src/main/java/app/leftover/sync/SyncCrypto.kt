package app.leftover.sync

import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class WrongPassword : Exception("That password doesn't open this account.")

/** The data key, locked by a password or a recovery code. The server keeps this but can't open it. */
data class Vault(val nonce: String, val key: String) {
    fun json(): JSONObject = JSONObject().put("v", 1).put("nonce", nonce).put("key", key)
    companion object {
        fun of(o: JSONObject): Vault {
            if (o.optInt("v") != 1) throw SyncException("This account was made by a newer Leftover. Update the app and try again.")
            return Vault(o.getString("nonce"), o.getString("key"))
        }
    }
}

/** What a password turns into: [auth] goes to the server to sign in, [wrap] stays here and locks the data key. */
class SyncLock(val auth: String, val wrap: ByteArray)
class SyncKeys(val seal: ByteArray, val name: ByteArray)
class NewSyncAccount(val body: JSONObject, val code: String, val keys: SyncKeys)

/**
 * The same locking the web app does (web/src/core/crypto.ts), so each can open what the other sealed. A random data key
 * seals every record with AES-256-GCM. The password is stretched and split in two: one half signs in, the other locks the
 * data key. The server never gets the password, or anything that would open a record.
 */
object SyncCrypto {
    const val ITERATIONS = 600_000
    private const val VAULT = "leftover-vault/1"
    // No I, L, O or U, so a code read off paper can't be mistyped into another one.
    private const val LETTERS = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private val random = SecureRandom()

    fun b64(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    fun unb64(s: String): ByteArray = Base64.getUrlDecoder().decode(s)
    private fun bytes(n: Int) = ByteArray(n).also(random::nextBytes)

    fun tidyEmail(s: String): String = Normalizer.normalize(s.trim(), Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    fun tidyCode(s: String): String = s.uppercase(Locale.ROOT).replace('O', '0').replace(Regex("[IL]"), "1").replace(Regex("[^0-9A-Z]"), "")
    fun newCode(): String = bytes(25).map { LETTERS[it.toInt() and 31] }.joinToString("").chunked(5).joinToString("-")

    private fun hmac(key: ByteArray): Mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }

    /** Written out rather than left to the system, which reads a password's letters differently from one Android version to the next. */
    private fun stretch(secret: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
        val mac = hmac(secret)
        mac.update(salt)
        var u = mac.doFinal(byteArrayOf(0, 0, 0, 1))
        val out = u.copyOf()
        repeat(iterations - 1) {
            u = mac.doFinal(u)
            for (i in out.indices) out[i] = (out[i].toInt() xor u[i].toInt()).toByte()
        }
        return out
    }

    private fun derive(from: ByteArray, use: String): ByteArray = hmac(hmac(ByteArray(32)).doFinal(from)).doFinal(use.toByteArray() + 1)

    fun lockOf(email: String, secret: String, recovery: Boolean = false, iterations: Int = ITERATIONS): SyncLock {
        val salt = MessageDigest.getInstance("SHA-256").digest("leftover-account/1/${if (recovery) "recovery" else "password"}/${tidyEmail(email)}".toByteArray())
        val typed = if (recovery) tidyCode(secret) else Normalizer.normalize(secret, Normalizer.Form.NFKC)
        val base = stretch(typed.toByteArray(), salt, iterations)
        return SyncLock(b64(derive(base, "leftover sign in")), derive(base, "leftover wrap"))
    }

    private fun gcm(mode: Int, key: ByteArray, nonce: ByteArray, about: String): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); updateAAD(about.toByteArray()) }

    fun lock(raw: ByteArray, with: SyncLock): Vault { val nonce = bytes(12); return Vault(b64(nonce), b64(gcm(Cipher.ENCRYPT_MODE, with.wrap, nonce, VAULT).doFinal(raw))) }
    fun unlock(vault: Vault, with: SyncLock): ByteArray = try {
        gcm(Cipher.DECRYPT_MODE, with.wrap, unb64(vault.nonce), VAULT).doFinal(unb64(vault.key))
    } catch (_: GeneralSecurityException) { throw WrongPassword() }

    fun keysOf(raw: ByteArray) = SyncKeys(derive(raw, "leftover seal"), derive(raw, "leftover name"))

    /** A new account, or a new start on an old one: a fresh data key, locked once by the password and once by a recovery code. */
    fun newAccount(email: String, password: String): NewSyncAccount {
        val raw = bytes(32); val code = newCode(); val p = lockOf(email, password); val r = lockOf(email, code, recovery = true)
        val body = JSONObject().put("auth", p.auth).put("vault", lock(raw, p).json()).put("rauth", r.auth).put("rvault", lock(raw, r).json())
        return NewSyncAccount(body, code, keysOf(raw)).also { raw.fill(0) }
    }

    /** The name a record goes by on the server. Every device gives it the same one; the server can't work back from it. */
    fun nameOf(keys: SyncKeys, kind: String, id: String): String = b64(hmac(keys.name).doFinal("$kind/$id".toByteArray()))
    fun seal(keys: SyncKeys, name: String, text: String): String { val nonce = bytes(12); return b64(nonce + gcm(Cipher.ENCRYPT_MODE, keys.seal, nonce, name).doFinal(text.toByteArray())) }
    fun open(keys: SyncKeys, name: String, blob: String): String { val b = unb64(blob); return String(gcm(Cipher.DECRYPT_MODE, keys.seal, b.copyOf(12), name).doFinal(b, 12, b.size - 12)) }
}
