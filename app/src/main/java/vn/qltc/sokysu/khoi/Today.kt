package vn.qltc.sokysu.khoi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import kotlin.math.abs
import vn.qltc.sokysu.ChangeTag
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.arriving
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.Analysis
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Review
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.Tone
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.decimal
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.insights
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.owed
import vn.qltc.sokysu.data.totals
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfDay
import vn.qltc.sokysu.khoi.ef.EfDays
import vn.qltc.sokysu.khoi.ef.EfEmpty
import vn.qltc.sokysu.khoi.ef.EfEmptyLine
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfGauge
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfHero
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfLoading
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTabs
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.EfWaiting
import vn.qltc.sokysu.khoi.ef.efBleed
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efFocusRing
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.rememberRolling
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.turning
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.firstMonthNote
import vn.qltc.sokysu.ui.owedText

class TodayActions(
    val goals: () -> Unit, val closeDay: (LocalDate) -> Unit, val add: () -> Unit, val repeat: (Entry) -> Unit,
    val insight: (Insight) -> Unit, val analysis: () -> Unit, val journal: () -> Unit,
    val entry: (String) -> Unit, val demo: () -> Unit, val guide: () -> Unit, val sync: SyncState,
    val settings: () -> Unit, val syncNow: () -> Unit,
    val savings: () -> Unit = {}, val debts: () -> Unit = {},
)

/** One screen, one question: how is today going, and what is the next small step? */
@Composable
fun TodayScreen(state: Snapshot, view: Overview, today: LocalDate, act: TodayActions) {
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize()) {
        EfHeader(s.tabDashboard) {
            // The sample ledger is never sent anywhere.
            if (!state.demo) SyncButton(state.pending, act.sync, act.syncNow)
            if (state.goals.isEmpty()) EfHeaderButton(EfIcons.Target, s.pick("Mục tiêu tháng", "Monthly goals"), act.savings)
            EfHeaderButton(EfIcons.Settings, s.tabSettings, act.settings)
        }
        if (state.activeEntries.isEmpty()) EmptyLedger(state, view, act)
        else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = EfSpace.gutter).padding(bottom = EfSpace.x5)) {
            MonthHero(view, act.goals, today)
            if (view.budget == null) EfBar(
                s.pick("Đặt hạn mức tháng", "Set a monthly limit"), Modifier.padding(top = 14.dp), EfIcons.Target, tail = EfIcons.ChevronRight, onClick = act.goals,
            )
            StreakDays(view.streak, today, act.closeDay)
            Plans(state, act)
            Shelves(state, view, act)
        }
    }
}

@Composable
private fun Plans(state: Snapshot, act: TodayActions) {
    if (state.debts.isEmpty() && state.savings.isEmpty()) return
    val s = LocalStrings.current
    Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(EfSpace.bars)) {
        if (state.savings.isNotEmpty()) {
            val totals = remember(state.savings) { state.savings.groupBy(Saving::currency).mapValues { (_, rows) -> rows.sumOf(Saving::saved) } }
            PlanBar(s.pick("Để dành", "Savings"), amountsText(totals), EfIcons.Coins, act.savings)
        }
        if (state.debts.isNotEmpty()) {
            val people = remember(state.debts, state.index) { owed(state.debts, state.entries) }
            val totals = if (people.isEmpty()) s.pick("Mọi người đã trả xong", "Everyone has paid back") else owedText(people)
            PlanBar(s.pick("Ai còn nợ mình", "Who owes me"), totals, EfIcons.Split, act.debts)
        }
    }
}

/** The figure at the end of the bar; one too long for that, in several currencies, goes on with the name over as many lines as it takes. */
@Composable
private fun PlanBar(title: String, figure: String, icon: ImageVector, open: () -> Unit) =
    if (figure.length <= 14) EfBar(title, icon = icon, amount = figure, tail = EfIcons.ChevronRight, onClick = open)
    else Tile("$title · $figure", icon = icon, wide = true, tail = EfIcons.ChevronRight, onClick = open, lines = Int.MAX_VALUE)

