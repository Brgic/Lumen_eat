package ch.lumen.eat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Liste im Speicher, verhält sich wie Home Assistant */
private class Fake : TodoList {
    var data = listOf<Remote>()
    var failAfter = Int.MAX_VALUE
    private var id = 0
    private fun step() { if (failAfter-- <= 0) throw HaError("weg") }
    override fun items(): List<Remote> { step(); return data }
    override fun add(name: String) { step(); data = data + Remote("u${id++}", name, false) }
    override fun update(uid: String, name: String?, done: Boolean?) {
        step()
        data = data.map { if (it.uid == uid) it.copy(name = name ?: it.name, done = done ?: it.done) else it }
    }
    override fun remove(uids: List<String>) { step(); data = data.filter { it.uid !in uids } }
    fun tick(name: String, on: Boolean = true) { data = data.map { if (it.name == name) it.copy(done = on) else it } }
}

class SyncTest {
    private val a = Wish("a", "Äpfel, 1 × 1 kg", false)
    private val b = Wish("b", "Brot, 1 × 500 g", false)

    @Test fun legtAnUndBleibtRuhig() {
        val f = Fake().apply { data = listOf(Remote("fremd", "Milch", false)) }
        val r = Sync.run(f, listOf(a, b), emptyMap())
        assertEquals(listOf("Milch", a.name, b.name), f.data.map { it.name })
        assertEquals(listOf("Milch"), r.foreign.map { it.name })
        val r2 = Sync.run(f, listOf(a, b), r.known)
        assertEquals(3, f.data.size)
        assertEquals(r.known, r2.known)
        assertTrue(r2.pulled.isEmpty())
    }

    @Test fun haekchenInBeideRichtungen() {
        val f = Fake()
        var k = Sync.run(f, listOf(a, b), emptyMap()).known
        f.tick(a.name)
        val r = Sync.run(f, listOf(a, b.copy(done = true)), k)
        assertEquals(mapOf("a" to true), r.pulled)
        assertTrue(f.data.all { it.done })
        k = r.known
        Sync.run(f, listOf(a, b.copy(done = true)), k) // in der App wieder geöffnet
        assertEquals(listOf(false, true), f.data.map { it.done })
    }

    @Test fun mengeAendernUndEntfernen() {
        val f = Fake().apply { data = listOf(Remote("fremd", "Milch", true)) }
        val k = Sync.run(f, listOf(a, b), emptyMap()).known
        Sync.run(f, listOf(a.copy(name = "Äpfel, 2 × 1 kg")), k)
        assertEquals(listOf("Milch", "Äpfel, 2 × 1 kg"), f.data.map { it.name })
    }

    @Test fun inHomeAssistantGeloeschtGiltAlsErledigt() {
        val f = Fake()
        var r = Sync.run(f, listOf(a), emptyMap())
        f.data = emptyList()
        r = Sync.run(f, listOf(a), r.known)
        assertEquals(mapOf("a" to true), r.pulled)
        r = Sync.run(f, listOf(a.copy(done = true)), r.known)
        assertTrue(f.data.isEmpty())
        Sync.run(f, listOf(a), r.known) // Häkchen in der App weg: wieder auf die Liste
        assertEquals(1, f.data.size)
    }

    @Test fun abbruchVerdoppeltNichts() {
        for (n in 0..6) {
            val f = Fake().apply { failAfter = n }
            var k: Map<String, Known> = emptyMap()
            runCatching { Sync.run(f, listOf(a, b), k) { k = it } }
            f.failAfter = Int.MAX_VALUE
            Sync.run(f, listOf(a, b), k)
            assertEquals("n=$n", listOf(a.name, b.name), f.data.map { it.name })
        }
    }

    @Test fun alterErledigterEintragWirdNichtUebernommen() {
        val f = Fake().apply { data = listOf(Remote("alt", a.name, true)) }
        val r = Sync.run(f, listOf(a), emptyMap())
        assertEquals(2, f.data.size)
        assertTrue(r.pulled.isEmpty())
    }

    @Test fun zustandUebernimmtNurUnveraenderteHaekchen() {
        val s = State().newPlan(Random(3))
        val sent = wishes(s)
        val (x, y) = sent.map { it.key }
        val now = s.copy(checked = mapOf(y to 99)) // inzwischen in der App abgehakt
        val n = now.pull(mapOf(x to true, y to false), sent)
        assertTrue(wishes(n).first { it.key == x }.done)
        assertTrue(wishes(n).first { it.key == y }.done)
    }

    @Test fun adressen() {
        assertEquals("http://192.168.1.10:8123", HaClient.address("192.168.1.10"))
        assertEquals("http://homeassistant.local:8123", HaClient.address(" http://homeassistant.local:8123/ "))
        assertEquals("https://meins.ui.nabu.casa", HaClient.address("meins.ui.nabu.casa"))
        for (bad in listOf("", "http://meins.ui.nabu.casa", "http://8.8.8.8:8123", "ftp://a.local", "http://10.0.0.1.evil.com", "a b"))
            assertTrue(bad, runCatching { HaClient.address(bad) }.exceptionOrNull() is HaError)
    }
}
