package vn.qltc.sokysu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Insight
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.Tone
import vn.qltc.sokysu.data.moneyText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class TodayActions(
    val goals: () -> Unit, val closeDay: (LocalDate) -> Unit, val add: () -> Unit, val repeat: (Entry) -> Unit,
    val insight: (Insight) -> Unit, val analysis: () -> Unit, val journal: () -> Unit,
    val entry: (String) -> Unit, val demo: () -> Unit,
)

/** One screen, one question: how is today going, and what is the next small step? */
fun LazyListScope.todayPage(state: Snapshot, view: Overview, today: LocalDate, act: TodayActions) {
    item("hero") { Hero(view, today, canPlan = state.activeEntries.isNotEmpty(), act.goals) }
    if (state.activeEntries.isEmpty()) {
        item("start") {
            LedgerPanel {
                Headline("Bắt đầu bằng một khoản", size = 22)
                Quiet("Ghi khoản chi gần nhất của bạn, mất chừng năm giây. Hoặc xem thử sổ mẫu đã có sẵn bốn tháng dữ liệu.")
                BigAction("Ghi khoản đầu tiên", onClick = act.add)
                if (!state.demo) Link("Xem sổ mẫu", act.demo)
            }
        }
        return
    }
    item("streak") { StreakPanel(view.streak, act.closeDay) }
    if (view.frequent.isNotEmpty()) item("repeat") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("GHI LẠI KHOẢN QUEN", Antique)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(view.frequent, key = Entry::id) { FrequentChip(it) { act.repeat(it) } }
            }
        }
    }
    if (view.insights.isNotEmpty()) item("insights") {
        LedgerPanel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Headline("Đáng chú ý", Modifier.weight(1f), size = 22)
                Link("Phân tích ›", act.analysis)
            }
            view.insights.take(2).forEach { InsightRow(it) { act.insight(it) } }
        }
    }
    item("recent") { Column { Section("Gần đây", "Nhật ký", act.journal) } }
    items(state.activeEntries.take(4), key = { "recent-" + it.id }) { TransactionRow(it, state.cards) { act.entry(it.id) } }
}

@Composable
private fun Hero(view: Overview, today: LocalDate, canPlan: Boolean, goals: () -> Unit) {
    val shape = Cut(20f)
    val budget = view.budget
    val date = today.format(DateTimeFormatter.ofPattern("EEEE, dd.MM", Locale.forLanguageTag("vi-VN")))
        .replaceFirstChar(Char::titlecase)
    Box(
        Modifier.fillMaxWidth()
            .tactileClickable(role = Role.Button, pressedScale = 0.98f, onClick = goals)
            .clip(shape).background(Panel)
            .border(1.2.dp, Antique.copy(alpha = 0.62f), shape)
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
            Text(date, color = Paper.copy(alpha = .85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (budget == null) {
                Caption("HÔM NAY ĐÃ CHI", AntiqueBright)
                Figure(moneyText(view.spentToday, view.currency))
                Quiet("Tháng này ${moneyText(view.spentMonth, view.currency)} (phần mình chi)")
                // On an empty ledger the first entry is the only step worth offering.
                if (canPlan) Action("Đặt hạn mức tháng", Modifier.padding(top = 4.dp), onClick = goals)
            } else {
                val (label, amount) = when {
                    budget.over -> "ĐÃ VƯỢT HẠN MỨC THÁNG" to -budget.remaining
                    budget.leftToday < 0 -> "HÔM NAY CHI QUÁ NHỊP" to -budget.leftToday
                    else -> "HÔM NAY CÒN CHI ĐƯỢC" to budget.leftToday
                }
                Caption(label, if (budget.over || budget.leftToday < 0) Rose else JadeBright)
                Figure(moneyText(amount, view.currency))
                BudgetBar(budget, Modifier.padding(top = 4.dp))
                Text(
                    "${moneyText(budget.spent, view.currency)} / ${moneyText(budget.goal.amount, view.currency)} · còn ${budget.daysLeft} ngày",
                    color = Paper.copy(alpha = .9f), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/** Fill = money used, tick = where the calendar stands. Fill left of the tick means there is room. */
@Composable
fun BudgetBar(budget: BudgetStatus, modifier: Modifier = Modifier) {
    val color = when { budget.over -> Rose; budget.tight -> Antique; else -> Jade }
    Canvas(modifier.fillMaxWidth().height(14.dp).semantics {
        contentDescription = "Đã dùng ${(budget.used * 100).toInt()}% hạn mức, đã qua ${(budget.elapsed * 100).toInt()}% tháng"
    }) {
        val top = 3.dp.toPx()
        val bar = androidx.compose.ui.geometry.Size(size.width, 8.dp.toPx())
        val radius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
        drawRoundRect(color.copy(alpha = .22f), Offset(0f, top), bar, radius)
        val used = budget.used.coerceIn(0f, 1f)
        if (used > 0) drawRoundRect(color, Offset(0f, top), bar.copy(width = maxOf(size.width * used, 8.dp.toPx())), radius)
        val x = (size.width * budget.elapsed).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
        drawLine(InkDeep, Offset(x, 0f), Offset(x, size.height), 5.dp.toPx())
        drawLine(Paper, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
    }
}

@Composable
private fun StreakPanel(streak: Streak, closeDay: (LocalDate) -> Unit) {
    val today = streak.week.last().first
    LedgerPanel(accent = if (streak.closedToday) Jade else Antique) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Flame(streak.closedToday, Modifier.size(38.dp))
            Column(Modifier.weight(1f)) {
                Headline(if (streak.current == 0) "Bắt đầu chuỗi chốt sổ" else "Chuỗi ${streak.current} ngày", size = 22)
                Quiet(when {
                    streak.closedToday && streak.current >= streak.best -> "Hôm nay đã chốt. Đây là chuỗi dài nhất của bạn."
                    streak.closedToday -> "Hôm nay đã chốt. Kỷ lục: ${streak.best} ngày."
                    streak.current == 0 -> "Mỗi tối một phút: xem lại, bổ sung, chốt. Ngày không chi cũng tính."
                    else -> "Chốt sổ hôm nay để giữ chuỗi."
                })
            }
        }
        WeekDots(streak.week)
        if (!streak.closedToday) BigAction("Chốt sổ hôm nay") { closeDay(today) }
        else Link("Xem lại hôm nay", { closeDay(today) })
        if (streak.canRepairYesterday) Link("Chốt bù hôm qua để nối chuỗi", { closeDay(today.minusDays(1)) }, color = AntiqueBright)
    }
}

@Composable
fun WeekDots(week: List<Pair<LocalDate, Boolean>>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEachIndexed { index, (day, closed) ->
            val name = shortWeekday(day.dayOfWeek)
            Column(
                Modifier.semantics(mergeDescendants = true) { contentDescription = "$name: ${if (closed) "đã chốt" else "chưa chốt"}" },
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

fun shortWeekday(day: DayOfWeek): String = if (day == DayOfWeek.SUNDAY) "CN" else "T${day.value + 1}"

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

/** The one large number of a screen, in the plain UI face so digits stay easy to scan. */
@Composable
fun Figure(text: String, modifier: Modifier = Modifier, color: Color = Paper, size: Int = 38) {
    Text(text, modifier, color = color, fontSize = size.sp, lineHeight = (size * 1.15f).sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
}
