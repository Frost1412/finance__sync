package vn.qltc.sokysu.khoi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.launch
import vn.qltc.sokysu.DayPart
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.LocalMoments
import vn.qltc.sokysu.Moments
import vn.qltc.sokysu.PageHost
import vn.qltc.sokysu.Place
import vn.qltc.sokysu.Rising
import vn.qltc.sokysu.StepHost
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
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.hideCategory
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.newId
import vn.qltc.sokysu.data.reportIn
import vn.qltc.sokysu.data.startingIn
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFitText
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfNavBar
import vn.qltc.sokysu.khoi.ef.EfScreen
import vn.qltc.sokysu.khoi.ef.EfStrings
import vn.qltc.sokysu.khoi.ef.EfSurface
import vn.qltc.sokysu.khoi.ef.EfTab
import vn.qltc.sokysu.khoi.ef.EfTheme
import vn.qltc.sokysu.khoi.ef.EfToastHost
import vn.qltc.sokysu.khoi.ef.EfToasts
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efPage
import vn.qltc.sokysu.rememberOpening
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalCategories
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.stringsFor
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
    data class Receive(val who: Owed) : Sheet
    data class Save(val saving: Saving? = null) : Sheet
    data class MoveSaving(val saving: Saving) : Sheet
    data class Category(val category: CustomCategory?, val income: Boolean) : Sheet
}

/** A sheet over the page it was opened from; everything else is a page of its own. */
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
fun LedgerApp(model: LedgerModel) {
    val lang by model.language.collectAsStateWithLifecycle()
    val s = remember(lang) { stringsFor(lang) }
    val state by model.snapshot.collectAsStateWithLifecycle()
    // The sample ledger is another one: its figures did not come out of the real ones.
    val moments = remember(state.demo) { Moments() }
    EfTheme(isSystemInDarkTheme(), if (lang == AppLang.EN) EfStrings.English else EfStrings.Vietnamese) {
        CompositionLocalProvider(LocalStrings provides s, LocalCategories provides state.categories, LocalMoments provides moments) { LedgerContent(model, lang, s) }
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
    val numbers by model.numbers.collectAsStateWithLifecycle()
    val toasts = remember { EfToasts() }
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
    fun notice(message: String) { scope.launch { toasts.show(message, EfMood.Success) } }
    /** For the few edits that are made without a form to show what went wrong. */
    fun change(done: String, action: suspend Repository.() -> Unit) {
        scope.launch {
            runCatching { model.edit(action) }.onSuccess { notice(done) }.onFailure { if (it is Exception) toasts.show(s.saveError(it), EfMood.Danger) else throw it }
        }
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
            val undo = toasts.show(
                s.pick("Đã lưu", "Saved") + " ${moneyText(entry.amount, entry.currency)} · ${s.categoryLabel(entry.category)}", EfMood.Success, s.pick("Hoàn tác", "Undo"),
            )
            if (undo) model.edit { void(entry.id, deleted = true) }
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
    val journal = JournalActions(
        { filter = it }, ::openDay, { modal = Sheet.Detail(it) }, { modal = Sheet.Split(it) }, { if (it == null) add() else add(it) },
    )
    val cards = CardActions(
        { modal = Sheet.Card() }, { push(CARD + it) }, { modal = Sheet.Card(it) }, { card, reconcile -> modal = Sheet.Fund(card.id, reconcile) },
        { modal = Sheet.Detail(it) }, { push(SETTINGS) }, { openJournal(JournalFilter(open = true)) },
        reset = { change(s.pick("Đã đưa số dư thẻ về số dư gốc.", "Card balance is back at its base amount.")) { resetCard(it, today) } },
        paid = { change(s.pick("Đã đánh dấu trả xong kỳ này.", "Marked as paid.")) { markCardPaid(it, today) } },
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
        val route = listOf(tab.name, stack.lastOrNull().orEmpty(), state.demo.toString(), lang.code, numbers.name).joinToString("/")
        Box(Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding(), contentAlignment = Alignment.TopCenter) {
            if (state.loaded && view != null && guide == null) PageHost(Place(route, tab.ordinal, stack.size), Modifier.widthIn(max = 680.dp).fillMaxSize()) { page ->
                val (tabName, top) = page.key.split("/")
                val card = state.cards.find { CARD + it.id == top }
                when {
                    top.startsWith(DAY) -> DayScreen(state, view, today, top.removePrefix(DAY), own, journal, ::back)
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
                        savings = { push(GOALS) }, debts = { push(DEBTS) },
                    ))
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
    // All but the card's money are pages. A refund lies on its entry, so going back and forth between them changes nothing behind.
    Rising(modal.takeIf { !it.floats }) { opened ->
        StepHost(opened, opened.level, Modifier.fillMaxSize().efPage(), Sheet::page) { sheet -> when (sheet) {
            is Sheet.Edit -> EntryForm(model, state, sheet.entry, ::close)
            is Sheet.Detail -> state.entries.find { it.id == sheet.id }?.let { entry ->
                EntryDetail(model, state, entry, ::close, { modal = Sheet.Edit(entry) },
                    { modal = Sheet.Split(listOf(entry.id)) }, { modal = Sheet.Refund(entry.id) }, ::notice)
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
            is Sheet.Refund -> state.activeEntries.find { it.id == sheet.entryId }?.let { RefundForm(model, state, it) { modal = Sheet.Detail(it.id) } }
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
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = if (state.demo) 140.dp else 92.dp), Alignment.BottomCenter) { EfToastHost(toasts) }
    if (model.opening) OpeningScreen(
        rememberOpening(model.inSight, state.loaded && overview != null) { model.opening = false }, remember { DayPart.at(LocalTime.now()) }, s, overview?.streak?.current ?: 0,
    )
    if (model.inSight && !model.opening) UpdateDialog(model, s)
}

/** Shows for as long as the sample ledger is open, so nobody takes its numbers for their own. */
@Composable
private fun DemoStrip(s: AppStrings, exit: () -> Unit) = EfSurface(dark = true) {
    Row(
        Modifier.fillMaxWidth().background(EfFill.band).efHatch(EfFill.accent.copy(alpha = .16f)).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The yellow button of the bar below stands up into the middle of this strip.
        val beside = (LocalConfiguration.current.screenWidthDp / 2 - 34 - 16 - 8).dp
        EfFitText(s.demoBadge, EfFill.accent, Modifier.widthIn(max = beside), EfType.section)
        Spacer(Modifier.weight(1f))
        Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = exit).padding(horizontal = 12.dp), Alignment.Center) {
            EfFitText(s.exitDemo, EfFill.white, Modifier.widthIn(max = beside), EfType.section)
        }
    }
}
