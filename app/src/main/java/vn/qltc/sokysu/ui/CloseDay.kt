package vn.qltc.sokysu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Question
import vn.qltc.sokysu.data.Review
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.reviews
import vn.qltc.sokysu.data.spending
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.suggestCategory
import java.time.LocalDate
import kotlin.math.abs

/** Full-screen task on top of the ledger; swallows touches so nothing underneath reacts. */
@Composable
fun Overlay(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = close)
    Box(Modifier.fillMaxSize().background(Ink).pointerInput(Unit) {}, contentAlignment = Alignment.TopCenter) {
        AstrolabeBackdrop(Modifier.fillMaxSize())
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
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Answers can settle later questions too (one alias covers many charges), so the queue is always derived.
    // Checks are frozen: closing the day must not reshuffle the steps behind the final screen.
    val checks = remember { state.checks }
    val queue = remember(state.entries, state.cards, handled) {
        reviews(state.entries, state.cards, checks, day).filter { it.key !in handled }
    }
    val step = when {
        done -> Step.Done
        queue.isNotEmpty() -> Step.Ask(queue.first())
        else -> Step.Confirm
    }
    val progress by animateFloatAsState(
        if (done) 1f else (handled.size + .15f) / (handled.size + queue.size + 1f), tween(300), label = "Tiến độ",
    )
    fun answer(key: String, action: (suspend () -> Unit)? = null) {
        error = ""
        scope.launch {
            try {
                action?.invoke()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (key !in handled) handled = handled + key
            } catch (failure: IllegalArgumentException) {
                error = failure.message ?: "Chưa lưu được. Thử lại nhé."
            }
        }
    }

    Overlay(close) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconAction("close", "Đóng", close)
            Canvas(Modifier.weight(1f).height(12.dp)) {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(PanelRaised, cornerRadius = radius)
                drawRoundRect(Jade, size = Size(size.width * progress, size.height), cornerRadius = radius)
                drawRoundRect(JadeBright.copy(alpha = .55f), Offset(size.height / 2, size.height * .22f),
                    Size((size.width * progress - size.height).coerceAtLeast(0f), size.height * .22f), radius)
            }
        }
        AnimatedContent(
            step, Modifier.weight(1f),
            transitionSpec = {
                (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(140)))
            },
            contentKey = { if (it is Step.Ask) it.review.key else it.toString() }, label = "Bước chốt sổ",
        ) { page ->
            when (page) {
                is Step.Ask -> if (page.review.question == Question.CATEGORY) {
                    AskCategory(page.review.entry, today, state.activeEntries, { answer(page.review.key) }) { category ->
                        answer(page.review.key) { model.edit { recategorize(page.review.entry.id, category) } }
                    }
                } else {
                    AskCard(page.review.entry, today, state, { answer(page.review.key) }) { card ->
                        answer(page.review.key) { model.edit { assign(page.review.entry.id, card) } }
                    }
                }
                Step.Confirm -> ConfirmDay(state, day, today, add) {
                    scope.launch {
                        try {
                            model.edit { closeDay(day, today) }
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            done = true
                        } catch (failure: IllegalArgumentException) {
                            error = failure.message ?: "Chưa chốt được. Thử lại nhé."
                        }
                    }
                }
                Step.Done -> Finished(view, close)
            }
        }
        if (error.isNotBlank()) Text(error, Modifier.padding(vertical = 10.dp), color = Rose, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Prompt(title: String, entry: Entry, today: LocalDate) {
    Headline(title, Modifier.padding(top = 10.dp), size = 27)
    LedgerPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.merchant, color = Paper, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Quiet("${dateHeading(entry.date, today)} · ${entry.time}")
            }
            Figure(moneyText(entry.amount, entry.currency), size = 22)
        }
    }
}

