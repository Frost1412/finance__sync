package vn.qltc.sokysu.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import vn.qltc.sokysu.ChangeTag
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Rolling
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.arriving
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.Analysis
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Review
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.Tone
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.insights
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.owed
import vn.qltc.sokysu.rememberRolling
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.span
import vn.qltc.sokysu.sparks
import vn.qltc.sokysu.turning

class TodayActions(
    val goals: () -> Unit, val closeDay: (LocalDate) -> Unit, val add: () -> Unit, val repeat: (Entry) -> Unit,
    val insight: (Insight) -> Unit, val analysis: () -> Unit, val journal: () -> Unit,
    val savings: () -> Unit, val debts: () -> Unit,
    val entry: (String) -> Unit, val demo: () -> Unit, val guide: () -> Unit, val sync: SyncState,
    val settings: () -> Unit, val syncNow: () -> Unit,
)

/** One screen, one question: how is today going, and what is the next small step? */
@Composable
fun TodayScreen(state: Snapshot, view: Overview, today: LocalDate, act: TodayActions) = Column(Modifier.fillMaxSize()) {
    val s = LocalStrings.current
    val blank = state.activeEntries.isEmpty()
    PageHead(s.tabDashboard) {
        // The sample ledger is never sent anywhere.
        if (!state.demo) SyncAction(state.pending, act.sync, act.syncNow)
        if (state.goals.isEmpty()) IconAction("target", s.pick("Mục tiêu tháng", "Monthly goals"), onClick = act.savings)
        IconAction("settings", s.tabSettings, onClick = act.settings)
    }
    PageList {
        item("hero") { Hero(view, today, s, act.goals) }
        if (blank) item("start") { EmptyLedger(state.demo, act) }
        else {
            if (view.budget == null) item("limit") { Bar(s.pick("Đặt hạn mức tháng", "Set a monthly limit"), icon = "target", tail = "arrow", onClick = act.goals) }
            item("streak") { StreakPanel(view.streak, s, act.closeDay) }
        }
        if (state.debts.isNotEmpty() || state.savings.isNotEmpty()) item("plans") { Plans(state, act) }
        if (!blank) item("shelves") { Shelves(state, view, act) }
    }
}

/** Turns while syncing. The mark says that this phone holds something Google Sheets does not. */
@Composable
private fun SyncAction(pending: Int, sync: SyncState, click: () -> Unit) {
    val s = LocalStrings.current
    val busy = sync.connected && sync.running
    val news = when {
        sync.running -> null
        !sync.connected -> s.pick("chưa kết nối", "not connected")
        pending > 0 -> s.pendingChanges(pending)
        else -> null
    }
    IconAction("refresh", if (busy) s.syncing else listOfNotNull(s.syncedStatus, news).joinToString(", "), mark = news != null, busy = busy, onClick = click)
}

/** Money that is neither spent nor in the account: put aside, or still owed by others. */
@Composable
private fun Plans(state: Snapshot, act: TodayActions) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val s = LocalStrings.current
    val count = state.savings.size
    if (count > 0) Bar(
        s.pick("Để dành", "Savings"), icon = "diamond", note = s.pick("$count mục tiêu", if (count == 1) "1 goal" else "$count goals"),
        amount = amountsText(state.savings.groupBy(Saving::currency).mapValues { (_, rows) -> rows.sumOf(Saving::saved) }), tail = "arrow", onClick = act.savings,
    )
    if (state.debts.isEmpty()) return@Column
    val people = remember(state.debts, state.index) { owed(state.debts, state.entries) }
    Bar(
        s.pick("Ai còn nợ mình", "Who owes me"), icon = "split",
        note = if (people.isEmpty()) s.pick("Mọi người đã trả xong", "Everyone has paid back") else people.map { it.person }.distinct().joinToString(),
        amount = owedText(people).takeIf { people.isNotEmpty() }, tail = "arrow", onClick = act.debts,
    )
}

private enum class Shelf { RECENT, REGULARS, NOTES }

