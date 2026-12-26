package vn.qltc.sokysu.khoi.widget

import android.util.SizeF
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import vn.qltc.sokysu.data.CATEGORY_PREF
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.SavingStatus
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.decodeCategories
import vn.qltc.sokysu.khoi.cardColor
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfColors
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFitText
import vn.qltc.sokysu.khoi.ef.EfFooter
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSegmented
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTag
import vn.qltc.sokysu.khoi.ef.EfTagTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.drawRim
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efFocusRing
import vn.qltc.sokysu.khoi.ef.efPage
import vn.qltc.sokysu.khoi.ef.efShadow
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.khoi.largeText
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.widget.Ahead
import vn.qltc.sokysu.widget.Amounts
import vn.qltc.sokysu.widget.COMMANDS
import vn.qltc.sokysu.widget.CategoryValue
import vn.qltc.sokysu.widget.DayNumber
import vn.qltc.sokysu.widget.Flow
import vn.qltc.sokysu.widget.GoalOrder
import vn.qltc.sokysu.widget.GoalValue
import vn.qltc.sokysu.widget.MonthLine
import vn.qltc.sokysu.widget.MonthNumber
import vn.qltc.sokysu.widget.Part
import vn.qltc.sokysu.widget.Shortcuts
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.WidgetKind
import vn.qltc.sokysu.widget.WidgetSetup

/*
 * The settings of one widget: the widget itself at the top, as it would look, and below it what can be chosen. Every kind is made of the
 * same few questions, so whoever knows one of these pages knows them all.
 */

/** The behind of a home screen, neither light nor dark enough to swallow a widget. */
@Composable
internal fun wallpaper(dark: Boolean = Ef.colors.dark) = remember(dark) {
    Brush.linearGradient(if (dark) listOf(Color(0xFF27324A), Color(0xFF12161F), Color(0xFF3A2C46)) else listOf(Color(0xFFDFE6EA), Color(0xFFB9C6CC), Color(0xFFE8DDD2)))
}

