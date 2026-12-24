package vn.qltc.sokysu.data

import java.time.LocalDate
import java.time.YearMonth

enum class DashboardRange(val label: String) {
    WEEK("7 ngày"), MONTH("Tháng này")
}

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

fun dashboardPeriods(today: LocalDate, range: DashboardRange): List<SpendingPeriod> = when (range) {
    DashboardRange.WEEK -> (6L downTo 0L).map { today.minusDays(it) }.map { SpendingPeriod(it, it) }
    DashboardRange.MONTH -> {
        val month = YearMonth.from(today)
        (1..month.lengthOfMonth() step 7).map { start ->
            SpendingPeriod(month.atDay(start), month.atDay(minOf(start + 6, month.lengthOfMonth())))
        }
    }
}

fun dashboardCharts(
    values: List<SpendingValue>,
    cards: List<WalletCard>,
    periods: List<SpendingPeriod>,
    currency: String,
): DashboardCharts {
    val rows = values.filter { value ->
        value.entry.currency == currency && periods.any { value.entry.date in it }
    }
    val timeline = periods.map { period ->
        val activity = rows.filter { it.entry.date in period }
        SpendingPoint(period, activity.sumOf(SpendingValue::amount), activity.size)
    }
    // Breakdowns use the expense side of the ledger so that every share stays nonnegative.
    val expenses = rows.filter { it.entry.effectiveKind == Kind.EXPENSE && it.amount > 0 }
    val categories = expenses.groupBy { it.entry.category }.map { (category, entries) ->
        CategorySpending(category, entries.sumOf(SpendingValue::amount))
    }.sortedByDescending(CategorySpending::amount)
    val payments = expenses.map { value ->
        val entry = value.entry
        val card = resolveCard(entry, cards)
        when {
            card != null -> PaymentSpending("card:${card.id}", card.name, value.amount, card)
            entry.cardId == CASH || entry.cardName == "Tiền mặt" ->
                PaymentSpending("cash", "Tiền mặt", value.amount, null)
            else -> PaymentSpending("unknown", "Thẻ chưa gán", value.amount, null)
        }
    }.groupBy(PaymentSpending::key).values.map { group ->
        group.first().copy(amount = group.sumOf(PaymentSpending::amount))
    }.sortedByDescending(PaymentSpending::amount)
    return DashboardCharts(timeline, categories, payments)
}
