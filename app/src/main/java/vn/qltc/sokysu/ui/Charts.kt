package vn.qltc.sokysu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import vn.qltc.sokysu.data.Forecast
import vn.qltc.sokysu.data.SpendingPoint
import vn.qltc.sokysu.data.compactMoney
import vn.qltc.sokysu.data.decimal
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.niceStep
import vn.qltc.sokysu.ui.ef.Ef
import vn.qltc.sokysu.ui.ef.EfBar
import vn.qltc.sokysu.ui.ef.EfFill
import vn.qltc.sokysu.ui.ef.EfIcons
import vn.qltc.sokysu.ui.ef.EfSpace
import vn.qltc.sokysu.ui.ef.EfSurface
import vn.qltc.sokysu.ui.ef.EfType
import vn.qltc.sokysu.ui.ef.drawSlab
import vn.qltc.sokysu.ui.ef.efBleed
import vn.qltc.sokysu.ui.ef.efHatch
import vn.qltc.sokysu.ui.ef.efStyle
import vn.qltc.sokysu.ui.ef.tabular

/** `moneyText` keeps a number and its sign together with this space. */
private const val GAP = '\u00a0'
private val DECIMALS = Regex(",0+(?=$GAP)")

/** "€", "₫" or a code where the currency has no sign of its own. */
internal fun unitOf(currency: String) = moneyText(0, currency).substringAfterLast(GAP)

/** Amounts of one currency in every length this page needs, each marked once it rests on an exchange rate. */
internal class Figures(val currency: String, approx: Boolean = false) {
    private val mark = if (approx) "≈" else ""

    /** "≈9.375,33 €": the sign stays glued to the number, so a big figure can still be split into digits and cents. */
    fun full(amount: Long, sign: String = "") = mark + sign + moneyText(amount, currency).replace('-', '−')
    /** "800 €" instead of "800,00 €". */
    fun exact(amount: Long) = full(amount).replace(DECIMALS, "")
    /** Without the cents, for places where they would only be noise. */
    fun whole(amount: Long): String {
        var unit = 1L
        repeat(fractionDigits(currency)) { unit *= 10 }
        return exact((amount.toDouble() / unit).roundToLong() * unit)
    }
    /** Second in a line that already carries the currency; from a million on "1,3 tr". */
    fun brief(amount: Long) = if (vast(amount)) mark + (if (amount < 0) "−" else "") + compactMoney(abs(amount), currency) else full(amount).substringBeforeLast(GAP)
    /** Beside a sentence that must stay readable: whole up to a million, then "3,1 tr". */
    fun beside(amount: Long, sign: String = "") = if (vast(amount)) mark + sign + compactMoney(amount, currency) else full(amount, sign)
    private fun vast(amount: Long) = abs(decimal(amount, currency).toDouble()) >= 1_000_000
    /** Next to a line in a chart. */
    fun short(amount: Long) = exact(amount).takeIf { it.length <= 8 } ?: (mark + compactMoney(amount, currency))
}

fun shareText(amount: Long, total: Long, s: AppStrings): String =
    (amount.toDouble() / total * 100).let { if (it < 1) s.pick("dưới 1%", "under 1%") else "${it.roundToInt()}%" }

/** Tells how much of a one-line bar is left for its words, so that what helps least can go first on a small phone or with large text. */
internal class BarRoom(private val measurer: TextMeasurer, private val density: Density, private val width: Int) {
    private fun wide(text: String, style: TextStyle) = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width

    /** A note may stand beside [title] while at least [keep] of the title, or all of it, can still be read. */
    fun forNote(title: String, note: String, amount: String, keep: Dp = 72.dp): Boolean = with(density) {
        (width - 100).dp.toPx() - wide(note, EfType.uiStrong) - wide(amount, EfType.barStrong) >= minOf(wide(title, EfType.bar).toFloat(), keep.toPx())
    }

