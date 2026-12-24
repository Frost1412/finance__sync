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
import java.time.LocalDate

fun LazyListScope.goalsPage(view: Overview, edit: (Goal) -> Unit) {
    pageTitle("Mục tiêu tháng", "HẠN MỨC CHI TIÊU")
    item("overall") {
        val budget = view.budget
        LedgerPanel(accent = Jade) {
            Headline("Cả tháng", size = 22)
            if (budget == null) {
                Quiet("Đặt một con số cho cả tháng. Sổ sẽ chia thành số tiền còn chi được mỗi ngày.")
                BigAction("Đặt hạn mức tháng") { edit(Goal(view.currency, amount = 0)) }
            } else {
                BudgetSummary(budget)
                Quiet("Để giữ nhịp, chi khoảng ${moneyText(budget.allowance, view.currency)} mỗi ngày từ hôm nay.")
                Action("Đổi hạn mức", primary = false) { edit(budget.goal) }
            }
        }
    }
    item("by-category") { Column { Section("Theo danh mục", "Thêm") { edit(Goal(view.currency, firstFree(view), 0)) } } }
    if (view.categoryBudgets.isEmpty()) item("none") { Quiet("Chọn một danh mục hay chi quá tay và đặt hạn mức riêng cho nó.") }
    items(view.categoryBudgets, key = { it.goal.currency + it.goal.category }) { budget ->
        LedgerPanel(Modifier.tactileClickable(role = Role.Button, pressedScale = .98f) { edit(budget.goal) }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Sigil(categoryIcon(budget.goal.category), Antique, Modifier.size(20.dp))
                Text(budget.goal.category, Modifier.weight(1f), color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Sigil("arrow", Muted, Modifier.size(14.dp))
            }
            BudgetSummary(budget)
        }
    }
    item("note") { Quiet("Hạn mức tính theo phần mình chi, đã trừ hoàn tiền, và chỉ lưu trên máy này.") }
}

private fun firstFree(view: Overview): String =
    categories.first { it == OTHER || view.categoryBudgets.none { budget -> budget.goal.category == it && budget.goal.currency == view.currency } }

@Composable
private fun BudgetSummary(budget: BudgetStatus) {
    val unit = budget.goal.currency
    BudgetBar(budget)
    Row(Modifier.fillMaxWidth()) {
        Text("${moneyText(budget.spent, unit)} / ${moneyText(budget.goal.amount, unit)}", Modifier.weight(1f), color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(when {
            budget.over -> "Vượt ${moneyText(-budget.remaining, unit)}"
            budget.tight -> "Hơi nhanh · còn ${moneyText(budget.remaining, unit)}"
            else -> "Còn ${moneyText(budget.remaining, unit)}"
        }, color = if (budget.over) Rose else Muted, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Offers three levels taken from the user's own past months before asking for a number. */
@Composable
fun GoalForm(model: LedgerModel, state: Snapshot, goal: Goal, currencies: List<String>, today: LocalDate, close: () -> Unit) {
    val work = formWork()
    val existing = goal.amount > 0
    var currency by rememberSaveable { mutableStateOf(goal.currency) }
    var category by rememberSaveable { mutableStateOf(goal.category) }
    var amount by rememberSaveable { mutableStateOf(if (existing) typedAmount(goal.amount, goal.currency) else "") }
    val values = remember(state.activeEntries) { spendingValues(state.activeEntries, own = true) }
    val usual = remember(values, currency, category) { usualMonth(values, currency, category, today) }
    Form(if (goal.overall) "Hạn mức tháng" else "Hạn mức danh mục", work, close) {
        if (!goal.overall && !existing) Choice("Danh mục", category, categories.map { it to it }) { category = it }
        if (!existing && currencies.size > 1) Choice("Tiền tệ", currency, currencies.map { it to it }) { currency = it }
        if (usual != null) {
            Quiet("Một tháng gần đây của bạn thường khoảng ${moneyText(usual, currency)}. Chọn mức muốn thử:")
            challenges(usual, currency).forEach { (name, value) ->
                val text = typedAmount(value, currency)
                Level(name, moneyText(value, currency), text == amount) { amount = text }
            }
        } else Quiet("Chưa đủ một tháng dữ liệu để gợi ý. Nhập con số bạn thấy hợp lý, đổi lúc nào cũng được.")
        Field("Số tiền mỗi tháng ($currency)", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        BigAction("Lưu hạn mức", enabled = !work.busy) {
            work.submit {
                model.edit { saveGoal(Goal(currency, category, parseMoney(amount, currency))) }
                close()
            }
        }
        if (existing) Link("Bỏ hạn mức này", { work.submit { model.edit { removeGoal(goal) }; close() } }, color = Rose)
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
