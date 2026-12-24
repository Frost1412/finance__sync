package vn.qltc.sokysu.ui

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.SpendingValue
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.received
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.totals

/** True on a page whose figures rest on exchange rates; every amount there, charts included, has to say so. */
val LocalApprox = compositionLocalOf { false }

@Composable
fun amountText(amount: Long, currency: String, sign: String = ""): String =
    (if (LocalApprox.current) APPROX else "") + sign + moneyText(amount, currency)

/** The same for places that cannot read a composition local themselves, such as semantics. */
@Composable
fun moneyFormat(): (Long, String) -> String = LocalApprox.current.let { approx ->
    { amount, currency -> (if (approx) APPROX else "") + moneyText(amount, currency) }
}

fun topupNote(topups: Map<String, Long>, s: AppStrings): String = amountsText(topups).let {
    s.pick("Nạp thẻ $it: tiền của bạn chuyển chỗ, không tính là thu hay chi.", "Card top-ups of $it: your own money moving, neither in nor out.")
}

/** Money in, money out, refunds and top-ups under their own names; one line per currency, then one estimate across them. */
@Composable
fun MoneySummary(entries: List<Entry>, all: List<Entry>, own: Boolean, exchange: Exchange, size: Int = 28) =
    MoneySummary(remember(entries, all, own) { moneyRows(entries, all, own) }, own, exchange, size)

/** Sorted by direction once, away from the main thread where the list may be long. */
class MoneyRows(val earned: List<SpendingValue>, val spent: List<SpendingValue>, val refunds: List<SpendingValue>, val topups: Map<String, Long>)

fun moneyRows(entries: List<Entry>, all: List<Entry>, own: Boolean): MoneyRows {
    val spent = spendingValues(entries, own, all)
    return MoneyRows(
        received(entries, Kind.INCOME), spent,
        spent.filter { it.entry.effectiveKind == Kind.REFUND }.map { it.copy(amount = -it.amount) }, totals(received(entries, Kind.TOPUP)),
    )
}

@Composable
fun MoneySummary(rows: MoneyRows, own: Boolean, exchange: Exchange, size: Int = 28) {
    val s = LocalStrings.current
    val (earned, spent, refunds) = Triple(rows.earned, rows.spent, rows.refunds)
    val topups = rows.topups
    if (earned.isNotEmpty()) Amounts(s.kindTitle(Kind.INCOME), JadeBright, "+", earned, exchange, size)
    if (refunds.isNotEmpty() && refunds.size == spent.size) Amounts(s.kindTitle(Kind.REFUND), JadeBright, "+", refunds, exchange, size)
    else if (spent.isNotEmpty() || earned.isEmpty() && topups.isEmpty()) {
        Amounts(s.pick("Tiền ra", "Money out") + " · " + if (own) s.myShare else s.totalBill, Antique, "", spent, exchange, size)
        if (refunds.isNotEmpty()) Quiet(amountsText(totals(refunds)).let { s.pick("Đã trừ $it hoàn tiền.", "After $it in refunds.") })
    }
    if (topups.isNotEmpty()) Quiet(topupNote(topups, s))
}

@Composable
private fun Amounts(title: String, color: Color, sign: String, values: List<SpendingValue>, exchange: Exchange, size: Int) {
    val s = LocalStrings.current
    val sums = totals(values).toSortedMap()
    Caption(title.uppercase(), color)
    if (sums.isEmpty()) Figure(moneyText(0, exchange.report), size = size)
    sums.forEach { (currency, amount) -> Figure(sign + moneyText(amount, currency), size = size) }
    if (sums.size > 1) exchange.total(values, exchange.report)?.let {
        val total = APPROX + sign + moneyText(it, exchange.report)
        Text(s.pick("Cộng lại $total theo tỷ giá bạn nhập", "$total in total at your rates"), color = Paper, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
    }
}

/** What moved on one card this month. The bank settles whole bills, so nothing is reduced to the user's share here. */
fun LazyListScope.cardMonth(card: WalletCard, rows: List<Entry>, today: LocalDate, s: AppStrings) {
    val month = YearMonth.from(today).toString()
    val sums = rows.filter { it.active && it.currency == card.currency && it.date.startsWith(month) }
        .groupBy(Entry::effectiveKind).mapValues { (_, entries) -> entries.sumOf(Entry::amount) }
    if (sums.isNotEmpty()) item("card-month") {
        LedgerPanel(accent = cardColor(card)) {
            Headline(s.pick("Tháng này trên thẻ", "On this card this month"), size = 22)
            sums.toSortedMap().forEach { (kind, amount) ->
                DataRow(s.kindTitle(kind), when (kind) {
                    Kind.EXPENSE -> s.pick("Tính cả hóa đơn", "Whole bills")
                    Kind.REFUND -> s.pick("Giảm số đã chi", "Lowers what was spent")
                    Kind.TOPUP -> s.pick("Tiền của bạn chuyển vào thẻ, không phải thu nhập", "Your own money moved here, not income")
                    else -> null
                }, (if (kind == Kind.EXPENSE) "−" else "+") + moneyText(amount, card.currency))
            }
        }
    }
}
