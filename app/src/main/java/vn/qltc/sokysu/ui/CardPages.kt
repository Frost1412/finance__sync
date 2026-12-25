package vn.qltc.sokysu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.util.Currency
import kotlin.math.abs
import vn.qltc.sokysu.ChangeTag
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.CardBook
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.cardSpending
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.entryInCardCurrency
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.isReset
import vn.qltc.sokysu.data.isResetDue
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.nextDue
import vn.qltc.sokysu.data.nextResetDate
import vn.qltc.sokysu.data.nextStatement
import vn.qltc.sokysu.data.statementPeriods
import vn.qltc.sokysu.rememberRolling
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.turning

class CardActions(
    val add: () -> Unit, val open: (String) -> Unit, val edit: (WalletCard) -> Unit,
    /** Top up, or reconcile the balance when true. */
    val fund: (WalletCard, Boolean) -> Unit,
    val entry: (String) -> Unit, val settings: () -> Unit,
    /** The journal showing only what still needs an answer. */
    val loose: () -> Unit,
    /** Puts a prepaid card back to its base amount, by its id. */
    val reset: (String) -> Unit,
    /** The bill of this period is settled. */
    val paid: (String) -> Unit,
)

fun cardColor(card: WalletCard): Color =
    runCatching { Color(android.graphics.Color.parseColor(card.color)) }.getOrDefault(Jade)

@Composable
fun CardsScreen(state: Snapshot, today: LocalDate, act: CardActions) = Column(Modifier.fillMaxSize()) {
    val s = LocalStrings.current
    PageHead(s.cardsTitle) { IconAction("settings", s.settingsTitle, onClick = act.settings) }
    PageList {
        if (state.cards.isEmpty()) item("empty") {
            LedgerPanel {
                Headline(s.pick("Chưa có thẻ nào", "No cards yet"), size = 22)
                Quiet(s.cardsEmptyHint)
                BigAction(s.addCard, onClick = act.add)
            }
        }
        items(state.cards, key = WalletCard::id) { card -> CardTile(card, state, s, today, Modifier.fillMaxWidth()) { act.open(card.id) } }
        if (state.cards.isNotEmpty()) item("slot") { Slot(s.addCard, act.add) }
        val unknown = state.index.unassigned
        if (unknown > 0) item("loose") {
            Bar(
                s.pick("$unknown giao dịch cần gán thẻ", if (unknown == 1) "1 entry needs a card" else "$unknown entries need a card"),
                icon = "alert", tint = Rose, note = s.pick("Mở trong Nhật ký", "Open in the journal"), tail = "arrow", onClick = act.loose,
            )
        }
    }
}

/** The empty place behind the last card. */
@Composable
private fun Slot(label: String, add: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).tactileClickable(pressedScale = .97f, onClick = add).background(InkDeep.copy(alpha = .55f), Cut(16f))
        .drawBehind {
            val line = 1.3.dp.toPx()
            drawOutline(
                Cut(16f).createOutline(size, layoutDirection, this), Antique.copy(alpha = .7f),
                style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * line, 4 * line))),
            )
        }.padding(horizontal = 18.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f), color = Paper, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
    DiamondIconCrest("add", AntiqueBright, Modifier.size(38.dp))
}

/** Left out once top-ups lift the balance above it: "500 of 340" would only confuse. */
private fun startingBalance(card: WalletCard, value: Long, s: AppStrings): String? =
    moneyText(card.initial, card.currency).takeIf { card.prepaid && card.initial > 0 && value <= card.initial }?.let { s.pick("trên $it", "of $it") }

