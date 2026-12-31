package app.leftover.domain

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Leftover goes online for Sync and nothing else, and only after someone signs in to it. So only the sync package may
 * open a connection (SyncDevicesTest checks it stays quiet without an account), and nothing may still promise that the
 * app has no internet access or describe the retired update check.
 */
class PrivacyClaimsTest {
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
    private val docs = listOf("README.md", "CONTRIBUTING.md", "PRIVACY.md", "docs/index.html").map { File(root, it) }
    private val appFiles = File(root, "app/src/main").walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList()
    private val falseClaims = listOf(
        "check for updates", "update check", "only to update", "goes online for", "its only online feature", "the one online feature",
        "only network use", "asks github", "install apps", "request_install_packages",
        "no internet permission", "no internet access", "no internet,", "has no account", "no accounts", "can't go online", "no servers", "everything lives only", "entries never leave", "data never leave", "everything stays on your phone",
    )

    @Test fun `nothing still describes what is no longer so`() {
        val offenders = (docs + appFiles).flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                val l = line.lowercase()
                falseClaims.firstOrNull { it in l && !l.contains("claims_ok") }?.let { "${f.relativeTo(root)}:${i + 1}: $it" }
            }
        }
        assertTrue("Out-of-date privacy claims:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }

    @Test fun `the permission and the promise agree`() {
        val manifest = File(root, "app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android.permission.INTERNET"))
        assertFalse("nothing may travel in the clear", manifest.contains("usesCleartextTraffic=\"true\""))
        assertFalse(manifest.contains("REQUEST_INSTALL_PACKAGES"))
        val networking = appFiles.filter { it.extension == "kt" && it.parentFile.name != "sync" }.filter { f ->
            val t = f.readText(); Regex("""HttpURLConnection|java\.net\.URL\b(?!Encoder|Decoder)|\bURL\("http|\bSocket\(""").containsMatchIn(t)
        }
        assertTrue("network code outside sync: $networking", networking.isEmpty())
        assertTrue(File(root, "PRIVACY.md").readText().contains("Online only for Sync"))
    }

    /** Google Play Protect refuses to install a downloaded app that lists any of these, whether or not it ever uses them. */
    @Test fun `nothing asks for what Play Protect blocks`() {
        val blocked = listOf("RECEIVE_SMS", "READ_SMS", "BIND_NOTIFICATION_LISTENER_SERVICE", "BIND_ACCESSIBILITY_SERVICE")
        val used = appFiles.filter { it.extension == "xml" || it.extension == "kt" }.flatMap { f -> blocked.filter { it in f.readText() }.map { "${f.name}: $it" } }
        assertTrue("Would be blocked at install: $used", used.isEmpty())
    }
}
