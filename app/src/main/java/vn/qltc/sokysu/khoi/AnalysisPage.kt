package vn.qltc.sokysu.khoi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.Analysis
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Cadence
import vn.qltc.sokysu.data.CategoryBook
import vn.qltc.sokysu.data.CategoryTrend
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Forecast
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.MerchantSpending
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.Recurring
import vn.qltc.sokysu.data.SpendingPoint
import vn.qltc.sokysu.data.Tone
import vn.qltc.sokysu.data.Window
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.analyze
import vn.qltc.sokysu.data.changePercent
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.payerKey
import vn.qltc.sokysu.data.previousLabel
import vn.qltc.sokysu.data.weekdayName
import vn.qltc.sokysu.data.windowOf
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfColors
import vn.qltc.sokysu.khoi.ef.EfEmpty
import vn.qltc.sokysu.khoi.ef.EfEmptyLine
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFixedText
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIconButton
import vn.qltc.sokysu.khoi.ef.EfIconTone
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfMilestone
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfOption
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSegmented
import vn.qltc.sokysu.khoi.ef.EfSelect
import vn.qltc.sokysu.khoi.ef.EfSelectBar
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTabs
import vn.qltc.sokysu.khoi.ef.EfTrack
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.drawRim
import vn.qltc.sokysu.khoi.ef.drawSlab
import vn.qltc.sokysu.khoi.ef.efBleed
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efMethodIcon
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.khoi.ef.efSlab
import vn.qltc.sokysu.khoi.ef.efStyle
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.turning
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.GuideStore
import vn.qltc.sokysu.ui.Hint
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.payerName
import vn.qltc.sokysu.ui.rateAge
import vn.qltc.sokysu.ui.shareText

/** Stands in for a currency code when every currency is counted together. */
private const val ALL = "*"
private val dayMonth = DateTimeFormatter.ofPattern("dd.MM")

/** How long the ledger must be before a month end or a weekday can be told from chance; see `forecast` and `weekdays`. */
private const val FORECAST_DAYS = 15
private const val WEEKDAY_DAYS = 28

/** Traced for the web kit, but not among its Compose icons yet. */
private val Sliders: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    ImageVector.Builder("sliders", 24.dp, 24.dp, 48f, 48f).addPath(
        addPathNodes(
            "M31.27 6.1L31.27 9.35L4.05 9.35L4.05 14.34L31.28 14.34L31.28 17.64L37.52 17.64L37.52 14.34L44 14.34L44 9.33L37.53 9.33L37.53 6.1Z" +
                "M8.14 18.56L8.14 21.72L4.05 21.72L4.05 26.39L8.15 26.39L8.15 29.58L14.56 29.58L14.56 26.38L44 26.38L44 21.7L14.54 21.7L14.54 18.56Z" +
                "M25.27 30.36L25.27 33.77L4 33.77L4 38.72L25.44 38.72L25.11 41.9L31.92 41.9L31.64 38.72L43.95 38.72L43.95 33.77L31.79 33.77L31.79 30.36Z",
        ),
        fill = SolidColor(Color.Black),
    ).build()
}

class AnalysisActions(
    val add: () -> Unit, val openDay: (String) -> Unit, val openCard: (String) -> Unit,
    val insight: (Insight) -> Unit, val journal: (JournalFilter) -> Unit, val rate: (String) -> Unit,
)

/**
 * The figures on screen with what the page needs around them. They name their own currency and period: the controls may already
 * be one tap ahead. [since] is the first day with spending that is counted here.
 */
private class Report(val data: Analysis, val budget: BudgetStatus?, val since: LocalDate?, val act: AnalysisActions, val book: CategoryBook, s: AppStrings) {
    val window = data.window
    val money = Figures(data.currency, s, data.converted)
    val from = window.start.toString()
    val to = window.through.toString()
    val days = since?.let { (ChronoUnit.DAYS.between(it, window.through) + 1).toInt() } ?: 0
    /** Too young to say how this month compares; the page then tells what comes when. */
    val young get() = window.range == DashboardRange.MONTH && window.current && data.previousNet == null && !data.empty

    fun openCategory(category: String) = act.journal(JournalFilter(category = category, flow = Kind.EXPENSE.name, from = from, to = to))
}

private data class Filters(val payer: String = "", val without: List<String> = emptyList()) {
    val active get() = payer.isNotEmpty() || without.isNotEmpty()

    fun description(state: Snapshot, s: AppStrings) = listOfNotNull(
        payer.takeIf(String::isNotEmpty)?.let { s.pick("Chỉ tính ", "Only ") + payerName(it, state.cards, s) },
        without.takeIf { it.isNotEmpty() }?.let { names -> s.pick("Không tính ", "Without ") + names.joinToString { s.categoryLabel(it) } },
    ).joinToString(" · ")
}

private data class Reading(val data: Analysis, val since: LocalDate?, val filters: Filters)

private fun read(state: Snapshot, window: Window, currency: String, own: Boolean, exchange: Exchange?, filters: Filters): Reading {
    val entries = if (!filters.active) state.activeEntries else state.activeEntries.filter {
        (filters.payer.isEmpty() || payerKey(it, state.cards) == filters.payer) &&
            (it.category !in filters.without || it.effectiveKind != Kind.EXPENSE && it.effectiveKind != Kind.REFUND)
    }
    val today = window.today.toString()
    val priced = HashMap<String, Boolean>()
    fun counted(entry: Entry) = entry.date <= today && (entry.effectiveKind == Kind.EXPENSE || entry.effectiveKind == Kind.REFUND) &&
        priced.getOrPut(entry.currency) { entry.currency == currency || exchange?.quote(entry.currency, currency) != null }
    return Reading(
        analyze(entries, state.cards, window, currency, own, exchange),
        entries.filter(::counted).minOfOrNull(Entry::date)?.let(LocalDate::parse), filters,
    )
}

private enum class Why { YOUNG, WEEKDAYS, NUMBERS }

