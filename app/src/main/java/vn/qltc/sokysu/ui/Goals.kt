package vn.qltc.sokysu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.abs
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.allOrOwn
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.challenges
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.usualMonth
import vn.qltc.sokysu.data.watches

fun LazyListScope.goalsPage(view: Overview, s: AppStrings, rate: (String) -> Unit, edit: (Goal) -> Unit) {
    pageTitle(s.pick("Mục tiêu tháng", "Monthly goals"), s.pick("HẠN MỨC CHI TIÊU", "SPENDING LIMITS"))
    item("overall") {
        val budget = view.budget
        LedgerPanel(accent = Jade) {
            Headline(s.pick("Cả tháng", "Whole month"), size = 22)
            if (budget == null) {
                Quiet(s.pick("Đặt một con số cho cả tháng. Sổ sẽ chia thành số tiền còn chi được mỗi ngày.",
                    "Set one figure for the month. The ledger turns it into what you can still spend each day."))
                BigAction(s.pick("Đặt hạn mức tháng", "Set a monthly limit")) { edit(Goal(view.currency, amount = 0)) }
            } else {
                BudgetSummary(budget)
                Quiet(budget.text(budget.allowance).let { s.pick("Để giữ nhịp, chi khoảng $it mỗi ngày từ hôm nay.", "To stay on pace, spend about $it a day from today.") })
                Action(s.pick("Đổi hạn mức", "Change limit"), primary = false) { edit(budget.goal) }
            }
        }
    }
    val unpriced = (listOfNotNull(view.budget) + view.otherBudgets + view.categoryBudgets).flatMap(BudgetStatus::unpriced).distinct()
    if (unpriced.isNotEmpty()) item("rates") {
        LedgerPanel(accent = Rose) {
            Quiet(s.pick("Có tỷ giá thì hạn mức tính được cả phần chi bằng loại tiền khác.", "With a rate, limits can count what you spend in other currencies too."))
            unpriced.forEach { Action(s.pick("Nhập tỷ giá $it", "Enter the $it rate"), primary = false) { rate(it) } }
        }
    }
    items(view.otherBudgets, key = { "overall-" + it.goal.currency }) { budget ->
        LedgerPanel(Modifier.tactileClickable(role = Role.Button, pressedScale = .98f) { edit(budget.goal) }, accent = Jade) {
            Headline(s.pick("Cả tháng", "Whole month") + " · " + budget.goal.currency, size = 20)
            BudgetSummary(budget)
        }
    }
    item("by-category") { Column { Section(s.byCategory, s.pick("Thêm", "Add")) { edit(Goal(view.currency, firstFree(view), 0)) } } }
    if (view.categoryBudgets.isEmpty()) item("none") { Quiet(s.pick("Chọn một danh mục hay chi quá tay và đặt hạn mức riêng cho nó.", "Pick a category that tends to run over and give it its own limit.")) }
    items(view.categoryBudgets, key = { it.goal.currency + it.goal.category }) { budget ->
        LedgerPanel(Modifier.tactileClickable(role = Role.Button, pressedScale = .98f) { edit(budget.goal) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Sigil(categoryIcon(budget.goal.category), Antique, Modifier.size(20.dp))
                Text(s.categoryLabel(budget.goal.category), Modifier.weight(1f), color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Sigil("arrow", Muted, Modifier.size(14.dp))
            }
            BudgetSummary(budget)
        }
    }
    item("note") { 
        Quiet(s.pick("Hạn mức tính theo phần mình chi, đã trừ hoàn tiền, và chỉ lưu trên máy này.",
            "Limits count your own share after refunds and are stored on this device only.") +
            if (view.otherBudgets.isEmpty()) "" else s.pick(" Loại tiền có hạn mức riêng chỉ tính ở hạn mức đó.", " A currency with its own limit counts there only."))
    }
}

private fun firstFree(view: Overview): String =
    categories.first { it == OTHER || view.categoryBudgets.none { budget -> budget.goal.category == it && budget.goal.currency == view.currency } }

/** What the limit adds from other currencies, or what it cannot add yet and why. */
fun firstMonthNote(budget: BudgetStatus, s: AppStrings): String? = budget.since?.let {
    val day = displayDate(it.toString()).take(5)
    val full = moneyText(budget.goal.amount, budget.goal.currency)
    s.pick("Tháng đầu chỉ tính từ $day. Từ tháng sau: $full.", "The first month counts from $day. From next month: $full.")
}

fun budgetNote(budget: BudgetStatus, s: AppStrings): String? {
    if (budget.foreign.isEmpty()) return null
    val parts = amountsText(budget.foreign)
    val missing = budget.unpriced.joinToString()
    return if (budget.approx) budget.text(budget.converted).let { s.pick("Gồm $it quy đổi từ $parts", "Includes $it converted from $parts") }
    else s.pick("Chưa tính $parts: thiếu tỷ giá $missing", "Not counting $parts: no rate for $missing yet")
}

@Composable
private fun BudgetSummary(budget: BudgetStatus) {
    val s = LocalStrings.current
    val left = budget.text(abs(budget.remaining))
    BudgetBar(budget)
    Row(Modifier.fillMaxWidth()) {
        Text("${budget.text(budget.spent)} / ${moneyText(budget.limit, budget.goal.currency)}", Modifier.weight(1f), color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(when {
            budget.over -> s.pick("Vượt $left", "$left over")
            budget.tight -> s.pick("Hơi nhanh · còn $left", "A bit fast · $left left")
            else -> s.pick("Còn $left", "$left left")
        }, color = if (budget.over) Rose else Muted, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
    }
    listOfNotNull(firstMonthNote(budget, s), budgetNote(budget, s)).forEach { Quiet(it) }
}

/** Same keypad as a new expense. Three levels come from the user's own past months, one tap each. */
@Composable
fun GoalForm(model: LedgerModel, state: Snapshot, view: Overview, goal: Goal, today: LocalDate, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    val existing = goal.amount > 0
    var currency by rememberSaveable { mutableStateOf(goal.currency) }
    var category by rememberSaveable { mutableStateOf(goal.category) }
    var amount by rememberSaveable { mutableStateOf(if (existing) wholeAmount(goal.amount, goal.currency) else "") }
    /** A ready-made figure is replaced by the next digit instead of growing by it. */
    var replace by rememberSaveable { mutableStateOf(existing) }
    val values = remember(state.activeEntries) { spendingValues(state.activeEntries, own = true) }
    // Judged on the same money the finished limit will watch.
    val counted = remember(values, state.goals, view.exchange, currency, category) {
        view.exchange.allOrOwn(values.filter { watches(Goal(currency, category, 0), state.goals, view.currency, it.currency) }, currency)
    }
    val usual = remember(counted, category) { usualMonth(counted, currency, category, today) }
    val approx = if (counted.any { it.entry.currency != currency }) APPROX else ""
    Overlay({ if (!work.busy) close() }) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction("close", s.close) { if (!work.busy) close() }
            Text(
                if (goal.overall) s.pick("Hạn mức tháng", "Monthly limit") else s.pick("Hạn mức danh mục", "Category limit"),
                Modifier.weight(1f).padding(start = 6.dp), color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (existing) Link(s.pick("Bỏ hạn mức", "Remove"), { work.submit { model.edit { removeGoal(goal) }; close() } }, color = Rose)
        }
        AmountLine(amount, currency) {
            // A limit is stored per currency, so an existing one keeps its own.
            if (!existing) CurrencyMenu(currency, currencyChoices(view.currencies)) { currency = it; amount = ""; replace = false }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            if (!goal.overall) {
                if (existing) Quiet(s.categoryLabel(category)) else CategoryGrid(category) { category = it }
            }
            if (usual != null) {
                Quiet((approx + moneyText(usual, currency)).let {
                    s.pick("Một tháng gần đây của bạn thường khoảng $it. Chọn mức muốn thử:", "A recent month usually comes to about $it. Pick a level to try:")
                })
                val levels = listOf(s.pick("Nhẹ nhàng", "Gentle"), s.pick("Vừa sức", "Steady"), s.pick("Thử thách", "Bold"))
                levels.zip(challenges(usual, currency)).forEach { (name, value) ->
                    val text = wholeAmount(value, currency)
                    Level(name, moneyText(value, currency), text == amount) { amount = text; replace = true }
                }
            } else Quiet(s.pick("Chưa đủ một tháng dữ liệu để gợi ý. Nhập con số bạn thấy hợp lý, đổi lúc nào cũng được.",
                "There is not a full month of data to suggest from yet. Enter what feels right, you can change it any time."))
        }
        if (work.error.isNotBlank()) Text(work.error, color = Rose, fontWeight = FontWeight.SemiBold)
        Keypad(currency) { key ->
            amount = typeAmount(if (replace && key != BACKSPACE) "" else amount, key, currency)
            replace = false
        }
        val ready = amount.any { it in '1'..'9' }
        BigAction(
            if (ready) s.pick("Lưu hạn mức", "Save limit") else s.pick("Nhập số tiền", "Enter an amount"),
            Modifier.padding(vertical = 10.dp), enabled = ready && !work.busy,
        ) {
            work.submit {
                model.edit { saveGoal(Goal(currency, category, parseMoney(amount.trimEnd(','), currency))) }
                close()
            }
        }
    }
}

/** "800" rather than "800,00": there is nothing to edit in empty decimals. */
private fun wholeAmount(amount: Long, currency: String): String = typedAmount(amount, currency).let { text ->
    if (',' in text) text.trimEnd('0').trimEnd(',') else text
}

@Composable
private fun Level(name: String, amount: String, selected: Boolean, click: () -> Unit) {
    val shape = Cut(9f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp)
            .background(if (selected) Jade.copy(alpha = .2f) else InkDeep.copy(alpha = .45f), shape)
            .border(if (selected) 1.6.dp else 1.dp, if (selected) JadeBright else OutlineInk, shape)
            .selectable(selected, role = Role.RadioButton, onClick = click)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(amount, color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GoalsScreen(view: Overview, rate: (String) -> Unit, edit: (Goal) -> Unit, back: () -> Unit) {
    val s = LocalStrings.current
    OldPage(s.pick("Mục tiêu tháng", "Monthly goals"), back) { PageList { goalsPage(view, s, rate, edit) } }
}
