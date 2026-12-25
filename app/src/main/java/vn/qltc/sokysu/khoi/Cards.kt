package vn.qltc.sokysu.khoi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import vn.qltc.sokysu.ChangeTag
import vn.qltc.sokysu.Rolling
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.Turn
import vn.qltc.sokysu.data.CardBook
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.cardSpending
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.entryInCardCurrency
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.isReset
import vn.qltc.sokysu.data.isResetDue
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.nextDue
import vn.qltc.sokysu.data.nextResetDate
import vn.qltc.sokysu.data.nextStatement
import vn.qltc.sokysu.data.statementPeriods
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfConfirm
import vn.qltc.sokysu.khoi.ef.EfEmpty
import vn.qltc.sokysu.khoi.ef.EfEmptyLine
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIconButton
import vn.qltc.sokysu.khoi.ef.EfIconTone
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTabs
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.contourImage
import vn.qltc.sokysu.khoi.ef.cssLine
import vn.qltc.sokysu.khoi.ef.drawBarcode
import vn.qltc.sokysu.khoi.ef.drawRim
import vn.qltc.sokysu.khoi.ef.efBleed
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efFocusRing
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.khoi.ef.efShadow
import vn.qltc.sokysu.khoi.ef.efStyle
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.rememberRolling
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.splinters
import vn.qltc.sokysu.turning
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings

class CardActions(
    val add: () -> Unit, val open: (String) -> Unit, val edit: (WalletCard) -> Unit,
    /** Top up, or reconcile the balance when true. */
    val fund: (WalletCard, Boolean) -> Unit,
    val entry: (String) -> Unit, val settings: () -> Unit,
    /** The journal showing only what still needs an answer. */
    val loose: () -> Unit,
    /** Puts a prepaid card back to its base amount, by its id. */
    val reset: (String) -> Unit = {},
    /** The bill of this period is settled. */
    val paid: (String) -> Unit = {},
)

fun cardColor(card: WalletCard): Color = cardColor(card.color)

internal fun cardColor(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color(0xFF75C9B0))

/** "25.12", or "25.12.25" once the year is another one. */
internal fun dayStamp(date: LocalDate, today: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "dd.MM" else "dd.MM.yy"))

/** Moves an element up over what stands above it, and everything below moves along. */
internal fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val box = measurable.measure(constraints)
    val up = by.roundToPx()
    layout(box.width, box.height - up) { box.place(0, -up) }
}

@Composable
internal fun largeText() = LocalDensity.current.fontScale > 1.15f

/** Words under a giant number grow only a little with the text setting: the number does not grow at all, and they would push it aside. */
@Composable
internal fun LabelScale(most: Float = 1.15f, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, most)), content = content)
}

/** The wallet: what each prepaid card still holds and what each other card has cost this month. The last card sits in the slot. */
@Composable
fun CardsScreen(state: Snapshot, today: LocalDate, act: CardActions) {
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize()) {
        EfHeader(s.cardsTitle) { EfHeaderButton(EfIcons.Settings, s.settingsTitle, act.settings) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = EfSpace.gutter, end = EfSpace.gutter, bottom = 30.dp)) {
            if (state.cards.isEmpty()) item("empty") {
                EfEmpty(s.pick("Chưa có thẻ nào", "No cards yet"), Modifier.fillParentMaxHeight(.9f), s.cardsEmptyHint, EfIcons.CreditCard, s.addCard, EfIcons.Plus, act.add)
            }
            itemsIndexed(state.cards, key = { _, card -> card.id }) { index, card ->
                val last = index == state.cards.lastIndex
                val converted = dualMoneyText(state.index.book(card).figure, card.currency, state.exchange)
                val due = state.dueRules[card.id]?.let { nextDue(it, today) }
                val rule = state.resetRules[card.id]
                val urgent = if (card.prepaid) rule != null && isResetDue(rule, today) else due != null && due <= today.plusDays(DUE_NOTICE_DAYS)
                val schedule = if (card.prepaid) rule?.let {
                    val mode = if (it.auto) s.pick("tự động", "auto") else s.pick("thủ công", "manual")
                    if (urgent) s.pick("Đến hạn reset ngày ${it.day} · $mode", "Reset due (day ${it.day}) · $mode")
                    else s.pick("Reset ngày ${it.day} hằng tháng · $mode", "Resets day ${it.day} monthly · $mode")
                } else due?.let { s.pick("Hạn trả ", "Pay by ") + displayDate(it.toString()) }
                val slot = last && !(card.prepaid && card.initial > 0) && converted == null && schedule == null
                Column(Modifier.padding(bottom = if (last) 0.dp else 14.dp)) {
                    Box(if (slot) Modifier.height(192.dp).clipToBounds().wrapContentHeight(Alignment.Top, unbounded = true) else Modifier) {
                        WalletFace(card, state, index == 0, Modifier, inSlot = slot) { act.open(card.id) }
                    }
                    if (converted != null || schedule != null) Column(Modifier.padding(top = 8.dp, bottom = if (last) 20.dp else 0.dp)) {
                        converted?.let { Quietly(it) }
                        schedule?.let { Text(it, color = if (urgent) Ef.colors.dangerText else Ef.colors.textMuted, style = EfType.uiStrong) }
                    }
                    if (last) Slot(s.addCard, over = converted == null && schedule == null, act.add)
                }
            }
            val unknown = state.index.unassigned
            if (unknown > 0) item("loose") {
                EfBar(
                    s.pick("$unknown giao dịch cần gán thẻ", if (unknown == 1) "1 entry needs a card" else "$unknown entries need a card"),
                    Modifier.padding(top = 16.dp), EfIcons.Warning, note = s.tabJournal.takeUnless { largeText() }, tail = EfIcons.ChevronRight, onClick = act.loose,
                )
            }
        }
    }
}

