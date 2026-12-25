package vn.qltc.sokysu.khoi

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.Typography
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Currency
import kotlin.math.roundToInt
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.currenciesByUse
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.nowTime
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.suggestIncomeCategory
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.khoi.ef.BASELINE_DROP
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfDay
import vn.qltc.sokysu.khoi.ef.EfDays
import vn.qltc.sokysu.khoi.ef.EfDialog
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFont
import vn.qltc.sokysu.khoi.ef.EfFooter
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfKeypad
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfPill
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.drawGrid
import vn.qltc.sokysu.khoi.ef.drawRim
import vn.qltc.sokysu.khoi.ef.drawSlab
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efFocusRing
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efMethodIcon
import vn.qltc.sokysu.khoi.ef.efStyle
import vn.qltc.sokysu.khoi.ef.gridPoints
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.nudge
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalCategories
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.formWork

private enum class Choosing { PAYMENT, MOMENT, CURRENCY }

/** Amount, tap a category, save. Everything else is guessed from earlier entries and stays editable. */
@Composable
fun QuickAdd(
    model: LedgerModel, state: Snapshot, date: String, today: LocalDate, template: Entry?,
    addCard: () -> Unit, close: () -> Unit, details: (Entry) -> Unit, saved: (Entry) -> Unit,
    startKind: Kind = Kind.EXPENSE, guided: Boolean = false, startCategory: String = "",
) {
    val s = LocalStrings.current
    val currencies = remember(state.cards, state.activeEntries) {
        (currenciesByUse(state.activeEntries, today) + state.cards.map { it.currency }).ifEmpty { listOf(model.guide.currency ?: defaultCurrency) }.distinct()
    }
    fun latest(kind: Kind) = state.activeEntries.firstOrNull { it.effectiveKind == kind }
    fun methodOf(entry: Entry) = resolveCard(entry, state.cards)?.id ?: payMethod(entry)?.id
    val last = remember { template ?: latest(startKind) ?: latest(Kind.EXPENSE) }
    var kind by rememberSaveable { mutableStateOf(startKind) }
    val incoming = kind == Kind.INCOME
    var method by rememberSaveable { mutableStateOf(last?.let(::methodOf) ?: model.guide.method ?: CASH) }
    var currency by rememberSaveable { mutableStateOf(last?.currency ?: model.guide.currency ?: currencies.first()) }
    /** Empty means "now", read when saving rather than when the screen was opened. */
    var moment by rememberSaveable { mutableStateOf(if (date == today.toString()) "" else "${date}T${nowTime()}") }
    // Only read inside lambdas here: a key press redraws the number and the save button, not the whole screen.
    var amount by rememberSaveable { mutableStateOf(template?.let { typedAmount(it.amount, it.currency) }.orEmpty()) }
    val typed by remember { derivedStateOf { amount.isNotEmpty() } }
    var merchant by rememberSaveable { mutableStateOf(template?.merchant.orEmpty()) }
    var chosen by rememberSaveable { mutableStateOf(template?.category ?: startCategory) }
    var choosing by rememberSaveable { mutableStateOf<Choosing?>(null) }
    val card = state.cards.firstOrNull { it.id == method }
    val category = chosen.ifEmpty {
        remember(merchant, state.activeEntries, kind) {
            if (incoming) suggestIncomeCategory(merchant, state.activeEntries) else suggestCategory(merchant, state.activeEntries)
        }
    }
    val work = formWork()
    val focus = LocalFocusManager.current

    fun useCurrency(unit: String) {
        // Two decimals typed for euros mean nothing in đồng.
        if (fractionDigits(unit) < fractionDigits(currency)) amount = amount.substringBefore(',')
        currency = unit
    }
    fun turn(next: Kind) {
        if (next == kind) return
        kind = next
        chosen = ""
        // Salaries rarely arrive the way coffee is paid, so each direction remembers its own method.
        latest(next)?.takeIf { it.currency == currency }?.let(::methodOf)?.let { method = it }
    }
    fun draft(): Entry {
        val at = if (moment.isEmpty()) LocalDateTime.now() else LocalDateTime.parse(moment)
        val value = amount.trimEnd(',').ifEmpty { "0" }
        return Entry(
            id = work.id, date = at.toLocalDate().toString(), time = at.format(clock), amount = parseMoney(value, currency), currency = currency,
            merchant = merchant.trim().ifBlank {
                if (category != OTHER) s.categoryLabel(category) else if (incoming) s.kindTitle(kind) else s.pick("Khoản chi", "Expense")
            },
            cardId = method, cardName = card?.name ?: PayMethod.of(method)?.storedName.orEmpty(), category = category, kind = kind.name,
        )
    }

    Overlay({ if (!work.busy) close() }) {
        EfHeader(s.pick("Ghi nhanh", "Quick entry"), leading = { EfHeaderButton(EfIcons.Close, s.close, { if (!work.busy) close() }) }, below = 0.dp) {
            HeaderLink(s.pick("Chi tiết", "Details")) { work.submit { details(draft()) } }
        }
        UnderHero(
            96.dp, Modifier.weight(1f),
            hero = { AmountHero({ amount }, currency, kind, ::turn) { choosing = Choosing.CURRENCY } },
        ) {
            val preview = runCatching { parseMoney(amount.trimEnd(','), currency) }.getOrNull()
            if (preview != null && preview > 0) dualMoneyText(preview, currency, state.exchange)?.let {
                Text(it, Modifier.padding(horizontal = EfSpace.gutter), color = Ef.colors.textMuted, style = EfType.ui)
            }
            if (guided || !state.demo) Box(Modifier.padding(horizontal = EfSpace.gutter).gapAbove(10.dp)) { QuickHint(model.guide, guided, typed) }
            Column(Modifier.padding(horizontal = EfSpace.gutter).padding(top = 10.dp), Arrangement.spacedBy(EfSpace.bars)) {
                MerchantField(merchant, if (incoming) s.pick("Từ đâu?", "From where?") else s.pick("Ở đâu?", "Where?")) { merchant = it }
                val paid = card?.name ?: PayMethod.of(method)?.let(s::methodLabel).orEmpty()
                val at = moment.ifEmpty { null }?.let(LocalDateTime::parse)
                val time = at?.let(::exact) ?: s.pick("Bây giờ", "Now")
                Slots(paid, time) {
                    Tile(
                        paid, Modifier.semantics { contentDescription = "${s.paymentTitle(incoming)}: $paid" }, methodSign(method), tail = EfIcons.CaretDown,
                        role = Role.DropdownList, height = SLOT,
                    ) { choosing = Choosing.PAYMENT }
                    Tile(
                        time, Modifier.semantics { contentDescription = s.pick("Lúc nào", "When") + ": $time" }, EfIcons.Clock, tail = EfIcons.CaretDown,
                        role = Role.DropdownList, height = SLOT, lines = 1,
                    ) { choosing = Choosing.MOMENT }
                }
                Spacer(Modifier)
                CategoryGrid(category, LocalCategories.current.options(incoming)) { chosen = it; focus.clearFocus() }
            }
        }
        if (work.error.isNotBlank()) EfAlert(work.error, EfMood.Danger, Modifier.padding(horizontal = EfSpace.gutter).padding(top = 10.dp))
        Box(Modifier.behindKeyboard().padding(horizontal = EfSpace.gutter, vertical = 12.dp)) {
            Keypad(currency) { amount = typeAmount(amount, it, currency) }
        }
        SaveBar({ amount }, currency, work.busy) {
            work.submit {
                val entry = draft()
                model.edit { save(entry, cardUpdated = true) }
                saved(entry)
            }
        }
    }

    when (choosing) {
        Choosing.PAYMENT -> PaymentSheet(
            s.paymentTitle(incoming), state.cards, method, currency, { choosing = null; addCard() }, { choosing = null },
        ) { id, _ ->
            method = id
            choosing = null
        }
        Choosing.MOMENT -> MomentSheet(moment.ifEmpty { null }?.let(LocalDateTime::parse), { choosing = null }) {
            moment = it?.toString().orEmpty()
            choosing = null
        }
        Choosing.CURRENCY -> CurrencySheet(currency, currencyChoices(currencies), { choosing = null }) {
            useCurrency(it)
            choosing = null
        }
        null -> Unit
    }
}

