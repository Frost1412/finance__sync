package vn.qltc.sokysu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.qltc.sokysu.DayPart
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.LocalMoments
import vn.qltc.sokysu.Moments
import vn.qltc.sokysu.PageHost
import vn.qltc.sokysu.Place
import vn.qltc.sokysu.Rising
import vn.qltc.sokysu.StepHost
import vn.qltc.sokysu.motionIsOff
import vn.qltc.sokysu.data.Analysis
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.CustomCategory
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NextMove
import vn.qltc.sokysu.data.Owed
import vn.qltc.sokysu.data.Repository
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.hideCategory
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.newId
import vn.qltc.sokysu.data.reportIn
import vn.qltc.sokysu.data.startingIn
import vn.qltc.sokysu.rememberOpening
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

/** A small form over the page it was opened from; everything else is a page of its own. */
private val Sheet?.floats get() = this is Sheet.Fund || this is Sheet.Receive || this is Sheet.MoveSaving

/** An entry stands below everything that is opened from it. */
private val Sheet.level get() = if (this is Sheet.Detail || this is Sheet.Refund) 0 else 1

/** A refund lies on the page of its entry, so opening it moves nothing. */
private fun Sheet.page() = when (this) { is Sheet.Detail -> id; is Sheet.Refund -> entryId; else -> toString() }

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
    // The sample ledger is another one: its figures did not come out of the real ones.
    val moments = remember(state.demo) { Moments() }
    CompositionLocalProvider(LocalStrings provides s, LocalCategories provides state.categories, LocalMoments provides moments) { AmbientStage { LedgerContent(model, lang, s) } }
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
    val moments = LocalMoments.current
    val hands = LocalHapticFeedback.current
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
    /** For the few edits that are made without a form to show what went wrong. */
    fun change(done: String, action: suspend Repository.() -> Unit) {
        scope.launch { runCatching { model.edit(action) }.onSuccess { notice(done) }.onFailure { if (it is Exception) notice(s.saveError(it)) else throw it } }
    }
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
        hands.performHapticFeedback(HapticFeedbackType.LongPress)
        moments?.written = entry.id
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
    val covered = quick != null || closing != null || limit != null || rate != null || guide != null || modal != null && !modal.floats
    SideEffect { moments?.covered = covered || modal != null || model.opening }
    val ambient = LocalAmbientMotion.current
    // The back gesture and saved forms change the screen without a touch on it.
    LaunchedEffect(tab, stack, covered) { ambient.wake() }
    // Seen around a task until it has filled the screen.
    var bare by remember { mutableStateOf(covered) }
    val still = motionIsOff()
    LaunchedEffect(covered, still) { if (covered && !still) delay(700); bare = covered }
    val journal = JournalActions(
        { filter = it }, ::openDay, { modal = Sheet.Detail(it) }, { modal = Sheet.Split(it) }, { if (it == null) add() else add(it) },
    )
    val cards = CardActions(
        { modal = Sheet.Card() }, { push(CARD + it) }, { modal = Sheet.Card(it) }, { card, reconcile -> modal = Sheet.Fund(card.id, reconcile) },
        { modal = Sheet.Detail(it) }, { push(SETTINGS) }, { openJournal(JournalFilter(open = true)) },
        reset = { change(s.pick("Đã đưa số dư thẻ về số dư gốc.", "Card balance is back at its base amount.")) { resetCard(it, today) } },
        paid = { change(s.pick("Đã đánh dấu trả xong kỳ này.", "Marked as paid.")) { markCardPaid(it, today) } },
    )
    Scaffold(
        // Hidden pages must not be reachable by a screen reader.
        modifier = if (covered) Modifier.clearAndSetSemantics {} else Modifier,
        containerColor = Ink, contentColor = Paper, contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(InkDeep).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.demo) DemoStrip(s, ::exitDemo)
                Navigation(tab, s, onTab = { if (it == Tab.JOURNAL && tab != it) filter = JournalFilter(); go(it) }, add = { add() })
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            if (!(if (still) covered else bare)) MetaphorBackdrop(Modifier.fillMaxSize())
            val view = overview
            val route = listOf(tab.name, stack.lastOrNull().orEmpty(), state.demo.toString(), lang.code, numbers.name).joinToString("/")
            Box(Modifier.widthIn(max = 680.dp).fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
                if (state.loaded && view != null && guide == null) PageHost(Place(route, tab.ordinal, stack.size), Modifier.fillMaxSize()) { page ->
                    val (tabName, top) = page.key.split("/")
                    val card = state.cards.find { CARD + it.id == top }
                    when {
                        top.startsWith(DAY) -> DayScreen(state, view.exchange, today, top.removePrefix(DAY), own, journal, ::back)
                        card != null -> CardScreen(state, card, today, cards, ::back)
                        top == GOALS -> GoalsScreen(view, state.savings, today, { rate = it }, { limit = it }, { modal = Sheet.Save(it) }, { modal = Sheet.MoveSaving(it) }, ::back)
                        top == DEBTS -> DebtsScreen(state, { modal = Sheet.Receive(it) }, { modal = Sheet.Detail(it) }, ::back)
                        top == CATEGORIES -> CategoriesScreen(
                            state.categories, { name, hide -> scope.launch { model.edit { hideCategory(name, hide) } } },
                            { category, income -> modal = Sheet.Category(category, income) }, ::back,
                        )
                        top == SETTINGS -> SettingsScreen(state, view, sync, connection, lang, SettingsActions(
                            model::setLanguage, model::setSkin, { modal = Sheet.Connection }, model::syncNow, ::showDemo, ::exitDemo, ::showGuide, { go(Tab.CARDS) },
                            { scope.launch { model.edit { reportIn(it) } } }, { rate = it },
                            numbers, model::setNumbers, { push(CATEGORIES) }, { model.edit { restore(it) } },
                            model.updater.currentVersion(), { model.checkUpdate(manual = true) },
                        ), ::back)
                        tabName == Tab.JOURNAL.name -> JournalScreen(state, view.exchange, today, own, filter, journal)
                        tabName == Tab.ANALYSIS.name -> AnalysisScreen(
                            state, view, today, own, { own = it }, model.guide,
                            AnalysisActions({ add() }, ::openDay, { push(CARD + it) }, ::follow, ::openJournal) { rate = it },
                        )
                        tabName == Tab.CARDS.name -> CardsScreen(state, today, cards)
                        else -> TodayScreen(state, view, today, TodayActions(
                            goals = { if (state.goals.isEmpty()) limit = Goal(view.currency, amount = 0) else push(GOALS) },
                            closeDay = { closing = it }, add = { add() }, repeat = { add(template = it) }, insight = ::follow,
                            savings = { push(GOALS) }, debts = { push(DEBTS) },
                            analysis = { go(Tab.ANALYSIS) }, journal = { openJournal(JournalFilter()) },
                            entry = { modal = Sheet.Detail(it) }, demo = ::showDemo, guide = ::showGuide, sync = sync,
                            settings = { push(SETTINGS) }, syncNow = { if (sync.connected) model.syncNow() else modal = Sheet.Connection },
                        ))
                    }
                }
                // Runs along the rule under the head, whichever page that belongs to.
                RouteSlashEffect(route, Modifier.offset(y = HEAD_HEIGHT).fillMaxWidth().height(5.dp))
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
    // Anything that takes more than an amount is a page. A refund lies on its entry, so going back and forth moves nothing behind it.
    Rising(modal.takeIf { !it.floats }) { opened ->
        StepHost(opened, opened.level, Modifier.fillMaxSize().background(Ink), Sheet::page) { sheet -> when (sheet) {
            is Sheet.Edit -> EntryForm(model, state, sheet.entry, ::close)
            is Sheet.Detail, is Sheet.Refund -> state.entries.find { it.id == sheet.page() }?.let { entry ->
                EntryDetail(model, state, entry, ::close, { modal = Sheet.Edit(entry) },
                    { modal = Sheet.Split(listOf(entry.id)) }, { modal = Sheet.Refund(entry.id) }, ::notice)
                if (sheet is Sheet.Refund) RefundForm(model, state, entry) { modal = Sheet.Detail(entry.id) }
            }
            is Sheet.Split -> SplitForm(model, state, state.activeEntries.filter { it.id in sheet.ids }, ::close, ::notice)
            is Sheet.Card -> CardForm(
                model, sheet.card, sheet.card?.let { state.resetRules[it.id] }, sheet.card?.let { state.dueRules[it.id] }, ::close,
                deleted = {
                    close()
                    if (stack.lastOrNull() == CARD + sheet.card?.id) stack = stack.dropLast(1)
                },
            )
            is Sheet.Save -> SavingForm(model, sheet.saving, overview?.currency ?: defaultCurrency, ::close)
            is Sheet.Category -> CategoryForm(model, sheet.category, sheet.income, ::close)
            Sheet.Connection -> ConnectionForm(model, connection, ::close)
            is Sheet.Fund, is Sheet.Receive, is Sheet.MoveSaving -> Unit
        } }
    }
    (modal as? Sheet.Receive)?.let { ReceiveForm(model, it.who, ::close) }
    (modal as? Sheet.MoveSaving)?.let { SavingMoveForm(model, it.saving, ::close) }
    (modal as? Sheet.Fund)?.let { sheet ->
        state.cards.find { it.id == sheet.cardId }?.let { key(sheet) { FundForm(model, state, it, sheet.reconcile, ::close) } }
    }
    // Last, so a page that covers the screen does not cover the message it caused.
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = if (state.demo) 140.dp else 92.dp), Alignment.BottomCenter) {
        SnackbarHost(snack) { Snackbar(it, shape = Cut(8f), containerColor = PanelRaised, contentColor = Paper, actionColor = JadeBright) }
    }
    if (model.opening) OpeningScreen(
        rememberOpening(model.inSight, state.loaded && overview != null) { model.opening = false }, remember { DayPart.at(LocalTime.now()) }, s, overview?.streak?.current ?: 0,
    )
    if (model.inSight && !model.opening) UpdateDialog(model, s)
}

