package ch.lumen.eat

import org.json.JSONArray
import org.json.JSONObject

/** Zustand als JSON. Unbekanntes oder Kaputtes wird durch Standardwerte ersetzt, damit alte Stände immer laden. */
object Store {
    fun write(s: State): String = JSONObject()
        .put("budget", s.budget).put("adults", s.adults).put("kids", s.kids)
        .put("shops", JSONArray(s.shops)).put("split", s.split)
        .put("diets", JSONArray(s.diets.map { it.name }))
        .put("noGroups", JSONArray(s.noGroups)).put("noIngredients", JSONArray(s.noIngredients))
        .put("meals", s.meals.joinToString("")).put("days", s.days).put("start", s.start).put("maxMinutes", s.maxMinutes)
        .put("plan", JSONObject(s.plan)).put("locked", JSONArray(s.locked)).put("home", JSONArray(s.home))
        .put("prices", JSONObject().apply {
            s.prices.forEach { (k, m) -> put(k, JSONObject().apply { m.forEach { (shop, p) -> put("$shop", p) } }) }
        })
        .put("extras", JSONArray().apply {
            s.extras.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("price", it.price)) }
        })
        .put("checked", JSONObject(s.checked))
        .toString()

    fun read(text: String?): State {
        val d = State()
        val j = runCatching { JSONObject(text ?: return d) }.getOrElse { return d }
        fun strings(k: String) = j.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.get(it).toString() } } ?: emptyList()
        fun obj(k: String) = j.optJSONObject(k) ?: JSONObject()
        return runCatching {
            State(
                budget = j.optInt("budget", d.budget).coerceIn(5, 5000),
                adults = j.optInt("adults", d.adults).coerceIn(1, 12),
                kids = j.optInt("kids", d.kids).coerceIn(0, 10),
                shops = strings("shops").mapNotNull { it.toIntOrNull() }.filter { it in SHOPS.indices }.ifEmpty { d.shops },
                split = j.optBoolean("split"),
                diets = strings("diets").mapNotNull { n -> Diet.entries.find { it.name == n } }.toSet(),
                noGroups = strings("noGroups").filter { it in GROUPS }.toSet(),
                noIngredients = strings("noIngredients").filter { it in INGREDIENT_BY_KEY }.toSet(),
                meals = j.optString("meals").filter { it in MEALS }.toSet().ifEmpty { d.meals },
                days = j.optInt("days", d.days).coerceIn(1, 7),
                start = j.optInt("start", d.start).coerceIn(0, 6),
                maxMinutes = j.optInt("maxMinutes", d.maxMinutes),
                plan = obj("plan").let { o -> o.keys().asSequence().associateWith { o.getString(it) } },
                locked = strings("locked").toSet(),
                home = strings("home").filter { it in INGREDIENT_BY_KEY }.toSet(),
                prices = obj("prices").let { o ->
                    o.keys().asSequence().associateWith { k ->
                        val m = o.getJSONObject(k)
                        m.keys().asSequence().associate { it.toInt() to m.getDouble(it) }
                    }
                },
                extras = j.optJSONArray("extras")?.let { a ->
                    (0 until a.length()).map { a.getJSONObject(it) }.map { Extra(it.getString("id"), it.getString("name"), it.optDouble("price", 0.0)) }
                } ?: emptyList(),
                checked = obj("checked").let { o -> o.keys().asSequence().associateWith { o.getInt(it) } },
            )
        }.getOrDefault(d)
    }
}
