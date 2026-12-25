package vn.qltc.sokysu.ui

import vn.qltc.sokysu.data.Overview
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
import androidx.compose.runtime.saveable.listSaver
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.JournalLine
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.journalLines
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.widget.WidgetPanel

/** Narrows the journal; the analysis page opens it with the slice behind a number. */
data class JournalFilter(
    val query: String = "", val category: String = "", val open: Boolean = false, val from: String = "", val to: String = "",
    /** Kind name to show only money out or only money in. */
    val flow: String = "",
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
                (!open || index.isOpen(entry)) &&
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
            { listOf(it.query, it.category, it.open, it.from, it.to, it.flow) },
            { JournalFilter(it[0] as String, it[1] as String, it[2] as Boolean, it[3] as String, it[4] as String, it[5] as String) },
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
                is JournalLine.Row -> TransactionRow(line.entry, state.cards, s) { openEntry(line.entry.id) }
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

@Composable
fun TransactionRow(
    entry: Entry, cards: List<WalletCard>, s: AppStrings,
    showDate: Boolean = false, modifier: Modifier = Modifier, open: () -> Unit,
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

class JournalActions(
    val filter: (JournalFilter) -> Unit, val day: (String) -> Unit, val entry: (String) -> Unit, val split: (List<String>) -> Unit,
    /** Opens quick add; null means now, a date means that day. */
    val add: (String?) -> Unit,
)

@Composable
fun JournalScreen(state: Snapshot, view: Overview, today: LocalDate, own: Boolean, filter: JournalFilter, act: JournalActions) =
    OldPage(LocalStrings.current.tabJournal) {
        JournalPage(state, today, null, own, filter, act.filter, act.day, act.entry, act.split, view.exchange) { act.add(null) }
    }

@Composable
fun DayScreen(state: Snapshot, view: Overview, today: LocalDate, date: String, own: Boolean, act: JournalActions, back: () -> Unit) =
    OldPage(displayDate(date), back) {
        JournalPage(state, today, date, own, JournalFilter(), {}, act.day, act.entry, act.split, view.exchange) { act.add(date) }
    }
