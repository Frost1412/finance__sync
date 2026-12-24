package vn.qltc.sokysu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.newId

private enum class Tab(val title: String, val icon: String) {
    TODAY("Hôm nay", "dashboard"), JOURNAL("Nhật ký", "journal"),
    ANALYSIS("Phân tích", "chart"), CARDS("Thẻ", "cards")
}

private sealed interface Sheet {
    data class Edit(val entry: Entry? = null) : Sheet
    data class Detail(val id: String) : Sheet
    data class Split(val ids: List<String>) : Sheet
    data class Card(val card: WalletCard? = null) : Sheet
    data class Fund(val cardId: String, val reconcile: Boolean) : Sheet
    data class Refund(val entryId: String) : Sheet
    data class Limit(val goal: Goal) : Sheet
    data object Connection : Sheet
}

private data class QuickRequest(val date: String, val template: Entry? = null, val serial: String = newId())

private const val DAY = "day:"
private const val CARD = "card:"
private const val GOALS = "goals"
private const val SETTINGS = "settings"

@Composable
fun LedgerApp(model: LedgerModel) = LedgerTheme {
    val state by model.snapshot.collectAsStateWithLifecycle()
    val overview by model.overview.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val sync by model.sync.collectAsStateWithLifecycle()
    val connection by model.connection.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    /** Pages opened on top of the tab, newest last. */
    var stack by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var filter by rememberSaveable(stateSaver = JournalFilter.Saver) { mutableStateOf(JournalFilter()) }
    // The same default as Today and the limits, so the first number seen on every page agrees.
    var own by rememberSaveable { mutableStateOf(true) }
    var modal by remember { mutableStateOf<Sheet?>(null) }
    var quick by remember { mutableStateOf<QuickRequest?>(null) }
    var closing by remember { mutableStateOf<LocalDate?>(null) }

    fun go(target: Tab) { tab = target; stack = emptyList() }
    fun push(page: String) { if (stack.lastOrNull() != page) stack = stack + page }
    fun back() { if (stack.isNotEmpty()) stack = stack.dropLast(1) else tab = Tab.TODAY }
    fun notice(message: String) { scope.launch { snack.showSnackbar(message) } }
    fun openDay(value: String) = push(DAY + value)
    fun openJournal(value: JournalFilter) { filter = value; go(Tab.JOURNAL) }
    fun add(date: String = today.toString(), template: Entry? = null) { quick = QuickRequest(date, template) }
    fun showDemo() { scope.launch { model.showDemo(); filter = JournalFilter(); go(Tab.TODAY) } }
    fun exitDemo() { model.exitDemo(); filter = JournalFilter(); go(Tab.TODAY) }
    fun follow(insight: Insight) {
        when {
            insight.entryId != null -> modal = Sheet.Detail(insight.entryId)
            insight.merchant != null -> openJournal(JournalFilter(query = insight.merchant))
            insight.category != null -> openJournal(
                JournalFilter(category = insight.category, from = today.withDayOfMonth(1).toString(), to = today.toString()),
            )
        }
    }
    fun saved(entry: Entry) {
        quick = null
        if (closing != null) return
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            val answer = snack.showSnackbar("Đã lưu ${moneyText(entry.amount, entry.currency)} · ${entry.category}", "Hoàn tác", duration = SnackbarDuration.Short)
            if (answer == SnackbarResult.ActionPerformed) model.edit { void(entry.id, deleted = true) }
        }
    }

    BackHandler(enabled = stack.isNotEmpty() || tab != Tab.TODAY) { back() }
    val covered = quick != null || closing != null
    Scaffold(
        // Hidden pages must not be reachable by a screen reader.
        modifier = if (covered) Modifier.clearAndSetSemantics {} else Modifier,
        containerColor = Ink, contentColor = Paper, contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(snack, Modifier.padding(bottom = 14.dp)) {
                Snackbar(it, shape = Cut(8f), containerColor = PanelRaised, contentColor = Paper, actionColor = JadeBright)
            }
        },
        bottomBar = {
            Box(Modifier.fillMaxWidth().background(InkDeep).navigationBarsPadding(), contentAlignment = Alignment.Center) {
                Navigation(tab, onTab = { if (it == Tab.JOURNAL && tab != it) filter = JournalFilter(); go(it) }, add = { add() })
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            AstrolabeBackdrop(Modifier.fillMaxSize())
            Column(Modifier.widthIn(max = 680.dp).fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(InkDeep.copy(alpha = 0.92f), Ink.copy(alpha = 0.72f)))
                        )
                        .padding(start = 16.dp, end = 8.dp)
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (stack.isNotEmpty()) {
                        IconAction("back", "Quay lại") { back() }
                    } else {
                        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                            BrassCompassTicks(Antique, radiusFactor = 0.48f, tickCount = 12, modifier = Modifier.matchParentSize())
                            Sigil("dashboard", AntiqueBright, Modifier.size(16.dp))
                        }
                        Spacer(Modifier.size(9.dp))
                    }
                    Caption(if (state.demo) "SỔ MẪU" else "SỔ KÝ SỰ", AntiqueBright, Modifier.weight(1f))
                    val label = when {
                        state.demo -> "Thoát sổ mẫu"
                        sync.running && sync.connected -> "Đang đồng bộ"
                        sync.connected -> "Đồng bộ"
                        else -> "Sổ cục bộ"
                    }
                    LedgerStatus(label, state.demo || sync.connected, syncing = sync.running && sync.connected) {
                        when {
                            state.demo -> exitDemo()
                            sync.connected -> model.syncNow()
                            else -> modal = Sheet.Connection
                        }
                    }
                    IconAction("settings", "Cài đặt") { push(SETTINGS) }
                }
                HeaderRule()
                val view = overview
                val route = listOf(tab.name, stack.lastOrNull().orEmpty(), state.demo.toString()).joinToString("/")
                val pageState = rememberSaveableStateHolder()
                if (state.loaded && view != null) Crossfade(route, animationSpec = tween(180), label = "Trang sổ") { page ->
                    pageState.SaveableStateProvider(page) {
                        val (tabName, top) = page.split("/")
                        val card = state.cards.find { CARD + it.id == top }
                        when {
                            top.startsWith(DAY) -> JournalPage(
                                state, today, top.removePrefix(DAY), own, JournalFilter(), {}, ::openDay, { modal = Sheet.Detail(it) },
                                { modal = Sheet.Split(it) }, { add(top.removePrefix(DAY)) },
                            )
                            card != null -> PageList {
                                cardDetail(
                                    state, card, today, edit = { modal = Sheet.Card(card) },
                                    fund = { modal = Sheet.Fund(card.id, it) }, open = { modal = Sheet.Detail(it) },
                                )
                            }
                            top == GOALS -> PageList { goalsPage(view) { modal = Sheet.Limit(it) } }
                            top == SETTINGS -> PageList {
                                settings(state, sync, connection, { modal = Sheet.Connection }, model::syncNow, ::showDemo, ::exitDemo) { go(Tab.CARDS) }
                            }
                            tabName == Tab.JOURNAL.name -> JournalPage(
                                state, today, null, own, filter, { filter = it }, ::openDay, { modal = Sheet.Detail(it) },
                                { modal = Sheet.Split(it) }, { add() },
                            )
                            tabName == Tab.ANALYSIS.name -> AnalysisPage(
                                state, view, today, own, { own = it },
                                AnalysisActions({ add() }, ::openDay, { push(CARD + it) }, ::follow, ::openJournal),
                            )
                            tabName == Tab.CARDS.name -> PageList { cardsScreen(state, today, { modal = Sheet.Card() }, { push(CARD + it) }) }
                            else -> PageList {
                                todayPage(state, view, today, TodayActions(
                                    goals = { if (view.budget == null) modal = Sheet.Limit(Goal(view.currency, amount = 0)) else push(GOALS) },
                                    closeDay = { closing = it }, add = { add() }, repeat = { add(template = it) }, insight = ::follow,
                                    analysis = { go(Tab.ANALYSIS) }, journal = { openJournal(JournalFilter()) },
                                    entry = { modal = Sheet.Detail(it) }, demo = ::showDemo,
                                ))
                            }
                        }
                    }
                }
            }
        }
    }

    Rising(closing) { day ->
        overview?.let { CloseDay(model, state, it, day, today, add = { add(day.toString()) }, close = { closing = null }) }
    }
    Rising(quick) { request ->
        key(request.serial) {
            QuickAdd(model, state, request.date, today, request.template, { quick = null }, { quick = null; modal = Sheet.Edit(it) }, ::saved)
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
            is Sheet.Limit -> GoalForm(model, state, sheet.goal, overview?.currencies.orEmpty(), today, ::close)
            Sheet.Connection -> ConnectionForm(model, connection, ::close)
            null -> Unit
        }
    }
}

