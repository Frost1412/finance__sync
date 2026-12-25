package vn.qltc.sokysu.khoi

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.Currency
import kotlin.math.abs
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.allOrOwn
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.data.usualMonth
import vn.qltc.sokysu.data.watches
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfEmpty
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFixedText
import vn.qltc.sokysu.khoi.ef.EfFooter
import vn.qltc.sokysu.khoi.ef.EfGauge
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfKeypad
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.EfWatermark
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.khoi.ef.efStyle
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalCategories
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.firstMonthNote
import vn.qltc.sokysu.ui.formWork

/** What is left of the month on top, then one bar and one gauge for each category that has a limit, the fullest first. */
@Composable
fun GoalsScreen(
    view: Overview, savings: List<Saving>, today: LocalDate, rate: (String) -> Unit, edit: (Goal) -> Unit,
    editSaving: (Saving?) -> Unit, moveSaving: (Saving) -> Unit, back: () -> Unit,
) {
    val s = LocalStrings.current
    var help by rememberSaveable { mutableStateOf(false) }
    val explain = s.pick("Hạn mức tính thế nào", "How limits are counted")
    val budget = view.budget
    val unpriced = (listOfNotNull(budget) + view.otherBudgets + view.categoryBudgets).flatMap(BudgetStatus::unpriced).distinct()
    Box(Modifier.fillMaxSize()) {
        EfWatermark(EfIcons.Target, Modifier.align(Alignment.BottomEnd).offset(30.dp, 30.dp))
        Column(Modifier.fillMaxSize()) {
            EfHeader(s.pick("Mục tiêu tháng", "Monthly goals"), leading = { EfHeaderButton(EfIcons.ArrowLeft, s.back, back) }) {
                EfHeaderButton(EfIcons.Help, explain, { help = true })
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = EfSpace.gutter, end = EfSpace.gutter, bottom = 30.dp)) {
                item("overall") {
                    // With nothing below it but two short offers, the empty block takes the room that would stay blank under them.
                    val bare = view.otherBudgets.isEmpty() && view.categoryBudgets.isEmpty() && savings.isEmpty()
                    if (budget == null) NoLimit(if (bare) Modifier.fillParentMaxHeight(.42f) else Modifier) { edit(Goal(view.currency, amount = 0)) }
                    else WholeMonth(budget) { edit(budget.goal) }
                }
                if (unpriced.isNotEmpty()) item("rates") {
                    Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(EfSpace.bars)) {
                        unpriced.forEach {
                            EfBar(s.pick("Thiếu tỷ giá $it", "No rate for $it"), icon = EfIcons.Warning, amount = s.pick("Nhập", "Enter"), tail = EfIcons.ChevronRight, onClick = { rate(it) })
                        }
                        Quietly(s.pick("Có tỷ giá thì hạn mức tính được cả phần chi bằng loại tiền khác.", "With a rate, limits can count what you spend in other currencies too."))
                    }
                }
                if (view.otherBudgets.isNotEmpty()) {
                    item("others") { EfSection(s.pick("Loại tiền có hạn mức riêng", "Currencies with their own limit")) }
                    itemsIndexed(view.otherBudgets, { _, it -> "overall-" + it.goal.currency }) { _, it ->
                        LimitBar(it, s.pick("Cả tháng", "Whole month"), null) { edit(it.goal) }
                    }
                }
                item("by-category") {
                    val offered = LocalCategories.current.options(income = false)
                    EfSection(
                        s.byCategory, count = view.categoryBudgets.size.takeIf { it > 0 }?.toString(), action = s.pick("Thêm", "Add"), actionIcon = EfIcons.Plus,
                        onAction = { edit(Goal(view.currency, firstFree(view, offered), 0)) },
                    )
                }
                if (view.categoryBudgets.isEmpty()) item("none") {
                    Quietly(s.pick("Chọn một danh mục hay chi quá tay và đặt hạn mức riêng cho nó.", "Pick a category that tends to run over and give it its own limit."))
                }
                itemsIndexed(view.categoryBudgets, { _, it -> it.goal.currency + it.goal.category }) { i, it ->
                    LimitBar(it, s.categoryLabel(it.goal.category), efCategoryIcon(it.goal.category), selected = i == 0) { edit(it.goal) }
                }
                savingsSection(savings, today, s, editSaving, moveSaving)
            }
        }
    }
    if (help) EfSheet(explain, { help = false }) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOfNotNull(
                s.pick("Hạn mức tính theo phần mình chi, đã trừ hoàn tiền, và chỉ lưu trên máy này.", "Limits count your own share after refunds and are stored on this device only."),
                if (view.otherBudgets.isEmpty()) null else s.pick("Loại tiền có hạn mức riêng chỉ tính ở hạn mức đó.", "A currency with its own limit counts there only."),
                s.pick("Vạch đứng trên thước là hôm nay. Phần vàng chưa tới vạch nghĩa là bạn đang chi chậm hơn lịch.", "The mark on a gauge is today. While the yellow part stays behind it, you spend slower than the calendar."),
            ).forEach { Text(it, style = EfType.body) }
        }
    }
}

