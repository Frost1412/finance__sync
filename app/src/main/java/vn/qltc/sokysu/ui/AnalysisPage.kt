package vn.qltc.sokysu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Place
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.Analysis
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Cadence
import vn.qltc.sokysu.data.CategoryTrend
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Forecast
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LeftOut
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Recurring
import vn.qltc.sokysu.data.SpendingPoint
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.Window
import vn.qltc.sokysu.data.analyze
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.changePercent
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.insights
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.payerKey
import vn.qltc.sokysu.data.perDay
import vn.qltc.sokysu.data.previousLabel
import vn.qltc.sokysu.data.weekdayName
import vn.qltc.sokysu.data.windowOf
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.turning

/** Stands in for a currency code when every currency is counted together. */
private const val ALL = "*"
private val dayMonth = DateTimeFormatter.ofPattern("dd/MM")

class AnalysisActions(
    val add: () -> Unit, val openDay: (String) -> Unit, val openCard: (String) -> Unit,
    val insight: (Insight) -> Unit, val journal: (JournalFilter) -> Unit, val rate: (String) -> Unit,
)

private enum class Why { YOUNG, WEEKDAYS, NUMBERS }

/** How long the ledger must be before a month end or a weekday can be told from chance; see `forecast` and `weekdays`. */
private const val FORECAST_DAYS = 15
private const val WEEKDAY_DAYS = 28

/** The figures on screen name their own currency and period: the controls may already be one tap ahead. [since] is the first day counted. */
private class Report(val data: Analysis, val since: LocalDate?, val payer: String, val without: List<String>, val exchange: Exchange?) {
    val days = since?.let { (ChronoUnit.DAYS.between(it, data.window.through) + 1).toInt() } ?: 0
    /** Too young to say how this month compares; the page then tells what comes when. */
    val young get() = data.window.range == DashboardRange.MONTH && data.window.current && data.previousNet == null && !data.empty
}

private fun report(state: Snapshot, window: Window, currency: String, own: Boolean, exchange: Exchange?, payer: String, without: List<String>): Report {
    val entries = narrow(state.activeEntries, state.cards, payer, without)
    val today = window.today.toString()
    val priced = HashMap<String, Boolean>()
    fun counted(entry: Entry) = entry.date <= today && (entry.effectiveKind == Kind.EXPENSE || entry.effectiveKind == Kind.REFUND) &&
        priced.getOrPut(entry.currency) { entry.currency == currency || exchange?.quote(entry.currency, currency) != null }
    return Report(
        analyze(entries, state.cards, window, currency, own, exchange),
        entries.filter(::counted).minOfOrNull(Entry::date)?.let(LocalDate::parse), payer, without, exchange,
    )
}

