package ch.lumen.eat

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

// Reine Rechenlogik ohne Android, damit sie sich einfach testen lässt.

val SHOPS = listOf("Aldi", "Lidl", "Migros", "Coop")
/** Preisabstand der Läden laut K-Tipp-Warenkorb (100 Produkte, August 2025). */
private val SHOP_FACTOR = doubleArrayOf(1.0, 1.008, 1.055, 1.086)
val AISLES = listOf("Früchte & Gemüse", "Brot & Teig", "Fleisch & Fisch", "Kühlregal", "Vorratsregal", "Tiefkühler")
val GROUPS = linkedMapOf(
    "fleisch" to "Fleisch", "schwein" to "Schwein", "rind" to "Rind", "poulet" to "Poulet", "fisch" to "Fisch",
    "milch" to "Milchprodukte", "gluten" to "Gluten", "ei" to "Eier", "nuss" to "Nüsse", "soja" to "Soja", "pilz" to "Pilze",
)
val MEALS = linkedMapOf('f' to "Frühstück", 'm' to "Mittag", 'a' to "Abend")
val WEEKDAYS = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")

enum class Diet(val label: String, val rule: String) {
    LOW_CARB("Low Carb", "höchstens 30 g Kohlenhydrate pro Portion"),
    KETO("Keto", "höchstens 12 g Kohlenhydrate pro Portion"),
    HIGH_PROTEIN("High Protein", "mindestens 30 g Eiweiss pro Hauptmahlzeit, 20 g beim Frühstück"),
    VEGETARIAN("Vegetarisch", "ohne Fleisch und Fisch"),
    VEGAN("Vegan", "ohne tierische Zutaten"),
}

fun round5(x: Double) = Math.round(x * 20) / 20.0

class Ingredient(
    val key: String, val name: String, val unit: String, val pack: Double, val aisle: Int,
    val groups: Set<String>, val prices: DoubleArray, val nutrition: DoubleArray,
) {
    val measured get() = unit == "g" || unit == "ml"
}

fun ing(key: String, name: String, unit: String, pack: Int, aisle: Int, groups: String, prices: String, nutrition: String): Ingredient {
    val p = prices.split(' ').map { it.toDouble() }
    val all = DoubleArray(4) { s ->
        when {
            p.size == 1 -> round5(p[0] * SHOP_FACTOR[s])
            p[s] > 0 -> p[s]
            else -> { // Lücke aus den bekannten Läden schätzen
                val base = p.withIndex().filter { it.value > 0 }.map { it.value / SHOP_FACTOR[it.index] }.average()
                round5(base * SHOP_FACTOR[s])
            }
        }
    }
    return Ingredient(
        key, name, unit, pack.toDouble(), aisle, groups.split(' ').filter { it.isNotEmpty() }.toSet(), all,
        nutrition.split(' ').map { it.toDouble() }.toDoubleArray(),
    )
}

class Part(val index: Int, val amount: Double) {
    val ingredient get() = INGREDIENTS[index]
}

class Recipe(val id: String, val name: String, val minutes: Int, val parts: List<Part>, val steps: List<String>) {
    val breakfast = id[0] == 'f'
    private fun sum(i: Int) = parts.sumOf { p ->
        p.ingredient.nutrition[i] * if (p.ingredient.measured) p.amount / 100 else p.amount
    }
    val carbs = sum(0)
    val protein = sum(1)
    val fat = sum(2)
    val kcal = carbs * 4 + protein * 4 + fat * 9
    private fun has(vararg g: String) = parts.any { p -> g.any { it in p.ingredient.groups } }
    /** Hauptzutat, damit nicht dreimal hintereinander Poulet kommt. */
    val kind = listOf("rind", "poulet", "schwein", "fisch").firstOrNull { has(it) } ?: parts[0].ingredient.key
    val diets: Set<Diet> = buildSet {
        val veg = !has("fleisch", "fisch")
        if (carbs <= 30) add(Diet.LOW_CARB)
        if (carbs <= 12) add(Diet.KETO)
        if (protein >= if (breakfast) 20 else 30) add(Diet.HIGH_PROTEIN)
        if (veg) add(Diet.VEGETARIAN)
        if (veg && !has("milch", "ei")) add(Diet.VEGAN)
    }
}