@Composable
fun AnalysisScreen(state: Snapshot, view: Overview, today: LocalDate, own: Boolean, setOwn: (Boolean) -> Unit, guide: GuideStore, act: AnalysisActions) {
    val s = LocalStrings.current
    val title = s.pick("Phân tích", "Analysis")
    if (view.currencies.isEmpty()) return Column(Modifier.fillMaxSize()) {
        EfHeader(title)
        EfEmpty(
            s.pick("Chưa có gì để phân tích", "Nothing to analyze yet"), Modifier.weight(1f).padding(horizontal = EfSpace.gutter),
            s.pick("Vài khoản chi đầu tiên là đủ để thấy tiền đi đâu.", "A few entries are enough to see where money goes."), EfIcons.Chart,
            s.pick("Ghi khoản đầu tiên", "Log the first one"), EfIcons.Plus, act.add,
        )
    }
    var range by rememberSaveable { mutableStateOf(DashboardRange.MONTH) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var filtering by rememberSaveable { mutableStateOf(false) }
    var payer by rememberSaveable { mutableStateOf("") }
    var without by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val filters = Filters(payer, without)
    var counting by rememberSaveable { mutableStateOf(false) }
    var why by rememberSaveable { mutableStateOf<Why?>(null) }
    val foreign = view.currencies - view.currency
    // Nothing is logged in the report currency itself: only the converted view has something to show.
    val all = foreign.isNotEmpty() && (wanted == ALL || view.currency !in view.currencies && wanted !in view.currencies)
    val currency = wanted?.takeIf { it in view.currencies } ?: view.currency
    val exchange = view.exchange.takeIf { all }
    val window = windowOf(range, today, offset)
    val shared = remember(state.index) { state.activeEntries.any { it.split } }
    // The previous result stays on screen until the next one is ready.
    val reading by produceState<Reading?>(null, state.index, window, currency, own, exchange, filters) {
        value = withContext(Dispatchers.Default) { read(state, window, currency, own, exchange, filters) }
    }
    val report = reading?.let { (data, since, applied) ->
        // A limit only belongs next to figures that count the same money: this month, own share, the same currencies.
        val budget = view.budget?.takeIf {
            !applied.active && own && data.window.range == DashboardRange.MONTH && data.window.current && it.goal.currency == data.currency && it.spent == data.net
        }
        val actions = if (applied.payer.isEmpty()) act else AnalysisActions(
            act.add, act.openDay, act.openCard, act.insight, { act.journal(it.copy(payer = applied.payer)) }, act.rate,
        )
        Report(data, budget, since, actions, state.categories, s)
    }

    Column(Modifier.fillMaxSize()) {
        EfHeader(title, below = 10.dp) {
            EfHeaderButton(EfIcons.Filter, s.pick("Lọc", "Filter"), { filtering = true })
            if (foreign.isNotEmpty() || shared) EfHeaderButton(
                Sliders, s.pick("Cách tính: loại tiền, phần chia, tỷ giá", "What is counted: currency, split bills, rates"), { counting = true },
            )
        }
        PeriodRow(window, range, { offset += it }) { range = it; offset = 0 }
        TabNames(
            listOf(s.pick("Tổng quan", "Overview"), s.pick("Tiền đi đâu", "Where to"), s.pick("Nhịp chi", "Rhythm"), s.pick("Vào và ra", "In and out")), tab,
        ) { tab = it }
        val shown = report ?: return@Column
        if (foreign.isNotEmpty() || !own) CountingStrip(shown.data, exchange, foreign, own) { counting = true }
        if (!state.demo) OneTimeHint(
            guide, Hint.ANALYSIS, s.pick("Chạm một danh mục hay nơi chi để xem các khoản phía sau.", "Tap a category or place to see the entries behind it."),
            Modifier.padding(horizontal = EfSpace.gutter, vertical = 8.dp),
        )
        val turn = rememberTurn(tab)
        key(tab, shown.window.range) {
            LazyColumn(Modifier.fillMaxSize().turning(turn), rememberLazyListState(), PaddingValues(start = EfSpace.gutter, end = EfSpace.gutter, bottom = 30.dp)) {
                if (filters.active) item("filters") {
                    Tile(filters.description(state, s), Modifier.padding(vertical = 6.dp), EfIcons.Filter,
                        tail = EfIcons.ChevronRight, lines = Int.MAX_VALUE, onClick = { filtering = true })
                }
                when (tab) {
                    0 -> overview(shown, s, exchange == null, { tab = 2 }, { why = it }) { range = DashboardRange.MONTH; offset = it }
                    1 -> places(shown, s, exchange == null)
                    2 -> rhythm(shown, s, exchange == null) { why = it }
                    else -> flow(shown, s)
                }
            }
        }
    }
    if (filtering) EfSheet(s.pick("Lọc", "Filter"), { filtering = false }, foot = {
        if (filters.active) EfIconButton(EfIcons.Reset, s.pick("Bỏ lọc", "Clear"), { payer = ""; without = emptyList() }, tone = EfIconTone.Secondary, size = EfSize.Large)
        EfButton(s.pick("Xem phân tích", "Show analysis"), { filtering = false }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large)
    }) {
        val payers = remember(state.index) { state.activeEntries.map { payerKey(it, state.cards) }.distinct() }
        val categories = remember(state.index) { state.activeEntries.filter { it.effectiveKind == Kind.EXPENSE }.map { it.category }.distinct() }
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.x3)) {
            EfSelectBar(
                s.pick("Trả bằng", "Paid with"), listOf(EfOption("", s.pick("Tất cả", "All"))) + payers.map { EfOption(it, payerName(it, state.cards, s)) },
                payer, { payer = it }, icon = EfIcons.CreditCard,
            )
            if (categories.isNotEmpty()) Column {
                EfSection(s.pick("Danh mục được tính", "Categories counted"), above = 4.dp)
                Pairs(categories) { category, cell ->
                    val out = category in without
                    Tile(
                        s.categoryLabel(category), cell.alpha(if (out) .5f else 1f).semantics { toggleableState = ToggleableState(!out) }, efCategoryIcon(category),
                        tail = if (out) null else EfIcons.Check, role = Role.Checkbox,
                    ) { without = if (out) without - category else without + category }
                }
                Quietly(s.pick("Chạm để bỏ danh mục khỏi phân tích", "Tap to leave a category out"), Modifier.padding(top = 10.dp))
            }
        }
    }
    if (counting) CountingSheet(view, foreign, if (all) ALL else currency, { wanted = it }, own.takeIf { shared || !own }, setOwn, report?.data, { counting = false }) {
        counting = false
        act.rate(it)
    }
    why?.let { WhySheet(it) { why = null } }
}

// ——— Above the page ———

private fun monthName(date: LocalDate, s: AppStrings, short: Boolean = false) =
    s.pick("Tháng ${date.monthValue}", date.format(DateTimeFormatter.ofPattern(if (short) "MMM" else "MMMM", s.dateLocale)))

/** The period's name, longest first; the row takes the first that fits. */
private fun windowNames(window: Window, s: AppStrings): List<String> = when (window.range) {
    DashboardRange.WEEK -> (window.start.format(dayMonth) to window.end.format(dayMonth)).let { (from, to) -> listOf("$from – $to", "$from–$to") }
    DashboardRange.MONTH -> window.start.let {
        listOf(
            s.pick("Tháng ${it.monthValue}, ${it.year}", "${monthName(it, s)} ${it.year}"),
            s.pick("Thg ${it.monthValue}, ${it.year}", "${monthName(it, s, short = true)} ${it.year}"), "${it.monthValue}.${it.year}",
        )
    }
    DashboardRange.YEAR -> listOf(s.pick("Năm ${window.start.year}", "${window.start.year}"), "${window.start.year}")
}

/** One step back or forward, the period's name, and how long a period is. Two lines where one would cut the name. */
@Composable
private fun PeriodRow(window: Window, range: DashboardRange, step: (Int) -> Unit, choose: (DashboardRange) -> Unit) {
    val s = LocalStrings.current
    val measurer = rememberTextMeasurer(16)
    val density = LocalDensity.current
    val names = windowNames(window, s)
    val lengths = DashboardRange.entries.map(s::rangeLabel)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = EfSpace.gutter)) {
        fun wide(text: String, style: TextStyle) = with(density) { measurer.measure(text, style, softWrap = false).size.width.toDp() }
        val switch = maxOf(56.dp, lengths.maxOf { wide(it, EfType.uiStrong) } + 24.dp) * lengths.size
        // Room for both steps even while there is no later period, so that nothing jumps after the first step back.
        val name = names.firstOrNull { wide(it, PERIOD) <= maxWidth - switch - 47.dp }
        val pick = @Composable { modifier: Modifier ->
            EfSegmented(lengths, range.ordinal, { choose(DashboardRange.entries[it]) }, s.pick("Kỳ", "Period"), modifier, EfSize.Small)
        }
        val steps = @Composable { text: String, modifier: Modifier ->
            Row(modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Step(EfIcons.ChevronLeft, s.pick("Kỳ trước", "Previous period"), 22.dp, 6.dp) { step(-1) }
                Text(text, Modifier.semantics { contentDescription = names.first() }, style = PERIOD, maxLines = 1)
                if (window.end < window.today) Step(EfIcons.ChevronRight, s.pick("Kỳ sau", "Next period"), 25.dp, 13.dp) { step(1) }
            }
        }
        if (name != null) Row(verticalAlignment = Alignment.CenterVertically) { steps(name, Modifier.weight(1f)); pick(Modifier) }
        else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { steps(names.first(), Modifier); pick(Modifier.fillMaxWidth()) }
    }
}

private val PERIOD = EfType.barStrong.tabular()

/** 48 dp to press around a small arrow that takes only [width] of the row, with its middle at [center]. */
@Composable
private fun Step(icon: ImageVector, label: String, width: Dp, center: Dp, onClick: () -> Unit) = Box(
    Modifier.layout { measurable, _ ->
        val touch = EfSpace.touch.roundToPx()
        val box = measurable.measure(Constraints.fixed(touch, touch))
        val height = 40.dp.roundToPx()
        layout(width.roundToPx(), height) { box.place(center.roundToPx() - touch / 2, (height - touch) / 2) }
    }.clickable(null, null, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
    Alignment.Center,
) { Icon(icon, null, Modifier.size(16.dp), Ef.colors.text) }

/** The four parts of the page. Their names shrink before one of them would be cut. */
@Composable
private fun TabNames(names: List<String>, selected: Int, choose: (Int) -> Unit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = EfSpace.gutter).layout { measurable, constraints ->
            // The kit's tabs bring margins for the middle of a page. Here the period stands above and the page starts right below.
            val box = measurable.measure(constraints)
            val above = 6.dp.roundToPx()
            layout(box.width, box.height - above - 10.dp.roundToPx()) { box.place(0, -above) }
        },
    ) {
        val words = names.sumOf { measurer.measure(it, EfType.barStrong, softWrap = false).size.width }
        val room = with(density) { (maxWidth - 78.dp).toPx() }
        val fit = (room / words * .985f).coerceAtMost(1f)
        CompositionLocalProvider(LocalDensity provides if (fit == 1f) density else Density(density.density, density.fontScale * fit)) { EfTabs(names, selected, choose) }
    }
}