@Composable
fun AnalysisScreen(state: Snapshot, view: Overview, today: LocalDate, own: Boolean, setOwn: (Boolean) -> Unit, guide: GuideStore, act: AnalysisActions) = Column(Modifier.fillMaxSize()) {
    val s = LocalStrings.current
    val title = s.pick("Phân tích", "Analysis")
    if (view.currencies.isEmpty()) {
        PageHead(title)
        PageList {
            item("empty") {
                LedgerPanel {
                    Headline(s.pick("Chưa có gì để phân tích", "Nothing to analyze yet"), size = 22)
                    Quiet(s.pick("Vài khoản chi đầu tiên là đủ để thấy tiền đi đâu.", "A few entries are enough to see where money goes."))
                    BigAction(s.pick("Ghi khoản đầu tiên", "Log the first one"), onClick = act.add)
                }
            }
        }
        return@Column
    }
    var range by rememberSaveable { mutableStateOf(DashboardRange.MONTH) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    /** One card or way to pay, and categories to leave out. Both reach every figure on the page. */
    var payer by rememberSaveable { mutableStateOf("") }
    var without by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var filtering by rememberSaveable { mutableStateOf(false) }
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
    val shown by produceState<Report?>(null, state.index, window, currency, own, exchange, payer, without) {
        value = withContext(Dispatchers.Default) { report(state, window, currency, own, exchange, payer, without) }
    }
    PageHead(title) {
        IconAction("filter", if (payer.isNotEmpty() || without.isNotEmpty()) s.pick("Lọc, đang lọc", "Filter, on") else s.pick("Lọc", "Filter"), mark = payer.isNotEmpty() || without.isNotEmpty()) { filtering = true }
        if (foreign.isNotEmpty() || shared) IconAction("sliders", s.pick("Cách tính: loại tiền, phần chia, tỷ giá", "What is counted: currency, split bills, rates")) { counting = true }
    }
    Column(Modifier.padding(horizontal = PAGE_SIDE).padding(top = 8.dp)) {
        Segments(DashboardRange.entries.map { it to s.rangeLabel(it) }, range) { range = it; offset = 0 }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconAction("back", s.pick("Kỳ trước", "Previous period")) { offset-- }
            Text(windowTitle(window, s), Modifier.weight(1f), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (offset < 0) IconAction("arrow", s.pick("Kỳ sau", "Next period")) { offset++ } else Spacer(Modifier.size(48.dp))
        }
        Folio(listOf(s.pick("Tổng quan", "Overview"), s.pick("Tiền đi đâu", "Where to"), s.pick("Nhịp chi", "Rhythm"), s.pick("Vào và ra", "In and out")), tab) { tab = it }
    }
    val report = shown ?: return@Column
    val data = report.data
    // A limit only belongs next to figures that count the same money: this month, own share, the same currencies.
    val budget = view.budget?.takeIf {
        report.payer.isEmpty() && report.without.isEmpty() && own && data.window.range == DashboardRange.MONTH && data.window.current && it.goal.currency == data.currency && it.spent == data.net
    }
    val turn = rememberTurn(tab)
    CompositionLocalProvider(LocalApprox provides data.converted) {
        key(tab, data.window.range) {
            PageList(Modifier.turning(turn)) {
                if (foreign.isNotEmpty() || !own) item("counting") { CountingStrip(data, report.exchange, foreign, own) { counting = true } }
                if (!state.demo) item("hint") {
                    OneTimeHint(guide, Hint.ANALYSIS, s.pick("Chạm một danh mục hay nơi chi để xem các khoản phía sau.", "Tap a category or place to see the entries behind it."))
                }
                if (report.payer.isNotEmpty() || report.without.isNotEmpty()) item("filters") {
                    Bar(listOfNotNull(
                        report.payer.takeIf(String::isNotEmpty)?.let { s.pick("Chỉ tính ", "Only ") + payerName(it, state.cards, s) },
                        report.without.takeIf { it.isNotEmpty() }?.let { names -> s.pick("Không tính ", "Without ") + names.joinToString { s.categoryLabel(it) } },
                    ).joinToString(" · "), icon = "filter", tail = "arrow") { filtering = true }
                }
                if (data.empty && tab < 3) {
                    item("nothing") {
                        LedgerPanel { Quiet(if (report.exchange == null) s.noCurrencyActivity(data.currency) else s.pick("Chưa có khoản chi nào tính được trong kỳ này.", "No spending could be counted in this period.")) }
                    }
                    if (data.leftOut.isNotEmpty()) item("left-out") { LeftOutPanel(data, act.rate) }
                    return@PageList
                }
                when (tab) {
                    0 -> overview(report, budget, foreign, s, act, { tab = 2 }, { why = it }) { range = DashboardRange.MONTH; offset = it }
                    1 -> places(report, s, act)
                    2 -> rhythm(report, today, act) { why = it }
                    else -> flow(report, s, act)
                }
            }
        }
    }
    if (filtering) FilterSheet(state, payer, { payer = it }, without, { without = it }) { filtering = false }
    if (counting) CountingSheet(view, foreign, if (all) ALL else currency, { wanted = it }, own.takeIf { shared || !own }, setOwn, data, { counting = false }) { counting = false; act.rate(it) }
    why?.let { WhySheet(it) { why = null } }
}

private fun LazyListScope.overview(
    r: Report, budget: BudgetStatus?, foreign: List<String>, s: AppStrings, act: AnalysisActions, weekdays: () -> Unit, explain: (Why) -> Unit, openMonth: (Int) -> Unit,
) {
    val data = r.data
    if (data.leftOut.isNotEmpty()) item("left-out") { LeftOutPanel(data, act.rate) }
    item("total") { TotalPanel(data, budget, r.exchange, foreign, act.openDay, openMonth) }
    if (r.young) item("track") { FirstDays(r) { explain(Why.YOUNG) } }
    data.forecast?.let { item("forecast") { ForecastPanel(it, budget, data.currency) } }
    val notes = insights(data, budget, s)
    if (notes.isNotEmpty()) item("insights") {
        Panel(s.pick("Có gì đáng chú ý?", "What stands out?")) {
            notes.forEach { note ->
                InsightRow(note) {
                    if (note.category == null) act.insight(note)
                    else act.journal(JournalFilter(payer = r.payer, category = note.category, flow = Kind.EXPENSE.name, from = data.window.start.toString(), to = data.window.through.toString()))
                }
            }
            if (data.weekdays.values.any { it > 0 }) Link(s.pick("Nhịp chi theo thứ ›", "Spending by weekday ›"), weekdays)
        }
    }
}

/** The same money split three ways. */
private fun LazyListScope.places(r: Report, s: AppStrings, act: AnalysisActions) = item("shares") {
    val data = r.data
    val unit = data.currency
    val from = data.window.start.toString()
    val to = data.window.through.toString()
    var by by rememberSaveable { mutableIntStateOf(0) }
    val turn = rememberTurn(by)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        data.categories.firstOrNull()?.let { TopCategory(it, data) }
        Segments(listOf(0 to s.pick("Danh mục", "Category"), 1 to s.pick("Nơi chi", "Place"), 2 to s.pick("Cách trả", "Paid with")), by) { by = it }
        Column(Modifier.turning(turn), Arrangement.spacedBy(10.dp)) {
            if (data.net != data.charts.expenses) Quiet(amountText(data.refunds, unit).let { s.pick("Trước khi trừ $it hoàn tiền.", "Before $it in refunds.") })
            when (by) {
                0 -> Panel(s.pick("Tiền đi đâu?", "Where does it go?")) {
                    if (data.previousNet != null) Quiet(s.pick("Mũi tên so với ${data.window.previousLabel(s)}.", "Arrows compare with ${data.window.previousLabel(s)}."))
                    data.categories.forEach { row ->
                        CategoryBar(row, data.categories.first().amount, data.charts.expenses, unit) {
                            act.journal(JournalFilter(payer = r.payer, category = row.label, flow = Kind.EXPENSE.name, from = from, to = to))
                        }
                    }
                }
                1 -> Panel(s.pick("Chi nhiều nhất ở đâu?", "Which places cost the most?")) {
                    if (data.merchants.isEmpty()) Quiet(s.pick("Chưa có khoản nào ghi tên nơi chi.", "No entry names a place yet."))
                    data.merchants.take(5).forEach { place ->
                        DataRow(place.name, "${place.count} × ${amountText(place.amount / place.count, unit)}", amountText(place.amount, unit)) {
                            act.journal(JournalFilter(payer = r.payer, query = place.name, from = from, to = to))
                        }
                    }
                }
                else -> if (data.charts.payments.isNotEmpty()) PaymentCard(data.charts.payments, data.charts.expenses, unit, act.openCard)
            }
        }
    }
}