@Composable
private fun WalletFace(card: WalletCard, state: Snapshot, inverted: Boolean, modifier: Modifier, inSlot: Boolean = false, open: () -> Unit) {
    val s = LocalStrings.current
    val value = state.index.book(card).figure
    val source = remember { MutableInteractionSource() }
    val rolling = rememberRolling("card-${card.id}-${card.currency}", value)
    val text = moneyText(value, card.currency)
    Box { CardFace(
        card.name, card.prepaid, moneyText(rolling.rounded(), card.currency), (if (card.prepaid) s.availableBalance else s.netThisMonth).uppercase(), cardColor(card),
        modifier.clickable(source, null, role = Role.Button, onClick = open).efFocusRing(source, 10.dp),
        inverted, if (inSlot) "" else card.currency, startingBalance(card, value, s), startingShare(card, value),
        top = if (inSlot) 86.dp else 80.dp, digits = if (text.length > 9) 54.dp else if (inSlot) 50.dp else 76.dp, rolling = rolling, initial = card.initial,
    )
        CardChange(rolling, card, Modifier.align(Alignment.TopEnd).padding(top = 62.dp, end = 14.dp))
    }
}

/** What just left the card or came onto it. A credit card counts what it cost, a prepaid one what it still holds. */
@Composable
private fun CardChange(rolling: Rolling, card: WalletCard, modifier: Modifier) = ChangeTag(rolling, modifier) { change ->
    val spent = (change < 0) == card.prepaid
    Text(
        (if (spent) "−" else "+") + moneyText(abs(change).toLong(), card.currency), Modifier.background(EfFill.ink).padding(horizontal = 10.dp, vertical = 4.dp),
        color = if (spent) EfFill.white else EfFill.accent, style = EfType.barStrong.tabular(), maxLines = 1,
    )
}

private fun startingShare(card: WalletCard, value: Long): Float? =
    if (card.prepaid && card.initial > 0) (value.toDouble() / card.initial).coerceIn(0.0, 1.0).toFloat() else null

/** Left out once top-ups lift the balance above it: "500 of 340" would only confuse. */
private fun startingBalance(card: WalletCard, value: Long, s: AppStrings): String? =
    moneyText(card.initial, card.currency).takeIf { card.prepaid && card.initial > 0 && value <= card.initial }?.let { s.pick("trên $it", "of $it") }