private val clock = DateTimeFormatter.ofPattern("HH:mm")
private val SLOT = 44.dp

private fun exact(at: LocalDateTime) = displayDate(at.toLocalDate().toString()).take(5) + " · " + at.format(clock)

private fun AppStrings.paymentTitle(incoming: Boolean) = if (incoming) pick("Cách nhận", "Received by") else pick("Cách trả", "Paid with")

private fun methodSign(id: String): ImageVector = PayMethod.of(id)?.let(::efMethodIcon) ?: EfIcons.CreditCard

@Composable
private fun SaveBar(amount: () -> String, currency: String, busy: Boolean, save: () -> Unit) {
    val s = LocalStrings.current
    val text = amount()
    val ready = text.any { it in '1'..'9' }
    // Written as it will stand in the ledger: "46,50" for "46,5", but "12" for "12".
    val sum = text.trimEnd(',').let { if (',' in it) it.padEnd(it.indexOf(',') + 1 + fractionDigits(currency), '0') else it }
    EfFooter {
        EfButton(
            if (ready) s.pick("Lưu", "Save") + " " + typedText(sum, currency) else s.pick("Nhập số tiền", "Enter an amount"),
            save, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, enabled = ready, busy = busy,
        )
    }
}

/** A word with an arrow at the end of a header, for a way on that needs its name. */
@Composable
private fun HeaderLink(text: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = if (pressed) Ef.colors.textMuted else Ef.colors.text
    // The header moves its buttons 6 dp out for the sake of their round targets; a word has none.
    Row(
        Modifier.heightIn(min = EfSpace.touch).clickable(source, null, role = Role.Button, onClick = onClick).efFocusRing(source, inside = true).padding(start = 8.dp, end = 6.dp),
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        Text(text, color = ink, style = EfType.ui, maxLines = 1)
        Icon(EfIcons.ChevronRight, null, Modifier.size(14.dp), ink)
    }
}

/**
 * [hero] takes the height that [body] leaves, never less than [least] nor more than [most]. When even that is too much, the
 * body scrolls below it. The body stands at the foot, near the thumb.
 */
@Composable
internal fun UnderHero(
    least: Dp, modifier: Modifier = Modifier, most: Dp = Dp.Infinity, hero: @Composable () -> Unit, body: @Composable ColumnScope.() -> Unit,
) = Layout(
    content = {
        Box(propagateMinConstraints = true) { hero() }
        Column(Modifier.verticalScroll(rememberScrollState()), content = body)
    },
    modifier = modifier,
) { (top, rest), constraints ->
    val whole = constraints.maxHeight
    val below = rest.measure(Constraints(constraints.maxWidth, constraints.maxWidth, 0, (whole - least.roundToPx()).coerceAtLeast(0)))
    val limit = if (most == Dp.Infinity) whole else most.roundToPx()
    val above = top.measure(Constraints.fixed(constraints.maxWidth, (whole - below.height).coerceIn(0, limit)))
    layout(constraints.maxWidth, whole) {
        above.place(0, 0)
        below.place(0, whole - below.height)
    }
}

