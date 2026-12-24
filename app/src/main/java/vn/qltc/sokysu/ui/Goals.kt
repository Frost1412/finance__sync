package vn.qltc.sokysu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.abs
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.challenges
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.usualMonth

fun LazyListScope.goalsPage(view: Overview, s: AppStrings, edit: (Goal) -> Unit) {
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
                Quiet(moneyText(budget.allowance, view.currency).let { s.pick("Để giữ nhịp, chi khoảng $it mỗi ngày từ hôm nay.", "To stay on pace, spend about $it a day from today.") })
                Action(s.pick("Đổi hạn mức", "Change limit"), primary = false) { edit(budget.goal) }
            }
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
            "Limits count your own share after refunds and are stored on this device only."))
    }
}

private fun firstFree(view: Overview): String =
    categories.first { it == OTHER || view.categoryBudgets.none { budget -> budget.goal.category == it && budget.goal.currency == view.currency } }

@Composable
private fun BudgetSummary(budget: BudgetStatus) {
    val s = LocalStrings.current
    val unit = budget.goal.currency
    val left = moneyText(abs(budget.remaining), unit)
    BudgetBar(budget)
    Row(Modifier.fillMaxWidth()) {
        Text("${moneyText(budget.spent, unit)} / ${moneyText(budget.goal.amount, unit)}", Modifier.weight(1f), color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(when {
            budget.over -> s.pick("Vượt $left", "$left over")
            budget.tight -> s.pick("Hơi nhanh · còn $left", "A bit fast · $left left")
            else -> s.pick("Còn $left", "$left left")
        }, color = if (budget.over) Rose else Muted, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Offers three levels taken from the user's own past months before asking for a number. */
@Composable
fun GoalForm(model: LedgerModel, state: Snapshot, goal: Goal, currencies: List<String>, today: LocalDate, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    val existing = goal.amount > 0
    var currency by rememberSaveable { mutableStateOf(goal.currency) }
    var category by rememberSaveable { mutableStateOf(goal.category) }
    var amount by rememberSaveable { mutableStateOf(if (existing) typedAmount(goal.amount, goal.currency) else "") }
    val values = remember(state.activeEntries) { spendingValues(state.activeEntries, own = true) }
    val usual = remember(values, currency, category) { usualMonth(values, currency, category, today) }
    Form(if (goal.overall) s.pick("Hạn mức tháng", "Monthly limit") else s.pick("Hạn mức danh mục", "Category limit"), work, close) {
        if (!goal.overall && !existing) Choice(s.categoryField, category, categories.map { it to s.categoryLabel(it) }) { category = it }
        if (!existing && currencies.size > 1) Choice(s.currencyField, currency, currencies.map { it to it }) { currency = it }
        if (usual != null) {
            Quiet(moneyText(usual, currency).let {
                s.pick("Một tháng gần đây của bạn thường khoảng $it. Chọn mức muốn thử:", "A recent month usually comes to about $it. Pick a level to try:")
            })
            val levels = listOf(s.pick("Nhẹ nhàng", "Gentle"), s.pick("Vừa sức", "Steady"), s.pick("Thử thách", "Bold"))
            levels.zip(challenges(usual, currency)).forEach { (name, value) ->
                val text = typedAmount(value, currency)
                Level(name, moneyText(value, currency), text == amount) { amount = text }
            }
        } else Quiet(s.pick("Chưa đủ một tháng dữ liệu để gợi ý. Nhập con số bạn thấy hợp lý, đổi lúc nào cũng được.",
            "There is not a full month of data to suggest from yet. Enter what feels right, you can change it any time."))
        Field(s.pick("Số tiền mỗi tháng ($currency)", "Amount per month ($currency)"), amount, { amount = it }, keyboard = KeyboardType.Decimal)
        BigAction(s.pick("Lưu hạn mức", "Save limit"), enabled = !work.busy) {
            work.submit {
                model.edit { saveGoal(Goal(currency, category, parseMoney(amount, currency))) }
                close()
            }
        }
        if (existing) Link(s.pick("Bỏ hạn mức này", "Remove this limit"), { work.submit { model.edit { removeGoal(goal) }; close() } }, color = Rose)
    }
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