@Composable
private fun AskCategory(entry: Entry, today: LocalDate, entries: List<Entry>, skip: () -> Unit, pick: (String) -> Unit) {
    val guess = remember(entry.id) { suggestCategory(entry.merchant, entries).takeIf { it != OTHER } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Prompt("Khoản này thuộc về đâu?", entry, today)
        (listOfNotNull(guess) + categories.filter { it != guess }).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { category ->
                    AnswerTile(
                        if (category == OTHER) "Đúng là khoản khác" else category, categoryIcon(category),
                        if (category == guess) "Gợi ý" else null, Modifier.weight(1f),
                    ) { pick(category) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Link("Để sau", skip, color = Muted)
    }
}

@Composable
private fun AskCard(entry: Entry, today: LocalDate, state: Snapshot, skip: () -> Unit, pick: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Prompt("Bạn trả bằng thẻ nào?", entry, today)
        if (entry.cardRaw.isNotBlank()) Quiet("Wallet gửi tên “${entry.cardRaw}”. Chọn một lần, sổ sẽ tự nhận ra ở những lần sau.")
        state.cards.filter { it.currency == entry.currency }.forEach { card ->
            AnswerTile(card.name, "cards", null, Modifier.fillMaxWidth(), cardColor(card)) { pick(card.id) }
        }
        Link("Để sau", skip, color = Muted)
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
private fun ConfirmDay(state: Snapshot, day: LocalDate, today: LocalDate, add: () -> Unit, confirm: () -> Unit) {
    val rows = state.activeEntries.filter { it.date == day.toString() && it.effectiveKind != Kind.TOPUP }
    val shares = spendingValues(rows, own = true, allEntries = state.activeEntries).associate { it.entry.id to it.amount }
    val name = if (day == today) "hôm nay" else "hôm qua"
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Headline(if (rows.isEmpty()) "${name.replaceFirstChar(Char::titlecase)} không chi gì?" else "Sổ $name đủ chưa?", size = 27)
            if (rows.isEmpty()) Quiet("Ngày không chi vẫn được tính vào chuỗi. Nếu còn khoản nào chưa ghi, thêm ngay bây giờ.")
            else {
                spending(rows, own = true, allEntries = state.activeEntries).toSortedMap().forEach { (currency, amount) ->
                    Figure(moneyText(amount, currency), size = 34)
                }
                Quiet("Phần mình chi, ${rows.size} giao dịch")
                rows.forEach { entry ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sigil(categoryIcon(entry.category), Antique, Modifier.size(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.merchant, color = Paper, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (entry.split) Text("Hóa đơn ${moneyText(entry.amount, entry.currency)}, đã chia", color = Muted, fontSize = 12.5.sp)
                        }
                        // Lines show the same share the total is made of, so they add up.
                        val share = shares[entry.id] ?: 0
                        Text((if (share < 0) "+" else "") + moneyText(abs(share), entry.currency),
                            color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Action("Thêm khoản còn thiếu", primary = false, onClick = add)
        }
        BigAction(if (rows.isEmpty()) "Đúng, chốt sổ" else "Đủ rồi, chốt sổ", Modifier.padding(vertical = 12.dp), onClick = confirm)
    }
}

@Composable
private fun Finished(view: Overview, close: () -> Unit) {
    val pop = remember { Animatable(.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = .45f, stiffness = Spring.StiffnessLow)) }
    val streak = view.streak
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            Flame(true, Modifier.padding(top = 24.dp).size(132.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value })
            Headline("${streak.current} ngày liên tiếp", size = 34, color = AntiqueBright)
            Text(
                if (streak.current == 1) "Khởi đầu tốt. Mai quay lại một phút nữa nhé."
                else "Còn ${streak.milestone - streak.current} ngày nữa tới mốc ${streak.milestone}.",
                color = Paper, fontSize = 16.sp, textAlign = TextAlign.Center,
            )
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { WeekDots(streak.week) }
            view.budget?.let { Tomorrow(it) }
        }
        BigAction("Xong", Modifier.padding(vertical = 12.dp), onClick = close)
    }
}

@Composable
private fun Tomorrow(budget: BudgetStatus) {
    if (budget.daysLeft <= 1) return
    LedgerPanel(accent = if (budget.over) Rose else Jade) {
        if (budget.over) Quiet("Tháng này đã vượt hạn mức ${moneyText(-budget.remaining, budget.goal.currency)}. Còn ${budget.daysLeft - 1} ngày.")
        else {
            Caption("TỪ MAI, MỖI NGÀY CÒN", JadeBright)
            Figure(moneyText(budget.remaining / (budget.daysLeft - 1), budget.goal.currency), size = 26)
        }
    }
}
