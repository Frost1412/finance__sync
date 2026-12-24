package vn.qltc.sokysu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import java.time.YearMonth

private enum class Tab(val icon: String) {
    DASHBOARD("dashboard"), JOURNAL("journal"), CARDS("cards"), SETTINGS("settings");

    fun label(s: AppStrings) = when (this) {
        DASHBOARD -> s.tabDashboard
        JOURNAL -> s.tabJournal
        CARDS -> s.tabCards
        SETTINGS -> s.tabSettings
    }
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
    val lang by model.language.collectAsStateWithLifecycle()
    val s = remember(lang) { stringsFor(lang) }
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

    fun clearRoute() { day = null; month = null; cardId = null }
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

    CompositionLocalProvider(LocalStrings provides s) {
        BackHandler(enabled = day != null || month != null || cardId != null || tab != Tab.DASHBOARD) { back() }
        Scaffold(
            containerColor = Ink, contentColor = Paper, contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                Box(Modifier.fillMaxWidth().background(InkDeep).navigationBarsPadding(), contentAlignment = Alignment.Center) {
                    Navigation(tab, s, onTab = { tab = it; clearRoute() }, add = { modal = Sheet.Edit() })
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                MetaphorBackdrop(Modifier.fillMaxSize())
                Column(Modifier.widthIn(max = 680.dp).fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
                    // Dramatic top brass & crimson header bar
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(InkDeep.copy(alpha = 0.95f), Ink.copy(alpha = 0.72f))))
                            .padding(horizontal = 16.dp)
                            .height(58.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (day != null || month != null || cardId != null) {
                            IconAction("back", s.back) { back() }
                        } else {
                            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                BrassCompassTicks(Antique, radiusFactor = 0.48f, tickCount = 12, modifier = Modifier.matchParentSize())
                                Sigil("dashboard", AntiqueBright, Modifier.size(16.dp))
                            }
                            Spacer(Modifier.size(9.dp))
                        }
                        Caption(if (state.demo) s.demoBadge else s.appTitleUpper, AntiqueBright, Modifier.weight(1f))
                        val label = when {
                            state.demo -> s.exitDemo
                            sync.running && sync.connected -> s.syncing
                            sync.connected -> s.syncedStatus
                            else -> s.localLedger
                        }
                        LedgerStatus(label, state.demo || sync.connected, syncing = sync.running && sync.connected) {
                            when {
                                state.demo -> { model.exitDemo(); clearRoute(); tab = Tab.DASHBOARD }
                                sync.connected -> model.syncNow()
                                else -> modal = Sheet.Connection
                            }
                        }
                    }

                    val route = listOf(tab.name, month.orEmpty(), day.orEmpty(), cardId.orEmpty(), state.demo.toString(), lang.code)
                        .joinToString("/")
                    Box(Modifier.fillMaxWidth().height(5.dp)) {
                        HeaderRule()
                        RouteSlashEffect(route, Modifier.matchParentSize())
                    }

                    val pageState = rememberSaveableStateHolder()
                    AnimatedContent(
                        targetState = route,
                        transitionSpec = {
                            val forward = targetState >= initialState
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { if (forward) it / 8 else -it / 8 } +
                                fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { if (forward) -it / 10 else it / 10 } +
                                    fadeOut(tween(150)))
                        },
                        label = "MetaphorPageTransition",
                    ) { page ->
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
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
                            ) {
                                when {
                                    pageDay != null -> journal(
                                        state, today, pageDay, own, s, { openDay(it) }, { modal = Sheet.Detail(it) },
                                        { modal = Sheet.Split(it) }, { modal = Sheet.Edit(makeEntry(pageDay, s)) }
                                    )
                                    pageMonth != null -> monthView(state, YearMonth.parse(pageMonth), own, s, { month = it }, { openDay(it) })
                                    pageCard != null -> cardDetail(
                                        state, pageCard, today, s, edit = { modal = Sheet.Card(pageCard) },
                                        fund = { modal = Sheet.Fund(pageCard.id, it) }, open = { modal = Sheet.Detail(it) }
                                    )
                                    pageTab == Tab.DASHBOARD -> dashboard(
                                        state, today, own, s, { own = it }, ::openDay,
                                        { month = YearMonth.from(today).toString() }, { cardId = it },
                                        { modal = Sheet.Detail(it) }, { modal = Sheet.Edit() },
                                        { scope.launch { model.showDemo() } }, { tab = Tab.CARDS }, { tab = Tab.JOURNAL },
                                    )
                                    pageTab == Tab.JOURNAL -> journal(
                                        state, today, null, own, s, { openDay(it) }, { modal = Sheet.Detail(it) },
                                        { modal = Sheet.Split(it) }, { modal = Sheet.Edit() }
                                    )
                                    pageTab == Tab.CARDS -> cardsScreen(state, today, s, { modal = Sheet.Card() }, { cardId = it })
                                    else -> settings(
                                        state, sync, connection, lang, model::setLanguage, s,
                                        { modal = Sheet.Connection }, model::syncNow,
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
}

@Composable
private fun HeaderRule() {
    Canvas(Modifier.fillMaxWidth().height(5.dp)) {
        val y = size.height / 2f
        drawLine(
            Brush.horizontalGradient(listOf(Color.Transparent, Carmine.copy(alpha = 0.7f), AntiqueBright.copy(alpha = 0.92f), Carmine.copy(alpha = 0.7f), Color.Transparent)),
            Offset(0f, y), Offset(size.width, y), 1.1.dp.toPx(),
        )
        drawDiamond(Offset(size.width / 2f, y), 2.7.dp.toPx(), AntiqueBright)
    }
}

private fun makeEntry(date: String, s: AppStrings) = Entry(
    date = date, time = vn.qltc.sokysu.data.nowTime(), currency = vn.qltc.sokysu.data.defaultCurrency,
    amount = 0, merchant = "", cardId = vn.qltc.sokysu.data.CASH, cardName = s.cashLabel,
)

@Composable
private fun LedgerStatus(label: String, active: Boolean, syncing: Boolean, click: () -> Unit) {
    val tint = if (active) JadeBright else Muted
    val pulse = if (active) {
        val transition = rememberInfiniteTransition(label = "StatusPulse")
        val value by transition.animateFloat(
            initialValue = 0.4f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(if (syncing) 600 else 1600), RepeatMode.Reverse),
            label = "GlowAlpha",
        )
        value
    } else 0.7f
    val shape = SlantShape(7f)
    Box(
        Modifier.height(48.dp).tactileClickable(role = Role.Button, pressedScale = 0.94f, onClick = click),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .background(Brush.horizontalGradient(listOf(PanelRaised, tint.copy(alpha = if (active) 0.16f else 0.06f))), shape)
                .border(1.dp, tint.copy(alpha = if (active) 0.55f else 0.30f), shape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp), contentAlignment = Alignment.Center) {
                if (active) Box(Modifier.size(8.dp).background(tint.copy(alpha = 0.36f * pulse), CircleShape))
                Box(Modifier.size(4.5.dp).background(tint.copy(alpha = if (active) 0.75f + 0.25f * pulse else 0.8f), CircleShape))
            }
            Text(label, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.25.sp)
        }
    }
}

