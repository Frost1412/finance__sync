package vn.qltc.sokysu.data

import java.time.YearMonth

/** One currency of a monthly report. Spending is the user's own share after refunds, as everywhere else. */
data class ReportSection(
    val currency: String, val income: Long, val spent: Long, val refunds: Long, val topups: Long, val categories: List<CategorySpending>,
) {
    val left get() = income - spent
}

data class MonthReport(val month: YearMonth, val sections: List<ReportSection>, val rows: List<Entry>)

/** Every currency stays on its own: a printed report should not depend on the rate of the day it was made. */
fun monthReport(entries: List<Entry>, month: YearMonth): MonthReport {
    val period = SpendingPeriod(month.atDay(1), month.atEndOfMonth())
    val rows = entries.filter { it.active && it.date in period }
    val spent = spendingValues(rows, own = true, allEntries = entries)
    val earned = totals(received(rows, Kind.INCOME))
    val topups = totals(received(rows, Kind.TOPUP))
    return MonthReport(
        month,
        rows.groupingBy(Entry::currency).eachCount().entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { (currency, _) ->
            val values = spent.filter { it.currency == currency }
            ReportSection(
                currency, earned[currency] ?: 0, values.sumOf(SpendingValue::amount), -values.filter { it.amount < 0 }.sumOf(SpendingValue::amount), topups[currency] ?: 0,
                values.filter(SpendingValue::isExpense).groupBy { it.entry.category }
                    .map { (label, list) -> CategorySpending(label, list.sumOf(SpendingValue::amount)) }.sortedByDescending(CategorySpending::amount),
            )
        },
        rows.sortedWith(compareBy(Entry::date, Entry::time, Entry::id)),
    )
}
