package vn.qltc.sokysu

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.ConnectionStore
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.Repository
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.SyncLog
import vn.qltc.sokysu.data.Topup
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.LedgerApp
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val model: LedgerModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { LedgerApp(model) }
    }

    override fun onResume() {
        super.onResume()
        model.resume()
    }
}

data class Snapshot(
    val demo: Boolean = false,
    val entries: List<Entry> = emptyList(),
    val cards: List<WalletCard> = emptyList(),
    val topups: List<Topup> = emptyList(),
    val logs: List<SyncLog> = emptyList(),
    val loaded: Boolean = false,
) {
    val activeEntries get() = entries.filter(Entry::active)
    val pending get() = entries.count { it.sync != SYNCED } + cards.count { it.sync != SYNCED } +
        topups.count { it.sync != SYNCED }
}

data class SyncState(val connected: Boolean = false, val running: Boolean = false, val message: String = "")

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerModel(application: Application) : AndroidViewModel(application) {
    private val live = Repository(
        Room.databaseBuilder(application, LedgerDatabase::class.java, "ledger.db").build(),
        ConnectionStore(application),
    )
    private val sample by lazy {
        Repository(Room.inMemoryDatabaseBuilder(application, LedgerDatabase::class.java).build())
    }
    private val demoMode = MutableStateFlow(false)
    private val current get() = if (demoMode.value) sample else live
    val snapshot = demoMode.flatMapLatest { demo ->
        val dao = (if (demo) sample else live).dao
        combine(dao.entries(), dao.cards(), dao.topups(), dao.logs()) { entries, cards, topups, logs ->
            Snapshot(demo, entries, cards, topups, logs, loaded = true)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Snapshot())
    private val prefs = application.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    private val _language = MutableStateFlow(AppLang.fromCode(prefs.getString("language", AppLang.EN.code)))
    val language = _language.asStateFlow()

    fun setLanguage(lang: AppLang) {
        prefs.edit().putString("language", lang.code).apply()
        _language.value = lang
    }

    private val _today = MutableStateFlow(LocalDate.now())
    val today = _today.asStateFlow()
    private val _sync = MutableStateFlow(SyncState())
    val sync = _sync.asStateFlow()
    private val _connection = MutableStateFlow<Connection?>(null)
    val connection = _connection.asStateFlow()

    fun resume() {
        _today.value = LocalDate.now()
        syncNow()
    }

    fun syncNow() {
        if (_sync.value.running) return
        _sync.value = _sync.value.copy(running = true)
        viewModelScope.launch {
            try {
                val connection = live.connection()
                _connection.value = connection
                _sync.value = SyncState(connection != null, running = true)
                val result = if (connection != null && !demoMode.value) live.sync() else ""
                _sync.value = SyncState(connection != null, message = result)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _sync.value = SyncState(message = "Không đọc được cấu hình Google Sheets")
            }
        }
    }

    suspend fun configure(url: String, token: String) {
        live.connect(url, token)
        _connection.value = live.connection()
        _sync.value = _sync.value.copy(connected = _connection.value != null, message = "")
    }

    suspend fun showDemo() {
        sample.seed()
        demoMode.value = true
    }

    fun exitDemo() {
        demoMode.value = false
    }

    suspend fun <T> edit(action: suspend Repository.() -> T): T = current.action()
}