private fun firstFree(view: Overview, offered: List<String>): String =
    offered.first { it == OTHER || view.categoryBudgets.none { budget -> budget.goal.category == it && budget.goal.currency == view.currency } }

fun budgetNote(budget: BudgetStatus, s: AppStrings): String? {
    if (budget.foreign.isEmpty()) return null
    val parts = amountsText(budget.foreign)
    val missing = budget.unpriced.joinToString()
    return if (budget.approx) budget.text(budget.converted).let { s.pick("Gồm $it quy đổi từ $parts", "Includes $it converted from $parts") }
    else s.pick("Chưa tính $parts: thiếu tỷ giá $missing", "Not counting $parts: no rate for $missing yet")
}

private fun BudgetStatus.figures(s: AppStrings) = Figures(goal.currency, s, approx)

/** Yellow is money used, the mark is where the calendar stands: yellow behind the mark means there is room. */
@Composable
internal fun LimitGauge(budget: BudgetStatus, modifier: Modifier = Modifier) {
    val used = (budget.used * 100).toInt()
    val elapsed = (budget.elapsed * 100).toInt()
    EfGauge(
        budget.used, LocalStrings.current.pick("Đã dùng $used% hạn mức, đã qua $elapsed% tháng", "$used% of the limit used, $elapsed% of the month gone"), modifier, today = budget.elapsed,
    )
}

@Composable
private fun NoLimit(modifier: Modifier, set: () -> Unit) {
    val s = LocalStrings.current
    EfEmpty(
        s.pick("Chưa có hạn mức tháng", "No monthly limit yet"), modifier,
        hint = s.pick("Đặt một con số cho cả tháng. Sổ sẽ chia thành số tiền còn chi được mỗi ngày.", "Set one figure for the month. The ledger turns it into what you can still spend each day."),
        icon = EfIcons.Target, action = s.pick("Đặt hạn mức tháng", "Set a monthly limit"), actionIcon = EfIcons.Plus, onAction = set,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WholeMonth(budget: BudgetStatus, edit: () -> Unit) = Column {
    val s = LocalStrings.current
    val money = budget.figures(s)
    val pace = money.full(budget.allowance)
    val days = s.days(budget.daysLeft)
    SlabHero(
        198.dp, .8f, .56f, at = DpOffset(28.dp, 14.dp), slabAtStart = true,
        // Beyond the limit there is no pace left to keep, only days to get through.
        lines = if (budget.over) listOf(s.pick("Hết hạn mức", "Limit used up"), days, s.pick("nữa mới hết tháng", "left this month")) else listOf(
            s.pick("Giữ nhịp mỗi ngày", "To stay on pace, a day"), pace,
            if (budget.daysLeft == 1) s.pick("trong hôm nay", "for today") else s.pick("trong ${budget.daysLeft} ngày còn lại", "for the ${budget.daysLeft} days left"),
        ),
        spoken = if (budget.over) s.pick("Đã hết hạn mức, còn $days nữa mới hết tháng.", "The limit is used up with $days left this month.")
        else s.pick("Để giữ nhịp, chi khoảng $pace mỗi ngày từ hôm nay.", "To stay on pace, spend about $pace a day from today."),
    ) {
        EfNumber(
            money.full(abs(budget.remaining)), if (budget.over) s.pick("ĐÃ VƯỢT HẠN MỨC", "OVER THE LIMIT") else s.pick("CÒN LẠI THÁNG NÀY", "LEFT THIS MONTH"),
            size = 84.dp, tone = EfNumberTone.OnSlab, chip = if (budget.over) EfFill.dangerDeep else Color.Unspecified, onChip = if (budget.over) EfFill.white else Color.Unspecified,
        )
    }
    LimitGauge(budget)
    FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween) {
        Sum(s.pick("Đã chi", "Spent"), money.full(budget.spent), if (budget.tight) s.pick("hơi nhanh", "a bit fast") else "")
        Sum(s.pick("Hạn mức", "Limit"), Figures(budget.goal.currency, s).exact(budget.limit))
    }
    listOfNotNull(firstMonthNote(budget, s), budgetNote(budget, s)).forEach { Quietly(it, Modifier.padding(top = 4.dp)) }
    EfButton(s.pick("Đổi hạn mức tháng", "Change monthly limit"), edit, Modifier.fillMaxWidth().padding(top = 14.dp), EfIcons.Edit, EfTone.Secondary, EfSize.Large)
}

@Composable
private fun Sum(name: String, amount: String, note: String = "") = Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp)) {
    Quietly(name)
    Text(amount, style = EfType.uiStrong.tabular(), maxLines = 1)
    if (note.isNotEmpty()) Quietly("· $note")
}