@Composable
private fun TopCategory(top: CategoryTrend, data: Analysis) = LedgerPanel(accent = AntiqueBright) {
    val s = LocalStrings.current
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        DiamondIconCrest(categoryIcon(top.label), AntiqueBright, Modifier.size(76.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Caption(s.categoryLabel(top.label).uppercase(), Antique)
            Figure(shareText(top.amount, data.charts.expenses, s), size = 40)
            Quiet(s.pick("${amountText(top.amount, data.currency)} trong ${amountText(data.charts.expenses, data.currency)}", "${amountText(top.amount, data.currency)} of ${amountText(data.charts.expenses, data.currency)}"))
        }
    }
}

private fun LazyListScope.rhythm(r: Report, today: LocalDate, act: AnalysisActions, explain: (Why) -> Unit) {
    if (r.data.window.range == DashboardRange.MONTH) item("calendar") { CalendarPanel(r.data, today, act.openDay) }
    if (r.data.weekdays.values.any { it > 0 }) item("weekdays") { WeekdayPanel(r) { explain(Why.WEEKDAYS) } }
    item("stats") { StatsPanel(r.data) { explain(Why.NUMBERS) } }
}

private fun LazyListScope.flow(r: Report, s: AppStrings, act: AnalysisActions) {
    val data = r.data
    if (data.income > 0 || (data.previousIncome ?: 0) > 0) item("flow") {
        FlowPanel(data) { act.journal(JournalFilter(payer = r.payer, flow = Kind.INCOME.name, from = data.window.start.toString(), to = data.window.through.toString())) }
    } else item("no-income") {
        LedgerPanel {
            Headline(s.pick("Chưa có tiền vào trong kỳ này", "No money in during this period"), size = 21)
            if (!data.empty) Quiet(amountText(data.net, data.currency).let { s.pick("Tiền ra: $it", "Money out: $it") })
            if (data.topups.isNotEmpty()) Quiet(topupNote(data.topups, s))
        }
    }
    if (data.recurring.isNotEmpty() && data.window.current) item("recurring") {
        RecurringPanel(data.recurring, data.currency) { act.journal(JournalFilter(payer = r.payer, query = it.name)) }
    }
}

