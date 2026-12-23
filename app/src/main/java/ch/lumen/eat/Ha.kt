package ch.lumen.eat

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

class HaError(message: String) : IOException(message)

data class HaConfig(val url: String = "", val token: String = "", val list: String = "", val listName: String = "") {
    val connected get() = url.isNotEmpty() && token.isNotEmpty() && list.isNotEmpty()
}

/** Eintrag auf der Liste in Home Assistant */
data class Remote(val uid: String, val name: String, val done: Boolean)

/** Was die App will: Schlüssel, Text und ob abgehakt */
data class Wish(val key: String, val name: String, val done: Boolean)

/** Stand beim letzten Abgleich. Leere uid = in Home Assistant gelöscht, nicht wieder anlegen. */
data class Known(val uid: String, val name: String, val done: Boolean)

interface TodoList {
    fun items(): List<Remote>
    fun add(name: String)
    fun update(uid: String, name: String?, done: Boolean?)
    fun remove(uids: List<String>)
}

/** Drei-Wege-Abgleich. Fasst nur Einträge an, die von der App stammen. */
object Sync {
    class Result(val known: Map<String, Known>, val pulled: Map<String, Boolean>, val foreign: List<Remote>)

    /** [progress] bekommt den Zwischenstand nach jedem Schritt, damit ein Abbruch nichts verdoppelt. */
    fun run(list: TodoList, wishes: List<Wish>, before: Map<String, Known>, progress: (Map<String, Known>) -> Unit = {}): Result {
        val known = LinkedHashMap(before)
        val pulled = HashMap<String, Boolean>()
        var remote = list.items()
        val byUid = remote.associateBy { it.uid }
        val wanted = wishes.associateBy { it.key }
        fun note(key: String, k: Known?) {
            if (k == null) known.remove(key) else known[key] = k
            progress(LinkedHashMap(known))
        }

        // 1. Was der Plan nicht mehr braucht, verschwindet
        val gone = known.filterKeys { it !in wanted }
        val drop = gone.values.map { it.uid }.filter { it in byUid }
        if (drop.isNotEmpty()) list.remove(drop)
        gone.keys.forEach { note(it, null) }

        // 2. Bekannte Einträge abgleichen, bei Widerspruch gewinnt die letzte Änderung in der App
        val missing = ArrayList<Wish>()
        for (w in wishes) {
            val k = known[w.key]
            val r = k?.let { byUid[it.uid] }
            when {
                k == null -> if (!w.done) missing += w
                r == null -> when {
                    k.uid.isEmpty() && k.done && !w.done -> missing += w // in der App wieder geöffnet
                    k.uid.isNotEmpty() -> { // in Home Assistant gelöscht: gilt als erledigt
                        if (!w.done) pulled[w.key] = true
                        note(w.key, Known("", w.name, true))
                    }
                }
                else -> {
                    val done = if (w.done != k.done) w.done else r.done
                    val name = if (w.name != k.name) w.name else null
                    if (name != null || done != r.done) list.update(r.uid, name, done.takeIf { it != r.done })
                    if (done != w.done) pulled[w.key] = done
                    note(w.key, Known(r.uid, w.name, done))
                }
            }
        }

        // 3. Neues anlegen. Gleichnamige offene Einträge werden übernommen statt verdoppelt.
        fun free() = known.values.map { it.uid }.toHashSet().let { used -> remote.filter { !it.done && it.uid !in used } }
        fun adopt(w: Wish): Boolean {
            val r = free().firstOrNull { it.name == w.name } ?: return false
            note(w.key, Known(r.uid, w.name, false))
            return true
        }
        val fresh = missing.filterNot(::adopt)
        fresh.forEach { list.add(it.name) }
        if (fresh.isNotEmpty() || drop.isNotEmpty()) remote = list.items()
        fresh.forEach(::adopt)

        val own = known.values.map { it.uid }.toHashSet()
        return Result(known, pulled, remote.filter { it.uid !in own })
    }
}

/** Home Assistant über die REST-API. Alle Aufrufe blockieren und gehören in einen Hintergrund-Thread. */
class HaClient(private val url: String, private val token: String) {
    fun lists(): List<Pair<String, String>> {
        val a = JSONArray(call("GET", "/api/states", null))
        return (0 until a.length()).map { a.getJSONObject(it) }.filter { it.getString("entity_id").startsWith("todo.") }
            .map { it.getString("entity_id") to (it.optJSONObject("attributes")?.optString("friendly_name").orEmpty().ifEmpty { it.getString("entity_id") }) }
            .sortedBy { it.second }
    }

