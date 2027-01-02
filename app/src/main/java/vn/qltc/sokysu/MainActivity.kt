package vn.qltc.sokysu

import android.animation.ValueAnimator
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.data.CARD_DUE_PREFIX
import vn.qltc.sokysu.data.CARD_RESET_PREFIX
import vn.qltc.sokysu.data.CATEGORY_PREF
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.CardResetRule
import vn.qltc.sokysu.data.CategoryBook
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.ConnectionStore
import vn.qltc.sokysu.data.Debt
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Preference
import vn.qltc.sokysu.data.Repository
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.SyncLog
import vn.qltc.sokysu.data.Topup
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.decodeCategories
import vn.qltc.sokysu.data.decodeDueRule
import vn.qltc.sokysu.data.decodeResetRule
import vn.qltc.sokysu.data.exchange
import vn.qltc.sokysu.data.overviewOf
import vn.qltc.sokysu.khoi.LockCover
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.GuideStore
import vn.qltc.sokysu.ui.LockedApp
import vn.qltc.sokysu.ui.stringsFor
import vn.qltc.sokysu.widget.LedgerWidget
import vn.qltc.sokysu.widget.WidgetRequest

class MainActivity : ComponentActivity() {
    private val model: LedgerModel by viewModels()
    private lateinit var gate: Gate

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        systemBars(model.skin.value)
        gate = Gate(this)
        secure()
        Reminder.schedule(this)
        RateSync.schedule(this)
        LedgerWidget.watch(this)
        val motion = AppMotion(this)
        // A restored activity still carries the intent it was first opened with.
        if (savedInstanceState == null) {
            model.request(intent)
            model.checkUpdate(manual = false)
            // Whoever comes for one thing, from the widget or a reminder, is taken straight to it.
            if (model.request.value == null && motion.scaleFactor > 0f && ValueAnimator.areAnimatorsEnabled()) model.opening = true
        }
        setMotionContent(motion) {
            val change = rememberSkinChange(model)
            val skin = change.worn
            LaunchedEffect(skin) { if (skin != dressed) systemBars(skin) }
            LaunchedEffect(gate.locked) { model.inSight = !gate.locked }
            val app = @Composable { SkinnedApp(model, change) }
            if (skin == Skin.BLOCK) LockedApp(gate, ::secure, { LockCover(it) }, app) else LockedApp(gate, ::secure, content = app)
        }
    }

    /** The skin the bars were last set for. Setting them again would undo what a page has chosen for itself. */
    private var dressed: Skin? = null

    /** The classic skin is always dark. The block one follows the phone, except for the bar at its foot, which is black either way. */
    private fun systemBars(skin: Skin) {
        dressed = skin
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(if (skin == Skin.BLOCK) SystemBarStyle.auto(clear, clear) else SystemBarStyle.dark(clear), SystemBarStyle.dark(clear))
        // Seen for a moment while the ledger opens; the theme's own is dark.
        val light = skin == Skin.BLOCK && resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        // Android keeps this choice for the next start, when the app itself cannot answer yet.
        if (Build.VERSION.SDK_INT >= 31) splashScreen.setSplashScreenTheme(if (skin == Skin.BLOCK) R.style.Theme_Ledger_Block else R.style.Theme_Ledger)
        window.setBackgroundDrawable(ColorDrawable(if (light) 0xFFDCDADA.toInt() else 0xFF0C1012.toInt()))
    }

    /** With the lock on, Recents and screenshots show nothing either. */
    private fun secure() {
        if (AppLock.chosen(this)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStart() {
        super.onStart()
        gate.started()
    }

    override fun onPause() {
        super.onPause()
        gate.paused()
    }

    override fun onStop() {
        super.onStop()
        gate.stopped()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        model.request(intent)
    }

    override fun onResume() {
        super.onResume()
        model.resume()
        gate.resumed()
        Reminder.clear(this)
    }
}

data class Snapshot(
    val demo: Boolean = false,
    /** Compared by identity, so noticing a change never walks through a long ledger on the main thread. */
    val index: LedgerIndex = LedgerIndex.EMPTY,
    val logs: List<SyncLog> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val checks: List<String> = emptyList(),
    val exchange: Exchange = Exchange(),
    val resetRules: Map<String, CardResetRule> = emptyMap(),
    val dueRules: Map<String, CardDueRule> = emptyMap(),
    val categories: CategoryBook = CategoryBook(),
    val debts: List<Debt> = emptyList(),
    val savings: List<Saving> = emptyList(),
    val loaded: Boolean = false,
) {
    val entries: List<Entry> get() = index.entries
    val cards: List<WalletCard> get() = index.cards
    val topups: List<Topup> get() = index.topups
    val activeEntries: List<Entry> get() = index.active
    val pending get() = index.pending
}

private fun <T : Any> List<Preference>.rules(prefix: String, decode: (String) -> T?): Map<String, T> =
    filter { it.name.startsWith(prefix) }.mapNotNull { pref -> decode(pref.value)?.let { pref.name.removePrefix(prefix) to it } }.toMap()

data class SyncState(val connected: Boolean = false, val running: Boolean = false, val message: String = "")

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerModel(application: Application) : AndroidViewModel(application) {
    private val live = Repository(
        LedgerDatabase.open(application),
        ConnectionStore(application),
    )
    private val sample by lazy {
        Repository(Room.inMemoryDatabaseBuilder(application, LedgerDatabase::class.java).build())
    }
    val guide = GuideStore(application)
    val updater = AppUpdater(application)
    /** The app has just been started and shows its opening; the activity asks for it. */
    var opening by mutableStateOf(false)
    /** False while the lock screen lies over everything. */
    var inSight by mutableStateOf(true)
    private val demoMode = MutableStateFlow(false)
    private val current get() = if (demoMode.value) sample else live
    private val _today = MutableStateFlow(LocalDate.now())
    val today = _today.asStateFlow()
    /** The previous snapshot stays in place while the next one is worked out. */
    val snapshot = demoMode.flatMapLatest { demo ->
        val dao = (if (demo) sample else live).dao
        // Room repeats a query whenever its table is written, even if every row came out the same.
        val index = combine(
            dao.entries().distinctUntilChanged(), dao.cards().distinctUntilChanged(), dao.topups().distinctUntilChanged(), _today, dao.exchange(), ::LedgerIndex,
        )
        // Everything the user can set for this ledger; only the sync below ever writes logs or entries.
        val settings = combine(
            dao.goals(), dao.dayChecks(), dao.exchange(), dao.preferences(""), combine(dao.debts(), dao.savings(), ::Pair),
        ) { goals, checks, exchange, prefs, (debts, savings) ->
            Snapshot(
                goals = goals, checks = checks, exchange = exchange, debts = debts, savings = savings,
                resetRules = prefs.rules(CARD_RESET_PREFIX, ::decodeResetRule), dueRules = prefs.rules(CARD_DUE_PREFIX, ::decodeDueRule),
                categories = decodeCategories(prefs.firstOrNull { it.name == CATEGORY_PREF }?.value),
            )
        }
        combine(index, dao.logs(), settings) { ledger, logs, chosen -> chosen.copy(demo = demo, index = ledger, logs = logs, loaded = true) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, Snapshot())
    private val prefs = application.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE)
    private val _language = MutableStateFlow(AppLang.saved(application))
    val language = _language.asStateFlow()

    fun setLanguage(lang: AppLang) {
        prefs.edit().putString(AppLang.KEY, lang.code).apply()
        _language.value = lang
    }

    private val _skin = MutableStateFlow(Skin.saved(application))
    val skin = _skin.asStateFlow()
    /** A new skin opens on Settings, where it was picked, so the two can be compared on the spot. */
    var skinJustChanged = false
        private set

    fun setSkin(skin: Skin) {
        if (skin == _skin.value) return
        Skin.save(getApplication(), skin)
        skinJustChanged = true
        _skin.value = skin
    }

    private val _numbers = MutableStateFlow(NumberStyle.of(prefs.getString(NumberStyle.KEY, null)).also { NumberStyle.current = it })
    val numbers = _numbers.asStateFlow()

    fun setNumbers(style: NumberStyle) {
        NumberStyle.current = style
        prefs.edit().putString(NumberStyle.KEY, style.name).apply()
        _numbers.value = style
    }

    /** Every sync writes log lines; those change nothing the overview is made of. */
    private val books = snapshot.filter { it.loaded }
        .distinctUntilChanged { old, new -> old.index === new.index && old.goals == new.goals && old.checks == new.checks && old.exchange == new.exchange }
    val overview: StateFlow<Overview?> = combine(books, _today, _language, _numbers) { state, day, lang, _ -> Triple(state, day, lang) }.mapLatest { (state, day, lang) ->
        overviewOf(state.entries, state.cards, state.goals, state.checks, day, stringsFor(lang), state.exchange)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    /** Waits here until the ledger is loaded; the screen that acts on it calls [answered]. */
    private val _request = MutableStateFlow<WidgetRequest?>(null)
    val request = _request.asStateFlow()

    fun request(intent: Intent?) { WidgetRequest.of(intent)?.let { _request.value = it } }
    fun answered() { _request.value = null }

    private val _sync = MutableStateFlow(SyncState())
    val sync = _sync.asStateFlow()
    private val _connection = MutableStateFlow<Connection?>(null)
    val connection = _connection.asStateFlow()

    fun resume() {
        val now = LocalDate.now()
        _today.value = now
        viewModelScope.launch {
            runCatching { live.autoResetDueCards(now) }
            RateSync.refreshIfStale(getApplication(), force = false)
            runCatching { live.settleCharges() }
            sendSoon()
            runCatching { withContext(Dispatchers.IO) { Receipts.sweep(getApplication(), live.dao.allEntries()) } }
        }
        syncNow()
    }

    fun checkUpdate(manual: Boolean = false) {
        viewModelScope.launch { updater.check(manual = manual) }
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

    suspend fun <T> edit(action: suspend Repository.() -> T): T = current.action().also { if (!demoMode.value) sendSoon() }

    private var sending: Job? = null

    /** Sends a finished edit without waiting for the next app start; several quick edits share one request. */
    private fun sendSoon() {
        if (!_sync.value.connected) return
        sending?.cancel()
        sending = viewModelScope.launch {
            delay(2_500)
            _sync.first { !it.running }
            if (snapshot.value.pending > 0) syncNow()
        }
    }
}