/** The widget as the launcher shows it, made smaller until it fits. It is only there to be looked at. Tells [seen] what it had room for. */
@Composable
internal fun WidgetPicture(kind: WidgetKind, data: WidgetData, size: SizeF, modifier: Modifier = Modifier, seen: (Set<Any>) -> Unit = {}) = BoxWithConstraints(modifier, Alignment.Center) {
    val context = LocalContext.current
    val setup = LocalConfiguration.current
    // Its own copy, so that what an earlier drawing had room for is forgotten.
    val views = remember(kind, data, size, setup) { data.with(data.setup).let { own -> kind.draw(context, own, size).also { seen(own.shown.toSet()) } } }
    val scale = minOf(1f, maxWidth.value / size.width, maxHeight.value / size.height)
    val put = remember(views) {
        { host: FrameLayout -> host.removeAllViews(); host.addView(views.apply(host.context, host), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
    }
    Box(Modifier.size((size.width * scale).dp, (size.height * scale).dp).clearAndSetSemantics {}, Alignment.Center) {
        AndroidView(
            { FrameLayout(it).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS } },
            Modifier.requiredSize(size.width.dp, size.height.dp).graphicsLayer { scaleX = scale; scaleY = scale }, update = put,
        )
        // Its buttons must not work in here.
        Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
    }
}

private val SetupSaver = Saver<WidgetSetup, String>({ it.encode() }, WidgetSetup::decode)

/** [data] is null until the ledger is read. Nothing is kept before [save] is pressed. */
@Composable
internal fun SetupScreen(kind: WidgetKind, size: SizeF, data: WidgetData?, saved: WidgetSetup, save: (WidgetSetup) -> Unit, back: () -> Unit) {
    val s = LocalStrings.current
    var setup by rememberSaveable(stateSaver = SetupSaver) { mutableStateOf(saved) }
    var seen by remember { mutableStateOf<Set<Any>>(emptySet()) }
    Column(Modifier.fillMaxSize().efPage()) {
        Column(Modifier.weight(1f).fillMaxWidth().statusBarsPadding().displayCutoutPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            EfHeader(kind.title(s), leading = { EfHeaderButton(EfIcons.ArrowLeft, s.back, back) }, below = 0.dp) {
                EfHeaderButton(EfIcons.Reset, s.pick("Về mặc định", "Back to default"), { setup = WidgetSetup() })
            }
            Box(Modifier.fillMaxWidth().height(if (largeText()) 178.dp else 210.dp).background(wallpaper()).padding(horizontal = 16.dp, vertical = 14.dp), Alignment.Center) {
                if (data != null) WidgetPicture(kind, remember(data, setup) { data.with(setup) }, size, Modifier.fillMaxSize()) { seen = it }
            }
            if (data != null) Column(
                Modifier.weight(1f).widthIn(max = 680.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = EfSpace.gutter).padding(bottom = 24.dp),
            ) { Questions(kind, Asked(remember(data, setup) { data.with(setup) }, setup, seen, s) { setup = it }) }
        }
        EfFooter { EfButton(s.pick("Lưu", "Save"), { save(setup) }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large) }
    }
}

/** What the questions need to know, and where their answers go. */
private class Asked(val data: WidgetData, val setup: WidgetSetup, val seen: Set<Any>, val s: AppStrings, val change: (WidgetSetup) -> Unit)

@Composable
private fun Questions(kind: WidgetKind, ask: Asked) {
    val s = ask.s
    val setup = ask.setup
    val change = ask.change
    val more = s.pick("Hiện thêm", "Also show")
    when (kind) {
        WidgetKind.DAY -> {
            val budget = ask.data.view.budget
            Choice(s.pick("Số to", "Large number"), listOf(DayNumber.LEFT to s.pick("Còn hôm nay", "Left today"), DayNumber.SPENT to s.pick("Đã chi", "Spent"), DayNumber.MONTH to s.pick("Còn cả tháng", "Month left")), setup.day, enabled = budget != null) { change(setup.copy(day = it)) }
            if (budget == null) Hint(s.pick("Chưa đặt hạn mức tháng nên widget hiện số đã chi hôm nay.", "Without a monthly limit the widget shows what was spent today."))
            Parts(ask, more, listOfNotNull((Part.BAR to s.pick("Vạch hạn mức", "Limit bar")).takeIf { budget != null }, Part.DETAIL to s.pick("Dòng chi tiết", "Details"), Part.STREAK to s.pick("Chuỗi chốt sổ", "Closing streak")))
            Buttons(ask, USUAL)
        }
        WidgetKind.QUICK -> {
            val commands = setup.buttons ?: COMMANDS
            Items(ask, s.pick("Lệnh", "Commands"), (commands + COMMANDS).distinct().map { action -> commandOf(action, s).let { Item(action.name, it.name, it.icon, on = action in commands, mark = action) } }, sortable = true) { items ->
                change(setup.copy(buttons = items.filter(Item::on).map { WidgetAction.valueOf(it.id) }))
            }
            Choice(s.pick("Danh mục", "Categories"), listOf(Shortcuts.OFTEN to s.pick("Hay dùng nhất", "Used most"), Shortcuts.OWN to s.pick("Tự chọn", "My choice")), setup.shortcuts) { chosen ->
                val often = ask.data.allShortcuts
                // The first look at one's own choice is what the widget shows already.
                change(if (chosen == Shortcuts.OWN && setup.order.isEmpty()) setup.copy(shortcuts = chosen, order = often, left = often.drop(SHORTCUTS).toSet()) else setup.copy(shortcuts = chosen))
            }
            if (setup.shortcuts == Shortcuts.OWN) {
                val book = remember(ask.data.prefs) { decodeCategories(ask.data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value) }
                Box(Modifier.padding(top = EfSpace.bars * 2)) { Arranged(ask, null, setup.sorted(ask.data.allShortcuts) { it }.map { Item(it, s.categoryLabel(it), efCategoryIcon(it, book), on = setup.shows(it)) }) }
            }
        }
        WidgetKind.MONTH -> {
            Choice(s.pick("Số to", "Large number"), listOf(MonthNumber.SPENT to s.pick("Đã chi", "Spent"), MonthNumber.INCOME to s.pick("Tiền vào", "Money in"), MonthNumber.LEFT to s.pick("Còn lại", "Left")), setup.month) { change(setup.copy(month = it)) }
            Choice(s.pick("Dòng phụ", "Second line"), listOf(MonthLine.FLOW to s.pick("Vào và ra", "In and out"), MonthLine.AVERAGE to s.pick("Mỗi ngày", "A day"), MonthLine.NONE to s.pick("Tắt", "Off")), setup.line) { change(setup.copy(line = it)) }
            Parts(ask, more, listOf(Part.CHART to s.pick("Biểu đồ chi theo ngày", "Spending by day")))
            Buttons(ask)
        }
        WidgetKind.CATEGORIES -> {
            Choice(s.pick("Tính trong", "Counted over"), listOf(DashboardRange.WEEK to s.pick("7 ngày", "7 days"), DashboardRange.MONTH to s.pick("Tháng này", "This month"), DashboardRange.YEAR to s.pick("Năm nay", "This year")), setup.range) { change(setup.copy(range = it)) }
            Choice(s.pick("Mỗi dòng ghi", "Each line says"), listOf(CategoryValue.AMOUNT to s.pick("Số tiền", "Amount"), CategoryValue.SHARE to s.pick("Phần trăm", "Share"), CategoryValue.BOTH to s.pick("Cả hai", "Both")), setup.category) { change(setup.copy(category = it)) }
            Parts(ask, more, listOf(Part.TOTAL to s.pick("Tổng đã chi", "Total spent")))
            val book = remember(ask.data.prefs) { decodeCategories(ask.data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value) }
            val spent = remember(ask.data) { ask.data.spending.charts.categories.map { it.label }.toSet() }
            // Always the largest first, so there is nothing to arrange.
            if (ask.data.allCategories.isNotEmpty()) Items(ask, s.pick("Danh mục", "Categories"), ask.data.allCategories.map { Item(it, s.categoryLabel(it), efCategoryIcon(it, book), on = it !in setup.left, here = it in spent) }, sortable = false) { items ->
                change(setup.copy(left = items.filterNot(Item::on).map(Item::id).toSet()))
            }
            Buttons(ask)
        }
        WidgetKind.CARDS -> {
            val cards = setup.sorted(ask.data.allCards, WalletCard::id)
            if (cards.isNotEmpty()) Arranged(ask, s.pick("Thẻ", "Cards"), cards.map { card ->
                Item(card.id, card.name, EfIcons.CreditCard, ask.data.money(ask.data.index.book(card).figure, card.currency).full, cardColor(card), setup.shows(card.id))
            })
            Parts(ask, more, listOf(Part.FIRST to s.pick("Thẻ đầu làm số to", "First card as the large number")))
            Buttons(ask)
        }
        WidgetKind.STREAK -> {
            Parts(ask, more, listOf(Part.WEEK to s.pick("Bảy ngày gần đây", "The last seven days")))
            Buttons(ask, listOf(WidgetAction.CLOSE_DAY))
        }
        WidgetKind.RECENT -> {
            Choice(s.pick("Chỉ lấy", "Only"), listOf(Flow.ALL to s.pick("Tất cả", "All"), Flow.OUT to s.pick("Tiền ra", "Money out"), Flow.IN to s.pick("Tiền vào", "Money in")), setup.flow) { change(setup.copy(flow = it)) }
            Parts(ask, more, listOf(Part.TIME to s.pick("Giờ hoặc ngày ghi", "Time or date")))
            Buttons(ask, listOf(WidgetAction.ADD_EXPENSE))
        }
        WidgetKind.UPCOMING -> {
            Choice(s.pick("Nhìn trước", "Look ahead"), Ahead.entries.map { it to s.days(it.days.toInt()) }, setup.ahead) { change(setup.copy(ahead = it)) }
            // Whether there is one of a kind depends on the ledger, not on the room.
            Parts(ask, s.pick("Loại", "Kinds"), listOf(Part.BILL to s.pick("Hóa đơn định kỳ", "Regular bills"), Part.DUE to s.pick("Hạn trả thẻ", "Card payments"), Part.STATEMENT to s.pick("Ngày chốt sao kê", "Card statements")), roomy = true)
            Buttons(ask)
        }
        WidgetKind.SAVINGS -> {
            val goals = setup.sorted(ask.data.allSavings, Saving::id)
            val several = goals.count { setup.shows(it.id) } > 1
            if (goals.size > 1) {
                Choice(s.pick("Thứ tự", "Order"), listOf(GoalOrder.OWN to s.pick("Tự xếp", "My own"), GoalOrder.NEAREST to s.pick("Gần xong", "Nearly done"), GoalOrder.DUE to s.pick("Sắp hạn", "Due first")), setup.goals) { change(setup.copy(goals = it)) }
                Arranged(ask, s.pick("Khoản để dành", "Goals"), goals.map { goal ->
                    Item(goal.id, goal.name, EfIcons.Coins, "${(SavingStatus(goal, ask.data.today).progress * 100).toInt()}%", on = setup.shows(goal.id))
                }, sortable = setup.goals == GoalOrder.OWN)
            }
            Choice(s.pick("Mỗi khoản ghi", "Each goal says"), listOf(GoalValue.BOTH to s.pick("Đã có / đích", "Saved / target"), GoalValue.MISSING to s.pick("Còn thiếu", "To go"), GoalValue.SHARE to s.pick("Phần trăm", "Share")), setup.goal) { change(setup.copy(goal = it)) }
            // One goal has no sum, and amounts in different currencies have none either.
            if (several && ask.data.savedInAll != null) Parts(ask, more, listOf(Part.TOTAL to s.pick("Tổng của mọi khoản", "Sum of all goals")))
            Buttons(ask)
        }
    }
    if (kind != WidgetKind.QUICK && kind != WidgetKind.STREAK)
        Choice(s.pick("Số tiền trên widget này", "Amounts on this widget"), listOf(Amounts.APP to s.pick("Theo app", "As the app"), Amounts.SHOW to s.pick("Hiện", "Show"), Amounts.HIDE to s.pick("Ẩn", "Hide")), setup.amounts) { change(setup.copy(amounts = it)) }
}

/** As many categories as quick entry offers by itself. */
private const val SHORTCUTS = 8
private val ABOVE = 18.dp

/** One of two or three values, all in sight. */
@Composable
private fun <T> Choice(title: String, options: List<Pair<T, String>>, selected: T, enabled: Boolean = true, choose: (T) -> Unit) {
    EfSection(title, above = ABOVE)
    EfSegmented(options.map { it.second }, options.indexOfFirst { it.first == selected }.coerceAtLeast(0), { choose(options[it].first) }, title, Modifier.fillMaxWidth(), enabled = enabled)
}

@Composable
private fun Hint(text: String) = Text(text, Modifier.padding(top = 8.dp), color = Ef.colors.textMuted, style = EfType.ui)

@Composable
private fun Parts(ask: Asked, title: String, parts: List<Pair<Part, String>>, roomy: Boolean = false) {
    EfSection(title, above = ABOVE)
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        parts.forEach { (part, name) ->
            val on = part in ask.setup
            CheckBar(name, on, { ask.change(ask.setup.copy(off = if (on) ask.setup.off + part else ask.setup.off - part)) }, cramped = on && !roomy && part !in ask.seen, s = ask.s)
        }
    }
}