@Composable
private fun CardTile(card: WalletCard, state: Snapshot, s: AppStrings, today: LocalDate, modifier: Modifier, large: Boolean = false, open: (() -> Unit)? = null) {
    val color = cardColor(card)
    val value = state.index.book(card).figure
    val rolling = rememberRolling("card-${card.id}-${card.currency}", value)
    val shape = Cut(18f)
    Box(
        modifier.then(if (open == null) Modifier else Modifier.tactileClickable(role = Role.Button, pressedScale = .96f, onClick = open)).clip(shape)
            .background(Brush.linearGradient(listOf(PanelRaised, color.copy(alpha = .28f), InkDeep.copy(alpha = .96f)))).border(1.2.dp, color.copy(alpha = .78f), shape)
            .foilShimmer(periodMs = 5600, shimmerColor = color, alpha = .16f).hudFiligree(accent = color, bracketLength = 11.dp, inset = 4.dp, cornerCut = 18.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * .89f, size.height * .44f)
            listOf(.34f, .48f, .62f).forEachIndexed { i, factor ->
                drawCircle(color.copy(alpha = if (i == 1) .36f else .20f), size.height * factor, center, style = Stroke(if (i == 1) 1.2.dp.toPx() else .8.dp.toPx()))
            }
            drawLine(color.copy(alpha = .38f), Offset(size.width * .72f, 0f), Offset(size.width * .9f, size.height), 1.dp.toPx())
        }
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 19.dp), Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DiamondIconCrest("cards", color, Modifier.size(28.dp))
                Caption((if (card.prepaid) s.prepaidCaps else s.postpaidCaps) + " · " + card.currency, color)
            }
            if (!large) Headline(card.name, size = 23)
            Box(Modifier.fillMaxWidth()) {
                Quiet(if (card.prepaid) s.availableBalance else s.netThisMonth)
                ChangeTag(rolling, Modifier.align(Alignment.BottomEnd)) { change ->
                    // A credit card counts what it cost, a prepaid one what it still holds.
                    val spent = (change < 0) == card.prepaid
                    Text(
                        (if (spent) "−" else "+") + moneyText(abs(change).toLong(), card.currency), Modifier.background(InkDeep.copy(alpha = .82f), Cut(6f)).padding(horizontal = 9.dp, vertical = 3.dp),
                        color = if (spent) Rose else JadeBright, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                    )
                }
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Figure(moneyText(rolling.rounded(), card.currency), Modifier.weight(1f, fill = false).semantics { contentDescription = moneyText(value, card.currency) }, size = if (large) 40 else 28)
                startingBalance(card, value, s)?.let { Text(it, Modifier.padding(bottom = 4.dp), color = Paper.copy(alpha = .75f), fontSize = 13.sp, maxLines = 1) }
            }
            dualMoneyText(value, card.currency, state.exchange)?.let { Text(it, color = Paper.copy(alpha = .78f), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold) }
            startingShare(card, value)?.let { SegmentedEnergyBar(rolling, card.initial, color, Modifier.padding(top = 6.dp), segments = 10, height = 8.dp) }
            // The page of one card has lines of their own for both.
            if (!large) schedule(card, state, today, s)?.let { (text, urgent) ->
                Text(text, Modifier.padding(top = 4.dp), color = if (urgent) AntiqueBright else Paper.copy(alpha = .68f), fontSize = 12.sp, fontWeight = if (urgent) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/** When the balance comes back or the bill falls due, and whether that is now. */
private fun schedule(card: WalletCard, state: Snapshot, today: LocalDate, s: AppStrings): Pair<String, Boolean>? =
    if (card.prepaid) state.resetRules[card.id]?.let { rule ->
        val now = isResetDue(rule, today)
        val mode = if (rule.auto) s.pick("tự động", "auto") else s.pick("thủ công", "manual")
        (if (now) s.pick("Đến hạn reset ngày ${rule.day} · $mode", "Reset due (day ${rule.day}) · $mode")
        else s.pick("Reset ngày ${rule.day} hằng tháng · $mode", "Resets day ${rule.day} monthly · $mode")) to now
    } else state.dueRules[card.id]?.let { nextDue(it, today) }?.let { due ->
        (s.pick("Hạn trả ", "Pay by ") + displayDate(due.toString())) to (due <= today.plusDays(DUE_NOTICE_DAYS))
    }

/** Money put on a card, or a correction of its balance. [entry] is the journal line behind it, if there is one. */
private class Fund(val id: String, val date: String, val note: String, val amount: Long, val correction: Boolean, val entry: String?, val reset: Boolean = false)

/** A top-up made here is a journal line; corrections and older top-ups from Sheets are only known to the card. */
private fun fundsOf(book: CardBook): List<Fund> =
    (book.history.filter { it.effectiveKind == Kind.TOPUP }.map { Fund(it.id, it.date, it.note, it.amount, false, it.id) } +
        book.topups.map { Fund(it.id, it.date, it.note, it.amount, it.adjustment, null, it.isReset) }).sortedByDescending(Fund::date)

/** The bank settles whole bills, so nothing is reduced to the user's share here. */
private fun monthOf(card: WalletCard, book: CardBook, today: LocalDate, exchange: Exchange): Map<Kind, Long> {
    val month = YearMonth.from(today).toString()
    return book.history.filter { it.active && it.date.startsWith(month) }
        .mapNotNull { entry -> entryInCardCurrency(entry, card, exchange)?.let { entry.copy(amount = it) } }
        .groupBy(Entry::effectiveKind).mapValues { (_, rows) -> rows.sumOf(Entry::amount) }.toSortedMap()
}

@Composable
fun CardScreen(state: Snapshot, card: WalletCard, today: LocalDate, act: CardActions, back: () -> Unit) {
    val s = LocalStrings.current
    val book = state.index.book(card)
    val history = remember(book) { book.history.filter { it.effectiveKind != Kind.TOPUP } }
    val funds = remember(book) { fundsOf(book) }
    val month = remember(card, book, today, state.exchange) { monthOf(card, book, today, state.exchange) }
    val missing = remember(card, book, state.exchange) {
        book.history.filter { it.active && it.currency != card.currency }.takeIf { it.isNotEmpty() }?.any { entryInCardCurrency(it, card, state.exchange) == null }
    }
    val rule = state.dueRules[card.id]?.takeUnless { card.prepaid }
    val due = rule?.let { nextDue(it, today) }
    var resetting by rememberSaveable(card.id) { mutableStateOf(false) }
    val tabs = listOfNotNull(
        s.pick("Lịch sử", "History"), s.pick("Tháng này", "This month"), s.pick("Nạp, khớp", "Top-ups").takeIf { card.prepaid || funds.isNotEmpty() },
    )
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val tab = chosen.coerceAtMost(tabs.lastIndex)
    val turn = rememberTurn(tab)
    val line = Modifier.turning(turn)
    Column(Modifier.fillMaxSize()) {
        PageHead(card.name, back) { IconAction("edit", s.editCard) { act.edit(card) } }
        PageList(space = 8.dp) {
            item("cover") { CardTile(card, state, s, today, Modifier.fillMaxWidth().padding(bottom = 4.dp), large = true) }
            if (missing == true) item("rates") {
                Bar(s.pick("Có giao dịch ngoại tệ chưa có tỷ giá", "Some foreign entries are missing a rate"), icon = "alert", tint = Rose,
                    note = s.pick("Cập nhật trong Cài đặt, mục Tiền tệ", "Update it in Settings, under Currency"), tail = "arrow", onClick = act.settings)
            }
            if (due != null) item("due") {
                val soon = due <= today.plusDays(DUE_NOTICE_DAYS)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bar(s.pick("Hạn thanh toán", "Payment due"), icon = if (soon) "alert" else "calendar", note = s.whenDue(due, today), amount = displayDate(due.toString()), bright = soon)
                    Action(s.pick("Đã trả kỳ này", "Paid this one"), Modifier.fillMaxWidth(), primary = soon) { act.paid(card.id) }
                }
            }
            if (card.prepaid) item("fund") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Action(s.topUp, Modifier.weight(1f)) { act.fund(card, false) }
                        Action(s.reconcile, Modifier.weight(1f), primary = false) { act.fund(card, true) }
                    }
                    val cycle = state.resetRules[card.id]
                    val ready = cycle != null && isResetDue(cycle, today)
                    Bar(s.pick("Reset số dư", "Reset balance"), icon = "undo", bright = ready, tail = "arrow", note = cycle?.let {
                        val mode = if (it.auto) s.pick("tự động", "auto") else s.pick("thủ công", "manual")
                        (if (ready) s.pick("Đến hạn", "Due") else displayDate(nextResetDate(today, it.day).toString()).let { day -> s.pick("Lần tới $day", "Next on $day") }) + " · " + mode
                    }) { resetting = true }
                }
            }
            item("tabs") { Folio(tabs, tab, Modifier.padding(top = 4.dp, bottom = 2.dp)) { chosen = it } }
            when (tab) {
                0 -> {
                    if (history.isEmpty()) item("no-history") { Quiet(s.cardNoHistory, line) }
                    items(history, key = Entry::id, contentType = { "entry" }) { TransactionRow(it, state.cards, s, showDate = true, modifier = line, exchange = state.exchange) { act.entry(it.id) } }
                }
                1 -> {
                    if (rule != null) item("statement") { Box(line) { Statement(card, rule, book, state.exchange, today) } }
                    monthLines(month, card, s, line)
                    if (missing == false) item("foreign") {
                        Quiet(s.pick("Giao dịch ngoại tệ được trừ bằng ${card.currency} theo tỷ giá lúc ghi. Tỷ giá đổi về sau không làm số dư đổi theo.",
                            "Foreign entries are deducted in ${card.currency} at the rate of the day they were booked. Later rates do not move the balance."), line)
                    }
                }
                else -> {
                    if (funds.isEmpty()) item("no-funds") { Quiet(s.pick("Chưa nạp tiền hay khớp số dư lần nào.", "No top-ups or reconciliations yet."), line) }
                    items(funds, key = { "fund-" + it.id }) { FundBar(it, card.currency, line, act.entry) }
                }
            }
        }
    }
    if (resetting) Confirm(
        s.pick("Reset số dư", "Reset balance"), s.pick("Đưa số dư về số dư gốc? Giao dịch cũ vẫn được giữ.", "Reset to base balance? Past entries stay intact.") +
            "\n\n${moneyText(book.figure, card.currency)}  →  ${moneyText(card.initial, card.currency)}",
        s.pick("Reset", "Reset"), { resetting = false },
    ) { resetting = false; act.reset(card.id) }
}

