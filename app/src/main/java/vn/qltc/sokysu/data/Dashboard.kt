package vn.qltc.sokysu.data

import java.time.LocalDate
import java.time.YearMonth

enum class DashboardRange { WEEK, MONTH, YEAR }

data class SpendingPeriod(val start: LocalDate, val end: LocalDate) {
    private val firstDate = start.toString()
    private val lastDate = end.toString()

    operator fun contains(date: String): Boolean = date >= firstDate && date <= lastDate
}

data class SpendingPoint(val period: SpendingPeriod, val amount: Long, val count: Int)
data class CategorySpending(val label: String, val amount: Long)
data class PaymentSpending(val key: String, val label: String, val amount: Long, val card: WalletCard?)

data class DashboardCharts(
    val timeline: List<SpendingPoint>,
    val categories: List<CategorySpending>,
    val payments: List<PaymentSpending>,
) {
    val net get() = timeline.sumOf(SpendingPoint::amount)
    val expenses get() = categories.sumOf(CategorySpending::amount)
}

/** Who paid, under the keys of [PaymentSpending]. */
fun payerKey(entry: Entry, cards: List<WalletCard>): String =
    resolveCard(entry, cards)?.let { "card:${it.id}" } ?: payMethod(entry)?.id ?: UNKNOWN_PAYER

const val UNKNOWN_PAYER = "unknown"

/** One bar or calendar cell each: days for a week or a month, months for a year. */
fun dashboardPeriods(today: LocalDate, range: DashboardRange): List<SpendingPeriod> = when (range) {
    DashboardRange.WEEK -> (6L downTo 0L).map { today.minusDays(it) }.map { SpendingPeriod(it, it) }
    DashboardRange.MONTH -> {
        val month = YearMonth.from(today)
        (1..month.lengthOfMonth()).map { month.atDay(it) }.map { SpendingPeriod(it, it) }
    }
    DashboardRange.YEAR -> (1..12).map { YearMonth.of(today.year, it) }
        .map { SpendingPeriod(it.atDay(1), it.atEndOfMonth()) }
}

fun dashboardCharts(
    values: List<SpendingValue>,
    cards: List<WalletCard>,
    periods: List<SpendingPeriod>,
    currency: String,
): DashboardCharts {
    val span = SpendingPeriod(periods.first().start, periods.last().end)
    val rows = values.filter { it.currency == currency && it.entry.date in span }
    val timeline = periods.map { period ->
        val activity = rows.filter { it.entry.date in period }
        SpendingPoint(period, activity.sumOf(SpendingValue::amount), activity.size)
    }
    // Breakdowns use the expense side of the ledger so that every share stays nonnegative.
    val expenses = rows.filter(SpendingValue::isExpense)
    val categories = expenses.groupBy { it.entry.category }.map { (category, entries) ->
        CategorySpending(category, entries.sumOf(SpendingValue::amount))
    }.sortedByDescending(CategorySpending::amount)
    val payments = expenses.map { value ->
        val entry = value.entry
        val card = resolveCard(entry, cards)
        val method = payMethod(entry)
        when {
            card != null -> PaymentSpending("card:${card.id}", card.name, value.amount, card)
            method != null -> PaymentSpending(method.id, method.storedName, value.amount, null)
            else -> PaymentSpending(UNKNOWN_PAYER, "Thẻ chưa gán", value.amount, null)
        }
    }.groupBy(PaymentSpending::key).values.map { group ->
        group.first().copy(amount = group.sumOf(PaymentSpending::amount))
    }.sortedByDescending(PaymentSpending::amount)
    return DashboardCharts(timeline, categories, payments)
}