private val INDEX: Map<String, Int> by lazy { INGREDIENTS.withIndex().associate { it.value.key to it.index } }

fun rec(id: String, name: String, minutes: Int, parts: String, vararg steps: String) = Recipe(
    id, name, minutes,
    parts.split(' ').chunked(2).map { (k, a) -> Part(INDEX.getValue(k), a.toDouble()) },
    steps.toList(),
)

val RECIPE_BY_ID: Map<String, Recipe> by lazy { RECIPES.associateBy { it.id } }
val INGREDIENT_BY_KEY: Map<String, Ingredient> by lazy { INGREDIENTS.associateBy { it.key } }

data class Extra(val id: String, val name: String, val price: Double)

data class State(
    val budget: Int = 140,
    val adults: Int = 2,
    val kids: Int = 0,
    val shops: List<Int> = listOf(0, 1, 2, 3),
    val split: Boolean = false,
    val diets: Set<Diet> = emptySet(),
    val noGroups: Set<String> = emptySet(),
    val noIngredients: Set<String> = emptySet(),
    val meals: Set<Char> = setOf('m', 'a'),
    val days: Int = 7,
    val start: Int = 0,
    val maxMinutes: Int = 99,
    /** Platz ("0m" = erster Tag, Mittag) → Rezept-id */
    val plan: Map<String, String> = emptyMap(),
    val locked: Set<String> = emptySet(),
    val home: Set<String> = emptySet(),
    /** Eigene Preise: Zutat → Laden → CHF */
    val prices: Map<String, Map<Int, Double>> = emptyMap(),
    val extras: List<Extra> = emptyList(),
    /** Abgehakt: Zutat → Anzahl Packungen beim Abhaken */
    val checked: Map<String, Int> = emptyMap(),
) {
    val portions get() = adults + kids * 0.6
    val slots: List<String> get() = (0 until days).flatMap { d -> MEALS.keys.filter { it in meals }.map { "$d$it" } }
    fun price(i: Ingredient, shop: Int) = prices[i.key]?.get(shop) ?: i.prices[shop]
    val extraCost get() = extras.sumOf { it.price }
}

data class Item(val ingredient: Ingredient, val need: Double, val packs: Int, val shop: Int, val cost: Double, val checked: Boolean)

/** Rechnet mit ganzen Packungen, also dem, was an der Kasse anfällt. */
class Bill(val s: State) {
    private val need = DoubleArray(INGREDIENTS.size)
    val perShop = DoubleArray(SHOPS.size)
    var splitCost = 0.0
        private set
    val best: Int
    val mealCost: Double
    val total: Double

    init {
        val portions = s.portions
        for (slot in s.slots) RECIPE_BY_ID[s.plan[slot]]?.parts?.forEach { need[it.index] += it.amount * portions }
        for (i in need.indices) {
            if (need[i] <= 0) continue
            val ing = INGREDIENTS[i]
            if (ing.key in s.home) continue
            val n = packs(ing, need[i])
            var min = Double.MAX_VALUE
            for (shop in s.shops) {
                val c = n * s.price(ing, shop)
                perShop[shop] += c
                if (c < min) min = c
            }
            splitCost += min
        }
        best = s.shops.minBy { perShop[it] }
        mealCost = if (s.split) splitCost else perShop[best]
        total = mealCost + s.extraCost
    }

    val left get() = s.budget - total

    val items: List<Item> by lazy {
        need.indices.filter { need[it] > 0 && INGREDIENTS[it].key !in s.home }.map { i ->
            val ing = INGREDIENTS[i]
            val n = packs(ing, need[i])
            val shop = if (s.split) s.shops.minBy { s.price(ing, it) } else best
            Item(ing, need[i], n, shop, n * s.price(ing, shop), (s.checked[ing.key] ?: 0) >= n)
        }
    }
    val atHome: List<Ingredient> by lazy { need.indices.filter { need[it] > 0 && INGREDIENTS[it].key in s.home }.map { INGREDIENTS[it] } }
}

fun packs(i: Ingredient, need: Double) = max(1, ceil(need / i.pack - 0.05).toInt())

fun State.allows(r: Recipe) = r.minutes <= maxMinutes && r.diets.containsAll(diets) &&
    r.parts.none { p -> p.ingredient.key in noIngredients || p.ingredient.groups.any { it in noGroups } }