/** Keeps drawing the last value while it slides away, after the caller has already cleared it. */
@Composable
private fun <T : Any> Rising(value: T?, content: @Composable (T) -> Unit) {
    val last = remember { mutableStateOf(value) }
    if (value != null) last.value = value
    AnimatedVisibility(
        value != null,
        enter = slideInVertically(tween(220)) { it / 6 } + fadeIn(tween(160)),
        exit = slideOutVertically(tween(180)) { it / 6 } + fadeOut(tween(140)),
    ) { last.value?.let { content(it) } }
}

@Composable
fun PageList(content: LazyListScope.() -> Unit) = LazyColumn(
    modifier = Modifier.fillMaxSize(), state = rememberLazyListState(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 30.dp),
    content = content,
)

@Composable
private fun HeaderRule() {
    Canvas(Modifier.fillMaxWidth().height(5.dp)) {
        val y = size.height / 2f
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Antique.copy(alpha = 0.55f), AntiqueBright.copy(alpha = 0.85f), Antique.copy(alpha = 0.55f), Color.Transparent),
            ),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx(),
        )
        drawDiamond(Offset(size.width / 2f, y), 2.5.dp.toPx(), AntiqueBright)
    }
}

@Composable
private fun LedgerStatus(label: String, active: Boolean, syncing: Boolean, click: () -> Unit) {
    val tint = if (active) JadeBright else Muted
    // Moves only while something is happening; an endless pulse would redraw the header all day.
    val pulse = if (syncing) rememberInfiniteTransition(label = "StatusPulse").animateFloat(
        initialValue = 0.45f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "GlowAlpha",
    ) else null
    val shape = Cut(8f)
    Box(
        Modifier.height(48.dp).tactileClickable(role = Role.Button, pressedScale = 0.95f, onClick = click),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .background(
                    Brush.horizontalGradient(listOf(PanelRaised, tint.copy(alpha = if (active) 0.14f else 0.06f))),
                    shape,
                )
                .border(1.dp, tint.copy(alpha = if (active) 0.5f else 0.3f), shape)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(8.dp)) {
                val glow = pulse?.value ?: 0.7f
                if (active) drawCircle(tint.copy(alpha = 0.32f * glow))
                drawCircle(tint.copy(alpha = if (active) 0.75f + 0.25f * glow else 0.8f), size.minDimension * .28f)
            }
            Text(label, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)
        }
    }
}