/** The commands along the foot, in the order in which they were chosen: the first is the brightest. */
@Composable
private fun Buttons(ask: Asked, usual: List<WidgetAction> = emptyList()) {
    val s = ask.s
    val chosen = ask.setup.buttons ?: usual
    EfSection(s.pick("Nút ở chân", "Buttons at the foot"), above = ABOVE)
    val tile = @Composable { action: WidgetAction, modifier: Modifier ->
        val at = chosen.indexOf(action)
        CheckTile(commandOf(action, s).name, at + 1, modifier) {
            val next = if (at < 0) chosen + action else chosen - action
            ask.change(ask.setup.copy(buttons = next.takeIf { it != usual }))
        }
    }
    if (largeText()) Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) { COMMANDS.forEach { tile(it, Modifier.fillMaxWidth()) } }
    else Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(EfSpace.bars)) { COMMANDS.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) } }
    val room = chosen.count { it in ask.seen }
    if (room == 0 && chosen.isNotEmpty()) Hint(s.pick("Widget ở cỡ này chưa đủ chỗ cho nút.", "The widget has no room for buttons at this size."))
    else if (room < chosen.size) Hint(s.pick("Widget ở cỡ này chỉ đủ chỗ cho $room nút đầu.", if (room == 1) "The widget only has room for the first button at this size." else "The widget only has room for the first $room buttons at this size."))
}

