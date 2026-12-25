package vn.qltc.sokysu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.Tone
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.decimal
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.ui.ef.Ef
import vn.qltc.sokysu.ui.ef.EfAlert
import vn.qltc.sokysu.ui.ef.EfBar
import vn.qltc.sokysu.ui.ef.EfButton
import vn.qltc.sokysu.ui.ef.EfDay
import vn.qltc.sokysu.ui.ef.EfDays
import vn.qltc.sokysu.ui.ef.EfEmpty
import vn.qltc.sokysu.ui.ef.EfFill
import vn.qltc.sokysu.ui.ef.EfGauge
import vn.qltc.sokysu.ui.ef.EfHeader
import vn.qltc.sokysu.ui.ef.EfHeaderButton
import vn.qltc.sokysu.ui.ef.EfHero
import vn.qltc.sokysu.ui.ef.EfIcons
import vn.qltc.sokysu.ui.ef.EfLoading
import vn.qltc.sokysu.ui.ef.EfMood
import vn.qltc.sokysu.ui.ef.EfSection
import vn.qltc.sokysu.ui.ef.EfSpace
import vn.qltc.sokysu.ui.ef.EfTabs
import vn.qltc.sokysu.ui.ef.EfTone
import vn.qltc.sokysu.ui.ef.EfType
import vn.qltc.sokysu.ui.ef.efBleed
import vn.qltc.sokysu.ui.ef.efCategoryIcon
import vn.qltc.sokysu.ui.ef.efFocusRing
import vn.qltc.sokysu.ui.ef.tabular

class TodayActions(
    val goals: () -> Unit, val closeDay: (LocalDate) -> Unit, val add: () -> Unit, val repeat: (Entry) -> Unit,
    val insight: (Insight) -> Unit, val analysis: () -> Unit, val journal: () -> Unit,
    val entry: (String) -> Unit, val demo: () -> Unit, val guide: () -> Unit, val sync: SyncState,
    val settings: () -> Unit, val syncNow: () -> Unit,
)

/** One screen, one question: how is today going, and what is the next small step? */
@Composable
fun TodayScreen(state: Snapshot, view: Overview, today: LocalDate, act: TodayActions) {
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize()) {
        EfHeader(s.tabDashboard) {
            // The sample ledger is never sent anywhere.
            if (!state.demo) SyncButton(state.pending, act.sync, act.syncNow)
            EfHeaderButton(EfIcons.Settings, s.tabSettings, act.settings)
        }
        if (state.activeEntries.isEmpty()) EmptyLedger(state.demo, view, act)
        else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = EfSpace.gutter).padding(bottom = EfSpace.x5)) {
            MonthHero(view, act.goals)
            if (view.budget == null) EfBar(
                s.pick("Đặt hạn mức tháng", "Set a monthly limit"), Modifier.padding(top = 14.dp), EfIcons.Target, tail = EfIcons.ChevronRight, onClick = act.goals,
            )
            StreakDays(view.streak, today, act.closeDay)
            Shelves(state, view, act)
        }
    }
}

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
private fun MonthHero(view: Overview, goals: () -> Unit, empty: Boolean = false) {
    val s = LocalStrings.current
    val budget = view.budget
    val (label, amount) = when {
        budget == null -> s.pick("HÔM NAY ĐÃ CHI", "SPENT TODAY") to moneyText(view.spentToday, view.currency)
        budget.over -> s.pick("ĐÃ VƯỢT HẠN MỨC THÁNG", "OVER THE MONTHLY LIMIT") to budget.text(-budget.remaining)
        budget.leftToday < 0 -> s.pick("QUÁ NHỊP HÔM NAY", "OVER TODAY'S PACE") to budget.text(-budget.leftToday)
        else -> s.pick("CÒN CHI ĐƯỢC HÔM NAY", "LEFT TO SPEND TODAY") to budget.text(budget.leftToday)
    }
    val lone = empty && budget == null
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    EfHero(
        amount, label,
        Modifier.efBleed().clickable(source, null, onClickLabel = s.pick("Mở mục tiêu tháng", "Open monthly goals"), role = Role.Button, onClick = goals)
            .efFocusRing(source, inside = true)
            .drawWithContent { drawContent(); if (pressed) drawRect(Color.Black.copy(alpha = .12f)) },
        alarm = budget != null && (budget.over || budget.leftToday < 0),
        size = if (lone) 148.dp else if (amount.length > 10) 68.dp else 92.dp, height = if (lone) 226.dp else 218.dp,
        note = s.pick("Tháng này", "This month"),
        figure = if (budget == null) s.brief(view.spentMonth, view.currency) else (if (budget.approx) APPROX else "") + s.brief(budget.spent, view.currency),
        foot = if (budget != null) {
            // The figure above names the currency already.
            val limit = s.brief(budget.limit, view.currency).substringBeforeLast('\u00a0').removeSuffix(",00")
            s.pick("trên $limit · còn ${s.days(budget.daysLeft)}", "of $limit · ${s.days(budget.daysLeft)} left")
        } else s.pick("phần mình chi", "my share").takeIf { !empty },
        bleed = 0.dp,
    )
    if (budget != null) {
        val used = (budget.used * 100).toInt()
        val elapsed = (budget.elapsed * 100).toInt()
        EfGauge(budget.used, s.pick("Đã dùng $used% hạn mức, đã qua $elapsed% tháng", "$used% of the limit used, $elapsed% of the month gone"), today = budget.elapsed)
    }
    listOfNotNull(budget?.let { firstMonthNote(it, s) }, budget?.let { budgetNote(it, s) }, otherSpending(view, s)).forEach { Note(it, Modifier.padding(top = 10.dp)) }
}