/** The edge of the wallet, laid [over] the foot of the last card unless something stands between them; pressing it adds one. */
@Composable
private fun Slot(label: String, over: Boolean, add: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        (if (over) Modifier.pullUp(8.dp).efBleed(8.dp) else Modifier).fillMaxWidth().clickable(source, null, role = Role.Button, onClick = add).efFocusRing(source, 4.dp)
            .efShadow(.42f, 4.dp, (-5).dp, 12.dp).clip(RoundedCornerShape(4.dp)).background(if (pressed) EfFill.slate else EfFill.band)
            .efHatch(Color.White.copy(alpha = .07f), 4.dp)
            .drawBehind { drawRect(Color.White.copy(alpha = .3f), size = Size(size.width, 1.dp.toPx())) }
            .heightIn(min = 60.dp).padding(horizontal = 20.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(34.dp, 22.dp).drawBehind {
            val line = 1.5.dp.toPx()
            drawRoundRect(
                Color(0xFF8F8E8E), Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(4.dp.toPx()),
                Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * line, 2 * line))),
            )
        })
        Text(label, Modifier.weight(1f), color = EfFill.white, style = EfType.barStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.size(36.dp).background(EfFill.paper, CircleShape), Alignment.Center) { Icon(EfIcons.Plus, null, Modifier.size(20.dp), EfFill.ink) }
    }
}

/** What a card is printed on. */
private class Stock(val top: Color, val foot: Color, val ink: Color, val quiet: Color)
private val DARK = Stock(Color(0xFF3A3E40), Color(0xFF1F2223), EfFill.white, Color(0xFFC9C7C7))
private val PAPER = Stock(EfFill.white, Color(0xFFDCDADA), EfFill.ink, EfFill.inkMuted)

/** Where the coloured band starts at the head and the foot, and where the word for the type ends. */
private data class Print(val head: Float = 0f, val foot: Float = 0f, val word: Offset? = null)

/**
 * A bank card as an object: stock, a slanted band in the colour the user chose, chip and bar code. [inverted] swaps the stock, for
 * the one card that should stand out. [whole] ("trên 790,00 €") and [share] draw what is left of a balance along the foot. The
 * band moves aside for [whole], and the number shrinks before it reaches the band. [blank] prints nothing on it.
 */