/** Shows for as long as the sample ledger is open, so nobody takes its numbers for their own. */
@Composable
private fun DemoStrip(s: AppStrings, exit: () -> Unit) = Row(
    Modifier.widthIn(max = 680.dp).fillMaxWidth().background(Brush.horizontalGradient(listOf(CarmineDeep, Carmine.copy(alpha = .55f), CarmineDeep)))
        .padding(start = PAGE_SIDE, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    // The seal of the bar below stands up into the middle of this strip.
    Text(s.demoBadge, Modifier.weight(1f).padding(end = 34.dp), color = AntiqueBright, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Box(Modifier.weight(1f).padding(start = 34.dp), Alignment.CenterEnd) { Link(s.exitDemo, exit, color = Paper) }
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
            val place by animateFloatAsState(selected.ordinal.toFloat(), tween(300, easing = FastOutSlowInEasing), label = "Tab")
            Row(
                Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 6.dp, vertical = 6.dp).drawBehind {
                    // One light for all four names, so changing the tab moves it instead of switching one off and another on.
                    val gap = 72.dp.toPx()
                    val slot = (size.width - gap) / 4
                    fun start(index: Int) = index * slot + if (index > 1) gap else 0f
                    val from = place.toInt().coerceIn(0, 3)
                    val x = start(from) + (start((from + 1).coerceAtMost(3)) - start(from)) * (place - from)
                    val inset = 2.dp.toPx()
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Carmine.copy(alpha = .30f), Jade.copy(alpha = .08f), Color.Transparent)),
                        Offset(x + inset, 0f), Size(slot - 2 * inset, size.height), CornerRadius(6.dp.toPx()),
                    )
                    val middle = Offset(x + slot / 2, 9.dp.toPx())
                    drawLine(CarmineBright.copy(alpha = .85f), middle - Offset(14.dp.toPx(), 0f), middle + Offset(14.dp.toPx(), 0f), 1.2.dp.toPx())
                    drawDiamond(middle, 3.dp.toPx(), AntiqueBright)
                },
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
    val color by animateColorAsState(if (current) AntiqueBright else Muted, tween(220), label = "TabColor")
    Column(
        modifier.clip(Cut(8f)).selectable(current, role = Role.Tab, onClick = { onClick(tab) }).padding(top = 15.dp, bottom = 7.dp),
        Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally,
    ) {
        Sigil(tab.icon, color, Modifier.size(20.dp))
        Text(
            tab.label(s), color = if (current) Paper else Muted,
            // Four fixed slots cannot grow with the text size; the icon and the page title still do their part.
            fontSize = with(LocalDensity.current) { 12.dp.toSp() }, maxLines = 1, softWrap = false,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
        )
    }
}
