package vn.qltc.sokysu.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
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
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.allOrOwn
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.lessThanUsual
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.moveSaving
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.usualMonth
import vn.qltc.sokysu.data.watches

/** What is left of the month on top, then one line and one gauge for each category that has a limit, the fullest first. */
@Composable
fun GoalsScreen(
    view: Overview, savings: List<Saving>, today: LocalDate, rate: (String) -> Unit, edit: (Goal) -> Unit,
    editSaving: (Saving?) -> Unit, moveSaving: (Saving) -> Unit, back: () -> Unit,
) {
    val s = LocalStrings.current
    var help by rememberSaveable { mutableStateOf(false) }
    val explain = s.pick("Hạn mức tính thế nào", "How limits are counted")
    val budget = view.budget
    val offered = LocalCategories.current.options(income = false)
    val unpriced = (listOfNotNull(budget) + view.otherBudgets + view.categoryBudgets).flatMap(BudgetStatus::unpriced).distinct()
    Column(Modifier.fillMaxSize()) {
        PageHead(s.pick("Mục tiêu tháng", "Monthly goals"), back) { IconAction("help", explain) { help = true } }
        PageList(space = 10.dp) {
            item("overall") {
                if (budget != null) WholeMonth(budget) { edit(budget.goal) }
                else LedgerPanel(accent = Jade) {
                    Headline(s.pick("Chưa có hạn mức tháng", "No monthly limit yet"), size = 22)
                    Quiet(s.pick("Đặt một con số cho cả tháng. Sổ sẽ chia thành số tiền còn chi được mỗi ngày.",
                        "Set one figure for the month. The ledger turns it into what you can still spend each day."))
                    BigAction(s.pick("Đặt hạn mức tháng", "Set a monthly limit")) { edit(Goal(view.currency, amount = 0)) }
                }
            }
            items(unpriced, key = { "rate-$it" }) {
                Bar(s.pick("Nhập tỷ giá $it", "Enter the $it rate"), icon = "alert", tint = Rose, tail = "arrow",
                    note = s.pick("Để hạn mức tính được cả phần chi bằng loại tiền này", "So limits can count what you spend in it too")) { rate(it) }
            }
            if (view.otherBudgets.isNotEmpty()) item("others") { Box(Modifier.padding(top = 8.dp)) { Section(s.pick("Loại tiền có hạn mức riêng", "Currencies with their own limit")) } }
            items(view.otherBudgets, key = { "overall-" + it.goal.currency }) { LimitPanel(it, s.pick("Cả tháng", "Whole month") + " · " + it.goal.currency, "calendar") { edit(it.goal) } }
            item("by-category") {
                Box(Modifier.padding(top = 8.dp)) { Section(s.byCategory, s.pick("Thêm", "Add")) { edit(Goal(view.currency, firstFree(view, offered), 0)) } }
            }
            if (view.categoryBudgets.isEmpty()) item("none") {
                Quiet(s.pick("Chọn một danh mục hay chi quá tay và đặt hạn mức riêng cho nó.", "Pick a category that tends to run over and give it its own limit."))
            }
            items(view.categoryBudgets, key = { it.goal.currency + it.goal.category }) { LimitPanel(it, s.categoryLabel(it.goal.category), categoryIcon(it.goal.category)) { edit(it.goal) } }
            savingsSection(savings, today, s, editSaving, moveSaving)
        }
    }
    if (help) Explained(explain, listOfNotNull(
        null to s.pick("Hạn mức tính theo phần mình chi, đã trừ hoàn tiền, và chỉ lưu trên máy này.", "Limits count your own share after refunds and are stored on this device only."),
        if (view.otherBudgets.isEmpty()) null else null to s.pick("Loại tiền có hạn mức riêng chỉ tính ở hạn mức đó.", "A currency with its own limit counts there only."),
        null to s.pick("Vạch đứng trên thước là hôm nay. Phần màu chưa tới vạch nghĩa là bạn đang chi chậm hơn lịch.",
            "The mark on a gauge is today. While the coloured part stays behind it, you spend slower than the calendar."),
    )) { help = false }
}