@Composable
internal fun CardFace(
    name: String, prepaid: Boolean, value: String, label: String, color: Color, modifier: Modifier = Modifier, inverted: Boolean = false,
    code: String = "", whole: String? = null, share: Float? = null, top: Dp = 80.dp, digits: Dp = 76.dp, compact: Boolean = false, blank: Boolean = false,
    rolling: Rolling? = null, initial: Long = 1,
) {
    val s = LocalStrings.current
    val stock = if (inverted == Ef.colors.dark) PAPER else DARK
    val shape = RoundedCornerShape(10.dp)
    var print by remember { mutableStateOf(Print()) }
    Layout(
        content = {
            if (!blank) {
                Text(name, color = stock.ink, style = if (compact) NAME_SMALL else NAME, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (prepaid) s.prepaidCaps else s.postpaidCaps, color = stock.quiet, style = TYPE, maxLines = 1)
                LabelScale { EfNumber(value, label, size = digits, ink = stock.ink, chip = stock.ink, onChip = stock.top, share = if (compact) .58f else 1f) }
                Text(whole ?: code, color = EfFill.ink, style = if (whole != null) EfType.ui.tabular() else if (compact) CODE_SMALL else CODE, maxLines = 1)
            }
        },
        modifier = modifier.fillMaxWidth().efShadow(.28f, 10.dp, 6.dp, 18.dp).clip(shape).drawWithCache {
            val band = Path().apply {
                moveTo(print.head, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(print.foot, size.height); close()
            }
            val (from, to) = cssLine(155f, size.width, size.height)
            val face = Brush.linearGradient(listOf(stock.top, stock.foot), from, to)
            val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .1f))
            val lines = contourImage(size, 300.dp.toPx(), 1f, .4f, null)
            val tint = ColorFilter.tint(EfFill.ink.copy(alpha = .34f))
            onDrawBehind {
                val dp = 1.dp.toPx()
                drawRect(face)
                drawPath(band, color)
                drawPath(band, hatch)
                clipPath(band) { lines?.let { drawImage(it, colorFilter = tint) } }
                print.word?.let {
                    drawChip(Offset(size.width - 60 * dp, 18 * dp))
                    // Only the part of a wide bar code that shows through a 64 dp window. A small card has no room beside the chip.
                    val left = it.x + 35.5f * dp
                    if (left + 36.5f * dp < size.width - 68 * dp) clipRect(left, 0f, left + 36.5f * dp, size.height) { drawBarcode(stock.quiet.copy(alpha = .55f), Offset(left, it.y - 3.5f * dp), 7 * dp) }
                }
                share?.let {
                    val row = Rect(18 * dp, size.height - 26 * dp, size.width - 18 * dp, size.height - 16 * dp)
                    drawCells(row, it, stock.ink, stock.top, EfFill.ink.copy(alpha = .55f), rolling, initial)
                }
                drawRim(stock.ink.copy(alpha = .22f), 10 * dp)
            }
        },
    ) { parts, constraints ->
        val width = constraints.maxWidth
        val least = (if (compact) 146 else 226).dp.roundToPx()
        // The chip stands on the band as a whole.
        val head = if (compact) minOf(width * .82f, width - 58.dp.toPx()) else width * .85f
        var foot = width * if (compact) .58f else .62f
        if (parts.isEmpty()) {
            print = Print(head, foot)
            return@Layout layout(width, least) {}
        }
        val side = 18.dp.roundToPx()
        val left = (if (compact) 24 else 26).dp.roundToPx()
        val title = parts[0].measure(Constraints(maxWidth = minOf(width * .63f, width - 66.dp.toPx() - side).toInt()))
        val type = parts[1].measure(Constraints(maxWidth = (width * .63f).toInt()))
        val typeTop = 14.dp.roundToPx() + title.height + 2.dp.roundToPx()
        val corner = parts[3].measure(Constraints(maxWidth = (width * .75f).toInt()))
        val from = maxOf((if (compact) 74.dp else top).roundToPx(), typeTop + type.height + 16.dp.roundToPx())
        val tallest = from + (digits.toPx() * .8f + 4.dp.toPx() + 19.sp.toPx()).toInt()
        val height = maxOf(least, tallest + if (whole != null) corner.height + 36.dp.roundToPx() else (if (share != null) 40 else 14).dp.roundToPx())
        if (whole != null) {
            val y = height - 32.dp.toPx() - corner.height
            val limit = width - side - corner.width - 10.dp.toPx()
            if (head + (foot - head) * y / height > limit) foot = head + (limit - head) * height / y
        }
        val beside = head + (foot - head) * (from + digits.toPx() * .42f) / height - left - 4.dp.toPx()
        // A preview is so small that its label has to run over the band; it brings its own plate.
        val number = parts[2].measure(Constraints(maxWidth = if (compact) width - left - 12.dp.roundToPx() else beside.toInt()))
        print = Print(head, foot, Offset((side + type.width).toFloat(), typeTop + type.height / 2f))
        layout(width, height) {
            title.place(side, 14.dp.roundToPx())
            type.place(side, typeTop)
            number.place(left, from)
            val x = width - corner.width - if (compact) 14.dp.roundToPx() else side
            val y = height - corner.height - (if (share != null) 32 else if (compact) 10 else 14).dp.roundToPx()
            // The code is only an ornament: the amount names its currency too.
            if (whole != null || y >= from + number.height || x >= left + number.width) corner.place(x, y)
        }
    }
}

private val NAME = efStyle(19, 26, FontWeight.Medium)
private val NAME_SMALL = efStyle(17, 26, FontWeight.Medium)
private val TYPE = efStyle(12, 16, FontWeight.Medium, .05.em)
private val CODE = efStyle(26, 26, FontWeight.Black, (-.02).em)
private val CODE_SMALL = efStyle(19, 26, FontWeight.Black, (-.02).em)

private val chip: Path by lazy(LazyThreadSafetyMode.NONE) {
    PathParser().parsePathString(
        "M6 1h30a5 5 0 0 1 5 5v20a5 5 0 0 1-5 5H6a5 5 0 0 1-5-5V6a5 5 0 0 1 5-5zM1 11h12v10H1M41 11H29v10h12M13 11c0-4 3-4 3-10M29 11c0-4-3-4-3-10M13 21c0 4 3 4 3 10M29 21c0 4-3 4-3 10",
    ).toPath()
}

private fun DrawScope.drawChip(at: Offset) {
    val dp = 1.dp.toPx()
    withTransform({ translate(at.x, at.y); scale(dp, dp, Offset.Zero) }) { drawPath(chip, EfFill.ink, style = Stroke(2f)) }
}