/** Space above something that may turn out to be nothing at all. */
private fun Modifier.gapAbove(gap: Dp) = layout { measurable, constraints ->
    val box = measurable.measure(constraints)
    val space = if (box.height == 0) 0 else gap.roundToPx()
    layout(box.width, box.height + space) { box.place(0, space) }
}

/** Gives its room to the system keyboard as that slides over it, so nothing above has to move. */
@Composable
internal fun Modifier.behindKeyboard(): Modifier {
    val keyboard = WindowInsets.ime
    val bar = WindowInsets.navigationBars
    return clipToBounds().layout { measurable, constraints ->
        val keys = measurable.measure(constraints)
        val covered = (keyboard.getBottom(this) - bar.getBottom(this)).coerceAtLeast(0)
        layout(keys.width, (keys.height - covered).coerceAtLeast(0)) { keys.place(0, 0) }
    }
}

/**
 * The amount being typed on its half of the screen, the currency on the other. Yellow lies under the currency for money going
 * out and under the amount for money coming in. The edge between them follows the length of the number.
 */
@Composable
private fun AmountHero(amount: () -> String, currency: String, kind: Kind, turn: (Kind) -> Unit, change: () -> Unit) {
    val colors = Ef.colors
    val incoming = kind == Kind.INCOME
    val density = LocalDensity.current
    var slab by remember { mutableStateOf(emptyList<Offset>()) }
    // The number is large as it is; growing the words beside it as well would push it off the screen.
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
        Layout(
            content = {
                val ink = if (incoming) EfFill.ink else colors.text
                TypedNumber(amount(), currency, ink = ink, caret = if (incoming) EfFill.ink else EfFill.slab, modifier = Modifier.nudge(amount()))
                Directions(kind, turn)
                CurrencyCorner(currency, if (incoming) colors.text else EfFill.ink, change)
            },
            modifier = Modifier.drawWithCache {
                val shape = Path().apply { slab.forEachIndexed { i, at -> if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y) }; close() }
                val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f))
                onDrawBehind { drawSlab(shape, hatch) }
            },
        ) { (number, words, corner), constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val turnBar = words.measure(Constraints())
            val unit = corner.measure(Constraints(maxWidth = width / 2))
            val left = 24.dp.roundToPx()
            val unitLeft = width - unit.width
            val unitTop = height - unit.height
            val foot = 8.dp.roundToPx() + turnBar.height
            // With enough height, money coming in fills the slab and only the corner is cut off for the currency.
            val filled = incoming && height >= 250.dp.toPx()
            val margin = if (filled) 0 else minOf(22.dp.roundToPx(), height / 10)
            val room = (height - margin - foot - 10.dp.roundToPx()).coerceAtLeast(1)
            // Next to the currency the number may use the full height but only the width up to it. Further up the edge leans
            // away, which leaves more width: whichever makes the number larger.
            val probe = 40.dp.roundToPx()
            val ratio = number.maxIntrinsicWidth(probe).toFloat() / probe
            val free = unitLeft - left - 22.dp.toPx()
            val high = unitTop - margin - 6.dp.toPx()
            val above = minOf(room.toFloat(), high, if (filled) (width - 92.dp.toPx()) / ratio else minOf((free + LEAN * high) / (ratio + LEAN), width * .745f / ratio))
            val best = if (filled) above else maxOf(above, minOf(room.toFloat(), free / ratio))
            val digits = number.measure(Constraints(turnBar.width, (width - left).coerceAtLeast(turnBar.width), 0, maxOf(best, 1f).roundToInt()))
            val numberTop = if (filled) (height - digits.height - foot) / 2 else margin
            val wordsTop = numberTop + digits.height + 8.dp.roundToPx()
            slab = if (filled) {
                val low = width * .56f
                val edge = unitLeft - 8.dp.toPx()
                val side = (height + (unitTop - height) / (edge - low) * (width - low)).coerceIn(0f, height.toFloat())
                listOf(Offset.Zero, Offset(width.toFloat(), 0f), Offset(width.toFloat(), side), Offset(low, height.toFloat()), Offset(0f, height.toFloat()))
            } else {
                val (from, to) = slant(
                    width.toFloat(), height.toFloat(), left + digits.width + 34.dp.toPx(),
                    listOf(
                        Offset(left + digits.width + 14.dp.toPx(), numberTop + digits.height + 6.dp.toPx()),
                        Offset(left + turnBar.width + 8.dp.toPx(), (wordsTop + turnBar.height).toFloat()),
                    ),
                    Offset(unitLeft - 8.dp.toPx(), unitTop.toFloat()),
                )
                val far = if (incoming) 0f else width.toFloat()
                listOf(Offset(from, 0f), Offset(far, 0f), Offset(far, height.toFloat()), Offset(to, height.toFloat()))
            }
            layout(width, height) {
                digits.place(left, numberTop)
                turnBar.place(left, wordsTop)
                unit.place(unitLeft, unitTop)
            }
        }
    }
}