/** Says what the figures count whenever that is not simply everything there is. */
@Composable
private fun CountingStrip(data: Analysis, exchange: Exchange?, foreign: List<String>, own: Boolean, open: () -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val quotes = foreign.mapNotNull { exchange?.quote(it, data.currency) }
    val missing = data.leftOut.joinToString { it.currency }
    Row(
        Modifier.fillMaxWidth().clickable(null, null, role = Role.Button, onClick = open).background(colors.text.copy(alpha = .08f)).efHatch(colors.hatch, 4.dp)
            .heightIn(min = 32.dp).padding(horizontal = EfSpace.gutter, vertical = 4.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Icon(if (foreign.isEmpty()) EfIcons.Split else EfIcons.Transfer, null, Modifier.size(14.dp), colors.text)
        Text(
            when {
                foreign.isEmpty() -> s.pick("Tính theo tổng hóa đơn", "Counting full bills")
                missing.isNotEmpty() -> s.pick("Gộp mọi loại tiền", "All currencies")
                exchange != null -> unitOf(data.currency).let { s.pick("Gộp mọi loại tiền, quy về $it", "All currencies, in $it") }
                else -> s.pick("Chỉ tính ${data.currency}", "${data.currency} only")
            }, Modifier.weight(1f), style = EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            when {
                missing.isNotEmpty() -> s.pick("Thiếu tỷ giá $missing", "No rate for $missing")
                foreign.isEmpty() -> ""
                !own -> s.totalBill
                exchange == null -> foreign.joinToString().let { s.pick("Không gồm $it", "Without $it") }
                else -> quotes.singleOrNull()?.text ?: s.pick("${quotes.size} tỷ giá", "${quotes.size} rates")
            }, color = if (missing.isEmpty()) colors.text else colors.warningText, style = EfType.ui.tabular(), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Icon(EfIcons.ChevronRight, null, Modifier.size(14.dp), colors.text)
    }
}

// ——— Overview ———

private fun LazyListScope.overview(r: Report, s: AppStrings, single: Boolean, weekdays: () -> Unit, explain: (Why) -> Unit, openMonth: (Int) -> Unit) {
    item("total") { if (r.young) FirstDaysHero(r) else TotalHero(r) }
    if (r.data.empty) return nothing(r, s, single)
    val notes = notes(r.data, r.budget, s, r.money, r.act, r.book, weekdays)
    fun pace() = item("pace") { Pace(r) }
    fun track() = item("track") { FirstDaysTrack(r) { explain(Why.YOUNG) } }
    fun list() {
        if (r.data.forecast != null || notes.isNotEmpty() || r.data.leftOut.isNotEmpty()) item("notes") {
            Column {
                EfSection(s.pick("Có gì đáng chú ý?", "What stands out?"))
                Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                    r.data.forecast?.let { ForecastBar(r, it) }
                    LeftOutBars(r)
                    notes.forEach { NoteBar(it) }
                }
            }
        }
    }
    when {
        r.window.range != DashboardRange.MONTH -> item("columns") { Periods(r, notes, openMonth) }
        r.young && r.days < FORECAST_DAYS -> { track(); pace(); list() }
        else -> { pace(); list(); if (r.young) track() }
    }
}

private fun LazyListScope.nothing(r: Report, s: AppStrings, single: Boolean) = item("nothing") {
    Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(EfSpace.bars)) {
        EfEmpty(
            if (single) s.noCurrencyActivity(r.data.currency) else s.pick("Chưa có khoản chi nào tính được trong kỳ này.", "No spending could be counted in this period."),
            icon = EfIcons.Chart,
        )
        LeftOutBars(r)
    }
}

/** The total of the period; how it compares stands on the slab. */
@Composable
private fun TotalHero(r: Report) {
    val s = LocalStrings.current
    val data = r.data
    val now = r.window.current
    val start = r.window.start
    val past = r.window.previous.start
    val year = r.window.range == DashboardRange.YEAR
    val label = when (r.window.range) {
        DashboardRange.WEEK -> if (now) s.pick("ĐÃ CHI 7 NGÀY QUA", "SPENT IN THE LAST 7 DAYS") else s.pick("ĐÃ CHI 7 NGÀY", "SPENT IN 7 DAYS")
        DashboardRange.MONTH -> if (now) s.pick("ĐÃ CHI THÁNG NÀY", "SPENT THIS MONTH") else monthName(start, s).uppercase().let { s.pick("ĐÃ CHI $it", "SPENT IN $it") }
        DashboardRange.YEAR -> if (now) s.pick("ĐÃ CHI NĂM NAY", "SPENT THIS YEAR") else s.pick("ĐÃ CHI NĂM ${start.year}", "SPENT IN ${start.year}")
    }
    val before = data.previousNet
    val other = r.window.previousLabel(s)
    val than = when (r.window.range) {
        DashboardRange.WEEK -> s.pick("7 ngày trước", "the week before")
        DashboardRange.MONTH -> if (now) s.pick("cùng kỳ", "last month") else s.pick("tháng trước đó", "the month before")
        DashboardRange.YEAR -> if (now) s.pick("cùng kỳ", "last year") else s.pick("năm trước đó", "the year before")
    }
    val lines: List<String>
    val spoken: String
    if (before == null) {
        lines = listOf(s.pick("Sổ chưa đủ dài", "The ledger is too short"), s.pick("để so với $other", "to compare with $than"))
        spoken = lines.joinToString(" ", postfix = ".")
    } else {
        val change = data.net - before
        val percent = changePercent(data.net, before)?.let { "${abs(it)}%" }
        val then = when (r.window.range) {
            DashboardRange.WEEK -> s.pick("khi đó", "then")
            DashboardRange.MONTH -> s.pick("tháng ${past.monthValue}", monthName(past, s))
            DashboardRange.YEAR -> s.pick("năm ${past.year}", "${past.year}")
        }
        val sign = if (change > 0) "+" else if (change < 0) "−" else ""
        lines = listOf(
            if (change > 0) s.pick("Hơn $than", "More than $than") else if (change < 0) s.pick("Ít hơn $than", "Less than $than") else s.pick("Bằng $than", "Same as $than"),
            percent?.let { sign + it } ?: r.money.full(abs(change), sign),
            "$then: ${r.money.brief(before)}",
        )
        val size = listOfNotNull(percent, r.money.full(abs(change))).joinToString(" · ")
        spoken = when {
            change == 0L -> s.pick("Bằng $other", "Same as $other")
            change > 0 -> s.pick("$size nhiều hơn $other", "$size more than $other")
            else -> s.pick("$size ít hơn $other", "$size less than $other")
        }
    }
    SlabHero(192.dp, if (year) .94f else .84f, if (year) .54f else .62f, lines = lines, strong = if (before == null) -1 else 1, spoken = spoken) {
        EfNumber(r.money.full(data.net), label, size = if (year) 60.dp else 84.dp)
    }
}

/** While there is nothing to compare with, the limit of the month stands beside the total. */
@Composable
private fun FirstDaysHero(r: Report) {
    val s = LocalStrings.current
    val budget = r.budget
    val since = r.since?.takeIf { it > r.window.start }
    val lines = when {
        budget == null -> listOf(s.pick("Sổ chưa đủ dài", "The ledger is too short"), s.pick("để so với ${r.window.previousLabel(s)}", "to compare with last month"))
        budget.since != null -> listOf(
            s.pick("Hạn mức tháng đầu", "Limit, first month"), r.money.full(budget.limit),
            monthName(r.window.start.plusMonths(1), s).let { s.pick("từ ${it.lowercase()}: ", "from $it: ") } + r.money.exact(budget.goal.amount),
        )
        else -> listOf(
            s.pick("Hạn mức tháng", "Monthly limit"), r.money.exact(budget.limit),
            r.money.full(abs(budget.remaining)).let { if (budget.over) s.pick("Vượt $it", "$it over") else s.pick("Còn $it", "$it left") },
        )
    }
    Column {
        SlabHero(202.dp, .8f, .42f, at = DpOffset(28.dp, 28.dp), slabAtStart = true, lines = lines, strong = if (budget == null) -1 else 1) {
            EfNumber(
                r.money.full(r.data.net), since?.format(dayMonth)?.let { s.pick("ĐÃ CHI TỪ $it", "SPENT SINCE $it") } ?: s.pick("ĐÃ CHI THÁNG NÀY", "SPENT THIS MONTH"),
                size = 76.dp, tone = EfNumberTone.OnSlab,
            )
        }
        budget?.let { LimitGauge(it) }
    }
}