/** Turns while syncing. A dot says that this phone holds something Google Sheets does not. */
@Composable
private fun SyncButton(pending: Int, sync: SyncState, click: () -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val busy = sync.connected && sync.running
    val news = when {
        sync.running -> null
        !sync.connected -> s.pick("chưa kết nối", "not connected")
        pending > 0 -> s.pendingChanges(pending)
        else -> null
    }
    EfHeaderButton(
        EfIcons.Refresh, if (busy) s.syncing else listOfNotNull(s.syncedStatus, news).joinToString(", "), click,
        if (news == null) Modifier else Modifier.drawWithContent {
            drawContent()
            val at = center + Offset(10.dp.toPx(), -10.dp.toPx())
            drawCircle(colors.canvas, 6.dp.toPx(), at)
            drawCircle(if (colors.dark) EfFill.accent else EfFill.ink, 5.dp.toPx(), at)
            drawCircle(EfFill.accent, 4.dp.toPx(), at)
        },
        busy,
    )
}

/** Today's figure and the month behind it; the whole block opens the goals. */
@Composable
private fun MonthHero(view: Overview, goals: () -> Unit, today: LocalDate? = null, empty: Boolean = false, short: Boolean = false) {
    val s = LocalStrings.current
    val budget = view.budget
    val (label, value) = when {
        budget == null -> s.pick("HÔM NAY ĐÃ CHI", "SPENT TODAY") to view.spentToday
        budget.over -> s.pick("ĐÃ VƯỢT HẠN MỨC THÁNG", "OVER THE MONTHLY LIMIT") to -budget.remaining
        budget.leftToday < 0 -> s.pick("QUÁ NHỊP HÔM NAY", "OVER TODAY'S PACE") to -budget.leftToday
        else -> s.pick("CÒN CHI ĐƯỢC HÔM NAY", "LEFT TO SPEND TODAY") to budget.leftToday
    }
    // Going from "left" to "over" is one move through zero; the monthly limit is another figure.
    val signed = when { budget == null -> view.spentToday; budget.over -> budget.remaining; else -> budget.leftToday }
    val rolling = rememberRolling((if (budget == null) "spent" else if (budget.over) "month" else "left") + "-$today-${view.currency}-${budget?.limit}", signed)
    val month = rememberRolling("used-${today?.withDayOfMonth(1)}-${view.currency}-${budget?.limit}", budget?.spent ?: view.spentMonth)
    val amount = rolling.rounded().let { if (budget == null) moneyText(it, view.currency) else budget.text(abs(it)) }
    val lone = empty && budget == null
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(Modifier.efBleed()) { EfHero(
        amount, label,
        Modifier.clickable(source, null, onClickLabel = s.pick("Mở mục tiêu tháng", "Open monthly goals"), role = Role.Button, onClick = goals)
            .efFocusRing(source, inside = true)
            .drawWithContent { drawContent(); if (pressed) drawRect(Color.Black.copy(alpha = .12f)) },
        alarm = budget != null && (budget.over || budget.leftToday < 0),
        size = if (lone && !short) 148.dp else if (amount.length > 10) 68.dp else 92.dp, height = if (lone) (if (short) 160.dp else 226.dp) else if (short) 196.dp else 218.dp,
        note = s.pick("Tháng này", "This month"),
        figure = if (budget == null) s.brief(month.rounded(), view.currency) else (if (budget.approx) APPROX else "") + s.brief(month.rounded(), view.currency),
        foot = if (budget != null) {
            // The figure above names the currency already.
            val limit = s.brief(budget.limit, view.currency).substringBeforeLast('\u00a0').removeSuffix("${NumberStyle.current.decimal}00")
            s.pick("trên $limit · còn ${s.days(budget.daysLeft)}", "of $limit · ${s.days(budget.daysLeft)} left")
        } else s.pick("phần mình chi", "my share").takeIf { !empty },
        bleed = 0.dp,
    )
        // Between the two figures on the slab, so it covers neither, however long they are.
        ChangeTag(rolling, Modifier.align(Alignment.TopEnd).padding(top = 106.dp, end = 14.dp)) { change ->
            val spent = (change > 0) == (budget == null)
            Text(
                (if (spent) "−" else "+") + moneyText(abs(change).toLong(), view.currency), Modifier.background(EfFill.ink).padding(horizontal = 10.dp, vertical = 4.dp),
                color = if (spent) EfFill.white else EfFill.accent, style = EfType.barStrong.tabular(), maxLines = 1,
            )
        }
    }
    if (budget != null) {
        val used = (budget.used * 100).toInt()
        val elapsed = (budget.elapsed * 100).toInt()
        EfGauge(budget.used, s.pick("Đã dùng $used% hạn mức, đã qua $elapsed% tháng", "$used% of the limit used, $elapsed% of the month gone"), today = budget.elapsed, rolling = month, whole = budget.limit)
    }
    dualMoneyText(value, view.currency, view.exchange)?.let { Note("${budget?.text(value) ?: moneyText(value, view.currency)} $it", Modifier.padding(top = 8.dp)) }
    if (budget != null && !budget.over && budget.leftToday < 0) Note(s.pick(
        "Đã chi ${budget.text(budget.spentToday)} · nhịp ${budget.text(budget.allowance)}/ngày",
        "Spent ${budget.text(budget.spentToday)} · ${budget.text(budget.allowance)}/day pace",
    ), Modifier.padding(top = 8.dp))
    listOfNotNull(budget?.let { firstMonthNote(it, s) }, budget?.let { budgetNote(it, s) }, otherSpending(view, s)).forEach { Note(it, Modifier.padding(top = 10.dp)) }
}

