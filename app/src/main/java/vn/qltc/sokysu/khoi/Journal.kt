package vn.qltc.sokysu.khoi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SpendingValue
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.journalLines
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.payerKey
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.data.totals
import vn.qltc.sokysu.data.weekdayName
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfColors
import vn.qltc.sokysu.khoi.ef.EfEmpty
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFixedText
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIconButton
import vn.qltc.sokysu.khoi.ef.EfIconTone
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfOption
import vn.qltc.sokysu.khoi.ef.EfRule
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSegmented
import vn.qltc.sokysu.khoi.ef.EfSelectBar
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTabs
import vn.qltc.sokysu.khoi.ef.EfTextField
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.drawGrid
import vn.qltc.sokysu.khoi.ef.drawRim
import vn.qltc.sokysu.khoi.ef.drawSlab
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.khoi.ef.efSlab
import vn.qltc.sokysu.khoi.ef.gridPoints
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.turning
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.MoneyRows
import vn.qltc.sokysu.ui.payerName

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

/** Side margins stand on each line, so the panels among them can run out to the screen's edge. */
private val LINE = Modifier.padding(horizontal = EfSpace.gutter)
private val LIST_END = PaddingValues(bottom = 32.dp)

private enum class JournalAsk { SEARCH, FILTER }

@Composable
fun JournalScreen(state: Snapshot, view: Overview, today: LocalDate, own: Boolean, filter: JournalFilter, act: JournalActions) {
    val s = LocalStrings.current
    val index = state.index
    val journal = rememberJournal(index, today, null, own, filter)
    var asking by rememberSaveable { mutableStateOf<JournalAsk?>(null) }
    Column(Modifier.fillMaxSize()) {
        EfHeader(s.journalTitle) {
            if (index.visible.isEmpty()) return@EfHeader
            EfHeaderButton(EfIcons.Search, s.pick("Tìm", "Search"), { asking = JournalAsk.SEARCH })
            val label = if (filter.active) s.pick("Lọc, đang lọc", "Filter, on") else s.pick("Lọc", "Filter")
            EfHeaderButton(EfIcons.Filter, label, { asking = JournalAsk.FILTER }, Modifier.filterMark(filter.active))
        }
        when {
            index.visible.isEmpty() -> EfEmpty(
                s.journalEmpty, LINE.weight(1f), icon = EfIcons.Bill, action = s.pick("Ghi khoản chi", "Log an expense"), actionIcon = EfIcons.Plus,
            ) { act.add(null) }
            journal == null -> Unit
            !journal.filter.active -> WholeJournal(journal, index, today, view.exchange, own, act)
            // Another filter starts from the top again.
            else -> key(journal.filter) { FoundEntries(journal, index, today, view.exchange, own, act) }
        }
    }
    asking?.let { FilterSheet(index, filter, journal?.count ?: 0, it == JournalAsk.SEARCH, act.filter) { asking = null } }
}

@Composable
private fun WholeJournal(journal: JournalView, index: LedgerIndex, today: LocalDate, exchange: Exchange, own: Boolean, act: JournalActions) {
    val s = LocalStrings.current
    val newest = journal.lines.first()
    val room = rememberNameRoom()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = LIST_END) {
        items(
            journal.lines, key = { if (it is JournalLine.Day) "day-" + it.date else (it as JournalLine.Row).entry.id },
            contentType = { if (it === newest) 2 else if (it is JournalLine.Day) 1 else 0 },
        ) { line ->
            when (line) {
                is JournalLine.Row -> EntryBar(line.entry, journal.amount(line.entry), index.isOpen(line.entry), s, exchange, room, LINE.padding(bottom = EfSpace.bars)) { act.entry(line.entry.id) }
                is JournalLine.Day -> Column {
                    val sum = journal.days.getValue(line.date)
                    if (sum.month) EfSection(monthName(sum.date, today, s), LINE, above = if (line === newest) 8.dp else 22.dp)
                    if (line === newest) NewestDay(sum, today, exchange, own) { act.day(line.date) } else DayHead(sum, today, exchange) { act.day(line.date) }
                }
            }
        }
    }
}

