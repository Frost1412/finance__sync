package vn.qltc.sokysu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.arriving
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.JournalLine
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SpendingValue
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.journalLines
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.payerKey
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.data.totals
import vn.qltc.sokysu.data.weekdayName
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.turning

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

class JournalActions(
    val filter: (JournalFilter) -> Unit, val day: (String) -> Unit, val entry: (String) -> Unit, val split: (List<String>) -> Unit,
    /** Opens quick add; null means now, a date means that day. */
    val add: (String?) -> Unit,
)

/** What one day came to. [month] is set on the newest day of a month other than the current one, which then gets a heading. */
private class DaySum(val date: LocalDate, val count: Int, val spent: List<SpendingValue>, val earned: List<SpendingValue>, val month: Boolean)

/** The journal for one filter or one day, with everything that takes a walk through the ledger already done. */
private class JournalView(
    val filter: JournalFilter, val lines: List<JournalLine>, val count: Int, val money: MoneyRows,
    /** What each entry counts for, so that the lines add up to the figure above them. */
    private val amounts: Map<String, Long>,
    /** Only for the whole journal. */
    val days: Map<String, DaySum>,
) {
    fun amount(entry: Entry) = abs(amounts[entry.id] ?: entry.amount)
}

private fun journalView(index: LedgerIndex, today: LocalDate, date: String?, own: Boolean, filter: JournalFilter, s: AppStrings): JournalView {
    val whole = date == null && !filter.active
    val entries = if (date != null) index.visible.filter { it.date == date } else if (whole) index.visible else filter.select(index, s)
    val money = moneyRows(entries, index.active, own)
    val amounts = HashMap<String, Long>()
    money.spent.forEach { amounts[it.entry.id] = it.amount }
    money.earned.forEach { amounts[it.entry.id] = it.amount }
    return JournalView(filter, if (whole) index.journal else journalLines(entries), entries.size, money, amounts, if (whole) daySums(entries, money, today) else emptyMap())
}

private fun daySums(entries: List<Entry>, money: MoneyRows, today: LocalDate): Map<String, DaySum> {
    val spent = money.spent.groupBy { it.entry.date }
    val earned = money.earned.groupBy { it.entry.date }
    var month = YearMonth.from(today)
    return entries.groupingBy(Entry::date).eachCount().mapValues { (text, count) ->
        val date = LocalDate.parse(text)
        val turned = YearMonth.from(date) != month
        month = YearMonth.from(date)
        DaySum(date, count, spent[text].orEmpty(), earned[text].orEmpty(), turned)
    }
}

/** The last result stays on screen until the next one is ready, so typing never waits for a long ledger. */
@Composable
private fun rememberJournal(index: LedgerIndex, today: LocalDate, date: String?, own: Boolean, filter: JournalFilter): JournalView? {
    val s = LocalStrings.current
    val view by produceState<JournalView?>(null, index, today, date, own, filter, s) {
        value = withContext(Dispatchers.Default) { journalView(index, today, date, own, filter, s) }
    }
    return view
}

private enum class JournalAsk { SEARCH, FILTER }

@Composable
fun JournalScreen(state: Snapshot, exchange: Exchange, today: LocalDate, own: Boolean, filter: JournalFilter, act: JournalActions) {
    val s = LocalStrings.current
    val index = state.index
    val journal = rememberJournal(index, today, null, own, filter)
    var asking by rememberSaveable { mutableStateOf<JournalAsk?>(null) }
    Column(Modifier.fillMaxSize()) {
        PageHead(s.journalTitle) {
            if (index.visible.isEmpty()) return@PageHead
            IconAction("search", s.pick("Tìm", "Search")) { asking = JournalAsk.SEARCH }
            IconAction("filter", if (filter.active) s.pick("Lọc, đang lọc", "Filter, on") else s.pick("Lọc", "Filter"), mark = filter.active) { asking = JournalAsk.FILTER }
        }
        when {
            index.visible.isEmpty() -> PageList { item("empty") { LedgerPanel { Quiet(s.journalEmpty); BigAction(s.pick("Ghi khoản chi", "Log an expense")) { act.add(null) } } } }
            journal == null -> Unit
            !journal.filter.active -> WholeJournal(journal, state, today, exchange, own, act)
            // Another filter starts from the top again.
            else -> key(journal.filter) { FoundEntries(journal, state, today, exchange, own, act) }
        }
    }
    asking?.let { FilterSheet(index, filter, journal?.count ?: 0, it == JournalAsk.SEARCH, act.filter) { asking = null } }
}