/** What the page can tell already, and when the rest will come. */
@Composable
private fun FirstDaysTrack(r: Report, why: () -> Unit) {
    val s = LocalStrings.current
    val first = r.since ?: r.window.today
    // Three quiet days at the start of a month are forgiven, as in the comparison itself.
    val compared = YearMonth.from(first).plusMonths(if (first.dayOfMonth <= 4) 1 else 2).atDay(1).format(dayMonth)
    val ready = s.pick("Đã có", "Ready")
    val unit = s.pick("NGÀY", "DAYS")
    Column {
        EfSection(s.pick("Sổ mới được ${r.days} ngày", "${s.days(r.days)} on record"), action = s.pick("Vì sao?", "Why?") + " ›", onAction = why)
        EfTrack(listOf(
            EfMilestone("1", s.pick("NGÀY", "DAY"), s.pick("Tổng, danh mục, lịch chi", "Total, categories, calendar"), ready, reached = true),
            EfMilestone("14", unit, s.pick("Dự báo cuối tháng", "Month-end forecast"), when {
                r.days >= FORECAST_DAYS -> ready
                r.days == FORECAST_DAYS - 1 -> s.pick("Ngày mai", "Tomorrow")
                else -> "${r.days} / 14"
            }, reached = r.days >= FORECAST_DAYS),
            EfMilestone("28", unit, s.pick("Thứ nào tốn nhất", "Costliest weekday"), if (r.days >= WEEKDAY_DAYS) ready else "${r.days} / 28", reached = r.days >= WEEKDAY_DAYS),
            EfMilestone("2", s.pick("THÁNG", "MONTHS"), s.pick("So với cùng kỳ", "Against last month"), s.pick("Từ $compared", "From $compared")),
            EfMilestone(
                "3", s.pick("LẦN", "TIMES"), s.pick("Khoản định kỳ", "Recurring bills"), if (r.data.recurring.isEmpty()) s.pick("Khi lặp đều", "Once steady") else ready,
                reached = r.data.recurring.isNotEmpty(),
            ),
        ))
    }
}

@Composable
private fun Pace(r: Report) {
    val s = LocalStrings.current
    val data = r.data
    var picked by rememberSaveable(r.from) { mutableIntStateOf(0) }
    val day = if (picked in 1..data.pace.size) picked else data.pace.size
    val here = r.money.full(data.pace[day - 1])
    val before = data.previousPace.getOrNull(day - 1)?.let { r.money.full(it) }
    val limit = r.budget?.limit
    val summary = s.pick("Tổng dồn theo ngày. Đến ngày $day: $here", "Running total by day. Up to day $day: $here") +
        before?.let { s.pick(", tháng trước $it", ", last month $it") }.orEmpty() +
        limit?.let { r.money.exact(it) }?.let { s.pick(", hạn mức $it", ", limit $it") }.orEmpty() +
        data.forecast?.let { moneyText(it.total, data.currency) }?.let { s.pick(", cuối tháng khoảng $it", ", month end around $it") }.orEmpty()
    val narrow = LocalConfiguration.current.screenWidthDp < 380
    fun month(date: LocalDate) = if (narrow) s.pick("Thg ${date.monthValue}", monthName(date, s, short = true)) else monthName(date, s, short = true)
    Column(Modifier.padding(top = 14.dp)) {
        PaceKey(month(r.window.start) to here, before?.let { month(r.window.previous.start) to it }, s.pick("Ngày $day", "Day $day"))
        PaceChart(data.pace, data.previousPace, limit, data.forecast, r.window.end.dayOfMonth, day, r.money, summary, Modifier.padding(top = 2.dp)) { picked = it }
    }
}

/** Days of a week or months of a year as columns; the one chosen opens from the bar below. */
@Composable
private fun Periods(r: Report, notes: List<Note>, openMonth: (Int) -> Unit) {
    val s = LocalStrings.current
    val yearly = r.window.range == DashboardRange.YEAR
    val points = r.data.charts.timeline
    var picked by rememberSaveable(r.from, r.window.range) { mutableIntStateOf(-1) }
    val index = picked.takeIf { it in points.indices } ?: points.indices.maxBy { points[it].amount }
    val point = points[index]
    val start = point.period.start
    fun name(it: SpendingPoint) = if (yearly) monthName(it.period.start, s) else weekdayName(it.period.start.dayOfWeek, s)
    val open: (() -> Unit)? = when {
        !yearly -> ({ r.act.openDay(start.toString()) })
        start > r.window.today -> null
        else -> ({ openMonth(ChronoUnit.MONTHS.between(YearMonth.from(r.window.today), YearMonth.from(start)).toInt()) })
    }
    Column {
        EfSection(if (yearly) s.pick("Từng tháng", "Month by month") else s.pick("Từng ngày", "Day by day"), action = s.pick("Chạm để xem", "Tap to read"))
        AmountColumns(points.map {
            AmountColumn(
                if (yearly) "${it.period.start.monthValue}" else s.shortWeekday(it.period.start.dayOfWeek), it.amount, r.money.whole(it.amount), "${name(it)}: ${r.money.full(it.amount)}",
            )
        }, index, 150.dp, Modifier.padding(top = 4.dp)) { picked = it }
        Column(Modifier.padding(top = 10.dp), Arrangement.spacedBy(EfSpace.bars)) {
            SentenceBar(
                name(point), r.money.full(point.amount), lead = "${if (yearly) start.monthValue else start.dayOfMonth}", selected = true, more = s.txCount(point.count), onClick = open,
            )
            LeftOutBars(r)
            notes.forEach { NoteBar(it) }
        }
    }
}

/** One thing worth knowing, with its figure apart from the words. */
internal class Note(val icon: ImageVector, val title: String, val figure: String, val alarm: Boolean = false, val open: (() -> Unit)? = null)

/** The category that moved the total, once the total moved enough to ask why. */
private fun driver(data: Analysis): CategoryTrend? {
    val before = data.previousNet ?: return null
    if (data.net == before || abs(changePercent(data.net, before) ?: 0) < 10) return null
    return data.drivers.firstOrNull { (it.amount - (it.previous ?: 0) > 0) == (data.net > before) }
}

/**
 * The same findings in the same order as `insights`, except the one about the month's end, which [ForecastBar] tells in full.
 * AnalysisPageTest holds the two together.
 */
