package vn.qltc.sokysu.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** The slice of time on screen. A window that is still running only counts up to [today]. */
data class Window(val range: DashboardRange, val start: LocalDate, val end: LocalDate, val today: LocalDate) {
    val current get() = today in start..end
    val through: LocalDate get() = minOf(end, today)
    val period get() = SpendingPeriod(start, through)

    /** The same stretch one step earlier, so a half-finished month is never compared with a full one. */
    val previous: SpendingPeriod
        get() = when (range) {
            DashboardRange.WEEK -> SpendingPeriod(start.minusDays(7), end.minusDays(7))
            DashboardRange.MONTH -> {
                val month = YearMonth.from(start).minusMonths(1)
                val last = if (current) minOf(today.dayOfMonth, month.lengthOfMonth()) else month.lengthOfMonth()
                SpendingPeriod(month.atDay(1), month.atDay(last))
            }
            DashboardRange.YEAR -> SpendingPeriod(start.minusYears(1), if (current) today.minusYears(1) else end.minusYears(1))
        }
}

fun windowOf(range: DashboardRange, today: LocalDate, offset: Int = 0): Window = when (range) {
    DashboardRange.WEEK -> today.plusDays(7L * offset).let { Window(range, it.minusDays(6), it, today) }
    DashboardRange.MONTH -> YearMonth.from(today).plusMonths(offset.toLong())
        .let { Window(range, it.atDay(1), it.atEndOfMonth(), today) }
    DashboardRange.YEAR -> (today.year + offset)
        .let { Window(range, LocalDate.of(it, 1, 1), LocalDate.of(it, 12, 31), today) }
}

data class CategoryTrend(val label: String, val amount: Long, val previous: Long?)
data class MerchantSpending(val name: String, val amount: Long, val count: Int)
data class Anomaly(val entry: Entry, val amount: Long, val typical: Long) {
    val ratio get() = amount.toDouble() / typical
}
data class SpendingStats(
    val count: Int, val perDay: Long, val medianTicket: Long, val noSpendDays: Int, val largest: SpendingValue?,
)

enum class Cadence(val label: String, val perYear: Int) {
    WEEKLY("hằng tuần", 52), MONTHLY("hằng tháng", 12);

    fun after(date: LocalDate): LocalDate = if (this == WEEKLY) date.plusWeeks(1) else date.plusMonths(1)
}

data class Recurring(
    val name: String, val amount: Long, val before: Long, val cadence: Cadence,
    val last: LocalDate, val ids: Set<String>,
) {
    val next: LocalDate get() = cadence.after(last)
    val yearly get() = amount * cadence.perYear
    val monthly get() = yearly / 12
    val increase get() = amount - before
}

data class Forecast(val spent: Long, val bills: Long, val routine: Long, val low: Long, val high: Long, val weeks: Int) {
    val total get() = spent + bills + routine
}

data class Analysis(
    val window: Window,
    val currency: String,
    val charts: DashboardCharts,
    /** Null while the ledger does not reach back far enough for a fair comparison. */
    val previousNet: Long?,
    val categories: List<CategoryTrend>,
    val drivers: List<CategoryTrend>,
    /** Running totals per day of month: this month up to today, and the whole month before. */
    val pace: List<Long>,
    val previousPace: List<Long>,
    val merchants: List<MerchantSpending>,
    val stats: SpendingStats,
    val weekdays: Map<DayOfWeek, Long>,
    val recurring: List<Recurring>,
    val anomalies: List<Anomaly>,
    val forecast: Forecast?,
) {
    val net get() = charts.net
    val change get() = previousNet?.let { net - it }
    val empty get() = charts.timeline.all { it.count == 0 }
}

private val placeholders = setOf("giao dich", "tien mat", "apple pay", "nap tien")

/** Groups "REWE City 0412" with "Rewe City 77": branch numbers and punctuation are not identity. */
fun merchantKey(merchant: String): String {
    val plain = searchText(merchant)
    return plain.replace(Regex("[^\\p{L}]+"), " ").trim().ifBlank { plain.trim() }
}

