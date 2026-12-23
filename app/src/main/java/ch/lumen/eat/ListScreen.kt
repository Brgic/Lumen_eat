package ch.lumen.eat

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

private fun money(t: String) = t.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0.0

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.listScreen(model: Model, bill: Bill, openPrice: (String) -> Unit) {
    val s = model.state
    val done = bill.items.count { it.checked } + s.extras.count { "x${it.id}" in s.checked }
    block("title", 18) {
        Column {
            Text("Einkaufsliste", style = MaterialTheme.typography.headlineMedium)
            Note("$done von ${bill.items.size + s.extras.size} im Wagen. Öl, Essig, Salz, Gewürze und Bouillon sind nicht eingerechnet.")
            model.haStatus?.let { if (model.ha.connected) Note(if (it.error) "${it.text}. Häkchen werden nachgeholt, sobald es wieder geht." else it.text) }
        }
    }
    if (s.shops.size > 1 && bill.items.isNotEmpty()) block("compare", 14) { Compare(s, bill) }

    val shops = if (s.split) s.shops else listOf(bill.best)
    for (shop in shops) {
        val here = bill.items.filter { it.shop == shop }
        if (here.isEmpty()) continue
        block("shop$shop", 22) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(SHOPS[shop], style = MaterialTheme.typography.headlineSmall)
                Text(chf(here.sumOf { it.cost }), style = MaterialTheme.typography.headlineSmall)
            }
        }
        for ((aisle, items) in here.groupBy { it.ingredient.aisle }.toSortedMap()) {
            block("aisle$shop-$aisle", 14) { Text(AISLES[aisle], style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items.forEach { block("i${it.ingredient.key}") { ItemRow(model, it, openPrice) } }
        }
    }
    if (s.extras.isNotEmpty()) {
        block("extras", 22) { Text("Eigene Artikel", style = MaterialTheme.typography.headlineSmall) }
        s.extras.forEach { x ->
            block("x${x.id}") {
                val key = "x${x.id}"
                CheckRow(x.name, null, key in s.checked, { on -> model.set(s.copy(checked = if (on) s.checked + (key to 1) else s.checked - key)) }) {
                    if (x.price > 0) Text(chf(x.price), style = MaterialTheme.typography.titleMedium)
                    IconButton({ model.set(s.copy(extras = s.extras - x, checked = s.checked - key), "Artikel entfernt") }) { Icon(Icons.Default.Close, "${x.name} entfernen") }
                }
            }
        }
    }
    if (model.foreign.isNotEmpty()) {
        block("foreign", 22) { Text("Auch auf der Liste", style = MaterialTheme.typography.headlineSmall) }
        model.foreign.forEach { r -> block("r${r.uid}") { CheckRow(r.name, "aus Home Assistant", false, { model.finish(r) }) {} } }
    }
    block("add", 18) { AddExtra(model) }
    if (bill.atHome.isNotEmpty()) block("home", 22) {
        Column {
            Text("Schon zuhause", style = MaterialTheme.typography.headlineSmall)
            Note("Antippen, um es wieder auf die Liste zu setzen.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                bill.atHome.forEach { i -> AssistChip({ model.set(s.copy(home = s.home - i.key)) }, { Text(i.name) }) }
            }
        }
    }
    block("actions", 18) {
        val context = LocalContext.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shoppingText(s))
                try { context.startActivity(Intent.createChooser(send, "Einkaufsliste teilen")) } catch (_: ActivityNotFoundException) { model.say("Keine App zum Teilen gefunden") }
            }, Modifier.weight(1f).height(56.dp)) {
                Icon(Icons.Default.Share, null, Modifier.padding(end = 8.dp))
                Text("Teilen")
            }
            OutlinedButton({ model.set(s.copy(checked = emptyMap()), "Häkchen entfernt") }, Modifier.weight(1f).height(56.dp), enabled = done > 0) { Text("Häkchen weg") }
        }
    }
    block("prices", 14) { Note("Preise sind Richtwerte, keine Live-Preise. Tippe auf einen Preis, um ihn zu korrigieren; die App merkt ihn sich. Abstand zwischen den Läden nach K-Tipp-Warenkorb vom August 2025.") }
}