/** How far the edge may lean: dp to the side for each dp down. Any flatter and the slab turns into a wedge. */
private const val LEAN = 1.6f

/** Where a slanted edge starts at the top and ends at the foot so that [before] stay left of it and [after] right of it. */
private fun slant(width: Float, height: Float, wish: Float, before: List<Offset>, after: Offset): Pair<Float, Float> {
    val from = wish.coerceIn(width * .74f, width * .97f)
    var fall = (minOf(width * .62f, from - width * .22f) - from) / height
    for (point in before) {
        val turn = (after.x - point.x) / (after.y - point.y)
        fall = if (point.y < after.y) minOf(fall, turn) else if (point.y > after.y) maxOf(fall, turn) else fall
    }
    fall = minOf(fall, 0f)
    val most = after.x - fall * after.y
    val top = from.coerceIn(minOf(before.maxOf { it.x - fall * it.y }, most), most)
    return top to top + fall * height
}

@Composable
private fun Directions(kind: Kind, turn: (Kind) -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val incoming = kind == Kind.INCOME
    val rim = if (incoming) EfFill.ink else colors.textMuted
    val ways = listOf(Triple(Kind.EXPENSE, s.pick("Tiền ra", "Money out"), EfIcons.ArrowUp), Triple(Kind.INCOME, s.kindTitle(Kind.INCOME), EfIcons.ArrowDown))
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val names = remember(s, density) { with(density) { ways.sumOf { measurer.measure(it.second.uppercase(), DIRECTION, softWrap = false).size.width }.toDp() } }
    // The arrows only underline the words. They go when there is no room for them beside the currency.
    val arrows = names + 236.dp <= LocalConfiguration.current.screenWidthDp.dp
    Row(Modifier.selectableGroup()) {
        ways.forEach { (way, name, icon) ->
            val on = way == kind
            val ink = when { on && incoming -> LIME; on -> colors.canvas; incoming -> EfFill.ink; else -> colors.text }
            Row(
                Modifier.height(32.dp).selectable(on, role = Role.Tab) { turn(way) }.semantics { contentDescription = name }.drawBehind {
                    if (on) drawRect(if (incoming) EfFill.ink else colors.text) else drawRim(rim, 0f)
                }.padding(start = 10.dp, end = if (arrows) 12.dp else 10.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                if (arrows) Icon(icon, null, Modifier.size(13.dp), ink)
                Text(name.uppercase(), color = ink, style = DIRECTION, maxLines = 1)
            }
        }
    }
}

private val DIRECTION = efStyle(13, 20, FontWeight.Medium, .05.em)
/** Money coming in, on black. */
private val LIME = Color(0xFFB4D744)

@Composable
private fun CurrencyCorner(currency: String, ink: Color, change: () -> Unit) {
    val s = LocalStrings.current
    Column(
        Modifier.clickable(null, null, role = Role.DropdownList, onClick = change)
            .clearAndSetSemantics { contentDescription = s.changeCurrency(currency) }.padding(end = EfSpace.gutter, bottom = 12.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(s.pick("Loại tiền", "Currency"), color = ink, style = EfType.ui, maxLines = 1)
        Row(Modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(currency, color = ink, style = EfType.figure, maxLines = 1)
            Icon(EfIcons.CaretDown, null, Modifier.size(14.dp), ink)
        }
    }
}

private fun AppStrings.changeCurrency(currency: String) = pick("Đổi loại tiền, đang là $currency", "Change currency, now $currency")

/**
 * An amount while it is typed: digits as large as [size] and the space allow, a caret behind the last one. Decimals, the
 * currency and the last group of a long whole amount are set small. Faint until there is something to save.
 */
@Composable
internal fun TypedNumber(
    amount: String, currency: String, modifier: Modifier = Modifier, size: Dp = 104.dp, ink: Color = Ef.colors.text, caret: Color = EfFill.slab,
) {
    val rim = Ef.colors.controlRim
    val measurer = rememberTextMeasurer(cacheSize = 16)
    var face by remember { mutableStateOf<TypedFace?>(null) }
    val spoken = typedText(amount, currency)
    val strength = if (amount.any { it in '1'..'9' }) 1f else .45f
    Layout(
        modifier.clearAndSetSemantics { contentDescription = spoken }.drawBehind {
            val now = face ?: return@drawBehind
            translate(-8.dp.toPx(), -6.dp.toPx()) { drawGrid(now.dots, ink.copy(alpha = .13f), now.plate) }
            now.draw(this, ink.copy(alpha = strength), caret, rim)
        },
    ) { _, constraints ->
        // A comma among the large digits hangs a fifth of their size below them.
        val tall = if (',' in typedParts(spoken, currency).first) 1f else .8f
        val wanted = if (constraints.hasBoundedHeight) minOf(size.toPx(), constraints.maxHeight / tall) else size.toPx()
        var next = TypedFace.measure(spoken, currency, wanted, measurer, this)
        if (constraints.hasBoundedWidth && next.width > constraints.maxWidth)
            next = TypedFace.measure(spoken, currency, wanted * constraints.maxWidth / next.width * .99f, measurer, this)
        val width = next.width.roundToInt().coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (next.digit * tall).roundToInt()
        next.plate = Size(width + 16.dp.toPx(), height + 12.dp.toPx())
        next.dots = gridPoints(next.plate)
        // Placing happens for real layouts only, never while the parent is just asking how wide this would be.
        layout(width, height) { face = next }
    }
}

/** What [typedText] wrote, cut into large digits, small digits and the currency behind its no-break space. */
internal fun typedParts(text: String, currency: String): Triple<String, String, String> {
    val typed = text.substringBeforeLast('\u00a0')
    val whole = typed.substringBefore(NumberStyle.current.decimal)
    // "1.250.000" would leave no room for large digits, so the last group joins the small ones.
    val large = if (fractionDigits(currency) == 0 && whole.length > 5) whole.length - 4 else whole.length
    return Triple(typed.take(large), typed.drop(large), text.substringAfterLast('\u00a0'))
}

private class TypedFace(val main: TextLayoutResult, val rest: TextLayoutResult?, val unit: TextLayoutResult, val digit: Float, val line: Float) {
    val small = digit * .42f
    private val caretLeft = main.size.width + small * .16f + (rest?.size?.width ?: 0)
    val width = caretLeft + line + small * .1f + unit.size.width
    var plate = Size.Zero
    var dots = emptyList<Offset>()

    fun draw(scope: DrawScope, ink: Color, caret: Color, rim: Color) = with(scope) {
        val baseline = small * (.5f + BASELINE_DROP)
        drawText(main, ink, Offset(digit * .025f, digit * (.4f + BASELINE_DROP) - main.firstBaseline))
        rest?.let { drawText(it, ink, Offset(main.size.width + small * .07f, baseline - it.firstBaseline)) }
        val bar = Size(line, small * .84f)
        val edge = 1.dp.toPx()
        if (rim.alpha > 0f && caret != EfFill.ink) drawRect(rim, Offset(caretLeft - edge, small * .06f - edge), Size(bar.width + 2 * edge, bar.height + 2 * edge))
        drawRect(caret, Offset(caretLeft, small * .06f), bar)
        drawText(unit, ink, Offset(caretLeft + line + small * .11f, baseline - unit.firstBaseline))
    }

    companion object {
        fun measure(text: String, currency: String, size: Float, measurer: TextMeasurer, density: Density): TypedFace {
            val (large, small, unit) = typedParts(text, currency)
            fun set(part: String, px: Float, spacing: Float) = measurer.measure(
                part, with(density) { TextStyle(fontFamily = EfFont, fontWeight = FontWeight.Black, fontSize = px.toSp(), letterSpacing = spacing.em).tabular() },
                softWrap = false, maxLines = 1,
            )
            return TypedFace(
                set(large, size, -.05f), if (small.isEmpty()) null else set(small, size * .42f, -.02f), set(unit, size * .42f, -.02f),
                size, with(density) { 3.dp.toPx() },
            )
        }
    }
}

/** Face of a one-line bar whose head cell is [head] wide; the kit's own bars keep theirs to themselves. */
@Composable
private fun Modifier.barFace(head: Dp, selected: Boolean = false, pressed: Boolean = false): Modifier {
    val colors = Ef.colors
    return drawBehind {
        if (selected) drawRect(colors.selected) else if (pressed) drawRect(colors.barPress) else drawRect(colors.bar)
        if (!selected) drawRim(colors.barRim, 0f)
        val cell = Size(head.toPx(), size.height)
        drawRect(if (selected) EfFill.accent else colors.barLead, size = cell)
        if (selected) {
            val dp = 1.dp.toPx()
            drawRect(colors.controlRim, size = Size(cell.width, dp))
            drawRect(colors.controlRim, Offset(0f, cell.height - dp), Size(cell.width, dp))
            drawRect(colors.controlRim, size = Size(dp, cell.height))
            drawRect(colors.controlRim, Offset(cell.width - dp, 0f), Size(dp, cell.height))
        }
    }
}

/**
 * A bar for tight places, usually half a screen wide: smaller margins than [EfBar] and a name that may take [lines] lines.
 * [wide] gives it the proportions of a full bar.
 */
@Composable
internal fun Tile(
    title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, lead: String? = null, note: String? = null, amount: String? = null,
    tail: ImageVector? = null, selected: Boolean = false, wide: Boolean = false, role: Role = Role.Button, height: Dp = 48.dp, lines: Int = 2,
    onClick: (() -> Unit)? = null,
) = TileFrame(title, modifier, icon, lead, selected, wide, role, height, lines, onClick = onClick) {
    val colors = Ef.colors
    val quiet = if (selected) colors.selectedText else colors.textMuted
    note?.let { Text(it, Modifier.padding(end = 12.dp), color = quiet, style = if (selected) EfType.uiStrong else EfType.ui, maxLines = 1) }
    amount?.let { Text(it, Modifier.padding(end = 12.dp), color = if (selected) colors.selectedText else colors.text, style = EfType.barStrong.tabular(), maxLines = 1) }
    tail?.let { Icon(it, null, Modifier.padding(end = 10.dp).size(12.dp), quiet) }
}

/** A [Tile] with anything at its [end]. */
@Composable
internal fun TileFrame(
    title: String, modifier: Modifier, icon: ImageVector?, lead: String?, selected: Boolean = false, wide: Boolean = false, role: Role = Role.Button,
    height: Dp = 48.dp, lines: Int = 2, muted: Boolean = false, onClick: (() -> Unit)?, end: @Composable () -> Unit,
) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val head = if (wide) 46.dp else 40.dp
    val touch = when {
        onClick == null -> Modifier.semantics(mergeDescendants = true) {}
        role == Role.RadioButton -> Modifier.selectable(selected, source, null, role = role, onClick = onClick)
        else -> Modifier.clickable(source, null, role = role, onClick = onClick)
    }
    Row(
        touch.then(modifier).fillMaxWidth().heightIn(min = height).barFace(head, selected, pressed).efFocusRing(source, inside = true),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(head), Alignment.Center) {
            val sign = if (selected) EfFill.ink else colors.text
            if (icon != null) Icon(icon, null, Modifier.size(22.dp), sign)
            else if (lead != null) Fitted(listOf(lead), head - 8.dp) { Text(lead, color = sign, style = EfType.uiStrong.tabular(), maxLines = 1, softWrap = false) }
        }
        Text(
            title, Modifier.weight(1f).padding(start = if (wide) 14.dp else 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
            color = if (selected) colors.selectedText else if (muted) colors.textMuted else colors.text, style = EfType.bar, maxLines = lines, overflow = TextOverflow.Ellipsis,
        )
        end()
    }
}

/** Two to a row, 5 dp apart and equally tall; the odd one out gets a whole row. */
@Composable
internal fun <T> Pairs(items: List<T>, modifier: Modifier = Modifier, cell: @Composable (T, Modifier) -> Unit) =
    Column(modifier, Arrangement.spacedBy(EfSpace.bars)) {
        items.chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(EfSpace.bars)) { pair.forEach { cell(it, Modifier.weight(1f).fillMaxHeight()) } }
        }
    }

