package ch.lumen.eat

import org.junit.Assert.assertEquals
import org.junit.Test

class StoreTest {
    @Test fun hinUndZurueck() {
        val s = State(
            budget = 95, kids = 2, shops = listOf(1, 3), split = true, diets = setOf(Diet.KETO), noGroups = setOf("fisch"),
            noIngredients = setOf("lauch"), meals = setOf('f'), home = setOf("reis"), prices = mapOf("reis" to mapOf(3 to 2.5)),
            extras = listOf(Extra("a", "Kaffee \"gemahlen\"", 7.9)), checked = mapOf("reis" to 1),
        ).newPlan().copy(locked = setOf("0f"), checked = mapOf("ei" to 2))
        assertEquals(s, Store.read(Store.write(s)))
    }

    @Test fun kaputtesGibtStandard() {
        assertEquals(State(), Store.read(null))
        assertEquals(State(), Store.read("{kaputt"))
        assertEquals(State(), Store.read("{\"plan\":{\"0m\":\"m1\"},\"prices\":{\"reis\":5}}"))
    }
}