@Composable
private fun Navigation(selected: Tab, onTab: (Tab) -> Unit, add: () -> Unit) {
    Box(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Panel.copy(alpha = 0.94f), InkDeep)))) {
            // Dock top brass bevel line with center notch accent
            Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(OutlineInk.copy(alpha = 0.5f), Antique.copy(alpha = 0.7f), AntiqueBright, Antique.copy(alpha = 0.7f), OutlineInk.copy(alpha = 0.5f))
                    ),
                    start = Offset(0f, 1.dp.toPx()),
                    end = Offset(size.width, 1.dp.toPx()),
                    strokeWidth = 1.2.dp.toPx(),
                )
            }
            Row(
                Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TabItem(Tab.TODAY, selected, Modifier.weight(1f), onTab)
                TabItem(Tab.JOURNAL, selected, Modifier.weight(1f), onTab)
                Spacer(Modifier.width(68.dp))
                TabItem(Tab.ANALYSIS, selected, Modifier.weight(1f), onTab)
                TabItem(Tab.CARDS, selected, Modifier.weight(1f), onTab)
            }
        }
        // Floating Royal Seal Diamond "+" Crest
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(60.dp)
                .semantics { contentDescription = "Ghi khoản chi" }
                .tactileClickable(role = Role.Button, pressedScale = 0.90f, onClick = add),
            contentAlignment = Alignment.Center,
        ) {
            // Outer brass aura & diamond frame
            Canvas(Modifier.matchParentSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(Antique.copy(alpha = 0.34f), Color.Transparent), c, size.minDimension * 0.52f),
                    radius = size.minDimension * 0.52f,
                    center = c,
                )
                drawDiamond(c, size.minDimension * 0.48f, InkDeep)
                drawDiamond(c, size.minDimension * 0.47f, Antique.copy(alpha = 0.92f), strokeOnly = true, strokeWidth = 1.6.dp.toPx())
            }
            Box(
                Modifier
                    .size(46.dp)
                    .shadow(8.dp, DiamondShape(), ambientColor = Carmine, spotColor = Antique)
                    .clip(DiamondShape())
                    .background(Brush.linearGradient(listOf(Rose.copy(alpha = 0.85f), Carmine, CarmineDeep)))
                    .border(1.2.dp, AntiqueBright, DiamondShape()),
                contentAlignment = Alignment.Center,
            ) {
                Sigil("add", Paper, Modifier.size(23.dp))
            }
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Tab, modifier: Modifier, onClick: (Tab) -> Unit) {
    val current = tab == selected
    val color = if (current) JadeBright else Muted
    Box(
        modifier
            .clip(Cut(8f))
            .background(
                if (current) Brush.verticalGradient(listOf(Jade.copy(alpha = 0.18f), Color.Transparent))
                else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .selectable(current, role = Role.Tab, onClick = { onClick(tab) })
            .padding(top = 6.dp, bottom = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(Modifier.height(6.dp), contentAlignment = Alignment.Center) {
                if (current) {
                    Canvas(Modifier.size(width = 24.dp, height = 6.dp)) {
                        val y = size.height / 2f
                        drawLine(Jade.copy(alpha = 0.65f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        drawDiamond(Offset(size.width / 2f, y), 2.8.dp.toPx(), AntiqueBright)
                    }
                }
            }
            Sigil(tab.icon, color, Modifier.size(20.dp))
            Text(
                tab.title, color = if (current) Paper else Muted,
                // Four fixed slots cannot grow with the text size; the icon and the page title still do their part.
                fontSize = with(LocalDensity.current) { 12.dp.toSp() }, maxLines = 1, softWrap = false,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.15.sp,
            )
        }
    }
}

@Composable
fun IconAction(icon: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics { contentDescription = label }
            .tactileClickable(role = Role.Button, pressedScale = 0.90f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(34.dp).background(PanelRaised, DiamondShape()).border(0.9.dp, Antique.copy(alpha = 0.45f), DiamondShape()),
            contentAlignment = Alignment.Center,
        ) {
            Sigil(icon, AntiqueBright, Modifier.size(16.dp))
        }
    }
}

fun LazyListScope.pageTitle(title: String, subtitle: String) {
    item {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Canvas(Modifier.size(8.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright) }
                Caption(subtitle, Antique)
            }
            Headline(title, Modifier.padding(top = 2.dp, bottom = 6.dp), 35)
            Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                val y = size.height / 2f
                drawLine(
                    Brush.horizontalGradient(listOf(AntiqueBright.copy(alpha = 0.8f), Carmine.copy(alpha = 0.65f), Color.Transparent)),
                    Offset(0f, y), Offset(size.width * 0.72f, y), 1.4.dp.toPx(),
                )
            }
        }
    }
}
