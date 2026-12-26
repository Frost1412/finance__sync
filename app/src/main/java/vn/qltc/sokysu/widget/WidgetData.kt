package vn.qltc.sokysu.widget

import androidx.compose.ui.graphics.Color
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.CARD_DUE_PREFIX
import vn.qltc.sokysu.data.CATEGORY_PREF
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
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

/** The ledger as read for one redraw. Each part is only worked out when a placed widget asks for it. */
internal class WidgetData(
    private val entries: List<Entry>, val cards: List<WalletCard>, private val topups: List<Topup>, goals: List<Goal>, checks: List<String>,
    private val exchange: Exchange, val savings: List<Saving>, val prefs: List<Preference>,
    val today: LocalDate, val s: AppStrings, val hidden: Boolean,
) {
    val view by lazy { overviewOf(entries, cards, goals, checks, today, s, exchange) }
    val index by lazy { LedgerIndex(entries, cards, topups, today, exchange) }
    val recent by lazy { entries.filter(Entry::active).take(LINES) }

    /** This month's own spending, converted only if every part of it can be. */
    val month: List<SpendingValue> by lazy {
        val period = dashboardPeriods(today, DashboardRange.MONTH)
        val rows = spendingValues(entries, own = true).filter { it.entry.date >= period.first().start.toString() && it.entry.date <= today.toString() }
        view.exchange.allOrOwn(rows, view.currency)
    }
    val income: Long by lazy {
        val start = today.withDayOfMonth(1).toString()
        view.exchange.allOrOwn(received(entries, Kind.INCOME).filter { it.entry.date >= start && it.entry.date <= today.toString() }, view.currency)
            .sumOf(SpendingValue::amount)
    }
    val charts by lazy { dashboardCharts(month, cards, dashboardPeriods(today, DashboardRange.MONTH), view.currency) }

    val ahead by lazy {
        val rules = prefs.filter { it.name.startsWith(CARD_DUE_PREFIX) }
            .mapNotNull { pref -> decodeDueRule(pref.value)?.let { pref.name.removePrefix(CARD_DUE_PREFIX) to it } }.toMap()
        upcoming(entries, cards, rules, today, AHEAD)
    }

    /** What the user files most, then the rest of the offered ones. "Khác" says nothing, so it gets no button. */
    val shortcuts: List<String> by lazy {
        val offered = decodeCategories(prefs.firstOrNull { it.name == CATEGORY_PREF }?.value).options(income = false) - OTHER
        val since = today.minusDays(60).toString()
        val used = entries.filter { it.active && it.effectiveKind == Kind.EXPENSE && it.date >= since }.groupingBy(Entry::category).eachCount()
        offered.sortedByDescending { used[it] ?: 0 }.take(8)
    }

    fun money(amount: Long, currency: String, sign: String = ""): Amount =
        if (hidden) Amount(MASK, MASK)
        else Amount(sign + moneyText(amount, currency), "$sign${compactMoney(amount, currency)} $currency".replace(' ', '\u00a0'), sign + briefMoney(amount, currency))

    companion object {
        const val LINES = 8
        /** Far enough to see the next round of monthly bills. */
        const val AHEAD = 31L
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
    val rows = data.charts.categories
    val largest = rows.firstOrNull()?.amount ?: 1
    val approx = if (data.month.any { it.entry.currency != data.view.currency }) APPROX else ""
    return ListFace(
        s.pick("TIỀN ĐI ĐÂU THÁNG NÀY", "WHERE IT GOES THIS MONTH"), s.pick("THÁNG NÀY", "THIS MONTH"),
        data.money(data.charts.net, data.view.currency, approx).takeIf { rows.isNotEmpty() && data.charts.net >= 0 },
        rows.map {
            RowFace(s.categoryLabel(it.label), data.money(it.amount, data.view.currency, approx), dot = if (it.label == OTHER) Muted else Jade,
                progress = (it.amount.toDouble() / largest).toFloat())
        },
        s.pick("Tháng này chưa chi khoản nào", "Nothing spent this month yet"), WidgetAction.ANALYSIS,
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
        s.pick("Chưa có thẻ nào. Chạm để thêm.", "No cards yet. Tap to add one."), WidgetAction.CARDS,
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
        s.pick("Sổ còn trống", "The ledger is empty"), WidgetAction.JOURNAL, button = true,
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
        s.pick("Chưa có gì đến hạn trong 31 ngày tới", "Nothing due in the next 31 days"),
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
        s.pick("Chưa có mục tiêu. Chạm để đặt.", "No goal yet. Tap to set one."), WidgetAction.GOALS, JadeBright,
    )
}

/** [days] holds the whole month; days ahead are zero. */
internal data class MonthFace(val title: String, val figure: Amount, val detail: String, val days: List<Long>, val today: Int)

internal fun monthFace(data: WidgetData): MonthFace {
    val s = data.s
    val unit = data.view.currency
    val approx = if (data.month.any { it.entry.currency != unit }) APPROX else ""
    val net = data.charts.net
    val left = data.view.others.month.keys.filter { code -> data.month.none { it.entry.currency == code } }
    return MonthFace(
        s.pick("THÁNG ${data.today.monthValue} ĐÃ CHI", "SPENT THIS MONTH"), data.money(net, unit, approx),
        when {
            data.hidden -> s.pick("Đang ẩn số tiền", "Amounts are hidden")
            // A figure that leaves money out has to say so first.
            left.isNotEmpty() -> left.joinToString().let { s.pick("Chưa tính $it", "Not counting $it") }
            data.income > 0 -> moneyText(data.income, unit).let { s.pick("Tiền vào $it", "Money in $it") }
            else -> moneyText(net / data.today.dayOfMonth, unit).let { s.pick("Trung bình $it mỗi ngày", "$it a day on average") }
        },
        data.charts.timeline.map { it.amount.coerceAtLeast(0) }, data.today.dayOfMonth,
    )
}