@Composable
private fun Navigation(selected: Tab, s: AppStrings, onTab: (Tab) -> Unit, add: () -> Unit) {
    Box(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Panel.copy(alpha = 0.96f), InkDeep)))) {
            Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                drawLine(
                    Brush.horizontalGradient(listOf(OutlineInk.copy(alpha = 0.45f), Carmine.copy(alpha = 0.8f), AntiqueBright, Carmine.copy(alpha = 0.8f), OutlineInk.copy(alpha = 0.45f))),
                    Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()), 1.3.dp.toPx(),
                )
            }
            Row(
                Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TabItem(Tab.DASHBOARD, selected, s, Modifier.weight(1f), onTab)
                TabItem(Tab.JOURNAL, selected, s, Modifier.weight(1f), onTab)
                Spacer(Modifier.width(72.dp))
                TabItem(Tab.CARDS, selected, s, Modifier.weight(1f), onTab)
                TabItem(Tab.SETTINGS, selected, s, Modifier.weight(1f), onTab)
            }
        }
        // Floating Royal Seal Diamond "+" Crest with rotating halo
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-17).dp)
                .size(68.dp)
                .semantics { contentDescription = s.addTransactionCd }
                .tactileClickable(role = Role.Button, pressedScale = 0.88f, onClick = add),
            contentAlignment = Alignment.Center,
        ) {
            RotatingSealHalo(Modifier.matchParentSize())
            Box(
                Modifier
                    .size(48.dp)
                    .shadow(10.dp, DiamondShape(), ambientColor = CarmineBright, spotColor = AntiqueBright)
                    .clip(DiamondShape())
                    .background(Brush.linearGradient(listOf(Rose, CarmineBright, CarmineDeep)))
                    .border(1.4.dp, AntiqueBright, DiamondShape()),
                contentAlignment = Alignment.Center,
            ) {
                Sigil("add", Paper, Modifier.size(23.dp))
            }
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Tab, s: AppStrings, modifier: Modifier, onClick: (Tab) -> Unit) {
    val current = tab == selected
    val color = if (current) AntiqueBright else Muted
    Box(
        modifier
            .clip(Cut(8f))
            .background(
                if (current) Brush.verticalGradient(listOf(Carmine.copy(alpha = 0.24f), Jade.copy(alpha = 0.08f), Color.Transparent))
                else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .selectable(current, role = Role.Tab, onClick = { onClick(tab) })
            .padding(top = 6.dp, bottom = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.height(6.dp), contentAlignment = Alignment.Center) {
                if (current) {
                    Canvas(Modifier.size(width = 28.dp, height = 6.dp)) {
                        val y = size.height / 2f
                        drawLine(CarmineBright.copy(alpha = 0.85f), Offset(0f, y), Offset(size.width, y), 1.2.dp.toPx())
                        drawDiamond(Offset(size.width / 2f, y), 3.dp.toPx(), AntiqueBright)
                    }
                }
            }
            Sigil(tab.icon, color, Modifier.size(20.dp))
            Text(
                tab.label(s), color = if (current) Paper else Muted,
                fontSize = 10.5.sp, fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.15.sp, maxLines = 1,
            )
        }
    }
}

@Composable
fun IconAction(icon: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { contentDescription = label }
            .tactileClickable(role = Role.Button, pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(34.dp).background(PanelRaised, DiamondShape()).border(1.dp, Antique.copy(alpha = 0.55f), DiamondShape()),
            contentAlignment = Alignment.Center,
        ) { Sigil(icon, AntiqueBright, Modifier.size(16.dp)) }
    }
}

fun LazyListScope.pageTitle(title: String, subtitle: String) {
    item {
        Column(Modifier.metaphorEntrance("title-$title", offsetYDp = 12f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Canvas(Modifier.size(8.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, CarmineBright) }
                Caption(subtitle, Antique)
            }
            Headline(title, Modifier.padding(top = 2.dp, bottom = 6.dp), 35)
            Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                val y = size.height / 2f
                drawLine(
                    Brush.horizontalGradient(listOf(CarmineBright, AntiqueBright, Color.Transparent)),
                    Offset(0f, y), Offset(size.width * 0.78f, y), 1.6.dp.toPx(),
                )
            }
        }
    }
}
