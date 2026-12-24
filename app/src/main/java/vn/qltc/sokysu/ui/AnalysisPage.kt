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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import vn.qltc.sokysu.data.Analysis
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Cadence
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Forecast
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Recurring
import vn.qltc.sokysu.data.SpendingPoint
import vn.qltc.sokysu.data.Window
import vn.qltc.sokysu.data.analyze
import vn.qltc.sokysu.data.changePercent
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.insights
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.previousLabel
import vn.qltc.sokysu.data.weekdayName
import vn.qltc.sokysu.data.windowOf

private val dayMonth = DateTimeFormatter.ofPattern("dd/MM")

class AnalysisActions(
    val add: () -> Unit, val openDay: (String) -> Unit, val openCard: (String) -> Unit,
    val insight: (Insight) -> Unit, val journal: (JournalFilter) -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisPage(state: Snapshot, view: Overview, today: LocalDate, own: Boolean, setOwn: (Boolean) -> Unit, act: AnalysisActions) {
    val s = LocalStrings.current
    var range by rememberSaveable { mutableStateOf(DashboardRange.MONTH) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    val currency = wanted?.takeIf { it in view.currencies } ?: view.currency
    val window = windowOf(range, today, offset)
    // The previous result stays on screen until the next one is ready.
    val data by produceState<Analysis?>(null, state.activeEntries, state.cards, window, currency, own) {
        value = withContext(Dispatchers.Default) { analyze(state.activeEntries, state.cards, window, currency, own) }
    }
    // The limit is defined on the user's own share, so it only belongs next to numbers counted the same way.
    val budget = view.budget?.takeIf { own && range == DashboardRange.MONTH && offset == 0 && it.goal.currency == currency }

    PageList {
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
                if (view.currencies.size > 1) FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    view.currencies.forEach { Pill(it, it == currency, outlined = true) { wanted = it } }
                }
                if (state.activeEntries.any { it.split }) Segments(listOf(true to s.myShare, false to s.totalBill), own, select = setOwn)
            }
        }
        val result = data ?: return@PageList
        item("total") { TotalPanel(result, budget, act.openDay) { range = DashboardRange.MONTH; offset = it } }
        if (result.income > 0) item("flow") { FlowPanel(result) { act.journal(JournalFilter(flow = Kind.INCOME.name, from = window.start.toString(), to = window.through.toString())) } }
        if (result.empty) return@PageList
        result.forecast?.let { item("forecast") { ForecastPanel(it, budget, currency) } }
        val notes = insights(result, budget, s)
        if (notes.isNotEmpty()) item("insights") {
            Panel(s.pick("Có gì đáng chú ý?", "What stands out?")) { notes.forEach { note ->
                InsightRow(note) {
                    if (note.category == null) act.insight(note)
                    else act.journal(JournalFilter(category = note.category, flow = Kind.EXPENSE.name, from = window.start.toString(), to = window.through.toString()))
                }
            } }
        }
        if (range == DashboardRange.MONTH) item("calendar") { CalendarPanel(result, today, act.openDay) }
        if (result.categories.isNotEmpty()) item("categories") {
            Panel(s.pick("Tiền đi đâu?", "Where does it go?")) {
                if (result.net != result.charts.expenses) Quiet(moneyText(result.charts.expenses - result.net, currency).let { s.pick("Trước khi trừ $it hoàn tiền.", "Before $it in refunds.") })
                result.categories.forEach { row ->
                    CategoryBar(row, result.categories.first().amount, result.charts.expenses, currency) {
                        act.journal(JournalFilter(category = row.label, flow = Kind.EXPENSE.name, from = window.start.toString(), to = window.through.toString()))
                    }
                }
            }
        }
        item("stats") { StatsPanel(result) }
        if (result.merchants.size > 1) item("merchants") {
            Panel(s.pick("Chi nhiều nhất ở đâu?", "Which places cost the most?")) {
                result.merchants.take(5).forEach { place ->
                    val each = moneyText(place.amount / place.count, currency)
                    val visits = s.pick("${place.count} lần · mỗi lần $each", "${place.count}× · $each each")
                    DataRow(place.name, visits, moneyText(place.amount, currency)) {
                        act.journal(JournalFilter(query = place.name, from = window.start.toString(), to = window.through.toString()))
                    }
                }
            }
        }
        if (result.weekdays.values.any { it > 0 }) item("weekdays") { WeekdayPanel(result) }
        if (result.recurring.isNotEmpty() && window.current) item("recurring") {
            RecurringPanel(result.recurring, currency) { act.journal(JournalFilter(query = it.name)) }
        }
        if (result.charts.payments.isNotEmpty()) item("payments") {
            PaymentCard(result.charts.payments, result.charts.expenses, currency, act.openCard)
        }
    }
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
private fun TotalPanel(data: Analysis, budget: BudgetStatus?, openDay: (String) -> Unit, openMonth: (Int) -> Unit) {
    val s = LocalStrings.current
    val currency = data.currency
    LedgerPanel(accent = Jade) {
        Caption(s.netSpend, Jade)
        Figure(moneyText(data.net, currency), size = 36)
        ChangeLine(data)
        if (data.empty) {
            Quiet(s.noCurrencyActivity(currency))
            return@LedgerPanel
        }
        if (data.window.range == DashboardRange.MONTH) {
            var picked by rememberSaveable(data.window.start.toString()) { mutableIntStateOf(0) }
            val day = if (picked in 1..data.pace.size) picked else data.pace.size
            PaceChart(data.pace, data.previousPace, budget?.goal?.amount, data.window.end.dayOfMonth, day, currency) { picked = it }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LineKey(Jade, s.pick("Tháng này", "This month"))
                if (data.previousPace.isNotEmpty()) LineKey(Muted.copy(alpha = .6f), s.pick("Tháng trước", "Last month"))
            }
            val before = data.previousPace.getOrNull(day - 1)
            Quiet(s.pick("Đến ngày $day: ", "Up to day $day: ") + moneyText(data.pace[day - 1], currency) +
                if (before == null) "" else s.pick(", tháng trước ", ", last month ") + moneyText(before, currency))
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
                    Text(moneyText(point.amount, currency), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
    val left = data.income - data.net
    DataRow(s.kindTitle(Kind.INCOME), null, moneyText(data.income, data.currency), open)
    DataRow(s.pick("Tiền ra", "Money out"), null, moneyText(data.net, data.currency))
    Rule()
    DataRow(
        if (left >= 0) s.pick("Còn lại", "Left over") else s.pick("Chi nhiều hơn thu", "Spent beyond income"),
        if (left < 0 || data.net <= 0) null else shareText(data.net, data.income, s).let { s.pick("Đã chi $it số tiền vào", "$it of the money in is spent") },
        moneyText(abs(left), data.currency),
    )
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
    val size = listOfNotNull(percent?.let { "${abs(it)}%" }, moneyText(abs(change), data.currency)).joinToString(" · ")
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
    val low = moneyText(forecast.low, currency)
    val high = moneyText(forecast.high, currency)
    Figure("≈ " + moneyText(forecast.total, currency), size = 30)
    Quiet(s.pick("Khoảng $low đến $high, tùy tuần nhẹ hay tuần nặng.", "Between $low and $high, depending on a quiet or a busy week."))
    if (budget != null) {
        val gap = budget.goal.amount - forecast.total
        val size = moneyText(abs(gap), currency)
        Text(if (gap >= 0) s.pick("Còn dư khoảng $size so với hạn mức", "About $size under the limit") else s.pick("Vượt hạn mức khoảng $size", "About $size over the limit"),
            color = if (gap >= 0) JadeBright else Rose, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
    }
    Rule()
    DataRow(s.pick("Đã chi", "Spent so far"), null, moneyText(forecast.spent, currency))
    if (forecast.bills > 0) DataRow(s.pick("Khoản định kỳ còn đến hạn", "Recurring bills still due"), null, moneyText(forecast.bills, currency))
    DataRow(s.pick("Chi thường ngày còn lại", "Everyday spending to come"),
        s.pick("Theo tuần điển hình trong ${forecast.weeks} tuần gần nhất", "Based on a typical week of the last ${forecast.weeks}"), moneyText(forecast.routine, currency))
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
            Text(moneyText(point.amount, data.currency), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Link(s.openDay, { openDay(point.period.start.toString()) })
    }
}

@Composable
private fun StatsPanel(data: Analysis) = Panel(LocalStrings.current.pick("Nhịp chi của bạn", "Your rhythm")) {
    val s = LocalStrings.current
    val stats = data.stats
    DataRow(s.pick("Trung bình mỗi ngày", "Average per day"), null, moneyText(stats.perDay, data.currency))
    DataRow(s.pick("Một khoản điển hình", "A typical entry"), s.pick("Một nửa số khoản nhỏ hơn mức này", "Half of the entries are smaller"), moneyText(stats.medianTicket, data.currency))
    DataRow(s.pick("Số khoản chi", "Expenses"), null, "${stats.count}")
    DataRow(s.pick("Ngày không chi", "Days without spending"), null, "${stats.noSpendDays}")
    stats.largest?.let { DataRow(s.pick("Khoản lớn nhất", "Largest expense"), "${it.entry.merchant}, ${displayDate(it.entry.date)}", moneyText(it.amount, data.currency)) }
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
    DataRow(weekdayName(picked, s), null, moneyText(point.amount, data.currency))
}

@Composable
private fun RecurringPanel(items: List<Recurring>, currency: String, open: (Recurring) -> Unit) = Panel(LocalStrings.current.pick("Khoản định kỳ", "Recurring bills")) {
    val s = LocalStrings.current
    val monthly = moneyText(items.sumOf(Recurring::monthly), currency)
    val yearly = moneyText(items.sumOf(Recurring::yearly), currency)
    Quiet(s.pick("Tự nhận ra từ các khoản lặp lại đều. Tổng $monthly mỗi tháng, $yearly mỗi năm.",
        "Found from steady repeats. $monthly a month, $yearly a year in total."))
    items.forEach {
        val rhythm = if (it.cadence == Cadence.WEEKLY) s.pick("Hằng tuần", "Weekly") else s.pick("Hằng tháng", "Monthly")
        DataRow(it.name, rhythm + s.pick(" · lần tới ", " · next ") + it.next.format(dayMonth), moneyText(it.amount, currency)) { open(it) }
    }
}

@Composable
private fun DataRow(title: String, detail: String?, value: String, open: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (open == null) Modifier else Modifier.heightIn(min = 48.dp).tactileClickable(pressedScale = .98f, onClick = open)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, Modifier.padding(top = 1.dp), color = Muted, fontSize = 12.5.sp)
        }
        Text(value, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        if (open != null) Sigil("arrow", Muted, Modifier.size(13.dp))
    }
}
