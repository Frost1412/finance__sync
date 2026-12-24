package vn.qltc.sokysu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.WalletCard
import java.time.LocalDate
import java.time.YearMonth

private enum class Tab(val title: String, val icon: String) {
    DASHBOARD("Tổng quan", "dashboard"), JOURNAL("Nhật ký", "journal"),
    CARDS("Thẻ", "cards"), SETTINGS("Cài đặt", "settings")
}

private sealed interface Sheet {
    data class Edit(val entry: Entry? = null) : Sheet
    data class Detail(val id: String) : Sheet
    data class Split(val ids: List<String>) : Sheet
    data class Card(val card: WalletCard? = null) : Sheet
    data class Fund(val cardId: String, val reconcile: Boolean) : Sheet
    data class Refund(val entryId: String) : Sheet
    data object Connection : Sheet
}

@Composable
fun LedgerApp(model: LedgerModel) = LedgerTheme {
    val state by model.snapshot.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val sync by model.sync.collectAsStateWithLifecycle()
    val connection by model.connection.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(Tab.DASHBOARD) }
    var day by rememberSaveable { mutableStateOf<String?>(null) }
    var month by rememberSaveable { mutableStateOf<String?>(null) }
    var cardId by rememberSaveable { mutableStateOf<String?>(null) }
    var own by rememberSaveable { mutableStateOf(false) }
    var modal by remember { mutableStateOf<Sheet?>(null) }

    fun clearRoute() {
        day = null
        month = null
        cardId = null
    }
    fun back() {
        when {
            day != null -> day = null
            month != null -> month = null
            cardId != null -> cardId = null
            else -> tab = Tab.DASHBOARD
        }
    }
    fun notice(message: String) { scope.launch { snack.showSnackbar(message) } }
    fun openDay(value: String) { day = value }

    BackHandler(enabled = day != null || month != null || cardId != null || tab != Tab.DASHBOARD) { back() }
    Scaffold(
        containerColor = Ink, contentColor = Paper, contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            Box(Modifier.fillMaxWidth().background(Ink).navigationBarsPadding(), contentAlignment = Alignment.Center) {
                Navigation(tab, onTab = { tab = it; clearRoute() }, add = { modal = Sheet.Edit() })
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 680.dp).fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(53.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (day != null || month != null || cardId != null) {
                        IconAction("back", "Quay lại") { back() }
                    } else {
                        Sigil("dashboard", Antique)
                        Spacer(Modifier.size(9.dp))
                    }
                    Caption(if (state.demo) "SỔ MẪU" else "SỔ KÝ SỰ", Antique, Modifier.weight(1f))
                    val label = when {
                        state.demo -> "Thoát sổ mẫu"
                        sync.running && sync.connected -> "Đang đồng bộ"
                        sync.connected -> "Đồng bộ"
                        else -> "Sổ cục bộ"
                    }
                    LedgerStatus(label, state.demo || sync.connected) {
                        when {
                            state.demo -> { model.exitDemo(); clearRoute(); tab = Tab.DASHBOARD }
                            sync.connected -> model.syncNow()
                            else -> modal = Sheet.Connection
                        }
                    }
                }
                Rule()
                val route = listOf(tab.name, month.orEmpty(), day.orEmpty(), cardId.orEmpty(), state.demo.toString())
                    .joinToString("/")
                val pageState = rememberSaveableStateHolder()
                Crossfade(route, animationSpec = tween(160), label = "Trang sổ") { page ->
                    pageState.SaveableStateProvider(page) {
                        val parts = page.split("/")
                        val pageTab = Tab.valueOf(parts[0])
                        val pageMonth = parts[1].ifBlank { null }
                        val pageDay = parts[2].ifBlank { null }
                        val pageCard = state.cards.find { it.id == parts[3] }
                        val listState = rememberLazyListState()
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                start = 18.dp, end = 18.dp, top = 14.dp, bottom = 22.dp
                            ),
                        ) {
                            when {
                                pageDay != null -> journal(
                                    state, today, pageDay, own, { openDay(it) }, { modal = Sheet.Detail(it) },
                                    { modal = Sheet.Split(it) }, { modal = Sheet.Edit(makeEntry(pageDay)) }
                                )
                                pageMonth != null -> monthView(state, YearMonth.parse(pageMonth), own, { month = it }, { openDay(it) })
                                pageCard != null -> cardDetail(
                                    state, pageCard, today, edit = { modal = Sheet.Card(pageCard) },
                                    fund = { modal = Sheet.Fund(pageCard.id, it) }, open = { modal = Sheet.Detail(it) }
                                )
                                pageTab == Tab.DASHBOARD -> dashboard(
                                    state, today, own, { own = it }, ::openDay,
                                    { month = YearMonth.from(today).toString() }, { cardId = it },
                                    { modal = Sheet.Detail(it) }, { modal = Sheet.Edit() },
                                    { scope.launch { model.showDemo() } }, { tab = Tab.CARDS }, { tab = Tab.JOURNAL },
                                )
                                pageTab == Tab.JOURNAL -> journal(
                                    state, today, null, own, { openDay(it) }, { modal = Sheet.Detail(it) },
                                    { modal = Sheet.Split(it) }, { modal = Sheet.Edit() }
                                )
                                pageTab == Tab.CARDS -> cardsScreen(state, today, { modal = Sheet.Card() }, { cardId = it })
                                else -> settings(
                                    state, sync, connection, { modal = Sheet.Connection }, model::syncNow,
                                    { scope.launch { model.showDemo(); clearRoute(); tab = Tab.DASHBOARD } },
                                    { model.exitDemo(); clearRoute(); tab = Tab.DASHBOARD }, { tab = Tab.CARDS },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun close() { modal = null }
    key(modal) {
        when (val sheet = modal) {
            is Sheet.Edit -> EntryForm(model, state, sheet.entry, ::close)
            is Sheet.Detail -> state.entries.find { it.id == sheet.id }?.let { entry ->
                EntryDetail(model, state, entry, ::close, { modal = Sheet.Edit(entry) },
                    { modal = Sheet.Split(listOf(entry.id)) }, { modal = Sheet.Refund(entry.id) }, ::notice)
            }
            is Sheet.Split -> SplitForm(model, state.activeEntries.filter { it.id in sheet.ids }, ::close, ::notice)
            is Sheet.Card -> CardForm(model, sheet.card, ::close)
            is Sheet.Fund -> state.cards.find { it.id == sheet.cardId }?.let { FundForm(model, state, it, sheet.reconcile, ::close) }
            is Sheet.Refund -> state.activeEntries.find { it.id == sheet.entryId }?.let { RefundForm(model, state, it, ::close) }
            Sheet.Connection -> ConnectionForm(model, connection, ::close)
            null -> Unit
        }
    }
}

private fun makeEntry(date: String) = Entry(
    date = date, time = vn.qltc.sokysu.data.nowTime(), currency = vn.qltc.sokysu.data.defaultCurrency,
    amount = 0, merchant = "", cardId = vn.qltc.sokysu.data.CASH, cardName = "Tiền mặt",
)

@Composable
private fun LedgerStatus(label: String, active: Boolean, click: () -> Unit) {
    val tint = if (active) Jade else Muted
    Box(Modifier.height(48.dp).clip(Cut(9f)).clickable(role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center) {
        Row(
            Modifier.background(tint.copy(alpha = .09f), Cut(7f))
                .border(1.dp, tint.copy(alpha = .28f), Cut(7f)).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).background(tint, CircleShape))
            Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Navigation(selected: Tab, onTab: (Tab) -> Unit, add: () -> Unit) {
    Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
        Rule()
        Row(
            Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem(Tab.DASHBOARD, selected, Modifier.weight(1f), onTab)
            TabItem(Tab.JOURNAL, selected, Modifier.weight(1f), onTab)
            Box(
                Modifier.size(50.dp).clip(Cut(12f)).background(Carmine).border(1.dp, Rose, Cut(12f))
                    .semantics { contentDescription = "Thêm giao dịch" }.clickable(role = Role.Button, onClick = add),
                contentAlignment = Alignment.Center,
            ) { Sigil("add", Paper, Modifier.size(26.dp)) }
            TabItem(Tab.CARDS, selected, Modifier.weight(1f), onTab)
            TabItem(Tab.SETTINGS, selected, Modifier.weight(1f), onTab)
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Tab, modifier: Modifier, onClick: (Tab) -> Unit) {
    val current = tab == selected
    Column(
        modifier.clip(Cut(8f)).background(if (current) Jade.copy(alpha = .13f) else Ink)
            .selectable(current, role = Role.Tab, onClick = { onClick(tab) }).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val color = if (current) Jade else Muted
        Sigil(tab.icon, color, Modifier.size(20.dp))
        Text(tab.title, color = color, fontSize = 11.sp, fontWeight = if (current) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
fun IconAction(icon: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { contentDescription = label }.clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Sigil(icon, Antique, Modifier.size(21.dp)) }
}

fun LazyListScope.pageTitle(title: String, subtitle: String) {
    item {
        Caption(subtitle, Antique)
        Headline(title, Modifier.padding(top = 3.dp, bottom = 8.dp), 37)
    }
}