    /** Whether all of [title] fits on one line with [amount] and an arrow behind it. */
    fun forTitle(title: String, amount: String): Boolean = with(density) { (width - 112).dp.toPx() - wide(amount, EfType.barStrong) >= wide(title, EfType.bar) }
}

@Composable
internal fun rememberBarRoom(): BarRoom {
    val measurer = rememberTextMeasurer(48)
    val density = LocalDensity.current
    val width = LocalConfiguration.current.screenWidthDp.coerceAtMost(680) - 32
    return remember(measurer, density, width) { BarRoom(measurer, density, width) }
}

/** A bar whose title is a sentence: it takes a second line rather than lose its end. */
@Composable
internal fun SentenceBar(
    title: String, amount: String, icon: ImageVector? = null, lead: String? = null, note: String? = null, selected: Boolean = false, onClick: (() -> Unit)? = null,
) {
    val room = rememberBarRoom()
    val tail = EfIcons.ChevronRight.takeIf { onClick != null }
    if (room.forTitle(title, amount)) EfBar(title, icon = icon, lead = lead, note = note?.takeIf { room.forNote(title, it, amount, keep = Dp.Infinity) }, amount = amount, tail = tail, selected = selected, onClick = onClick)
    else Tile(title, icon = icon, lead = lead, amount = amount, tail = tail, selected = selected, wide = true, height = if (selected) 56.dp else 48.dp, onClick = onClick)
}

/** Shrinks text just enough for the widest of [words] to fit into [room]; larger text would break a word in two. */
@Composable
internal fun Fitted(words: List<String>, room: Dp, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val widest = words.maxOf { measurer.measure(it, EfType.uiStrong, softWrap = false).size.width }
    val fit = (with(density) { room.toPx() } / widest * .96f).coerceAtMost(1f)
    CompositionLocalProvider(LocalDensity provides if (fit == 1f) density else Density(density.density, density.fontScale * fit), content = content)
}

/**
 * The part of a screen that says what it is about: a slanted edge with yellow on one side, or on the other with [slabAtStart].
 * [start] stands at [at], [foot] in the lower left corner, [end] at the right and [lines] in the lower right corner, the one numbered
 * [strong] large. The edge runs from [from] to [to], fractions of the width, unless something would cross it: then it moves or
 * turns, and as a last resort the block grows until [lines] stand below [start]. Fills the height it is given.
 */