internal fun notes(data: Analysis, budget: BudgetStatus?, s: AppStrings, money: Figures, act: AnalysisActions, book: CategoryBook = CategoryBook(), weekdays: () -> Unit): List<Note> = buildList {
    val from = data.window.start.toString()
    val to = data.window.through.toString()
    fun category(name: String) = { act.journal(JournalFilter(category = name, flow = Kind.EXPENSE.name, from = from, to = to)) }
    fun place(name: String) = { act.journal(JournalFilter(query = name)) }
    if (budget?.over == true) add(Note(EfIcons.Warning, s.pick("Đã vượt hạn mức", "Over the limit"), budget.text(-budget.remaining), alarm = true))
    val bills = if (data.window.current) data.recurring else emptyList()
    bills.filter { it.increase > it.before / 20 }.forEach {
        add(Note(EfIcons.Repeat, s.pick("${it.name} vừa tăng giá", "${it.name} went up"), money.beside(it.increase, "+"), open = place(it.name)))
    }
    val change = data.change ?: 0
    val percent = data.previousNet?.let { changePercent(data.net, it) } ?: 0
    if (abs(percent) >= 10) {
        val more = change > 0
        val driver = driver(data)
        if (driver == null) add(Note(
            EfIcons.Chart, s.pick("Chi ${if (more) "nhiều" else "ít"} hơn ${abs(percent)}%", "Spending is ${abs(percent)}% ${if (more) "higher" else "lower"}"), money.beside(abs(change)),
        )) else {
            val label = s.categoryLabel(driver.label)
            add(Note(
                efCategoryIcon(driver.label, book), s.pick("$label ${if (more) "tăng" else "giảm"} nhiều nhất", "$label ${if (more) "rose" else "fell"} the most"),
                money.beside(abs(driver.amount - (driver.previous ?: 0)), if (more) "+" else ""), open = category(driver.label),
            ))
        }
    }
    data.anomalies.take(2).forEach {
        val title = s.pick("${it.entry.merchant}: lớn khác thường", "${it.entry.merchant}: unusually large")
        val times = it.ratio.roundToInt()
        add(Note(EfIcons.AlertCircle, title, s.pick("gấp $times lần", "$times times")) { act.insight(Insight(Tone.INFO, title, "", entryId = it.entry.id)) })
    }
    bills.filter { it.next in data.window.today..data.window.today.plusDays(7) }.minByOrNull(Recurring::next)?.let {
        add(Note(EfIcons.Repeat, s.pick("Sắp đến hạn: ${it.name}", "Due soon: ${it.name}"), it.next.format(dayMonth), open = place(it.name)))
    }
    val everyday = data.weekdays.values.sum() / 7
    data.weekdays.maxByOrNull { it.value }?.takeIf { everyday > 0 && it.value * 2 >= everyday * 3 }?.let { (day, average) ->
        add(Note(EfIcons.Calendar, weekdayName(day, s).let { s.pick("$it là ngày tốn nhất", "$it costs the most") }, money.beside(average), open = weekdays))
    }
    data.merchants.filter { it.count >= 5 && it.amount / it.count <= data.stats.medianTicket }.maxByOrNull(MerchantSpending::amount)?.let {
        add(Note(EfIcons.Coins, s.pick("${it.name}: nhỏ, nhiều lần", "${it.name}: small but frequent"), s.pick("${it.count} lần", "${it.count} times"), open = place(it.name)))
    }
    data.categories.firstOrNull { it.label == OTHER }?.takeIf { it.amount * 5 >= data.charts.expenses }?.let {
        add(Note(EfIcons.Empty, s.pick("Nhiều khoản chưa phân loại", "Many entries are uncategorized"), money.beside(it.amount), open = category(OTHER)))
    }
}

@Composable
private fun NoteBar(note: Note) =
    if (note.alarm) EfBar(note.title, icon = note.icon) { AlarmFigure(note.figure) } else SentenceBar(note.title, note.figure, note.icon, onClick = note.open)

/** An amount at the end of a bar, red while it is beyond a limit. */
@Composable
internal fun AlarmFigure(text: String, selected: Boolean = false, alarm: Boolean = true, icon: ImageVector? = null) = Row(
    Modifier.padding(end = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    val colors = Ef.colors
    // The chosen bar has the ground of the other surface, so it needs that surface's red.
    val red = if (selected) (if (colors.dark) EfColors.Light else EfColors.Dark).dangerText else colors.dangerText
    val ink = if (selected) colors.selectedText else colors.text
    Text(text, color = if (alarm) red else ink, style = EfType.barStrong.tabular(), maxLines = 1)
    icon?.let { Icon(it, null, Modifier.size(14.dp), ink) }
}

/** Where the month is heading; pressing it shows what the estimate is made of. */
@Composable
private fun ForecastBar(r: Report, forecast: Forecast) {
    val s = LocalStrings.current
    val budget = r.budget
    val money = r.money
    var open by rememberSaveable { mutableStateOf(false) }
    val gap = budget?.takeIf { !forecast.early }?.let { forecast.total - it.limit }
    val total = "≈" + moneyText(forecast.total, r.data.currency)
    val figure = if (gap == null) Figures(r.data.currency, s, approx = true).beside(forecast.total) else money.beside(abs(gap))
    val room = rememberBarRoom()
    val title = when {
        gap == null -> s.pick("Cuối tháng khoảng", "Month end, about")
        gap > 0 -> s.pick("Cuối tháng vượt hạn mức", "Month ends over limit")
        else -> s.pick("Cuối tháng còn dư", "Left at month end")
    }
    val state = Modifier.semantics { stateDescription = if (open) s.pick("Đang mở", "Expanded") else s.pick("Đang đóng", "Collapsed") }
    val caret = if (open) EfIcons.CaretUp else EfIcons.CaretDown
    Column {
        if (room.forTitle(title, figure)) EfBar(title, state, EfIcons.Target, selected = true, onClick = { open = !open }) {
            AlarmFigure(figure, selected = true, alarm = gap != null && gap > 0, icon = caret)
        } else Tile(title, state, EfIcons.Target, amount = figure, tail = caret, selected = true, wide = true, height = 56.dp) { open = !open }
        if (open) Column(Modifier.padding(top = 4.dp, bottom = 2.dp), Arrangement.spacedBy(2.dp)) {
            Part(s.pick("Đã chi", "Spent so far"), money.full(forecast.spent))
            if (forecast.bills > 0) Part(s.pick("Khoản định kỳ còn đến hạn", "Recurring bills still due"), money.full(forecast.bills))
            Part(s.pick("Chi thường ngày còn lại", "Everyday spending to come"), money.full(forecast.routine))
            Part(s.pick("Tuần nhẹ đến tuần nặng", "Quiet to busy week"), "${money.brief(forecast.low)} – ${money.full(forecast.high)}")
            if (gap != null) Part(s.pick("Cuối tháng khoảng", "Month end, about"), total)
            if (budget != null && gap != null && gap > 0 && !budget.over) Part(s.pick("Để về đích, mỗi ngày dưới", "To make it, a day under"), budget.text(budget.allowance))
            Quietly(
                s.pick("Theo tuần điển hình trong ${forecast.weeks} tuần gần nhất.", "Based on a typical week of the last ${forecast.weeks}."), Modifier.padding(start = 60.dp, top = 4.dp),
            )
        }
    }
}

@Composable
private fun Part(label: String, value: String) = Row(
    Modifier.fillMaxWidth().background(Ef.colors.text.copy(alpha = .05f)).heightIn(min = 32.dp).padding(start = 60.dp, end = 12.dp).semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f), color = Ef.colors.textMuted, style = EfType.ui)
    Text(value, style = EfType.ui.tabular(), maxLines = 1)
}

@Composable
internal fun Quietly(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = Ef.colors.textMuted, style = EfType.ui)

private fun parts(out: Long, into: Long, currency: String, s: AppStrings) = listOfNotNull(
    if (out == 0L) null else moneyText(out, currency).let { s.pick("chi $it", "$it out") },
    if (into == 0L) null else moneyText(into, currency).let { s.pick("thu $it", "$it in") },
).joinToString(" · ")

/** Says which money the total does not contain, before anyone relies on it. */
@Composable
private fun LeftOutBars(r: Report) {
    val s = LocalStrings.current
    r.data.leftOut.forEach { row ->
        val now = if (row.income == 0L && row.spent != 0L) moneyText(row.spent, row.currency) else parts(row.spent, row.income, row.currency, s)
        SentenceBar(
            if (now.isEmpty()) s.pick("Kỳ trước thiếu ${row.currency}: chưa có tỷ giá", "${row.currency} missing before: no rate yet")
            else s.pick("Chưa tính $now: thiếu tỷ giá", "Not counting $now: no rate"),
            s.pick("Nhập", "Enter"), EfIcons.Warning, onClick = { r.act.rate(row.currency) },
        )
    }
}

// ——— Where it goes ———

private fun LazyListScope.places(r: Report, s: AppStrings, single: Boolean) {
    if (r.data.categories.isEmpty()) return nothing(r, s, single)
    item("top") { TopCategory(r) }
    item("shares") { Shares(r) }
}

@Composable
private fun TopCategory(r: Report) {
    val s = LocalStrings.current
    val top = r.data.categories.first()
    val total = r.data.charts.expenses
    Box(Modifier.efBleed().fillMaxWidth().height(172.dp + 100.dp * (LocalDensity.current.fontScale - 1).coerceIn(0f, 1f)).efSlab(.58f, .37f, mirrored = true)) {
        Icon(efCategoryIcon(top.label), null, Modifier.offset(14.dp, 26.dp).size(134.dp), EfFill.ink)
        Box(Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 20.dp).fillMaxWidth(.37f), Alignment.TopEnd) {
            EfNumber("${(top.amount.toDouble() / total * 100).roundToInt()}%", s.categoryLabel(top.label).uppercase(), size = 84.dp)
        }
        Text(
            "${r.money.brief(top.amount)} ${s.pick("trong", "of")} ${r.money.full(total)}",
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 14.dp).fillMaxWidth(.52f), style = EfType.ui.tabular(), textAlign = TextAlign.End, maxLines = 2,
        )
    }
}

