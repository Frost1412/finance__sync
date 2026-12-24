package vn.qltc.sokysu.data

import java.time.LocalDate
import java.time.YearMonth

/**
 * The streak rewards closing the books, never spending: a day without expenses counts exactly like a
 * busy one, and an imported Apple Pay charge does not extend it on its own.
 */
data class Streak(
    val current: Int, val best: Int, val closedToday: Boolean, val week: List<Pair<LocalDate, Boolean>>,
    val canRepairYesterday: Boolean,
) {
    val milestone get() = milestones.firstOrNull { it > current } ?: ((current / 100 + 1) * 100)
}

private val milestones = listOf(3, 7, 14, 30, 60, 100)

fun streak(checks: Collection<String>, today: LocalDate): Streak {
    val days = checks.map(LocalDate::parse).filterTo(HashSet()) { it <= today }
    fun runEndingAt(day: LocalDate) = generateSequence(day) { it.minusDays(1) }.takeWhile { it in days }.count()
    val closed = today in days
    return Streak(
        current = runEndingAt(if (closed) today else today.minusDays(1)),
        best = days.filter { it.plusDays(1) !in days }.maxOfOrNull(::runEndingAt) ?: 0,
        closedToday = closed,
        week = (6L downTo 0L).map { today.minusDays(it) }.map { it to (it in days) },
        canRepairYesterday = days.isNotEmpty() && today.minusDays(1) !in days && days.any { it < today.minusDays(1) },
    )
}

data class BudgetStatus(
    val goal: Goal, val spent: Long, val spentToday: Long, val daysLeft: Int,
    /** What today may cost if the rest of the month is to stay even. */
    val allowance: Long,
    val elapsed: Float,
) {
    val remaining get() = goal.amount - spent
    val leftToday get() = allowance - spentToday
    val over get() = remaining < 0
    val used get() = (spent.toDouble() / goal.amount).toFloat()
    /** Ahead of the calendar by more than a tenth of the month. */
    val tight get() = !over && used > elapsed + .1f
}

/** [values] must already be in the goal's currency; category goals narrow them down here. */
fun budgetStatus(goal: Goal, values: List<SpendingValue>, today: LocalDate): BudgetStatus {
    val month = YearMonth.from(today)
    val rows = values.filter {
        it.entry.currency == goal.currency && (goal.overall || it.entry.category == goal.category) &&
            it.entry.date in SpendingPeriod(month.atDay(1), today)
    }
    val spent = rows.sumOf(SpendingValue::amount)
    val todays = rows.filter { it.entry.date == today.toString() }.sumOf(SpendingValue::amount)
    val daysLeft = month.lengthOfMonth() - today.dayOfMonth + 1
    return BudgetStatus(
        goal, spent, todays, daysLeft,
        allowance = (goal.amount - (spent - todays)).coerceAtLeast(0) / daysLeft,
        elapsed = today.dayOfMonth.toFloat() / month.lengthOfMonth(),
    )
}

/** Median of the last three full months, or null until one full month is on record. */
fun usualMonth(values: List<SpendingValue>, currency: String, category: String, today: LocalDate): Long? {
    val rows = values.filter { it.entry.currency == currency }
    val first = rows.minOfOrNull { it.entry.date } ?: return null
    val totals = (1L..3L).map { YearMonth.from(today).minusMonths(it) }
        .filter { first <= it.atDay(4).toString() }
        .map { month ->
            rows.filter {
                (category.isEmpty() || it.entry.category == category) &&
                    it.entry.date in SpendingPeriod(month.atDay(1), month.atEndOfMonth())
            }.sumOf(SpendingValue::amount)
        }
    return median(totals).takeIf { totals.isNotEmpty() && it > 0 }
}

/** Three levels below the usual month, rounded down to figures a person would pick. */
fun challenges(usual: Long, currency: String): List<Long> =
    listOf(95, 90, 80).map { percent ->
        val target = usual / 100 * percent + usual % 100 * percent / 100
        var step = 1L
        repeat(fractionDigits(currency)) { step *= 10 }
        while (target / step >= 100) step *= 10
        while (step > 1 && target / step < 10) step /= 10
        target / step * step
    }

enum class Question { CATEGORY, CARD }
data class Review(val entry: Entry, val question: Question) {
    val key get() = "$question:${entry.id}"
}

