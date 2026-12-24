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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.Analysis
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Forecast
import vn.qltc.sokysu.data.Insight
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val dayMonth = DateTimeFormatter.ofPattern("dd/MM")

class AnalysisActions(
    val add: () -> Unit, val openDay: (String) -> Unit, val openCard: (String) -> Unit,
    val insight: (Insight) -> Unit, val journal: (JournalFilter) -> Unit,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisPage(state: Snapshot, view: Overview, today: LocalDate, own: Boolean, setOwn: (Boolean) -> Unit, act: AnalysisActions) {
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
        item("title") { Headline("Phân tích", size = 32) }
        if (view.currencies.isEmpty()) {
            item("empty") {
                LedgerPanel {
                    Quiet("Chưa có gì để phân tích. Vài khoản chi đầu tiên là đủ để thấy tiền đi đâu.")
                    BigAction("Ghi khoản đầu tiên", onClick = act.add)
                }
            }
            return@PageList
        }
        item("filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Segments(DashboardRange.entries.map { it to it.label }, range) { range = it; offset = 0 }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconAction("back", "Kỳ trước") { offset-- }
                    Text(windowTitle(window), Modifier.weight(1f), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    if (offset < 0) IconAction("arrow", "Kỳ sau") { offset++ } else androidx.compose.foundation.layout.Spacer(Modifier.size(48.dp))
                }
                if (view.currencies.size > 1) FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    view.currencies.forEach { Pill(it, it == currency, outlined = true) { wanted = it } }
                }
                if (state.activeEntries.any { it.split }) Segments(listOf(true to "Phần mình chi", false to "Tổng hóa đơn"), own, select = setOwn)
            }
        }
        val result = data ?: return@PageList
        item("total") { TotalPanel(result, budget, act.openDay) { range = DashboardRange.MONTH; offset = it } }
        if (result.empty) return@PageList
        result.forecast?.let { item("forecast") { ForecastPanel(it, budget, currency) } }
        val notes = insights(result, budget)
        if (notes.isNotEmpty()) item("insights") {
            Panel("Có gì đáng chú ý?") { notes.forEach { note ->
                InsightRow(note) {
                    if (note.category == null) act.insight(note)
                    else act.journal(JournalFilter(category = note.category, from = window.start.toString(), to = window.through.toString()))
                }
            } }
        }
        if (range == DashboardRange.MONTH) item("calendar") { CalendarPanel(result, today, act.openDay) }
        if (result.categories.isNotEmpty()) item("categories") {
            Panel("Tiền đi đâu?") {
                if (result.net != result.charts.expenses) Quiet("Trước khi trừ ${moneyText(result.charts.expenses - result.net, currency)} hoàn tiền.")
                result.categories.forEach { row ->
                    CategoryBar(row, result.categories.first().amount, result.charts.expenses, currency) {
                        act.journal(JournalFilter(category = row.label, from = window.start.toString(), to = window.through.toString()))
                    }
                }
            }
        }
        item("stats") { StatsPanel(result) }
        if (result.merchants.size > 1) item("merchants") {
            Panel("Chi nhiều nhất ở đâu?") {
                result.merchants.take(5).forEach { place ->
                    DataRow(place.name, "${place.count} lần · mỗi lần ${moneyText(place.amount / place.count, currency)}", moneyText(place.amount, currency)) {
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

private fun windowTitle(window: Window): String = when (window.range) {
    DashboardRange.WEEK -> "${window.start.format(dayMonth)} – ${window.end.format(dayMonth)}"
    DashboardRange.MONTH -> "Tháng ${window.start.monthValue}, ${window.start.year}"
    DashboardRange.YEAR -> "Năm ${window.start.year}"
}

@Composable
private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) = LedgerPanel {
    Headline(title, size = 22)
    content()
}

@Composable
private fun TotalPanel(data: Analysis, budget: BudgetStatus?, openDay: (String) -> Unit, openMonth: (Int) -> Unit) {
    val currency = data.currency
    LedgerPanel(accent = Jade) {
        Caption("CHI RÒNG", Jade)
        Figure(moneyText(data.net, currency), size = 36)
        ChangeLine(data)
        if (data.empty) {
            Quiet("Không có khoản chi nào bằng $currency trong kỳ này.")
            return@LedgerPanel
        }
        if (data.window.range == DashboardRange.MONTH) {
            var picked by rememberSaveable(data.window.start.toString()) { mutableIntStateOf(0) }
            val day = if (picked in 1..data.pace.size) picked else data.pace.size
            PaceChart(data.pace, data.previousPace, budget?.goal?.amount, data.window.end.dayOfMonth, day, currency) { picked = it }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LineKey(Jade, "Tháng này")
                if (data.previousPace.isNotEmpty()) LineKey(Muted.copy(alpha = .6f), "Tháng trước")
            }
            val before = data.previousPace.getOrNull(day - 1)
            Quiet("Đến ngày $day: ${moneyText(data.pace[day - 1], currency)}" + if (before == null) "" else ", tháng trước ${moneyText(before, currency)}")
        } else {
            var picked by rememberSaveable(data.window.start.toString(), data.window.range) { mutableStateOf<String?>(null) }
            val points = data.charts.timeline
            val point = points.firstOrNull { it.period.start.toString() == picked } ?: points.lastOrNull { it.count > 0 } ?: points.last()
            val yearly = data.window.range == DashboardRange.YEAR
            fun name(it: SpendingPoint) = if (yearly) "${it.period.start.monthValue}" else shortWeekday(it.period.start.dayOfWeek)
            SpendingBars(points, point, currency, ::name) { picked = it.period.start.toString() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Quiet((if (yearly) "Tháng ${point.period.start.monthValue}" else "${weekdayName(point.period.start.dayOfWeek)}, ${point.period.start.format(dayMonth)}") +
                        " · ${point.count} giao dịch")
                    Text(moneyText(point.amount, currency), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                if (yearly && point.period.start <= data.window.today) Link("Xem tháng ›", {
                    val now = java.time.YearMonth.from(data.window.today)
                    openMonth(java.time.temporal.ChronoUnit.MONTHS.between(now, java.time.YearMonth.from(point.period.start)).toInt())
                }) else if (!yearly) Link("Mở ngày ›", { openDay(point.period.start.toString()) })
            }
        }
    }
}

@Composable
private fun ChangeLine(data: Analysis) {
    val before = data.previousNet
    val change = data.change
    if (before == null || change == null) {
        Quiet("Sổ chưa đủ dài để so với ${data.window.previousLabel}.")
        return
    }
    val percent = changePercent(data.net, before)
    val size = listOfNotNull(percent?.let { "${abs(it)}%" }, moneyText(abs(change), data.currency)).joinToString(" · ")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (change != 0L) Text(if (change > 0) "▲" else "▼", color = if (change > 0) Rose else JadeBright, fontSize = 13.sp)
        Quiet(if (change == 0L) "Bằng ${data.window.previousLabel}"
        else "$size ${if (change > 0) "nhiều" else "ít"} hơn ${data.window.previousLabel}", Modifier.weight(1f))
    }
}

@Composable
private fun ForecastPanel(forecast: Forecast, budget: BudgetStatus?, currency: String) = Panel("Cuối tháng sẽ ra sao?") {
    Figure("≈ " + moneyText(forecast.total, currency), size = 30)
    Quiet("Khoảng ${moneyText(forecast.low, currency)} đến ${moneyText(forecast.high, currency)}, tùy tuần nhẹ hay tuần nặng.")
    if (budget != null) {
        val gap = budget.goal.amount - forecast.total
        Text(if (gap >= 0) "Còn dư khoảng ${moneyText(gap, currency)} so với hạn mức" else "Vượt hạn mức khoảng ${moneyText(-gap, currency)}",
            color = if (gap >= 0) JadeBright else Rose, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
    }
    Rule()
    DataRow("Đã chi", null, moneyText(forecast.spent, currency))
    if (forecast.bills > 0) DataRow("Khoản định kỳ còn đến hạn", null, moneyText(forecast.bills, currency))
    DataRow("Chi thường ngày còn lại", "Theo tuần điển hình trong ${forecast.weeks} tuần gần nhất", moneyText(forecast.routine, currency))
}

@Composable
private fun CalendarPanel(data: Analysis, today: LocalDate, openDay: (String) -> Unit) = Panel("Ngày nào chi nhiều?") {
    var picked by rememberSaveable(data.window.start.toString()) { mutableStateOf<String?>(null) }
    val point = data.charts.timeline.firstOrNull { it.period.start.toString() == picked }
    SpendingCalendar(data.charts.timeline, today, point?.period?.start, data.currency) { picked = it.toString() }
    if (point == null) Quiet("Chạm vào một ngày để xem.")
    else Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Quiet("${weekdayName(point.period.start.dayOfWeek)}, ${point.period.start.format(dayMonth)} · ${point.count} giao dịch")
            Text(moneyText(point.amount, data.currency), color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Link("Mở ngày ›", { openDay(point.period.start.toString()) })
    }
}

@Composable
private fun StatsPanel(data: Analysis) = Panel("Nhịp chi của bạn") {
    val stats = data.stats
    DataRow("Trung bình mỗi ngày", null, moneyText(stats.perDay, data.currency))
    DataRow("Một khoản điển hình", "Một nửa số khoản nhỏ hơn mức này", moneyText(stats.medianTicket, data.currency))
    DataRow("Số khoản chi", null, "${stats.count}")
    DataRow("Ngày không chi", null, "${stats.noSpendDays}")
    stats.largest?.let { DataRow("Khoản lớn nhất", "${it.entry.merchant}, ${displayDate(it.entry.date)}", moneyText(it.amount, data.currency)) }
}

@Composable
private fun WeekdayPanel(data: Analysis) = Panel("Thứ nào tốn nhất?") {
    val top = data.weekdays.maxBy { it.value }
    Quiet("Trung bình các tuần gần đây, không tính khoản định kỳ và khoản lớn khác thường.")
    var picked by rememberSaveable { mutableStateOf(top.key) }
    val points = data.weekdays.map { (day, average) ->
        // Any fixed Monday works; only the weekday name is shown.
        val date = LocalDate.of(2024, 1, 1).plusDays(day.ordinal.toLong())
        SpendingPoint(vn.qltc.sokysu.data.SpendingPeriod(date, date), average, 0)
    }
    val point = points[picked.ordinal]
    SpendingBars(points, point, data.currency, { shortWeekday(it.period.start.dayOfWeek) }) { picked = it.period.start.dayOfWeek }
    DataRow(weekdayName(picked), null, moneyText(point.amount, data.currency))
}

@Composable
private fun RecurringPanel(items: List<Recurring>, currency: String, open: (Recurring) -> Unit) = Panel("Khoản định kỳ") {
    Quiet("Tự nhận ra từ các khoản lặp lại đều. Tổng ${moneyText(items.sumOf(Recurring::monthly), currency)} mỗi tháng, " +
        "${moneyText(items.sumOf(Recurring::yearly), currency)} mỗi năm.")
    items.forEach { DataRow(it.name, "${it.cadence.label.replaceFirstChar(Char::titlecase)} · lần tới ${it.next.format(dayMonth)}", moneyText(it.amount, currency)) { open(it) } }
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
