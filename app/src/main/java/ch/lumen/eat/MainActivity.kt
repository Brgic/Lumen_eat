package ch.lumen.eat

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val model: Model by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { EatTheme(model.accent, model.mode) { App(model) } }
    }
}

/** Kurze Meldung unten; [undo] ist der Zustand, zu dem „Rückgängig“ zurückkehrt. */
class Message(val text: String, val undo: State?)

/** Anzeige zum Abgleich: [error] = es hat zuletzt nicht geklappt */
class HaStatus(val text: String, val error: Boolean = false)

class Model(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("eat", 0)
    private val haPrefs = app.getSharedPreferences("ha", 0) // enthält den Token, vom Backup ausgenommen

    var state by mutableStateOf(Store.read(prefs.getString("state", null)).repair())
        private set
    var message by mutableStateOf<Message?>(null)
    var accent by mutableStateOf(prefs.getInt("accent", ACCENTS.keys.first()))
        private set
    var mode by mutableStateOf(Mode.entries.find { it.name == prefs.getString("mode", null) } ?: Mode.DARK)
        private set

    var ha by mutableStateOf(
        HaConfig(haPrefs.getString("url", "")!!, haPrefs.getString("token", "")!!, haPrefs.getString("list", "")!!, haPrefs.getString("listName", "")!!),
    )
        private set
    var haStatus by mutableStateOf<HaStatus?>(null)
        private set
    /** Listen zur Auswahl nach dem Verbinden */
    var haLists by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    /** Einträge auf der Liste, die nicht aus dem Plan stammen */
    var foreign by mutableStateOf<List<Remote>>(emptyList())
        private set

    private val lock = Mutex()
    private var pending: Job? = null

    init { save() }

    private fun save() = prefs.edit().putString("state", Store.write(state)).apply()

    fun set(next: State, text: String? = null) {
        val before = state
        state = next
        save()
        if (text != null) message = Message(text, before)
        if (ha.connected) syncSoon()
    }

    fun say(text: String) { message = Message(text, null) }

    fun look(accent: Int = this.accent, mode: Mode = this.mode) {
        this.accent = accent
        this.mode = mode
        prefs.edit().putInt("accent", accent).putString("mode", mode.name).apply()
    }

    // ---------------------------------------------------------------- Home Assistant

    private fun saveHa(c: HaConfig) {
        if (c.url != ha.url || c.list != ha.list) haPrefs.edit().remove("known").apply()
        ha = c
        haPrefs.edit().putString("url", c.url).putString("token", c.token).putString("list", c.list).putString("listName", c.listName).apply()
    }

    fun connect(address: String, token: String) = viewModelScope.launch {
        haStatus = HaStatus("Verbinde …")
        try {
            val url = HaClient.address(address)
            val t = token.filterNot { it.isWhitespace() }
            if (t.isEmpty()) throw HaError("Bitte den Token eintragen")
            val lists = withContext(Dispatchers.IO) { HaClient(url, t).lists() }
            if (lists.isEmpty()) throw HaError("In Home Assistant gibt es noch keine To-do-Liste. Leg dort zuerst eine an.")
            haLists = lists
            val pick = lists.find { it.first == ha.list } ?: lists.find { it.first == "todo.einkaufsliste" || it.first == "todo.shopping_list" } ?: lists.singleOrNull()
            lock.withLock { saveHa(HaConfig(url, t, pick?.first.orEmpty(), pick?.second.orEmpty())) }
            if (pick != null) sync() else haStatus = HaStatus("Verbunden. Wähle jetzt die Liste.")
        } catch (e: Exception) {
            haStatus = HaStatus(e.haText(), true)
        }
    }

    fun chooseList(list: Pair<String, String>) = viewModelScope.launch {
        lock.withLock { saveHa(ha.copy(list = list.first, listName = list.second)); foreign = emptyList() }
        sync()
    }

    /** Vergisst Adresse und Token. Einträge in Home Assistant bleiben stehen. */
    fun disconnect() = viewModelScope.launch {
        pending?.cancel()
        lock.withLock {
            haPrefs.edit().clear().apply()
            ha = HaConfig()
            haLists = emptyList()
            foreign = emptyList()
            haStatus = null
        }
    }

    private fun syncSoon() {
        pending?.cancel()
        pending = viewModelScope.launch { delay(700); viewModelScope.launch { sync() } }
    }

    suspend fun sync() = lock.withLock {
        val c = ha
        if (!c.connected) return@withLock
        val sent = wishes(state)
        try {
            val r = withContext(Dispatchers.IO) {
                Sync.run(HaClient(c.url, c.token).list(c.list), sent, HaStore.readKnown(haPrefs.getString("known", null))) {
                    haPrefs.edit().putString("known", HaStore.writeKnown(it)).apply()
                }
            }
            foreign = r.foreign.filter { !it.done }
            val next = state.pull(r.pulled, sent)
            if (next != state) { state = next; save() }
            haStatus = HaStatus("Abgeglichen mit „${c.listName}“")
        } catch (e: Exception) {
            haStatus = HaStatus(e.haText(), true)
        }
    }

    /** Hakt einen fremden Eintrag ab. */
    fun finish(item: Remote) = viewModelScope.launch {
        lock.withLock {
            val c = ha
            try {
                withContext(Dispatchers.IO) { HaClient(c.url, c.token).list(c.list).update(item.uid, null, true) }
                foreign = foreign - item
            } catch (e: Exception) {
                say(e.haText())
            }
        }
    }

    private fun Exception.haText(): String {
        if (this is kotlinx.coroutines.CancellationException) throw this
        return (this as? HaError)?.message ?: "Home Assistant antwortet unerwartet"
    }
}
