package vn.qltc.sokysu.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.Currency
import kotlin.math.abs
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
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
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.data.usualMonth
import vn.qltc.sokysu.data.watches
import vn.qltc.sokysu.ui.ef.Ef
import vn.qltc.sokysu.ui.ef.EfAlert
import vn.qltc.sokysu.ui.ef.EfBar
import vn.qltc.sokysu.ui.ef.EfButton
import vn.qltc.sokysu.ui.ef.EfChoiceSheet
import vn.qltc.sokysu.ui.ef.EfEmpty
import vn.qltc.sokysu.ui.ef.EfFill
import vn.qltc.sokysu.ui.ef.EfFixedText
import vn.qltc.sokysu.ui.ef.EfFooter
import vn.qltc.sokysu.ui.ef.EfGauge
import vn.qltc.sokysu.ui.ef.EfHeader
import vn.qltc.sokysu.ui.ef.EfHeaderButton
import vn.qltc.sokysu.ui.ef.EfIcons
import vn.qltc.sokysu.ui.ef.EfKeypad
import vn.qltc.sokysu.ui.ef.EfMood
import vn.qltc.sokysu.ui.ef.EfNumber
import vn.qltc.sokysu.ui.ef.EfNumberTone
import vn.qltc.sokysu.ui.ef.EfOption
import vn.qltc.sokysu.ui.ef.EfScreen
import vn.qltc.sokysu.ui.ef.EfSection
import vn.qltc.sokysu.ui.ef.EfSheet
import vn.qltc.sokysu.ui.ef.EfSize
import vn.qltc.sokysu.ui.ef.EfSpace
import vn.qltc.sokysu.ui.ef.EfTone
import vn.qltc.sokysu.ui.ef.EfType
import vn.qltc.sokysu.ui.ef.EfWatermark
import vn.qltc.sokysu.ui.ef.efCategoryIcon
import vn.qltc.sokysu.ui.ef.efHatch
import vn.qltc.sokysu.ui.ef.efRim
import vn.qltc.sokysu.ui.ef.efStyle
import vn.qltc.sokysu.ui.ef.tabular

/** What is left of the month on top, then one bar and one gauge for each category that has a limit, the fullest first. */
@Composable
fun GoalsScreen(view: Overview, rate: (String) -> Unit, edit: (Goal) -> Unit, back: () -> Unit) {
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
                item("overall") { if (budget == null) NoLimit { edit(Goal(view.currency, amount = 0)) } else WholeMonth(budget) { edit(budget.goal) } }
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
                        LimitBar(it, s.pick("Cả tháng", "Whole month") + " · " + it.goal.currency, null) { edit(it.goal) }
                    }
                }
                item("by-category") {
                    EfSection(
                        s.byCategory, count = view.categoryBudgets.size.takeIf { it > 0 }?.toString(), action = s.pick("Thêm", "Add"), actionIcon = EfIcons.Plus,
                        onAction = { edit(Goal(view.currency, firstFree(view), 0)) },
                    )
                }
                if (view.categoryBudgets.isEmpty()) item("none") {
                    Quietly(s.pick("Chọn một danh mục hay chi quá tay và đặt hạn mức riêng cho nó.", "Pick a category that tends to run over and give it its own limit."))
                }
                itemsIndexed(view.categoryBudgets, { _, it -> it.goal.currency + it.goal.category }) { i, it ->
                    LimitBar(it, s.categoryLabel(it.goal.category), efCategoryIcon(it.goal.category), selected = i == 0) { edit(it.goal) }
                }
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

