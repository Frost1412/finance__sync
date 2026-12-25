package vn.qltc.sokysu.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.Tone
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.owed

class TodayActions(
    val goals: () -> Unit, val closeDay: (LocalDate) -> Unit, val add: () -> Unit, val repeat: (Entry) -> Unit,
    val insight: (Insight) -> Unit, val analysis: () -> Unit, val journal: () -> Unit,
    val savings: () -> Unit, val debts: () -> Unit,
    val entry: (String) -> Unit, val demo: () -> Unit, val guide: () -> Unit, val sync: SyncState,
)

/** One screen, one question: how is today going, and what is the next small step? */
fun LazyListScope.todayPage(state: Snapshot, view: Overview, today: LocalDate, s: AppStrings, act: TodayActions) {
    item("hero") { Hero(view, today, canPlan = state.activeEntries.isNotEmpty(), s, act.goals) }
    if (state.activeEntries.isEmpty()) {
        item("start") { EmptyLedger(state.demo, act) }
        return
    }
    item("streak") { StreakPanel(view.streak, s, act.closeDay) }
    if (view.frequent.isNotEmpty()) item("repeat") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption(s.pick("GHI LẠI KHOẢN QUEN", "LOG A REGULAR AGAIN"), Antique)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(view.frequent, key = Entry::id) { FrequentChip(it) { act.repeat(it) } }
            }
        }
    }
    if (view.insights.isNotEmpty()) item("insights") {
        LedgerPanel(Modifier.metaphorEntrance("today-insights", delayMs = 130)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Headline(s.pick("Đáng chú ý", "Worth a look"), Modifier.weight(1f), size = 22)
                Link(s.pick("Phân tích ›", "Analysis ›"), act.analysis)
            }
            view.insights.take(2).forEach { InsightRow(it) { act.insight(it) } }
        }
    }
    item("plans") { PlansPanel(state, s, act) }
    item("recent") { Column { Section(s.recentEntries, s.tabJournal, act.journal) } }
    items(state.activeEntries.take(4), key = { "recent-" + it.id }) { TransactionRow(it, state.cards, s, exchange = state.exchange) { act.entry(it.id) } }
}

