package vn.qltc.sokysu.widget

import androidx.compose.ui.graphics.Color
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.CARD_DUE_PREFIX
import vn.qltc.sokysu.data.CATEGORY_PREF
import vn.qltc.sokysu.data.CategorySpending
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
import vn.qltc.sokysu.data.DashboardCharts
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.Preference
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.SpendingValue
import vn.qltc.sokysu.data.Topup
import vn.qltc.sokysu.data.UpcomingKind
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.allOrOwn
import vn.qltc.sokysu.data.compactMoney
import vn.qltc.sokysu.data.dashboardCharts
import vn.qltc.sokysu.data.dashboardPeriods
import vn.qltc.sokysu.data.decimal
import vn.qltc.sokysu.data.decodeCategories
import vn.qltc.sokysu.data.decodeDueRule
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.overviewOf
import vn.qltc.sokysu.data.received
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.upcoming
import vn.qltc.sokysu.ui.Antique
import vn.qltc.sokysu.ui.AntiqueBright
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.Jade
import vn.qltc.sokysu.ui.JadeBright
import vn.qltc.sokysu.ui.Muted
import vn.qltc.sokysu.ui.Paper
import vn.qltc.sokysu.ui.Rose
import vn.qltc.sokysu.ui.cardColor
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate

/** What was spent in one range, converted only if every part of it can be. */
internal class Spending(val values: List<SpendingValue>, val charts: DashboardCharts)

/** The ledger as read for one redraw. Each part is only worked out when a placed widget asks for it, and then once for all of them. */
private class Books(
    val entries: List<Entry>, val cards: List<WalletCard>, topups: List<Topup>, goals: List<Goal>, checks: List<String>,
    exchange: Exchange, val savings: List<Saving>, val prefs: List<Preference>, val today: LocalDate, val s: AppStrings, val hidden: Boolean,
) {
    val view by lazy { overviewOf(entries, cards, goals, checks, today, s, exchange) }
    val index by lazy { LedgerIndex(entries, cards, topups, today, exchange) }

    private val spendings = mutableMapOf<DashboardRange, Spending>()
    fun spending(range: DashboardRange) = spendings.getOrPut(range) {
        val period = dashboardPeriods(today, range)
        val rows = spendingValues(entries, own = true).filter { it.entry.date >= period.first().start.toString() && it.entry.date <= today.toString() }
        val values = view.exchange.allOrOwn(rows, view.currency)
        Spending(values, dashboardCharts(values, cards, period, view.currency))
    }
    val income: Long by lazy {
        val start = today.withDayOfMonth(1).toString()
        view.exchange.allOrOwn(received(entries, Kind.INCOME).filter { it.entry.date >= start && it.entry.date <= today.toString() }, view.currency)
            .sumOf(SpendingValue::amount)
    }

    val ahead by lazy {
        val rules = prefs.filter { it.name.startsWith(CARD_DUE_PREFIX) }
            .mapNotNull { pref -> decodeDueRule(pref.value)?.let { pref.name.removePrefix(CARD_DUE_PREFIX) to it } }.toMap()
        upcoming(entries, cards, rules, today, Ahead.entries.maxOf(Ahead::days))
    }

    /** What the user files most, then the rest of the offered ones. "Khác" says nothing, so it gets no button. */
    val often: List<String> by lazy {
        val offered = decodeCategories(prefs.firstOrNull { it.name == CATEGORY_PREF }?.value).options(income = false) - OTHER
        val since = today.minusDays(60).toString()
        val used = entries.filter { it.active && it.effectiveKind == Kind.EXPENSE && it.date >= since }.groupingBy(Entry::category).eachCount()
        offered.sortedByDescending { used[it] ?: 0 }
    }
}

/** The ledger as one widget shows it, with what was chosen in its [setup]. */
internal class WidgetData private constructor(private val books: Books, val setup: WidgetSetup) {
    constructor(
        entries: List<Entry>, cards: List<WalletCard>, topups: List<Topup>, goals: List<Goal>, checks: List<String>,
        exchange: Exchange, savings: List<Saving>, prefs: List<Preference>, today: LocalDate, s: AppStrings, hidden: Boolean,
    ) : this(Books(entries, cards, topups, goals, checks, exchange, savings, prefs, today, s, hidden), WidgetSetup())