/** What the small changes beside each category are measured against. */
private fun versus(window: Window, s: AppStrings): String {
    val past = window.previous.start
    return when (window.range) {
        DashboardRange.WEEK -> s.pick("So với 7 ngày trước", "Against the week before")
        DashboardRange.MONTH -> s.pick("So ${if (window.current) "cùng kỳ" else "với"} tháng ${past.monthValue}", "Against ${monthName(past, s)}")
        DashboardRange.YEAR -> s.pick("So ${if (window.current) "cùng kỳ" else "với"} ${past.year}", "Against ${past.year}")
    }
}

private class Share(val title: String, val note: String, val amount: Long, val icon: ImageVector? = null, val lead: String? = null, val open: (() -> Unit)?)

/** The same money split three ways. The length of a line is the amount, so one colour is enough for any number of rows. */
@Composable
private fun Shares(r: Report) {
    val s = LocalStrings.current
    val data = r.data
    val money = r.money
    val total = data.charts.expenses
    var by by rememberSaveable { mutableIntStateOf(0) }
    val names = listOf(s.pick("Danh mục", "Category"), s.pick("Nơi chi", "Place"), s.pick("Cách trả", "Paid with"))
    Column {
        BoxWithConstraints(Modifier.padding(vertical = 12.dp)) {
            Fitted(names, maxWidth / names.size - 32.dp) { EfSegmented(names, by, { by = it }, s.pick("Chia theo", "Split by"), Modifier.fillMaxWidth()) }
        }
        if (data.net != total) Quietly(money.full(data.refunds).let { s.pick("Trước khi trừ $it hoàn tiền.", "Before $it in refunds.") }, Modifier.padding(bottom = 8.dp))
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), Arrangement.spacedBy(12.dp)) {
            Quietly(if (by == 1) s.pick("Nơi chi nhiều nhất", "Costliest places") else names[by])
            Text(when {
                by == 1 -> s.pick("Số lần × mỗi lần\u00a0· đã\u00a0chi", "Visits × each\u00a0· spent")
                by == 2 -> s.pick("Tỉ lệ\u00a0· đã\u00a0chi", "Share\u00a0· spent")
                data.previousNet == null -> s.pick("đã\u00a0chi", "spent")
                else -> versus(r.window, s) + s.pick("\u00a0· đã\u00a0chi", "\u00a0· spent")
            }, Modifier.weight(1f), color = Ef.colors.textMuted, style = EfType.ui, textAlign = TextAlign.End)
        }
        val rows = when (by) {
            0 -> data.categories.map { row ->
                val change = row.previous?.let { row.amount - it }
                val note = when {
                    change == null -> ""
                    row.previous == 0L -> s.pick("Mới", "New")
                    change == 0L -> "="
                    else -> (if (change > 0) "▲ " else "▼ ") + money.brief(abs(change))
                }
                Share(s.categoryLabel(row.label), note, row.amount, efCategoryIcon(row.label)) { r.openCategory(row.label) }
            }
            1 -> data.merchants.take(5).mapIndexed { i, place ->
                Share(place.name, "${place.count} × ${money.brief(place.amount / place.count)}", place.amount, lead = "${i + 1}") {
                    r.act.journal(JournalFilter(query = place.name, from = r.from, to = r.to))
                }
            }
            else -> data.charts.payments.map { way ->
                val card = way.card
                val icon = PayMethod.of(way.key)?.let(::efMethodIcon) ?: if (card == null) EfIcons.Help else EfIcons.CreditCard
                Share(s.paymentLabel(way.key, way.label), shareText(way.amount, total, s), way.amount, icon, open = card?.let { { r.act.openCard(it.id) } })
            }
        }
        val marked = if (by == 0) driver(data)?.label.let { moved -> data.categories.indexOfFirst { it.label == moved } }.coerceAtLeast(0) else 0
        val room = rememberBarRoom()
        val beside = rows.all { it.note.isEmpty() || room.forNote(it.title, it.note, money.full(it.amount)) }
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            if (rows.isEmpty()) EfEmptyLine(s.pick("Chưa có khoản nào ghi tên nơi chi", "No entry names a place yet"))
            rows.forEachIndexed { i, row -> ShareBar(r, row, rows.first().amount, i == marked, beside) }
        }
    }
}

@Composable
private fun ShareBar(r: Report, row: Share, most: Long, marked: Boolean, beside: Boolean) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val sum = r.money.full(row.amount)
    val part = row.amount.toFloat() / most
    EfBar(
        row.title, Modifier.semantics { stateDescription = shareText(row.amount, r.data.charts.expenses, s) }.then(if (marked) Modifier else Modifier.barLength(part, colors.borderControl)),
        row.icon, row.lead, row.note.takeIf { beside && it.isNotEmpty() }, sum.takeIf { beside }, selected = marked, progress = part.takeIf { marked }, onClick = row.open,
        control = if (beside) null else ({
            Stacked(sum, if (marked) colors.selectedText else colors.text) {
                if (row.note.isNotEmpty()) Text(
                    row.note, color = if (marked) colors.selectedText else colors.textMuted, style = (if (marked) EfType.uiStrong else EfType.ui).tabular(), maxLines = 1,
                )
            }
        }),
    )
}

/**
 * The end of a bar whose name leaves no room for [amount] and what it is compared with in one line: the latter moves above it.
 * All bars of a list do so together, or their amounts would not stand in one column.
 */
@Composable
private fun Stacked(amount: String, ink: Color, compared: @Composable () -> Unit) =
    Column(Modifier.padding(top = 4.dp, end = 4.dp, bottom = 6.dp), horizontalAlignment = Alignment.End) {
        compared()
        Text(amount, color = ink, style = EfType.barStrong.tabular(), maxLines = 1)
    }

// ——— Rhythm ———

private fun LazyListScope.rhythm(r: Report, s: AppStrings, single: Boolean, explain: (Why) -> Unit) {
    if (r.data.empty) return nothing(r, s, single)
    if (r.window.range == DashboardRange.MONTH) item("calendar") { MonthDays(r) }
    if (r.data.weekdays.values.any { it > 0 }) item("weekdays") { Weekdays(r) { explain(Why.WEEKDAYS) } }
    item("numbers") { Numbers(r) { explain(Why.NUMBERS) } }
}

@Composable
private fun MonthDays(r: Report) {
    val s = LocalStrings.current
    var picked by rememberSaveable(r.from) { mutableStateOf<String?>(null) }
    val days = r.data.charts.timeline
    val point = days.firstOrNull { it.period.start.toString() == picked } ?: days.maxBy { it.amount }
    val day = point.period.start
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        SpendingCalendar(days, r.window.today, day, r.money) { picked = it.toString() }
        SentenceBar(
            weekdayName(day.dayOfWeek, s), r.money.full(point.amount), lead = "${day.dayOfMonth}", selected = true, more = s.txCount(point.count),
            onClick = { r.act.openDay(day.toString()) },
        )
    }
}

@Composable
private fun Weekdays(r: Report, explain: () -> Unit) {
    val s = LocalStrings.current
    val rows = r.data.weekdays.entries.sortedBy { it.key }
    var picked by rememberSaveable(r.from, r.window.range) { mutableIntStateOf(-1) }
    val index = picked.takeIf { it in rows.indices } ?: rows.indices.maxBy { rows[it].value }
    val weeks = (r.days / 7).coerceIn(4, 8)
    val narrow = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 330
    Column {
        EfSection(s.pick("Thứ nào tốn nhất?", "Costliest weekday?"), action = if (narrow) s.pick("$weeks tuần", "$weeks weeks") else s.pick("Trung bình $weeks tuần", "Average of $weeks weeks"), onAction = explain)
        AmountColumns(rows.map { (day, average) ->
            AmountColumn(s.shortWeekday(day), average, r.money.whole(average), "${weekdayName(day, s)}: ${r.money.full(average)}")
        }, index, 108.dp, Modifier.padding(top = 4.dp)) { picked = it }
    }
}

@Composable
private fun Numbers(r: Report, explain: () -> Unit) {
    val s = LocalStrings.current
    val money = r.money
    val stats = r.data.stats
    Column {
        EfSection(s.pick("Con số", "In numbers"), action = s.pick("Giải thích", "Explain"), onAction = explain)
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            Stats(s.pick("Trung bình mỗi ngày", "Average per day") to money.full(stats.perDay), s.pick("Một khoản điển hình", "A typical entry") to money.full(stats.medianTicket))
            Stats(s.pick("Số khoản chi", "Expenses") to "${stats.count}", s.pick("Ngày không chi", "Days without spending") to "${stats.noSpendDays}")
            stats.largest?.let {
                SentenceBar(
                    s.pick("Lớn nhất: ${it.entry.merchant}", "Largest: ${it.entry.merchant}"), money.full(it.amount), efCategoryIcon(it.entry.category),
                    note = LocalDate.parse(it.entry.date).format(dayMonth),
                )
            }
        }
    }
}