@Composable
internal fun SlabHero(
    height: Dp, from: Float, to: Float, modifier: Modifier = Modifier, at: DpOffset = DpOffset(28.dp, 32.dp), slabAtStart: Boolean = false,
    startWidth: Float = .8f, lines: List<String> = emptyList(), strong: Int = 1, spoken: String = lines.joinToString(" "),
    end: @Composable () -> Unit = {}, foot: @Composable () -> Unit = {}, start: @Composable () -> Unit,
) {
    var edge by remember { mutableStateOf(Offset.Zero) }
    val ink = if (slabAtStart) Ef.colors.text else EfFill.ink
    val density = LocalDensity.current
    // The number is large as it is; words grown to the full text setting would only push the edge over it.
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) { Layout(
        contents = listOf(start, end, foot, @Composable {
            // Read aloud as one sentence.
            lines.forEachIndexed { index, line ->
                Text(
                    line, Modifier.clearAndSetSemantics { if (index == 0) contentDescription = spoken }, color = ink,
                    style = if (index == strong) EfType.figure.tabular() else EfType.ui.tabular(), textAlign = TextAlign.End, maxLines = if (index == strong) 1 else 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }),
        modifier = modifier.efBleed().fillMaxWidth().drawWithCache {
            val far = if (slabAtStart) 0f else size.width
            val slab = Path().apply { moveTo(edge.x, 0f); lineTo(far, 0f); lineTo(far, size.height); lineTo(edge.y, size.height); close() }
            val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f))
            onDrawBehind { drawSlab(slab, hatch) }
        },
    ) { (starts, ends, feet, words), constraints ->
        val width = constraints.maxWidth
        val left = at.x.roundToPx()
        val top = at.y.roundToPx()
        val side = 16.dp.roundToPx()
        val gap = 6.dp.toPx()
        val main = starts.first().measure(Constraints(maxWidth = (width * startWidth).roundToInt() - left))
        val far = ends.firstOrNull()?.measure(Constraints(maxWidth = width / 2))
        val low = feet.firstOrNull()?.measure(Constraints(maxWidth = width / 2))
        val texts = words.map { it.measure(Constraints(maxWidth = (width * .62f).roundToInt())) }
        val block = texts.sumOf { it.height }
        fun rows(tall: Int): List<Int> { var y = tall - side - block; return texts.map { text -> y.also { y += text.height } } }
        fun edge(tall: Int): Offset? {
            // The label at the foot of a number is paper on the page and may touch the slab; black on the slab it may not leave it.
            val before = listOfNotNull(
                Offset(left + main.width + gap, top + main.height - if (slabAtStart) 0f else 23.dp.toPx()), low?.let { Offset(side + it.width + gap, tall.toFloat()) },
            )
            val after = rows(tall).mapIndexed { i, y -> Offset(width - side - texts[i].width - gap, y.toFloat()) }
            return slant(width * from, width * to, tall.toFloat(), before, after)
        }
        var tall = maxOf(height.roundToPx(), constraints.minHeight)
        var drawn = edge(tall)
        if (drawn == null && !constraints.hasFixedHeight) {
            tall = maxOf(tall, top + main.height + 8.dp.roundToPx() + block + side)
            drawn = edge(tall)
            repeat(8) { if (drawn == null) { tall += 10.dp.roundToPx(); drawn = edge(tall) } }
        }
        edge = drawn ?: (left + main.width + gap).coerceAtLeast(width * from).let { Offset(it, it - width * (from - to)) }
        val places = rows(tall)
        layout(width, tall) {
            main.place(left, top)
            far?.place(width - far.width, (tall - far.height) / 2)
            low?.place(side, tall - low.height)
            texts.forEachIndexed { i, text -> text.place(width - side - text.width, places[i]) }
        }
    } }
}

/** The line nearest to the drawn one with every point of [before] on its left and every point of [after] on its right, or null. */
private fun slant(from: Float, to: Float, height: Float, before: List<Offset>, after: List<Offset>): Offset? {
    val drawn = (from - to) / height
    for (step in 0..60) for (lean in listOf(drawn + step * .05f, drawn * (1 - step * .015f))) {
        val least = before.maxOfOrNull { it.x + lean * it.y } ?: Float.NEGATIVE_INFINITY
        val most = after.minOfOrNull { it.x + lean * it.y } ?: Float.POSITIVE_INFINITY
        if (least <= most) return (from + (lean - drawn) * height / 2).coerceIn(least, most).let { Offset(it, it - lean * height) }
    }
    return null
}

/** A line of [part] of the width along the foot of a bar, from behind its head: the longest one reaches the end. */
internal fun Modifier.barLength(part: Float, color: Color): Modifier = drawWithContent {
    drawContent()
    val head = 46.dp.toPx()
    val line = 4.dp.toPx()
    drawRect(color, Offset(head, size.height - line), Size(((size.width - head) * part.coerceIn(0f, 1f)).coerceAtLeast(2.dp.toPx()), line))
}

/** [figure] stands above the column while it is the chosen one, [spoken] is all of it in words. */
internal class AmountColumn(val label: String, val amount: Long, val figure: String, val spoken: String)

