package vn.qltc.sokysu.data

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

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
    /** Spending in other currencies this limit also watches, each in its own currency. */
    val foreign: Map<String, Long> = emptyMap(),
    /** What [foreign] adds to [spent]; zero while a rate is missing. */
    val converted: Long = 0,
    /** Currencies that still need a rate. Until then [foreign] is not counted at all. */
    val unpriced: List<String> = emptyList(),
    /** What this month may cost: the goal itself, or its share of the days left when the ledger began in this month. */
    val limit: Long = goal.amount,
    /** The day the ledger began, only while that shortens [limit]. */
    val since: LocalDate? = null,
) {
    val approx get() = foreign.isNotEmpty() && unpriced.isEmpty()
    /** A figure of this limit, marked once part of it was converted. */
    fun text(amount: Long): String = (if (approx) APPROX else "") + moneyText(amount, goal.currency)
    val remaining get() = limit - spent
    val leftToday get() = allowance - spentToday
    val over get() = remaining < 0
    val used get() = (spent.toDouble() / limit).toFloat()
    /** Ahead of the calendar by more than a tenth of the month. */
    val tight get() = !over && used > elapsed + .1f
}

/**
 * Pass the [values] this limit watches, see [watches]; category goals and the month narrow them down here.
 * [start] is the first day the ledger knows. What was spent earlier in that month is unknown, so a limit only gets
 * the share of the days from then on. Otherwise a month begun on the 25th would hand out thirty days of money in seven.
 */
fun budgetStatus(
    goal: Goal, values: List<SpendingValue>, today: LocalDate, exchange: Exchange = Exchange(), start: LocalDate = today.withDayOfMonth(1),
): BudgetStatus {
    val month = YearMonth.from(today)
    val since = start.takeIf { it > month.atDay(1) && it <= today }
    val covered = month.lengthOfMonth() - (since?.dayOfMonth ?: 1) + 1
    val limit = if (since == null) goal.amount else (goal.amount * covered / month.lengthOfMonth()).coerceAtLeast(1)
    val period = SpendingPeriod(month.atDay(1), today)
    val watched = values.filter { (goal.overall || it.entry.category == goal.category) && it.entry.date in period }
    val unpriced = exchange.unify(watched, goal.currency).filter { it.currency != goal.currency }.map { it.currency }.distinct()
    val rows = exchange.allOrOwn(watched, goal.currency)
    val spent = rows.sumOf(SpendingValue::amount)
    val todays = rows.filter { it.entry.date == today.toString() }.sumOf(SpendingValue::amount)
    val daysLeft = month.lengthOfMonth() - today.dayOfMonth + 1
    return BudgetStatus(
        goal, spent, todays, daysLeft,
        allowance = (limit - (spent - todays)).coerceAtLeast(0) / daysLeft,
        elapsed = (covered - daysLeft + 1).toFloat() / covered,
        foreign = totals(watched.filter { it.currency != goal.currency }).filterValues { it != 0L },
        converted = rows.filter { it.entry.currency != goal.currency }.sumOf(SpendingValue::amount),
        unpriced = unpriced.sorted(), limit = limit, since = since,
    )
}

/** The first day with anything on record; an empty ledger begins today. */
fun ledgerStart(entries: List<Entry>, today: LocalDate): LocalDate =
    entries.filter(Entry::active).minOfOrNull(Entry::date)?.let(LocalDate::parse)?.takeIf { it <= today } ?: today

/** Converted when every part has a rate, otherwise [to] alone: half a conversion would look like a full total. */
fun Exchange.allOrOwn(values: List<SpendingValue>, to: String): List<SpendingValue> =
    unify(values, to).takeIf { rows -> rows.all { it.currency == to } } ?: values.filter { it.currency == to }

/**
 * Money is watched by one limit only. A currency with a limit of its own stays there; the rest join the limit in
 * the [report] currency, or the only limit there is.
 */