/** Something from the ledger that a widget may list. [mark] is how the drawing calls it, and [here] is false where there is nothing of it to draw. */
private data class Item(val id: String, val name: String, val icon: ImageVector, val note: String = "", val tint: Color? = null, val on: Boolean = true, val mark: Any = id, val here: Boolean = true)

/** Cards, goals or categories whose order and choice is the user's. */
@Composable
private fun Arranged(ask: Asked, title: String?, items: List<Item>, sortable: Boolean = true) = Items(ask, title, items, sortable) { next ->
    ask.change(ask.setup.copy(order = next.map(Item::id), left = next.filterNot(Item::on).map(Item::id).toSet()))
}

@Composable
private fun Items(ask: Asked, title: String?, items: List<Item>, sortable: Boolean, change: (List<Item>) -> Unit) = Column {
    val s = ask.s
    val hands = LocalHapticFeedback.current
    val gap = with(LocalDensity.current) { EfSpace.bars.toPx() }
    title?.let { EfSection(it, above = ABOVE) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var shift by remember { mutableFloatStateOf(0f) }
    var tall by remember { mutableFloatStateOf(1f) }
    // A drag goes on while the list below it changes.
    val now by rememberUpdatedState(items)
    val put by rememberUpdatedState(change)
    fun move(id: String, by: Int): Boolean {
        val from = now.indexOfFirst { it.id == id }
        val to = from + by
        if (from < 0 || to !in now.indices) return false
        put(now.toMutableList().apply { add(to, removeAt(from)) })
        return true
    }
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        items.forEach { item ->
            key(item.id) {
                val held = dragged == item.id
                CheckBar(
                    item.name, item.on, { change(items.map { if (it.id == item.id) it.copy(on = !it.on) else it }) },
                    (if (!sortable) Modifier else Modifier.semantics {
                        customActions = listOf(CustomAccessibilityAction(s.pick("Đưa lên", "Move up")) { move(item.id, -1) }, CustomAccessibilityAction(s.pick("Đưa xuống", "Move down")) { move(item.id, 1) })
                    }).zIndex(if (held) 1f else 0f).graphicsLayer { translationY = if (dragged == item.id) shift else 0f }.onSizeChanged { tall = it.height.toFloat() },
                    item.icon, item.tint, item.note, cramped = item.on && item.here && item.mark !in ask.seen, held = held, s = s,
                ) {
                    if (sortable) Box(
                        Modifier.width(44.dp).heightIn(min = 48.dp).clearAndSetSemantics {}.pointerInput(item.id) {
                            detectVerticalDragGestures(
                                { dragged = item.id; shift = 0f; hands.performHapticFeedback(HapticFeedbackType.LongPress) }, { dragged = null }, { dragged = null },
                            ) { event, by ->
                                event.consume()
                                shift += by
                                val step = tall + gap
                                while (shift > step / 2 && move(item.id, 1)) shift -= step
                                while (shift < -step / 2 && move(item.id, -1)) shift += step
                            }
                        },
                        Alignment.Center,
                    ) { Grip(if (held) Ef.colors.selectedText else Ef.colors.textMuted) }
                }
            }
        }
    }
}

