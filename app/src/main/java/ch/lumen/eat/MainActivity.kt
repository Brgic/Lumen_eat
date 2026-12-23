package ch.lumen.eat

import android.app.Application
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

class MainActivity : ComponentActivity() {
    private val model: Model by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Oben liegt immer die gelbe Kopfzeile, darum dunkle Statussymbole
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        setContent { EatTheme { App(model) } }
    }
}

/** Kurze Meldung unten; [undo] ist der Zustand, zu dem „Rückgängig“ zurückkehrt. */
class Message(val text: String, val undo: State?)

class Model(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("eat", 0)

    var state by mutableStateOf(Store.read(prefs.getString("state", null)).repair())
        private set
    var message by mutableStateOf<Message?>(null)

    init { save() }

    private fun save() = prefs.edit().putString("state", Store.write(state)).apply()

    fun set(next: State, text: String? = null) {
        val before = state
        state = next
        save()
        if (text != null) message = Message(text, before)
    }

    fun say(text: String) { message = Message(text, null) }
    fun undo(to: State) = set(to)
}
