package vn.qltc.sokysu.khoi

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.zIndex
import java.util.Currency
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.CardResetRule
import vn.qltc.sokysu.data.CardType
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.currencyCode
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfCheckbox
import vn.qltc.sokysu.khoi.ef.EfConfirm
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFooter
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfMotion
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSegmented
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTabs
import vn.qltc.sokysu.khoi.ef.EfTextField
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.drawRim
import vn.qltc.sokysu.khoi.ef.efBleed
import vn.qltc.sokysu.khoi.ef.efFocusRing
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.khoi.ef.efShadow
import vn.qltc.sokysu.khoi.ef.efSlab
import vn.qltc.sokysu.khoi.ef.efStyle
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.FormWork
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.formWork

/** One task over the whole app: a cross in the header, the part that scrolls, [keys] that stay put, and the footer. */
@Composable
internal fun FullPage(
    title: String, work: FormWork, close: () -> Unit, footer: @Composable RowScope.() -> Unit, actions: @Composable RowScope.() -> Unit = {},
    keys: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit,
) {
    val leave = { if (!work.busy) close() }
    Overlay(leave) {
        EfHeader(title, Modifier.semantics { paneTitle = title }, leading = { EfHeaderButton(EfIcons.Close, Ef.strings.close, leave) }, actions = actions)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = EfSpace.gutter).padding(bottom = 16.dp), content = content)
        FormError(work, Modifier.padding(horizontal = EfSpace.gutter).padding(bottom = 12.dp))
        keys()
        EfFooter(content = footer)
    }
}

@Composable
internal fun FormError(work: FormWork, modifier: Modifier = Modifier) {
    if (work.error.isNotBlank()) EfAlert(work.error, EfMood.Danger, modifier)
}

/**
 * A labelled control on a bar. The label may take two lines, so it stays readable next to a wide control. With a [share] the
 * control takes that part of the bar, which lines up the controls of a form.
 */
@Composable
internal fun ControlBar(label: String, modifier: Modifier = Modifier, share: Float = 0f, control: @Composable () -> Unit) {
    val colors = Ef.colors
    Layout(
        content = {
            Text(label, style = EfType.bar, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Box(propagateMinConstraints = true) { control() }
        },
        modifier = modifier.fillMaxWidth().background(colors.bar).efRim(colors.barRim),
    ) { (name, tool), constraints ->
        val start = 16.dp.roundToPx()
        val gap = 8.dp.roundToPx()
        val room = constraints.maxWidth - start - gap * 2
        val most = (room - name.minIntrinsicWidth(Constraints.Infinity)).coerceAtLeast(0)
        val wide = minOf((constraints.maxWidth * share).toInt(), most)
        val box = tool.measure(if (share > 0) Constraints(minWidth = wide, maxWidth = wide) else Constraints(maxWidth = most))
        val text = name.measure(Constraints(maxWidth = (room - box.width).coerceAtLeast(0)))
        val height = maxOf(48.dp.roundToPx(), box.height, text.height + gap)
        layout(constraints.maxWidth, height) {
            text.placeRelative(start, (height - text.height) / 2)
            box.placeRelative(constraints.maxWidth - gap - box.width, (height - box.height) / 2)
        }
    }
}

/** How much of a form's bars the controls take: a little more once the text is large, or short words would break. */
@Composable
private fun controlShare() = if (largeText()) .67f else .57f

/** A field without a visible label of its own; [label] is read aloud. [slim] fits a [ControlBar] and still takes 48 dp to press. */
@Composable
internal fun BoxField(
    label: String, value: String, change: (String) -> Unit, modifier: Modifier = Modifier, slim: Boolean = false, lines: Int = 1,
    suffix: String? = null, hidden: Boolean = false, keyboard: KeyboardType = KeyboardType.Text,
) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    BasicTextField(
        value, change, modifier.fillMaxWidth().semantics { contentDescription = label },
        singleLine = lines == 1, minLines = lines, maxLines = if (lines == 1) 1 else 6, interactionSource = source,
        textStyle = EfType.ui.copy(color = colors.text), cursorBrush = SolidColor(if (colors.dark) EfFill.accent else EfFill.ink),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = if (slim) 4.dp else 0.dp).heightIn(min = if (slim) 40.dp else 48.dp).drawBehind {
                    val round = 4.dp.toPx()
                    drawRoundRect(colors.surfaceInset, cornerRadius = CornerRadius(round))
                    if (focused) return@drawBehind drawRim(colors.focus, round, 2.dp)
                    val dp = 1.dp.toPx()
                    drawRim(if (colors.dark) colors.border else colors.borderControl, round)
                    drawRect(colors.borderControl, Offset(round / 2, size.height - dp), Size(size.width - round, dp))
                }.padding(horizontal = 13.dp, vertical = 9.dp),
                Arrangement.spacedBy(8.dp), if (lines == 1) Alignment.CenterVertically else Alignment.Top,
            ) {
                Box(Modifier.weight(1f)) { inner() }
                suffix?.let { Text(it, color = colors.textMuted, style = EfType.ui, maxLines = 1) }
            }
        },
    )
}