/** Says what the figures count whenever that is not simply everything there is. */
@Composable
private fun CountingStrip(data: Analysis, exchange: Exchange?, foreign: List<String>, own: Boolean, open: () -> Unit) {
    val s = LocalStrings.current
    val quotes = foreign.mapNotNull { exchange?.quote(it, data.currency) }
    val missing = data.leftOut.joinToString { it.currency }
    Bar(
        when {
            foreign.isEmpty() -> s.pick("Tính theo tổng hóa đơn", "Counting full bills")
            missing.isNotEmpty() -> s.pick("Gộp mọi loại tiền", "All currencies")
            exchange != null -> s.pick("Gộp mọi loại tiền, quy về ${data.currency}", "All currencies, in ${data.currency}")
            else -> s.pick("Chỉ tính ${data.currency}", "${data.currency} only")
        }, icon = if (foreign.isEmpty()) "split" else "transfer", tint = if (missing.isEmpty()) Antique else Rose, tail = "arrow",
        note = when {
            missing.isNotEmpty() -> s.pick("Thiếu tỷ giá $missing", "No rate for $missing")
            foreign.isEmpty() -> null
            !own -> s.totalBill
            exchange == null -> foreign.joinToString().let { s.pick("Không gồm $it", "Without $it") }
            else -> quotes.singleOrNull()?.text ?: s.pick("${quotes.size} tỷ giá", "${quotes.size} rates")
        }, onClick = open,
    )
}

/** What the page can tell already, and when the rest will come. */
@Composable
private fun FirstDays(r: Report, why: () -> Unit) = LedgerPanel(accent = Antique) {
    val s = LocalStrings.current
    val first = r.since ?: r.data.window.today
    // Three quiet days at the start of a month are forgiven, as in the comparison itself.
    val compared = YearMonth.from(first).plusMonths(if (first.dayOfMonth <= 4) 1 else 2).atDay(1).format(dayMonth)
    val ready = s.pick("Đã có", "Ready")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Headline(s.pick("Sổ mới được ${r.days} ngày", "${s.days(r.days)} on record"), Modifier.weight(1f), size = 21)
        Link(s.pick("Vì sao?", "Why?"), why)
    }
    @Composable fun step(name: String, state: String, reached: Boolean) = Row(
        Modifier.fillMaxWidth().heightIn(min = 34.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(11.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).background(if (reached) Jade else InkDeep, DiamondShape()).border(1.dp, if (reached) JadeBright else OutlineInk, DiamondShape()), Alignment.Center) {
            if (reached) Sigil("check", InkDeep, Modifier.size(9.dp))
        }
        Text(name, Modifier.weight(1f), color = if (reached) Paper else Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(state, color = if (reached) JadeBright else Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    step(s.pick("Tổng, danh mục, lịch chi", "Total, categories, calendar"), ready, true)
    step(s.pick("Dự báo cuối tháng", "Month-end forecast"), if (r.days >= FORECAST_DAYS) ready else if (r.days == FORECAST_DAYS - 1) s.pick("Ngày mai", "Tomorrow") else s.pick("${r.days} / 14 ngày", "${r.days} / 14 days"), r.days >= FORECAST_DAYS)
    step(s.pick("Thứ nào tốn nhất", "Costliest weekday"), if (r.days >= WEEKDAY_DAYS) ready else s.pick("${r.days} / 28 ngày", "${r.days} / 28 days"), r.days >= WEEKDAY_DAYS)
    step(s.pick("So với cùng kỳ", "Against last month"), s.pick("Từ $compared", "From $compared"), false)
    step(s.pick("Khoản định kỳ", "Recurring bills"), if (r.data.recurring.isEmpty()) s.pick("Khi lặp đều 3 lần", "After 3 steady ones") else ready, r.data.recurring.isNotEmpty())
}

@Composable
private fun FilterSheet(state: Snapshot, payer: String, setPayer: (String) -> Unit, without: List<String>, setWithout: (List<String>) -> Unit, close: () -> Unit) {
    val s = LocalStrings.current
    val payers = remember(state.index) { state.activeEntries.map { payerKey(it, state.cards) }.distinct() }
    val categories = remember(state.index) { state.activeEntries.filter { it.effectiveKind == Kind.EXPENSE }.map { it.category }.distinct() }
    Leaflet(s.pick("Lọc", "Filter"), close, foot = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (payer.isNotEmpty() || without.isNotEmpty()) Link(s.pick("Bỏ lọc", "Clear"), { setPayer(""); setWithout(emptyList()) }, color = Rose)
            BigAction(s.pick("Xem phân tích", "Show analysis"), Modifier.weight(1f), onClick = close)
        }
    }) {
        Choice(s.pick("Trả bằng", "Paid with"), payer, listOf("" to s.pick("Mọi thẻ và cách trả", "Every card and method")) + payers.map { it to payerName(it, state.cards, s) }, setPayer)
        if (categories.isNotEmpty()) {
            Caption(s.pick("DANH MỤC ĐƯỢC TÍNH", "CATEGORIES COUNTED"), Antique)
            Pairs(categories) { name, cell ->
                val out = name in without
                Cell(s.categoryLabel(name), categoryIcon(name), !out, cell, Role.Checkbox) { setWithout(if (out) without - name else without + name) }
            }
            Quiet(s.pick("Chạm để bỏ danh mục khỏi phân tích.", "Tap to leave a category out."))
        }
    }
}

