package vn.qltc.sokysu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import vn.qltc.sokysu.ui.ef.Ef
import vn.qltc.sokysu.ui.ef.EfBar
import vn.qltc.sokysu.ui.ef.EfFixedText
import vn.qltc.sokysu.ui.ef.EfIcons
import vn.qltc.sokysu.ui.ef.EfSection
import vn.qltc.sokysu.ui.ef.EfSpace
import vn.qltc.sokysu.ui.ef.EfType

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

/** Sorted by direction once, away from the main thread where the list may be long. */
class MoneyRows(val earned: List<SpendingValue>, val spent: List<SpendingValue>, val refunds: List<SpendingValue>, val topups: Map<String, Long>)

fun moneyRows(entries: List<Entry>, all: List<Entry>, own: Boolean): MoneyRows {
    val spent = spendingValues(entries, own, all)
    return MoneyRows(
        received(entries, Kind.INCOME), spent,
        spent.filter { it.entry.effectiveKind == Kind.REFUND }.map { it.copy(amount = -it.amount) }, totals(received(entries, Kind.TOPUP)),
    )
}

/** Money of one kind as pairs of currency and amount: the estimate across all of them first if there is one, then each for itself. */
internal class MoneyPart(val kind: Kind, val figures: List<Pair<String, String>>, val estimated: Boolean) {
    val incoming get() = kind == Kind.INCOME || kind == Kind.REFUND

    fun title(own: Boolean, s: AppStrings) =
        if (kind == Kind.EXPENSE) s.pick("Tiền ra", "Money out") + " · " + (if (own) s.myPortionField else s.totalBill) else s.kindTitle(kind)
}

/** Money out first, then money in. Refunds count against money out unless there is nothing else; top-ups show up only on their own. */
internal fun moneyParts(rows: MoneyRows, exchange: Exchange): List<MoneyPart> = buildList {
    fun part(kind: Kind, values: List<SpendingValue>) {
        val sums = totals(values).toSortedMap().ifEmpty { mapOf(exchange.report to 0L) }
        val total = if (sums.size > 1) exchange.total(values, exchange.report) else null
        val sign = if (kind == Kind.EXPENSE) "" else "+"
        add(MoneyPart(
            kind, listOfNotNull(total?.let { exchange.report to APPROX + sign + moneyText(it, exchange.report) }) +
                sums.map { (currency, amount) -> currency to sign + moneyText(amount, currency) }, total != null,
        ))
    }
    if (rows.refunds.isNotEmpty() && rows.refunds.size == rows.spent.size) part(Kind.REFUND, rows.refunds)
    else if (rows.spent.isNotEmpty() || rows.earned.isEmpty() && rows.topups.isEmpty()) part(Kind.EXPENSE, rows.spent)
    if (rows.earned.isNotEmpty()) part(Kind.INCOME, rows.earned)
    if (isEmpty()) add(MoneyPart(Kind.TOPUP, rows.topups.map { (currency, amount) -> currency to moneyText(amount, currency) }, false))
}

/** What the figures of [parts] leave unsaid. */
internal fun moneyNotes(rows: MoneyRows, parts: List<MoneyPart>, s: AppStrings): List<String> = listOfNotNull(
    s.pick("Cộng lại theo tỷ giá bạn nhập.", "Added up at your rates.").takeIf { parts.any(MoneyPart::estimated) },
    amountsText(totals(rows.refunds)).takeIf { rows.refunds.isNotEmpty() && rows.refunds.size < rows.spent.size }
        ?.let { s.pick("Đã trừ $it hoàn tiền.", "After $it in refunds.") },
    rows.topups.takeIf { it.isNotEmpty() }?.let { topupNote(it, s) },
)

/** Money in, money out, refunds and top-ups under their own names; one line per currency, then one estimate across them. */
@Composable
fun MoneySummary(entries: List<Entry>, all: List<Entry>, own: Boolean, exchange: Exchange, size: Int = 28) =
    MoneySummary(remember(entries, all, own) { moneyRows(entries, all, own) }, own, exchange, size)

@Composable
fun MoneySummary(rows: MoneyRows, own: Boolean, exchange: Exchange, size: Int = 28) {
    val s = LocalStrings.current
    val parts = remember(rows, exchange) { moneyParts(rows, exchange) }
    // The first figure is what the page is about; the others stand back.
    val small = (size * .65f).dp
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(EfSpace.x1)) {
        parts.forEachIndexed { index, part ->
            val label = if (part.kind != Kind.EXPENSE) s.kindTitle(part.kind) else if (own) s.myShare else s.totalBill
            part.figures.forEachIndexed { at, (currency, text) ->
                SumLine(text, if (at == 0) label else currency, if (index + at == 0) size.dp else small, part.incoming)
            }
        }
        moneyNotes(rows, parts, s).forEach { Text(it, color = Ef.colors.textMuted, style = EfType.ui) }
    }
}

@Composable
private fun SumLine(amount: String, label: String, size: Dp, incoming: Boolean) = Row(
    Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$label: $amount" }, Arrangement.spacedBy(EfSpace.x3), Alignment.Bottom,
) {
    Box(Modifier.weight(1f)) { EfFixedText(amount, if (incoming) Ef.colors.successText else Ef.colors.text, size, size * 1.12f) }
    Text(label, color = Ef.colors.textMuted, style = EfType.ui, maxLines = 1)
}

/** What moved on one card this month. The bank settles whole bills, so nothing is reduced to the user's share here. */
fun LazyListScope.cardMonth(card: WalletCard, rows: List<Entry>, today: LocalDate, s: AppStrings) {
    val month = YearMonth.from(today).toString()
    val sums = rows.filter { it.active && it.currency == card.currency && it.date.startsWith(month) }
        .groupBy(Entry::effectiveKind).mapValues { (_, entries) -> entries.sumOf(Entry::amount) }
    if (sums.isNotEmpty()) item("card-month") {
        Column {
            EfSection(s.pick("Tháng này trên thẻ", "On this card this month"))
            Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                sums.toSortedMap().forEach { (kind, amount) ->
                    EfBar(s.kindTitle(kind), icon = if (kind == Kind.EXPENSE) EfIcons.ArrowUp else EfIcons.ArrowDown, amount = moneyText(amount, card.currency))
                }
            }
            sums.keys.sorted().mapNotNull { kind ->
                when (kind) {
                    Kind.EXPENSE -> s.pick("Chi tiêu tính cả hóa đơn, chưa trừ phần của người khác.", "Expenses count whole bills, other people's shares included.")
                    Kind.REFUND -> s.pick("Hoàn tiền giảm số đã chi.", "Refunds lower what was spent.")
                    Kind.TOPUP -> s.pick("Tiền nạp là tiền của bạn chuyển vào thẻ, không phải thu nhập.", "Top-ups are your own money moved here, not income.")
                    else -> null
                }
            }.takeIf { it.isNotEmpty() }?.let {
                Text(it.joinToString(" "), Modifier.padding(top = 10.dp), color = Ef.colors.textMuted, style = EfType.ui)
            }
        }
    }
}