fun analyze(entries: List<Entry>, cards: List<WalletCard>, window: Window, currency: String, own: Boolean): Analysis {
    val today = window.today.toString()
    val ledger = spendingValues(entries, own).filter { it.entry.currency == currency && it.entry.date <= today }
    val first = ledger.minOfOrNull { it.entry.date }?.let(LocalDate::parse)
    val rows = ledger.filter { it.entry.date in window.period }
    val expenses = rows.filter(SpendingValue::isExpense)
    val charts = dashboardCharts(rows, cards, dashboardPeriods(window.end, window.range), currency)

    // A few quiet days at the start are normal; a missing first half would make every change look like growth.
    val comparable = first != null && first <= window.previous.start.plusDays(3)
    val earlier = if (comparable) ledger.filter { it.entry.date in window.previous } else emptyList()
    val before = earlier.filter(SpendingValue::isExpense).groupBy { it.entry.category }
        .mapValues { (_, values) -> values.sumOf(SpendingValue::amount) }
    val categories = charts.categories.map { CategoryTrend(it.label, it.amount, if (comparable) before[it.label] ?: 0 else null) }
    val gone = if (comparable) (before.keys - categories.map(CategoryTrend::label).toSet())
        .map { CategoryTrend(it, 0, before.getValue(it)) } else emptyList()

    val bills = recurring(ledger, window.today)
    val billIds = bills.flatMapTo(HashSet(), Recurring::ids)
    val unusual = anomalies(ledger.filter { it.entry.id !in billIds }, window.period)
    return Analysis(
        window, currency, charts,
        previousNet = if (comparable) earlier.sumOf(SpendingValue::amount) else null,
        categories = categories,
        drivers = if (comparable) (categories + gone).sortedByDescending { abs(it.amount - (it.previous ?: 0)) } else emptyList(),
        pace = if (window.range == DashboardRange.MONTH) runningTotals(ledger, YearMonth.from(window.start), window.through) else emptyList(),
        previousPace = if (window.range == DashboardRange.MONTH && comparable) {
            YearMonth.from(window.start).minusMonths(1).let { runningTotals(ledger, it, it.atEndOfMonth()) }
        } else emptyList(),
        merchants = expenses.groupBy { merchantKey(it.entry.merchant) }.filterKeys { it !in placeholders }.values
            .map { group ->
                MerchantSpending(group.maxBy { it.entry.date + it.entry.time }.entry.merchant,
                    group.sumOf(SpendingValue::amount), group.size)
            }.sortedByDescending(MerchantSpending::amount),
        stats = stats(expenses, charts.net, window, first),
        weekdays = weekdays(ledger, window.through, first, billIds + unusual.map { it.entry.id }),
        recurring = bills,
        anomalies = unusual,
        forecast = if (window.range == DashboardRange.MONTH && window.current) {
            forecast(ledger, bills, billIds, charts.net, window.today, first)
        } else null,
    )
}

private fun runningTotals(ledger: List<SpendingValue>, month: YearMonth, through: LocalDate): List<Long> {
    val daily = ledger.filter { it.entry.date in SpendingPeriod(month.atDay(1), through) }
        .groupBy { it.entry.date }.mapValues { (_, values) -> values.sumOf(SpendingValue::amount) }
    var total = 0L
    return (1..through.dayOfMonth).map { day -> total += daily[month.atDay(day).toString()] ?: 0; total }
}

private fun stats(expenses: List<SpendingValue>, net: Long, window: Window, first: LocalDate?): SpendingStats {
    val from = maxOf(window.start, first ?: window.start)
    val observed = (ChronoUnit.DAYS.between(from, window.through) + 1).coerceAtLeast(0).toInt()
    return SpendingStats(
        count = expenses.size,
        perDay = if (observed == 0) 0 else net / observed,
        medianTicket = median(expenses.map(SpendingValue::amount)),
        noSpendDays = observed - expenses.map { it.entry.date }.distinct().size,
        largest = expenses.maxByOrNull(SpendingValue::amount),
    )
}

fun median(values: List<Long>): Long = if (values.isEmpty()) 0 else values.sorted().let {
    if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2
}

/**
 * Subscriptions and bills: one merchant, a steady rhythm and a steady price. A shop used at irregular
 * intervals or for changing amounts is a habit, not a bill, and stays out.
 */
fun recurring(ledger: List<SpendingValue>, today: LocalDate): List<Recurring> =
    ledger.filter(SpendingValue::isExpense).groupBy { merchantKey(it.entry.merchant) }
        .filterKeys { it !in placeholders }.values.mapNotNull { group ->
            val charges = group.groupBy { it.entry.date }.toSortedMap().entries.toList().takeLast(6)
                .map { (date, values) -> LocalDate.parse(date) to values.sumOf(SpendingValue::amount) }
            if (charges.size < 3) return@mapNotNull null
            val gaps = charges.zipWithNext { a, b -> ChronoUnit.DAYS.between(a.first, b.first) }
            val cadence = when {
                gaps.all { it in 24..38 } -> Cadence.MONTHLY
                gaps.all { it in 6..8 } && charges.size >= 4 -> Cadence.WEEKLY
                else -> return@mapNotNull null
            }
            val typical = median(charges.map { it.second })
            val tolerance = if (cadence == Cadence.MONTHLY) .25 else .10
            if (charges.any { abs(it.second - typical) > typical * tolerance }) return@mapNotNull null
            val latest = charges.last()
            val grace = if (cadence == Cadence.MONTHLY) 10L else 3L
            if (cadence.after(latest.first).plusDays(grace) < today) return@mapNotNull null
            Recurring(
                name = group.maxBy { it.entry.date }.entry.merchant,
                amount = latest.second, before = charges[charges.size - 2].second,
                cadence = cadence, last = latest.first, ids = group.mapTo(HashSet()) { it.entry.id },
            )
        }.sortedByDescending(Recurring::yearly)