/** Seven days, seven weekdays or twelve months. Every column is a full-height target; money that came back hangs below the line. */
@Composable
internal fun AmountColumns(columns: List<AmountColumn>, selected: Int, height: Dp, modifier: Modifier = Modifier, pick: (Int) -> Unit) {
    val colors = Ef.colors
    val measurer = rememberTextMeasurer(16)
    Row(
        modifier.fillMaxWidth().height(height * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)).selectableGroup().drawWithCache {
            val names = columns.mapIndexed { i, it -> measurer.measure(it.label, EfType.captionStrong.copy(color = if (i == selected) colors.text else colors.textMuted), softWrap = false) }
            val figure = columns.getOrNull(selected)?.let { measurer.measure(it.figure, FIGURE.copy(color = colors.text), softWrap = false) }
            val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .14f))
            val gain = columns.maxOf { it.amount }.coerceAtLeast(0).toDouble()
            val loss = -columns.minOf { it.amount }.coerceAtMost(0).toDouble()
            val head = (figure?.size?.height ?: 0).toFloat()
            val floor = size.height - 20.dp.toPx() * maxOf(1f, fontScale)
            val usable = floor - head - if (loss > 0) 4.dp.toPx() else 0f
            val zero = head + usable * (gain / (gain + loss).coerceAtLeast(1.0)).toFloat().let { if (gain + loss == 0.0) 1f else it }
            val cell = size.width / columns.size
            val wide = minOf(24.dp.toPx(), cell * .64f)
            onDrawBehind {
                val dp = 1.dp.toPx()
                columns.forEachIndexed { i, column ->
                    val left = cell * i + (cell - wide) / 2
                    val long = (usable * abs(column.amount) / (gain + loss).coerceAtLeast(1.0)).toFloat().coerceAtLeast(2 * dp)
                    val place = Offset(left, if (column.amount < 0) zero else zero - long)
                    val area = Size(wide, long)
                    if (i == selected) {
                        drawRect(colors.controlRim, place - Offset(dp, dp), Size(wide + 2 * dp, long + 2 * dp))
                        drawRect(if (column.amount < 0) colors.successText else EfFill.slab, place, area)
                        drawRect(hatch, place, area)
                        figure?.let {
                            val x = (cell * (i + .5f) - it.size.width / 2).coerceIn(0f, (size.width - it.size.width).coerceAtLeast(0f))
                            drawText(it, topLeft = Offset(x, (if (column.amount < 0) zero else place.y) - it.size.height))
                        }
                    } else drawRect(if (column.amount < 0) colors.successText else colors.borderControl, place, area, alpha = .75f)
                    drawText(names[i], topLeft = Offset(cell * (i + .5f) - names[i].size.width / 2, floor + 3 * dp))
                }
                drawRect(colors.borderControl, Offset(0f, zero), Size(size.width, dp))
            }
        },
    ) {
        columns.forEachIndexed { i, column ->
            Box(
                Modifier.weight(1f).fillMaxHeight().selectable(i == selected, null, null, role = Role.RadioButton) { pick(i) }
                    .semantics { contentDescription = column.spoken },
            )
        }
    }
}

private val FIGURE = efStyle(14, 22, FontWeight.Bold).tabular()

/** Names and amounts of the two lines of a [PaceChart] on the day being read. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaceKey(now: Pair<String, String>, before: Pair<String, String>?, day: String, modifier: Modifier = Modifier) = FlowRow(
    // The chart says the same in one sentence.
    modifier.fillMaxWidth().clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    LineKey(EfFill.slab, now, rim = true)
    before?.let { LineKey(Ef.colors.borderControl, it, rim = false) }
    Text(day.replace(' ', GAP), Modifier.weight(1f), color = Ef.colors.textMuted, style = EfType.ui.tabular(), textAlign = TextAlign.End, maxLines = 1)
}

@Composable
private fun LineKey(color: Color, text: Pair<String, String>, rim: Boolean) = Row(Modifier.padding(end = 9.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    val colors = Ef.colors
    Spacer(Modifier.size(14.dp, 4.dp).drawBehind {
        val dp = 1.dp.toPx()
        if (rim) drawRect(colors.controlRim, Offset(-dp, -dp), Size(size.width + 2 * dp, size.height + 2 * dp))
        drawRect(color)
    })
    Text(text.first, color = colors.textMuted, style = EfType.ui, maxLines = 1)
    Text(text.second, color = colors.text, style = EfType.uiStrong.tabular(), maxLines = 1)
}

/**
 * Running total of this month against the whole month before, with the limit and where the month is heading; drag to read any day.
 * Words keep the colour of text; only lines and marks carry the colour of the data, on a light page with a dark edge.
 */
