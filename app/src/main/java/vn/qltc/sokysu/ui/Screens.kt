package vn.qltc.sokysu.ui

import android.Manifest
import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.ReportPdf
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.Backup
import vn.qltc.sokysu.data.CardBook
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.JournalLine
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.SpendingPeriod
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.cardSpending
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.decodeBackup
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.entryInCardCurrency
import vn.qltc.sokysu.data.exportBackupJson
import vn.qltc.sokysu.data.exportCsv
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.isReset
import vn.qltc.sokysu.data.isResetDue
import vn.qltc.sokysu.data.journalLines
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.monthReport
import vn.qltc.sokysu.data.nextDue
import vn.qltc.sokysu.data.nextResetDate
import vn.qltc.sokysu.data.nextStatement
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.payerKey
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.data.statementPeriods
import vn.qltc.sokysu.widget.WidgetPanel

/** Narrows the journal; the analysis page opens it with the slice behind a number. */
data class JournalFilter(
    val query: String = "", val category: String = "", val open: Boolean = false, val from: String = "", val to: String = "",
    /** Kind name to show only money out or only money in. */
    val flow: String = "",
    /** Key of one card or way to pay, see [payerKey]. */
    val payer: String = "",
) {
    val active get() = this != JournalFilter()

    fun select(index: LedgerIndex, s: AppStrings): List<Entry> {
        val words = searchText(query).split(' ').filter(String::isNotBlank)
        // The few names that follow the language on screen; everything else is prepared in the index.
        val labels = index.categories.associateWith { searchText(s.categoryLabel(it)) }
        val methods = PayMethod.entries.associateWith { searchText(s.methodLabel(it)) }
        return index.visible.filterIndexed { at, entry ->
            (category.isEmpty() || entry.category == category) &&
                (from.isEmpty() || entry.date >= from) && (to.isEmpty() || entry.date <= to) &&
                (!open || index.isOpen(entry)) && (payer.isEmpty() || payerKey(entry, index.cards) == payer) &&
                when (flow) {
                    Kind.INCOME.name -> entry.effectiveKind == Kind.INCOME
                    Kind.EXPENSE.name -> entry.effectiveKind == Kind.EXPENSE || entry.effectiveKind == Kind.REFUND
                    else -> true
                } &&
                // A word holds no space, so it can never match across two of these.
                words.all { it in index.texts[at] || it in labels.getValue(entry.category) || it in payMethod(entry)?.let(methods::getValue).orEmpty() }
        }
    }

    companion object {
        val Saver = listSaver<JournalFilter, Any>(
            { listOf(it.query, it.category, it.open, it.from, it.to, it.flow, it.payer) },
            { JournalFilter(it[0] as String, it[1] as String, it[2] as Boolean, it[3] as String, it[4] as String, it[5] as String, it[6] as String) },
        )
    }
}

/** The journal lines for one filter or one day. [totals] stays empty for the whole journal, which shows none. */
private class JournalView(val lines: List<JournalLine>, val totals: Totals? = null)
private class Totals(val count: Int, val money: MoneyRows)

private fun journalView(index: LedgerIndex, date: String?, own: Boolean, filter: JournalFilter, s: AppStrings): JournalView {
    val entries = if (date == null) filter.select(index, s) else index.visible.filter { it.date == date }
    return JournalView(journalLines(entries), Totals(entries.size, moneyRows(entries, index.active, own)))
}