@Composable
private fun FundBar(fund: Fund, currency: String, modifier: Modifier, open: (String) -> Unit) {
    val s = LocalStrings.current
    val day = displayDate(fund.date)
    if (fund.reset) return Bar(s.pick("Reset số dư", "Balance reset"), modifier, "undo", note = day)
    // The note the ledger writes by itself says no more than the kind does.
    val note = fund.note.takeUnless { it.isBlank() || it == "Khớp số dư thực tế" }
    val amount = moneyText(fund.amount, currency).replace('-', '−')
    Bar(
        if (fund.correction) s.pick("Đối soát", "Adjustment") else s.topUp, modifier, if (fund.correction) "check" else "add", note = listOfNotNull(day, note).joinToString(" · "),
        amount = if (fund.correction && fund.amount > 0) "+$amount" else amount, tint = if (fund.correction) Antique else JadeBright,
        tail = "arrow".takeIf { fund.entry != null }, onClick = fund.entry?.let { { open(it) } },
    )
}

private fun LazyListScope.monthLines(month: Map<Kind, Long>, card: WalletCard, s: AppStrings, line: Modifier) {
    if (month.isEmpty()) return item("no-month") { Quiet(s.pick("Tháng này thẻ chưa có giao dịch.", "Nothing on this card this month."), line) }
    items(month.toList(), key = { "month-" + it.first }) { (kind, amount) ->
        Bar(s.kindTitle(kind), line, if (kind == Kind.EXPENSE) "up" else "down", tint = if (kind == Kind.EXPENSE) Antique else JadeBright, amount = moneyText(amount, card.currency), note = when (kind) {
            Kind.EXPENSE -> s.pick("Tính cả hóa đơn, chưa trừ phần của người khác", "Whole bills, other people's shares included")
            Kind.REFUND -> s.pick("Giảm số đã chi", "Lowers what was spent")
            Kind.TOPUP -> s.pick("Tiền của bạn chuyển vào thẻ, không phải thu nhập", "Your own money moved here, not income")
            else -> null
        })
    }
}