/** Payment and time side by side, in halves as long as both fit. The longer one takes what the other can spare; the time is never cut. */
@Composable
private fun Slots(payment: String, time: String, content: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    // Enlarged words give way, at most down to their normal size, before one breaks in two. A box has 76 dp of sign, margins and arrow.
    val scale = with(density) {
        val words = measurer.measure(payment + time, EfType.bar, softWrap = false, maxLines = 1).size.width
        val now = EfType.bar.fontSize.toPx() / (EfType.bar.fontSize.value * this.density)
        (now * .98f * (maxWidth - EfSpace.bars - 152.dp).toPx() / words).takeIf { it < now }?.let { minOf(now, maxOf(it, 1f)) }
    }
    CompositionLocalProvider(LocalDensity provides if (scale == null) density else Density(density.density, scale)) {
        Layout(content) { (start, end), constraints ->
            val gap = EfSpace.bars.roundToPx()
            val half = (constraints.maxWidth - gap) / 2
            val needed = end.maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(constraints.maxWidth * 5 / 8)
            val left = constraints.maxWidth - gap - start.maxIntrinsicWidth(Constraints.Infinity)
            val second = if (left < half) maxOf(left, needed) else maxOf(half, needed)
            val first = constraints.maxWidth - gap - second
            // A name too long for its share takes a second line, and both boxes grow together.
            val height = maxOf(start.minIntrinsicHeight(first), end.minIntrinsicHeight(second))
            val right = end.measure(Constraints(second, second, height))
            val box = start.measure(Constraints(first, first, height))
            layout(constraints.maxWidth, maxOf(box.height, right.height)) {
                box.place(0, 0)
                right.place(constraints.maxWidth - second, 0)
            }
        }
    }
}