@Composable
private fun Stats(vararg pairs: Pair<String, String>) = Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(EfSpace.bars)) {
    val colors = Ef.colors
    pairs.forEach { (name, value) ->
        Column(
            Modifier.weight(1f).fillMaxHeight().background(colors.bar).efRim(colors.barRim).clearAndSetSemantics { contentDescription = "$name: $value" }
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 9.dp),
            Arrangement.SpaceBetween,
        ) {
            Text(name, color = colors.textMuted, style = EfType.ui, maxLines = 2)
            EfFixedText(value, colors.text, 24.dp, 28.dp, Modifier.padding(top = 2.dp))
        }
    }
}

// ——— In and out ———

private fun LazyListScope.flow(r: Report, s: AppStrings) {
    val data = r.data
    val earning = data.income > 0 || (data.previousIncome ?: 0) > 0
    if (earning) item("plate") {
        Column {
            Row(Modifier.fillMaxWidth().heightIn(min = 42.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                val ink = Ef.colors.successText
                Measure(ink, Modifier.weight(1f), start = true)
                Text(s.kindTitle(Kind.INCOME), color = ink, style = EfType.ui)
                Text(r.money.full(data.income, "+"), color = ink, style = INCOME, maxLines = 1)
                Measure(ink, Modifier.weight(1f), start = false)
            }
            FlowPlate(r)
        }
    } else item("no-income") {
        EfEmpty(
            s.pick("Chưa có tiền vào trong kỳ này", "No money in during this period"), Modifier.padding(top = 16.dp),
            if (data.empty) null else r.money.full(data.net).let { s.pick("Tiền ra: $it", "Money out: $it") }, EfIcons.Coins,
        )
    }
    if (earning || data.refunds > 0 || data.topups.isNotEmpty()) item("rows") { FlowRows(r, earning) }
    if (data.recurring.isNotEmpty() && r.window.current) item("recurring") { Bills(r) }
}

private val INCOME = efStyle(18, 24, FontWeight.Bold).tabular()

/** Half of a dimension line: a tick at the outer end, a hairline towards the words. */
@Composable
private fun Measure(color: Color, modifier: Modifier, start: Boolean) = Spacer(modifier.height(9.dp).drawBehind {
    val dp = 1.dp.toPx()
    drawRect(color, Offset(0f, size.height / 2 - dp / 2), Size(size.width, dp))
    drawRect(color, Offset(if (start) 0f else size.width - 2 * dp, 0f), Size(2 * dp, size.height))
})

/** The full width is the money that came in, the yellow part what was spent of it. Words stay on whichever side holds them. */
@Composable
private fun FlowPlate(r: Report) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val s = LocalStrings.current
    val data = r.data
    val colors = Ef.colors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val short = data.left < 0
    val share = if (data.income <= 0) (if (data.net > 0) 1f else 0f) else (data.net.toFloat() / data.income).coerceIn(0f, 1f)
    val lines = listOfNotNull(
        s.pick("Tiền ra", "Money out"), r.money.full(abs(data.net), if (data.net < 0) "+" else ""),
        if (short || data.net <= 0) null else shareText(data.net, data.income, s).let { s.pick("$it tiền vào", "$it of money in") },
    )
    fun style(line: Int) = if (line == 1) EfType.figure.tabular() else EfType.ui
    val words = lines.mapIndexed { i, line -> measurer.measure(line, style(i), softWrap = false).size }
    val wide = with(density) { words.maxOf { it.width }.toDp() } + 1.dp
    val tall = with(density) { words.sumOf { it.height }.toDp() }
    val width = maxWidth
    val height = maxOf(194.dp, tall + 118.dp)
    fun edge(y: Dp): Dp = when (share) { 0f -> 0.dp; 1f -> width; else -> width * (share + .09f - .18f * (y / height)) }.coerceIn(0.dp, width)
    val onSlab = edge(12.dp + tall) - 20.dp
    val beside = width - 28.dp - edge(12.dp)
    val yellow = onSlab >= wide || onSlab >= beside
    // What is left stands on the part that is left. Where that is too narrow it cuts a corner out of the yellow; the upper edge still shows the share.
    val numberTop = height - 98.dp
    val free = width - 30.dp - edge(height - 88.dp)
    val corner = share < 1f && free < 120.dp
    var number by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxWidth().height(height).drawWithCache {
        val from = edge(numberTop).toPx()
        val cut = size.width - 32.dp.toPx() - number
        val slab = Path().apply {
            moveTo(0f, 0f); lineTo(edge(0.dp).toPx(), 0f)
            if (corner && cut < from) { lineTo(from, numberTop.toPx()); lineTo(cut, numberTop.toPx()); lineTo(cut - .18f * size.width / size.height * 98.dp.toPx(), size.height) }
            else lineTo(edge(height).toPx(), size.height)
            lineTo(0f, size.height); close()
        }
        val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f))
        onDrawBehind {
            drawRect(colors.bar)
            drawRim(colors.barRim, 0f)
            if (share > 0) drawSlab(slab, hatch)
        }
    }) {
        val room = if (yellow) onSlab else beside
        CompositionLocalProvider(LocalDensity provides if (room < wide) Density(density.density, density.fontScale * (room / wide)) else density) {
            Column(Modifier.offset(if (yellow) 14.dp else edge(12.dp) + 14.dp, 12.dp).semantics(mergeDescendants = true) {}) {
                lines.forEachIndexed { i, line -> Text(line, color = if (yellow) EfFill.ink else colors.text, style = style(i), maxLines = 1, softWrap = false) }
            }
        }
        EfNumber(
            r.money.full(abs(data.left)), if (short) s.pick("CHI NHIỀU HƠN THU", "SPENT BEYOND INCOME") else s.pick("CÒN LẠI", "LEFT OVER"),
            Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp).widthIn(max = if (share == 1f) width - 40.dp else if (corner) width * .6f else free)
                .onSizeChanged { number = it.width },
            size = 58.dp, tone = if (share < 1f) EfNumberTone.Plain else EfNumberTone.OnSlab,
            chip = if (short) EfFill.dangerDeep else Color.Unspecified, onChip = if (short) EfFill.white else Color.Unspecified,
        )
    }
}

/** Names both sides of the comparison below. */
private fun sides(window: Window, s: AppStrings): String {
    val past = window.previous.start
    return when (window.range) {
        DashboardRange.WEEK -> if (window.current) s.pick("7 ngày trước và nay", "The week before and now") else s.pick("7 ngày trước đó và kỳ này", "The week before and this one")
        DashboardRange.MONTH -> if (window.current) s.pick("Cùng kỳ tháng ${past.monthValue} và nay", "Same days of ${monthName(past, s, short = true)} and now")
        else s.pick("Tháng ${past.monthValue} và tháng ${window.start.monthValue}", "${monthName(past, s)} and ${monthName(window.start, s)}")
        DashboardRange.YEAR -> if (window.current) s.pick("Cùng kỳ ${past.year} và nay", "Same days of ${past.year} and now")
        else s.pick("${past.year} và ${window.start.year}", "${past.year} and ${window.start.year}")
    }
}

@Composable
private fun FlowRows(r: Report, earning: Boolean) = Column {
    val s = LocalStrings.current
    val data = r.data
    val money = r.money
    if (!earning) Spacer(Modifier.height(16.dp))
    else EfSection(if (data.previousIncome == null && data.previousNet == null) s.pick("Vào bao nhiêu, ra bao nhiêu?", "How much in, how much out?") else sides(r.window, s))
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        if (earning) {
            val rows = listOf(
                Triple(s.kindTitle(Kind.INCOME), data.previousIncome, data.income), Triple(s.pick("Tiền ra", "Money out"), data.previousNet, data.net),
                Triple(s.pick("Còn lại", "Left over"), data.previousLeft, data.left),
            )
            val room = rememberBarRoom()
            val beside = rows.all { (title, before, now) -> before == null || room.forNote(title, money.brief(before) + " »", money.full(now)) }
            rows.forEachIndexed { i, (title, before, now) ->
                Compared(
                    listOf(EfIcons.ArrowDown, EfIcons.ArrowUp, EfIcons.Wallet)[i], title, before?.let(money::brief), money.full(now), beside,
                    if (i == 0) Ef.colors.successText else Ef.colors.text, if (i == 0) ({ r.act.journal(JournalFilter(flow = Kind.INCOME.name, from = r.from, to = r.to)) }) else null,
                )
            }
        }
        if (data.refunds > 0) SentenceBar(s.pick("Hoàn tiền, đã trừ ở tiền ra", "Refunds, deducted"), money.full(data.refunds), EfIcons.Undo)
        if (data.topups.isNotEmpty()) SentenceBar(s.pick("Nạp thẻ, không tính thu chi", "Top-ups, not counted"), amountsText(data.topups), EfIcons.CreditCard)
    }
}