@Composable
fun Note(text: String) = Text(text, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Compare(s: State, bill: Bill) {
    val rows = s.shops.sortedBy { bill.perShop[it] }.map { Triple(SHOPS[it], bill.perShop[it], !s.split && it == bill.best) } +
        Triple("Verteilt", bill.splitCost, s.split)
    val max = rows.maxOf { it.second }.coerceAtLeast(1.0)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (name, cost, best) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.width(76.dp), style = MaterialTheme.typography.titleSmall)
                Box(Modifier.weight(1f).height(24.dp)) {
                    Box(
                        Modifier.fillMaxWidth((cost / max).toFloat()).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                            .background(if (best) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
                    )
                }
                Text(chf(cost), Modifier.width(76.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun CheckRow(title: String, sub: String?, on: Boolean, change: (Boolean) -> Unit, end: @Composable () -> Unit) = Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).toggleable(on, role = Role.Checkbox, onValueChange = change).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(on, null, Modifier.padding(end = 14.dp))
            Column {
                Text(
                    title, style = MaterialTheme.typography.titleMedium, textDecoration = if (on) TextDecoration.LineThrough else null,
                    color = if (on) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        end()
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ItemRow(model: Model, item: Item, openPrice: (String) -> Unit) {
    val s = model.state
    val i = item.ingredient
    CheckRow(
        i.name, "${item.packs} × ${packLabel(i)}, gebraucht ${amount(i, item.need)}", item.checked,
        { on -> model.set(s.copy(checked = if (on) s.checked + (i.key to item.packs) else s.checked - i.key)) },
    ) {
        TextButton({ openPrice(i.key) }) { Text(chf(item.cost), textDecoration = TextDecoration.Underline) }
        TextButton({ model.set(s.copy(home = s.home + i.key), "${i.name} ist zuhause") }) { Text("Hab ich", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun AddExtra(model: Model) {
    var name by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    fun add() {
        if (name.isBlank()) return
        val s = model.state
        model.set(s.copy(extras = s.extras + Extra(System.currentTimeMillis().toString(36), name.trim(), money(price))))
        name = ""
        price = ""
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            name, { name = it.take(60) }, Modifier.weight(1f), label = { Text("Noch etwas") }, singleLine = true,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            price, { price = it.take(7) }, Modifier.width(92.dp), label = { Text("CHF") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { add() },
        )
        FilledIconButton(
            ::add, Modifier.padding(top = 8.dp)
        ) { Icon(Icons.Default.Add, "Artikel hinzufügen") }
    }
}

@Composable
fun PriceDialog(model: Model, key: String, close: () -> Unit) {
    val s = model.state
    val i = INGREDIENT_BY_KEY.getValue(key)
    val text = remember(key) { mutableStateMapOf<Int, String>().apply { s.shops.forEach { put(it, chf(s.price(i, it))) } } }
    AlertDialog(
        close,
        title = { Text(i.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Preis in CHF für ${packLabel(i)}")
                s.shops.forEach { shop ->
                    OutlinedTextField(
                        text[shop].orEmpty(), { text[shop] = it.take(7) }, label = { Text(SHOPS[shop]) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
            }
        },
        confirmButton = {
            TextButton({
                val own = s.prices[key].orEmpty().toMutableMap()
                s.shops.forEach { shop ->
                    val v = money(text[shop].orEmpty())
                    if (v > 0 && chf(v) != chf(s.price(i, shop))) own[shop] = v
                }
                model.set(s.copy(prices = s.prices + (key to own)), "Preis gemerkt")
                close()
            }) { Text("Merken") }
        },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}