/** Ten cells, filled from the left up to [share]. */
private fun DrawScope.drawCells(area: Rect, share: Float, full: Color, empty: Color, rim: Color, rolling: Rolling?, whole: Long) {
    val gap = 3.dp.toPx()
    val line = 1.dp.toPx()
    val each = (area.width - gap * 9) / 10
    fun part(value: Double) = (value / whole.coerceAtLeast(1)).coerceIn(0.0, 1.0).toFloat()
    val now = rolling?.let { part(it.value) } ?: share
    // What was spent stays behind in red for a moment, then breaks off.
    val ghost = rolling?.let { part(it.ghost) } ?: share
    repeat(10) { i ->
        val x = area.left + i * (each + gap)
        val filled = (now * 10 - i).coerceIn(0f, 1f)
        val left = (ghost * 10 - i).coerceIn(0f, 1f)
        drawRect(empty, Offset(x, area.top), Size(each, area.height))
        if (left > filled) drawRect(EfFill.danger, Offset(x, area.top), Size(each * left, area.height))
        drawRect(full, Offset(x, area.top), Size(each * filled, area.height))
        drawRect(rim, Offset(x + line / 2, area.top + line / 2), Size(each - line, area.height - line), style = Stroke(line))
    }
    if (rolling != null && rolling.moving && rolling.change < 0) {
        val lost = Rect(area.left + area.width * part(rolling.end), area.top, area.left + area.width * part(rolling.start), area.bottom)
        splinters(lost, rolling.time, EfFill.danger, square = true)
    }
}

/** Money put on a card, or a correction of its balance. [entry] is the journal line behind it, if there is one. */
private class Fund(val id: String, val date: String, val note: String, val amount: Long, val correction: Boolean, val entry: String?, val reset: Boolean = false)

/** A top-up made here is a journal line; corrections and older top-ups from Sheets are only known to the card. */
private fun fundsOf(book: CardBook): List<Fund> =
    (book.history.filter { it.effectiveKind == Kind.TOPUP }.map { Fund(it.id, it.date, it.note, it.amount, false, it.id) } +
        book.topups.map { Fund(it.id, it.date, it.note, it.amount, it.adjustment, null, it.isReset) }).sortedByDescending(Fund::date)

/** The bank settles whole bills, so nothing is reduced to the user's share here. */
private fun monthOf(card: WalletCard, book: CardBook, today: LocalDate, exchange: Exchange): Map<Kind, Long> {
    val month = YearMonth.from(today).toString()
    return book.history.filter { it.active && it.date.startsWith(month) }
        .mapNotNull { entry -> entryInCardCurrency(entry, card, exchange)?.let { entry.copy(amount = it) } }
        .groupBy(Entry::effectiveKind).mapValues { (_, rows) -> rows.sumOf(Entry::amount) }.toSortedMap()
}