/** "[before] » [now]": both sides of a comparison on one line, or one above the other unless there is room [beside] the title. */
@Composable
private fun Compared(icon: ImageVector, title: String, before: String?, now: String, beside: Boolean, ink: Color, onClick: (() -> Unit)?) {
    val quiet = Ef.colors.textMuted
    val then: @Composable () -> Unit = {
        if (before != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(before, color = quiet, style = EfType.ui.tabular(), maxLines = 1)
            Icon(EfIcons.ChevronDouble, null, Modifier.size(12.dp), quiet)
        }
    }
    EfBar(title, icon = icon, onClick = onClick) {
        if (!beside) Stacked(now, ink, then)
        else Row(Modifier.padding(end = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            then()
            Text(now, Modifier.widthIn(min = 82.dp), color = ink, style = EfType.barStrong.tabular(), textAlign = TextAlign.End, maxLines = 1)
        }
    }
}

@Composable
private fun Bills(r: Report) = Column {
    val s = LocalStrings.current
    val money = r.money
    val today = r.window.today
    val bills = r.data.recurring.sortedBy(Recurring::next)
    val room = rememberBarRoom()
    val monthly = money.full(bills.sumOf(Recurring::monthly))
    val yearly = money.full(bills.sumOf(Recurring::yearly))
    EfSection(s.pick("Khoản định kỳ", "Recurring bills"), count = s.pick("$monthly mỗi tháng", "$monthly a month"))
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        bills.forEachIndexed { i, bill ->
            val note = when {
                bill.next in today..today.plusDays(7) -> s.pick("Sắp đến hạn", "Due soon")
                bill.cadence == Cadence.WEEKLY -> s.pick("Hằng tuần", "Weekly")
                else -> s.pick("Hằng tháng", "Monthly")
            }
            val sum = money.full(bill.amount)
            EfBar(
                bill.name, lead = bill.next.format(dayMonth), note = note.takeIf { room.forNote(bill.name, it, sum) }, amount = sum, selected = i == 0,
                onClick = { r.act.journal(JournalFilter(query = bill.name)) },
            )
        }
    }
    Quietly(
        s.pick("Tự nhận ra từ các khoản lặp lại đều. Tổng $monthly mỗi tháng, $yearly mỗi năm.", "Found from steady repeats. $monthly a month, $yearly a year in total."),
        Modifier.padding(top = 10.dp),
    )
}

// ——— Sheets ———

/** Which money the page counts: currency, own share or whole bills, and the rates behind the sum. */
@Composable
private fun CountingSheet(
    view: Overview, foreign: List<String>, chosen: String, choose: (String) -> Unit, own: Boolean?, setOwn: (Boolean) -> Unit, data: Analysis?, close: () -> Unit, rate: (String) -> Unit,
) = EfSheet(LocalStrings.current.pick("Cách tính", "What is counted"), close) {
    val s = LocalStrings.current
    if (foreign.isNotEmpty()) {
        val title = s.pick("Loại tiền", "Currency")
        val options = view.currencies + ALL
        val names = view.currencies + (s.pick("Tất cả", "All") + " ≈\u00a0${unitOf(view.currency)}")
        EfSection(title, above = 0.dp)
        if (options.size <= 4) EfSegmented(names, options.indexOf(chosen), { choose(options[it]) }, title, Modifier.fillMaxWidth(), EfSize.Large)
        else EfSelect(s.pick("Tính bằng", "Count in"), options.zip(names) { code, name -> EfOption(code, name) }, chosen, choose)
    }
    if (own != null) {
        val title = s.pick("Hóa đơn đã chia", "Split bills")
        EfSection(title, above = if (foreign.isEmpty()) 0.dp else 22.dp)
        EfSegmented(listOf(s.myShare, s.totalBill), if (own) 0 else 1, { setOwn(it == 0) }, title, Modifier.fillMaxWidth(), EfSize.Large)
    }
    if (foreign.isNotEmpty()) {
        EfSection(s.pick("Tỷ giá đang dùng", "Rates in use"))
        val roomy = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale >= 380
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            foreign.forEach { code ->
                val quote = view.exchange.quote(code, view.currency)
                val spent = data?.leftOut?.firstOrNull { it.currency == code }?.spent ?: 0
                val note = if (quote != null) displayDate(quote.date).take(5).let { s.pick("nhập $it", "entered $it") } else parts(spent, 0, code, s)
                EfBar(
                    quote?.text ?: s.pick("Chưa có tỷ giá", "No rate yet"), lead = unitOf(code), note = note.takeIf { roomy && it.isNotEmpty() },
                    amount = if (quote == null) s.pick("Nhập", "Enter") else s.pick("Sửa", "Edit"), onClick = { rate(code) },
                )
                if (quote != null && (!roomy || quote.via.isNotEmpty())) Quietly(rateAge(quote, s).replaceFirstChar(Char::uppercase))
            }
        }
        data?.leftOut?.forEach {
            val now = parts(it.spent, it.income, it.currency, s)
            val before = parts(it.spentBefore, it.incomeBefore, it.currency, s)
            val label = data.window.previousLabel(s)
            Quietly(listOfNotNull(
                s.pick("Chưa tính ${it.currency} vì chưa có tỷ giá.", "${it.currency} is not counted, it has no rate yet."),
                if (now.isEmpty()) null else s.pick("Kỳ này: ", "This period: ") + now + ".",
                if (before.isEmpty()) null else label.replaceFirstChar(Char::uppercase) + ": " + before + ".",
            ).joinToString(" "), Modifier.padding(top = 8.dp))
        }
        Quietly(s.pick("Số có dấu ≈ là số quy đổi theo tỷ giá bạn nhập. Loại tiền chưa có tỷ giá không nằm trong tổng.",
            "Figures marked ≈ are converted at the rates you entered. A currency without a rate is not part of the total."), Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun WhySheet(why: Why, close: () -> Unit) {
    val s = LocalStrings.current
    val (title, text) = when (why) {
        Why.YOUNG -> s.pick("Vì sao còn thiếu", "Why some is missing") to listOf(
            s.pick("Dự báo cuối tháng cần hai tuần trọn để biết một tuần điển hình của bạn tốn bao nhiêu.", "The month-end forecast needs two full weeks to know what a typical week of yours costs."),
            s.pick("Thứ nào tốn nhất cần bốn tuần, để một tuần lạ không quyết định thay cả tháng.", "The costliest weekday needs four weeks, so that one odd week cannot decide it."),
            s.pick("So với cùng kỳ cần sổ có từ đầu tháng trước. Thiếu nửa tháng thì tháng nào cũng trông như chi tăng.",
                "A comparison needs the ledger from the start of the month before. With half of it missing, every month would look like growth."),
            s.pick("Khoản định kỳ được nhận ra sau ba lần trả cách đều nhau, giá gần như nhau.", "A recurring bill is recognized after three evenly spaced payments of about the same price."),
        )
        Why.WEEKDAYS -> s.pick("Thứ nào tốn nhất", "Costliest weekday") to listOf(
            s.pick("Trung bình các tuần gần đây, không tính khoản định kỳ và khoản lớn khác thường.", "Average of recent weeks, without recurring bills and unusually large entries."),
        )
        Why.NUMBERS -> s.pick("Con số", "In numbers") to listOf(
            s.pick("Một khoản điển hình: một nửa số khoản nhỏ hơn mức này.", "A typical entry: half of the entries are smaller."),
            s.pick("Trung bình mỗi ngày tính cả những ngày không chi.", "The average per day includes days without spending."),
        )
    }
    EfSheet(title, close) { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { text.forEach { Text(it, style = EfType.body) } } }
}
