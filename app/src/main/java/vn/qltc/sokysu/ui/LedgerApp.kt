package vn.qltc.sokysu.ui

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
import vn.qltc.sokysu.data.CustomCategory
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NextMove
import vn.qltc.sokysu.data.Owed
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.hideCategory
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.newId
import vn.qltc.sokysu.data.reportIn
import vn.qltc.sokysu.data.startingIn
import vn.qltc.sokysu.widget.WidgetAction

private enum class Tab(val icon: String) {
    TODAY("dashboard"), JOURNAL("journal"), ANALYSIS("chart"), CARDS("cards");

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
    data class Receive(val who: Owed) : Sheet
    data class Save(val saving: Saving? = null) : Sheet
    data class MoveSaving(val saving: Saving) : Sheet
    data class Category(val category: CustomCategory?, val income: Boolean) : Sheet
}

private data class QuickRequest(val date: String, val template: Entry? = null, val kind: Kind = Kind.EXPENSE, val category: String = "", val serial: String = newId())

private const val DAY = "day:"
private const val CARD = "card:"
private const val GOALS = "goals"
private const val SETTINGS = "settings"
private const val DEBTS = "debts"
private const val CATEGORIES = "categories"

@Composable
fun LedgerApp(model: LedgerModel) = LedgerTheme {
    val lang by model.language.collectAsStateWithLifecycle()
    val s = remember(lang) { stringsFor(lang) }
    val state by model.snapshot.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalStrings provides s, LocalCategories provides state.categories) { AmbientStage { LedgerContent(model, lang, s) } }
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
    val numbers by model.numbers.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    /** Pages opened on top of the tab, newest last. */
    var stack by rememberSaveable { mutableStateOf(if (model.skinJustChanged) listOf(SETTINGS) else emptyList()) }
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
    fun notice(message: String) { scope.launch { snack.showSnackbar(message) } }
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
            snack.currentSnackbarData?.dismiss()
            val answer = snack.showSnackbar(
                s.pick("Đã lưu", "Saved") + " ${moneyText(entry.amount, entry.currency)} · ${s.categoryLabel(entry.category)}",
                s.pick("Hoàn tác", "Undo"), duration = SnackbarDuration.Short,
            )
            if (answer == SnackbarResult.ActionPerformed) model.edit { void(entry.id, deleted = true) }
        }
    }

    LaunchedEffect(asked, state.loaded, state.demo, overview == null) {
        val request = asked ?: return@LaunchedEffect
        val action = request.action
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
            WidgetAction.ADD_EXPENSE -> QuickRequest(day.toString(), category = request.category.takeIf { it in state.categories.options(income = false) }.orEmpty())
            WidgetAction.ADD_INCOME -> QuickRequest(day.toString(), kind = Kind.INCOME)
            else -> null
        }
        when (action) {
            WidgetAction.JOURNAL -> openJournal(JournalFilter())
            WidgetAction.ANALYSIS -> go(Tab.ANALYSIS)
            WidgetAction.CARDS -> go(Tab.CARDS)
            WidgetAction.GOALS -> { go(Tab.TODAY); push(GOALS) }
            else -> Unit
        }
    }
    BackHandler(enabled = stack.isNotEmpty() || tab != Tab.TODAY) { back() }
    val covered = quick != null || closing != null || limit != null || rate != null || guide != null
    val ambient = LocalAmbientMotion.current
    // The back gesture and saved forms change the screen without a touch on it.
    LaunchedEffect(tab, stack, covered) { ambient.wake() }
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
                Navigation(tab, s, onTab = { if (it == Tab.JOURNAL && tab != it) filter = JournalFilter(); go(it) }, add = { add() })
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            if (!covered) MetaphorBackdrop(Modifier.fillMaxSize())
            Column(Modifier.widthIn(max = 680.dp).fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(InkDeep.copy(alpha = 0.95f), Ink.copy(alpha = 0.72f))))
                        .padding(start = 16.dp, end = 8.dp)
                        .height(58.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (stack.isNotEmpty()) {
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
                            state.demo -> exitDemo()
                            sync.connected -> model.syncNow()
                            else -> modal = Sheet.Connection
                        }
                    }
                    if (stack.lastOrNull() != SETTINGS) {
                        IconAction("settings", s.tabSettings) { push(SETTINGS) }
                    }
                }
                val view = overview
                val route = listOf(tab.name, stack.lastOrNull().orEmpty(), state.demo.toString(), lang.code, numbers.name).joinToString("/")
                Box(Modifier.fillMaxWidth().height(5.dp)) {
                    HeaderRule()
                    RouteSlashEffect(route, Modifier.matchParentSize())
                }
                val pageState = rememberSaveableStateHolder()
                if (state.loaded && view != null && guide == null) AnimatedContent(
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
                        val (tabName, top) = page.split("/")
                        val card = state.cards.find { CARD + it.id == top }
                        when {
                            top.startsWith(DAY) -> JournalPage(
                                state, today, top.removePrefix(DAY), own, JournalFilter(), {}, ::openDay, { modal = Sheet.Detail(it) },
                                { modal = Sheet.Split(it) }, view.exchange, { add(top.removePrefix(DAY)) },
                            )
                            card != null -> PageList {
                                cardDetail(
                                    state, card, today, s, edit = { modal = Sheet.Card(card) },
                                    fund = { modal = Sheet.Fund(card.id, it) },
                                    reset = {
                                        scope.launch {
                                            runCatching { model.edit { resetCard(card.id, today) } }
                                                .onSuccess { notice(s.pick("Đã reset số dư thẻ về số dư gốc.", "Card balance reset to base amount.")) }
                                                .onFailure { if (it is Exception) notice(s.saveError(it)) }
                                        }
                                    },
                                    paid = {
                                        scope.launch {
                                            runCatching { model.edit { markCardPaid(card.id, today) } }
                                                .onSuccess { notice(s.pick("Đã đánh dấu trả xong kỳ này.", "Marked as paid.")) }
                                                .onFailure { if (it is Exception) notice(s.saveError(it)) }
                                        }
                                    },
                                    open = { modal = Sheet.Detail(it) },
                                )
                            }
                            top == GOALS -> PageList {
                                goalsPage(view, s, { rate = it }) { limit = it }
                                savingsSection(state.savings, today, s, { modal = Sheet.Save(it) }) { modal = Sheet.MoveSaving(it) }
                            }
                            top == DEBTS -> PageList { debtsPage(state, s, { modal = Sheet.Receive(it) }) { modal = Sheet.Detail(it) } }
                            top == CATEGORIES -> PageList {
                                categoriesPage(state.categories, s, { name, hide -> scope.launch { model.edit { hideCategory(name, hide) } } }) { category, income ->
                                    modal = Sheet.Category(category, income)
                                }
                            }
                            top == SETTINGS -> PageList {
                                settings(state, sync, connection, lang, model::setLanguage, model::setSkin, s, { modal = Sheet.Connection }, model::syncNow, ::showDemo, ::exitDemo, ::showGuide, { model.edit { restore(it) } }, {
                                    currencySettings(view, s, { scope.launch { model.edit { reportIn(it) } } }) { rate = it }
                                }, numbers, model::setNumbers, { push(CATEGORIES) }) { go(Tab.CARDS) }
                            }
                            tabName == Tab.JOURNAL.name -> JournalPage(
                                state, today, null, own, filter, { filter = it }, ::openDay, { modal = Sheet.Detail(it) },
                                { modal = Sheet.Split(it) }, view.exchange, { add() },
                            )
                            tabName == Tab.ANALYSIS.name -> Column {
                                if (!state.demo && view.currencies.isNotEmpty()) OneTimeHint(
                                    model.guide, Hint.ANALYSIS, s.pick("Chạm một danh mục hay nơi chi để xem các khoản phía sau.", "Tap a category or place to see the entries behind it."),
                                    Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
                                )
                                AnalysisPage(
                                    state, view, today, own, { own = it },
                                    AnalysisActions({ add() }, ::openDay, { push(CARD + it) }, ::follow, ::openJournal) { rate = it },
                                )
                            }
                            tabName == Tab.CARDS.name -> PageList { cardsScreen(state, s, { modal = Sheet.Card() }, { push(CARD + it) }) }
                            else -> PageList {
                                todayPage(state, view, today, s, TodayActions(
                                    goals = { if (state.goals.isEmpty()) limit = Goal(view.currency, amount = 0) else push(GOALS) },
                                    closeDay = { closing = it }, add = { add() }, repeat = { add(template = it) }, insight = ::follow,
                                    savings = { push(GOALS) }, debts = { push(DEBTS) },
                                    analysis = { go(Tab.ANALYSIS) }, journal = { openJournal(JournalFilter()) },
                                    entry = { modal = Sheet.Detail(it) }, demo = ::showDemo, guide = ::showGuide, sync = sync,
                                ))
                            }
                        }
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
            QuickAdd(model, state, request.date, today, request.template, { modal = Sheet.Card() }, { quick = null }, { quick = null; modal = Sheet.Edit(it) }, ::saved, startKind = request.kind, guided = guide != null, startCategory = request.category)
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
            is Sheet.Split -> SplitForm(model, state, state.activeEntries.filter { it.id in sheet.ids }, ::close, ::notice)
            is Sheet.Card -> CardForm(model, sheet.card, sheet.card?.let { state.resetRules[it.id] }, sheet.card?.let { state.dueRules[it.id] }, ::close, deleted = {
                close()
                sheet.card?.let { removed -> if (stack.lastOrNull() == CARD + removed.id) stack = stack.dropLast(1) }
            })
            is Sheet.Fund -> state.cards.find { it.id == sheet.cardId }?.let { FundForm(model, state, it, sheet.reconcile, ::close) }
            is Sheet.Refund -> state.activeEntries.find { it.id == sheet.entryId }?.let { RefundForm(model, state, it, ::close) }
            Sheet.Connection -> ConnectionForm(model, connection, ::close)
            is Sheet.Receive -> ReceiveForm(model, sheet.who, ::close)
            is Sheet.Save -> SavingForm(model, sheet.saving, overview?.currency ?: defaultCurrency, ::close)
            is Sheet.MoveSaving -> SavingMoveForm(model, sheet.saving, ::close)
            is Sheet.Category -> CategoryForm(model, sheet.category, sheet.income, ::close)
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
            Brush.horizontalGradient(listOf(Color.Transparent, Carmine.copy(alpha = 0.7f), AntiqueBright.copy(alpha = 0.92f), Carmine.copy(alpha = 0.7f), Color.Transparent)),
            Offset(0f, y), Offset(size.width, y), 1.1.dp.toPx(),
        )
        drawDiamond(Offset(size.width / 2f, y), 2.7.dp.toPx(), AntiqueBright)
    }
}