/** Where the money went or came from, or what it is for: typed right on the bar. [needed] drops the word that says it may stay empty. */
@Composable
internal fun MerchantField(value: String, question: String, icon: ImageVector = EfIcons.Pin, needed: Boolean = false, change: (String) -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val focus = LocalFocusManager.current
    val optional = s.pick("Không bắt buộc", "Optional")
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    BasicTextField(
        value, change, Modifier.fillMaxWidth().semantics { contentDescription = if (needed) question else "$question $optional" },
        singleLine = true, textStyle = EfType.bar.copy(color = colors.text), cursorBrush = SolidColor(if (colors.dark) EfFill.accent else EfFill.ink),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { focus.clearFocus() }, interactionSource = source,
        decorationBox = { field ->
            Row(Modifier.heightIn(min = SLOT).barFace(46.dp).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(46.dp), Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), colors.text) }
                Box(Modifier.weight(1f).padding(start = 14.dp, end = 12.dp)) {
                    // A field shows whatever part it was scrolled to; at rest the start of a long name says more.
                    if (value.isEmpty()) Text(question, Modifier.clearAndSetSemantics {}, color = colors.textMuted, style = EfType.bar, maxLines = 1)
                    else if (!focused) Text(value, Modifier.clearAndSetSemantics {}, color = colors.text, style = EfType.bar, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.alpha(if (focused) 1f else 0f)) { field() }
                }
                if (value.isEmpty() && !needed) Text(optional, Modifier.clearAndSetSemantics {}, color = colors.textMuted, style = EfType.ui, maxLines = 1)
                else Icon(EfIcons.Edit, null, Modifier.size(16.dp), colors.textMuted)
            }
        },
    )
}

/** Own cards first, then the ways that need none. One press picks and closes; [pick] also gets the currency of a card. */
@Composable
private fun PaymentSheet(
    title: String, cards: List<WalletCard>, method: String, currency: String, add: () -> Unit, close: () -> Unit, pick: (String, String?) -> Unit,
) {
    val s = LocalStrings.current
    EfSheet(title, close) {
        EfSection(s.tabCards, action = s.addCard, actionIcon = EfIcons.Plus, onAction = add, above = 0.dp)
        Column(Modifier.selectableGroup(), Arrangement.spacedBy(EfSpace.bars)) {
            cards.forEach { card ->
                val on = card.id == method
                EfBar(
                    card.name, icon = EfIcons.CreditCard, note = card.currency.takeIf { it != currency }, selected = on, tail = EfIcons.Check.takeIf { on },
                    role = Role.RadioButton, onClick = { pick(card.id, card.currency) },
                )
            }
        }
        EfSection(s.pick("Cách khác", "Other ways"), above = if (cards.isEmpty()) 12.dp else 22.dp)
        Pairs(PayMethod.entries, Modifier.selectableGroup()) { option, cell ->
            Tile(s.methodLabel(option), cell, efMethodIcon(option), selected = option.id == method, role = Role.RadioButton) { pick(option.id, null) }
        }
    }
}