fun watches(goal: Goal, goals: List<Goal>, report: String, currency: String): Boolean {
    if (currency == goal.currency) return true
    val others = goals.filter { it.category == goal.category && it.currency != goal.currency }
    return others.none { it.currency == currency } && (goal.currency == report || others.isEmpty())
}

/** Median of the last three full months, or null until one full month is on record. */
fun usualMonth(values: List<SpendingValue>, currency: String, category: String, today: LocalDate): Long? {
    val rows = values.filter { it.currency == currency }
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

/**
 * [percent] less than [usual], as round as it can be while it still is that much less. Rounding further
 * down could make two levels the same figure and none of them the percentage written beside it.
 */
fun lessThanUsual(usual: Long, percent: Int): Long {
    val target = usual * (100 - percent) / 100
    return generateSequence(1L) { it * 10 }.takeWhile { it <= target }.flatMap { sequenceOf(it, it * 2, it * 5) }
        .map { step -> (target + step / 2) / step * step }.lastOrNull { abs(it - target) * 200 < usual } ?: target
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
            if (needsCard(entry, cards) && cards.isNotEmpty()) add(Review(entry, Question.CARD))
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

/** Own spending outside the report currency; [converted] is this month's part in it, once every rate is known. */
data class OtherSpending(val today: Map<String, Long>, val month: Map<String, Long>, val converted: Long?)

/** Everything the first screen says, always counted as the user's own share. */
data class Overview(
    val currency: String, val spentToday: Long, val spentMonth: Long, val budget: BudgetStatus?,
    val categoryBudgets: List<BudgetStatus>, val otherBudgets: List<BudgetStatus>, val streak: Streak, val insights: List<Insight>,
    val frequent: List<Entry>, val currencies: List<String>,
    val others: OtherSpending, /** Always knows its report currency. */ val exchange: Exchange,
)

fun overviewOf(
    entries: List<Entry>, cards: List<WalletCard>, goals: List<Goal>, checks: List<String>, today: LocalDate,
    wording: Wording = VietnameseWording, exchange: Exchange = Exchange(),
): Overview {
    val currencies = currenciesByUse(entries, today)
    val currency = exchange.report.ifEmpty { currencies.firstOrNull() ?: goals.firstOrNull()?.currency ?: defaultCurrency }
    val values = spendingValues(entries, own = true)
    val window = windowOf(DashboardRange.MONTH, today)
    val start = ledgerStart(entries, today)
    fun status(goal: Goal) = budgetStatus(goal, values.filter { watches(goal, goals, currency, it.currency) }, today, exchange, start)
    val budget = goals.firstOrNull { it.overall && it.currency == currency }?.let(::status)
    // The notes judge the limit, so they look at the same money it does.
    val month = exchange.takeIf { it.rates.isNotEmpty() }
        ?.let { rates -> analyze(entries.filter { budget == null || watches(budget.goal, goals, currency, it.currency) }, cards, window, currency, own = true, rates) }
        ?.takeIf { it.leftOut.isEmpty() } ?: analyze(entries, cards, window, currency, own = true)
    val rows = values.filter { it.entry.date in window.period }
    val foreign = rows.filter { it.currency != currency }
    fun List<SpendingValue>.ofToday() = filter { it.entry.date == today.toString() }
    return Overview(
        currency = currency,
        spentToday = totals(rows.ofToday())[currency] ?: 0,
        spentMonth = totals(rows)[currency] ?: 0, budget = budget,
        categoryBudgets = goals.filter { !it.overall }.map(::status).sortedByDescending(BudgetStatus::used),
        otherBudgets = goals.filter { it.overall && it.currency != currency }.map(::status),
        streak = streak(checks, today), insights = insights(month, budget, wording),
        frequent = frequentEntries(entries, today), currencies = currencies,
        others = OtherSpending(
            totals(foreign.ofToday()).filterValues { it != 0L }, totals(foreign).filterValues { it != 0L }, exchange.total(foreign, currency),
        ),
        exchange = exchange.copy(report = currency),
    )
}
