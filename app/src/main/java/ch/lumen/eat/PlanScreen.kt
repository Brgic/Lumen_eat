package ch.lumen.eat

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlin.math.roundToInt

fun LazyListScope.planScreen(model: Model, bill: Bill, open: (String) -> Unit) {
    val s = model.state
    val gaps = s.slots.any { it !in s.plan }
    if (gaps) block("gaps", 16) { Warning("Für einige Mahlzeiten passt kein Rezept. Erlaube mehr Zutaten, mehr Kochzeit oder weniger Ernährungsvorgaben.") }
    if (bill.left < 0) block("over", 16) { Warning("Der Plan liegt über dem Budget. Pass ihn an oder erhöhe das Budget.") }
    block("buttons", 16) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                { model.set(s.newPlan(), "Neuer Plan erstellt") }, Modifier.weight(1f).height(56.dp),
            ) { Text("Neuer Plan") }
            if (bill.left < 0) OutlinedButton({
                val n = s.optimise(s.slots.filter { it !in s.locked })
                model.set(n, if (Bill(n).left < 0) "Günstiger geht es kaum" else "Plan angepasst")
            }, Modifier.weight(1f).height(56.dp)) { Text("Ans Budget") }
        }
    }
    for (day in 0 until s.days) block("day$day", 12) {
        Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
            Text(WEEKDAYS[(s.start + day) % 7], Modifier.padding(start = 18.dp, top = 14.dp, bottom = 2.dp), style = MaterialTheme.typography.titleLarge)
            s.slots.filter { it.dropLast(1) == "$day" }.forEachIndexed { i, slot ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)
                MealRow(model, slot, open)
            }
        }
    }
}

@Composable
private fun MealRow(model: Model, slot: String, open: (String) -> Unit) {
    val s = model.state
    val r = RECIPE_BY_ID[s.plan[slot]]
    val meal = MEALS.getValue(slot.last())
    Row(
        Modifier.fillMaxWidth().clickable(enabled = r != null) { open(slot) }.padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(r?.name ?: "Kein passendes Rezept", style = MaterialTheme.typography.titleMedium)
            val info = buildList {
                add(meal)
                if (r != null) {
                    add("${r.minutes} Min.")
                    if (Diet.LOW_CARB in s.diets || Diet.KETO in s.diets) add("${r.carbs.roundToInt()} g KH")
                    if (Diet.HIGH_PROTEIN in s.diets) add("${r.protein.roundToInt()} g Eiweiss")
                }
            }
            Text(info.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (r != null) {
            IconToggleButton(
                slot in s.locked, { on -> model.set(s.copy(locked = if (on) s.locked + slot else s.locked - slot)) },
                colors = IconButtonDefaults.iconToggleButtonColors(
                    contentColor = MaterialTheme.colorScheme.outline,
                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) { Icon(Icons.Default.Lock, "${r.name} behalten") }
            IconButton({
                val n = s.swap(slot)
                if (n == null) model.say("Kein anderes passendes Rezept") else model.set(n, "Gericht getauscht")
            }) { Icon(Icons.Default.Refresh, "${r.name} tauschen") }
        }
    }
}

@Composable
fun Warning(text: String) = Card(
    Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer),
) { Text(text, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeSheet(model: Model, slot: String, close: () -> Unit) {
    val s = model.state
    val r = RECIPE_BY_ID[s.plan[slot]]
    if (r == null) { close(); return }
    var choose by remember(slot) { mutableStateOf(false) }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        // Bildschirm beim Kochen anlassen
        val view = LocalView.current
        DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
        // Das Blatt hat ein eigenes Fenster: Leisten an die Farben der App anpassen
        val night = LocalPalette.current.night
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
            WindowCompat.getInsetsController(window, view).run {
                isAppearanceLightNavigationBars = !night
                isAppearanceLightStatusBars = !night
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("${WEEKDAYS[(s.start + slot.dropLast(1).toInt()) % 7]}, ${MEALS[slot.last()]} · ${r.minutes} Min.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(r.name, Modifier.padding(top = 4.dp, bottom = 16.dp), style = MaterialTheme.typography.headlineLarge)
            if (choose) {
                s.candidates(slot.last()).sortedBy { it.name }.forEach { c ->
                    Column(Modifier.fillMaxWidth().clickable {
                        if (c.id != r.id) model.set(s.copy(plan = s.plan + (slot to c.id)), "Gericht gewechselt")
                        close()
                    }.padding(vertical = 12.dp)) {
                        Text(c.name, style = MaterialTheme.typography.titleMedium)
                        Text("${c.minutes} Min. · ${(c.kcal / 10).roundToInt() * 10} kcal", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            } else {
                val people = s.adults + s.kids
                Text(if (people == 1) "Für 1 Person" else "Für $people Personen", style = MaterialTheme.typography.titleLarge)
                r.parts.forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), Arrangement.SpaceBetween) {
                        Text(p.ingredient.name, style = MaterialTheme.typography.bodyLarge)
                        Text(amount(p.ingredient, p.amount * s.portions), style = MaterialTheme.typography.titleMedium)
                    }
                }
                Text(
                    "Pro Portion etwa ${r.carbs.roundToInt()} g Kohlenhydrate, ${r.protein.roundToInt()} g Eiweiss, ${r.fat.roundToInt()} g Fett, ${(r.kcal / 10).roundToInt() * 10} kcal.",
                    Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("So geht es", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                r.steps.forEachIndexed { i, step ->
                    Row(Modifier.padding(vertical = 6.dp)) {
                        Text("${i + 1}", Modifier.padding(end = 14.dp), style = MaterialTheme.typography.titleMedium)
                        Text(step, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                FilledTonalButton({ choose = true }, Modifier.fillMaxWidth().padding(top = 14.dp).height(56.dp)) { Text("Anderes Gericht wählen") }
            }
        }
    }
}