/** Purchases far outside what the same category usually costs, judged on at least eight recent ones. */
private fun anomalies(ledger: List<SpendingValue>, period: SpendingPeriod): List<Anomaly> {
    val history = SpendingPeriod(period.end.minusDays(180), period.end)
    return ledger.filter { it.isExpense && it.entry.date in history }.groupBy { it.entry.category }.values
        .filter { it.size >= 8 }.flatMap { group ->
            val sorted = group.map(SpendingValue::amount).sorted()
            val typical = median(sorted)
            val low = sorted[sorted.size / 4]
            val high = sorted[sorted.size * 3 / 4]
            val limit = maxOf(typical * 3, high + 3 * (high - low))
            group.filter { it.entry.date in period && it.amount > limit }.map { Anomaly(it.entry, it.amount, typical) }
        }.sortedByDescending(Anomaly::ratio)
}

/** Average per weekday across whole weeks, leaving out bills and one-off purchases that would drown the habit. */
private fun weekdays(ledger: List<SpendingValue>, through: LocalDate, first: LocalDate?, skip: Set<String>): Map<DayOfWeek, Long> {
    val weeks = first?.let { ((ChronoUnit.DAYS.between(it, through) + 1) / 7).coerceAtMost(8) } ?: 0
    if (weeks < 4) return emptyMap()
    val totals = ledger.filter {
        it.isExpense && it.entry.id !in skip && it.entry.date in SpendingPeriod(through.minusDays(weeks * 7 - 1), through)
    }.groupBy { LocalDate.parse(it.entry.date).dayOfWeek }.mapValues { (_, values) -> values.sumOf(SpendingValue::amount) }
    return DayOfWeek.entries.associateWith { (totals[it] ?: 0) / weeks }
}

/**
 * Month-end estimate = spent so far + bills still due + the typical week for the days left.
 * The median week keeps one big purchase from being projected onto the rest of the month; the
 * quietest and busiest recent weeks give the range.
 */
private fun forecast(
    ledger: List<SpendingValue>, bills: List<Recurring>, billIds: Set<String>, spent: Long,
    today: LocalDate, first: LocalDate?,
): Forecast? {
    val end = YearMonth.from(today).atEndOfMonth()
    val left = ChronoUnit.DAYS.between(today, end)
    if (first == null || left == 0L) return null
    val weeks = (0L until 4L).map { today.minusDays(7 * it + 7) to today.minusDays(7 * it + 1) }
        .takeWhile { (start, _) -> start >= first }
        .map { (start, stop) ->
            ledger.filter { it.entry.id !in billIds && it.entry.date in SpendingPeriod(start, stop) }
                .sumOf(SpendingValue::amount).coerceAtLeast(0)
        }
    if (weeks.size < 2) return null
    val due = bills.sumOf { bill ->
        generateSequence(bill.next) { bill.cadence.after(it) }.takeWhile { it <= end }.count() * bill.amount
    }
    fun rest(week: Long) = week * left / 7
    return Forecast(
        spent, due, rest(median(weeks)),
        low = spent + due + rest(weeks.min()), high = spent + due + rest(weeks.max()), weeks = weeks.size,
    )
}

enum class Tone { GOOD, WATCH, INFO }
data class Insight(
    val tone: Tone, val title: String, val detail: String,
    val category: String? = null, val entryId: String? = null, val merchant: String? = null,
)

fun changePercent(now: Long, before: Long): Int? =
    if (before <= 0) null else ((now - before) * 100.0 / before).roundToInt()