@Composable
fun CardScreen(state: Snapshot, card: WalletCard, today: LocalDate, act: CardActions, back: () -> Unit) {
    val s = LocalStrings.current
    val book = state.index.book(card)
    val history = remember(book) { book.history.filter { it.effectiveKind != Kind.TOPUP } }
    val funds = remember(book) { fundsOf(book) }
    val month = remember(card, book, today, state.exchange) { monthOf(card, book, today, state.exchange) }
    val missing = remember(card, book, state.exchange) {
        book.history.filter { it.active && it.currency != card.currency }.takeIf { it.isNotEmpty() }
            ?.any { entryInCardCurrency(it, card, state.exchange) == null }
    }
    val rule = state.dueRules[card.id]?.takeUnless { card.prepaid }
    val due = rule?.let { nextDue(it, today) }
    var resetting by rememberSaveable(card.id) { mutableStateOf(false) }
    val reset = s.pick("Reset số dư", "Reset balance")
    val paid = s.pick("Đã trả kỳ này", "Paid this one")
    if (resetting) EfConfirm(
        reset, s.pick("Đưa số dư về số dư gốc? Giao dịch cũ vẫn được giữ.", "Reset to base balance? Past entries stay intact.") +
            "\n${moneyText(book.figure, card.currency)} → ${moneyText(card.initial, card.currency)}",
        s.pick("Reset", "Reset"), s.cancel, { resetting = false; act.reset(card.id) }, { resetting = false },
    )
    val tabs = listOfNotNull(
        s.pick("Lịch sử", "History"), s.pick("Tháng này", "This month"), s.pick("Nạp, khớp", "Top-ups").takeIf { card.prepaid || funds.isNotEmpty() },
    )
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val tab = chosen.coerceAtMost(tabs.lastIndex)
    val turn = rememberTurn(tab)
    // The cover scrolls away with the rest: on a short phone it would leave room for three lines of history.
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = EfSpace.gutter, end = EfSpace.gutter, bottom = 30.dp)) {
        item("cover") { Cover(card, book.figure, { act.edit(card) }, back) }
        dualMoneyText(book.figure, card.currency, state.exchange)?.let { item("conversion") { Quietly(it, Modifier.padding(top = 8.dp)) } }
        if (missing == true) item("rates") {
            EfAlert(s.pick("Có giao dịch ngoại tệ chưa có tỷ giá. Vào Cài đặt → Tiền tệ và tỷ giá để cập nhật.",
                "Some foreign entries are missing a rate. Open Settings → Currencies and rates to update."), EfMood.Warning, Modifier.padding(top = 10.dp))
        }
        if (due != null) item("due") {
            val soon = due <= today.plusDays(DUE_NOTICE_DAYS)
            Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
                EfBar(s.pick("Hạn thanh toán", "Payment due"), icon = if (soon) EfIcons.Warning else EfIcons.Calendar, note = s.whenDue(due, today).takeUnless { largeText() },
                    amount = dayStamp(due, today), selected = soon)
                EfButton(paid, { act.paid(card.id) }, Modifier.fillMaxWidth(), EfIcons.Check, if (soon) EfTone.Primary else EfTone.Secondary)
            }
        }
        if (card.prepaid) item("fund") {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
                EfButton(s.topUp, { act.fund(card, false) }, Modifier.weight(1f), EfIcons.Plus, EfTone.Secondary)
                EfButton(s.reconcile, { act.fund(card, true) }, Modifier.weight(1f), EfIcons.Check, EfTone.Tertiary)
            }
            val cycle = state.resetRules[card.id]
            val ready = cycle != null && isResetDue(cycle, today)
            EfBar(reset, Modifier.padding(top = 12.dp), EfIcons.Reset, note = cycle?.let {
                val mode = if (it.auto) s.pick("tự động", "auto") else s.pick("thủ công", "manual")
                (if (ready) s.pick("Đến hạn", "Due") else dayStamp(nextResetDate(today, it.day), today)) + " · " + mode
            }, tail = EfIcons.ChevronRight, selected = ready, onClick = { resetting = true })
        }
        item("tabs") { EfTabs(tabs, tab, { chosen = it }) }
        when (tab) {
            0 -> {
                if (history.isEmpty()) item("no-history") { Box(Modifier.turning(turn)) { EfEmptyLine(s.cardNoHistory) } }
                items(history, key = Entry::id, contentType = { "entry" }) { EntryBar(it, today, Modifier.turning(turn).then(LINE)) { act.entry(it.id) } }
            }
            1 -> {
                if (rule != null) item("statement") { Box(Modifier.turning(turn)) { Statement(card, rule, book, state.exchange, today) } }
                monthLines(month, card.currency, s, turn)
                if (missing == false) item("foreign") {
                    Quietly(s.pick("Giao dịch ngoại tệ được trừ bằng ${card.currency} theo tỷ giá lúc ghi. Tỷ giá đổi về sau không làm số dư đổi theo.",
                        "Foreign entries are deducted in ${card.currency} at the rate of the day they were booked. Later rates do not move the balance."))
                }
            }
            else -> {
                if (funds.isEmpty()) item("no-funds") { Box(Modifier.turning(turn)) { EfEmptyLine(s.pick("Chưa nạp tiền hay khớp số dư lần nào.", "No top-ups or reconciliations yet.")) } }
                items(funds, key = { "fund-" + it.id }) { Box(Modifier.turning(turn)) { FundBar(it, card.currency, today) { id -> act.entry(id) } } }
            }
        }
    }
}

private val LINE = Modifier.padding(bottom = EfSpace.bars)