private fun BudgetStatus.figures() = Figures(goal.currency, approx)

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
private fun NoLimit(set: () -> Unit) {
    val s = LocalStrings.current
    EfEmpty(
        s.pick("Chưa có hạn mức tháng", "No monthly limit yet"),
        hint = s.pick("Đặt một con số cho cả tháng. Sổ sẽ chia thành số tiền còn chi được mỗi ngày.", "Set one figure for the month. The ledger turns it into what you can still spend each day."),
        icon = EfIcons.Target, action = s.pick("Đặt hạn mức tháng", "Set a monthly limit"), actionIcon = EfIcons.Plus, onAction = set,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WholeMonth(budget: BudgetStatus, edit: () -> Unit) = Column {
    val s = LocalStrings.current
    val money = budget.figures()
    val pace = money.full(budget.allowance)
    SlabHero(
        198.dp, .8f, .56f, at = DpOffset(28.dp, 14.dp), slabAtStart = true,
        lines = listOf(
            s.pick("Giữ nhịp mỗi ngày", "To stay on pace, a day"), pace,
            if (budget.daysLeft == 1) s.pick("trong hôm nay", "for today") else s.pick("trong ${budget.daysLeft} ngày còn lại", "for the ${budget.daysLeft} days left"),
        ),
        spoken = s.pick("Để giữ nhịp, chi khoảng $pace mỗi ngày từ hôm nay.", "To stay on pace, spend about $pace a day from today."),
    ) {
        EfNumber(
            money.full(abs(budget.remaining)), if (budget.over) s.pick("ĐÃ VƯỢT HẠN MỨC", "OVER THE LIMIT") else s.pick("CÒN LẠI THÁNG NÀY", "LEFT THIS MONTH"),
            size = 84.dp, tone = EfNumberTone.OnSlab, chip = if (budget.over) EfFill.dangerDeep else Color.Unspecified, onChip = if (budget.over) EfFill.white else Color.Unspecified,
        )
    }
    LimitGauge(budget)
    FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween) {
        Sum(s.pick("Đã chi", "Spent"), money.full(budget.spent), if (budget.tight) s.pick("hơi nhanh", "a bit fast") else "")
        Sum(s.pick("Hạn mức", "Limit"), Figures(budget.goal.currency).exact(budget.limit))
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
    val money = budget.figures()
    val left = money.full(abs(budget.remaining))
    val figure = if (budget.over) s.pick("Vượt $left", "$left over") else s.pick("Còn $left", "$left left")
    val ratio = "${money.brief(budget.spent)} / ${Figures(budget.goal.currency).brief(budget.limit).removeSuffix(",00")}"
    val fits = rememberNoteFit()(title, ratio, figure)
    Column(Modifier.padding(bottom = 12.dp)) {
        EfBar(
            title, icon = icon, lead = moneyText(0, budget.goal.currency).substringAfterLast(' ').takeIf { icon == null }, note = ratio.takeIf { fits }, selected = selected, onClick = edit,
        ) { AlarmFigure(figure, selected, alarm = budget.over) }
        LimitGauge(budget)
        listOfNotNull(
            ratio.takeIf { !fits }, if (budget.tight) s.pick("Hơi nhanh so với lịch", "A bit fast for the calendar") else null, firstMonthNote(budget, s), budgetNote(budget, s),
        ).forEach { Quietly(it, Modifier.padding(top = 4.dp)) }
    }
}

/** Same keypad as a new expense. Three levels come from the user's own past months, one tap each. */
@Composable
fun GoalForm(model: LedgerModel, state: Snapshot, view: Overview, goal: Goal, today: LocalDate, close: () -> Unit) {
    val s = LocalStrings.current
    val haptics = LocalView.current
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
    val money = Figures(currency, approx = counted.any { it.entry.currency != currency })
    val leave = { if (!work.busy) close() }
    val ready = amount.any { it in '1'..'9' }
    val low = LocalConfiguration.current.screenHeightDp < 780
    BackHandler(onBack = leave)
    EfScreen(
        // Swallows touches so that nothing underneath reacts.
        Modifier.pointerInput(Unit) {},
        bottomBar = {
            EfFooter {
                EfButton(
                    if (ready) s.pick("Lưu hạn mức", "Save limit") else s.pick("Nhập số tiền", "Enter an amount"), {
                        work.submit {
                            model.edit { saveGoal(Goal(currency, category, parseMoney(amount.trimEnd(','), currency))) }
                            close()
                        }
                    }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, enabled = ready, busy = work.busy,
                )
            }
        },
    ) {
        Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 680.dp).fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
            EfHeader(
                if (goal.overall) s.pick("Hạn mức tháng", "Monthly limit") else s.pick("Hạn mức danh mục", "Category limit"),
                leading = { EfHeaderButton(EfIcons.Close, s.close, leave) }, below = 0.dp,
            )
            AmountPage(
                if (low) 116.dp else 150.dp, Modifier.weight(1f),
                amount = {
                    BoxWithConstraints(Modifier.padding(horizontal = EfSpace.gutter)) {
                        val flat = maxHeight < 150.dp
                        SlabHero(
                            0.dp, .76f, .54f, at = DpOffset(24.dp, if (flat) 12.dp else 20.dp), startWidth = .62f,
                            end = {
                                Icon(if (goal.overall) EfIcons.Target else efCategoryIcon(category), null, Modifier.padding(end = 4.dp).size(minOf(128.dp, maxHeight - 12.dp)), EfFill.ink)
                            },
                            foot = {
                                // A limit is stored per currency, so an existing one keeps its own.
                                if (existing) FootButton(s.pick("Bỏ hạn mức", "Remove"), onClick = { work.submit { model.edit { removeGoal(goal) }; close() } })
                                else FootButton(s.pick("Loại tiền", "Currency"), currency, s.pick("Đổi loại tiền, đang là $currency", "Change currency, now $currency")) { choosing = true }
                            },
                        ) {
                            EfNumber(
                                typedText(amount, currency),
                                s.pick("MỖI THÁNG", "A MONTH").let { if (goal.overall || !existing) it else "${s.categoryLabel(category).uppercase()} · $it" },
                                size = if (flat) 60.dp else 92.dp, ink = if (amount.isEmpty()) Ef.colors.textMuted else Color.Unspecified,
                            )
                        }
                    }
                },
                keys = {
                    Column(Modifier.padding(horizontal = EfSpace.gutter, vertical = if (low) 8.dp else 12.dp), Arrangement.spacedBy(8.dp)) {
                        if (work.error.isNotBlank()) EfAlert(work.error, EfMood.Danger)
                        EfKeypad({ key ->
                            haptics.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            amount = typeAmount(if (replace && key != BACKSPACE) "" else amount, key, currency)
                            replace = false
                        }, extra = if (fractionDigits(currency) == 0) "000" else ",")
                    }
                },
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = EfSpace.gutter)) {
                    if (!goal.overall && !existing) CategoryTiles(category, if (low) 52.dp else 60.dp, Modifier.padding(top = 10.dp)) { category = it }
                    EfSection(
                        s.pick("Mức gợi ý", "Suggested levels"), action = usual?.let(money::full)?.let { s.pick("Thường chi $it", "Usually $it") }, above = if (low) 10.dp else 14.dp,
                    )
                    if (usual == null) Box(
                        Modifier.fillMaxWidth().heightIn(min = 82.dp).efHatch(Ef.colors.hatch).efRim(Ef.colors.barRim).padding(horizontal = 16.dp, vertical = 8.dp), Alignment.CenterStart,
                    ) {
                        Quietly(s.pick("Chưa đủ một tháng dữ liệu để gợi ý. Nhập con số bạn thấy hợp lý, đổi lúc nào cũng được.",
                            "There is not a full month of data to suggest from yet. Enter what feels right, you can change it any time."))
                    } else Row(Modifier.fillMaxWidth().padding(bottom = 4.dp).selectableGroup(), Arrangement.spacedBy(8.dp)) {
                        val names = listOf(s.pick("Nhẹ nhàng", "Gentle") to 5, s.pick("Vừa sức", "Steady") to 10, s.pick("Thử thách", "Bold") to 20)
                        names.zip(challenges(usual, currency)).forEach { (level, value) ->
                            val text = wholeAmount(value, currency)
                            Level(level.first, Figures(currency).exact(value), s.pick("Bớt ${level.second}%", "${level.second}% less"), text == amount, low, Modifier.weight(1f)) { amount = text; replace = true }
                        }
                    }
                }
            }
        }
    }
    if (choosing) EfChoiceSheet(
        s.pick("Loại tiền", "Currency"),
        currencyChoices(view.currencies).map { code -> EfOption(code, Currency.getInstance(code).getDisplayName(s.dateLocale).replaceFirstChar(Char::uppercase), lead = code) },
        currency, { if (it != currency) { currency = it; amount = ""; replace = false }; choosing = false }, { choosing = false },
    )
}

