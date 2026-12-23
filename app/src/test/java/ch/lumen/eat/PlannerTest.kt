package ch.lumen.eat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlannerTest {
    private val rnd = Random(7)
    private val full = State(meals = setOf('f', 'm', 'a'))

    @Test fun planPasstInsBudget() {
        for (b in listOf(80, 100, 140)) {
            val s = State(budget = b).newPlan(rnd)
            assertEquals(14, s.plan.size)
            assertTrue("$b: ${Bill(s).total}", Bill(s).left >= 0)
        }
    }

    @Test fun jedeErnaehrungFuelltDiePlaetze() {
        for (d in Diet.entries) {
            val s = full.copy(diets = setOf(d)).repair(rnd)
            assertEquals(21, s.plan.size)
            assertTrue(s.plan.values.all { d in RECIPE_BY_ID.getValue(it).diets })
        }
    }

    @Test fun ausgeschlosseneZutatenKommenNichtVor() {
        val s = full.newPlan(rnd).copy(noGroups = setOf("schwein", "milch"), noIngredients = setOf("zwiebel")).repair(rnd)
        s.plan.values.flatMap { RECIPE_BY_ID.getValue(it).parts }.map { it.ingredient }.forEach {
            assertTrue(it.name, "schwein" !in it.groups && "milch" !in it.groups && it.key != "zwiebel")
        }
    }

    @Test fun behalteneGerichteBleiben() {
        val s = State().newPlan(rnd).let { it.copy(locked = setOf("0m", "3a")) }
        val n = s.newPlan(rnd)
        assertEquals(s.plan["0m"], n.plan["0m"])
        assertEquals(s.plan["3a"], n.plan["3a"])
    }

    @Test fun summeStimmtMitListeUeberein() {
        for (split in listOf(false, true)) {
            val b = Bill(State(split = split).newPlan(rnd))
            assertEquals(b.mealCost, b.items.sumOf { it.cost }, 0.001)
        }
    }

    @Test fun eigenerPreisUndVorratZaehlen() {
        val s = State().newPlan(rnd)
        val item = Bill(s).items.maxBy { it.cost }
        assertTrue(Bill(s.copy(home = setOf(item.ingredient.key))).total < Bill(s).total)
        val own = s.copy(shops = listOf(item.shop), prices = mapOf(item.ingredient.key to mapOf(item.shop to 99.0)))
        assertTrue(Bill(own).total > Bill(s).total)
    }

    @Test fun nichtsPassendesGibtLeerenPlan() {
        val s = State().newPlan(rnd).copy(noGroups = GROUPS.keys.toSet(), diets = Diet.entries.toSet(), maxMinutes = 5).repair(rnd)
        assertTrue(s.plan.isEmpty())
        assertEquals(0.0, Bill(s).total, 0.0)
        assertEquals(null, s.swap("0m", rnd))
    }
}