/** The slab has room for about ten characters, so millions are shortened: "8.412.500 ₫" becomes "8,41 tr". */
private fun AppStrings.brief(amount: Long, currency: String): String {
    val millions = decimal(amount, currency).movePointLeft(6)
    if (millions.abs() < BigDecimal.ONE) return moneyText(amount, currency)
    return NumberFormat.getNumberInstance(NumberStyle.current.locale).apply { maximumFractionDigits = 2 }.format(millions) + pick(" tr", "M")
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) = Text(text, modifier.fillMaxWidth(), color = Ef.colors.textMuted, style = EfType.ui)

/** Spending in other currencies that the figure above does not contain; what the limit explains itself is left to it. */
private fun otherSpending(view: Overview, s: AppStrings): String? {
    val explained = view.budget?.foreign?.keys.orEmpty()
    val month = view.others.month - explained
    val today = view.others.today - explained
    if (month.isEmpty() && today.isEmpty()) return null
    val total = view.others.converted?.takeIf { explained.isEmpty() }?.let { " (" + APPROX + moneyText(it, view.currency) + ")" }.orEmpty()
    return s.pick("Loại tiền khác: ", "Other currencies: ") + listOfNotNull(
        amountsText(today).ifEmpty { null }?.let { s.pick("hôm nay $it", "$it today") },
        amountsText(month).ifEmpty { null }?.let { s.pick("tháng này $it", "$it this month") + total },
    ).joinToString(", ")
}

@Composable
private fun StreakDays(streak: Streak, today: LocalDate, closeDay: (LocalDate) -> Unit) {
    val s = LocalStrings.current
    EfSection(
        if (streak.current == 0) s.pick("Bắt đầu chuỗi chốt sổ", "Start a daily streak") else s.pick("Chuỗi ${streak.current} ngày", "${streak.current}-day streak"),
        action = when {
            streak.best == 0 -> null
            streak.closedToday && streak.current >= streak.best -> s.pick("Chuỗi dài nhất", "Longest yet")
            else -> s.pick("Kỷ lục ${streak.best}", "Best ${streak.best}")
        },
    )
    EfDays(streak.week.mapIndexed { index, (day, closed) ->
        val now = index == streak.week.lastIndex
        // Nobody missed the days before the first one was closed.
        EfDay(s.shortWeekday(day.dayOfWeek), day.dayOfMonth.toString(), closed, if (now || streak.best > 0) s.pick("Chưa", "Open") else "", current = now)
    })
    if (streak.current == 0) Note(
        s.pick("Mỗi tối một phút: xem lại, bổ sung, chốt. Ngày không chi cũng tính.",
            "One minute each evening: review, complete, close. Days without spending count too."),
        Modifier.padding(top = 12.dp),
    )
    Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(EfSpace.x2)) {
        if (!streak.closedToday) EfButton(s.pick("Chốt sổ hôm nay", "Close today"), { closeDay(today) }, Modifier.fillMaxWidth(), EfIcons.Check, EfTone.Secondary)
        else EfBar(s.pick("Xem lại hôm nay", "Review today"), icon = EfIcons.CheckCircle, tail = EfIcons.ChevronRight, onClick = { closeDay(today) })
        if (streak.canRepairYesterday) SentenceBar(s.pick("Chốt bù hôm qua để nối chuỗi", "Close yesterday to rejoin the streak"), "", EfIcons.Repeat) { closeDay(today.minusDays(1)) }
    }
}

