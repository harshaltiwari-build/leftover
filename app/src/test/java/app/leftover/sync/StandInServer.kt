package app.leftover.sync

import com.sun.net.httpserver.HttpServer
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.Executors

/** The sync service's rules (web/worker/index.ts) in a small server on this computer, so these tests run anywhere. */
class StandInServer : AutoCloseable {
    private class Row(val rev: Long, val blob: String)
    private class Account(var facts: JSONObject) { var epoch = UUID.randomUUID().toString(); var seq = 0L; val rows = LinkedHashMap<String, Row>(); val devices = LinkedHashMap<String, String>() }
    private val accounts = HashMap<String, Account>()
    /** Everything the server was ever sent, to check that nothing readable is in it. */
    val heard = StringBuilder()
    @Volatile var down = false
    @Volatile var asked = 0
    var beforePush: (() -> Unit)? = null
    private val http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        executor = Executors.newCachedThreadPool()
        createContext("/") { x ->
            val sent = x.requestBody.bufferedReader().readText(); if (x.requestMethod == "POST" && x.requestURI.path == "/api/sync") beforePush?.also { beforePush = null }?.invoke()
            val (status, out) = synchronized(accounts) { asked++; heard.append(sent); if (down) 503 to JSONObject() else answer(x.requestMethod + " " + x.requestURI.path, x.requestURI.query.orEmpty(), sent, x.requestHeaders.getFirst("Authorization")?.removePrefix("Bearer ")) }
            val b = out.toString().toByteArray(); x.sendResponseHeaders(status, b.size.toLong()); x.responseBody.use { it.write(b) }
        }
        start()
    }
    val address = "http://127.0.0.1:${http.address.port}"

    private fun answer(at: String, query: String, sent: String, token: String?): Pair<Int, JSONObject> {
        val b = if (sent.isEmpty()) JSONObject() else JSONObject(sent); val ok = JSONObject()
        fun enter(a: Account, email: String, more: JSONObject = JSONObject()): Pair<Int, JSONObject> { val t = UUID.randomUUID().toString(); a.devices[t] = b.optString("label"); return 200 to more.put("token", "$email|$t") }
        val email = b.optString("email")
        when (at) {
            "POST /api/signup" -> { if (email in accounts) return 409 to ok; return enter(Account(b).also { accounts[email] = it }, email) }
            "POST /api/signin" -> { val a = accounts[email]; return if (a == null || a.facts.getString("auth") != b.getString("auth")) 401 to ok else enter(a, email, JSONObject().put("vault", a.facts.getJSONObject("vault"))) }
            "POST /api/recover" -> { val a = accounts[email]; return if (a == null || a.facts.getString("rauth") != b.getString("rauth")) 401 to ok else 200 to JSONObject().put("vault", a.facts.getJSONObject("rvault")) }
            "POST /api/reset" -> { val a = accounts[email]; if (a == null || a.facts.getString("rauth") != b.getString("code")) return 401 to ok; a.facts = b; a.devices.clear(); return enter(a, email) }
        }
        val (who, secret) = token?.split('|') ?: return 401 to ok; val a = accounts[who] ?: return 401 to ok; if (secret !in a.devices) return 401 to ok
        return when (at) {
            "GET /api/sync" -> { val since = query.removePrefix("since=").toLong(); val rows = a.rows.entries.filter { it.value.rev > since }.sortedBy { it.value.rev }; val page = rows.take(50)
                200 to JSONObject().put("seq", if (rows.size > 50) page.last().value.rev else a.seq).put("more", rows.size > 50).put("epoch", a.epoch).put("rows", list(page.map { it.key to it.value })) }
            "POST /api/sync" -> { val c = b.getJSONArray("changes"); val done = JSONArray(); val clash = ArrayList<Pair<String, Row>>()
                for (i in 0 until c.length()) { val o = c.getJSONObject(i); val n = o.getString("name"); val now = a.rows[n]; if ((now?.rev ?: 0) != o.getLong("base")) { if (now != null) clash += n to now; continue }; a.rows[n] = Row(++a.seq, o.getString("blob")); done.put(JSONObject().put("name", n).put("rev", a.seq)) }
                200 to JSONObject().put("seq", a.seq).put("done", done).put("clash", list(clash)).put("epoch", a.epoch) }
            "GET /api/devices" -> 200 to JSONObject().put("here", secret).put("devices", JSONArray(a.devices.map { (id, l) -> JSONObject().put("id", id).put("label", l).put("seen", 0L) }))
            "POST /api/devices/remove" -> { a.devices.remove(b.getString("id")); 200 to ok }
            "POST /api/unlock" -> if (a.facts.getString("auth") != b.getString("was")) 403 to ok else 200 to JSONObject().put("vault", a.facts.getJSONObject("vault"))
            "PUT /api/password" -> { if (a.facts.getString("auth") != b.getString("was")) return 403 to ok; for (f in listOf("auth", "vault", "rauth", "rvault")) if (b.has(f)) a.facts.put(f, b.get(f)); if (b.has("auth")) a.devices.keys.retainAll(setOf(secret)); 200 to ok }
            "POST /api/start-again" -> { a.facts = b; a.rows.clear(); a.seq = 0; a.epoch = UUID.randomUUID().toString(); a.devices.keys.retainAll(setOf(secret)); 200 to ok }
            "POST /api/signout" -> { a.devices.remove(secret); 200 to ok }
            "DELETE /api/account" -> { accounts.remove(who); 200 to ok }
            else -> 404 to ok
        }
    }
    private fun list(rows: List<Pair<String, Row>>) = JSONArray(rows.map { (n, r) -> JSONObject().put("name", n).put("rev", r.rev).put("blob", r.blob) })
    override fun close() = http.stop(0)
}