/** The card itself, enlarged to the head of its page. */
@Composable
private fun Cover(card: WalletCard, value: Long, edit: () -> Unit, back: () -> Unit) {
    val s = LocalStrings.current
    val color = cardColor(card)
    val share = startingShare(card, value)
    val rolling = rememberRolling("card-${card.id}-${card.currency}", value)
    Box(
        Modifier.efBleed().fillMaxWidth().heightIn(min = if (share == null) 264.dp else 304.dp).drawWithCache {
            val ink = Path().apply {
                moveTo(0f, size.height * .45f); lineTo(size.width, size.height * .27f); lineTo(size.width, size.height); lineTo(0f, size.height); close()
            }
            val (from, to) = cssLine(170f, size.width, size.height)
            val dark = Brush.linearGradient(0f to Color(0xFF2A2D2F), .7f to Color(0xFF101112), start = from, end = to)
            val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .09f))
            val lines = contourImage(size, 420.dp.toPx(), 1f, 0f, null)
            val tint = ColorFilter.tint(EfFill.ink.copy(alpha = .36f))
            onDrawBehind {
                val dp = 1.dp.toPx()
                drawRect(color)
                drawRect(hatch)
                lines?.let { drawImage(it, colorFilter = tint) }
                drawPath(ink, dark)
                share?.let {
                    val row = Rect(16 * dp, size.height - 30 * dp, size.width - 16 * dp, size.height - 18 * dp)
                    drawCells(row, it, color, EfFill.white.copy(alpha = .2f), EfFill.white.copy(alpha = .34f), rolling, card.initial)
                }
            }
        },
    ) {
        Column {
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 12.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                EfIconButton(EfIcons.ArrowLeft, s.back, back, tone = EfIconTone.Secondary, size = EfSize.Small)
                Text(card.name, Modifier.weight(1f).semantics { heading() }, color = EfFill.ink, style = COVER_NAME, maxLines = 1, overflow = TextOverflow.Ellipsis)
                EfIconButton(EfIcons.Edit, s.editCard, edit, tone = EfIconTone.Secondary, size = EfSize.Small)
            }
            Text(
                (if (card.prepaid) s.prepaidCaps else s.postpaidCaps) + " · " + card.currency, Modifier.padding(start = 62.dp).pullUp(8.dp),
                color = EfFill.ink, style = TYPE, maxLines = 1,
            )
            EfNumber(
                moneyText(rolling.rounded(), card.currency), (if (card.prepaid) s.availableBalance else s.netThisMonth).uppercase(),
                Modifier.padding(start = 28.dp, end = 16.dp, top = 82.dp), 92.dp, ink = EfFill.white, chip = EfFill.white, onChip = EfFill.ink,
            )
            // Room for the line and the cells at the foot.
            Spacer(Modifier.height(if (share == null) 26.dp else 37.dp + with(LocalDensity.current) { 20.sp.toDp() }))
        }
        CardChange(rolling, card, Modifier.align(Alignment.TopEnd).padding(top = 92.dp, end = 14.dp))
        startingBalance(card, value, s)?.let {
            Text(it, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 37.dp), color = Color(0xFFDCDADA), style = EfType.ui.tabular(), maxLines = 1)
        }
    }
}

private val COVER_NAME = efStyle(21, 28, FontWeight.Medium)

@Composable
private fun EntryBar(entry: Entry, today: LocalDate, modifier: Modifier, open: () -> Unit) {
    val s = LocalStrings.current
    val gone = entry.effectiveKind == Kind.VOID
    val incoming = entry.effectiveKind == Kind.REFUND || entry.effectiveKind == Kind.INCOME
    val day = dayStamp(LocalDate.parse(entry.date), today)
    val amount = (if (incoming) "+" else "") + moneyText(entry.amount, entry.currency)
    val room = rememberBarRoom()
    val note = (if (gone) s.voidedLabel + " · " + day else day).takeIf { gone || room.forNote(entry.merchant, it, amount, keep = if (entry.split) 122.dp else 96.dp) }
    EfBar(entry.merchant, modifier, efCategoryIcon(entry.category), muted = gone, onClick = open) {
        LineEnd(
            note, amount,
            if (gone) Ef.colors.textMuted else if (incoming) Ef.colors.successText else Ef.colors.text,
        ) { if (entry.split) Icon(EfIcons.Split, s.splitSuffix, Modifier.size(14.dp), Ef.colors.textMuted) }
    }
}