@Composable
fun JournalPage(
    state: Snapshot, today: LocalDate, date: String?, own: Boolean, filter: JournalFilter, setFilter: (JournalFilter) -> Unit,
    openDay: (String) -> Unit, openEntry: (String) -> Unit, split: (List<String>) -> Unit, exchange: Exchange, add: () -> Unit,
) {
    val s = LocalStrings.current
    val index = state.index
    val whole = date == null && !filter.active
    // The last result stays on screen until the next one is ready, so typing never waits for a long ledger.
    val latest by produceState(if (whole) JournalView(index.journal) else null, index, date, own, filter, s) {
        value = if (whole) JournalView(index.journal) else withContext(Dispatchers.Default) { journalView(index, date, own, filter, s) }
    }
    val view = latest ?: return
    PageList {
        item("title") { Headline(if (date == null) s.journalTitle else s.dateHeading(date, today), size = 32) }
        if (date == null && index.visible.isNotEmpty()) item("filter") { JournalFilters(index, filter, setFilter) }
        val totals = view.totals?.takeIf { it.count > 0 }
        if (totals != null) item("total") {
            LedgerPanel {
                MoneySummary(totals.money, own, exchange)
                Quiet(s.txCount(totals.count))
            }
        }
        if (view.lines.isEmpty()) item("journal-empty") {
            LedgerPanel {
                Quiet(when {
                    date != null -> s.dayEmpty
                    filter.active -> s.pick("Không có giao dịch nào khớp.", "Nothing matches.")
                    else -> s.journalEmpty
                })
                if (filter.active && date == null) Action(s.pick("Bỏ lọc", "Clear filters"), primary = false) { setFilter(JournalFilter()) }
                else BigAction(s.pick("Ghi khoản chi", "Log an expense"), onClick = add)
            }
        } else if (date != null) item("add") { Action(s.pick("Thêm khoản cho ngày này", "Add an entry to this day"), primary = false, onClick = add) }
        items(view.lines, key = { if (it is JournalLine.Day) "day-" + it.date else (it as JournalLine.Row).entry.id }, contentType = { it is JournalLine.Day }) { line ->
            when (line) {
                is JournalLine.Row -> TransactionRow(line.entry, state.cards, s, exchange = state.exchange) { openEntry(line.entry.id) }
                is JournalLine.Day -> Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (date == null) Link(s.dateHeading(line.date, today) + "  ›", { openDay(line.date) }, Modifier.weight(1f), AntiqueBright)
                        else Caption(s.transactionsCaps, Antique, Modifier.weight(1f))
                        if (line.splittable.isNotEmpty() && (date != null || !filter.active)) Link(s.splitDay, { split(line.splittable) })
                    }
                    Rule(Antique.copy(alpha = 0.45f))
                }
            }
        }
    }
}

@Composable
private fun JournalFilters(index: LedgerIndex, filter: JournalFilter, change: (JournalFilter) -> Unit) {
    val s = LocalStrings.current
    val open = index.openCount
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(s.pick("Tìm nơi chi, ghi chú, thẻ", "Search places, notes, cards"), filter.query, { change(filter.copy(query = it)) })
        val row = rememberLazyListState()
        // A list keeps its place when something is inserted in front, which would hide "clear" and the chosen chip.
        LaunchedEffect(filter.active, filter.category, filter.flow, filter.open) { row.scrollToItem(0) }
        LazyRow(state = row, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (filter.active) item("clear") { Pill("✕ " + s.pick("Bỏ lọc", "Clear"), false, outlined = true) { change(JournalFilter()) } }
            if (filter.from.isNotEmpty()) item("period") {
                Pill("${displayDate(filter.from).take(5)} – ${displayDate(filter.to).take(5)}", true) { change(filter.copy(from = "", to = "")) }
            }
            if (filter.payer.isNotEmpty()) item("payer") { Pill(payerName(filter.payer, index.cards, s), true) { change(filter.copy(payer = "")) } }
            if (index.hasIncome) items(listOf(Kind.EXPENSE, Kind.INCOME), key = { it.name }) { kind ->
                val label = if (kind == Kind.INCOME) s.kindTitle(kind) else s.pick("Tiền ra", "Money out")
                Pill(label, filter.flow == kind.name, outlined = true) { change(filter.copy(flow = if (filter.flow == kind.name) "" else kind.name)) }
            }
            if (open > 0 || filter.open) item("open") { Pill(s.pick("Cần xử lý ($open)", "Needs a look ($open)"), filter.open, outlined = true) { change(filter.copy(open = !filter.open)) } }
            // The chosen one leads, so an active filter is never scrolled out of sight.
            items(index.categories.sortedByDescending { it == filter.category }, key = { it }) { category ->
                Pill(s.categoryLabel(category), filter.category == category, outlined = true) { change(filter.copy(category = if (filter.category == category) "" else category)) }
            }
        }
    }
}