private enum class Shelf { RECENT, REGULARS, NOTES }

/** Recent entries, regulars and remarks share one place; a shelf with nothing on it is left out. */
@Composable
private fun Shelves(state: Snapshot, view: Overview, act: TodayActions) {
    val s = LocalStrings.current
    var chosen by rememberSaveable { mutableStateOf(Shelf.RECENT) }
    val shelves = listOfNotNull(Shelf.RECENT, Shelf.REGULARS.takeIf { view.frequent.isNotEmpty() }, Shelf.NOTES.takeIf { view.insights.isNotEmpty() })
    val shown = chosen.takeIf { it in shelves } ?: Shelf.RECENT
    if (shelves.size == 1) EfSection(s.recentEntries)
    else EfTabs(shelves.map {
        when (it) {
            Shelf.RECENT -> s.pick("Gần đây", "Recent")
            Shelf.REGULARS -> s.pick("Khoản quen", "Regulars")
            Shelf.NOTES -> s.pick("Đáng chú ý", "Worth a look")
        }
    }, shelves.indexOf(shown), { chosen = shelves[it] })
    // As tall as four bars, so that changing the shelf never moves the tabs from under the finger.
    Column(Modifier.heightIn(min = 207.dp).turning(rememberTurn(shown.ordinal)), Arrangement.spacedBy(EfSpace.bars)) {
        when (shown) {
            Shelf.RECENT -> state.activeEntries.take(4).forEach { RecentBar(it) { act.entry(it.id) } }
            Shelf.REGULARS -> view.frequent.forEach {
                EfBar(
                    it.merchant, Modifier.semantics { onClick(s.pick("Ghi lại khoản quen", "Log a regular again"), null) }, efCategoryIcon(it.category),
                    amount = moneyText(it.amount, it.currency), tail = EfIcons.Plus, onClick = { act.repeat(it) },
                )
            }
            Shelf.NOTES -> view.insights.take(2).forEach { InsightBar(it) { act.insight(it) } }
        }
    }
}

/** Shows the user's own share, the same money the figure at the top counts. */
@Composable
private fun RecentBar(entry: Entry, open: () -> Unit) {
    val kind = entry.effectiveKind
    val amount = moneyText(if (kind == Kind.EXPENSE) entry.myShare ?: entry.amount else entry.amount, entry.currency)
    val gained = kind == Kind.INCOME || kind == Kind.REFUND
    val icon = when (kind) { Kind.TOPUP -> EfIcons.CreditCard; Kind.REFUND -> EfIcons.Undo; else -> efCategoryIcon(entry.category) }
    EfBar(entry.merchant, Modifier.arriving(entry.id, EfFill.accent), icon = icon, amount = amount.takeUnless { gained }, onClick = open, control = if (!gained) null else ({
        Text("+$amount", Modifier.padding(end = 4.dp), color = Ef.colors.successText, style = EfType.barStrong.tabular(), maxLines = 1)
    }))
}

/** The bar carries the claim, the line below it the numbers it rests on. It can be pressed when there is something to open. */
@Composable
private fun InsightBar(insight: Insight, open: () -> Unit) {
    val linked = (insight.category ?: insight.entryId ?: insight.merchant) != null
    Column {
        SentenceBar(insight.title, "", if (insight.tone == Tone.WATCH) EfIcons.Warning else EfIcons.Chart, onClick = open.takeIf { linked })
        Note(insight.detail, Modifier.padding(top = 6.dp, bottom = 8.dp))
    }
}

