package app.leftover.domain

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Leftover has no internet access: the INTERNET permission isn't declared and nothing in the app opens a connection.
 * Anything that still describes the retired update check, or any other online feature, is now a false claim, so the
 * app, the website and the docs are scanned for it.
 */
class PrivacyClaimsTest {
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
    private val docs = listOf("README.md", "CONTRIBUTING.md", "PRIVACY.md", "docs/index.html").map { File(root, it) }
    private val appFiles = File(root, "app/src/main").walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList()
    private val falseClaims = listOf(
        "check for updates", "update check", "only to update", "goes online for", "its only online feature", "the one online feature",
        "only network use", "asks github", "install apps", "request_install_packages",
    )

    @Test fun `nothing still describes an online feature`() {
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
        assertFalse("the app promises no internet access", manifest.contains("android.permission.INTERNET"))
        assertFalse(manifest.contains("REQUEST_INSTALL_PACKAGES"))
        val networking = appFiles.filter { it.extension == "kt" }.filter { f ->
            val t = f.readText(); Regex("""HttpURLConnection|java\.net\.URL\b(?!Encoder|Decoder)|\bURL\("http|\bSocket\(""").containsMatchIn(t)
        }
        assertTrue("network code found in: $networking", networking.isEmpty())
        assertTrue(File(root, "PRIVACY.md").readText().contains("No internet access at all"))
    }
}