    fun list(entity: String) = object : TodoList {
        private fun service(name: String, data: JSONObject, answer: Boolean = false) =
            call("POST", "/api/services/todo/$name" + if (answer) "?return_response" else "", data.put("entity_id", entity))

        override fun items(): List<Remote> {
            val body = service("get_items", JSONObject().put("status", JSONArray(listOf("needs_action", "completed"))), true)
            val a = JSONObject(body).getJSONObject("service_response").getJSONObject(entity).getJSONArray("items")
            return (0 until a.length()).map { a.getJSONObject(it) }
                .map { Remote(it.getString("uid"), it.optString("summary"), it.optString("status") == "completed") }
        }

        override fun add(name: String) { service("add_item", JSONObject().put("item", name)) }

        override fun update(uid: String, name: String?, done: Boolean?) {
            val d = JSONObject().put("item", uid)
            if (name != null) d.put("rename", name)
            if (done != null) d.put("status", if (done) "completed" else "needs_action")
            service("update_item", d)
        }

        override fun remove(uids: List<String>) { service("remove_item", JSONObject().put("item", JSONArray(uids))) }
    }

    private fun call(method: String, path: String, json: JSONObject?): String {
        val con = URL(url + path).openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 6000
            con.readTimeout = 12000
            con.requestMethod = method
            con.instanceFollowRedirects = false // der Token geht nur an die eingegebene Adresse
            con.setRequestProperty("Authorization", "Bearer $token")
            con.setRequestProperty("Content-Type", "application/json")
            if (json != null) {
                con.doOutput = true
                con.outputStream.use { it.write(json.toString().toByteArray()) }
            }
            when (val code = con.responseCode) {
                in 200..299 -> return con.inputStream.use { it.readBytes().decodeToString() }
                401, 403 -> throw HaError("Home Assistant lehnt den Token ab")
                in 300..399 -> throw HaError("Die Adresse leitet weiter. Trag die richtige Adresse ein.")
                404 -> throw HaError("Unter der Adresse antwortet kein Home Assistant")
                else -> throw HaError("Home Assistant meldet Fehler $code")
            }
        } catch (e: HaError) {
            throw e
        } catch (e: IOException) {
            throw HaError("Home Assistant nicht erreichbar")
        } finally {
            con.disconnect()
        }
    }

    companion object {
        /** Bringt die Eingabe in Form. http ist nur für Adressen im Heimnetz erlaubt, sonst ginge der Token offen durchs Internet. */
        fun address(input: String): String {
            val t = input.trim().trimEnd('/')
            if (t.isEmpty()) throw HaError("Bitte die Adresse eintragen")
            val typed = t.contains("://")
            val u = runCatching { URI(if (typed) t else "http://$t") }.getOrNull()
            val host = u?.host ?: throw HaError("Die Adresse ist ungültig")
            val local = isLocal(host)
            val scheme = if (typed) u.scheme.lowercase() else if (local) "http" else "https"
            if (scheme != "http" && scheme != "https") throw HaError("Die Adresse muss mit http oder https beginnen")
            if (scheme == "http" && !local) throw HaError("Von ausserhalb des Heimnetzes nur mit https")
            val port = if (u.port > 0) ":${u.port}" else if (!typed && local) ":8123" else ""
            return "$scheme://$host$port"
        }

        fun isLocal(host: String): Boolean {
            val h = host.lowercase()
            if (h == "localhost" || '.' !in h && ':' !in h || listOf(".local", ".lan", ".home", ".internal", ".home.arpa", ".fritz.box").any { h.endsWith(it) }) return true
            val p = h.split('.').map { it.toIntOrNull() ?: return false }
            if (p.size != 4) return false
            return p[0] == 10 || p[0] == 127 || p[0] == 192 && p[1] == 168 || p[0] == 172 && p[1] in 16..31 || p[0] == 100 && p[1] in 64..127
        }
    }
}

/** Alles, was die App auf der Liste haben will. */
fun wishes(s: State, bill: Bill = Bill(s)): List<Wish> =
    bill.items.sortedBy { it.ingredient.aisle }.map { Wish(it.ingredient.key, "${it.ingredient.name}, ${it.packs} × ${packLabel(it.ingredient)}", it.checked) } +
        s.extras.map { Wish("x${it.id}", it.name, "x${it.id}" in s.checked) }

/** Übernimmt Häkchen aus Home Assistant, ausser die App hat sie seit [sent] selbst geändert. */
fun State.pull(changes: Map<String, Boolean>, sent: List<Wish>): State {
    if (changes.isEmpty()) return this
    val old = sent.associate { it.key to it.done }
    val now = wishes(this).associate { it.key to it.done }
    val packs = Bill(this).items.associate { it.ingredient.key to it.packs }
    val c = checked.toMutableMap()
    changes.forEach { (k, done) -> if (k in now && now[k] == old[k]) if (done) c[k] = packs[k] ?: 1 else c.remove(k) }
    return copy(checked = c)
}

object HaStore {
    fun writeKnown(m: Map<String, Known>) = JSONObject().apply {
        m.forEach { (k, v) -> put(k, JSONObject().put("uid", v.uid).put("name", v.name).put("done", v.done)) }
    }.toString()

    fun readKnown(t: String?): Map<String, Known> = runCatching {
        val o = JSONObject(t ?: "{}")
        o.keys().asSequence().associateWith { k -> o.getJSONObject(k).let { Known(it.getString("uid"), it.getString("name"), it.getBoolean("done")) } }
    }.getOrDefault(emptyMap())
}