/** A limit on one line with its gauge right below. What does not fit beside the name moves under the gauge. */
@Composable
private fun LimitBar(budget: BudgetStatus, title: String, icon: ImageVector?, selected: Boolean = false, edit: () -> Unit) {
    val s = LocalStrings.current
    val money = budget.figures(s)
    val left = money.beside(abs(budget.remaining))
    val figure = if (budget.over) s.pick("Vượt $left", "$left over") else s.pick("Còn $left", "$left left")
    val ratio = "${money.brief(budget.spent)} / ${Figures(budget.goal.currency, s).brief(budget.limit).removeSuffix("${NumberStyle.current.decimal}00")}"
    val fits = rememberBarRoom().forNote(title, ratio, figure)
    Column(Modifier.padding(bottom = 12.dp)) {
        EfBar(
            title, icon = icon, lead = if (icon == null) unitOf(budget.goal.currency) else null, note = ratio.takeIf { fits }, selected = selected, onClick = edit,
        ) { AlarmFigure(figure, selected, alarm = budget.over) }
        LimitGauge(budget)
        listOfNotNull(
            ratio.takeIf { !fits }, if (budget.tight) s.pick("Hơi nhanh so với lịch", "A bit fast for the calendar") else null, firstMonthNote(budget, s), budgetNote(budget, s),
        ).forEach { Quietly(it, Modifier.padding(top = 4.dp)) }
    }
}