@Composable
private fun ColumnScope.EmptyLedger(state: Snapshot, view: Overview, act: TodayActions) {
    val s = LocalStrings.current
    val sync = act.sync
    // Someone restoring a ledger should not be told to start over while it is on its way.
    val restoring = sync.connected && sync.running
    BoxWithConstraints(Modifier.weight(1f)) {
        val room = maxHeight
        val warned = sync.connected && !restoring && sync.message.isNotBlank()
        // On a short phone the picture and the hint go first, so that the button below never cuts through a sentence.
        val short = room < (if (warned) 620 else 545).dp * LocalDensity.current.fontScale
        Column(
            Modifier.verticalScroll(rememberScrollState()).heightIn(min = room).padding(horizontal = EfSpace.gutter).padding(bottom = 12.dp),
            Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                Column(Modifier.padding(bottom = 13.dp)) { MonthHero(view, act.goals, empty = true, short = short) }
                if (warned) EfAlert(
                    s.syncMessage(sync.message).let { if ("Google Sheets" in it) it else "Google Sheets: $it" }, if (sync.message.startsWith("Đã đồng bộ")) EfMood.Info else EfMood.Warning,
                    Modifier.padding(bottom = 7.dp),
                )
                Plans(state, act)
                if (!state.demo && !restoring) {
                    EfBar(s.viewDemo, icon = EfIcons.Eye, note = s.pick("4 tháng dữ liệu", "4 months"), tail = EfIcons.ChevronRight, onClick = act.demo)
                    EfBar(s.pick("Xem hướng dẫn", "Show the guide"), icon = EfIcons.Help, tail = EfIcons.ChevronRight, onClick = act.guide)
                }
            }
            if (restoring) Column {
                EfWaiting(
                    s.pick("Đang tải sổ của bạn về", "Bringing your ledger back"), icon = EfIcons.Download,
                    hint = s.pick("Các khoản trên Google Sheets sẽ hiện ở đây khi tải xong.", "Entries from Google Sheets appear here once they arrive."),
                )
                EfLoading(s.syncing, Modifier.padding(horizontal = EfSpace.x5))
            } else if (short) EfEmptyLine(s.pick("Bắt đầu bằng một khoản", "Start with one entry"))
            else EfEmpty(
                s.pick("Bắt đầu bằng một khoản", "Start with one entry"), Modifier.efBleed(EfSpace.x2), icon = EfIcons.Bill,
                hint = s.pick("Ghi khoản chi gần nhất của bạn, mất chừng năm giây.", "Log your latest expense, it takes about five seconds."),
            )
            Spacer(Modifier)
        }
    }
    if (!restoring) FirstEntry(s.pick("Ghi khoản đầu tiên", "Log the first one"), act.add)
}

/** Points down at the yellow button of the bottom bar, where every later entry starts. */
@Composable
private fun FirstEntry(label: String, click: () -> Unit) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier.padding(start = EfSpace.gutter, end = EfSpace.gutter, bottom = 30.dp).fillMaxWidth().heightIn(min = 56.dp)
            .clickable(source, null, role = Role.Button, onClick = click).efFocusRing(source)
            .drawWithCache {
                val tip = Path().apply {
                    moveTo(size.width / 2 - 14.dp.toPx(), size.height); lineTo(size.width / 2 + 14.dp.toPx(), size.height)
                    lineTo(size.width / 2, size.height + 12.dp.toPx()); close()
                }
                onDrawBehind {
                    drawRect(colors.selected, alpha = if (pressed) .8f else 1f)
                    drawPath(tip, colors.selectedBottom, alpha = if (pressed) .8f else 1f)
                }
            }.padding(horizontal = EfSpace.x4, vertical = EfSpace.x3),
        Alignment.Center,
    ) { Text(label, color = colors.selectedText, style = EfType.section) }
}

// The old look from here on: Goals, Analysis, CloseDay, MoneySummary, QuickAdd and Rates still call these. Each goes with its last caller.