private enum class Asking { DAY, TIME }

/** "Now" and "yesterday" are one press, as most forgotten entries are from then. Any other time is put together below and confirmed. */
@Composable
private fun MomentSheet(moment: LocalDateTime?, close: () -> Unit, change: (LocalDateTime?) -> Unit) {
    val s = LocalStrings.current
    val now = remember { LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES) }
    val today = now.toLocalDate()
    val yesterday = today.minusDays(1)
    var at by remember { mutableStateOf(moment) }
    var asking by remember { mutableStateOf<Asking?>(null) }
    val shown = at ?: now
    EfSheet(s.pick("Lúc nào", "When"), close) {
        Row(Modifier.selectableGroup(), Arrangement.spacedBy(EfSpace.bars)) {
            Tile(s.pick("Bây giờ", "Now"), Modifier.weight(1f), EfIcons.Clock, selected = at == null, role = Role.RadioButton) { change(null) }
            Tile(s.pick("Hôm qua", "Yesterday"), Modifier.weight(1f), EfIcons.Calendar, selected = at?.toLocalDate() == yesterday, role = Role.RadioButton) {
                change(yesterday.atTime(LocalTime.now().truncatedTo(ChronoUnit.MINUTES)))
            }
        }
        EfSection(s.pick("Lúc khác", "Other time"), action = s.pick("Ngày khác", "Other day"), actionIcon = EfIcons.Calendar, onAction = { asking = Asking.DAY })
        val week = remember(today) { (6L downTo 0).map(today::minusDays) }
        EfDays(week.map { day ->
            EfDay(s.shortWeekday(day.dayOfWeek), "${day.dayOfMonth}", foot = s.shortMonth(day), current = day == at?.toLocalDate())
        }) { at = week[it].atTime(shown.toLocalTime()) }
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 22.dp, bottom = 18.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
            val label = at?.toLocalDate()?.let { day -> s.weekday(day) + " " + displayDate(day.toString()).let { if (day.year == today.year) it.take(5) else it } }
            EfNumber(shown.format(clock), (label ?: s.pick("Bây giờ", "Now")).uppercase(), size = 64.dp)
            EfPill(s.pick("Đổi giờ", "Change time"), s.pick("Đổi giờ, đang là", "Change time, now") + " " + shown.format(clock), { asking = Asking.TIME })
        }
        EfButton(s.pick("Dùng lúc này", "Use this time"), { change(at) }, Modifier.fillMaxWidth(), EfIcons.Check)
    }
    when (asking) {
        Asking.DAY -> PickDate(shown.toLocalDate(), today, { asking = null }) { at = it.atTime(shown.toLocalTime()); asking = null }
        Asking.TIME -> PickTime(shown.toLocalTime(), { asking = null }) { at = shown.toLocalDate().atTime(it); asking = null }
        null -> Unit
    }
}

private fun AppStrings.shortMonth(day: LocalDate) = pick("Th ${day.monthValue}", day.format(DateTimeFormatter.ofPattern("MMM", dateLocale)))
private fun AppStrings.weekday(day: LocalDate) = day.format(DateTimeFormatter.ofPattern("EEEE", dateLocale))