@Composable
private fun WholeJournal(journal: JournalView, state: Snapshot, today: LocalDate, exchange: Exchange, own: Boolean, act: JournalActions) {
    val s = LocalStrings.current
    val index = state.index
    val newest = journal.lines.first()
    PageList(space = 8.dp) {
        items(
            journal.lines, key = { if (it is JournalLine.Day) "day-" + it.date else (it as JournalLine.Row).entry.id },
            contentType = { if (it === newest) 2 else if (it is JournalLine.Day) 1 else 0 },
        ) { line ->
            when (line) {
                is JournalLine.Row -> TransactionRow(line.entry, state.cards, s, modifier = Modifier.arriving(line.entry.id, AntiqueBright), exchange = exchange, amount = journal.amount(line.entry), loose = index.isOpen(line.entry)) { act.entry(line.entry.id) }
                is JournalLine.Day -> Column {
                    val sum = journal.days.getValue(line.date)
                    if (sum.month) Box(Modifier.padding(top = if (line === newest) 0.dp else 14.dp, bottom = 8.dp)) { Section(monthHeading(sum.date, today, s)) }
                    if (line === newest) NewestDay(sum, today, exchange, own) { act.day(line.date) } else DayHead(sum, today, exchange) { act.day(line.date) }
                }
            }
        }
    }
}

/** "Tháng 12", with the year once it is not the current one. */
private fun monthHeading(date: LocalDate, today: LocalDate, s: AppStrings): String {
    val name = date.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    return if (date.year == today.year) s.pick("Tháng ${date.monthValue}", name) else s.pick("Tháng ${date.monthValue}.${date.year}", "$name ${date.year}")
}

/** "Hôm nay", "Hôm qua" or the weekday. */
private fun dayName(date: LocalDate, today: LocalDate, s: AppStrings): String =
    if (date == today || date == today.minusDays(1)) s.dateHeading(date.toString(), today) else weekdayName(date.dayOfWeek, s)

private class DayMoney(val text: String, val incoming: Boolean)

/** One side of a day on one line: in one currency when that can be done, side by side when not. Null when nothing counts. */
private fun dayMoney(values: List<SpendingValue>, exchange: Exchange, earned: Boolean): DayMoney? {
    if (values.isEmpty()) return null
    val sums = totals(values)
    val single = sums.size == 1
    val total = if (single) sums.values.first() else exchange.total(values, exchange.report)
    val incoming = earned || total != null && total < 0
    val sign = if (incoming) "+" else ""
    return DayMoney(
        if (total == null) sign + amountsText(sums) else (if (single) "" else APPROX) + sign + moneyText(abs(total), if (single) sums.keys.first() else exchange.report),
        incoming,
    )
}

private fun DaySum.spoken(name: String, vararg money: DayMoney?) = (listOf(name, displayDate(date.toString())) + money.mapNotNull { it?.text }).joinToString(", ")