/** What is left, and what that means for each day that remains. */
@Composable
private fun WholeMonth(budget: BudgetStatus, edit: () -> Unit) = LedgerPanel(accent = if (budget.over) Rose else Jade) {
    val s = LocalStrings.current
    Caption(if (budget.over) s.pick("ĐÃ VƯỢT HẠN MỨC", "OVER THE LIMIT") else s.pick("CÒN LẠI THÁNG NÀY", "LEFT THIS MONTH"), if (budget.over) Rose else JadeBright)
    Figure(budget.text(abs(budget.remaining)), size = 42)
    BudgetBar(budget)
    Text(
        s.pick("Đã chi ", "Spent ") + "${budget.text(budget.spent)} / ${moneyText(budget.limit, budget.goal.currency)}" + if (budget.tight) s.pick(" · hơi nhanh", " · a bit fast") else "",
        color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold,
    )
    Rule()
    // Beyond the limit there is no pace left to keep, only days to get through.
    if (budget.over) DataRow(s.pick("Hết hạn mức", "Limit used up"), null, s.pick("còn ${s.days(budget.daysLeft)}", "${s.days(budget.daysLeft)} left"))
    else DataRow(
        s.pick("Giữ nhịp mỗi ngày", "To stay on pace, a day"),
        if (budget.daysLeft == 1) s.pick("Trong hôm nay", "For today") else s.pick("Trong ${budget.daysLeft} ngày còn lại", "For the ${budget.daysLeft} days left"), budget.text(budget.allowance),
    )
    listOfNotNull(firstMonthNote(budget, s), budgetNote(budget, s)).forEach { Quiet(it) }
    Action(s.pick("Đổi hạn mức tháng", "Change monthly limit"), Modifier.fillMaxWidth(), primary = false, onClick = edit)
}

/** One limit with its gauge; the whole panel opens it. */
@Composable
private fun LimitPanel(budget: BudgetStatus, title: String, icon: String, edit: () -> Unit) =
    LedgerPanel(Modifier.tactileClickable(role = Role.Button, pressedScale = .98f, onClick = edit), accent = if (budget.over) Rose else Antique) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Sigil(icon, Antique, Modifier.size(20.dp))
            Text(title, Modifier.weight(1f), color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Sigil("arrow", Muted, Modifier.size(14.dp))
        }
        BudgetSummary(budget)
    }

private fun firstFree(view: Overview, offered: List<String>): String =
    offered.first { it == OTHER || view.categoryBudgets.none { budget -> budget.goal.category == it && budget.goal.currency == view.currency } }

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
        Row(Modifier.fillMaxWidth().height(HEAD_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
            IconAction("close", s.close) { if (!work.busy) close() }
            FitTitle(if (goal.overall) s.pick("Hạn mức tháng", "Monthly limit") else s.pick("Hạn mức danh mục", "Category limit"), Modifier.weight(1f).padding(horizontal = 6.dp), 23)
            if (existing) Link(s.pick("Bỏ hạn mức", "Remove"), { work.submit { model.edit { removeGoal(goal) }; close() } }, color = Rose)
        }
        HeaderRule()
        Spacer(Modifier.height(8.dp))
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
                listOf(s.pick("Nhẹ nhàng", "Gentle") to 5, s.pick("Vừa sức", "Steady") to 10, s.pick("Thử thách", "Bold") to 20).forEach { (name, percent) ->
                    val value = lessThanUsual(usual, percent)
                    val text = wholeAmount(value, currency)
                    Level(name, s.pick("Bớt $percent%", "$percent% less"), moneyText(value, currency), text == amount) { amount = text; replace = true }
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
internal fun wholeAmount(amount: Long, currency: String): String = typedAmount(amount, currency).let { text ->
    if (',' in text) text.trimEnd('0').trimEnd(',') else text
}

@Composable
private fun Level(name: String, less: String, amount: String, selected: Boolean, click: () -> Unit) {
    val shape = Cut(9f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp)
            .background(if (selected) Jade.copy(alpha = .2f) else InkDeep.copy(alpha = .45f), shape)
            .border(if (selected) 1.6.dp else 1.dp, if (selected) JadeBright else OutlineInk, shape)
            .selectable(selected, role = Role.RadioButton, onClick = click)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Quiet(less)
        }
        Text(amount, color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
