package ch.lumen.eat

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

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
        if (r == SnackbarResult.ActionPerformed && m.undo != null) model.set(m.undo)
        if (model.message === m) model.message = null
    }
    BackHandler(tab != 0) { tab = 0 }
    // Solange die App offen ist, regelmässig abgleichen, damit Häkchen anderer Geräte ankommen
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, model.ha) {
        if (model.ha.connected) owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { model.sync(); delay(10_000) }
        }
    }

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
                item(key = "head") { Header(model, bill) }
                when (tab) {
                    0 -> planScreen(model, bill) { openSlot = it }
                    1 -> listScreen(model, bill) { openPrice = it }
                    else -> optionsScreen(model)
                }
            }
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(MaterialTheme.colorScheme.background))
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
private fun Header(model: Model, bill: Bill) {
    val s = model.state
    val over = bill.left < 0
    val colors = MaterialTheme.colorScheme
    val part by animateFloatAsState((bill.total / s.budget).toFloat().coerceIn(0f, 1f), label = "budget")
    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Logo(Modifier.size(34.dp))
            Text("Lumen Eat", Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleLarge)
            if (model.ha.connected) {
                val bad = model.haStatus?.error == true
                Box(Modifier.size(9.dp).clip(CircleShape).background(if (bad) colors.error else colors.primary))
                Text(if (bad) "offline" else "Home Assistant", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surfaceContainer).padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val (francs, cents) = chf(bill.total).split('.')
                Row {
                    val big = TextStyle(fontFamily = Display, fontWeight = FontWeight(700), color = colors.onSurface)
                    Text(francs, Modifier.alignByBaseline(), style = big.copy(fontSize = if (francs.length > 3) 44.sp else 56.sp, letterSpacing = (-1).sp))
                    Text(".$cents", Modifier.alignByBaseline(), style = big.copy(fontSize = 26.sp, color = colors.onSurfaceVariant))
                }
                Column(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(if (over) colors.errorContainer else colors.tertiaryContainer)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val on = if (over) colors.onErrorContainer else colors.onTertiaryContainer
                    Text(if (over) "zu viel" else "noch frei", color = on, style = MaterialTheme.typography.labelMedium)
                    Text(chf(kotlin.math.abs(bill.left)), color = on, style = MaterialTheme.typography.titleLarge)
                }
            }
            Wave(part, if (over) colors.error else colors.primary, colors.surfaceContainerHighest, Modifier.fillMaxWidth().padding(top = 12.dp).height(18.dp))
            val people = s.adults + s.kids
            val info = listOf(
                "Geschätzt, von CHF ${s.budget}", if (people == 1) "1 Person" else "$people Personen",
                if (s.split) "auf Läden verteilt" else SHOPS[bill.best],
            ) + s.diets.map { it.label }
            Text(info.joinToString(" · "), Modifier.padding(top = 10.dp), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Wellen-Fortschritt wie in Lumen Drive: gefüllter Teil als Welle, Rest als gerade Linie. */
@Composable
private fun Wave(part: Float, color: Color, track: Color, modifier: Modifier) = Canvas(modifier) {
    val w = 5.dp.toPx()
    val mid = size.height / 2
    val end = w / 2 + (size.width - w) * part
    val gap = w * 1.6f
    if (end + gap < size.width - w / 2) drawLine(track, Offset(end + gap, mid), Offset(size.width - w / 2, mid), w, StrokeCap.Round)
    val length = 30.dp.toPx()
    val path = Path().apply {
        moveTo(w / 2, mid)
        var x = w / 2
        while (x < end) {
            x = minOf(x + 3f, end)
            // zum Rand hin auslaufen, damit die Enden sauber auf der Linie liegen
            val fade = minOf(1f, (x - w / 2) / length, (end - x) / length)
            lineTo(x, mid + kotlin.math.sin((x - w / 2) / length * 2 * Math.PI).toFloat() * 4.dp.toPx() * fade)
        }
    }
    drawPath(path, color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