/** Plain sentences, most useful first. Every claim carries the number it rests on. */
fun insights(data: Analysis, budget: BudgetStatus? = null): List<Insight> = buildList {
    fun money(amount: Long) = moneyText(amount, data.currency)
    val forecast = data.forecast
    if (budget != null && forecast != null && !budget.over) {
        val gap = forecast.total - budget.goal.amount
        if (gap > 0) add(Insight(Tone.WATCH, "Có thể vượt hạn mức ${money(gap)}",
            "Theo nhịp hiện tại, cuối tháng khoảng ${money(forecast.total)}. Giữ dưới ${money(budget.allowance)} mỗi ngày để về đích."))
        else add(Insight(Tone.GOOD, "Đang đi đúng hạn mức",
            "Theo nhịp hiện tại, cuối tháng khoảng ${money(forecast.total)}, còn dư ${money(-gap)}."))
    }
    if (budget?.over == true) add(Insight(Tone.WATCH, "Đã vượt hạn mức ${money(-budget.remaining)}",
        "Còn ${budget.daysLeft} ngày trong tháng. Xem danh mục nào còn có thể giảm."))

    // Bills describe the present, so they stay out of a look back at an earlier month.
    val bills = if (data.window.current) data.recurring else emptyList()
    bills.filter { it.increase > it.before / 20 }.forEach {
        add(Insight(Tone.WATCH, "${it.name} vừa tăng giá",
            "Từ ${money(it.before)} lên ${money(it.amount)}, thêm khoảng ${money(it.increase * it.cadence.perYear)} mỗi năm.",
            merchant = it.name))
    }
    val change = data.change
    val percent = data.previousNet?.let { changePercent(data.net, it) }
    if (change != null && percent != null && abs(percent) >= 10) {
        val driver = data.drivers.firstOrNull { (it.amount - (it.previous ?: 0) > 0) == (change > 0) }
        val cause = driver?.let {
            val part = abs(it.amount - (it.previous ?: 0))
            " ${it.label} ${if (change > 0) "tăng" else "giảm"} nhiều nhất: ${money(part)}."
        }.orEmpty()
        add(Insight(if (change > 0) Tone.WATCH else Tone.GOOD,
            "Chi ${if (change > 0) "nhiều" else "ít"} hơn ${abs(percent)}% so với ${data.window.previousLabel}",
            "Chênh ${money(abs(change))}.$cause", category = driver?.label))
    }
    data.anomalies.take(2).forEach {
        add(Insight(Tone.INFO, "${it.entry.merchant}: khoản lớn khác thường",
            "${money(it.amount)}, gấp ${it.ratio.roundToInt()} lần mức thường thấy ở ${it.entry.category} (${money(it.typical)}).",
            entryId = it.entry.id))
    }
    bills.filter { it.next in data.window.today..data.window.today.plusDays(7) }.minByOrNull(Recurring::next)?.let {
        add(Insight(Tone.INFO, "Sắp đến hạn: ${it.name}",
            "Khoảng ${money(it.amount)} vào ${displayDate(it.next.toString())}.", merchant = it.name))
    }
    val everyday = data.weekdays.values.sum() / 7
    data.weekdays.maxByOrNull { it.value }?.takeIf { everyday > 0 && it.value * 2 >= everyday * 3 }?.let { (day, average) ->
        add(Insight(Tone.INFO, "${weekdayName(day)} là ngày tốn nhất",
            "Trung bình ${money(average)}, so với ${money(everyday)} của một ngày bất kỳ."))
    }
    data.merchants.filter { it.count >= 5 && it.amount / it.count <= data.stats.medianTicket }.maxByOrNull(MerchantSpending::amount)?.let {
        add(Insight(Tone.INFO, "${it.name}: nhỏ mà nhiều lần",
            "${it.count} lần, mỗi lần khoảng ${money(it.amount / it.count)}, cộng lại ${money(it.amount)}.", merchant = it.name))
    }
    data.categories.firstOrNull { it.label == OTHER }?.takeIf { it.amount * 5 >= data.charts.expenses }?.let {
        add(Insight(Tone.INFO, "Nhiều khoản chưa phân loại",
            "“$OTHER” đang giữ ${money(it.amount)}. Phân loại lại để các con số bên dưới đúng hơn.", category = OTHER))
    }
}

val Window.previousLabel: String
    get() = when (range) {
        DashboardRange.WEEK -> "7 ngày trước đó"
        DashboardRange.MONTH -> if (current) "cùng kỳ tháng trước" else "tháng trước đó"
        DashboardRange.YEAR -> if (current) "cùng kỳ năm trước" else "năm trước đó"
    }

fun weekdayName(day: DayOfWeek): String = if (day == DayOfWeek.SUNDAY) "Chủ nhật" else
    "Thứ " + listOf("Hai", "Ba", "Tư", "Năm", "Sáu", "Bảy")[day.ordinal]