fun LazyListScope.cardsScreen(state: Snapshot, s: AppStrings, add: () -> Unit, open: (String) -> Unit) {
    pageTitle(s.cardsTitle, s.cardsSubtitle)
    item {
        Action(s.addCard, onClick = add)
        if (state.cards.isEmpty()) Quiet(s.cardsEmptyHint, Modifier.padding(top = 10.dp))
    }
    val unknown = state.index.unassigned
    if (unknown > 0) item {
        LedgerPanel(accent = Rose) { Quiet(s.unassignedWarning(unknown)) }
    }
    items(state.cards, key = WalletCard::id) { card ->
        CardTile(card, state, s, Modifier.fillMaxWidth().metaphorEntrance("card-${card.id}")) { open(card.id) }
    }
}

/** The name behind a [payerKey]; a card that is gone keeps none. */
fun payerName(key: String, cards: List<WalletCard>, s: AppStrings): String =
    PayMethod.of(key)?.let(s::methodLabel) ?: cards.firstOrNull { key == "card:${it.id}" }?.name ?: s.unknownCardLabel

fun cardColor(card: WalletCard): Color =
    runCatching { Color(android.graphics.Color.parseColor(card.color)) }.getOrDefault(Jade)

@Composable
private fun CardTile(card: WalletCard, state: Snapshot, s: AppStrings, modifier: Modifier, open: (() -> Unit)? = null) {
    val color = cardColor(card)
    val value = state.index.book(card).figure
    val shape = Cut(18f)
    val interactive = if (open == null) Modifier else Modifier.tactileClickable(role = Role.Button, pressedScale = 0.96f, onClick = open)
    Box(
        modifier
            .then(interactive)
            .clip(shape)
            .background(Brush.linearGradient(listOf(PanelRaised, color.copy(alpha = 0.28f), InkDeep.copy(alpha = 0.96f))))
            .border(1.2.dp, color.copy(alpha = 0.78f), shape)
            .foilShimmer(periodMs = 5600, shimmerColor = color, alpha = 0.16f)
            .hudFiligree(accent = color, bracketLength = 11.dp, inset = 4.dp, cornerCut = 18.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * 0.89f, size.height * 0.44f)
            listOf(0.34f, 0.48f, 0.62f).forEachIndexed { i, factor ->
                drawCircle(color.copy(alpha = if (i == 1) 0.36f else 0.20f), size.height * factor, center, style = Stroke(if (i == 1) 1.2.dp.toPx() else 0.8.dp.toPx()))
            }
            drawLine(color.copy(alpha = 0.38f), Offset(size.width * 0.72f, 0f), Offset(size.width * 0.9f, size.height), 1.dp.toPx())
        }
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 19.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(26.dp).background(color.copy(alpha = 0.18f), DiamondShape()).border(0.9.dp, color.copy(alpha = 0.75f), DiamondShape()),
                    contentAlignment = Alignment.Center,
                ) { Sigil("cards", color, Modifier.size(13.dp)) }
                Caption(if (card.prepaid) s.prepaidCaps else s.postpaidCaps, color)
            }
            Headline(card.name, size = 23)
            Quiet(if (card.prepaid) s.availableBalance else s.netThisMonth)
            Headline(moneyText(value, card.currency), size = 25)
            dualMoneyText(value, card.currency, state.exchange)?.let { converted ->
                Text(converted, color = Paper.copy(alpha = 0.78f), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            }
            if (card.prepaid && card.initial > 0) {
                val progress = (value.toDouble() / card.initial).coerceIn(0.0, 1.0).toFloat()
                SegmentedEnergyBar(progress, color, Modifier.padding(top = 6.dp), segments = 10, height = 8.dp)
            }
            if (!card.prepaid) state.dueRules[card.id]?.let { nextDue(it, LocalDate.now()) }?.let { due ->
                val soon = due <= LocalDate.now().plusDays(DUE_NOTICE_DAYS)
                Text(s.pick("Hạn trả ", "Pay by ") + displayDate(due.toString()), Modifier.padding(top = 4.dp), color = if (soon) AntiqueBright else Paper.copy(alpha = 0.68f),
                    fontSize = 12.sp, fontWeight = if (soon) FontWeight.Bold else FontWeight.Medium)
            }
            if (card.prepaid) state.resetRules[card.id]?.let { rule ->
                val due = isResetDue(rule, LocalDate.now())
                val mode = if (rule.auto) s.pick("tự động", "auto") else s.pick("thủ công", "manual")
                Text(
                    if (due) s.pick("Đến hạn reset ngày ${rule.day} · $mode", "Reset due (day ${rule.day}) · $mode")
                    else s.pick("Reset ngày ${rule.day} hằng tháng · $mode", "Resets day ${rule.day} monthly · $mode"),
                    color = if (due) AntiqueBright else Paper.copy(alpha = 0.68f),
                    fontSize = 12.sp,
                    fontWeight = if (due) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.cardDetail(
    state: Snapshot, card: WalletCard, today: LocalDate, s: AppStrings, edit: () -> Unit,
    fund: (Boolean) -> Unit, reset: () -> Unit = {}, paid: () -> Unit = {}, open: (String) -> Unit,
) {
    val resetRule = state.resetRules[card.id]
    pageTitle(card.name, if (card.prepaid) s.prepaidCaps else s.postpaidCaps)
    item { CardTile(card, state, s, Modifier.fillMaxWidth()) }
    item {
        var confirmReset by remember { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (card.prepaid) {
                    Action(s.topUp, onClick = { fund(false) })
                    Action(s.reconcile, primary = false, onClick = { fund(true) })
                    Action(
                        if (confirmReset) s.pick("Xác nhận reset", "Confirm reset") else s.pick("Reset số dư", "Reset balance"),
                        primary = false,
                    ) {
                        if (!confirmReset) confirmReset = true
                        else { confirmReset = false; reset() }
                    }
                }
                Action(s.editCard, primary = false, onClick = edit)
            }
            if (confirmReset && card.prepaid) {
                val current = state.index.book(card).figure
                Quiet(s.pick(
                    "Bấm lần nữa để đưa số dư từ ${moneyText(current, card.currency)} về số dư gốc ${moneyText(card.initial, card.currency)}. Mọi giao dịch cũ vẫn giữ nguyên.",
                    "Tap again to reset balance from ${moneyText(current, card.currency)} back to ${moneyText(card.initial, card.currency)}. Past entries stay intact.",
                ))
            }
        }
    }
    if (card.prepaid && resetRule != null) item {
        val due = isResetDue(resetRule, today)
        val nextDate = displayDate(nextResetDate(today, resetRule.day).toString())
        val mode = if (resetRule.auto) s.pick("tự động đúng ngày", "automatic on reset day") else s.pick("thủ công (bấm Reset khi đã nạp đủ)", "manual (tap Reset when ready)")
        LedgerPanel(accent = if (due) AntiqueBright else Jade) {
            Quiet(if (due) {
                s.pick(
                    "Thẻ đã tới chu kỳ reset (ngày ${resetRule.day}). Chế độ: $mode. Bạn có thể bấm Reset số dư ở trên bất cứ lúc nào.",
                    "This card has reached its reset day (day ${resetRule.day}). Mode: $mode. Tap Reset balance above anytime.",
                )
            } else {
                s.pick(
                    "Chu kỳ reset tiếp theo: $nextDate (ngày ${resetRule.day} · $mode). Số dư gốc: ${moneyText(card.initial, card.currency)}.",
                    "Next reset: $nextDate (day ${resetRule.day} · $mode). Base balance: ${moneyText(card.initial, card.currency)}.",
                )
            })
        }
    }
    val book = state.index.book(card)
    if (!card.prepaid) state.dueRules[card.id]?.let { rule -> item("due") { DuePanel(card, rule, book, state.exchange, today, paid) } }
    val foreignLinked = book.history.filter { it.active && it.currency != card.currency }
    if (foreignLinked.isNotEmpty()) item {
        val missing = foreignLinked.any { entryInCardCurrency(it, card, state.exchange) == null }
        LedgerPanel(accent = if (missing) Rose else Antique) {
            Quiet(if (missing) s.pick(
                "Có giao dịch ngoại tệ chưa có tỷ giá. Vào Cài đặt → Tiền tệ và tỷ giá để cập nhật.",
                "Some foreign entries are missing a rate. Open Settings → Currencies and rates to update.",
            ) else s.pick(
                "Giao dịch ngoại tệ được trừ bằng ${card.currency} theo tỷ giá lúc ghi. Tỷ giá đổi về sau không làm số dư đổi theo.",
                "Foreign entries are deducted in ${card.currency} at the rate of the day they were booked. Later rates do not move the balance.",
            ))
        }
    }
    cardMonth(card, book.history, today, s)
    val topups = book.topups
    if (topups.isNotEmpty()) item { Column { Section(s.topupsSection) } }
    items(topups, key = { "topup-" + it.id }) {
        LedgerPanel(accent = Jade) {
            Caption(if (it.isReset) s.pick("RESET SỐ DƯ", "BALANCE RESET") else if (it.adjustment) s.reconciliationCaps else s.topupCaps, JadeBright)
            if (!it.isReset) Headline(moneyText(it.amount, it.currency), size = 21)
            Quiet(displayDate(it.date) + if (it.note.isBlank()) "" else " · " + it.note)
        }
    }
    item { Column { Section(s.cardHistorySection) } }
    if (book.history.isEmpty()) item { Quiet(s.cardNoHistory) }
    items(book.history, key = Entry::id, contentType = { "entry" }) { TransactionRow(it, state.cards, s, showDate = true, exchange = state.exchange) { open(it.id) } }
}

/** What the coming bill will be, by the user's own entries, and until when it has to be paid. */
@Composable
private fun DuePanel(card: WalletCard, rule: CardDueRule, book: CardBook, exchange: Exchange, today: LocalDate, paid: () -> Unit) {
    val s = LocalStrings.current
    val due = nextDue(rule, today)
    val soon = due != null && due <= today.plusDays(DUE_NOTICE_DAYS)
    LedgerPanel(accent = if (soon) Rose else Antique) {
        Headline(s.pick("Kỳ sao kê", "Statement"), size = 20)
        rule.statementDay?.let { day ->
            val periods = statementPeriods(day, today)
            fun spent(period: SpendingPeriod) = moneyText(cardSpending(card, book.history.filter { it.date in period }, exchange), card.currency)
            fun span(period: SpendingPeriod) = "${displayDate(period.start.toString()).take(5)} – ${displayDate(period.end.toString()).take(5)}"
            DataRow(s.pick("Kỳ vừa chốt", "Last statement"), span(periods.closed), spent(periods.closed))
            DataRow(s.pick("Kỳ đang chạy", "Running now"), span(periods.running), spent(periods.running))
            nextStatement(rule, today)?.let { DataRow(s.pick("Chốt sao kê", "Statement closes"), s.whenDue(it, today), displayDate(it.toString())) }
        }
        if (due != null) {
            DataRow(s.pick("Hạn thanh toán", "Payment due"), s.whenDue(due, today), displayDate(due.toString()))
            Action(s.pick("Đã trả kỳ này", "Paid this one"), primary = soon, onClick = paid)
        }
        Quiet(s.pick("Số tiền tính từ các khoản đã ghi trong sổ, có thể khác sao kê của ngân hàng.", "Figures come from your own entries and may differ from the bank's statement."))
    }
}

@Composable
fun TransactionRow(
    entry: Entry, cards: List<WalletCard>, s: AppStrings,
    showDate: Boolean = false, modifier: Modifier = Modifier, exchange: Exchange = Exchange(), open: () -> Unit,
) {
    val card = resolveCard(entry, cards)
    val method = payMethod(entry)
    val color = when {
        card != null -> cardColor(card)
        method != null -> methodColor(method)
        else -> Rose
    }
    val name = card?.name ?: method?.let(s::methodLabel) ?: s.assignCardShort
    val icon = if (entry.effectiveKind == Kind.TOPUP) "cards" else categoryIcon(entry.category)
    val shape = Cut(10f)
    Row(
        modifier
            .fillMaxWidth()
            .tactileClickable(role = Role.Button, pressedScale = 0.972f, onClick = open)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(PanelRaised.copy(alpha = 0.92f), Panel)))
            .border(0.9.dp, OutlineInk, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.5.dp).height(62.dp).background(Brush.verticalGradient(listOf(color, color.copy(alpha = 0.35f)))))
        Row(
            Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiamondIconCrest(icon, color, Modifier.size(38.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.merchant, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    (if (showDate) displayDate(entry.date) + " · " else "") + entry.time + " · " +
                        when (entry.effectiveKind) {
                            Kind.EXPENSE -> s.categoryLabel(entry.category)
                            Kind.INCOME -> s.kindTitle(Kind.INCOME) + " · " + s.categoryLabel(entry.category)
                            else -> s.kindTitle(entry.effectiveKind)
                        },
                    color = Muted, fontSize = 12.5.sp,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val prefix = when (entry.effectiveKind) {
                    Kind.EXPENSE -> "−"
                    Kind.REFUND, Kind.INCOME -> "+"
                    // Moved between the user's own pockets: no gain, so no plus and no income color.
                    Kind.TOPUP, Kind.VOID -> ""
                }
                Text(
                    prefix + moneyText(entry.amount, entry.currency),
                    color = when (entry.effectiveKind) {
                        Kind.REFUND, Kind.INCOME -> JadeBright
                        Kind.TOPUP -> Antique
                        Kind.VOID -> Muted
                        else -> Paper
                    },
                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                )
                dualMoneyText(entry.amount, entry.currency, exchange)?.let { alt ->
                    Text(alt, color = Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
                Badge(
                    when {
                        entry.effectiveKind == Kind.VOID -> s.voidedLabel
                        entry.split -> "$name · ${s.splitSuffix}"
                        else -> name
                    },
                    color,
                )
            }
        }
    }
}

@Composable
private fun <T> SlantChoice(options: List<Pair<T, String>>, chosen: T, choose: (T) -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (option, name) ->
            val selected = option == chosen
            val shape = SlantShape(8f)
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .tactileClickable(role = Role.RadioButton, pressedScale = 0.95f) { choose(option) }
                    .clip(shape)
                    .background(
                        if (selected) Brush.horizontalGradient(listOf(CarmineBright, Carmine, CarmineDeep))
                        else Brush.horizontalGradient(listOf(PanelRaised, InkDeep))
                    )
                    .border(1.dp, if (selected) AntiqueBright else OutlineInk, shape),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (selected) {
                        Canvas(Modifier.size(7.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright) }
                    }
                    Text(name, color = if (selected) Paper else Muted, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }
    }

fun LazyListScope.settings(
    state: Snapshot, sync: SyncState, connection: Connection?, lang: AppLang, setLang: (AppLang) -> Unit, setSkin: (Skin) -> Unit, s: AppStrings,
    configure: () -> Unit, syncNow: () -> Unit, demo: () -> Unit, exitDemo: () -> Unit, guide: () -> Unit, restore: suspend (Backup) -> Int, currencies: LazyListScope.() -> Unit,
    numbers: NumberStyle, setNumbers: (NumberStyle) -> Unit, categories: () -> Unit, cards: () -> Unit,
) {
    pageTitle(s.settingsTitle, s.settingsSubtitle)
    // Prominent 1-tap Language switcher at top of Settings
    item("language") {
        LedgerPanel(Modifier.metaphorEntrance("set-lang", delayMs = 20), accent = AntiqueBright) {
            Headline(s.languageTitle, size = 22)
            Quiet(s.languageHint)
            SlantChoice(AppLang.entries.map { it to it.nativeName }, lang, setLang)
        }
    }
    item("skin") {
        LedgerPanel(Modifier.metaphorEntrance("set-skin", delayMs = 30)) {
            Headline(s.pick("Kiểu giao diện", "Skin"), size = 22)
            Quiet(s.pick("Đổi cách trình bày của app và widget. Sổ và thiết lập giữ nguyên.", "Changes how the app and its widget look. Your ledger and settings stay the same."))
            SlantChoice(Skin.entries.map { it to it.title(s) }, Skin.CLASSIC, setSkin)
        }
    }
    item("numbers") {
        LedgerPanel(Modifier.metaphorEntrance("set-numbers", delayMs = 30)) {
            Headline(s.pick("Cách viết số", "Number format"), size = 22)
            Segments(listOf(NumberStyle.DOTS to "1.234,56", NumberStyle.COMMAS to "1,234.56"), numbers, select = setNumbers)
        }
    }
    currencies()
    item("lock") { LockPanel(Modifier.metaphorEntrance("set-lock", delayMs = 35)) }
    item("categories") {
        LedgerPanel(Modifier.metaphorEntrance("set-categories", delayMs = 38)) {
            Headline(s.pick("Danh mục", "Categories"), size = 22)
            Quiet(s.pick("Thêm danh mục riêng, ẩn những cái không dùng.", "Add your own and hide the ones you never use."))
            Link(s.pick("Quản lý danh mục ›", "Manage categories ›"), categories)
        }
    }
    item("reminder") { ReminderPanel(Modifier.metaphorEntrance("set-reminder", delayMs = 40)) }
    item("widget") { WidgetPanel(Modifier.metaphorEntrance("set-widget", delayMs = 50)) }
    if (!state.demo) item("sheets") {
        LedgerPanel(Modifier.metaphorEntrance("set-sheets", delayMs = 60), accent = Jade) {
            Headline(s.sheetsTitle, size = 22)
            Quiet(if (connection != null) s.sheetsConnectedHint else s.sheetsDisconnectedHint)
            if (state.pending > 0) Badge(s.pendingChanges(state.pending), Antique)
            if (sync.message.isNotBlank()) Quiet(s.syncMessage(sync.message))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Action(if (connection == null) s.connect else s.editConnection, onClick = configure)
                if (connection != null && !sync.running) Link(s.syncNow, syncNow)
                if (sync.running) Quiet(s.syncingDots, Modifier.padding(8.dp))
            }
        }
    }
    item("methods") {
        LedgerPanel(Modifier.metaphorEntrance("set-cards", delayMs = 100)) {
            Headline(s.paymentMethodsTitle, size = 22)
            Quiet(s.paymentMethodsHint)
            Link(s.manageCards, cards)
        }
    }
    if (!state.demo) item("export") { ExportPanel(state, restore, Modifier.metaphorEntrance("set-export", delayMs = 120)) }
    item("demo") {
        LedgerPanel(Modifier.metaphorEntrance("set-demo", delayMs = 140), accent = Antique) {
            Headline(s.demoTitle, size = 22)
            Quiet(s.demoHint)
            Action(if (state.demo) s.exitDemo else s.openDemo, primary = state.demo, onClick = if (state.demo) exitDemo else demo)
        }
    }
    if (!state.demo) {
        item("guide") { GuidePanel(guide) }
        item("log-hdr") { Column { Section(s.syncLogSection) } }
        if (state.logs.isEmpty()) item("log-empty") { Quiet(s.syncLogEmpty) }
        items(state.logs, key = { "log-" + it.id }) { log ->
            LedgerPanel(accent = if (log.status == FAILED) Rose else Jade) {
                val time = Instant.ofEpochMilli(log.timestamp).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm"))
                Caption(if (log.direction == "PUSH") s.pushDirection else s.pullDirection, Antique)
                Badge(if (log.status == SYNCED) s.successBadge else s.failedBadge, if (log.status == FAILED) Rose else Jade)
                Quiet(listOf(time, log.preview, s.syncMessage(log.message)).filter(String::isNotBlank).joinToString(" · "))
            }
        }
    }
}

@Composable
private fun ReminderPanel(modifier: Modifier) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var time by remember { mutableStateOf(Reminder.time(context)) }
    var refused by remember { mutableStateOf(false) }
    fun save(value: LocalTime?) { Reminder.set(context, value); time = value }
    fun choose() {
        val start = time ?: LocalTime.of(21, 0)
        TimePickerDialog(context, { _, hour, minute -> save(LocalTime.of(hour, minute)) }, start.hour, start.minute, true).show()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        if (granted) choose()
    }
    LedgerPanel(modifier, accent = Antique) {
        Headline(s.pick("Nhắc chốt sổ", "Evening reminder"), size = 22)
        Quiet(when {
            refused -> s.pick("Android đang chặn thông báo. Bật lại trong Cài đặt của máy → Ứng dụng → Sổ Ký Sự → Thông báo.",
                "Android is blocking notifications. Allow them in system Settings → Apps → Chronicle → Notifications.")
            time == null -> s.pick("Một thông báo mỗi tối nếu bạn chưa chốt sổ hoặc có hóa đơn sắp đến hạn. Không hiện số tiền trên màn hình khóa.",
                "One notification each evening if today is open or a bill is due soon. No amounts on the lock screen.")
            else -> s.pick("Nhắc khoảng $time mỗi ngày khi chưa chốt sổ hoặc có hóa đơn sắp đến hạn.",
                "Around $time every day when today is open or a bill is due soon.")
        })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(if (time == null) s.pick("Bật nhắc", "Turn on") else s.pick("Đổi giờ", "Change time"), primary = time == null) {
                if (Reminder.allowed(context)) choose() else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (time != null) Link(s.pick("Tắt nhắc", "Turn off"), { save(null) }, color = Rose)
        }
    }
}