@Composable
private fun CountingSheet(
    view: Overview, foreign: List<String>, chosen: String, choose: (String) -> Unit, own: Boolean?, setOwn: (Boolean) -> Unit, data: Analysis, close: () -> Unit, rate: (String) -> Unit,
) = Leaflet(LocalStrings.current.pick("Cách tính", "What is counted"), close) {
    val s = LocalStrings.current
    if (foreign.isNotEmpty()) Choice(
        s.pick("Tính bằng", "Count in"), chosen, view.currencies.map { it to it } + (ALL to s.pick("Tất cả, quy về ", "All of them, in ") + view.currency), choose,
    )
    if (own != null) {
        Caption(s.pick("HÓA ĐƠN ĐÃ CHIA", "SPLIT BILLS"), Antique)
        Segments(listOf(true to s.myShare, false to s.totalBill), own, select = setOwn)
    }
    if (foreign.isEmpty()) return@Leaflet
    Caption(s.pick("TỶ GIÁ ĐANG DÙNG", "RATES IN USE"), Antique, Modifier.padding(top = 6.dp))
    foreign.forEach { RateRow(it, view.exchange, rate) }
    data.leftOut.forEach { Quiet(s.pick("Chưa tính ${it.currency} vì chưa có tỷ giá.", "${it.currency} is not counted, it has no rate yet.")) }
    Quiet(s.pick("Số có dấu ≈ là số quy đổi theo tỷ giá bạn nhập. Loại tiền chưa có tỷ giá không nằm trong tổng.",
        "Figures marked ≈ are converted at the rates you entered. A currency without a rate is not part of the total."))
}

@Composable
private fun WhySheet(why: Why, close: () -> Unit) {
    val s = LocalStrings.current
    when (why) {
        Why.YOUNG -> Explained(s.pick("Vì sao còn thiếu", "Why some is missing"), listOf(
            s.pick("Dự báo cuối tháng", "Month-end forecast") to s.pick("Cần hai tuần trọn để biết một tuần điển hình của bạn tốn bao nhiêu.", "Needs two full weeks to know what a typical week of yours costs."),
            s.pick("Thứ nào tốn nhất", "Costliest weekday") to s.pick("Cần bốn tuần, để một tuần lạ không quyết định thay cả tháng.", "Needs four weeks, so that one odd week cannot decide it."),
            s.pick("So với cùng kỳ", "Against last month") to s.pick("Cần sổ có từ đầu tháng trước. Thiếu nửa tháng thì tháng nào cũng trông như chi tăng.",
                "Needs the ledger from the start of the month before. With half of it missing, every month would look like growth."),
            s.pick("Khoản định kỳ", "Recurring bills") to s.pick("Được nhận ra sau ba lần trả cách đều nhau, giá gần như nhau.", "Recognized after three evenly spaced payments of about the same price."),
        ), close)
        Why.WEEKDAYS -> Explained(s.pick("Thứ nào tốn nhất", "Costliest weekday"), listOf(
            null to s.pick("Trung bình các tuần gần đây, không tính khoản định kỳ và khoản lớn khác thường.", "Average of recent weeks, without recurring bills and unusually large entries."),
        ), close)
        Why.NUMBERS -> Explained(s.pick("Con số", "In numbers"), listOf(
            null to s.pick("Một khoản điển hình: một nửa số khoản nhỏ hơn mức này.", "A typical entry: half of the entries are smaller."),
            null to s.pick("Trung bình mỗi ngày tính cả những ngày không chi.", "The average per day includes days without spending."),
        ), close)
    }
}

/** Leaving a category out concerns spending only; money in keeps its own names. */
private fun narrow(entries: List<Entry>, cards: List<WalletCard>, payer: String, without: List<String>): List<Entry> =
    if (payer.isEmpty() && without.isEmpty()) entries else entries.filter {
        (payer.isEmpty() || payerKey(it, cards) == payer) &&
            (it.category !in without || it.effectiveKind != Kind.EXPENSE && it.effectiveKind != Kind.REFUND)
    }

