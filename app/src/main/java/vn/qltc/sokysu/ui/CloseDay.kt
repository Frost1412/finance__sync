package vn.qltc.sokysu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.StepHost
import vn.qltc.sokysu.StreakFlame
import vn.qltc.sokysu.TurningCount
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Question
import vn.qltc.sokysu.data.Review
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.reviews
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.rememberIgnition
import vn.qltc.sokysu.sparks

/** Full-screen task on top of the ledger; swallows touches so nothing underneath reacts. */
@Composable
fun Overlay(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = close)
    Box(Modifier.fillMaxSize().background(Ink).pointerInput(Unit) {}, contentAlignment = Alignment.TopCenter) {
        MetaphorBackdrop(Modifier.fillMaxSize())
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxSize().statusBarsPadding().displayCutoutPadding()
                .navigationBarsPadding().imePadding().padding(horizontal = 16.dp),
            content = content,
        )
    }
}

private sealed interface Step {
    data class Ask(val review: Review) : Step
    data object Confirm : Step
    data object Done : Step
}

/** The daily minute: one question per screen, then a last look at the day, then the streak. */
@Composable
fun CloseDay(
    model: LedgerModel, state: Snapshot, view: Overview, day: LocalDate, today: LocalDate, add: () -> Unit, close: () -> Unit,
) {
    var handled by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var done by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Answers can settle later questions too (one alias covers many charges), so the queue is always derived.
    // Checks are frozen: closing the day must not reshuffle the steps behind the final screen.
    val checks = remember { state.checks }
    val before = remember { view.streak }
    val queue = remember(state.entries, state.cards, handled) {
        reviews(state.entries, state.cards, checks, day).filter { it.key !in handled }
    }
    val step = when {
        done -> Step.Done
        queue.isNotEmpty() -> Step.Ask(queue.first())
        else -> Step.Confirm
    }
    val progress by animateFloatAsState(
        if (done) 1f else (handled.size + .15f) / (handled.size + queue.size + 1f), tween(300), label = "CloseDayProgress",
    )
    fun answer(key: String, action: (suspend () -> Unit)? = null) {
        error = ""
        scope.launch {
            try {
                action?.invoke()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (key !in handled) handled = handled + key
            } catch (failure: IllegalArgumentException) {
                error = s.saveError(failure)
            }
        }
    }

    Overlay(close) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconAction("close", s.close, onClick = close)
            Canvas(Modifier.weight(1f).height(12.dp)) {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(PanelRaised, cornerRadius = radius)
                drawRoundRect(Jade, size = Size(size.width * progress, size.height), cornerRadius = radius)
                drawRoundRect(JadeBright.copy(alpha = .55f), Offset(size.height / 2, size.height * .22f),
                    Size((size.width * progress - size.height).coerceAtLeast(0f), size.height * .22f), radius)
            }
        }
        if (!state.demo) OneTimeHint(model.guide, Hint.CLOSE_DAY, s.pick("Chốt sổ là xác nhận đã ghi đủ. Ngày không chi cũng tính.", "Closing confirms the day is complete. Days without spending count too."))
        // Each question is a step further, however many the answers before it settled along the way.
        StepHost(
            step, when (step) { is Step.Ask -> handled.size; Step.Confirm -> 1000; Step.Done -> 1001 }, Modifier.weight(1f).fillMaxWidth(),
            { if (it is Step.Ask) it.review.key else it.toString() },
        ) { page ->
            when (page) {
                is Step.Ask -> if (page.review.question == Question.CATEGORY) {
                    AskCategory(page.review.entry, today, state.activeEntries, state.exchange, { answer(page.review.key) }) { category ->
                        answer(page.review.key) { model.edit { recategorize(page.review.entry.id, category) } }
                    }
                } else {
                    AskCard(page.review.entry, today, state, { answer(page.review.key) }) { card ->
                        answer(page.review.key) { model.edit { assign(page.review.entry.id, card) } }
                    }
                }
                Step.Confirm -> ConfirmDay(state, view.exchange, day, today, add) {
                    scope.launch {
                        try {
                            model.edit { closeDay(day, today) }
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            done = true
                        } catch (failure: IllegalArgumentException) {
                            error = s.saveError(failure)
                        }
                    }
                }
                Step.Done -> Finished(before, view, close)
            }
        }
        if (error.isNotBlank()) Text(error, Modifier.padding(vertical = 10.dp), color = Rose, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Prompt(title: String, entry: Entry, today: LocalDate, exchange: Exchange) {
    val s = LocalStrings.current
    Headline(title, Modifier.padding(top = 10.dp), size = 27)
    LedgerPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.merchant, color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Quiet("${s.dateHeading(entry.date, today)} · ${entry.time}")
            }
            Column(horizontalAlignment = Alignment.End) {
                Figure(moneyText(entry.amount, entry.currency), size = 22)
                dualMoneyText(entry.amount, entry.currency, exchange)?.let { alt ->
                    Text(alt, color = AntiqueBright, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AskCategory(entry: Entry, today: LocalDate, entries: List<Entry>, exchange: Exchange, skip: () -> Unit, pick: (String) -> Unit) {
    val s = LocalStrings.current
    val guess = remember(entry.id) { suggestCategory(entry.merchant, entries).takeIf { it != OTHER } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Prompt(s.pick("Khoản này thuộc về đâu?", "Where does this belong?"), entry, today, exchange)
        (listOfNotNull(guess) + LocalCategories.current.options(income = false).filter { it != guess }).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { category ->
                    AnswerTile(
                        if (category == OTHER) s.pick("Đúng là khoản khác", "Really is other") else s.categoryLabel(category), categoryIcon(category),
                        if (category == guess) s.pick("Gợi ý", "Suggested") else null, Modifier.weight(1f),
                    ) { pick(category) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Link(s.pick("Để sau", "Later"), skip, color = Muted)
    }
}

@Composable
private fun AskCard(entry: Entry, today: LocalDate, state: Snapshot, skip: () -> Unit, pick: (String) -> Unit) {
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Prompt(s.pick("Bạn trả bằng thẻ nào?", "Which card did you use?"), entry, today, state.exchange)
        if (entry.cardRaw.isNotBlank()) Quiet(s.pick(
            "Wallet gửi tên “${entry.cardRaw}”. Chọn một lần, sổ sẽ tự nhận ra ở những lần sau.",
            "Wallet calls it “${entry.cardRaw}”. Pick once and the ledger will recognize it from now on.",
        ))
        state.cards.forEach { card ->
            val hint = if (card.currency != entry.currency) {
                s.pick("Tự quy đổi ${entry.currency} → ${card.currency}", "Auto-converts ${entry.currency} → ${card.currency}")
            } else null
            AnswerTile(card.name, "cards", hint, Modifier.fillMaxWidth(), cardColor(card)) { pick(card.id) }
        }
        Link(s.pick("Để sau", "Later"), skip, color = Muted)
    }
}

@Composable
private fun AnswerTile(
    label: String, icon: String, badge: String?, modifier: Modifier, color: androidx.compose.ui.graphics.Color = Jade, click: () -> Unit,
) {
    val shape = Cut(10f)
    Row(
        modifier.heightIn(min = 60.dp)
            .tactileClickable(role = Role.Button, pressedScale = .95f, onClick = click)
            .background(if (badge != null) Jade.copy(alpha = .18f) else PanelRaised, shape)
            .border(if (badge != null) 1.6.dp else 1.dp, if (badge != null) Jade else OutlineInk, shape)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Sigil(icon, color, Modifier.size(22.dp))
        Column {
            Text(label, color = Paper, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
            if (badge != null) Text(badge, color = JadeBright, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ConfirmDay(state: Snapshot, exchange: Exchange, day: LocalDate, today: LocalDate, add: () -> Unit, confirm: () -> Unit) {
    val rows = state.activeEntries.filter { it.date == day.toString() }
    // Topping up a card spends nothing, so on its own it still makes a quiet day.
    val quiet = rows.all { it.effectiveKind == Kind.TOPUP }
    val shares = spendingValues(rows, own = true, allEntries = state.activeEntries).associate { it.entry.id to it.amount }
    val s = LocalStrings.current
    val title = if (day == today) {
        if (quiet) s.pick("Hôm nay không chi gì?", "Nothing spent today?") else s.pick("Sổ hôm nay đủ chưa?", "Is today complete?")
    } else {
        if (quiet) s.pick("Hôm qua không chi gì?", "Nothing spent yesterday?") else s.pick("Sổ hôm qua đủ chưa?", "Is yesterday complete?")
    }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Headline(title, size = 27)
            if (quiet) Quiet(s.pick(
                "Ngày không chi vẫn được tính vào chuỗi. Nếu còn khoản nào chưa ghi, thêm ngay bây giờ.",
                "A day without spending still counts. If something is missing, add it now.",
            ))
            if (rows.isNotEmpty()) {
                MoneySummary(rows, state.activeEntries, own = true, exchange, size = 34)
                Quiet(s.txCount(rows.size))
                rows.forEach { entry ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sigil(categoryIcon(entry.category), Antique, Modifier.size(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.merchant, color = Paper, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (entry.effectiveKind != Kind.EXPENSE) Text(s.kindTitle(entry.effectiveKind), color = Muted, fontSize = 12.5.sp)
                            if (entry.split) Text(moneyText(entry.amount, entry.currency).let { s.pick("Hóa đơn $it, đã chia", "Bill of $it, split") }, color = Muted, fontSize = 12.5.sp)
                        }
                        // Lines show the same share the total is made of, so they add up.
                        val incoming = entry.effectiveKind == Kind.INCOME || entry.effectiveKind == Kind.REFUND
                        Text((if (incoming) "+" else "") + moneyText(abs(shares[entry.id] ?: entry.amount), entry.currency),
                            color = if (incoming) JadeBright else if (entry.effectiveKind == Kind.TOPUP) Muted else Paper,
                            fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Action(s.pick("Thêm khoản còn thiếu", "Add a missing entry"), primary = false, onClick = add)
        }
        BigAction(
            if (quiet) s.pick("Đúng, chốt sổ", "Right, close it") else s.pick("Đủ rồi, chốt sổ", "Complete, close it"),
            Modifier.padding(vertical = 12.dp), onClick = confirm,
        )
    }
}

@Composable
private fun Finished(before: Streak, view: Overview, close: () -> Unit) {
    val s = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    val streak = view.streak
    val grows = streak.current > before.current
    // The ledger answers a moment after the tap. A day that was closed already adds nothing and needs no waiting for.
    val ignition = rememberIgnition(grows || before.closedToday) { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    val lit = ignition.caught
    val shown = if (lit) streak else before
    val reached = lit && grows && streak.current >= before.milestone
    val breath = rememberInfiniteTransition("Flame").animateFloat(0f, 1f, infiniteRepeatable(tween(12_000, easing = LinearEasing)), "Breath")
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.padding(top = 30.dp), Alignment.Center) {
                Canvas(Modifier.size(170.dp)) {
                    drawCircle(Brush.radialGradient(listOf(CarmineBright.copy(alpha = .42f * ignition.heat.coerceIn(0f, 1f)), Color.Transparent), radius = size.minDimension * .7f), size.minDimension * .7f)
                    sparks(ignition.burst, listOf(AntiqueBright, Antique, CarmineBright), if (reached) 44 else 26, reach = size.minDimension * if (reached) 1.05f else .8f)
                }
                StreakFlame(FlameColors, AntiqueBright, OutlineInk, Modifier.size(148.dp), heat = { ignition.heat }, breath = { breath.value * 7 })
            }
            Column(Modifier.clearAndSetSemantics { contentDescription = s.pick("${streak.current} ngày liên tiếp", "${s.days(streak.current)} in a row"); heading() }, horizontalAlignment = Alignment.CenterHorizontally) {
                TurningCount(shown.current) { Text("$it", color = if (lit) AntiqueBright else Muted, fontSize = 72.sp, lineHeight = 78.sp, fontWeight = FontWeight.ExtraBold) }
                Headline(if (reached) s.pick("Cột mốc ${streak.current} ngày!", "${streak.current} days reached!") else s.pick("ngày liên tiếp", if (streak.current == 1) "day in a row" else "days in a row"), size = 25, color = AntiqueBright)
            }
            Text(
                if (streak.current <= 1) s.pick("Khởi đầu tốt. Mai quay lại một phút nữa nhé.", "A good start. Come back for a minute tomorrow.")
                else s.days(streak.milestone - streak.current).let { s.pick("Còn $it nữa tới mốc ${streak.milestone}.", "$it to go until ${streak.milestone}.") },
                color = Paper, fontSize = 16.sp, textAlign = TextAlign.Center,
            )
            // On the day a milestone is reached the bar fills up before the next one begins.
            val goal = if (reached) before.milestone else streak.milestone
            SegmentedEnergyBar(shown.current.toFloat() / goal, Antique, Modifier.widthIn(max = 260.dp), goal.coerceAtMost(14), 9.dp)
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { WeekDots(shown.week) }
            view.budget?.let { Tomorrow(it) }
        }
        BigAction(s.pick("Xong", "Done"), Modifier.padding(vertical = 12.dp), onClick = close)
    }
}

@Composable
private fun Tomorrow(budget: BudgetStatus) {
    if (budget.daysLeft <= 1) return
    val s = LocalStrings.current
    LedgerPanel(accent = if (budget.over) Rose else Jade) {
        if (budget.over) {
            val excess = budget.text(-budget.remaining)
            val left = s.days(budget.daysLeft - 1)
            Quiet(s.pick("Tháng này đã vượt hạn mức $excess. Còn $left.", "This month is $excess over the limit, with $left left."))
        }
        else {
            Caption(s.pick("TỪ MAI, MỖI NGÀY CÒN", "FROM TOMORROW, PER DAY"), JadeBright)
            Figure(budget.text(budget.remaining / (budget.daysLeft - 1)), size = 26)
        }
    }
}