@Composable
internal fun PaceChart(
    now: List<Long>, before: List<Long>, limit: Long?, forecast: Forecast?, days: Int, picked: Int, money: Figures, summary: String,
    modifier: Modifier = Modifier, pick: (Int) -> Unit,
) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val measurer = rememberTextMeasurer(24)
    val density = LocalDensity.current
    val span = maxOf(days, before.size)
    val peak = listOfNotNull(now.maxOrNull(), before.maxOrNull(), limit, forecast?.high).max().coerceAtLeast(1)
    val step = niceStep(peak, money.currency)
    val top = ceil(peak.toDouble() / step).toLong() * step
    val quiet = EfType.tiny.copy(color = colors.textMuted).tabular()
    val plain = EfType.captionStrong.copy(color = colors.text).tabular()
    val ticks = remember(top, step, money.currency, quiet, measurer) {
        generateSequence(0L) { it + step }.takeWhile { it <= top }.map { it to measurer.measure(compactMoney(it, money.currency), quiet, softWrap = false) }.toList()
    }
    val gutter = with(density) { ticks.maxOf { it.second.size.width } + 8.dp.toPx() }
    val choose by rememberUpdatedState(pick)
    val edge = if (colors.dark) colors.canvas else EfFill.ink
    Canvas(
        modifier.fillMaxWidth().height(176.dp * density.fontScale.coerceIn(1f, 1.2f))
            .semantics {
                contentDescription = summary
                progressBarRangeInfo = ProgressBarRangeInfo(picked.toFloat(), 1f..now.size.toFloat().coerceAtLeast(2f), (now.size - 2).coerceAtLeast(0))
                setProgress { choose(it.roundToInt().coerceIn(1, now.size)); true }
            }
            .pointerInput(now.size, span, gutter) {
                fun dayAt(x: Float) = (((x - gutter) / (size.width - gutter - 8.dp.toPx()) * (span - 1)).roundToInt() + 1).coerceIn(1, now.size)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    choose(dayAt(down.position.x))
                    horizontalDrag(down.id) { change ->
                        choose(dayAt(change.position.x))
                        change.consume()
                    }
                }
            },
    ) {
        val dp = 1.dp.toPx()
        val floor = size.height - 20 * dp * maxOf(1f, fontScale)
        val head = 20 * dp * maxOf(1f, fontScale)
        fun x(day: Int) = gutter + (size.width - gutter - 8 * dp) * (day - 1) / (span - 1)
        fun y(amount: Long) = floor - (floor - head) * (amount.toDouble() / top).toFloat().coerceAtLeast(0f)
        fun write(text: TextLayoutResult, x: Float, y: Float) = drawText(text, topLeft = Offset(x, y))
        ticks.forEach { (tick, text) ->
            drawLine(colors.text.copy(alpha = .14f), Offset(gutter, y(tick)), Offset(size.width, y(tick)), dp)
            write(text, gutter - 6 * dp - text.size.width, y(tick) - text.size.height / 2f)
        }
        listOf(1, 8, 15, 22, 29).filter { it <= span }.forEach { day ->
            val text = measurer.measure("$day", quiet)
            write(text, (x(day) - text.size.width / 2f).coerceAtMost(size.width - text.size.width), floor + 4 * dp)
        }
        fun line(values: List<Long>, color: Color, width: Float) {
            val path = Path().apply { values.forEachIndexed { i, value -> if (i == 0) moveTo(x(1), y(value)) else lineTo(x(i + 1), y(value)) } }
            drawPath(path, color, style = Stroke(width * dp, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (limit != null) {
            drawLine(colors.text, Offset(gutter, y(limit)), Offset(size.width, y(limit)), 1.5f * dp, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * dp, 4 * dp)))
            val text = measurer.measure(s.pick("Hạn mức", "Limit") + " " + money.short(limit), plain, softWrap = false)
            write(text, gutter + 4 * dp, y(limit) - text.size.height - dp)
        }
        line(before, colors.borderControl, 2f)
        val last = now.size
        if (forecast != null) {
            val from = Offset(x(last), y(now[last - 1]))
            val fan = Path().apply { moveTo(from.x, from.y); lineTo(x(days), y(forecast.high)); lineTo(x(days), y(forecast.low)); close() }
            drawPath(fan, if (colors.dark) EfFill.slab.copy(alpha = .2f) else EfFill.ink.copy(alpha = .16f))
            drawLine(colors.text, from, Offset(x(days), y(forecast.total)), 1.5f * dp, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2 * dp, 3 * dp)))
            val text = measurer.measure(s.pick("Cuối tháng", "Month end") + " ≈ " + Figures(money.currency).run { if (exact(forecast.total).length > 11) short(forecast.total) else whole(forecast.total) }, plain, softWrap = false)
            write(text, size.width - text.size.width, y(forecast.high) - text.size.height - 3 * dp)
        }
        line(now, edge, 5f)
        line(now, EfFill.slab, 2.5f)
        val here = Offset(x(picked), y(now[picked - 1]))
        val past = before.getOrNull(picked - 1)?.let { Offset(x(picked), y(it)) }
        drawLine(colors.text.copy(alpha = .5f), Offset(here.x, minOf(here.y, past?.y ?: here.y)), Offset(here.x, floor), dp)
        fun dot(at: Offset, radius: Float, color: Color) {
            drawCircle(edge, (radius + 1) * dp, at)
            drawCircle(color, (radius - 1) * dp, at)
        }
        past?.let { dot(it, 5f, colors.borderControl) }
        dot(here, 6f, EfFill.slab)
    }
}

