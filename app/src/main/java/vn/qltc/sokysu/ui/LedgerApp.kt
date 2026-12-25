package vn.qltc.sokysu.ui

import vn.qltc.sokysu.ui.ef.efHatch
import vn.qltc.sokysu.ui.ef.EfType
import vn.qltc.sokysu.ui.ef.EfToasts
import vn.qltc.sokysu.ui.ef.EfToastHost
import vn.qltc.sokysu.ui.ef.EfTheme
import vn.qltc.sokysu.ui.ef.EfTab
import vn.qltc.sokysu.ui.ef.EfSurface
import vn.qltc.sokysu.ui.ef.EfStrings
import vn.qltc.sokysu.ui.ef.EfScreen
import vn.qltc.sokysu.ui.ef.EfNavBar
import vn.qltc.sokysu.ui.ef.EfMotion
import vn.qltc.sokysu.ui.ef.EfMood
import vn.qltc.sokysu.ui.ef.EfIcons
import vn.qltc.sokysu.ui.ef.EfHeaderButton
import vn.qltc.sokysu.ui.ef.EfHeader
import vn.qltc.sokysu.ui.ef.EfFill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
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
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NextMove
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.newId
import vn.qltc.sokysu.data.reportIn
import vn.qltc.sokysu.data.startingIn
import vn.qltc.sokysu.widget.WidgetAction

private enum class Tab(val icon: ImageVector) {
    TODAY(EfIcons.Home), JOURNAL(EfIcons.Bill), ANALYSIS(EfIcons.Chart), CARDS(EfIcons.CreditCard);