@Composable
private fun LedgerStatus(label: String, active: Boolean, syncing: Boolean, click: () -> Unit) {
    val tint = if (active) JadeBright else Muted
    val ambient = LocalAmbientMotion.current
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
            Canvas(Modifier.size(8.dp).graphicsLayer()) {
                // Read only while drawing, so the glow redraws one dot instead of recomposing the header every frame.
                val glow = if (active) 0.4f + 0.6f * ambient.swing(if (syncing) 600 else 1600) else 0.7f
                if (active) drawCircle(tint.copy(alpha = 0.36f * glow))
                drawCircle(tint.copy(alpha = if (active) 0.75f + 0.25f * glow else 0.8f), size.minDimension * .28f)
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
                TabItem(Tab.TODAY, selected, s, Modifier.weight(1f), onTab)
                TabItem(Tab.JOURNAL, selected, s, Modifier.weight(1f), onTab)
                Spacer(Modifier.width(72.dp))
                TabItem(Tab.ANALYSIS, selected, s, Modifier.weight(1f), onTab)
                TabItem(Tab.CARDS, selected, s, Modifier.weight(1f), onTab)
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
                // Four fixed slots cannot grow with the text size; the icon and the page title still do their part.
                fontSize = with(LocalDensity.current) { 12.dp.toSp() }, maxLines = 1, softWrap = false,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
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