/** Same keys as a new expense, larger while there is no category to pick. Three levels come from the user's own past months, one tap each. */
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
    var choosing by rememberSaveable { mutableStateOf(false) }
    val values = remember(state.activeEntries) { spendingValues(state.activeEntries, own = true) }
    // Judged on the same money the finished limit will watch.
    val counted = remember(values, state.goals, view.exchange, currency, category) {
        view.exchange.allOrOwn(values.filter { watches(Goal(currency, category, 0), state.goals, view.currency, it.currency) }, currency)
    }
    val usual = remember(counted, category) { usualMonth(counted, currency, category, today) }
    val money = Figures(currency, s, approx = counted.any { it.entry.currency != currency })
    val leave = { if (!work.busy) close() }
    val ready = amount.any { it in '1'..'9' }
    val screen = LocalConfiguration.current.screenHeightDp
    val low = screen < 780
    // Without the categories the number would stand over a large blank: it grows, and so do the levels and the keys below.
    val roomy = goal.overall || existing
    val keys = if (roomy) (44 + (screen - 640) / 10f).dp.coerceIn(42.dp, 72.dp) else if (screen < 640) 42.dp else if (low) 44.dp else 50.dp
    val host = LocalView.current
    Overlay(leave) {
        EfHeader(
            if (goal.overall) s.pick("Hạn mức tháng", "Monthly limit") else s.pick("Hạn mức danh mục", "Category limit"),
            leading = { EfHeaderButton(EfIcons.Close, s.close, leave) }, below = 0.dp,
        )
        UnderHero(if (low) 116.dp else 150.dp, Modifier.weight(1f), hero = {
            BoxWithConstraints(Modifier.padding(horizontal = EfSpace.gutter), propagateMinConstraints = true) {
                val above = if (maxHeight < 150.dp) 12.dp else if (roomy && maxHeight > 210.dp) 36.dp else 20.dp
                // As large as fits between the header and the line at the foot.
                val digits = ((maxHeight - above - 63.dp) / .8f).coerceIn(48.dp, if (roomy) 116.dp else 92.dp)
                val picture = minOf(128.dp, maxHeight - 12.dp)
                SlabHero(
                    0.dp, .76f, .54f, at = DpOffset(24.dp, above), startWidth = .62f,
                    end = { Icon(if (goal.overall) EfIcons.Target else efCategoryIcon(category), null, Modifier.padding(end = 4.dp).size(picture), EfFill.ink) },
                    foot = {
                        // A limit is stored per currency, so an existing one keeps its own.
                        if (existing) FootButton(s.pick("Bỏ hạn mức", "Remove")) { work.submit { model.edit { removeGoal(goal) }; close() } }
                        else FootButton(s.pick("Loại tiền", "Currency"), currency, s.pick("Đổi loại tiền, đang là $currency", "Change currency, now $currency")) { choosing = true }
                    },
                ) {
                    EfNumber(
                        typedText(amount, currency), s.pick("MỖI THÁNG", "A MONTH").let { if (goal.overall || !existing) it else "${s.categoryLabel(category).uppercase()} · $it" },
                        size = digits, ink = if (amount.isEmpty()) Ef.colors.textMuted else Color.Unspecified,
                    )
                }
            }
        }) {
            Column(Modifier.padding(horizontal = EfSpace.gutter)) {
                if (!goal.overall && !existing) Box(Modifier.padding(top = 10.dp)) { CategoryGrid(category) { category = it } }
                EfSection(s.pick("Mức gợi ý", "Suggestions"), action = usual?.let(money::full)?.let { s.pick("Thường chi $it", "Usually $it") }, above = if (low) 10.dp else 14.dp)
                if (usual == null) Box(
                    Modifier.fillMaxWidth().heightIn(min = 82.dp).efHatch(Ef.colors.hatch).efRim(Ef.colors.barRim).padding(horizontal = 16.dp, vertical = 8.dp), Alignment.CenterStart,
                ) {
                    Quietly(s.pick("Chưa đủ một tháng dữ liệu để gợi ý. Nhập con số bạn thấy hợp lý, đổi lúc nào cũng được.",
                        "There is not a full month of data to suggest from yet. Enter what feels right, you can change it any time."))
                } else Row(Modifier.fillMaxWidth().padding(bottom = 4.dp).selectableGroup(), Arrangement.spacedBy(8.dp)) {
                    listOf(s.pick("Nhẹ nhàng", "Gentle") to 5, s.pick("Vừa sức", "Steady") to 10, s.pick("Thử thách", "Bold") to 20).forEach { (name, percent) ->
                        val value = lessThanUsual(usual, percent)
                        val text = wholeAmount(value, currency)
                        Level(name, Figures(currency, s).exact(value), s.pick("Bớt $percent%", "$percent% less"), text == amount, low, roomy, Modifier.weight(1f)) { amount = text; replace = true }
                    }
                }
            }
        }
        if (work.error.isNotBlank()) EfAlert(work.error, EfMood.Danger, Modifier.padding(horizontal = EfSpace.gutter).padding(top = 8.dp))
        Box(Modifier.padding(horizontal = EfSpace.gutter, vertical = if (low) 8.dp else 12.dp)) {
            EfKeypad({ pressed ->
                host.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                amount = typeAmount(if (replace && pressed != BACKSPACE) "" else amount, if (pressed == ".") "," else pressed, currency)
                replace = false
            }, extra = if (fractionDigits(currency) == 0) "000" else NumberStyle.current.decimal.toString(), keyHeight = keys)
        }
        EfFooter {
            EfButton(if (ready) s.pick("Lưu hạn mức", "Save limit") else s.pick("Nhập số tiền", "Enter an amount"), {
                work.submit {
                    model.edit { saveGoal(Goal(currency, category, parseMoney(amount.trimEnd(','), currency))) }
                    close()
                }
            }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, enabled = ready, busy = work.busy)
        }
    }
    if (choosing) CurrencySheet(currency, currencyChoices(view.currencies), { choosing = false }) {
        if (it != currency) { currency = it; amount = ""; replace = false }
        choosing = false
    }
}