/** The newest day stands out: its number on a carmine ribbon, its total beside it. */
@Composable
private fun NewestDay(sum: DaySum, today: LocalDate, exchange: Exchange, own: Boolean, open: () -> Unit) {
    val s = LocalStrings.current
    val (spent, earned) = remember(sum, exchange) { dayMoney(sum.spent, exchange, false) to dayMoney(sum.earned, exchange, true) }
    val name = dayName(sum.date, today, s) + if (own) "" else " · " + s.totalBill
    val shape = Cut(15f)
    Row(
        Modifier.padding(bottom = 4.dp).fillMaxWidth().heightIn(min = 104.dp).tactileClickable(pressedScale = .98f, onClick = open)
            .clearAndSetSemantics { contentDescription = sum.spoken(name, spent, earned) + ", " + s.txCount(sum.count) }
            .clip(shape).background(Brush.linearGradient(listOf(PanelRaised, Panel, InkDeep))).drawBehind { ribbon() }.border(1.2.dp, Antique.copy(alpha = .7f), shape)
            .hudFiligree(accent = AntiqueBright, bracketLength = 12.dp, inset = 4.dp, cornerCut = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Figure("${sum.date.dayOfMonth}", Modifier.padding(start = 8.dp, end = 20.dp).width(84.dp), size = 54, center = true)
        Column(Modifier.weight(1f).padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 10.dp), Arrangement.spacedBy(3.dp), Alignment.End) {
            Text(name, color = AntiqueBright, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            (spent ?: earned)?.let { Figure(it.text, color = if (it.incoming) JadeBright else Paper, size = 28) }
            if (spent != null) earned?.let { Text(it.text, color = JadeBright, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Quiet(s.txCount(sum.count))
                Sigil("arrow", Muted, Modifier.size(12.dp))
            }
        }
    }
}

/** The day number lies on it, 112 dp wide at the top and slanting in below. */
private fun DrawScope.ribbon() {
    val top = 112.dp.toPx()
    val bottom = top - 20.dp.toPx()
    drawPath(Path().apply { moveTo(0f, 0f); lineTo(top, 0f); lineTo(bottom, size.height); lineTo(0f, size.height); close() }, Brush.verticalGradient(listOf(CarmineBright, Carmine, CarmineDeep)))
    drawLine(AntiqueBright.copy(alpha = .8f), Offset(top, 0f), Offset(bottom, size.height), 1.4.dp.toPx())
}

@Composable
private fun DayHead(sum: DaySum, today: LocalDate, exchange: Exchange, open: () -> Unit) {
    val s = LocalStrings.current
    val (spent, earned) = remember(sum, exchange) { dayMoney(sum.spent, exchange, false) to dayMoney(sum.earned, exchange, true) }
    val name = dayName(sum.date, today, s)
    Row(
        Modifier.fillMaxWidth().tactileClickable(pressedScale = .98f, onClick = open).clearAndSetSemantics { contentDescription = sum.spoken(name, earned, spent) }.heightIn(min = 48.dp),
        Arrangement.spacedBy(9.dp), Alignment.CenterVertically,
    ) {
        Headline("${sum.date.dayOfMonth}", Modifier.widthIn(min = 30.dp), size = 24, color = AntiqueBright)
        Text(name, color = Muted, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Antique.copy(alpha = .5f), OutlineInk.copy(alpha = .3f)))))
        Column(Modifier.widthIn(max = 200.dp), horizontalAlignment = Alignment.End) {
            listOfNotNull(earned, spent).forEach {
                Text(it.text, color = if (it.incoming) JadeBright else Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Sigil("arrow", Muted, Modifier.size(12.dp))
    }
}

// ---------- Search and filter ----------

@Composable
private fun FoundEntries(journal: JournalView, state: Snapshot, today: LocalDate, exchange: Exchange, own: Boolean, act: JournalActions) {
    val s = LocalStrings.current
    val index = state.index
    val rows = remember(journal) { journal.lines.filterIsInstance<JournalLine.Row>().map { it.entry } }
    PageList(space = 8.dp) {
        item("chips") { FilterChips(journal.filter, index.cards, act.filter) }
        if (rows.isEmpty()) {
            item("none") {
                LedgerPanel {
                    Quiet(s.pick("Không có giao dịch nào khớp.", "Nothing matches."))
                    Action(s.pick("Bỏ lọc", "Clear filters"), primary = false) { act.filter(JournalFilter()) }
                }
            }
            return@PageList
        }
        item("total") { LedgerPanel(accent = AntiqueBright) { MoneySummary(journal.money, own, exchange, size = 34) } }
        item("count") { Box(Modifier.padding(top = 6.dp)) { Section(s.txCount(rows.size)) } }
        itemsIndexed(rows, key = { _, it -> it.id }, contentType = { _, _ -> 0 }) { at, entry ->
            Column {
                val year = entry.date.take(4)
                if (year != (rows.getOrNull(at - 1)?.date ?: today.toString()).take(4)) Box(Modifier.padding(top = 6.dp, bottom = 8.dp)) { Section(year) }
                TransactionRow(entry, state.cards, s, showDate = true, exchange = exchange, amount = journal.amount(entry), loose = index.isOpen(entry)) { act.entry(entry.id) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChips(filter: JournalFilter, cards: List<WalletCard>, change: (JournalFilter) -> Unit) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            if (filter.query.isNotBlank()) Chip("“${filter.query.trim()}”") { change(filter.copy(query = "")) }
            if (filter.category.isNotEmpty()) Chip(s.categoryLabel(filter.category)) { change(filter.copy(category = "")) }
            if (filter.payer.isNotEmpty()) Chip(payerName(filter.payer, cards, s)) { change(filter.copy(payer = "")) }
            if (filter.flow.isNotEmpty()) Chip(if (filter.flow == Kind.INCOME.name) s.kindTitle(Kind.INCOME) else s.pick("Tiền ra", "Money out")) { change(filter.copy(flow = "")) }
            if (filter.open) Chip(looseLabel(s)) { change(filter.copy(open = false)) }
            if (filter.from.isNotEmpty()) Chip(periodText(filter)) { change(filter.copy(from = "", to = "")) }
        }
        Link(s.pick("Bỏ lọc", "Clear"), { change(JournalFilter()) }, color = Muted)
    }
}

private fun periodText(filter: JournalFilter) = "${displayDate(filter.from).take(5)} – ${displayDate(filter.to).take(5)}"
private fun looseLabel(s: AppStrings) = s.pick("Cần xử lý", "Needs a look")

/** Every choice takes effect at once; the result already stands behind the sheet. */
@Composable
private fun FilterSheet(index: LedgerIndex, filter: JournalFilter, count: Int, typing: Boolean, change: (JournalFilter) -> Unit, close: () -> Unit) {
    val s = LocalStrings.current
    Leaflet(s.pick("Tìm và lọc", "Search and filter"), close, foot = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filter.active) Link(s.pick("Bỏ lọc", "Clear filters"), { change(JournalFilter()) }, color = Rose)
            BigAction(s.pick("Xem ", "Show ") + s.txCount(count), Modifier.weight(1f), onClick = close)
        }
    }) {
        val focus = remember { FocusRequester() }
        Field(s.pick("Tìm nơi chi, ghi chú, thẻ", "Search places, notes, cards"), filter.query, { change(filter.copy(query = it)) }, Modifier.focusRequester(focus))
        if (typing) LaunchedEffect(Unit) { focus.requestFocus() }
        if (index.hasIncome || filter.flow.isNotEmpty()) Segments(
            listOf("" to s.pick("Tất cả", "All"), Kind.EXPENSE.name to s.pick("Tiền ra", "Money out"), Kind.INCOME.name to s.kindTitle(Kind.INCOME)), filter.flow,
        ) { change(filter.copy(flow = it)) }
        val methods by produceState(emptyList<String>(), index) {
            value = withContext(Dispatchers.Default) { index.visible.mapTo(linkedSetOf()) { payerKey(it, index.cards) }.toList() }
        }
        val payers = (methods + filter.payer).filter(String::isNotEmpty).distinct()
        if (payers.isNotEmpty()) Choice(
            s.pick("Trả bằng", "Paid with"), filter.payer, listOf("" to s.pick("Tất cả", "All")) + payers.map { it to payerName(it, index.cards, s) },
        ) { change(filter.copy(payer = it)) }
        if (index.openCount > 0 || filter.open) CheckRow(looseLabel(s), "${index.openCount}", filter.open) { change(filter.copy(open = it)) }
        if (filter.from.isNotEmpty()) Chip(periodText(filter)) { change(filter.copy(from = "", to = "")) }
        Caption(s.categoryField.uppercase(), Antique)
        // One that no entry uses any more can still be picked by the analysis page.
        Pairs(listOf("") + (index.categories + filter.category).filter(String::isNotEmpty).distinct(), Modifier.selectableGroup()) { name, cell ->
            Cell(if (name.isEmpty()) s.pick("Tất cả", "All") else s.categoryLabel(name), if (name.isEmpty()) "journal" else categoryIcon(name), name == filter.category, cell) {
                change(filter.copy(category = name))
            }
        }
    }
}

/** Two cells to a line. */
@Composable
fun <T> Pairs(items: List<T>, modifier: Modifier = Modifier, cell: @Composable (T, Modifier) -> Unit) = Column(modifier, Arrangement.spacedBy(7.dp)) {
    items.chunked(2).forEach { pair ->
        Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(7.dp)) {
            pair.forEach { cell(it, Modifier.weight(1f).fillMaxHeight()) }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** One of several, with its sign. */
@Composable
fun Cell(label: String, icon: String, selected: Boolean, modifier: Modifier = Modifier, role: Role = Role.RadioButton, click: () -> Unit) {
    val shape = Cut(8f)
    Row(
        modifier.heightIn(min = 48.dp).clip(shape).background(if (selected) Jade.copy(alpha = .22f) else InkDeep.copy(alpha = .5f))
            .border(if (selected) 1.6.dp else 1.dp, if (selected) JadeBright else OutlineInk, shape)
            .then(if (role == Role.Checkbox) Modifier.toggleable(selected, role = role) { click() } else Modifier.selectable(selected, role = role, onClick = click))
            .padding(horizontal = 11.dp, vertical = 6.dp),
        Arrangement.spacedBy(9.dp), Alignment.CenterVertically,
    ) {
        Sigil(icon, if (selected) JadeBright else Antique, Modifier.size(18.dp))
        Text(label, Modifier.weight(1f), color = if (selected) Paper else Paper.copy(alpha = .8f), fontSize = 13.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A line to tick, with what it is worth at the end. */
@Composable
fun CheckRow(title: String, amount: String, on: Boolean, change: (Boolean) -> Unit) {
    val shape = Cut(8f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(shape).background(if (on) Jade.copy(alpha = .16f) else InkDeep.copy(alpha = .5f))
            .border(1.dp, if (on) Jade else OutlineInk, shape).toggleable(on, role = Role.Checkbox, onValueChange = change).padding(horizontal = 12.dp, vertical = 7.dp),
        Arrangement.spacedBy(11.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).background(if (on) Jade else InkDeep, Cut(4f)).border(1.2.dp, if (on) JadeBright else Muted, Cut(4f)), Alignment.Center) {
            if (on) Sigil("check", InkDeep, Modifier.size(12.dp))
        }
        Text(title, Modifier.weight(1f), color = Paper, fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(amount, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------- One day ----------

@Composable
fun DayScreen(state: Snapshot, exchange: Exchange, today: LocalDate, date: String, own: Boolean, act: JournalActions, back: () -> Unit) {
    val s = LocalStrings.current
    // Turning the page stays on this screen, so Back leaves at once however many days were looked at.
    var shown by rememberSaveable(date) { mutableStateOf(date) }
    var tab by rememberSaveable(shown) { mutableIntStateOf(0) }
    val journal = rememberJournal(state.index, today, shown, own, JournalFilter())
    val turned = rememberTurn(LocalDate.parse(shown).toEpochDay().toInt())
    val shelf = rememberTurn(tab)
    Column(Modifier.fillMaxSize()) {
        PageHead(monthHeading(LocalDate.parse(shown), today, s), back) {
            IconAction("add", s.pick("Thêm khoản cho ngày này", "Add an entry to this day")) { act.add(shown) }
        }
        PageList(space = 8.dp) {
            item("day") { DayTurner(LocalDate.parse(shown), today) { shown = it.toString() } }
            if (journal == null) return@PageList
            if (journal.count == 0) {
                item("empty") {
                    LedgerPanel(Modifier.turning(turned)) { Quiet(s.dayEmpty); BigAction(s.pick("Ghi khoản chi", "Log an expense")) { act.add(shown) } }
                }
                return@PageList
            }
            val rows = journal.lines.filterIsInstance<JournalLine.Row>().map { it.entry }
            val bills = journal.lines.filterIsInstance<JournalLine.Day>().flatMap { it.splittable }.toSet()
            item("total") { LedgerPanel(Modifier.turning(turned)) { MoneySummary(journal.money, own, exchange, size = 32) } }
            item("tabs") {
                Box(Modifier.turning(turned).padding(top = 4.dp)) {
                    if (bills.isEmpty()) Section(s.txCount(rows.size))
                    else Folio(listOf(s.txCount(rows.size), s.pick("Chia chung", "Split bills")), tab) { tab = it }
                }
            }
            if (tab == 0 || bills.isEmpty()) items(rows, key = Entry::id, contentType = { 0 }) { entry ->
                TransactionRow(entry, state.cards, s, modifier = Modifier.turning(turned).turning(shelf), exchange = exchange, amount = journal.amount(entry), loose = state.index.isOpen(entry)) { act.entry(entry.id) }
            } else item("split-$shown") { Box(Modifier.turning(turned).turning(shelf)) { SplitPicker(rows.filter { it.id in bills }, act.split) } }
        }
    }
}

/** The bills one table shared: tick them, then split them as one. */
@Composable
private fun SplitPicker(bills: List<Entry>, split: (List<String>) -> Unit) {
    val s = LocalStrings.current
    // Bills that were split already would lose that, so they start out unticked.
    var picked by rememberSaveable { mutableStateOf(bills.filter { !it.split }.map { it.id }) }
    val chosen = bills.filter { it.id in picked }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        bills.forEach { bill -> CheckRow(bill.merchant, moneyText(bill.amount, bill.currency), bill.id in picked) { on -> picked = if (on) picked + bill.id else picked - bill.id } }
        val sum = amountsText(chosen.groupBy(Entry::currency).mapValues { (_, rows) -> rows.sumOf(Entry::amount) })
        BigAction(
            if (chosen.isEmpty()) s.pickOneBillError else s.pick("Chia ${chosen.size} khoản · $sum", (if (chosen.size == 1) "Split 1 bill" else "Split ${chosen.size} bills") + " · $sum"),
            Modifier.padding(top = 6.dp), enabled = chosen.isNotEmpty(),
        ) { split(chosen.map(Entry::id)) }
    }
}

/** The day in the middle of its neighbours; a press on one of them turns to it. Days to come are locked. */
@Composable
private fun DayTurner(day: LocalDate, today: LocalDate, turn: (LocalDate) -> Unit) {
    val s = LocalStrings.current
    val near = dayName(day, today, s)
    val name = weekdayName(day.dayOfWeek, s).let { if (near == it) it else "$it · $near" }
    val shape = Cut(18f)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Brush.linearGradient(listOf(PanelRaised, Panel, InkDeep))).border(1.2.dp, Antique.copy(alpha = .7f), shape)
            .hudFiligree(accent = AntiqueBright, bracketLength = 14.dp, inset = 5.dp, cornerCut = 18.dp).padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DayBeside(day.minusDays(1), s.pick("Ngày trước", "Previous day"), "back", true, turn)
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
            Box(Modifier.size(104.dp), Alignment.Center) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(CarmineBright, Carmine, CarmineDeep)), DiamondShape()).border(1.4.dp, AntiqueBright, DiamondShape()))
                Figure("${day.dayOfMonth}", Modifier.width(64.dp), size = 40, center = true)
            }
            Text(name, color = AntiqueBright, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val ahead = day < today
        DayBeside(day.plusDays(1), s.pick("Ngày sau", "Next day"), if (ahead) "arrow" else "lock", ahead, turn)
    }
}

@Composable
private fun DayBeside(day: LocalDate, label: String, icon: String, enabled: Boolean, turn: (LocalDate) -> Unit) {
    val s = LocalStrings.current
    Column(
        Modifier.width(76.dp).then(if (enabled) Modifier.tactileClickable(pressedScale = .92f) { turn(day) } else Modifier.semantics { disabled() })
            .semantics { contentDescription = "$label, ${displayDate(day.toString())}" }.padding(vertical = 8.dp).alpha(if (enabled) 1f else .45f),
        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
    ) {
        Headline("${day.dayOfMonth}", Modifier.clearAndSetSemantics {}, size = 28, color = Paper.copy(alpha = .8f))
        Text(s.shortWeekday(day.dayOfWeek), Modifier.clearAndSetSemantics {}, color = Muted, fontSize = 12.5.sp)
        Sigil(icon, Antique, Modifier.padding(top = 4.dp).size(16.dp))
    }
}

/** The name behind a [payerKey]; a card that is gone keeps none. */
fun payerName(key: String, cards: List<WalletCard>, s: AppStrings): String =
    PayMethod.of(key)?.let(s::methodLabel) ?: cards.firstOrNull { key == "card:${it.id}" }?.name ?: s.unknownCardLabel

/** Carmine seal at the shoulder of a crest: this one still needs an answer. */
private fun Modifier.looseMark(on: Boolean): Modifier = if (!on) this else drawWithContent {
    drawContent()
    val at = Offset(size.width * .86f, size.height * .16f)
    drawDiamond(at, 6.5.dp.toPx(), InkDeep)
    drawDiamond(at, 4.8.dp.toPx(), CarmineBright)
}

/** One entry. [amount] is what it counts for, which is less than the bill once that is split. */
@Composable
fun TransactionRow(
    entry: Entry, cards: List<WalletCard>, s: AppStrings,
    showDate: Boolean = false, modifier: Modifier = Modifier, exchange: Exchange = Exchange(), amount: Long = entry.amount, loose: Boolean = false, open: () -> Unit,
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
            DiamondIconCrest(icon, color, Modifier.size(38.dp).looseMark(loose))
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
                    prefix + moneyText(amount, entry.currency),
                    color = when (entry.effectiveKind) {
                        Kind.REFUND, Kind.INCOME -> JadeBright
                        Kind.TOPUP -> Antique
                        Kind.VOID -> Muted
                        else -> Paper
                    },
                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                )
                dualMoneyText(amount, entry.currency, exchange)?.let { alt ->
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