private fun windowTitle(window: Window, s: AppStrings): String = when (window.range) {
    DashboardRange.WEEK -> "${window.start.format(dayMonth)} – ${window.end.format(dayMonth)}"
    DashboardRange.MONTH -> s.pick("Tháng ${window.start.monthValue}, ${window.start.year}", window.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", s.dateLocale)))
    DashboardRange.YEAR -> s.pick("Năm ${window.start.year}", "${window.start.year}")
}

@Composable
private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) = LedgerPanel {
    Headline(title, size = 22)
    content()
}

@Composable
private fun TitleLine(title: String, action: String, open: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Headline(title, Modifier.weight(1f), size = 22)
    Link(action, open)
}

@Composable
private fun TotalPanel(data: Analysis, budget: BudgetStatus?, exchange: Exchange?, foreign: List<String>, openDay: (String) -> Unit, openMonth: (Int) -> Unit) {
    val s = LocalStrings.current
    val currency = data.currency
    LedgerPanel(accent = Jade) {
        Caption(s.netSpend, Jade)
        Figure(amountText(data.net, currency), size = 36)
        val quotes = if (data.converted) foreign.mapNotNull { exchange?.quote(it, currency) } else emptyList()
        if (quotes.isNotEmpty()) Quiet(quotes.joinToString("\n") { "${it.text} · ${rateAge(it, s)}" })
        ChangeLine(data)
        if (data.empty) {
            Quiet(if (exchange == null) s.noCurrencyActivity(currency) else s.pick("Chưa có khoản chi nào tính được trong kỳ này.", "No spending could be counted in this period."))
            return@LedgerPanel
        }
        if (data.window.range == DashboardRange.MONTH) {
            var picked by rememberSaveable(data.window.start.toString()) { mutableIntStateOf(0) }
            val day = if (picked in 1..data.pace.size) picked else data.pace.size
            PaceChart(data.pace, data.previousPace, budget?.limit, data.window.end.dayOfMonth, day, currency) { picked = it }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LineKey(Jade, s.pick("Tháng này", "This month"))
                if (data.previousPace.isNotEmpty()) LineKey(Muted.copy(alpha = .6f), s.pick("Tháng trước", "Last month"))
            }
            val before = data.previousPace.getOrNull(day - 1)
            Quiet(s.pick("Đến ngày $day: ", "Up to day $day: ") + amountText(data.pace[day - 1], currency) +
                if (before == null) "" else s.pick(", tháng trước ", ", last month ") + amountText(before, currency))
        } else {
            var picked by rememberSaveable(data.window.start.toString(), data.window.range) { mutableStateOf<String?>(null) }
            val points = data.charts.timeline
            val point = points.firstOrNull { it.period.start.toString() == picked } ?: points.lastOrNull { it.count > 0 } ?: points.last()
            val yearly = data.window.range == DashboardRange.YEAR
            fun name(it: SpendingPoint) = if (yearly) "${it.period.start.monthValue}" else s.shortWeekday(it.period.start.dayOfWeek)
            SpendingBars(points, point, currency, ::name) { picked = it.period.start.toString() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Quiet((if (yearly) s.pick("Tháng ${point.period.start.monthValue}", point.period.start.format(DateTimeFormatter.ofPattern("MMMM", s.dateLocale)))
                    else "${weekdayName(point.period.start.dayOfWeek, s)}, ${point.period.start.format(dayMonth)}") + " · " + s.txCount(point.count))
                    Text(amountText(point.amount, currency), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                if (yearly && point.period.start <= data.window.today) Link(s.viewMonth, {
                    val now = java.time.YearMonth.from(data.window.today)
                    openMonth(java.time.temporal.ChronoUnit.MONTHS.between(now, java.time.YearMonth.from(point.period.start)).toInt())
                }) else if (!yearly) Link(s.openDay, { openDay(point.period.start.toString()) })
            }
        }
    }
}