/** What the coming bill will be, by the user's own entries. */
@Composable
private fun Statement(card: WalletCard, rule: CardDueRule, book: CardBook, exchange: Exchange, today: LocalDate) = LedgerPanel(accent = Antique) {
    val s = LocalStrings.current
    Headline(s.pick("Kỳ sao kê", "Statement"), size = 20)
    rule.statementDay?.let { day ->
        val periods = remember(day, today) { statementPeriods(day, today) }
        listOf(s.pick("Kỳ vừa chốt", "Last statement") to periods.closed, s.pick("Kỳ đang chạy", "Running now") to periods.running).forEach { (title, range) ->
            val total = remember(card, book, exchange, range) { cardSpending(card, book.history.filter { it.date in range }, exchange) }
            DataRow(title, "${displayDate(range.start.toString()).take(5)} – ${displayDate(range.end.toString()).take(5)}", moneyText(total, card.currency))
        }
        nextStatement(rule, today)?.let { DataRow(s.pick("Chốt sao kê", "Statement closes"), s.whenDue(it, today), displayDate(it.toString())) }
    }
    Quiet(s.pick("Số tiền tính từ các khoản đã ghi trong sổ, có thể khác sao kê của ngân hàng.", "Figures come from your own entries and may differ from the bank's statement."))
}