fun State.candidates(meal: Char) = RECIPES.filter { it.breakfast == (meal == 'f') && allows(it) }

/** Verteilt die freien Plätze neu: Budget zuerst, dann Abwechslung. */
fun State.optimise(open: List<String>, rnd: Random = Random): State {
    val pool = MEALS.keys.associateWith { candidates(it) }
    val all = slots
    val next = HashMap(plan)
    open.forEach { next.remove(it) }
    val free = open.filter { pool.getValue(it.last()).isNotEmpty() }
    free.forEach { next[it] = pool.getValue(it.last()).random(rnd).id }
    if (free.isEmpty()) return copy(plan = next)
    val mood = RECIPES.associate { it.id to rnd.nextDouble() * 5 }

    fun score(): Double {
        var s = max(0.0, -Bill(copy(plan = next)).left) * 50
        val seen = HashMap<String, Int>()
        var prev = ""
        for (k in all) {
            val r = RECIPE_BY_ID[next[k] ?: continue] ?: continue
            val n = seen[r.id] ?: 0
            s += mood.getValue(r.id) + n * if (r.breakfast) 4 else 14
            seen[r.id] = n + 1
            if (!r.breakfast) {
                if (r.kind == prev) s += 4
                prev = r.kind
            }
        }
        return s
    }

    var best = score()
    repeat(1800) {
        val k = free.random(rnd)
        val old = next.getValue(k)
        next[k] = pool.getValue(k.last()).random(rnd).id
        val now = score()
        if (now <= best) best = now else next[k] = old
    }
    return copy(plan = next)
}

fun State.newPlan(rnd: Random = Random) = copy(checked = emptyMap()).optimise(slots.filter { it !in locked }, rnd)

/** Nach geänderten Einstellungen: Unpassendes raus, Lücken füllen, der Rest bleibt. */
fun State.repair(rnd: Random = Random): State {
    val all = slots.toSet()
    val keep = plan.filter { (k, id) -> k in all && RECIPE_BY_ID[id]?.let(::allows) == true }
    val s = copy(plan = keep, locked = locked intersect keep.keys)
    val gaps = slots.filter { it !in keep }
    return if (gaps.isEmpty()) s else s.optimise(gaps, rnd)
}

/** Tauscht ein Gericht, wenn möglich gegen eines, das noch nicht vorkommt und ins Budget passt. */
fun State.swap(slot: String, rnd: Random = Random): State? {
    val c = candidates(slot.last())
    val used = plan.values.toSet()
    val options = c.filter { it.id !in used }.ifEmpty { c.filter { it.id != plan[slot] } }
        .map { copy(plan = plan + (slot to it.id), locked = locked - slot) }
    if (options.isEmpty()) return null
    val costs = options.associateWith { Bill(it) }
    val fits = options.filter { costs.getValue(it).left >= 0 }
    return if (fits.isNotEmpty()) fits.random(rnd) else options.minBy { costs.getValue(it).total }
}

fun amount(i: Ingredient, a: Double): String {
    if (i.measured) {
        if (a >= 1000) return "%.1f".format(java.util.Locale.ROOT, a / 1000).removeSuffix(".0") + if (i.unit == "g") " kg" else " l"
        return "${max(5, (a / 5).roundToInt() * 5)} ${i.unit}"
    }
    val q = max(0.25, (a * 4).roundToInt() / 4.0)
    val t = if (q % 1.0 == 0.0) q.toInt().toString() else q.toString()
    return "$t ${i.unit}"
}

fun packLabel(i: Ingredient) = amount(i, i.pack)
fun chf(x: Double): String = "%.2f".format(java.util.Locale.ROOT, x)

fun shoppingText(s: State): String {
    val b = Bill(s)
    val blocks = b.items.filter { !it.checked }.groupBy { it.shop }.toSortedMap().map { (shop, items) ->
        SHOPS[shop] + "\n" + items.sortedBy { it.ingredient.aisle }
            .joinToString("\n") { "- ${it.packs} × ${it.ingredient.name} (${packLabel(it.ingredient)})" }
    }
    val own = s.extras.filter { "x${it.id}" !in s.checked }
    return (blocks + if (own.isEmpty()) emptyList() else listOf("Eigene Artikel\n" + own.joinToString("\n") { "- ${it.name}" }))
        .joinToString("\n\n")
}