/** The system calendar in the kit's dialog, with days after [latest] switched off. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickDate(start: LocalDate, latest: LocalDate, close: () -> Unit, pick: (LocalDate) -> Unit) {
    val s = LocalStrings.current
    val state = remember {
        DatePickerState(
            s.dateLocale, start.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), yearRange = minOf(2000, start.year)..latest.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcDay(utcTimeMillis) <= latest
                override fun isSelectableYear(year: Int) = year <= latest.year
            },
        )
    }
    MaterialTheme(typography = PICKER) {
        EfDialog(
            s.pick("Chọn ngày", "Choose a day"), close, dark = Ef.colors.dark, flush = true,
            actions = {
                EfButton(s.close, close, icon = EfIcons.Close, tone = EfTone.Tertiary, line = false)
                EfButton(
                    s.pick("Dùng ngày này", "Use this day"), { state.selectedDateMillis?.let { pick(utcDay(it)) } }, Modifier.weight(1f), EfIcons.Check,
                    enabled = state.selectedDateMillis != null,
                )
            },
        ) {
            // Month names and the first day of the week follow the phone's language here, unless told otherwise.
            val here = LocalConfiguration.current
            val inOurs = remember(here, s) { Configuration(here).apply { setLocale(s.dateLocale) } }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Seven days need 360 dp. A narrower dialog shows the whole calendar smaller, or the last day would be cut off.
                val density = LocalDensity.current
                val part = (maxWidth / 360.dp).coerceAtMost(1f)
                CompositionLocalProvider(LocalConfiguration provides inOurs, LocalDensity provides if (part == 1f) density else Density(density.density * part, density.fontScale)) {
                    DatePicker(state, title = null, headline = null, showModeToggle = false, colors = DatePickerDefaults.colors(containerColor = Color.Transparent))
                }
            }
        }
    }
}

private fun utcDay(utc: Long): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(utc, 86_400_000L))

/** A clock face, or two fields to type in while an accessibility service is on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickTime(start: LocalTime, close: () -> Unit, pick: (LocalTime) -> Unit) {
    val s = LocalStrings.current
    val state = rememberTimePickerState(start.hour, start.minute, is24Hour = true)
    val context = LocalContext.current
    // In Material 3 1.3.1 a number pressed by a service (TalkBack, Voice Access) instead of a finger sets another hour.
    val typed = remember { context.getSystemService(AccessibilityManager::class.java)?.isEnabled == true }
    MaterialTheme(typography = PICKER) {
        EfDialog(
            s.pick("Đổi giờ", "Change time"), close, dark = Ef.colors.dark,
            actions = {
                EfButton(s.close, close, icon = EfIcons.Close, tone = EfTone.Tertiary, line = false)
                EfButton(s.pick("Dùng giờ này", "Use this time"), { pick(LocalTime.of(state.hour, state.minute)) }, Modifier.weight(1f), EfIcons.Check)
            },
        ) {
            // The words inside come from the library, which would otherwise speak the phone's language.
            val ours = remember(context, s) { context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(s.dateLocale) }) }
            CompositionLocalProvider(LocalContext provides ours) {
                Modifier.align(Alignment.CenterHorizontally).let { if (typed) TimeInput(state, it) else TimePicker(state, it) }
            }
        }
    }
}

private val PICKER = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = EfFont), titleMedium = titleMedium.copy(fontFamily = EfFont),
        bodyLarge = bodyLarge.copy(fontFamily = EfFont), labelLarge = labelLarge.copy(fontFamily = EfFont),
    )
}

@Composable
internal fun CurrencySheet(currency: String, options: List<String>, close: () -> Unit, select: (String) -> Unit) {
    val s = LocalStrings.current
    EfSheet(s.pick("Loại tiền", "Currency"), close) {
        Pairs(options, Modifier.selectableGroup()) { code, cell ->
            val name = remember(code, s) { Currency.getInstance(code).getDisplayName(s.dateLocale).replaceFirstChar { it.titlecase(s.dateLocale) } }
            Tile(name, cell, lead = code, selected = code == currency, role = Role.RadioButton) { select(code) }
        }
    }
}

/** Five to a row. On narrow phones or with large text the names shrink a little first, then a column goes, so none is cut off. */
@Composable
fun CategoryGrid(selected: String, options: List<String> = LocalCategories.current.options(false), pick: (String) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val s = LocalStrings.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val choices = (options + selected).filter(String::isNotEmpty).distinct()
    val widest = remember(choices, s, density) {
        choices.maxOfOrNull { measurer.measure(s.categoryLabel(it), EfType.captionStrong, softWrap = false, maxLines = 1).size.width }?.toFloat() ?: 1f
    }
    // What a tile leaves for its name, with 4 dp on either side.
    fun cell(columns: Int) = with(density) { ((maxWidth - EfSpace.bars * (columns - 1)) / columns - 8.dp).toPx() }
    val columns = (5 downTo 3).firstOrNull { cell(it) >= widest * .74f } ?: 3
    // In pixels: Android enlarges small text more than large text, so a share of the sp size would not shrink by that share.
    val style = with(density) { EfType.captionStrong.run { copy(fontSize = (fontSize.toPx() * (cell(columns) / widest * .98f).coerceIn(.6f, 1f)).toSp()) } }
    val height = if (LocalConfiguration.current.screenHeightDp < SHORT) 58.dp else 66.dp
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(EfSpace.bars)) {
        choices.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(EfSpace.bars)) {
                row.forEach { CategoryTile(it, s.categoryLabel(it), it == selected, style, Modifier.weight(1f).height(height)) { pick(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Screens lower than this get smaller keys and category tiles, so that entry still fits without scrolling. */
private const val SHORT = 780

@Composable
private fun CategoryTile(category: String, name: String, selected: Boolean, style: TextStyle, modifier: Modifier, click: () -> Unit) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Column(
        modifier.selectable(selected, source, null, role = Role.RadioButton, onClick = click).drawBehind {
            val picture = size.height - 24.dp.toPx()
            if (selected) drawRect(colors.selected) else if (pressed) drawRect(colors.barPress) else drawRect(colors.bar)
            drawRect(if (selected) EfFill.accent else colors.barLead, size = Size(size.width, picture))
            drawRim(if (selected) colors.controlRim else colors.barRim, 0f)
        }.efFocusRing(source, inside = true),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f), Alignment.Center) { Icon(efCategoryIcon(category), null, Modifier.size(24.dp), if (selected) EfFill.ink else colors.text) }
        Box(Modifier.height(24.dp), Alignment.Center) {
            Text(name, Modifier.padding(horizontal = 4.dp), color = if (selected) colors.selectedText else colors.text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The kit's number keys with a tick under the finger, a little lower on short screens. */
@Composable
fun Keypad(currency: String, corner: String = if (fractionDigits(currency) == 0) "000" else ",", press: (String) -> Unit) {
    val height = LocalConfiguration.current.screenHeightDp
    val view = LocalView.current
    EfKeypad(
        { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); press(if (it == ".") "," else it) },
        extra = if (corner == ",") NumberStyle.current.decimal.toString() else corner,
        keyHeight = if (height < 640) 42.dp else if (height < SHORT) 44.dp else 50.dp,
    )
}