    /** The same ledger for another widget. */
    fun with(setup: WidgetSetup) = WidgetData(books, setup)

    val today get() = books.today
    val s get() = books.s
    val prefs get() = books.prefs
    val view get() = books.view
    val index get() = books.index
    val income get() = books.income
    val hidden = when (setup.amounts) { Amounts.APP -> books.hidden; Amounts.SHOW -> false; Amounts.HIDE -> true }

    /** Everything there is to choose from; without these names it is what the widget shows. */
    val allCards get() = books.cards
    val allSavings get() = books.savings
    /** Those of the range the widget is set to as it lists them, then the others of this year. */
    val allCategories: List<String> by lazy { (books.spending(setup.range).charts.categories + books.spending(DashboardRange.YEAR).charts.categories).map(CategorySpending::label).distinct() }
    val allShortcuts get() = books.often

    val cards by lazy { setup.arrange(allCards, WalletCard::id) }
    val savings: List<Saving> by lazy {
        val chosen = setup.arrange(allSavings, Saving::id)
        // What is complete has nothing left to wait for.
        fun Saving.done() = saved >= target
        when (setup.goals) {
            GoalOrder.OWN -> chosen
            GoalOrder.NEAREST -> chosen.sortedWith(compareBy(Saving::done).thenByDescending { it.saved.toDouble() / it.target })
            GoalOrder.DUE -> chosen.sortedWith(compareBy(Saving::done).thenBy { it.due.ifEmpty { "9999" } })
        }
    }
    val recent by lazy {
        books.entries.asSequence().filter(Entry::active).filter {
            when (setup.flow) {
                Flow.ALL -> true
                Flow.OUT -> it.effectiveKind == Kind.EXPENSE
                Flow.IN -> it.effectiveKind == Kind.INCOME || it.effectiveKind == Kind.REFUND
            }
        }.take(LINES).toList()
    }

    /** This month's own spending. */
    val month get() = books.spending(DashboardRange.MONTH).values
    val charts get() = books.spending(DashboardRange.MONTH).charts
    /** That of the range the widget is set to, and the categories in it. */
    val spending get() = books.spending(setup.range)
    val categories by lazy { spending.charts.categories.filter { setup.shows(it.label) } }

    val ahead by lazy {
        val last = today.plusDays(setup.ahead.days)
        books.ahead.filter { it.date <= last && (when (it.kind) { UpcomingKind.BILL -> Part.BILL; UpcomingKind.DUE -> Part.DUE; UpcomingKind.STATEMENT -> Part.STATEMENT }) in setup }
    }
    val shortcuts: List<String> by lazy { (if (setup.shortcuts == Shortcuts.OWN) setup.arrange(allShortcuts) { it } else allShortcuts).take(8) }

    /** What the last drawing had room for, for the page on which it is set up. */
    val shown = mutableSetOf<Any>()

    fun money(amount: Long, currency: String, sign: String = ""): Amount =
        if (hidden) Amount(MASK, MASK)
        else Amount(sign + moneyText(amount, currency), "$sign${compactMoney(amount, currency)} $currency".replace(' ', '\u00a0'), sign + briefMoney(amount, currency))

    companion object {
        const val LINES = 8
    }
}

/** [short] is for columns too narrow for every digit; [brief] is the same in the block skin, which keeps the sign of the currency. */
internal data class Amount(val full: String, val short: String = full, val brief: String = short)

/** "1,8 tỷ ₫", and below ten thousand without cents: "96 €". */
private fun briefMoney(amount: Long, currency: String): String {
    val major = decimal(amount, currency)
    val number = if (major.abs() >= BigDecimal(10_000)) compactMoney(amount, currency) else NumberFormat.getNumberInstance(NumberStyle.current.locale)
        .apply { maximumFractionDigits = 0; roundingMode = RoundingMode.HALF_UP }.format(major)
    return "$number ${moneyText(amount, currency).takeLastWhile { it != ' ' && it != '\u00a0' }}".replace(' ', '\u00a0')
}

internal data class RowFace(
    val label: String, val value: Amount, val lead: String = "", val color: Color = Paper, val dot: Color? = null, val progress: Float? = null,
)

/** A titled list, the shape most widgets share. */
internal data class ListFace(
    val title: String, val shortTitle: String, val total: Amount?, val rows: List<RowFace>, val empty: String,
    val open: WidgetAction?, val color: Color = AntiqueBright, val button: Boolean = false,
)