@Composable
private fun FlowPanel(data: Analysis, open: () -> Unit) = Panel(LocalStrings.current.pick("Vào bao nhiêu, ra bao nhiêu?", "How much in, how much out?")) {
    val s = LocalStrings.current
    val left = data.left
    val label = data.window.previousLabel(s).replaceFirstChar(Char::uppercase)
    @Composable fun before(amount: Long?) = amount?.let { "$label: ${amountText(it, data.currency)}" }
    DataRow(s.kindTitle(Kind.INCOME), before(data.previousIncome), amountText(data.income, data.currency, "+"), open)
    DataRow(s.pick("Tiền ra", "Money out"), before(data.previousNet), amountText(abs(data.net), data.currency, if (data.net < 0) "+" else "−"))
    if (data.refunds > 0) Quiet(amountText(data.refunds, data.currency).let { s.pick("Tiền ra đã trừ $it hoàn tiền.", "Money out is after $it in refunds.") })
    Rule()
    DataRow(
        if (left >= 0) s.pick("Còn lại", "Left over") else s.pick("Chi nhiều hơn thu", "Spent beyond income"),
        listOfNotNull(
            if (left < 0 || data.net <= 0) null else shareText(data.net, data.income, s).let { s.pick("Đã chi $it số tiền vào", "$it of the money in is spent") },
            // Spelled out, because the title of this row only describes the current period.
            data.previousLeft?.let { past ->
                val size = amountText(abs(past), data.currency)
                "$label: " + if (past >= 0) s.pick("còn lại $size", "$size left over") else s.pick("chi hơn thu $size", "$size beyond income")
            },
        ).joinToString("\n").ifEmpty { null },
        amountText(abs(left), data.currency),
    )
    if (data.topups.isNotEmpty()) Quiet(topupNote(data.topups, s))
}

/** Says which money the total above does not contain, before anyone relies on it. */
@Composable
private fun LeftOutPanel(data: Analysis, rate: (String) -> Unit) = LedgerPanel(accent = Rose) {
    val s = LocalStrings.current
    fun parts(out: Long, into: Long, currency: String) = listOfNotNull(
        if (out == 0L) null else moneyText(out, currency).let { s.pick("chi $it", "$it out") },
        if (into == 0L) null else moneyText(into, currency).let { s.pick("thu $it", "$it in") },
    ).joinToString(" · ")
    data.leftOut.forEach { row: LeftOut ->
        val now = parts(row.spent, row.income, row.currency)
        val before = parts(row.spentBefore, row.incomeBefore, row.currency)
        Text(s.pick("Chưa tính ${row.currency} vì chưa có tỷ giá", "${row.currency} is not counted, it has no rate yet"),
            color = Rose, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        Quiet(listOfNotNull(
            if (now.isEmpty()) null else s.pick("Kỳ này: ", "This period: ") + now,
            if (before.isEmpty()) null else data.window.previousLabel(s).replaceFirstChar(Char::uppercase) + ": " + before,
        ).joinToString("\n"))
        Action(s.pick("Nhập tỷ giá ${row.currency}", "Enter the ${row.currency} rate")) { rate(row.currency) }
    }
}

@Composable
private fun ChangeLine(data: Analysis) {
    val s = LocalStrings.current
    val label = data.window.previousLabel(s)
    val before = data.previousNet
    val change = data.change
    if (before == null || change == null) {
        Quiet(s.pick("Sổ chưa đủ dài để so với $label.", "The ledger is too short to compare with $label."))
        return
    }
    val percent = changePercent(data.net, before)
    val size = listOfNotNull(percent?.let { "${abs(it)}%" }, amountText(abs(change), data.currency)).joinToString(" · ")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (change != 0L) Text(if (change > 0) "▲" else "▼", color = if (change > 0) Rose else JadeBright, fontSize = 13.sp)
        Quiet(when {
            change == 0L -> s.pick("Bằng $label", "Same as $label")
            change > 0 -> s.pick("$size nhiều hơn $label", "$size more than $label")
            else -> s.pick("$size ít hơn $label", "$size less than $label")
        }, Modifier.weight(1f))
    }
}