/** A pill as wide as its place that opens a list. */
@Composable
internal fun ListPill(text: String, description: String, modifier: Modifier = Modifier, muted: Boolean = false, open: () -> Unit) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier.clickable(source, null, role = Role.DropdownList, onClick = open)
            .clearAndSetSemantics { contentDescription = description; stateDescription = text }
            .padding(vertical = 4.dp).efFocusRing(source, 100.dp).efShadow(colors.shadow, 100.dp)
            .drawBehind {
                drawRoundRect(if (pressed) EfFill.paperPress else EfFill.paper, cornerRadius = CornerRadius(size.height / 2))
                drawRim(colors.controlRim, size.height / 2)
            }
            .fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 16.dp, vertical = 4.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = if (muted && !pressed) EfFill.inkMuted else EfFill.ink, style = EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(EfIcons.CaretDown, null, Modifier.size(16.dp), EfFill.ink)
    }
}

/** The usual currencies, and a field for any other code. */
@Composable
private fun CurrencyPicker(current: String, pick: (String) -> Unit, close: () -> Unit) {
    val s = LocalStrings.current
    var typing by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    fun name(unit: String) = Currency.getInstance(unit).getDisplayName(s.dateLocale).replaceFirstChar { it.titlecase(s.dateLocale) }
    EfSheet(s.currencyCodeField, close) {
        if (!typing) Pairs(currencyChoices(listOf(current)) + "", Modifier.selectableGroup()) { unit, cell ->
            if (unit.isEmpty()) Tile(s.pick("Khác…", "Other…"), cell, EfIcons.Edit) { typing = true }
            else Tile(name(unit), cell, lead = unit, selected = unit == current, role = Role.RadioButton) { pick(unit) }
        } else {
            val known = remember(code) { runCatching { currencyCode(code) }.getOrNull() }
            EfTextField(
                code, { text -> code = text.filter(Char::isLetter).take(3).uppercase() }, s.currencyCodeField, placeholder = "CHF",
                hint = known?.let(::name) ?: s.pick("Ba chữ cái theo chuẩn ISO", "Three letters, as in ISO 4217"),
                error = if (code.length == 3 && known == null) s.pick("Không có loại tiền này", "There is no such currency") else null,
            )
            EfButton(s.pick("Dùng loại tiền này", "Use this currency"), { known?.let(pick) }, Modifier.fillMaxWidth().padding(top = 16.dp), EfIcons.Check, size = EfSize.Large, enabled = known != null)
        }
    }
}