    fun label(s: AppStrings) = when (this) {
        TODAY -> s.tabDashboard
        JOURNAL -> s.tabJournal
        ANALYSIS -> s.pick("Phân tích", "Analysis")
        CARDS -> s.tabCards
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

private data class QuickRequest(val date: String, val template: Entry? = null, val kind: Kind = Kind.EXPENSE, val serial: String = newId())

private const val DAY = "day:"
private const val CARD = "card:"
private const val GOALS = "goals"
private const val SETTINGS = "settings"

@Composable
fun LedgerApp(model: LedgerModel) {
    val lang by model.language.collectAsStateWithLifecycle()
    val s = remember(lang) { stringsFor(lang) }
    EfTheme(isSystemInDarkTheme(), if (lang == AppLang.EN) EfStrings.English else EfStrings.Vietnamese) {
        CompositionLocalProvider(LocalStrings provides s) { LedgerContent(model, lang, s) }
    }
}

@Composable
private fun LedgerContent(model: LedgerModel, lang: AppLang, s: AppStrings) {
    val state by model.snapshot.collectAsStateWithLifecycle()
    val latest by model.overview.collectAsStateWithLifecycle()
    val overview = latest?.startingIn(model.guide.currency)
    val guide = model.guide.visible(state)
    val today by model.today.collectAsStateWithLifecycle()
    val sync by model.sync.collectAsStateWithLifecycle()
    val connection by model.connection.collectAsStateWithLifecycle()
    val asked by model.request.collectAsStateWithLifecycle()
    val toasts = remember { EfToasts() }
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
    var limit by remember { mutableStateOf<Goal?>(null) }
    /** The currency whose rate is being entered. */
    var rate by remember { mutableStateOf<String?>(null) }

    fun go(target: Tab) { tab = target; stack = emptyList() }
    fun push(page: String) { if (stack.lastOrNull() != page) stack = stack + page }
    fun back() { if (stack.isNotEmpty()) stack = stack.dropLast(1) else tab = Tab.TODAY }
    fun notice(message: String) { scope.launch { toasts.show(message, EfMood.Success) } }
    fun openDay(value: String) = push(DAY + value)
    fun openJournal(value: JournalFilter) { filter = value; go(Tab.JOURNAL) }
    fun add(date: String = today.toString(), template: Entry? = null) { quick = QuickRequest(date, template) }
    fun showDemo() { scope.launch { model.showDemo(); filter = JournalFilter(); go(Tab.TODAY) } }
    fun exitDemo() { model.exitDemo(); filter = JournalFilter(); go(Tab.TODAY) }
    fun showGuide() { model.guide.reopen(state, overview?.currency ?: return) }
    fun leaveGuide(move: NextMove?) {
        when (move) {
            NextMove.LIMIT -> overview?.let { limit = Goal(it.currency, amount = 0) }
            NextMove.CARD -> go(Tab.CARDS)
            NextMove.SPLIT -> openJournal(JournalFilter())
            NextMove.CATEGORY_LIMIT -> { go(Tab.TODAY); push(GOALS) }
            NextMove.ANALYSIS -> go(Tab.ANALYSIS)
            NextMove.CLOSE_DAY, null -> Unit
        }
    }
    fun follow(insight: Insight) {
        when {
            insight.entryId != null -> modal = Sheet.Detail(insight.entryId)
            insight.merchant != null -> openJournal(JournalFilter(query = insight.merchant))
            insight.category != null -> openJournal(
                JournalFilter(category = insight.category, flow = Kind.EXPENSE.name, from = today.withDayOfMonth(1).toString(), to = today.toString()),
            )
        }
    }
    fun saved(entry: Entry) {
        quick = null
        if (closing != null || guide != null) return
        scope.launch {
            val undo = toasts.show(
                s.pick("Đã lưu", "Saved") + " ${moneyText(entry.amount, entry.currency)} · ${s.categoryLabel(entry.category)}", EfMood.Success, s.pick("Hoàn tác", "Undo"),
            )
            if (undo) model.edit { void(entry.id, deleted = true) }
        }
    }

    LaunchedEffect(asked, state.loaded, state.demo, overview == null) {
        val action = asked ?: return@LaunchedEffect
        // Quick entry guesses from earlier entries, so it has to wait for them.
        if (!state.loaded || overview == null) return@LaunchedEffect
        // The widget shows the real ledger, so that is where its buttons write.
        if (state.demo) return@LaunchedEffect exitDemo()
        model.answered()
        val day = model.today.value
        modal = null
        limit = null
        rate = null
        closing = day.takeIf { action == WidgetAction.CLOSE_DAY }
        quick = when (action) {
            WidgetAction.ADD_EXPENSE -> QuickRequest(day.toString())
            WidgetAction.ADD_INCOME -> QuickRequest(day.toString(), kind = Kind.INCOME)
            WidgetAction.CLOSE_DAY -> null
        }
    }
    BackHandler(enabled = stack.isNotEmpty() || tab != Tab.TODAY) { back() }
    val covered = quick != null || closing != null || limit != null || rate != null || guide != null || modal != null && modal !is Sheet.Fund
    val journal = JournalActions(
        { filter = it }, ::openDay, { modal = Sheet.Detail(it) }, { modal = Sheet.Split(it) }, { if (it == null) add() else add(it) },
    )
    val cards = CardActions(
        { modal = Sheet.Card() }, { push(CARD + it) }, { modal = Sheet.Card(it) }, { card, reconcile -> modal = Sheet.Fund(card.id, reconcile) },
        { modal = Sheet.Detail(it) }, { push(SETTINGS) }, { openJournal(JournalFilter(open = true)) },
    )
    val tabs = Tab.entries.map { EfTab(it.label(s), it.icon) }
    EfScreen(
        // Hidden pages must not be reachable by a screen reader.
        if (covered) Modifier.clearAndSetSemantics {} else Modifier,
        bottomBar = {
            if (state.demo) DemoStrip(s, ::exitDemo)
            EfNavBar(tabs, tab.ordinal, { index ->
                val next = Tab.entries[index]
                if (next == Tab.JOURNAL && tab != next) filter = JournalFilter()
                go(next)
            }, EfTab(s.pick("Ghi", "Log"), EfIcons.Plus), { add() })
        },
    ) {
        val view = overview
        val route = listOf(tab.name, stack.lastOrNull().orEmpty(), state.demo.toString(), lang.code).joinToString("/")
        val pageState = rememberSaveableStateHolder()
        Box(Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding(), contentAlignment = Alignment.TopCenter) {
            if (state.loaded && view != null && guide == null) AnimatedContent(
                targetState = route, modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                // The old page is cut at once, the new one comes in quickly.
                transitionSpec = { fadeIn(tween(180)) + slideInHorizontally(tween(240, easing = EfMotion.EaseOut)) { it / 14 } togetherWith fadeOut(tween(1)) },
                label = "Page",
            ) { page ->
                pageState.SaveableStateProvider(page) {
                    val (tabName, top) = page.split("/")
                    val card = state.cards.find { CARD + it.id == top }
                    when {
                        top.startsWith(DAY) -> DayScreen(state, view, today, top.removePrefix(DAY), own, journal, ::back)
                        card != null -> CardScreen(state, card, today, cards, ::back)
                        top == GOALS -> GoalsScreen(view, { rate = it }, { limit = it }, ::back)
                        top == SETTINGS -> SettingsScreen(state, view, sync, connection, lang, SettingsActions(
                            model::setLanguage, { modal = Sheet.Connection }, model::syncNow, ::showDemo, ::exitDemo, ::showGuide, { go(Tab.CARDS) },
                            { scope.launch { model.edit { reportIn(it) } } }, { rate = it },
                        ), ::back)
                        tabName == Tab.JOURNAL.name -> JournalScreen(state, view, today, own, filter, journal)
                        tabName == Tab.ANALYSIS.name -> AnalysisScreen(
                            state, view, today, own, { own = it }, model.guide,
                            AnalysisActions({ add() }, ::openDay, { push(CARD + it) }, ::follow, ::openJournal) { rate = it },
                        )
                        tabName == Tab.CARDS.name -> CardsScreen(state, today, cards)
                        else -> TodayScreen(state, view, today, TodayActions(
                            goals = { if (state.goals.isEmpty()) limit = Goal(view.currency, amount = 0) else push(GOALS) },
                            closeDay = { closing = it }, add = { add() }, repeat = { add(template = it) }, insight = ::follow,
                            analysis = { go(Tab.ANALYSIS) }, journal = { openJournal(JournalFilter()) },
                            entry = { modal = Sheet.Detail(it) }, demo = ::showDemo, guide = ::showGuide, sync = sync,
                            settings = { push(SETTINGS) }, syncNow = { if (sync.connected) model.syncNow() else modal = Sheet.Connection },
                        ))
                    }
                }
            }
        }
    }

    if (guide != null) Onboarding(
        model, state, guide, today, lang, connection != null, hidden = quick != null,
        demo = ::showDemo, connect = { modal = Sheet.Connection }, log = { add() }, leave = ::leaveGuide,
    )
    Rising(closing) { day ->
        overview?.let { CloseDay(model, state, it, day, today, add = { add(day.toString()) }, close = { closing = null }) }
    }
    Rising(limit) { goal ->
        overview?.let { key(goal) { GoalForm(model, state, it, goal, today) { limit = null } } }
    }
    Rising(rate) { code ->
        val recent = state.activeEntries.firstOrNull { it.currency == code && it.effectiveKind in listOf(Kind.EXPENSE, Kind.INCOME) }
        overview?.let { key(code) { RateForm(model, it, code, recent, today) { rate = null } } }
    }
    Rising(quick) { request ->
        key(request.serial) {
            QuickAdd(model, state, request.date, today, request.template, { modal = Sheet.Card() }, { quick = null }, { quick = null; modal = Sheet.Edit(it) }, ::saved, startKind = request.kind, guided = guide != null)
        }
    }

    fun close() { modal = null }
    // All but the card's money are pages. A refund lies on its entry, so going back and forth between them changes nothing behind.
    Rising(modal.takeIf { it !is Sheet.Fund }) { sheet ->
        key(sheet) { when (sheet) {
            is Sheet.Edit -> EntryForm(model, state, sheet.entry, ::close)
            is Sheet.Detail -> state.entries.find { it.id == sheet.id }?.let { entry ->
                EntryDetail(model, state, entry, ::close, { modal = Sheet.Edit(entry) },
                    { modal = Sheet.Split(listOf(entry.id)) }, { modal = Sheet.Refund(entry.id) }, ::notice)
            }
            is Sheet.Split -> SplitForm(model, state.activeEntries.filter { it.id in sheet.ids }, ::close, ::notice)
            is Sheet.Card -> CardForm(model, sheet.card, ::close)
            is Sheet.Refund -> state.activeEntries.find { it.id == sheet.entryId }?.let { RefundForm(model, state, it) { modal = Sheet.Detail(it.id) } }
            Sheet.Connection -> ConnectionForm(model, connection, ::close)
            is Sheet.Fund -> Unit
        } }
    }
    (modal as? Sheet.Fund)?.let { sheet ->
        state.cards.find { it.id == sheet.cardId }?.let { key(sheet) { FundForm(model, state, it, sheet.reconcile, ::close) } }
    }
    // Last, so a page that covers the screen does not cover the message it caused.
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = if (state.demo) 140.dp else 92.dp), Alignment.BottomCenter) { EfToastHost(toasts) }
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

/** Shows for as long as the sample ledger is open, so nobody takes its numbers for their own. */
@Composable
private fun DemoStrip(s: AppStrings, exit: () -> Unit) = EfSurface(dark = true) {
    Row(
        Modifier.fillMaxWidth().background(EfFill.band).efHatch(EfFill.accent.copy(alpha = .16f)).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(s.demoBadge, Modifier.weight(1f), color = EfFill.accent, style = EfType.section, maxLines = 1)
        Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = exit).padding(horizontal = 12.dp), Alignment.Center) {
            Text(s.exitDemo, color = EfFill.white, style = EfType.section, maxLines = 1)
        }
    }
}

/** A page of the old design under the new header, until it is rebuilt. */
@Composable
fun OldPage(title: String, back: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize()) {
    EfHeader(title, leading = back?.let { { EfHeaderButton(EfIcons.ArrowLeft, LocalStrings.current.back, it) } })
    LedgerTheme { AmbientStage { Column(Modifier.fillMaxSize().background(Ink), content = content) } }
}

@Composable
fun PageList(content: LazyListScope.() -> Unit) = LazyColumn(
    modifier = Modifier.fillMaxSize(), state = rememberLazyListState(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 30.dp),
    content = content,
)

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