/** Recent entries, regulars and remarks share one place; a shelf with nothing on it is left out. */
@Composable
private fun Shelves(state: Snapshot, view: Overview, act: TodayActions) {
    val s = LocalStrings.current
    var chosen by rememberSaveable { mutableStateOf(Shelf.RECENT) }
    val shelves = listOfNotNull(Shelf.RECENT, Shelf.REGULARS.takeIf { view.frequent.isNotEmpty() }, Shelf.NOTES.takeIf { view.insights.isNotEmpty() })
    val shown = chosen.takeIf { it in shelves } ?: Shelf.RECENT
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (shelves.size == 1) Section(s.recentEntries)
        else Folio(shelves.map {
            when (it) {
                Shelf.RECENT -> s.pick("Gần đây", "Recent")
                Shelf.REGULARS -> s.pick("Khoản quen", "Regulars")
                Shelf.NOTES -> s.pick("Đáng chú ý", "Worth a look")
            }
        }, shelves.indexOf(shown)) { chosen = shelves[it] }
        // As tall as four entries, so that changing the shelf never moves the tabs from under the finger.
        Column(Modifier.heightIn(min = 290.dp).turning(rememberTurn(shown.ordinal)), Arrangement.spacedBy(8.dp)) {
            when (shown) {
                Shelf.RECENT -> {
                    // The user's own share, the same money the figure at the top counts.
                    state.activeEntries.take(4).forEach {
                        TransactionRow(it, state.cards, s, modifier = Modifier.arriving(it.id, AntiqueBright), exchange = state.exchange, amount = if (it.effectiveKind == Kind.EXPENSE) it.myShare ?: it.amount else it.amount) { act.entry(it.id) }
                    }
                    Link(s.pick("Mở nhật ký ›", "Open the journal ›"), act.journal)
                }
                Shelf.REGULARS -> view.frequent.forEach {
                    Bar(
                        it.merchant, Modifier.semantics { onClick(s.pick("Ghi lại khoản quen", "Log a regular again"), null) }, categoryIcon(it.category),
                        note = s.categoryLabel(it.category), amount = moneyText(it.amount, it.currency), tail = "add",
                    ) { act.repeat(it) }
                }
                Shelf.NOTES -> {
                    view.insights.take(3).forEach { InsightRow(it) { act.insight(it) } }
                    Link(s.pick("Phân tích ›", "Analysis ›"), act.analysis)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyLedger(demo: Boolean, act: TodayActions) {
    val s = LocalStrings.current
    val sync = act.sync
    LedgerPanel(accent = CarmineBright) {
        // Someone restoring a ledger should not be told to start over while it is on its way.
        if (sync.connected && sync.running) {
            Headline(s.pick("Đang tải sổ của bạn về", "Bringing your ledger back"), size = 22)
            Quiet(s.pick("Các khoản trên Google Sheets sẽ hiện ở đây khi tải xong.", "Entries from Google Sheets appear here once they arrive."))
            return@LedgerPanel
        }
        Headline(s.pick("Bắt đầu bằng một khoản", "Start with one entry"), size = 22)
        if (sync.connected && sync.message.isNotBlank()) Quiet("Google Sheets: " + s.syncMessage(sync.message))
        Quiet(s.pick("Ghi khoản chi gần nhất của bạn, mất chừng năm giây. Hoặc xem thử sổ mẫu đã có sẵn bốn tháng dữ liệu.",
            "Log your latest expense, it takes about five seconds. Or look around the sample ledger with four months of data."))
        BigAction(s.pick("Ghi khoản đầu tiên", "Log the first one"), onClick = act.add)
        if (!demo) FlowRow {
            Link(s.viewDemo, act.demo)
            Link(s.pick("Xem hướng dẫn", "Show the guide"), act.guide)
        }
    }
}

@Composable
private fun Hero(view: Overview, today: LocalDate, s: AppStrings, goals: () -> Unit) {
    val shape = Cut(20f)
    val budget = view.budget
    Box(
        Modifier.fillMaxWidth()
            .tactileClickable(role = Role.Button, pressedScale = 0.98f, onClick = goals)
            .clip(shape).background(Panel)
            .border(1.3.dp, Antique.copy(alpha = 0.72f), shape)
            .foilShimmer(periodMs = 4800, shimmerColor = AntiqueBright, alpha = 0.22f)
            .hudFiligree(accent = AntiqueBright, bracketLength = 15.dp, inset = 5.dp, cornerCut = 20.dp),
    ) {
        Image(
            painterResource(R.drawable.astral_ledger), null, Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd,
        )
        Box(Modifier.matchParentSize().background(
            Brush.horizontalGradient(listOf(InkDeep.copy(alpha = 0.97f), Ink.copy(alpha = 0.88f), Ink.copy(alpha = 0.45f))),
        ))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(s.formatCoverDate(today), color = Paper.copy(alpha = .85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (budget == null) {
                Caption(s.pick("HÔM NAY ĐÃ CHI", "SPENT TODAY"), AntiqueBright)
                Counted(rememberRolling("spent-$today-${view.currency}", view.spentToday), view, more = true) { moneyText(it, view.currency) }
                dualMoneyText(view.spentToday, view.currency, view.exchange)?.let { alt ->
                    Text(alt, color = AntiqueBright.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                val month = moneyText(view.spentMonth, view.currency)
                Quiet(s.pick("Tháng này $month (phần mình chi)", "This month $month (my share)"))
                otherSpending(view, s)?.let { Quiet(it) }
            } else {
                val (label, amount) = when {
                    budget.over -> s.pick("ĐÃ VƯỢT HẠN MỨC THÁNG", "OVER THE MONTHLY LIMIT") to -budget.remaining
                    budget.leftToday < 0 -> s.pick("HÔM NAY CHI QUÁ NHỊP", "OVER TODAY'S PACE") to -budget.leftToday
                    else -> s.pick("HÔM NAY CÒN CHI ĐƯỢC", "LEFT TO SPEND TODAY") to budget.leftToday
                }
                Caption(label, if (budget.over || budget.leftToday < 0) Rose else JadeBright)
                // Going from "left" to "over" is one move through zero; the monthly limit is another figure.
                val signed = if (budget.over) budget.remaining else budget.leftToday
                Counted(rememberRolling((if (budget.over) "month" else "left") + "-$today-${view.currency}-${budget.limit}", signed), view) { budget.text(abs(it)) }
                dualMoneyText(amount, view.currency, view.exchange)?.let { alt ->
                    Text(alt, color = AntiqueBright.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (!budget.over && budget.leftToday < 0) {
                    Quiet(s.pick(
                        "Đã chi ${budget.text(budget.spentToday)} · nhịp ${budget.text(budget.allowance)}/ngày",
                        "Spent ${budget.text(budget.spentToday)} · ${budget.text(budget.allowance)}/day pace",
                    ))
                }
                BudgetBar(budget, Modifier.padding(top = 4.dp), rememberRolling("used-${today.withDayOfMonth(1)}-${view.currency}-${budget.limit}", budget.spent))
                Text(
                    "${budget.text(budget.spent)} / ${moneyText(budget.limit, view.currency)} · " +
                        s.pick("còn ${s.days(budget.daysLeft)}", "${s.days(budget.daysLeft)} left"),
                    color = Paper.copy(alpha = .9f), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                )
                listOfNotNull(firstMonthNote(budget, s), budgetNote(budget, s), otherSpending(view, s)).forEach { Quiet(it) }
            }
        }
    }
}

/** The figure of the day. While it moves, what was just spent or taken back rises beside it. */
@Composable
private fun Counted(rolling: Rolling, view: Overview, more: Boolean = false, text: (Long) -> String) = Box(Modifier.fillMaxWidth()) {
    Figure(text(rolling.rounded()), Modifier.semantics { contentDescription = text(rolling.end.toLong()) })
    ChangeTag(rolling, Modifier.align(Alignment.CenterEnd)) { change ->
        // With a limit the figure is what remains, without one it is what was spent.
        val spent = (change > 0) == more
        Text(
            (if (spent) "−" else "+") + moneyText(abs(change).toLong(), view.currency), Modifier.background(InkDeep.copy(alpha = .8f), Cut(6f)).padding(horizontal = 9.dp, vertical = 3.dp),
            color = if (spent) Rose else JadeBright, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
        )
    }
}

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

/** Fill = money used, tick = where the calendar stands. Fill left of the tick means there is room. */
@Composable
fun BudgetBar(budget: BudgetStatus, modifier: Modifier = Modifier, rolling: Rolling? = null) {
    val s = LocalStrings.current
    val color = when { budget.over -> Rose; budget.tight || budget.leftToday < 0 -> AntiqueBright; else -> Jade }
    val used = (budget.used * 100).toInt()
    val elapsed = (budget.elapsed * 100).toInt()
    Canvas(modifier.fillMaxWidth().height(14.dp).semantics {
        contentDescription = s.pick("Đã dùng $used% hạn mức, đã qua $elapsed% tháng", "$used% of the limit used, $elapsed% of the month gone")
    }) {
        val top = 3.dp.toPx()
        val bar = androidx.compose.ui.geometry.Size(size.width, 8.dp.toPx())
        val radius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
        drawRoundRect(color.copy(alpha = .22f), Offset(0f, top), bar, radius)
        fun part(value: Double) = (value / budget.limit.coerceAtLeast(1)).coerceIn(0.0, 1.0).toFloat()
        val fill = if (rolling == null) budget.used.coerceIn(0f, 1f) else part(rolling.value)
        // The stretch that was just used up glows before it joins the rest.
        if (rolling != null && rolling.moving && rolling.change > 0) {
            val new = part(rolling.end)
            drawRoundRect(CarmineBright.copy(alpha = 1 - rolling.time), Offset(0f, top), bar.copy(width = maxOf(size.width * new, 8.dp.toPx())), radius)
        }
        if (fill > 0) drawRoundRect(color, Offset(0f, top), bar.copy(width = maxOf(size.width * fill, 8.dp.toPx())), radius)
        val x = (size.width * budget.elapsed).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
        drawLine(InkDeep, Offset(x, 0f), Offset(x, size.height), 5.dp.toPx())
        drawLine(Paper, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
    }
}

@Composable
private fun StreakPanel(streak: Streak, s: AppStrings, closeDay: (LocalDate) -> Unit) {
    val today = streak.week.last().first
    LedgerPanel(accent = if (streak.closedToday) Jade else Antique) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val grown = rememberRolling("streak", streak.current.toLong())
            val flares = streak.closedToday && grown.moving && grown.change > 0
            Flame(streak.closedToday, Modifier.size(38.dp).graphicsLayer {
                val pop = if (flares) 1 + .5f * sin(grown.time.span(0f, .5f) * PI).toFloat() else 1f
                scaleX = pop; scaleY = pop; transformOrigin = TransformOrigin(.5f, .9f)
            }.drawBehind { if (flares) sparks(grown.time, listOf(AntiqueBright, CarmineBright), 14, reach = 40.dp.toPx()) })
            Column(Modifier.weight(1f)) {
                Headline(
                    if (streak.current == 0) s.pick("Bắt đầu chuỗi chốt sổ", "Start a daily streak")
                    else s.pick("Chuỗi ${streak.current} ngày", "${streak.current}-day streak"),
                    size = 22,
                )
                Quiet(when {
                    streak.closedToday -> s.pick("Hôm nay đã chốt.", "Today is closed.")
                    streak.current == 0 -> s.pick("Mỗi tối một phút: xem lại, bổ sung, chốt. Ngày không chi cũng tính.",
                        "One minute each evening: review, complete, close. Days without spending count too.")
                    else -> s.pick("Chốt sổ hôm nay để giữ chuỗi.", "Close today to keep it going.")
                })
            }
            if (streak.best > 0) Badge(
                if (streak.closedToday && streak.current >= streak.best) s.pick("Dài nhất", "Longest") else s.pick("Kỷ lục ${streak.best}", "Best ${streak.best}"), Antique,
            )
        }
        WeekDots(streak.week)
        if (!streak.closedToday) BigAction(s.pick("Chốt sổ hôm nay", "Close today")) { closeDay(today) }
        else Link(s.pick("Xem lại hôm nay", "Review today"), { closeDay(today) })
        if (streak.canRepairYesterday) Link(s.pick("Chốt bù hôm qua để nối chuỗi", "Close yesterday to rejoin the streak"), { closeDay(today.minusDays(1)) }, color = AntiqueBright)
    }
}

@Composable
fun WeekDots(week: List<Pair<LocalDate, Boolean>>) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEachIndexed { index, (day, closed) ->
            val name = s.shortWeekday(day.dayOfWeek)
            Column(
                Modifier.clearAndSetSemantics { contentDescription = "$name ${day.dayOfMonth}: " + if (closed) s.pick("đã chốt", "closed") else s.pick("chưa chốt", "open") },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(name, color = if (index == week.lastIndex) AntiqueBright else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                val full by animateFloatAsState(if (closed) 1f else 0f, spring(dampingRatio = .45f, stiffness = Spring.StiffnessMediumLow), label = "Closed")
                Box(
                    Modifier.size(34.dp).graphicsLayer { val pop = 1 + .35f * (full * (1 - full) * 4).coerceIn(-.3f, 1f); scaleX = pop; scaleY = pop }
                        .background(lerp(InkDeep, Jade, full.coerceIn(0f, 1f)), DiamondShape())
                        .border(1.2.dp, if (closed) JadeBright else if (index == week.lastIndex) Antique else OutlineInk, DiamondShape()),
                    contentAlignment = Alignment.Center,
                ) {
                    if (closed) Sigil("check", InkDeep, Modifier.size(14.dp))
                    else Text("${day.dayOfMonth}", color = if (index == week.lastIndex) AntiqueBright else Muted, fontSize = with(LocalDensity.current) { 12.dp.toSp() }, fontWeight = FontWeight.Bold)
                }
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
fun Figure(text: String, modifier: Modifier = Modifier, color: Color = Paper, size: Int = 38, center: Boolean = false) = BoxWithConstraints(modifier, if (center) Alignment.Center else Alignment.TopStart) {
    // A bold digit is a little under 0.6 of the text size wide; separators are narrower.
    val width = text.sumOf { if (it.isDigit() || it == '≈') 0.6 else 0.45 } * LocalDensity.current.fontScale
    val fit = (maxWidth.value / width).coerceIn(12.0, size.toDouble())
    Text(text, color = color, fontSize = fit.sp, lineHeight = (fit * 1.15).sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
}