@Composable
private fun ForecastPanel(forecast: Forecast, budget: BudgetStatus?, currency: String) = Panel(LocalStrings.current.pick("Cuối tháng sẽ ra sao?", "How will the month end?")) {
    val s = LocalStrings.current
    val low = amountText(forecast.low, currency)
    val high = amountText(forecast.high, currency)
    Figure("≈ " + moneyText(forecast.total, currency), size = 30)
    Quiet(s.pick("Khoảng $low đến $high, tùy tuần nhẹ hay tuần nặng.", "Between $low and $high, depending on a quiet or a busy week."))
    if (budget != null && !forecast.early) {
        val gap = budget.limit - forecast.total
        val size = amountText(abs(gap), currency)
        Text(if (gap >= 0) s.pick("Còn dư khoảng $size so với hạn mức", "About $size under the limit") else s.pick("Vượt hạn mức khoảng $size", "About $size over the limit"),
            color = if (gap >= 0) JadeBright else Rose, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
    }
    Rule()
    DataRow(s.pick("Đã chi", "Spent so far"), null, amountText(forecast.spent, currency))
    if (forecast.bills > 0) DataRow(s.pick("Khoản định kỳ còn đến hạn", "Recurring bills still due"), null, amountText(forecast.bills, currency))
    DataRow(s.pick("Chi thường ngày còn lại", "Everyday spending to come"),
        s.pick("Theo tuần điển hình trong ${forecast.weeks} tuần gần nhất", "Based on a typical week of the last ${forecast.weeks}"), amountText(forecast.routine, currency))
}

@Composable
private fun CalendarPanel(data: Analysis, today: LocalDate, openDay: (String) -> Unit) = Panel(LocalStrings.current.pick("Ngày nào chi nhiều?", "Which days were heavy?")) {
    val s = LocalStrings.current
    var picked by rememberSaveable(data.window.start.toString()) { mutableStateOf<String?>(null) }
    val point = data.charts.timeline.firstOrNull { it.period.start.toString() == picked }
    SpendingCalendar(data.charts.timeline, today, point?.period?.start, data.currency) { picked = it.toString() }
    if (point == null) Quiet(s.pick("Chạm vào một ngày để xem.", "Tap a day to see it."))
    else Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Quiet("${weekdayName(point.period.start.dayOfWeek, s)}, ${point.period.start.format(dayMonth)} · ${s.txCount(point.count)}")
            Text(amountText(point.amount, data.currency), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Link(s.openDay, { openDay(point.period.start.toString()) })
    }
}

@Composable
private fun StatsPanel(data: Analysis, explain: () -> Unit) = LedgerPanel {
    val s = LocalStrings.current
    TitleLine(s.pick("Con số", "In numbers"), s.pick("Giải thích", "Explain"), explain)
    val stats = data.stats
    DataRow(s.pick("Trung bình mỗi ngày", "Average per day"), null, amountText(stats.perDay, data.currency))
    DataRow(s.pick("Một khoản điển hình", "A typical entry"), null, amountText(stats.medianTicket, data.currency))
    DataRow(s.pick("Số khoản chi", "Expenses"), null, "${stats.count}")
    DataRow(s.pick("Ngày không chi", "Days without spending"), null, "${stats.noSpendDays}")
    stats.largest?.let { DataRow(s.pick("Khoản lớn nhất", "Largest expense"), "${it.entry.merchant}, ${displayDate(it.entry.date)}", amountText(it.amount, data.currency)) }
}

@Composable
private fun WeekdayPanel(r: Report, explain: () -> Unit) = LedgerPanel {
    val s = LocalStrings.current
    val data = r.data
    TitleLine(s.pick("Thứ nào tốn nhất?", "Costliest weekday?"), (r.days / 7).coerceIn(4, 8).let { s.pick("$it tuần", "$it weeks") }, explain)
    val top = data.weekdays.maxBy { it.value }
    var picked by rememberSaveable { mutableStateOf(top.key) }
    val points = data.weekdays.map { (day, average) ->
        // Any fixed Monday works; only the weekday name is shown.
        val date = LocalDate.of(2024, 1, 1).plusDays(day.ordinal.toLong())
        SpendingPoint(vn.qltc.sokysu.data.SpendingPeriod(date, date), average, 0)
    }
    val point = points[picked.ordinal]
    SpendingBars(points, point, data.currency, { s.shortWeekday(it.period.start.dayOfWeek) }) { picked = it.period.start.dayOfWeek }
    DataRow(weekdayName(picked, s), null, amountText(point.amount, data.currency))
}

@Composable
private fun RecurringPanel(items: List<Recurring>, currency: String, open: (Recurring) -> Unit) = Panel(LocalStrings.current.pick("Khoản định kỳ", "Recurring bills")) {
    val s = LocalStrings.current
    val monthly = amountText(items.sumOf(Recurring::monthly), currency)
    val yearly = amountText(items.sumOf(Recurring::yearly), currency)
    Quiet(s.pick("Tự nhận ra từ các khoản lặp lại đều. Tổng $monthly mỗi tháng, $yearly mỗi năm.",
        "Found from steady repeats. $monthly a month, $yearly a year in total."))
    items.forEach {
        val rhythm = if (it.cadence == Cadence.WEEKLY) s.pick("Hằng tuần", "Weekly") else s.pick("Hằng tháng", "Monthly")
        DataRow(it.name, rhythm + s.pick(" · lần tới ", " · next ") + it.next.format(dayMonth), amountText(it.amount, currency)) { open(it) }
    }
}

@Composable
fun DataRow(title: String, detail: String?, value: String, open: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (open == null) Modifier else Modifier.heightIn(min = 48.dp).tactileClickable(pressedScale = .98f, onClick = open)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, Modifier.padding(top = 1.dp), color = Muted, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
        Text(value, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        if (open != null) Sigil("arrow", Muted, Modifier.size(13.dp))
    }
}