/**
 * [percent] less than [usual], as round as it can be while it still is that much less. `challenges` rounds further down, which can
 * make two levels the same figure and none of them the percentage written under it.
 */
internal fun lessThanUsual(usual: Long, percent: Int): Long {
    val target = usual * (100 - percent) / 100
    return generateSequence(1L) { it * 10 }.takeWhile { it <= target }.flatMap { sequenceOf(it, it * 2, it * 5) }
        .map { step -> (target + step / 2) / step * step }.lastOrNull { abs(it - target) * 200 < usual } ?: target
}

/** Below the amount: the currency it is in, or the way to drop the limit. */
@Composable
internal fun FootButton(text: String, value: String? = null, spoken: String = text, onClick: () -> Unit) = Row(
    Modifier.heightIn(min = EfSpace.touch).clickable(null, null, role = Role.Button, onClick = onClick).semantics { contentDescription = spoken },
    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
) {
    val colors = Ef.colors
    if (value == null) Icon(EfIcons.Trash, null, Modifier.size(18.dp), colors.dangerText)
    Text(text, color = if (value == null) colors.dangerText else colors.text, style = EfType.ui, maxLines = 1)
    if (value != null) {
        Text(value, style = EfType.subtitle, maxLines = 1)
        Icon(EfIcons.CaretDown, null, Modifier.size(12.dp), colors.text)
    }
}

/** "800" rather than "800,00": there is nothing to edit in empty decimals. */
internal fun wholeAmount(amount: Long, currency: String): String = typedAmount(amount, currency).let { text ->
    if (',' in text) text.trimEnd('0').trimEnd(',') else text
}

/** A paper card: name, amount, and how much less than usual it is. */
@Composable
private fun Level(name: String, amount: String, less: String, selected: Boolean, low: Boolean, roomy: Boolean, modifier: Modifier, click: () -> Unit) {
    val frame = if (Ef.colors.dark) EfFill.accent else EfFill.ink
    Column(
        modifier.selectable(selected, null, null, role = Role.RadioButton, onClick = click)
            .drawBehind {
                val out = 3.dp.toPx()
                if (selected) drawRect(frame, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), style = Stroke(2.dp.toPx()))
            }
            .background(EfFill.paper).efRim(Ef.colors.controlRim),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(name, Modifier.padding(top = if (low) 2.dp else 4.dp), color = EfFill.ink, style = CARD, maxLines = 1)
        EfFixedText(amount, EfFill.ink, if (roomy) 32.dp else 26.dp, (if (low) 28.dp else 34.dp) + (if (roomy) 14.dp else 0.dp), Modifier.fillMaxWidth().padding(horizontal = 4.dp))
        Text(
            less, Modifier.fillMaxWidth().background(if (selected) EfFill.accent else EfFill.slate).padding(vertical = if (low) 0.dp else 1.dp), color = if (selected) EfFill.ink else EfFill.onGroove,
            style = CARD, textAlign = TextAlign.Center, maxLines = 1,
        )
    }
}

private val CARD = efStyle(12, 20, FontWeight.Medium)