internal fun categoriesFace(data: WidgetData): ListFace {
    val s = data.s
    val rows = data.categories
    val charts = data.spending.charts
    val largest = rows.firstOrNull()?.amount ?: 1
    val approx = if (data.spending.values.any { it.entry.currency != data.view.currency }) APPROX else ""
    val (title, short, empty) = when (data.setup.range) {
        DashboardRange.WEEK -> Triple(s.pick("TIỀN ĐI ĐÂU 7 NGÀY QUA", "WHERE IT WENT IN 7 DAYS"), s.pick("7 NGÀY QUA", "LAST 7 DAYS"), s.pick("7 ngày qua chưa chi khoản nào", "Nothing spent in the last 7 days"))
        DashboardRange.MONTH -> Triple(s.pick("TIỀN ĐI ĐÂU THÁNG NÀY", "WHERE IT GOES THIS MONTH"), s.pick("THÁNG NÀY", "THIS MONTH"), s.pick("Tháng này chưa chi khoản nào", "Nothing spent this month yet"))
        DashboardRange.YEAR -> Triple(s.pick("TIỀN ĐI ĐÂU NĂM NAY", "WHERE IT GOES THIS YEAR"), s.pick("NĂM NAY", "THIS YEAR"), s.pick("Năm nay chưa chi khoản nào", "Nothing spent this year yet"))
    }
    return ListFace(
        title, short, data.money(charts.net, data.view.currency, approx).takeIf { rows.isNotEmpty() && charts.net >= 0 && Part.TOTAL in data.setup },
        rows.map {
            RowFace(s.categoryLabel(it.label), data.money(it.amount, data.view.currency, approx), dot = if (it.label == OTHER) Muted else Jade,
                progress = (it.amount.toDouble() / largest).toFloat())
        },
        if (charts.categories.isEmpty()) empty else s.pick("Chưa chọn danh mục nào", "No category chosen"), WidgetAction.ANALYSIS,
    )
}

internal fun cardsFace(data: WidgetData): ListFace {
    val s = data.s
    return ListFace(
        s.pick("SỐ DƯ THẺ", "CARD BALANCES"), s.pick("THẺ", "CARDS"), null,
        data.cards.map { card ->
            val figure = data.index.book(card).figure
            RowFace(if (card.prepaid) card.name else s.pick("${card.name} · đã chi", "${card.name} · spent"), data.money(figure, card.currency),
                color = if (card.prepaid && figure < 0) Rose else Paper, dot = cardColor(card))
        },
        if (data.allCards.isEmpty()) s.pick("Chưa có thẻ nào. Chạm để thêm.", "No cards yet. Tap to add one.") else s.pick("Chưa chọn thẻ nào", "No card chosen"), WidgetAction.CARDS,
    )
}

internal fun recentFace(data: WidgetData): ListFace {
    val s = data.s
    return ListFace(
        s.pick("KHOẢN GẦN ĐÂY", "LATEST ENTRIES"), s.pick("GẦN ĐÂY", "LATEST"), null,
        data.recent.map { entry ->
            val gain = entry.effectiveKind == Kind.INCOME || entry.effectiveKind == Kind.REFUND
            val sign = if (gain) "+" else if (entry.effectiveKind == Kind.EXPENSE) "−" else ""
            RowFace(entry.merchant, data.money(entry.amount, entry.currency, sign),
                lead = if (entry.date == data.today.toString()) entry.time else displayDate(entry.date).take(5), color = if (gain) JadeBright else Paper)
        },
        when (data.setup.flow) {
            Flow.ALL -> s.pick("Sổ còn trống", "The ledger is empty")
            Flow.OUT -> s.pick("Chưa có khoản tiền ra nào", "No money out yet")
            Flow.IN -> s.pick("Chưa có khoản tiền vào nào", "No money in yet")
        }, WidgetAction.JOURNAL, button = true,
    )
}