/** The slab has room for about ten characters, so millions are shortened: "8.412.500 ₫" becomes "8,41 tr". */
private fun AppStrings.brief(amount: Long, currency: String): String {
    val millions = decimal(amount, currency).movePointLeft(6)
    if (millions.abs() < BigDecimal.ONE) return moneyText(amount, currency)
    return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).apply { maximumFractionDigits = 2 }.format(millions) + pick(" tr", "M")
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
        EfDay(s.shortWeekday(day.dayOfWeek), day.dayOfMonth.toString(), closed, s.pick("Chưa", "Open"), current = index == streak.week.lastIndex)
    })
    if (streak.current == 0) Note(
        s.pick("Mỗi tối một phút: xem lại, bổ sung, chốt. Ngày không chi cũng tính.",
            "One minute each evening: review, complete, close. Days without spending count too."),
        Modifier.padding(top = 12.dp),
    )
    Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(EfSpace.x2)) {
        if (!streak.closedToday) EfButton(s.pick("Chốt sổ hôm nay", "Close today"), { closeDay(today) }, Modifier.fillMaxWidth(), EfIcons.Check, EfTone.Secondary)
        else EfBar(s.pick("Xem lại hôm nay", "Review today"), icon = EfIcons.CheckCircle, tail = EfIcons.ChevronRight, onClick = { closeDay(today) })
        if (streak.canRepairYesterday) EfBar(
            s.pick("Chốt bù hôm qua để nối chuỗi", "Close yesterday to rejoin the streak"), icon = EfIcons.Repeat, tail = EfIcons.ChevronRight,
            onClick = { closeDay(today.minusDays(1)) },
        )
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
    Column(Modifier.heightIn(min = 207.dp), Arrangement.spacedBy(EfSpace.bars)) {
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
    EfBar(entry.merchant, icon = icon, amount = amount.takeUnless { gained }, onClick = open, control = if (!gained) null else ({
        Text("+$amount", Modifier.padding(end = 4.dp), color = Ef.colors.successText, style = EfType.barStrong.tabular(), maxLines = 1)
    }))
}

/** The bar carries the claim, the line below it the numbers it rests on. It can be pressed when there is something to open. */
@Composable
private fun InsightBar(insight: Insight, open: () -> Unit) {
    val linked = (insight.category ?: insight.entryId ?: insight.merchant) != null
    Column {
        EfBar(
            insight.title, icon = if (insight.tone == Tone.WATCH) EfIcons.Warning else EfIcons.Chart,
            tail = EfIcons.ChevronRight.takeIf { linked }, onClick = open.takeIf { linked },
        )
        Note(insight.detail, Modifier.padding(top = 6.dp, bottom = 8.dp))
    }
}

@Composable
private fun ColumnScope.EmptyLedger(demo: Boolean, view: Overview, act: TodayActions) {
    val s = LocalStrings.current
    val sync = act.sync
    // Someone restoring a ledger should not be told to start over while it is on its way.
    val restoring = sync.connected && sync.running
    BoxWithConstraints(Modifier.weight(1f)) {
        val room = maxHeight
        Column(
            Modifier.verticalScroll(rememberScrollState()).heightIn(min = room).padding(horizontal = EfSpace.gutter).padding(bottom = 12.dp),
            Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                Column(Modifier.padding(bottom = 13.dp)) { MonthHero(view, act.goals, empty = true) }
                if (sync.connected && !restoring && sync.message.isNotBlank()) EfAlert(
                    "Google Sheets: " + s.syncMessage(sync.message), if (sync.message.startsWith("Đã đồng bộ")) EfMood.Info else EfMood.Warning,
                    Modifier.padding(bottom = 7.dp),
                )
                if (!demo && !restoring) {
                    EfBar(s.viewDemo, icon = EfIcons.Eye, note = s.pick("4 tháng dữ liệu", "4 months"), tail = EfIcons.ChevronRight, onClick = act.demo)
                    EfBar(s.pick("Xem hướng dẫn", "Show the guide"), icon = EfIcons.Help, tail = EfIcons.ChevronRight, onClick = act.guide)
                }
            }
            if (restoring) Column {
                EfEmpty(
                    s.pick("Đang tải sổ của bạn về", "Bringing your ledger back"), icon = EfIcons.Download,
                    hint = s.pick("Các khoản trên Google Sheets sẽ hiện ở đây khi tải xong.", "Entries from Google Sheets appear here once they arrive."),
                )
                EfLoading(s.syncing, Modifier.padding(horizontal = EfSpace.x5))
            } else EfEmpty(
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

/** Fill = money used, tick = where the calendar stands. Fill left of the tick means there is room. */
@Composable
fun BudgetBar(budget: BudgetStatus, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val color = when { budget.over -> Rose; budget.tight -> Antique; else -> Jade }
    val used = (budget.used * 100).toInt()
    val elapsed = (budget.elapsed * 100).toInt()
    Canvas(modifier.fillMaxWidth().height(14.dp).semantics {
        contentDescription = s.pick("Đã dùng $used% hạn mức, đã qua $elapsed% tháng", "$used% of the limit used, $elapsed% of the month gone")
    }) {
        val top = 3.dp.toPx()
        val bar = androidx.compose.ui.geometry.Size(size.width, 8.dp.toPx())
        val radius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
        drawRoundRect(color.copy(alpha = .22f), Offset(0f, top), bar, radius)
        val fill = budget.used.coerceIn(0f, 1f)
        if (fill > 0) drawRoundRect(color, Offset(0f, top), bar.copy(width = maxOf(size.width * fill, 8.dp.toPx())), radius)
        val x = (size.width * budget.elapsed).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
        drawLine(InkDeep, Offset(x, 0f), Offset(x, size.height), 5.dp.toPx())
        drawLine(Paper, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
    }
}

@Composable
fun WeekDots(week: List<Pair<LocalDate, Boolean>>) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEachIndexed { index, (day, closed) ->
            val name = s.shortWeekday(day.dayOfWeek)
            Column(
                Modifier.semantics(mergeDescendants = true) { contentDescription = "$name: " + if (closed) s.pick("đã chốt", "closed") else s.pick("chưa chốt", "open") },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(name, color = if (index == week.lastIndex) AntiqueBright else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Box(
                    Modifier.size(30.dp)
                        .background(if (closed) Jade else InkDeep, DiamondShape())
                        .border(1.2.dp, if (closed) JadeBright else if (index == week.lastIndex) Antique else OutlineInk, DiamondShape()),
                    contentAlignment = Alignment.Center,
                ) { if (closed) Sigil("check", InkDeep, Modifier.size(13.dp)) }
            }
        }
    }
}

@Composable
fun InsightRow(insight: Insight, click: (() -> Unit)? = null) {
    val linked = click != null && (insight.category ?: insight.entryId ?: insight.merchant) != null
    val (icon, color) = when (insight.tone) {
        Tone.GOOD -> "check" to JadeBright
        Tone.WATCH -> "alert" to Rose
        Tone.INFO -> "trend" to Antique
    }
    val shape = Cut(8f)
    Row(
        Modifier.fillMaxWidth()
            .then(if (linked) Modifier.tactileClickable(role = Role.Button, pressedScale = .98f, onClick = click!!) else Modifier)
            .background(InkDeep.copy(alpha = 0.5f), shape).border(0.8.dp, OutlineInk.copy(alpha = .7f), shape)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Sigil(icon, color, Modifier.padding(top = 2.dp).size(17.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(insight.title, color = Paper, fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold)
            Quiet(insight.detail)
        }
        if (linked) Sigil("arrow", Muted, Modifier.align(Alignment.CenterVertically).size(13.dp))
    }
}

/** The one large number of a screen, in the plain UI face so digits stay easy to scan. Shrinks rather than losing a digit. */
@Composable
fun Figure(text: String, modifier: Modifier = Modifier, color: Color = Paper, size: Int = 38) = BoxWithConstraints(modifier) {
    // A bold digit is a little under 0.6 of the text size wide; separators are narrower.
    val width = text.sumOf { if (it.isDigit() || it == '≈') 0.6 else 0.45 } * LocalDensity.current.fontScale
    val fit = (maxWidth.value / width).coerceIn(12.0, size.toDouble())
    Text(text, color = color, fontSize = fit.sp, lineHeight = (fit * 1.15).sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
}