@Composable
private fun ExportPanel(state: Snapshot, restore: suspend (Backup) -> Int, modifier: Modifier) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }

    fun write(uri: android.net.Uri?, okLabel: String, build: (OutputStream) -> Unit) {
        if (uri == null) return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use(build) ?: error("Cannot open file") }
            }.onSuccess {
                failed = false
                status = okLabel
            }.onFailure {
                failed = true
                status = s.pick("Không thể xuất tệp. Hãy thử chọn thư mục khác.", "Could not export the file. Try another location.")
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        write(uri, s.pick("Đã xuất tệp CSV (${state.activeEntries.size} giao dịch).", "CSV exported (${state.activeEntries.size} entries).")) {
            it.write(exportCsv(state.entries, state.cards).toByteArray())
        }
    }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        write(uri, s.pick("Đã lưu bản sao lưu JSON đầy đủ.", "Full JSON backup saved.")) {
            it.write(exportBackupJson(state.entries, state.cards, state.topups, state.goals, state.checks, state.exchange, resetRules = state.resetRules,
                dueRules = state.dueRules, categories = state.categories, debts = state.debts, savings = state.savings).toByteArray())
        }
    }
    val months = remember(state.index) { state.activeEntries.map { it.date.take(7) }.distinct().sortedDescending() }
    var month by rememberSaveable { mutableStateOf("") }
    val chosenMonth = month.ifEmpty { months.firstOrNull() ?: YearMonth.now().toString() }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        write(uri, s.pick("Đã lưu báo cáo PDF.", "PDF report saved.")) {
            ReportPdf(monthReport(state.activeEntries, YearMonth.parse(chosenMonth)), state.cards, s).write(it)
        }
    }

    var restoring by remember { mutableStateOf(false) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || restoring) return@rememberLauncherForActivityResult
        restoring = true
        scope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Cannot open file")
                }
                restore(withContext(Dispatchers.Default) { decodeBackup(text) })
            }.onSuccess { count ->
                failed = false
                status = if (count > 0) s.pick("Đã khôi phục $count giao dịch.", "Restored $count entries.")
                else s.pick("Sổ đã có đủ giao dịch trong tệp này.", "The ledger already has every entry in this file.")
            }.onFailure {
                failed = true
                status = if (it is Exception) s.saveError(it) else s.genericSaveError
            }
            restoring = false
        }
    }

    LedgerPanel(modifier, accent = Jade) {
        Headline(s.pick("Sao lưu & xuất dữ liệu", "Backup & export"), size = 22)
        Quiet(s.pick(
            "Lưu bảng CSV (mở được bằng Excel) hoặc bản sao lưu JSON ngay trên máy. Khôi phục chỉ thêm những gì sổ còn thiếu, không ghi đè.",
            "Save a CSV spreadsheet or a full JSON backup on this device. Restoring only adds what the ledger is missing and overwrites nothing.",
        ))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(s.pick("Xuất CSV", "Export CSV"), primary = false) {
                csvLauncher.launch("so-ky-su-${LocalDate.now()}.csv")
            }
            Action(s.pick("Sao lưu JSON", "Backup JSON"), primary = false) {
                jsonLauncher.launch("so-ky-su-backup-${LocalDate.now()}.json")
            }
        }
        if (months.isNotEmpty()) {
            Choice(s.pick("Báo cáo PDF của tháng", "PDF report for"), chosenMonth, months.map { it to "${it.takeLast(2)}/${it.take(4)}" }) { month = it }
            Action(s.pick("Xuất báo cáo PDF", "Export PDF report"), primary = false) { pdfLauncher.launch("so-ky-su-$chosenMonth.pdf") }
        }
        if (restoring) Quiet(s.pick("Đang khôi phục...", "Restoring..."))
        else Link(s.pick("Khôi phục từ tệp JSON", "Restore from a JSON file"), { restoreLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) })
        if (status.isNotBlank()) {
            Text(status, color = if (failed) Rose else JadeBright, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
