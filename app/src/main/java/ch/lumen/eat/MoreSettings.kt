package ch.lumen.eat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun HaSettings(model: Model) {
    val ha = model.ha
    val status = model.haStatus
    val ready = ha.url.isNotEmpty() && ha.token.isNotEmpty()
    if (ready) {
        Text(ha.url, style = MaterialTheme.typography.titleMedium)
        if (model.haLists.size > 1) Chips(model.haLists, { it.second }, { it.first == ha.list }) { model.chooseList(it) }
    } else {
        Note("Einkaufsliste und Häkchen laufen dann in beide Richtungen, zum Beispiel für die Home-Assistant-App auf einem zweiten Handy.")
        var url by rememberSaveable { mutableStateOf("") }
        var token by remember { mutableStateOf("") } // bewusst nicht im gespeicherten Zustand
        OutlinedTextField(
            url, { url = it }, Modifier.fillMaxWidth(), label = { Text("Adresse") }, placeholder = { Text("192.168.1.10:8123") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        )
        OutlinedTextField(
            token, { token = it }, Modifier.fillMaxWidth(), label = { Text("Token") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Note("Token erstellen: in Home Assistant auf dein Profil, Reiter „Sicherheit“, ganz unten „Langlebige Zugriffstoken“.")
        Button({ model.connect(url, token) }, Modifier.fillMaxWidth().height(56.dp)) { Text("Verbinden") }
    }
    if (status != null) Text(
        status.text, style = MaterialTheme.typography.bodyMedium,
        color = if (status.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (ready) {
        Note("Die App ändert nur ihre eigenen Einträge: Was der Plan nicht mehr braucht, entfernt sie von der Liste. Anderes bleibt stehen.")
        OutlinedButton({ model.disconnect() }, Modifier.fillMaxWidth().height(56.dp)) { Text("Verbindung trennen") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Look(model: Model) {
    Chips(Mode.entries, { it.label }, { it == model.mode }) { model.look(mode = it) }
    Text("Akzentfarbe: ${ACCENTS[model.accent] ?: "Eigene"}", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ACCENTS.forEach { (color, name) ->
            val on = color == model.accent
            Box(
                Modifier.size(48.dp).clip(if (on) RoundedCornerShape(16.dp) else CircleShape).background(Color(color))
                    .selectable(on, role = Role.RadioButton) { model.look(accent = color) }.semantics { contentDescription = name },
                Alignment.Center,
            ) { if (on) Icon(Icons.Default.Check, null, tint = if (lch(color)[0] > 60) Color(0xFF1A1C1E) else Color.White) }
        }
    }
}