@Composable
private fun FundBar(fund: Fund, currency: String, today: LocalDate, open: (String) -> Unit) {
    val s = LocalStrings.current
    if (fund.reset) {
        EfBar(s.pick("RESET SỐ DƯ", "BALANCE RESET"), LINE, EfIcons.Check, note = dayStamp(LocalDate.parse(fund.date), today))
        return
    }
    val kind = if (fund.correction) s.pick("Đối soát", "Adjustment") else s.topUp
    // The note the ledger writes by itself says no more than the kind does.
    val note = fund.note.takeUnless { it.isBlank() || it == "Khớp số dư thực tế" }
    val amount = moneyText(fund.amount, currency).replace('-', '−')
    val title = if (note == null) kind else "$kind · $note"
    val signed = if (fund.correction && fund.amount > 0) "+$amount" else amount
    val day = dayStamp(LocalDate.parse(fund.date), today)
    val room = rememberBarRoom()
    EfBar(
        title, LINE, if (fund.correction) EfIcons.Check else EfIcons.Plus, onClick = fund.entry?.let { { open(it) } },
    ) { LineEnd(day.takeIf { room.forNote(title, it, signed, keep = 96.dp) }, signed, Ef.colors.text) }
}

/** The end of a bar when a sign has to stand before the day. */
@Composable
private fun LineEnd(note: String?, amount: String, ink: Color, sign: @Composable () -> Unit = {}) =
    Row(Modifier.padding(end = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        sign()
        note?.let { Text(it, color = Ef.colors.textMuted, style = EfType.ui.tabular(), maxLines = 1) }
        Text(amount, color = ink, style = EfType.barStrong.tabular(), maxLines = 1)
    }

private fun LazyListScope.monthLines(month: Map<Kind, Long>, currency: String, s: AppStrings, turn: Turn) {
    if (month.isEmpty()) return item("no-month") { Box(Modifier.turning(turn)) { EfEmptyLine(s.pick("Tháng này thẻ chưa có giao dịch.", "Nothing on this card this month.")) } }
    items(month.toList(), key = { "month-" + it.first }) { (kind, amount) ->
        EfBar(s.kindTitle(kind), Modifier.turning(turn).then(LINE), if (kind == Kind.EXPENSE) EfIcons.ArrowUp else EfIcons.ArrowDown, amount = moneyText(amount, currency))
    }
    item("month-note") {
        Text(
            month.keys.mapNotNull {
                when (it) {
                    Kind.EXPENSE -> s.pick("Chi tiêu tính cả hóa đơn, chưa trừ phần của người khác.", "Expenses count whole bills, other people's shares included.")
                    Kind.REFUND -> s.pick("Hoàn tiền giảm số đã chi.", "Refunds lower what was spent.")
                    Kind.TOPUP -> s.pick("Tiền nạp là tiền của bạn chuyển vào thẻ, không phải thu nhập.", "Top-ups are your own money moved here, not income.")
                    else -> null
                }
            }.joinToString(" "),
            Modifier.turning(turn).padding(top = 5.dp), color = Ef.colors.textMuted, style = EfType.ui,
        )
    }
}

@Composable
private fun Statement(card: WalletCard, rule: CardDueRule, book: CardBook, exchange: Exchange, today: LocalDate) {
    val s = LocalStrings.current
    EfSection(s.pick("Kỳ sao kê", "Statement"), above = 8.dp)
    rule.statementDay?.let { day ->
        val periods = remember(day, today) { statementPeriods(day, today) }
        Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(EfSpace.bars)) {
            listOf(s.pick("Kỳ vừa chốt", "Last statement") to periods.closed, s.pick("Kỳ đang chạy", "Running now") to periods.running).forEach { (title, range) ->
                val total = remember(card, book, exchange, range) { cardSpending(card, book.history.filter { it.date in range }, exchange) }
                Column(
                    Modifier.weight(1f).fillMaxHeight().background(Ef.colors.bar).efRim(Ef.colors.barRim).semantics(mergeDescendants = true) {}.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Quietly(title)
                    Text(moneyText(total, card.currency), Modifier.padding(vertical = 2.dp), style = EfType.name.tabular(), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Quietly("${dayStamp(range.start, today)} – ${dayStamp(range.end, today)}")
                }
            }
        }
        nextStatement(rule, today)?.let {
            EfBar(s.pick("Chốt sao kê", "Statement closes"), Modifier.padding(top = EfSpace.bars), EfIcons.Calendar, note = s.whenDue(it, today).takeUnless { largeText() }, amount = dayStamp(it, today))
        }
    }
    Quietly(s.pick("Số tiền tính từ các khoản đã ghi trong sổ, có thể khác sao kê của ngân hàng.",
        "Figures come from your own entries and may differ from the bank's statement."), Modifier.padding(top = 10.dp, bottom = 14.dp))
}