/** The keys keep their size at the foot and [middle] takes what it needs; [amount] gets the rest. Below [least] the middle scrolls instead. */
@Composable
private fun AmountPage(least: Dp, modifier: Modifier, amount: @Composable () -> Unit, keys: @Composable () -> Unit, middle: @Composable () -> Unit) =
    Layout(listOf(amount, middle, keys), modifier) { (top, center, foot), constraints ->
        val loose = constraints.copy(minHeight = 0)
        val low = foot.first().measure(loose)
        val room = (constraints.maxHeight - low.height).coerceAtLeast(0)
        val rows = center.first().measure(loose.copy(maxHeight = (room - least.roundToPx()).coerceAtLeast(0)))
        val figure = top.first().measure(Constraints.fixed(constraints.maxWidth, room - rows.height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            figure.place(0, 0)
            rows.place(0, figure.height)
            low.place(0, figure.height + rows.height)
        }
    }

/** Below the amount: the currency it is in, or the way to drop the limit. */
@Composable
private fun FootButton(text: String, value: String? = null, spoken: String = text, onClick: () -> Unit) = Row(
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

/** Fewer, wider tiles on small phones or with large text, so no name is ever cut off. */
@Composable
private fun CategoryTiles(selected: String, height: Dp, modifier: Modifier, pick: (String) -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val screen = LocalConfiguration.current
    val columns = (screen.screenWidthDp / screen.fontScale / 68).toInt().coerceIn(3, 5)
    Column(modifier.selectableGroup(), Arrangement.spacedBy(EfSpace.bars)) {
        categories.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(EfSpace.bars)) {
                row.forEach { name ->
                    val on = name == selected
                    Column(
                        Modifier.weight(1f).heightIn(min = height).background(if (on) colors.selected else colors.bar).efRim(if (on) colors.controlRim else colors.barRim)
                            .selectable(on, null, null, role = Role.RadioButton) { pick(name) },
                    ) {
                        Box(Modifier.fillMaxWidth().height(height - 22.dp).background(if (on) EfFill.accent else colors.barLead), Alignment.Center) {
                            Icon(efCategoryIcon(name), null, Modifier.size(22.dp), if (on) EfFill.ink else colors.text)
                        }
                        Box(Modifier.fillMaxWidth().heightIn(min = 22.dp), Alignment.Center) {
                            Text(s.categoryLabel(name), color = if (on) colors.selectedText else colors.text, style = EfType.captionStrong, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** "800" rather than "800,00": there is nothing to edit in empty decimals. */
private fun wholeAmount(amount: Long, currency: String): String = typedAmount(amount, currency).let { text ->
    if (',' in text) text.trimEnd('0').trimEnd(',') else text
}

/** A paper card: name, amount, and how much less than usual it is. */
@Composable
private fun Level(name: String, amount: String, less: String, selected: Boolean, low: Boolean, modifier: Modifier, click: () -> Unit) {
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
        EfFixedText(amount, EfFill.ink, 26.dp, if (low) 28.dp else 34.dp, Modifier.fillMaxWidth().padding(horizontal = 4.dp))
        Text(
            less, Modifier.fillMaxWidth().background(if (selected) EfFill.accent else EfFill.slate).padding(vertical = if (low) 0.dp else 1.dp), color = if (selected) EfFill.ink else EfFill.onGroove,
            style = CARD, textAlign = TextAlign.Center, maxLines = 1,
        )
    }
}

private val CARD = efStyle(12, 20, FontWeight.Medium)
