package ch.lumen.eat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private fun <T> Set<T>.toggle(x: T) = if (x in this) this - x else this + x

fun LazyListScope.optionsScreen(model: Model) {
    val s = model.state
    val adapted = "Plan angepasst"

    section("Budget") { Budget(model) }
    section("Personen") {
        Stepper("Erwachsene", s.adults, 1..12) { model.set(s.copy(adults = it)) }
        Stepper("Kinder", s.kids, 0..10) { model.set(s.copy(kids = it)) }
        Note("Kinder zählen als 0.6 Portionen.")
    }
    section("Läden") {
        Chips(SHOPS.indices.toList(), { SHOPS[it] }, { it in s.shops }) {
            val n = s.shops.toSet().toggle(it).sorted()
            if (n.isEmpty()) model.say("Mindestens ein Laden muss bleiben") else model.set(s.copy(shops = n))
        }
        Chips(listOf(false, true), { if (it) "Auf Läden verteilen" else "Alles im günstigsten Laden" }, { it == s.split }) { model.set(s.copy(split = it)) }
    }
    section("Ernährung") {
        Chips(Diet.entries, { it.label }, { it in s.diets }) { d ->
            val conflict = mapOf(Diet.KETO to Diet.LOW_CARB, Diet.LOW_CARB to Diet.KETO, Diet.VEGAN to Diet.VEGETARIAN, Diet.VEGETARIAN to Diet.VEGAN)[d]
            val n = if (d in s.diets) s.diets - d else s.diets + d - setOfNotNull(conflict)
            model.set(s.copy(diets = n).repair(), adapted)
        }
        val rules = if (s.diets.isEmpty()) "Mehrere lassen sich kombinieren." else s.diets.joinToString(" ") { "${it.label}: ${it.rule}." }
        Note("$rules Passend: ${s.candidates('m').size} Hauptgerichte, ${s.candidates('f').size} Frühstücke. Nährwerte sind Richtwerte ohne Bratöl und Dressing.")
        if (Diet.KETO in s.diets) Note("Bei Diabetes, Medikamenten oder Schwangerschaft Keto zuerst mit dem Arzt besprechen.")
    }
    section("Das essen wir nicht") {
        Chips(GROUPS.keys.toList(), { GROUPS.getValue(it) }, { it in s.noGroups }, no = true) { model.set(s.copy(noGroups = s.noGroups.toggle(it)).repair(), adapted) }
        var q by rememberSaveable { mutableStateOf("") }
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text("Einzelne Zutat suchen") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
        val hits = INGREDIENTS.filter { it.key in s.noIngredients || q.isNotBlank() && it.name.contains(q.trim(), true) }
        if (hits.isEmpty() && q.isNotBlank()) Note("Kommt in keinem Rezept vor.")
        Chips(hits, { it.name }, { it.key in s.noIngredients }, no = true) { model.set(s.copy(noIngredients = s.noIngredients.toggle(it.key)).repair(), adapted) }
        Note("Bei Allergien immer die Packung prüfen, auch bei Gewürzen und Bouillon. Die Einteilung hier ist nur eine Hilfe.")
    }
    section("Plan") {
        Chips(MEALS.keys.toList(), { MEALS.getValue(it) }, { it in s.meals }) {
            val n = s.meals.toggle(it)
            if (n.isEmpty()) model.say("Mindestens eine Mahlzeit muss bleiben") else model.set(s.copy(meals = n).repair())
        }
        Stepper("Tage", s.days, 1..7) { model.set(s.copy(days = it).repair()) }
        Text("Erster Tag", style = MaterialTheme.typography.titleMedium)
        Chips(WEEKDAYS.indices.toList(), { WEEKDAYS[it].take(2) }, { it == s.start }) { model.set(s.copy(start = it)) }
        Text("Kochzeit höchstens", style = MaterialTheme.typography.titleMedium)
        Chips(listOf(20, 30, 45, 99), { if (it == 99) "Egal" else "$it Min." }, { it == s.maxMinutes }) { model.set(s.copy(maxMinutes = it).repair(), adapted) }
    }
    section("Home Assistant") { HaSettings(model) }
    section("Aussehen") { Look(model) }
}

fun LazyListScope.section(title: String, content: @Composable () -> Unit) = block(title, 14) {
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun Budget(model: Model) {
    val s = model.state
    var text by rememberSaveable { mutableStateOf("${s.budget}") }
    // Nur nachziehen, wenn der Wert von aussen kommt (Regler, Rückgängig)
    LaunchedEffect(s.budget) { if (text.toIntOrNull() != s.budget) text = "${s.budget}" }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            text, { t ->
                text = t.filter(Char::isDigit).take(4)
                text.toIntOrNull()?.takeIf { it >= 5 }?.let { model.set(model.state.copy(budget = it)) }
            }, Modifier.width(140.dp), prefix = { Text("CHF ") }, singleLine = true, textStyle = MaterialTheme.typography.titleLarge,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Text(
            "etwa ${chf(s.budget / s.portions / s.slots.size)} pro Portion", Modifier.padding(start = 14.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Slider(
        s.budget.toFloat().coerceIn(20f, 400f), { model.set(model.state.copy(budget = (it / 5).roundToInt() * 5)) }, valueRange = 20f..400f,
        colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
private fun Stepper(label: String, value: Int, range: IntRange, change: (Int) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    val colors = IconButtonDefaults.filledTonalIconButtonColors(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
    FilledTonalIconButton({ change(value - 1) }, enabled = value > range.first, colors = colors) { Text("−", style = MaterialTheme.typography.titleLarge) }
    Text("$value", Modifier.width(52.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
    FilledTonalIconButton({ change(value + 1) }, enabled = value < range.last, colors = colors) { Icon(Icons.Default.Add, "$label mehr") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Chips(items: List<T>, label: (T) -> String, on: (T) -> Boolean, no: Boolean = false, click: (T) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { x ->
            FilterChip(
                on(x), { click(x) }, { Text(label(x), textDecoration = if (no && on(x)) TextDecoration.LineThrough else null) },
                colors = if (no) FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.errorContainer, selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer)
                else FilterChipDefaults.filterChipColors(),
            )
        }
    }