/** [TypedNumber] with the solid label the kit puts under a big number. */
@Composable
internal fun TypedFigure(amount: String, currency: String, label: String, size: Dp, modifier: Modifier = Modifier) =
    Column(modifier, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        TypedNumber(amount, currency, size = size)
        Text(label, Modifier.background(Ef.colors.text).padding(horizontal = 8.dp), color = Ef.colors.canvas, style = LABEL, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

private val LABEL = efStyle(12, 19, FontWeight.Medium, .05.em)

@Composable
fun CardForm(
    model: LedgerModel, card: WalletCard?, resetRule: CardResetRule? = null, dueRule: CardDueRule? = null,
    close: () -> Unit, deleted: () -> Unit = close,
) {
    val s = LocalStrings.current
    val work = formWork()
    var name by rememberSaveable { mutableStateOf(card?.name.orEmpty()) }
    var aliases by rememberSaveable { mutableStateOf(card?.aliases.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(card?.currency ?: defaultCurrency) }
    var type by rememberSaveable { mutableStateOf(card?.type ?: CardType.PREPAID.name) }
    var initial by rememberSaveable { mutableStateOf(card?.let { typedAmount(it.initial, it.currency) } ?: "0") }
    val colors = remember(s, card) {
        val usual = listOf("#75C9B0" to s.colorJade, "#E69A79" to s.colorCopper, "#E8C576" to s.colorGold, "#AAA2D9" to s.colorViolet)
        // Cards from Sheets or older versions may carry another colour; it stays until the user picks a new one.
        if (card == null || usual.any { it.first.equals(card.color, true) }) usual else listOf(card.color to s.pick("Màu đang dùng", "Current color")) + usual
    }
    var color by rememberSaveable { mutableStateOf(card?.color ?: colors.first().first) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var reset by rememberSaveable { mutableStateOf(resetRule?.day) }
    var auto by rememberSaveable { mutableStateOf(resetRule?.auto == true) }
    var statement by rememberSaveable { mutableStateOf(dueRule?.statementDay) }
    var due by rememberSaveable { mutableStateOf(dueRule?.dueDay) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val prepaid = type == CardType.PREPAID.name
    val share = controlShare()
    FullPage(if (card == null) s.addCardTitle else s.editCardTitle, work, close, footer = {
        EfButton(s.saveCard, {
            work.submit {
                val unit = currencyCode(currency)
                val opening = if (prepaid) parseMoney(initial.ifBlank { "0" }, unit) else 0
                val value = (card ?: WalletCard(name = name, currency = unit))
                    .copy(name = name.trim(), aliases = aliases, currency = unit, type = type, initial = opening, color = color)
                model.edit {
                    saveCard(value)
                    saveCardReset(value.id, reset.takeIf { prepaid }, auto)
                    saveCardDue(value.id, statement.takeUnless { prepaid }, due.takeUnless { prepaid })
                }
                close()
            }
        }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, busy = work.busy)
    }) {
        val chosen = colors.indexOfFirst { it.first.equals(color, true) }.coerceAtLeast(0)
        val opening = moneyText(runCatching { parseMoney(initial, currency) }.getOrDefault(0), currency)
        ColorStack(colors, chosen, s.cardColorField, { color = colors[it].first }) { shade, front ->
            // A small picture of the fields below, so it keeps its size whatever the text setting.
            LabelScale(1f) {
                CardFace(
                    name.ifBlank { s.cardNameField }, prepaid, if (prepaid) opening else currency,
                    (if (prepaid) s.initialBalanceField else s.currencyCodeField).uppercase(), shade, inverted = true,
                    code = if (prepaid) currency else "", digits = if (opening.length > 9 && prepaid) 30.dp else 40.dp, compact = true, blank = !front,
                )
            }
        }
        EfSection(s.cardColorField, action = colors[chosen].second)
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            ControlBar(s.cardNameField, share = share) { BoxField(s.cardNameField, name, { name = it }, slim = true) }
            ControlBar(s.cardTypeField, share = share) {
                EfSegmented(CardType.entries.map { s.cardTypeTitle(it == CardType.PREPAID) }, CardType.entries.indexOfFirst { it.name == type }, { type = CardType.entries[it].name }, s.cardTypeField)
            }
            ControlBar(s.currencyCodeField, share = share) { ListPill(currency, s.currencyCodeField) { choosing = true } }
            if (prepaid) ControlBar(s.initialBalanceField, share = share) {
                BoxField(s.initialBalanceField, initial, { initial = it }, slim = true, suffix = moneyText(0, currency).substringAfter('\u00a0'), keyboard = KeyboardType.Decimal)
            }
            if (prepaid) {
                MonthlyDay(s.pick("Ngày reset số dư gốc", "Monthly reset day"), reset) { reset = it }
                if (reset != null) EfCheckbox(auto, { auto = it }, label = s.pick("Tự động đúng ngày", "Automatic on reset day"),
                    hint = s.pick("Nếu tắt, bấm Reset khi tiền đã về.", "If off, tap Reset when topped up."))
            } else {
                MonthlyDay(s.pick("Ngày chốt sao kê", "Statement day"), statement) { statement = it }
                MonthlyDay(s.pick("Hạn thanh toán", "Payment due day"), due) { due = it }
                if (statement != null || due != null) Text(s.pick(
                    "Được nhắc trước $DUE_NOTICE_DAYS ngày nếu đã bật Nhắc chốt sổ trong Cài đặt. Thông báo không hiện số tiền.",
                    "You are reminded $DUE_NOTICE_DAYS days ahead if the evening reminder is on in Settings. Notifications show no amounts.",
                ), color = Ef.colors.textMuted, style = EfType.ui)
            }
        }
        EfSection(s.pick("Bí danh Wallet", "Wallet aliases"), count = s.pick("mỗi dòng một tên", "one per line"))
        BoxField(s.aliasesField, aliases, { aliases = it }, lines = 3)
        if (card != null) EfButton(s.pick("Xóa thẻ", "Delete card"), { deleting = true },
            Modifier.fillMaxWidth().padding(top = 16.dp), EfIcons.Trash, EfTone.Danger, enabled = !work.busy)
    }
    if (deleting && card != null) EfConfirm(
        s.pick("Xác nhận xóa thẻ", "Confirm delete card"), card.name + " · " + s.pick(
            "Chỉ xóa được thẻ chưa có giao dịch hoặc lịch sử nạp tiền.",
            "Only cards without entries or top-ups can be deleted.",
        ), s.pick("Xóa", "Delete"), s.cancel,
        { deleting = false; work.submit { model.edit { deleteCard(card.id) }; deleted() } },
        { deleting = false }, danger = true,
    )
    if (choosing) CurrencyPicker(currency, { unit ->
        // Two decimals typed for euros mean nothing in đồng.
        if (fractionDigits(unit) < fractionDigits(currency)) initial = initial.substringBefore(',')
        currency = unit
        choosing = false
    }) { choosing = false }
}

@Composable
private fun MonthlyDay(label: String, current: Int?, choose: (Int?) -> Unit) {
    val s = LocalStrings.current
    var open by rememberSaveable { mutableStateOf(false) }
    val unset = s.pick("Không đặt", "Not set")
    ControlBar(label, share = .44f) {
        ListPill(current?.let { s.pick("Ngày $it", "Day $it") } ?: unset, label) { open = true }
    }
    if (open) EfSheet(label, { open = false }) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            val pick = { day: Int? -> choose(day); open = false }
            EfBar(unset, Modifier.padding(bottom = 4.dp), EfIcons.Empty, selected = current == null, role = Role.RadioButton, onClick = { pick(null) })
            (1..31).chunked(7).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                    row.forEach { day ->
                        val on = day == current
                        Box(
                            Modifier.weight(1f).heightIn(min = 46.dp).selectable(on, role = Role.RadioButton) { pick(day) }
                                .background(if (on) EfFill.accent else Color.Transparent).then(if (on) Modifier else Modifier.background(Ef.colors.bar)).efRim(Ef.colors.barRim),
                            Alignment.Center,
                        ) { Text("$day", color = if (on) EfFill.ink else Ef.colors.text, style = EfType.barStrong.tabular()) }
                    }
                    repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Card blanks as a fanned pile, the chosen colour on top; pressing the edge of another one brings it forward. */
@Composable
private fun ColorStack(colors: List<Pair<String, String>>, chosen: Int, label: String, choose: (Int) -> Unit, face: @Composable (Color, Boolean) -> Unit) =
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics { contentDescription = label }.selectableGroup(), Alignment.CenterStart) {
        val edge = ((maxWidth - 184.dp) / (colors.size - 1)).coerceAtMost(48.dp)
        val width = (maxWidth - edge * (colors.size - 1)).coerceAtMost(300.dp)
        val ring = Ef.colors.text
        val gap = Ef.colors.canvas
        colors.forEachIndexed { index, (hex, name) ->
            val place = (index - chosen + colors.size) % colors.size
            val at by animateFloatAsState(place.toFloat(), tween(Ef.motion.move, easing = EfMotion.EaseOut), label = "place")
            Box(
                Modifier.zIndex((colors.size - place).toFloat()).width(width)
                    .graphicsLayer {
                        translationX = edge.toPx() * at
                        scaleX = 1 - at * .08f
                        scaleY = scaleX
                        transformOrigin = TransformOrigin(1f, .5f)
                    }
                    .selectable(place == 0, null, null, role = Role.RadioButton) { choose(index) }
                    .clearAndSetSemantics { contentDescription = name }
                    .drawBehind {
                        if (place != 0) return@drawBehind
                        for ((out, tint) in listOf(4.dp to ring, 2.dp to gap)) {
                            val by = out.toPx()
                            drawRoundRect(tint, Offset(-by, -by), Size(size.width + 2 * by, size.height + 2 * by), CornerRadius(10.dp.toPx() + by))
                        }
                    },
            ) { face(cardColor(hex), place == 0) }
        }
    }

/** Topping up and correcting the balance share one sheet; each tab keeps what was typed into it. */
@Composable
fun FundForm(model: LedgerModel, state: Snapshot, card: WalletCard, reconcile: Boolean, close: () -> Unit) {
    val s = LocalStrings.current
    var tab by rememberSaveable { mutableIntStateOf(if (reconcile) 1 else 0) }
    val tabs = rememberSaveableStateHolder()
    EfSheet(card.name, close) {
        EfTabs(listOf(s.topupTitle, s.reconcileTitle), tab, { tab = it }, Modifier.pullUp(18.dp))
        tabs.SaveableStateProvider(tab) { FundTab(model, state.index.book(card).figure, card, tab == 1, close) }
    }
}

@Composable
private fun FundTab(model: LedgerModel, current: Long, card: WalletCard, reconcile: Boolean, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    // The keys have no minus, so an overdrawn card starts empty.
    var amount by rememberSaveable { mutableStateOf(if (reconcile && current >= 0) typedAmount(current, card.currency) else "") }
    /** The known balance is replaced by the first digit instead of growing by it. */
    var replace by rememberSaveable { mutableStateOf(true) }
    var note by rememberSaveable { mutableStateOf("") }
    val label = (if (reconcile) s.actualBalanceLabel else s.topupAmountLabel).uppercase()
    val known = moneyText(current, card.currency)
    val before = s.pick("Số dư hiện tại", "Current balance")
    val quiet = Ef.colors.textMuted
    if (!reconcile || known.length > 9 || largeText()) Column(
        Modifier.fillMaxWidth().heightIn(min = 132.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        if (reconcile) Text("$before  $known", color = quiet, style = EfType.ui.tabular(), textAlign = TextAlign.Center)
        TypedFigure(amount, card.currency, label, if (reconcile) 58.dp else 76.dp)
    } else Row(Modifier.fillMaxWidth().height(132.dp).padding(horizontal = 8.dp), Arrangement.Center, Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.End) {
            Text(before, color = quiet, style = EfType.ui)
            Text(known, style = EfType.heading.tabular())
        }
        Icon(EfIcons.ChevronDouble, null, Modifier.padding(horizontal = 14.dp).size(26.dp), quiet)
        TypedFigure(amount, card.currency, label, 58.dp, Modifier.weight(1f, fill = false))
    }
    ControlBar(s.noteField, share = .6f) { BoxField(s.noteField, note, { note = it }, slim = true) }
    FormError(work, Modifier.padding(top = 10.dp))
    // The two keyboards never share the screen: the amount is left alone while the note is written.
    if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) Box(Modifier.padding(top = 10.dp)) {
        Keypad(card.currency) { key ->
            amount = typeAmount(if (replace && key != BACKSPACE) "" else amount, key, card.currency)
            replace = false
        }
    }
    EfButton(if (reconcile) s.saveReconcile else s.saveTopup, {
        work.submit {
            val value = parseMoney(amount.trimEnd(','), card.currency)
            model.edit { if (reconcile) reconcile(card.id, value, note.trim()) else recordTopup(card.id, value, note.trim()) }
            close()
        }
    }, Modifier.fillMaxWidth().padding(top = 12.dp), EfIcons.Check, size = EfSize.Large, enabled = if (reconcile) amount.isNotEmpty() else amount.any { it in '1'..'9' }, busy = work.busy)
}

@Composable
fun ConnectionForm(model: LedgerModel, connection: Connection?, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var url by rememberSaveable { mutableStateOf(connection?.url.orEmpty()) }
    var token by remember { mutableStateOf(connection?.token.orEmpty()) }
    FullPage(s.sheetsTitle, work, close, footer = {
        if (connection != null) EfButton(
            s.disconnect, { work.submit { model.configure("", ""); close() } }, Modifier.weight(1f), tone = EfTone.Tertiary, size = EfSize.Large, enabled = !work.busy, line = false,
        )
        EfButton(s.saveConnection, { work.submit { model.configure(url, token); close(); model.syncNow() } }, Modifier.weight(if (largeText()) 1.22f else 1f), EfIcons.Check, size = EfSize.Large, busy = work.busy)
    }) {
        SheetsPicture(connection != null)
        Text(s.endpointField, Modifier.padding(top = 20.dp, bottom = 4.dp).clearAndSetSemantics {}, style = EfType.uiStrong)
        BoxField(s.endpointField, url, { url = it }, keyboard = KeyboardType.Uri)
        Text(s.apiTokenField, Modifier.padding(top = 16.dp, bottom = 4.dp).clearAndSetSemantics {}, style = EfType.uiStrong)
        BoxField(s.apiTokenField, token, { token = it }, hidden = true, keyboard = KeyboardType.Password)
    }
}

/** The phone wired to one giant spreadsheet; the wire is broken while nothing is connected. */
@Composable
private fun SheetsPicture(linked: Boolean) {
    val s = LocalStrings.current
    val ink = Ef.colors.text
    Box(Modifier.efBleed().fillMaxWidth().heightIn(min = 258.dp).clipToBounds().efSlab(.63f, .51f)) {
        Icon(SHEET, null, Modifier.align(Alignment.TopEnd).offset(46.dp, 6.dp).size(196.dp), EfFill.ink)
        Row(Modifier.padding(start = 16.dp, top = 20.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(PHONE, null, Modifier.size(46.dp), ink)
            Spacer(Modifier.size(92.dp, 6.dp).drawBehind {
                val dot = 3.dp.toPx()
                val y = size.height / 2
                drawCircle(ink, dot, Offset(dot, y))
                drawCircle(ink, dot, Offset(size.width - dot, y))
                val dashes = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                fun wire(from: Float, to: Float) = drawLine(ink, Offset(from, y), Offset(to, y), 2.dp.toPx(), pathEffect = dashes)
                if (linked) wire(8.dp.toPx(), size.width - 8.dp.toPx()) else { wire(8.dp.toPx(), size.width * .32f); wire(size.width * .7f, size.width - 8.dp.toPx()) }
            })
        }
        // Clear of the slab, whose foot begins at 51%.
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(.5f).padding(start = 16.dp, top = 84.dp, bottom = 18.dp), Arrangement.spacedBy(4.dp)) {
            Text(connectionState(linked, s), style = EfType.heading)
            Text(if (linked) s.sheetsConnectedHint else s.sheetsDisconnectedHint.substringAfter(". "), color = Ef.colors.textMuted, style = EfType.ui)
        }
    }
}

internal fun connectionState(linked: Boolean, s: AppStrings) = if (linked) s.pick("Đã kết nối", "Connected") else s.pick("Chưa kết nối", "Not connected")

private fun picture(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(addPathNodes(path), PathFillType.EvenOdd, fill = SolidColor(Color.Black)).build()

private val PHONE by lazy { picture("device", "M5.500 1h13v22h-13V1zm2.500 3v13.500h8V4H8zm2.700 15.200v1.600h2.600v-1.600h-2.600z") }
private val SHEET by lazy {
    picture("sheet", "M3 1.500h18v21H3v-21zM5.500 8v3.200h5V8h-5zm7.200 0v3.200h5.800V8h-5.800zm-7.200 5v3.200h5V13h-5zm7.200 0v3.200h5.800V13h-5.800zm-7.200 5v2.200h5V18h-5zm7.200 0v2.200h5.800V18h-5.800z")
}