/** "Tháng 12", with the year once it is not the current one. */
private fun monthName(date: LocalDate, today: LocalDate, s: AppStrings): String {
    val name = date.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    return if (date.year == today.year) s.pick("Tháng ${date.monthValue}", name) else s.pick("Tháng ${date.monthValue}.${date.year}", "$name ${date.year}")
}

/** "Hôm nay", "Hôm qua" or the weekday. */
internal fun dayName(date: LocalDate, today: LocalDate, s: AppStrings): String =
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
        if (total == null) sign + amountsText(sums)
        else (if (single) "" else APPROX) + sign + moneyText(abs(total), if (single) sums.keys.first() else exchange.report),
        incoming,
    )
}

/** The newest day stands out: its number on yellow that runs in from the edge, its total on the one inverted panel. */
@Composable
private fun NewestDay(sum: DaySum, today: LocalDate, exchange: Exchange, own: Boolean, open: () -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val (spent, earned) = remember(sum, exchange) { dayMoney(sum.spent, exchange, false) to dayMoney(sum.earned, exchange, true) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // The panel is inverted, so its green comes from the other surface.
    val green = (if (colors.dark) EfColors.Light else EfColors.Dark).successText
    val name = dayName(sum.date, today, s) + if (own) "" else " · " + s.totalBill
    Row(
        Modifier.padding(end = EfSpace.gutter, bottom = 8.dp).fillMaxWidth().heightIn(min = 112.dp)
            .clickable(source, null, role = Role.Button, onClick = open)
            .clearAndSetSemantics { contentDescription = listOfNotNull(name, displayDate(sum.date.toString()), spent?.text, earned?.text, s.txCount(sum.count)).joinToString(", ") }
            .drawWithCache {
                val slab = Path().apply { lineTo(156.dp.toPx(), 0f); lineTo(134.dp.toPx(), size.height); lineTo(0f, size.height); close() }
                val hatch = efHatch(Color.Black.copy(alpha = .12f))
                val grey = efHatch(Color(0x24808080))
                val edge = 120.dp.toPx()
                onDrawBehind {
                    drawRect(colors.selected)
                    drawRect(grey, Offset(size.width - edge, 0f), Size(edge, size.height))
                    drawRim(colors.controlRim, 0f)
                    drawSlab(slab, hatch)
                    if (pressed) drawRect(Color.Black.copy(alpha = .16f))
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Centred on the lower, narrower part of the yellow, so that two wide digits stay clear of its slanted edge.
        Box(Modifier.width(150.dp), Alignment.Center) { EfFixedText("${sum.date.dayOfMonth}", EfFill.ink, 88.dp, 72.dp) }
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 8.dp), Arrangement.spacedBy(4.dp), Alignment.End) {
            Text(name, color = colors.selectedMuted, style = EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis)
            (spent ?: earned)?.let {
                EfNumber(it.text.replace('\u00a0', ' '), null, size = 42.dp, grid = false, ink = if (it.incoming) green else colors.selectedText)
            }
            if (spent != null) earned?.let { Text(it.text, color = green, style = EfType.barStrong.tabular(), maxLines = 1) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(s.txCount(sum.count), color = colors.selectedMuted, style = EfType.ui, maxLines = 1)
                Icon(EfIcons.ChevronRight, null, Modifier.size(14.dp), colors.selectedMuted)
            }
        }
    }
}

@Composable
private fun DayHead(sum: DaySum, today: LocalDate, exchange: Exchange, open: () -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val (spent, earned) = remember(sum, exchange) { dayMoney(sum.spent, exchange, false) to dayMoney(sum.earned, exchange, true) }
    val name = dayName(sum.date, today, s)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        // The space around the line belongs to it, which makes it tall enough to press.
        Modifier.clickable(source, null, role = Role.Button, onClick = open)
            .clearAndSetSemantics { contentDescription = listOfNotNull(name, displayDate(sum.date.toString()), earned?.text, spent?.text).joinToString(", ") }
            .drawBehind { if (pressed) drawRect(colors.text.copy(alpha = .08f)) }
            .then(LINE).padding(top = 8.dp, bottom = 6.dp).fillMaxWidth().heightIn(min = 34.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.widthIn(min = 46.dp), Alignment.Center) { EfFixedText("${sum.date.dayOfMonth}", colors.text, 30.dp, 34.dp) }
        Text(name, color = colors.textMuted, style = EfType.ui, maxLines = 1)
        EfRule(Modifier.weight(1f))
        Row(Modifier.widthIn(max = 220.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            listOfNotNull(earned, spent).forEach {
                // Of two, the smaller one is the one worth reading in full.
                val room = if (it === spent && earned != null) Modifier.widthIn(max = 110.dp) else Modifier.weight(1f, fill = false)
                Text(
                    it.text, room, color = if (it.incoming) colors.successText else colors.text,
                    style = EfType.barStrong.tabular(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(EfIcons.ChevronRight, null, Modifier.padding(end = 12.dp).size(14.dp), colors.textMuted)
        }
    }
}

/** Tells what an entry can show beside its name, on a small phone or with large text. */
private class NameRoom(private val measurer: TextMeasurer, private val density: Density, private val bar: Int) {
    /** In dp. */
    fun wide(text: String, style: androidx.compose.ui.text.TextStyle) = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width / density.density

    /** Whether [name], or enough of it to know it by, stands on one line with [beside] dp behind it. Head and margins take 84 dp. */
    fun leaves(name: String, beside: Float) = bar - 84 - beside >= minOf(wide(name, EfType.bar), 120 * density.fontScale)

    /** Whether [name] stands on one line of a [Tile] that takes half of a sheet. */
    fun halves(name: String) = (bar - 21) / 2 - 54 >= wide(name, EfType.bar)
}

@Composable
private fun rememberNameRoom(): NameRoom {
    val measurer = rememberTextMeasurer(64)
    val density = LocalDensity.current
    val bar = LocalConfiguration.current.screenWidthDp - 32
    return remember(measurer, density, bar) { NameRoom(measurer, density, bar) }
}

/**
 * One entry on one line. [amount] is what it counts for. The orange mark at its head says that a card or a category is
 * missing. [lead] replaces the category's icon with a time or a day. Where [room] is short, the name comes first: the converted
 * amount goes, then the sign for a split or a transfer, and at last the name takes a second line.
 */
@Composable
private fun EntryBar(
    entry: Entry, amount: Long, loose: Boolean, s: AppStrings, exchange: Exchange, room: NameRoom, modifier: Modifier = Modifier, lead: String? = null, open: () -> Unit,
) {
    val colors = Ef.colors
    val kind = entry.effectiveKind
    val incoming = kind == Kind.INCOME || kind == Kind.REFUND
    val state = listOfNotNull(
        if (kind == Kind.EXPENSE || kind == Kind.INCOME) s.categoryLabel(entry.category) else s.kindTitle(kind),
        s.splitSuffix.takeIf { entry.split }, looseLabel(s).takeIf { loose },
    ).joinToString(", ")
    val void = kind == Kind.VOID
    val figure = (if (incoming) "+" else "") + moneyText(amount, entry.currency)
    val converted = remember(amount, entry.currency, exchange) { if (void) null else dualMoneyText(amount, entry.currency, exchange) }
    val sign = if (kind == Kind.TOPUP) EfIcons.Transfer else EfIcons.Split.takeIf { entry.split && kind == Kind.EXPENSE }
    /** 0 shows everything, 1 leaves out the converted amount, 2 the sign as well; -1 is too little for one line. */
    val cut = remember(room, entry, figure, converted, s) {
        val money = room.wide(figure, EfType.barStrong.tabular())
        val mark = if (void) room.wide(s.voidedLabel, EfType.ui) + 6 else if (sign != null) 21f else 0f
        val both = maxOf(money, converted?.let { room.wide(it, EfType.ui.tabular()) } ?: 0f)
        listOfNotNull(both + mark, money + mark, money.takeUnless { void }).indexOfFirst { room.leaves(entry.merchant, it) }
    }
    val end = @Composable {
        Row(Modifier.padding(end = 4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (void) Text(s.voidedLabel, color = colors.textMuted, style = EfType.ui, maxLines = 1)
            // Moved between the user's own pockets: no gain, so no plus and no green.
            val ink = if (incoming) colors.successText else if (kind == Kind.EXPENSE) colors.text else colors.textMuted
            if (cut == 0 || cut == 1) sign?.let { Icon(it, null, Modifier.size(15.dp), ink) }
            Column(horizontalAlignment = Alignment.End) {
                Text(figure, color = ink, style = EfType.barStrong.tabular(), textDecoration = TextDecoration.LineThrough.takeIf { void }, maxLines = 1)
                if (cut == 0) converted?.let { Text(it, color = colors.textMuted, style = EfType.ui.tabular(), maxLines = 1) }
            }
        }
    }
    val bar = modifier.arriving(entry.id, EfFill.accent).semantics { stateDescription = state }.looseMark(loose)
    val icon = if (lead != null) null else if (kind == Kind.TOPUP) EfIcons.CreditCard else efCategoryIcon(entry.category)
    if (cut >= 0) EfBar(entry.merchant, bar, icon, lead, muted = void, onClick = open, control = end)
    else TileFrame(entry.merchant, bar, icon, lead, wide = true, muted = void, onClick = open) { Box(Modifier.padding(end = 8.dp)) { end() } }
}

private fun looseLabel(s: AppStrings) = s.pick("Cần xử lý", "Needs a look")

private val NOTIFY = Color(0xFFFF7500)

/** Orange square on its tip in the corner of a bar's head: this one still needs an answer. */
internal fun Modifier.looseMark(on: Boolean): Modifier = if (!on) this else then(LINE_MARK)

private val LINE_MARK = Modifier.drawWithContent {
    drawContent()
    drawTip(Offset(37.5.dp.toPx(), 8.5.dp.toPx()), 7.dp, NOTIFY)
}

private fun Modifier.filterMark(on: Boolean): Modifier = if (!on) this else drawWithContent {
    drawContent()
    val at = Offset(size.width - 11.5.dp.toPx(), 11.5.dp.toPx())
    drawTip(at, 11.dp, EfFill.ink)
    drawTip(at, 9.dp, EfFill.accent)
}

private fun DrawScope.drawTip(at: Offset, side: Dp, color: Color) = rotate(45f, at) {
    val edge = side.toPx()
    drawRect(color, at - Offset(edge / 2, edge / 2), Size(edge, edge))
}

// ---------- Search and filter ----------

@Composable
private fun FoundEntries(journal: JournalView, index: LedgerIndex, today: LocalDate, exchange: Exchange, own: Boolean, act: JournalActions) {
    val s = LocalStrings.current
    val rows = remember(journal) { journal.lines.filterIsInstance<JournalLine.Row>().map { it.entry } }
    val parts = remember(journal, exchange) { moneyParts(journal.money, exchange) }
    if (rows.isEmpty()) return Column {
        FilterChips(journal.filter, index.cards, act.filter)
        EfEmpty(
            s.pick("Không có giao dịch nào khớp.", "Nothing matches."), LINE.weight(1f), icon = EfIcons.Search,
            action = s.pick("Bỏ lọc", "Clear filters"), actionIcon = EfIcons.Reset,
        ) { act.filter(JournalFilter()) }
    }
    val room = rememberNameRoom()
    val bars = rememberBarRoom()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = LIST_END) {
        item("total") { FoundTotal(parts.first(), journal.filter, own) }
        item("chips") { FilterChips(journal.filter, index.cards, act.filter) }
        val more = parts.flatMap { part -> part.figures.map { part to it } }.drop(1)
        val notes = moneyNotes(journal.money, parts, s)
        if (more.isNotEmpty() || notes.isNotEmpty()) item("more") {
            Column(LINE.padding(bottom = 4.dp), Arrangement.spacedBy(EfSpace.bars)) {
                more.forEach { (part, figure) ->
                    val title = part.title(own, s)
                    // The label above says already that it is money out; whose part of it must stay readable.
                    EfBar(if (bars.forTitle(title, figure.second)) title else title.substringAfterLast(" · "), lead = figure.first, control = {
                        Text(
                            figure.second, Modifier.padding(end = 4.dp), color = if (part.incoming) Ef.colors.successText else Ef.colors.text,
                            style = EfType.barStrong.tabular(), maxLines = 1,
                        )
                    })
                }
                notes.forEach { Text(it, Modifier.padding(top = 3.dp), color = Ef.colors.textMuted, style = EfType.ui) }
            }
        }
        item("count") { EfSection(s.txCount(rows.size), LINE, above = 14.dp) }
        itemsIndexed(rows, key = { _, it -> it.id }, contentType = { _, _ -> 0 }) { at, entry ->
            Column {
                // The head of a line has room for day and month only.
                val year = entry.date.take(4)
                if (year != (rows.getOrNull(at - 1)?.date ?: today.toString()).take(4)) EfSection(year, LINE)
                EntryBar(entry, journal.amount(entry), index.isOpen(entry), s, exchange, room, LINE.padding(bottom = EfSpace.bars), displayDate(entry.date).take(5)) { act.entry(entry.id) }
            }
        }
    }
}

@Composable
private fun FoundTotal(part: MoneyPart, filter: JournalFilter, own: Boolean) {
    val icon = when {
        filter.category.isNotEmpty() -> efCategoryIcon(filter.category)
        filter.open -> EfIcons.Exclaim
        part.incoming -> EfIcons.Coins
        filter.query.isNotBlank() -> EfIcons.Search
        else -> EfIcons.Bill
    }
    Box(Modifier.fillMaxWidth().height(206.dp).clipToBounds().efSlab(.743f, .5f)) {
        Icon(icon, null, Modifier.align(Alignment.BottomEnd).offset(14.dp, 16.dp).size(172.dp), EfFill.ink)
        // Never wider than the dark part at the height of the digits.
        Box(Modifier.fillMaxWidth(.63f).padding(start = 28.dp, top = 18.dp)) {
            EfNumber(part.figures.first().second.replace('\u00a0', ' '), part.title(own, LocalStrings.current).uppercase(), size = 72.dp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChips(filter: JournalFilter, cards: List<WalletCard>, change: (JournalFilter) -> Unit) {
    val s = LocalStrings.current
    Row(LINE.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            if (filter.query.isNotBlank()) FilterChip("“${filter.query.trim()}”") { change(filter.copy(query = "")) }
            if (filter.category.isNotEmpty()) FilterChip(s.categoryLabel(filter.category)) { change(filter.copy(category = "")) }
            if (filter.payer.isNotEmpty()) FilterChip(payerName(filter.payer, cards, s)) { change(filter.copy(payer = "")) }
            if (filter.flow.isNotEmpty()) FilterChip(if (filter.flow == Kind.INCOME.name) s.kindTitle(Kind.INCOME) else s.pick("Tiền ra", "Money out")) { change(filter.copy(flow = "")) }
            if (filter.open) FilterChip(looseLabel(s)) { change(filter.copy(open = false)) }
            if (filter.from.isNotEmpty()) FilterChip(periodText(filter)) { change(filter.copy(from = "", to = "")) }
        }
        Box(Modifier.heightIn(min = EfSpace.touch).clickable(null, null, role = Role.Button) { change(JournalFilter()) }, Alignment.Center) {
            Text(s.pick("Bỏ lọc", "Clear"), color = Ef.colors.textMuted, style = EfType.ui, maxLines = 1)
        }
    }
}

private fun periodText(filter: JournalFilter) = "${displayDate(filter.from).take(5)} – ${displayDate(filter.to).take(5)}"

@Composable
private fun FilterChip(text: String, clear: () -> Unit) {
    val s = LocalStrings.current
    Box(
        Modifier.heightIn(min = EfSpace.touch).clickable(null, null, role = Role.Button, onClick = clear)
            .clearAndSetSemantics { contentDescription = s.pick("Bỏ lọc $text", "Clear $text") },
        Alignment.Center,
    ) {
        Row(
            Modifier.heightIn(min = 32.dp).background(EfFill.paper, CircleShape).efRim(Ef.colors.controlRim, 100.dp).padding(horizontal = 12.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            Text(text, Modifier.weight(1f, fill = false), color = EfFill.ink, style = EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(EfIcons.Close, null, Modifier.size(12.dp), EfFill.ink)
        }
    }
}

/** Every choice takes effect at once; the result already stands behind the sheet. */
@Composable
private fun FilterSheet(index: LedgerIndex, filter: JournalFilter, count: Int, typing: Boolean, change: (JournalFilter) -> Unit, close: () -> Unit) {
    val s = LocalStrings.current
    EfSheet(s.pick("Tìm và lọc", "Search and filter"), close, foot = {
        EfIconButton(EfIcons.Reset, s.pick("Bỏ lọc", "Clear filters"), { change(JournalFilter()) }, tone = EfIconTone.Secondary, size = EfSize.Large)
        EfButton(s.pick("Xem ", "Show ") + s.txCount(count), close, Modifier.weight(1f), EfIcons.Search, size = EfSize.Large)
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.x3)) {
            val focus = remember { FocusRequester() }
            val hint = s.pick("Tìm nơi chi, ghi chú, thẻ", "Search places, notes, cards")
            EfTextField(filter.query, { change(filter.copy(query = it)) }, null, Modifier.focusRequester(focus), placeholder = hint, description = hint, icon = EfIcons.Search, clearable = true)
            if (typing) LaunchedEffect(Unit) { focus.requestFocus() }
            val flows = listOf("", Kind.EXPENSE.name, Kind.INCOME.name)
            if (index.hasIncome || filter.flow.isNotEmpty()) EfSegmented(
                listOf(s.pick("Tất cả", "All"), s.pick("Tiền ra", "Money out"), s.kindTitle(Kind.INCOME)), flows.indexOf(filter.flow),
                { change(filter.copy(flow = flows[it])) }, s.pick("Dòng tiền", "Direction"), Modifier.fillMaxWidth(),
            )
            val methods by produceState(emptyList<String>(), index) {
                value = withContext(Dispatchers.Default) { index.visible.mapTo(linkedSetOf()) { payerKey(it, index.cards) }.toList() }
            }
            val payers = (methods + filter.payer).filter(String::isNotEmpty).distinct()
            if (payers.isNotEmpty()) EfSelectBar(
                s.pick("Trả bằng", "Paid with"),
                listOf(EfOption("", s.pick("Tất cả", "All"))) + payers.map { EfOption(it, payerName(it, index.cards, s)) },
                filter.payer, { change(filter.copy(payer = it)) }, icon = EfIcons.CreditCard,
            )
            val every = s.pick("Mọi danh mục", "Every category")
            val whole = rememberNameRoom().halves(every)
            // One that no entry uses any more can still be picked by the analysis page.
            Pairs(listOf("") + (index.categories + filter.category).filter(String::isNotEmpty).distinct(), Modifier.selectableGroup()) { name, cell ->
                Tile(
                    if (name.isNotEmpty()) s.categoryLabel(name) else if (whole) every else s.pick("Tất cả", "All"),
                    if (name.isNotEmpty()) cell else cell.semantics { contentDescription = every }, if (name.isNotEmpty()) efCategoryIcon(name) else EfIcons.Grid,
                    selected = name == filter.category, role = Role.RadioButton,
                ) { change(filter.copy(category = name)) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                if (index.openCount > 0 || filter.open) {
                    val loose = remember(s, index.openCount) { switchGroup("${looseLabel(s)} · ${index.openCount}", s) }
                    // The sheet floats 8 dp inside the margins of the screen.
                    SwitchBar(loose, filter.open, rememberGroupFit(listOf(loose), barWidth() - 16.dp)) { change(filter.copy(open = it)) }
                }
                if (filter.from.isNotEmpty()) EfBar(
                    periodText(filter), Modifier.semantics { stateDescription = s.pick("Bấm để bỏ", "Press to clear") }, EfIcons.Calendar, tail = EfIcons.Close,
                    onClick = { change(filter.copy(from = "", to = "")) },
                )
            }
        }
    }
}

// ---------- One day ----------

@Composable
fun DayScreen(state: Snapshot, view: Overview, today: LocalDate, date: String, own: Boolean, act: JournalActions, back: () -> Unit) {
    val s = LocalStrings.current
    // Turning the page stays on this screen, so Back leaves at once however many days were looked at.
    var shown by rememberSaveable(date) { mutableStateOf(date) }
    var tab by rememberSaveable(shown) { mutableIntStateOf(0) }
    val journal = rememberJournal(state.index, today, shown, own, JournalFilter())
    val add = s.pick("Thêm khoản cho ngày này", "Add an entry to this day")
    val room = rememberNameRoom()
    val turned = rememberTurn(LocalDate.parse(shown).toEpochDay().toInt())
    val shelf = rememberTurn(tab)
    Column(Modifier.fillMaxSize()) {
        EfHeader(monthName(LocalDate.parse(shown), today, s), leading = { EfHeaderButton(EfIcons.ArrowLeft, s.back, back) }) {
            EfHeaderButton(EfIcons.Plus, add, { act.add(shown) })
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = LIST_END) {
            item("day") { DayTurner(LocalDate.parse(shown), today) { shown = it.toString() } }
            if (journal == null) return@LazyColumn
            if (journal.count == 0) {
                item("empty") {
                    EfEmpty(s.dayEmpty, LINE.turning(turned).padding(top = 16.dp), icon = EfIcons.Calendar, action = s.pick("Ghi khoản chi", "Log an expense"), actionIcon = EfIcons.Plus) { act.add(shown) }
                }
                return@LazyColumn
            }
            val rows = journal.lines.filterIsInstance<JournalLine.Row>().map { it.entry }
            val bills = journal.lines.filterIsInstance<JournalLine.Day>().flatMap { it.splittable }.toSet()
            item("total") { Box(LINE.turning(turned).padding(top = 12.dp)) { MoneySummary(journal.money, own, view.exchange, size = 34) } }
            item("tabs") {
                Box(LINE.turning(turned)) {
                    if (bills.isEmpty()) EfSection(s.txCount(rows.size))
                    else EfTabs(listOf(s.txCount(rows.size), s.pick("Chia chung", "Split bills")), tab, { tab = it })
                }
            }
            if (tab == 0 || bills.isEmpty()) items(rows, key = Entry::id, contentType = { 0 }) { entry ->
                EntryBar(entry, journal.amount(entry), state.index.isOpen(entry), s, view.exchange, room, LINE.turning(turned).turning(shelf).padding(bottom = EfSpace.bars), entry.time) { act.entry(entry.id) }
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
    Column(LINE, Arrangement.spacedBy(EfSpace.bars)) {
        bills.forEach { bill -> CheckBar(bill.merchant, moneyText(bill.amount, bill.currency), bill.id in picked) { on -> picked = if (on) picked + bill.id else picked - bill.id } }
        val sum = amountsText(chosen.groupBy(Entry::currency).mapValues { (_, rows) -> rows.sumOf(Entry::amount) })
        EfButton(
            if (chosen.isEmpty()) s.pickOneBillError else s.pick("Chia ${chosen.size} khoản · $sum", (if (chosen.size == 1) "Split 1 bill" else "Split ${chosen.size} bills") + " · $sum"),
            { split(chosen.map(Entry::id)) }, Modifier.fillMaxWidth().padding(top = 7.dp), EfIcons.Split, EfTone.Secondary, enabled = chosen.isNotEmpty(),
        )
    }
}

/** The day in the middle of its neighbours; a press on one of them turns to it. Days to come are locked. */
@Composable
private fun DayTurner(day: LocalDate, today: LocalDate, turn: (LocalDate) -> Unit) {
    val s = LocalStrings.current
    val near = dayName(day, today, s)
    val name = weekdayName(day.dayOfWeek, s).let { if (near == it) it else "$it · $near" }
    BoxWithConstraints(Modifier.fillMaxWidth().height(236.dp)) {
        // A third of the width keeps two digits clear of both slanted edges.
        val digits = (maxWidth / 3).coerceAtMost(142.dp)
        // The label may be as long as the yellow is wide at its height, less 8 dp at either end.
        val room = maxWidth * .464f - 16.dp
        Spacer(Modifier.matchParentSize().drawWithCache {
            val slab = Path().apply {
                moveTo(size.width * .321f, 0f); lineTo(size.width * .821f, 0f); lineTo(size.width * .67f, size.height); lineTo(size.width * .17f, size.height); close()
            }
            val hatch = efHatch(Color.Black.copy(alpha = .12f))
            val plate = Size(size.width, (digits * .8f + 14.dp).toPx())
            val dots = gridPoints(plate)
            onDrawBehind {
                drawSlab(slab, hatch)
                // The squares behind the number end where the yellow does; on the page beside it they would be stray dots.
                clipPath(slab) { translate(top = 8.dp.toPx()) { drawGrid(dots, EfFill.ink.copy(alpha = .13f), plate) } }
            }
        })
        Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp)) {
            LabelScale(1f) {
                Fitted(listOf(name.uppercase()), room) { EfNumber("${day.dayOfMonth}", name.uppercase(), size = digits, tone = EfNumberTone.OnSlab, grid = false) }
            }
        }
        DayBeside(day.minusDays(1), s.pick("Ngày trước", "Previous day"), EfIcons.ArrowLeft, true, Modifier.align(Alignment.TopStart).padding(start = 16.dp), turn)
        val ahead = day < today
        DayBeside(day.plusDays(1), s.pick("Ngày sau", "Next day"), if (ahead) EfIcons.ArrowRight else EfIcons.Lock, ahead, Modifier.align(Alignment.TopEnd).padding(end = 16.dp), turn)
    }
}

@Composable
private fun DayBeside(day: LocalDate, label: String, icon: ImageVector, enabled: Boolean, modifier: Modifier, turn: (LocalDate) -> Unit) {
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Column(
        modifier.widthIn(min = EfSpace.touch).clickable(source, null, enabled, role = Role.Button) { turn(day) }
            .semantics { contentDescription = "$label, ${displayDate(day.toString())}" }
            .padding(top = 46.dp).alpha(if (enabled) 1f else .4f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EfFixedText("${day.dayOfMonth}", Ef.colors.text.copy(alpha = if (pressed) 1f else .62f), 52.dp, 48.dp)
        Text(s.shortWeekday(day.dayOfWeek), Modifier.clearAndSetSemantics {}, style = EfType.ui, maxLines = 1)
        Icon(icon, null, Modifier.padding(top = 8.dp).size(22.dp), Ef.colors.text)
    }
}