/** Open questions since the last closed day, one per step. Older gaps stay reachable in the journal. */
fun reviews(entries: List<Entry>, cards: List<WalletCard>, checks: Collection<String>, day: LocalDate): List<Review> {
    val last = checks.filter { it < day.toString() }.maxOrNull()?.let { LocalDate.parse(it).plusDays(1) } ?: day
    val period = SpendingPeriod(maxOf(last, day.minusDays(6)), day)
    return entries.filter { it.active && it.effectiveKind == Kind.EXPENSE && it.date in period }.flatMap { entry ->
        buildList {
            if (entry.category == OTHER) add(Review(entry, Question.CATEGORY))
            if (needsCard(entry, cards) && cards.any { it.currency == entry.currency }) add(Review(entry, Question.CARD))
        }
    }
}

fun needsCard(entry: Entry, cards: List<WalletCard>): Boolean =
    payMethod(entry) == null && resolveCard(entry, cards) == null

/** The same source as before, else the latest kind of income, else a salary. */
fun suggestIncomeCategory(source: String, entries: List<Entry>): String {
    val key = merchantKey(source)
    val past = entries.filter { it.active && it.effectiveKind == Kind.INCOME }
    return (past.filter { source.isNotBlank() && merchantKey(it.merchant) == key }.ifEmpty { past })
        .maxByOrNull { it.date + it.time }?.category ?: incomeCategories.first()
}

/** What this merchant was filed under last time; keywords only for merchants never seen before. */
fun suggestCategory(merchant: String, entries: List<Entry>): String {
    if (merchant.isBlank()) return OTHER
    val key = merchantKey(merchant)
    return entries.filter { it.active && it.effectiveKind == Kind.EXPENSE && it.category != OTHER && merchantKey(it.merchant) == key }
        .maxByOrNull { it.date + it.time }?.category ?: categorize(merchant)
}

/** Latest entry of each merchant visited at least twice in two months, most frequent first. */
fun frequentEntries(entries: List<Entry>, today: LocalDate, limit: Int = 6): List<Entry> {
    val period = SpendingPeriod(today.minusDays(60), today)
    return entries.filter { it.active && it.effectiveKind == Kind.EXPENSE && it.date in period }
        .groupBy { merchantKey(it.merchant) to it.currency }.values.filter { it.size >= 2 }
        .sortedWith(compareByDescending<List<Entry>> { it.size }.thenByDescending { group -> group.maxOf(Entry::date) })
        .take(limit).map { group -> group.maxBy { it.date + it.time } }
}

/** The currency used most in the last three months leads; the rest stay one tap away. */
fun currenciesByUse(entries: List<Entry>, today: LocalDate): List<String> {
    val since = today.minusDays(90).toString()
    return entries.filter { it.active && it.effectiveKind != Kind.TOPUP }.groupBy(Entry::currency).entries
        .sortedWith(compareByDescending<Map.Entry<String, List<Entry>>> { (_, rows) -> rows.count { it.date >= since } }
            .thenByDescending { it.value.size }.thenBy { it.key })
        .map { it.key }
}

/** Everything the first screen says, always counted as the user's own share. */
data class Overview(
    val currency: String, val spentToday: Long, val spentMonth: Long, val budget: BudgetStatus?,
    val categoryBudgets: List<BudgetStatus>, val otherBudgets: List<BudgetStatus>, val streak: Streak, val insights: List<Insight>,
    val frequent: List<Entry>, val currencies: List<String>,
)

fun overviewOf(
    entries: List<Entry>, cards: List<WalletCard>, goals: List<Goal>, checks: List<String>, today: LocalDate,
    wording: Wording = VietnameseWording,
): Overview {
    val currencies = currenciesByUse(entries, today)
    val currency = currencies.firstOrNull() ?: goals.firstOrNull()?.currency ?: defaultCurrency
    val values = spendingValues(entries, own = true)
    val month = analyze(entries, cards, windowOf(DashboardRange.MONTH, today), currency, own = true)
    val budget = goals.firstOrNull { it.overall && it.currency == currency }?.let { budgetStatus(it, values, today) }
    return Overview(
        currency = currency,
        spentToday = values.filter { it.entry.currency == currency && it.entry.date == today.toString() }.sumOf(SpendingValue::amount),
        spentMonth = month.net, budget = budget,
        categoryBudgets = goals.filter { !it.overall }.map { budgetStatus(it, values, today) }.sortedByDescending(BudgetStatus::used),
        otherBudgets = goals.filter { it.overall && it.currency != currency }.map { budgetStatus(it, values, today) },
        streak = streak(checks, today), insights = insights(month, budget, wording),
        frequent = frequentEntries(entries, today), currencies = currencies,
    )
}