/** Two rows of three squares: here it can be taken hold of. */
@Composable
private fun Grip(color: Color) = Box(Modifier.size(10.dp, 17.dp).drawBehind {
    val dp = 1.dp.toPx()
    repeat(6) { drawRect(color, Offset((it % 2) * 6 * dp, (it / 2) * 6.5f * dp), Size(4 * dp, 4 * dp)) }
})

/** The cell at the head of a bar: yellow with a sign when it is on, empty when it is not. */
private fun Modifier.checked(on: Boolean, head: Dp, held: Boolean, pressed: Boolean, colors: EfColors) = drawBehind {
    if (held) drawRect(colors.selected) else if (pressed) drawRect(colors.barPress) else drawRect(colors.bar)
    if (!held) drawRim(colors.barRim, 0f)
    val cell = Size(head.toPx(), size.height)
    drawRect(if (on) EfFill.accent else colors.barLead, size = cell)
    if (on) drawRect(colors.controlRim, Offset(.5.dp.toPx(), .5.dp.toPx()), Size(cell.width - 1.dp.toPx(), cell.height - 1.dp.toPx()), style = Stroke(1.dp.toPx()))
}

/** Something that is shown or left out. The whole bar can be pressed. [cramped] says why it cannot be seen although it is on. */
@Composable
private fun CheckBar(
    name: String, on: Boolean, change: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color? = null, note: String = "",
    cramped: Boolean = false, held: Boolean = false, s: AppStrings, end: @Composable () -> Unit = {},
) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = if (held) colors.selectedText else if (on) colors.text else colors.textMuted
    val tight = s.pick("Chưa đủ chỗ", "No room")
    Row(
        modifier.fillMaxWidth().then(if (held) Modifier.efShadow(.45f, 0.dp, 6.dp, 18.dp) else Modifier).toggleable(on, source, null, role = Role.Checkbox) { change() }
            .semantics { if (cramped) stateDescription = tight }
            .heightIn(min = 48.dp).checked(on, 46.dp, held, pressed, colors).efFocusRing(source, inside = true),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(46.dp), Alignment.Center) { if (on) Icon(EfIcons.Check, null, Modifier.size(20.dp), EfFill.ink) }
        if (icon != null) Box(Modifier.padding(start = 10.dp).size(28.dp).then(if (tint == null) Modifier else Modifier.background(tint.copy(alpha = if (on) 1f else .45f))), Alignment.Center) {
            Icon(icon, null, Modifier.size(19.dp), if (tint != null) EfFill.ink else ink)
        }
        Text(name, Modifier.weight(1f).padding(start = if (icon == null) 14.dp else 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), color = ink, style = EfType.bar, maxLines = if (largeText()) 2 else 1, overflow = TextOverflow.Ellipsis)
        if (cramped) EfTag(tight, Modifier.padding(end = 10.dp).clearAndSetSemantics {}, EfTagTone.Quiet)
        else if (note.isNotEmpty()) Text(note, Modifier.padding(end = 10.dp), color = if (held) colors.selectedMuted else colors.textMuted, style = EfType.ui.tabular(), maxLines = 1)
        end()
    }
}

/** A button of the foot. Its head has its [place], or nothing. */
@Composable
private fun CheckTile(name: String, place: Int, modifier: Modifier, change: () -> Unit) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier.toggleable(place > 0, source, null, role = Role.Checkbox) { change() }.semantics { contentDescription = if (place > 0) "$name, $place" else name }
            .heightIn(min = 48.dp).checked(place > 0, 32.dp, false, pressed, colors).efFocusRing(source, inside = true),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp).clearAndSetSemantics {}, Alignment.Center) { if (place > 0) Text("$place", color = EfFill.ink, style = EfType.barStrong.tabular()) }
        EfFitText(name, if (place > 0) colors.text else colors.textMuted, Modifier.weight(1f).padding(horizontal = 8.dp).clearAndSetSemantics {}, EfType.bar, align = TextAlign.Start)
    }
}
