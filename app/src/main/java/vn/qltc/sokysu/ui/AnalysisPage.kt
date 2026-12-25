package vn.qltc.sokysu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.Analysis
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Cadence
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
import vn.qltc.sokysu.data.changePercent
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.insights
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.payerKey
import vn.qltc.sokysu.data.previousLabel
import vn.qltc.sokysu.data.weekdayName
import vn.qltc.sokysu.data.windowOf

/** Stands in for a currency code when every currency is counted together. */
private const val ALL = "*"
private val dayMonth = DateTimeFormatter.ofPattern("dd/MM")

class AnalysisActions(
    val add: () -> Unit, val openDay: (String) -> Unit, val openCard: (String) -> Unit,
    val insight: (Insight) -> Unit, val journal: (JournalFilter) -> Unit, val rate: (String) -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisPage(state: Snapshot, view: Overview, today: LocalDate, own: Boolean, setOwn: (Boolean) -> Unit, act: AnalysisActions) {
    val s = LocalStrings.current
    var range by rememberSaveable { mutableStateOf(DashboardRange.MONTH) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    val foreign = view.currencies - view.currency
    // Nothing is logged in the report currency itself: only the converted view has something to show.
    val all = foreign.isNotEmpty() && (wanted == ALL || view.currency !in view.currencies && wanted !in view.currencies)
    val currency = wanted?.takeIf { it in view.currencies } ?: view.currency
    val exchange = view.exchange.takeIf { all }
    /** One card or way to pay, and categories to leave out. Both reach every figure on the page. */
    var payer by rememberSaveable { mutableStateOf("") }
    var without by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var filtering by rememberSaveable { mutableStateOf(false) }
    val narrowed = payer.isNotEmpty() || without.isNotEmpty()
    val window = windowOf(range, today, offset)
    // The previous result stays on screen until the next one is ready.
    val data by produceState<Analysis?>(null, state.activeEntries, state.cards, window, currency, own, exchange, payer, without) {
        value = withContext(Dispatchers.Default) { analyze(narrow(state.activeEntries, state.cards, payer, without), state.cards, window, currency, own, exchange) }
    }
    // A limit only belongs next to figures that count the same money: this month, own share, the same currencies.
    val budget = data?.let { result ->
        view.budget?.takeIf { !narrowed && own && result.window.range == DashboardRange.MONTH && result.window.current && it.goal.currency == result.currency && it.spent == result.net }
    }

    CompositionLocalProvider(LocalApprox provides (data?.converted == true)) { PageList {
        item("title") { Headline(s.pick("Phân tích", "Analysis"), size = 32) }
        if (view.currencies.isEmpty()) {
            item("empty") {
                LedgerPanel {
                    Quiet(s.pick("Chưa có gì để phân tích. Vài khoản chi đầu tiên là đủ để thấy tiền đi đâu.",
                        "Nothing to analyze yet. A few entries are enough to see where money goes."))
                    BigAction(s.pick("Ghi khoản đầu tiên", "Log the first one"), onClick = act.add)
                }
            }
            return@PageList
        }
        item("filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Segments(DashboardRange.entries.map { it to s.rangeLabel(it) }, range) { range = it; offset = 0 }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconAction("back", s.pick("Kỳ trước", "Previous period")) { offset-- }
                    Text(windowTitle(window, s), Modifier.weight(1f), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    if (offset < 0) IconAction("arrow", s.pick("Kỳ sau", "Next period")) { offset++ } else androidx.compose.foundation.layout.Spacer(Modifier.size(48.dp))
                }
                if (foreign.isNotEmpty()) FlowRow(
                    Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    view.currencies.forEach { Pill(it, !all && it == currency, outlined = true) { wanted = it } }
                    Pill(s.pick("Tất cả ", "All ") + APPROX + view.currency, all, outlined = true) { wanted = ALL }
                }
                val payers = remember(state.index) { state.activeEntries.map { payerKey(it, state.cards) }.distinct() }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(s.pick("Lọc", "Filter") + if (filtering) " ▴" else " ▾", narrowed, outlined = true) { filtering = !filtering }
                    if (narrowed) Pill("✕ " + s.pick("Bỏ lọc", "Clear"), false, outlined = true) { payer = ""; without = emptyList() }
                }
                if (filtering) {
                    Choice(s.pick("Trả bằng", "Paid with"), payer, listOf("" to s.pick("Mọi thẻ và cách trả", "Every card and method")) + payers.map { it to payerName(it, state.cards, s) }) { payer = it }
                    Caption(s.pick("CHẠM ĐỂ BỎ DANH MỤC KHỎI PHÂN TÍCH", "TAP TO LEAVE A CATEGORY OUT"), Antique)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        remember(state.index) { state.activeEntries.filter { it.effectiveKind == Kind.EXPENSE }.map { it.category }.distinct() }.forEach { name ->
                            val out = name in without
                            Pill((if (out) "✕ " else "") + s.categoryLabel(name), out, outlined = true) { without = if (out) without - name else without + name }
                        }
                    }
                }
                if (narrowed) Quiet(listOfNotNull(
                    payer.takeIf(String::isNotEmpty)?.let { s.pick("Chỉ tính ", "Only ") + payerName(it, state.cards, s) },
                    without.takeIf { it.isNotEmpty() }?.let { names -> s.pick("Không tính ", "Without ") + names.joinToString { s.categoryLabel(it) } },
                ).joinToString(" · "))
                if (state.activeEntries.any { it.split }) Segments(listOf(true to s.myShare, false to s.totalBill), own, select = setOwn)
            }
        }
        val result = data ?: return@PageList
        // What is on screen names its own currency and period; the buttons above may already be one tap ahead.
        val unit = result.currency
        val from = result.window.start.toString()
        val to = result.window.through.toString()
        if (result.leftOut.isNotEmpty()) item("left-out") { LeftOutPanel(result, act.rate) }
        item("total") { TotalPanel(result, budget, exchange, foreign, act.openDay) { range = DashboardRange.MONTH; offset = it } }
        if (result.income > 0 || (result.previousIncome ?: 0) > 0) item("flow") { FlowPanel(result) { act.journal(JournalFilter(payer = payer, flow = Kind.INCOME.name, from = from, to = to)) } }
        if (result.empty) return@PageList
        result.forecast?.let { item("forecast") { ForecastPanel(it, budget, unit) } }
        val notes = insights(result, budget, s)
        if (notes.isNotEmpty()) item("insights") {
            Panel(s.pick("Có gì đáng chú ý?", "What stands out?")) { notes.forEach { note ->
                InsightRow(note) {
                    if (note.category == null) act.insight(note)
                    else act.journal(JournalFilter(payer = payer, category = note.category, flow = Kind.EXPENSE.name, from = from, to = to))
                }
            } }
        }
        if (result.window.range == DashboardRange.MONTH) item("calendar") { CalendarPanel(result, today, act.openDay) }
        if (result.categories.isNotEmpty()) item("categories") {
            Panel(s.pick("Tiền đi đâu?", "Where does it go?")) {
                if (result.net != result.charts.expenses) Quiet(amountText(result.refunds, unit).let { s.pick("Trước khi trừ $it hoàn tiền.", "Before $it in refunds.") })
                result.categories.forEach { row ->
                    CategoryBar(row, result.categories.first().amount, result.charts.expenses, unit) {
                        act.journal(JournalFilter(payer = payer, category = row.label, flow = Kind.EXPENSE.name, from = from, to = to))
                    }
                }
            }
        }
        item("stats") { StatsPanel(result) }
        if (result.merchants.size > 1) item("merchants") {
            Panel(s.pick("Chi nhiều nhất ở đâu?", "Which places cost the most?")) {
                result.merchants.take(5).forEach { place ->
                    val each = amountText(place.amount / place.count, unit)
                    val visits = s.pick("${place.count} lần · mỗi lần $each", "${place.count}× · $each each")
                    DataRow(place.name, visits, amountText(place.amount, unit)) {
                        act.journal(JournalFilter(payer = payer, query = place.name, from = from, to = to))
                    }
                }
            }
        }
        if (result.weekdays.values.any { it > 0 }) item("weekdays") { WeekdayPanel(result) }
        if (result.recurring.isNotEmpty() && result.window.current) item("recurring") {
            RecurringPanel(result.recurring, unit) { act.journal(JournalFilter(payer = payer, query = it.name)) }
        }
        if (result.charts.payments.isNotEmpty()) item("payments") {
            PaymentCard(result.charts.payments, result.charts.expenses, unit, act.openCard)
        }
        if (exchange != null) item("rates") {
            Panel(s.pick("Tỷ giá đang dùng", "Rates in use")) { foreign.forEach { RateRow(it, exchange, act.rate) } }
        }
    } }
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
    if (budget != null) {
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
private fun StatsPanel(data: Analysis) = Panel(LocalStrings.current.pick("Nhịp chi của bạn", "Your rhythm")) {
    val s = LocalStrings.current
    val stats = data.stats
    DataRow(s.pick("Trung bình mỗi ngày", "Average per day"), null, amountText(stats.perDay, data.currency))
    DataRow(s.pick("Một khoản điển hình", "A typical entry"), s.pick("Một nửa số khoản nhỏ hơn mức này", "Half of the entries are smaller"), amountText(stats.medianTicket, data.currency))
    DataRow(s.pick("Số khoản chi", "Expenses"), null, "${stats.count}")
    DataRow(s.pick("Ngày không chi", "Days without spending"), null, "${stats.noSpendDays}")
    stats.largest?.let { DataRow(s.pick("Khoản lớn nhất", "Largest expense"), "${it.entry.merchant}, ${displayDate(it.entry.date)}", amountText(it.amount, data.currency)) }
}

@Composable
private fun WeekdayPanel(data: Analysis) = Panel(LocalStrings.current.pick("Thứ nào tốn nhất?", "Which weekday costs the most?")) {
    val s = LocalStrings.current
    val top = data.weekdays.maxBy { it.value }
    Quiet(s.pick("Trung bình các tuần gần đây, không tính khoản định kỳ và khoản lớn khác thường.",
        "Average of recent weeks, without recurring bills and unusually large entries."))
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
