package app.leftover.sync

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Something to tell the person, in words that can go on the screen. */
open class SyncException(message: String) : Exception(message)
class HttpError(val status: Int) : Exception("The sync service answered $status")
/** The synced copy was started again on another device, so this one has to join afresh with the new password. */
class StartedAgain : Exception("Sync was started again on another device.")

class Remote(val name: String, val rev: Long, val blob: String)
class Page(val seq: Long, val more: Boolean, val rows: List<Remote>, val epoch: String)
class Outgoing(val name: String, val base: Long, val blob: String)
class Reply(val done: Map<String, Long>, val clash: List<Remote>, val epoch: String)
data class SyncDevice(val id: String, val label: String, val seen: Long, val here: Boolean)

/** Sync's own connection, used only once you've signed in to it. The only other one is update/UpdateSource.kt. */
class SyncServer(private val address: () -> String, private val agent: String) {
    private val base get() = address()
    @Volatile var token: String? = null

    fun call(path: String, method: String = "GET", body: JSONObject? = null): JSONObject {
        val c = URL(base + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method; c.connectTimeout = 15_000; c.readTimeout = 30_000; c.useCaches = false; c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", agent); c.setRequestProperty("x-leftover", "1")
            token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) { val bytes = body.toString().toByteArray(); c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.setFixedLengthStreamingMode(bytes.size); c.outputStream.use { it.write(bytes) } }
            val status = c.responseCode
            if (status !in 200..299) throw HttpError(status)
            val text = c.inputStream.bufferedReader().use { it.readText() }
            return try { JSONObject(text) } catch (_: JSONException) { throw HttpError(502) } // A café's sign-in page, say.
        } finally { c.disconnect() }
    }

    fun pull(since: Long): Page { val o = call("/api/sync?since=$since"); return Page(o.getLong("seq"), o.getBoolean("more"), remotes(o.getJSONArray("rows")), o.getString("epoch")) }
    fun push(changes: List<Outgoing>): Reply {
        val list = JSONArray().apply { changes.forEach { put(JSONObject().put("name", it.name).put("base", it.base).put("blob", it.blob)) } }
        val o = call("/api/sync", "POST", JSONObject().put("changes", list)); val done = o.getJSONArray("done")
        return Reply((0 until done.length()).associate { i -> done.getJSONObject(i).let { it.getString("name") to it.getLong("rev") } }, remotes(o.getJSONArray("clash")), o.getString("epoch"))
    }
    fun devices(): List<SyncDevice> { val o = call("/api/devices"); val here = o.getString("here"); val a = o.getJSONArray("devices"); return List(a.length()) { i -> a.getJSONObject(i).let { SyncDevice(it.getString("id"), it.getString("label"), it.getLong("seen"), it.getString("id") == here) } } }
    private fun remotes(a: JSONArray) = List(a.length()) { i -> a.getJSONObject(i).let { Remote(it.getString("name"), it.getLong("rev"), it.getString("blob")) } }
}
