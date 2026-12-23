package ch.lumen.eat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val TABS = listOf("Menüplan" to Icons.Default.DateRange, "Einkauf" to Icons.Default.ShoppingCart, "Einstellen" to Icons.Default.Settings)

@Composable
fun App(model: Model) {
    val s = model.state
    val bill = remember(s) { Bill(s) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openSlot by rememberSaveable { mutableStateOf<String?>(null) }
    var openPrice by rememberSaveable { mutableStateOf<String?>(null) }
    val snack = remember { SnackbarHostState() }

    LaunchedEffect(model.message) {
        val m = model.message ?: return@LaunchedEffect
        snack.currentSnackbarData?.dismiss()
        val r = snack.showSnackbar(m.text, if (m.undo != null) "Rückgängig" else null, duration = SnackbarDuration.Short)
        if (r == SnackbarResult.ActionPerformed && m.undo != null) model.undo(m.undo)
        if (model.message === m) model.message = null
    }
    BackHandler(tab != 0) { tab = 0 }

    val lists = List(TABS.size) { rememberLazyListState() }
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                TABS.forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, null) }, label = { Text(name) },
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding()).imePadding(), Alignment.TopCenter) {
            LazyColumn(
                Modifier.fillMaxSize(), state = lists[tab],
                contentPadding = PaddingValues(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "head") { Header(s, bill) }
                when (tab) {
                    0 -> planScreen(model, bill) { openSlot = it }
                    1 -> listScreen(model, bill) { openPrice = it }
                    else -> optionsScreen(model)
                }
            }
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(Yellow))
        }
    }
    openSlot?.let { slot -> RecipeSheet(model, slot) { openSlot = null } }
    openPrice?.let { key -> PriceDialog(model, key) { openPrice = null } }
}

/** Eintrag mit gemeinsamem Rand und begrenzter Breite für Tablets. */
fun LazyListScope.block(key: Any, top: Int = 0, content: @Composable () -> Unit) = item(key = key) {
    Box(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = top.dp)) { content() }
}

@Composable
private fun Header(s: State, bill: Bill) {
    val over = bill.left < 0
    val part by animateFloatAsState((bill.total / s.budget).toFloat().coerceIn(0f, 1f), label = "budget")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(Yellow),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)) {
            Text("Lumen Eat", color = Ink, style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val (francs, cents) = chf(bill.total).split('.')
                Row(verticalAlignment = Alignment.Top) {
                    val big = TextStyle(fontFamily = Display, fontWeight = FontWeight(800), color = Ink)
                    Text(francs, style = big.copy(fontSize = if (francs.length > 3) 64.sp else 84.sp, letterSpacing = (-3).sp))
                    Text(cents, Modifier.padding(start = 6.dp, top = 14.dp), style = big.copy(fontSize = 34.sp))
                }
                Column(
                    Modifier.rotate(-5f).clip(RoundedCornerShape(14.dp)).background(Red).padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(if (over) "zu viel" else "noch frei", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    Text(chf(kotlin.math.abs(bill.left)), color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
            }
            Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(Ink.copy(alpha = .15f))) {
                Box(Modifier.fillMaxWidth(part).fillMaxHeight().clip(CircleShape).background(if (over) Red else Ink))
            }
            val people = s.adults + s.kids
            val info = listOf(
                "Geschätzt, von CHF ${s.budget}", if (people == 1) "1 Person" else "$people Personen",
                if (s.split) "auf Läden verteilt" else SHOPS[bill.best],
            ) + s.diets.map { it.label }
            Text(info.joinToString(" · "), Modifier.padding(top = 10.dp), color = Ink, style = MaterialTheme.typography.titleSmall)
        }
    }
}