/** Money that is neither spent nor in the account: put aside, or still owed by others. */
@Composable
private fun PlansPanel(state: Snapshot, s: AppStrings, act: TodayActions) = LedgerPanel(Modifier.metaphorEntrance("today-plans", delayMs = 150)) {
    val people = remember(state.debts, state.index) { owed(state.debts, state.entries) }
    val saved = state.savings.groupBy(Saving::currency).mapValues { (_, rows) -> rows.sumOf(Saving::saved) }
    DataRow(s.pick("Để dành", "Savings"), if (state.savings.isEmpty()) s.pick("Đặt mục tiêu cho một món hay một chuyến đi", "Set a goal for a purchase or a trip")
        else s.pick("${state.savings.size} mục tiêu", if (state.savings.size == 1) "1 goal" else "${state.savings.size} goals"),
        if (state.savings.isEmpty()) "" else amountsText(saved), act.savings)
    if (state.debts.isNotEmpty()) DataRow(s.pick("Ai còn nợ mình", "Who owes me"),
        if (people.isEmpty()) s.pick("Mọi người đã trả xong", "Everyone has paid back") else people.map { it.person }.distinct().joinToString(),
        if (people.isEmpty()) "" else owedText(people), act.debts)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyLedger(demo: Boolean, act: TodayActions) {
    val s = LocalStrings.current
    val sync = act.sync
    LedgerPanel(Modifier.metaphorEntrance("today-start", delayMs = 70), accent = CarmineBright) {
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
private fun Hero(view: Overview, today: LocalDate, canPlan: Boolean, s: AppStrings, goals: () -> Unit) {
    val shape = Cut(20f)
    val budget = view.budget
    Box(
        Modifier.metaphorEntrance("today-hero", offsetYDp = 16f).fillMaxWidth()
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
                Figure(moneyText(view.spentToday, view.currency))
                dualMoneyText(view.spentToday, view.currency, view.exchange)?.let { alt ->
                    Text(alt, color = AntiqueBright.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                val month = moneyText(view.spentMonth, view.currency)
                Quiet(s.pick("Tháng này $month (phần mình chi)", "This month $month (my share)"))
                otherSpending(view, s)?.let { Quiet(it) }
                // On an empty ledger the first entry is the only step worth offering.
                if (canPlan) Action(s.pick("Đặt hạn mức tháng", "Set a monthly limit"), Modifier.padding(top = 4.dp), onClick = goals)
            } else {
                val (label, amount) = when {
                    budget.over -> s.pick("ĐÃ VƯỢT HẠN MỨC THÁNG", "OVER THE MONTHLY LIMIT") to -budget.remaining
                    budget.leftToday < 0 -> s.pick("HÔM NAY CHI QUÁ NHỊP", "OVER TODAY'S PACE") to -budget.leftToday
                    else -> s.pick("HÔM NAY CÒN CHI ĐƯỢC", "LEFT TO SPEND TODAY") to budget.leftToday
                }
                Caption(label, if (budget.over || budget.leftToday < 0) Rose else JadeBright)
                Figure(budget.text(amount))
                dualMoneyText(amount, view.currency, view.exchange)?.let { alt ->
                    Text(alt, color = AntiqueBright.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                if (!budget.over && budget.leftToday < 0) {
                    Quiet(s.pick(
                        "Đã chi ${budget.text(budget.spentToday)} · nhịp ${budget.text(budget.allowance)}/ngày",
                        "Spent ${budget.text(budget.spentToday)} · ${budget.text(budget.allowance)}/day pace",
                    ))
                }
                BudgetBar(budget, Modifier.padding(top = 4.dp))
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
fun BudgetBar(budget: BudgetStatus, modifier: Modifier = Modifier) {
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
        val fill = budget.used.coerceIn(0f, 1f)
        if (fill > 0) drawRoundRect(color, Offset(0f, top), bar.copy(width = maxOf(size.width * fill, 8.dp.toPx())), radius)
        val x = (size.width * budget.elapsed).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
        drawLine(InkDeep, Offset(x, 0f), Offset(x, size.height), 5.dp.toPx())
        drawLine(Paper, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
    }
}

@Composable
private fun StreakPanel(streak: Streak, s: AppStrings, closeDay: (LocalDate) -> Unit) {
    val today = streak.week.last().first
    LedgerPanel(Modifier.metaphorEntrance("today-streak", delayMs = 70), accent = if (streak.closedToday) Jade else Antique) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Flame(streak.closedToday, Modifier.size(38.dp))
            Column(Modifier.weight(1f)) {
                Headline(
                    if (streak.current == 0) s.pick("Bắt đầu chuỗi chốt sổ", "Start a daily streak")
                    else s.pick("Chuỗi ${streak.current} ngày", "${streak.current}-day streak"),
                    size = 22,
                )
                Quiet(when {
                    streak.closedToday && streak.current >= streak.best -> s.pick("Hôm nay đã chốt. Đây là chuỗi dài nhất của bạn.", "Today is closed. This is your longest streak.")
                    streak.closedToday -> s.pick("Hôm nay đã chốt. Kỷ lục: ${s.days(streak.best)}.", "Today is closed. Best so far: ${s.days(streak.best)}.")
                    streak.current == 0 -> s.pick("Mỗi tối một phút: xem lại, bổ sung, chốt. Ngày không chi cũng tính.",
                        "One minute each evening: review, complete, close. Days without spending count too.")
                    else -> s.pick("Chốt sổ hôm nay để giữ chuỗi.", "Close today to keep it going.")
                })
            }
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
private fun FrequentChip(entry: Entry, click: () -> Unit) {
    val shape = Cut(9f)
    Row(
        Modifier.heightIn(min = 52.dp)
            .tactileClickable(role = Role.Button, onClick = click)
            .background(PanelRaised, shape).border(1.dp, OutlineInk, shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Sigil(categoryIcon(entry.category), Antique, Modifier.size(18.dp))
        Column {
            Text(entry.merchant, color = Paper, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(moneyText(entry.amount, entry.currency), color = Muted, fontSize = 12.5.sp)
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