internal fun upcomingFace(data: WidgetData): ListFace {
    val s = data.s
    val soon = data.today.plusDays(DUE_NOTICE_DAYS)
    return ListFace(
        s.pick("SẮP ĐẾN HẠN", "COMING UP"), s.pick("SẮP TỚI", "COMING UP"), null,
        data.ahead.map { item ->
            RowFace(
                when (item.kind) {
                    UpcomingKind.BILL -> item.name
                    UpcomingKind.DUE -> s.pick("Trả thẻ ${item.name}", "Pay ${item.name}")
                    UpcomingKind.STATEMENT -> s.pick("${item.name} chốt sao kê", "${item.name} statement")
                },
                item.amount?.let { data.money(it, item.currency) } ?: Amount(""), lead = displayDate(item.date.toString()).take(5),
                color = if (item.date <= soon && item.kind != UpcomingKind.STATEMENT) Rose else Paper,
            )
        },
        data.setup.ahead.days.let { s.pick("Chưa có gì đến hạn trong $it ngày tới", "Nothing due in the next $it days") },
        if (data.ahead.firstOrNull()?.cardId.isNullOrEmpty()) WidgetAction.ANALYSIS else WidgetAction.CARDS, Antique,
    )
}

internal fun savingsFace(data: WidgetData): ListFace {
    val s = data.s
    return ListFace(
        s.pick("ĐỂ DÀNH", "SAVINGS"), s.pick("ĐỂ DÀNH", "SAVINGS"), null,
        data.savings.map {
            RowFace(it.name, data.money(it.saved, it.currency), color = if (it.saved >= it.target) JadeBright else Paper,
                progress = (it.saved.toDouble() / it.target).coerceIn(0.0, 1.0).toFloat())
        },
        if (data.allSavings.isEmpty()) s.pick("Chưa có mục tiêu. Chạm để đặt.", "No goal yet. Tap to set one.") else s.pick("Chưa chọn khoản nào", "No goal chosen"), WidgetAction.GOALS, JadeBright,
    )
}

/** [days] holds the whole month; days ahead are zero. The number is [amount], and [alarm] says it is not a good one. */
internal data class MonthFace(val title: String, val shortTitle: String, val figure: Amount, val amount: Long, val detail: String, val days: List<Long>, val today: Int, val alarm: Boolean = false)

internal fun monthFace(data: WidgetData): MonthFace {
    val s = data.s
    val unit = data.view.currency
    val approx = if (data.month.any { it.entry.currency != unit }) APPROX else ""
    val net = data.charts.net
    val left = data.view.others.month.keys.filter { code -> data.month.none { it.entry.currency == code } }
    val number = data.setup.month
    val month = data.today.monthValue
    val amount = when (number) { MonthNumber.SPENT -> net; MonthNumber.INCOME -> data.income; MonthNumber.LEFT -> data.income - net }
    val average = moneyText(net / data.today.dayOfMonth, unit).let { s.pick("Trung bình $it mỗi ngày", "$it a day on average") }
    val (income, spent) = moneyText(data.income, unit) to approx + moneyText(net, unit)
    return MonthFace(
        when (number) {
            MonthNumber.SPENT -> s.pick("THÁNG $month ĐÃ CHI", "SPENT THIS MONTH")
            MonthNumber.INCOME -> s.pick("TIỀN VÀO THÁNG $month", "MONEY IN THIS MONTH")
            MonthNumber.LEFT -> s.pick("THÁNG $month CÒN LẠI", "LEFT OF THIS MONTH")
        },
        when (number) { MonthNumber.SPENT -> s.pick("THÁNG NÀY", "THIS MONTH"); MonthNumber.INCOME -> s.pick("TIỀN VÀO", "MONEY IN"); MonthNumber.LEFT -> s.pick("CÒN LẠI", "LEFT") },
        data.money(amount, unit, if (number == MonthNumber.INCOME) "" else approx), amount,
        when {
            data.hidden -> s.pick("Đang ẩn số tiền", "Amounts are hidden")
            // A figure that leaves money out has to say so first.
            left.isNotEmpty() -> left.joinToString().let { s.pick("Chưa tính $it", "Not counting $it") }
            data.setup.line == MonthLine.AVERAGE -> average
            number == MonthNumber.INCOME -> s.pick("Đã chi $spent", "Spent $spent")
            number == MonthNumber.LEFT -> s.pick("Vào $income · ra $spent", "In $income · out $spent")
            data.income > 0 -> s.pick("Tiền vào $income", "Money in $income")
            else -> average
        },
        data.charts.timeline.map { it.amount.coerceAtLeast(0) }, data.today.dayOfMonth, number == MonthNumber.LEFT && amount < 0,
    )
}