/** One hue from quiet to loud on a panel that is dark on both surfaces; the last two steps are light enough to need dark digits. */
private val heat = listOf(Color(0xFF524F10), Color(0xFF756D00), Color(0xFFC0B100), EfFill.slab)
private val COLD = Color(0xFF26292B)
private val DAY = efStyle(15, 20, FontWeight.Bold).tabular()

/** Shades are quartiles of the days with spending, so one rent payment does not wash out the month. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpendingCalendar(points: List<SpendingPoint>, today: LocalDate, picked: LocalDate?, money: Figures, pick: (LocalDate) -> Unit) = EfSurface(dark = true) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val sorted = remember(points) { points.map { it.amount }.filter { it > 0 }.sorted() }
    fun level(amount: Long) = if (sorted.size < 4) heat.lastIndex else (1..3).count { amount > sorted[(sorted.size * it / 4).coerceAtMost(sorted.lastIndex)] }
    val lead = points.first().period.start.dayOfWeek.ordinal
    Column(
        // Two of the four dp between days belong to each neighbour, so that a day can be pressed on all 48 dp.
        Modifier.efBleed().fillMaxWidth().background(Color(0xFF101213)).efHatch(Color.White.copy(alpha = .045f)).padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach { Text(s.shortWeekday(it), Modifier.weight(1f), color = colors.textMuted, style = EfType.captionStrong, textAlign = TextAlign.Center, maxLines = 1) }
        }
        (List<SpendingPoint?>(lead) { null } + points).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { index ->
                    val point = week.getOrNull(index)
                    if (point == null) Spacer(Modifier.weight(1f)) else {
                        val day = point.period.start
                        val shade = if (point.amount > 0) level(point.amount) else -1
                        val light = shade >= 2
                        Box(
                            Modifier.weight(1f).height(EfSpace.touch)
                                .selectable(day == picked, null, null, enabled = day <= today, role = Role.RadioButton) { pick(day) }
                                .clearAndSetSemantics { contentDescription = s.pick("Ngày", "Day") + " ${day.dayOfMonth}: ${money.full(point.amount)}" }
                                .padding(2.dp).drawBehind {
                                    val dp = 1.dp.toPx()
                                    if (day <= today) drawRect(if (shade >= 0) heat[shade] else COLD)
                                    if (day == today) drawPath(
                                        Path().apply { moveTo(size.width - 10 * dp, 0f); lineTo(size.width, 0f); lineTo(size.width, 10 * dp); close() },
                                        if (light) EfFill.ink else EfFill.white,
                                    )
                                    if (day == picked) drawRect(EfFill.white, Offset(-dp, -dp), Size(size.width + 2 * dp, size.height + 2 * dp), style = Stroke(2 * dp))
                                },
                            Alignment.Center,
                        ) {
                            Text("${day.dayOfMonth}", color = when { light -> EfFill.ink; shade >= 0 -> EfFill.white; day > today -> colors.textDisabled; else -> colors.textMuted }, style = DAY, maxLines = 1)
                        }
                    }
                }
            }
        }
        FlowRow(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 8.dp), Arrangement.SpaceBetween, Arrangement.spacedBy(4.dp)) {
            Row(Modifier, Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                Legend(s.pick("Không chi", "None"))
                Spacer(Modifier.padding(end = 10.dp).size(16.dp, 12.dp).background(COLD).border(1.dp, Color(0xFF5F5E5E)))
                Legend(s.pick("Ít", "Low"))
                heat.forEach { Spacer(Modifier.size(16.dp, 12.dp).background(it)) }
                Legend(s.pick("Nhiều", "High"))
            }
            if (points.any { it.period.start == today }) Row(Modifier, Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                Spacer(Modifier.size(9.dp).drawBehind { drawPath(Path().apply { lineTo(size.width, 0f); lineTo(size.width, size.height); close() }, colors.textMuted) })
                Legend(Ef.strings.today)
            }
        }
    }
}

@Composable
private fun Legend(text: String) = Text(text, color = Ef.colors.textMuted, style = EfType.ui, maxLines = 1)

// The three parts below belong to the old design. Pages of other groups still draw them; they go once those are rebuilt.

@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, select: (T) -> Unit) {
    val shape = Cut(10f)
    Row(
        modifier.fillMaxWidth().selectableGroup().background(InkDeep.copy(alpha = 0.88f), shape)
            .border(1.dp, OutlineInk, shape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, (key, label) ->
            Pill(label, key == selected, Modifier.weight(1f), shape = SegmentShape(index == 0, index == options.lastIndex)) { select(key) }
        }
    }
}

@Composable
fun Pill(
    label: String, selected: Boolean, modifier: Modifier = Modifier, outlined: Boolean = false, shape: Shape = Cut(7f), select: () -> Unit,
) {
    val edge = when { selected -> AntiqueBright.copy(alpha = 0.78f); outlined -> OutlineInk; else -> Color.Transparent }
    Box(
        modifier.heightIn(min = 44.dp).clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(Carmine.copy(alpha = 0.88f), CarmineDeep))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .border(0.95.dp, edge, shape)
            .selectable(selected, role = Role.Tab, onClick = select)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) Paper else Muted, fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun DataRow(title: String, detail: String?, value: String, open: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (open == null) Modifier else Modifier.heightIn(min = 48.dp).tactileClickable(pressedScale = .98f, onClick = open)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, Modifier.padding(top = 1.dp), color = Muted, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
        Text(value, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        if (open != null) Sigil("arrow", Muted, Modifier.size(13.dp))
    }
}
