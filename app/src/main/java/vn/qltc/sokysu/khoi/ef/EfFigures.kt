package vn.qltc.sokysu.khoi.ef

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import vn.qltc.sokysu.Rolling
import vn.qltc.sokysu.data.NumberStyle

private val AMOUNTS = NumberStyle.entries.associateWith { style ->
    val (group, mark) = "\\${style.group}" to "\\${style.decimal}"
    Regex("([−+≈-]*[\\s\\u00a0]?[\\d$group]+?)((?:$mark\\d*|${group}000)?[\\s\\u00a0]?\\D{1,4})")
}

/** "42,15 €" → "42" and ",15 €"; "1.250.000 ₫" → "1.250" and ".000 ₫". Anything else stays whole. */
internal fun splitAmount(value: String): Pair<String, String> =
    AMOUNTS.getValue(NumberStyle.current).matchEntire(value)?.let { it.groupValues[1] to it.groupValues[2] } ?: (value to "")

/** Colours of a big number: on the page, gone over its limit, or standing on a yellow slab. */
enum class EfNumberTone { Plain, Alarm, OnSlab }

/**
 * The one oversized number of a screen, on its plate of squares, with a solid label at its foot. Cents, a trailing ".000"
 * and the currency sign are set small. [size] is the digit size and does not grow with the text setting, which the number
 * already dwarfs; it shrinks on its own when the amount is too long for the space. [ink], [chip] and [onChip] replace the colours
 * of [tone] on a surface of another colour, such as a bank card. [share] is the part of the width the digits may take where the
 * label, on its own plate, may go further.
 */
@Composable
fun EfNumber(
    value: String, label: String?, modifier: Modifier = Modifier, size: Dp = 60.dp, tone: EfNumberTone = EfNumberTone.Plain, grid: Boolean = true,
    ink: Color = Color.Unspecified, chip: Color = Color.Unspecified, onChip: Color = Color.Unspecified, share: Float = 1f,
) {
    val colors = Ef.colors
    val digits = ink.takeOrElse { if (tone == EfNumberTone.OnSlab) EfFill.ink else colors.text }
    val back = chip.takeOrElse { when (tone) { EfNumberTone.Plain -> colors.text; EfNumberTone.Alarm -> EfFill.dangerDeep; EfNumberTone.OnSlab -> EfFill.ink } }
    val front = onChip.takeOrElse { when (tone) { EfNumberTone.Plain -> colors.canvas; EfNumberTone.Alarm -> EfFill.white; EfNumberTone.OnSlab -> EfFill.accent } }
    val measurer = rememberTextMeasurer(cacheSize = 12)
    var face by remember { mutableStateOf<NumberFace?>(null) }
    val spoken = if (label == null) value else "$label: $value"
    Layout(
        content = {
            if (label != null) Text(label, Modifier.background(back).padding(horizontal = 8.dp), color = front, style = LABEL, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        modifier = modifier
            .clearAndSetSemantics { contentDescription = spoken }
            .drawBehind { face?.draw(this, digits, grid) },
    ) { measurables, constraints ->
        val foot = measurables.firstOrNull()?.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val wanted = size.toPx()
        var next = NumberFace.measure(value, wanted, measurer, this)
        if (constraints.hasBoundedWidth && next.width > constraints.maxWidth * share)
            next = NumberFace.measure(value, wanted * constraints.maxWidth * share / next.width * .995f, measurer, this)
        val width = maxOf(next.width.roundToInt(), foot?.width ?: 0)
        // A comma among the big digits hangs below them.
        val gap = if (foot == null) 0 else maxOf(4.dp.toPx(), if (',' in splitAmount(value).first) next.digit * .17f + 2.dp.toPx() else 0f).roundToInt()
        val height = next.height.roundToInt() + gap + (foot?.height ?: 0)
        next.left = (width - next.width) / 2
        next.plate = Size(width + 16.dp.toPx(), height - 8.dp.toPx())
        next.dots = gridPoints(next.plate)
        face = next
        layout(width, height) { foot?.place((width - foot.width) / 2, height - foot.height) }
    }
}

/** Heavy 28 sp digits are a little taller than their 32 sp line; Android would push the line above up for them. */
private val TIGHT = Modifier.layout { measurable, constraints ->
    val text = measurable.measure(constraints)
    val line = 32.sp.roundToPx()
    layout(text.width, line) { text.place(0, line - text.height + 1.dp.roundToPx()) }
}

private val LABEL = efStyle(12, 19, FontWeight.Medium, .05.em)

private class NumberFace(val main: TextLayoutResult, val rest: TextLayoutResult?, val digit: Float, val gap: Float) {
    val small = digit * SMALL
    val width = main.size.width + (rest?.let { it.size.width + gap } ?: 0f)
    val height = digit * .8f
    var left = 0f
    var plate = Size.Zero
    var dots = emptyList<Offset>()

    fun draw(scope: DrawScope, ink: Color, grid: Boolean) = with(scope) {
        if (grid) translate(-8.dp.toPx(), -4.dp.toPx()) { drawGrid(dots, ink.copy(alpha = .13f), plate) }
        // Android puts half of the (negative) letter spacing in front of the first digit; the design puts all of it behind.
        drawText(main, ink, Offset(left + digit * .025f, height / 2 + digit * BASELINE_DROP - main.firstBaseline))
        rest?.let {
            drawText(it, ink, Offset(left + main.size.width + gap, small / 2 + small * BASELINE_DROP - it.firstBaseline))
        }
    }

    companion object {
        const val SMALL = .42f

        fun measure(value: String, size: Float, measurer: TextMeasurer, density: Density): NumberFace {
            val (whole, tail) = splitAmount(value)
            fun set(text: String, px: Float, spacing: Float) = measurer.measure(
                text, with(density) { TextStyle(fontFamily = EfFont, fontWeight = FontWeight.Black, fontSize = px.toSp(), letterSpacing = spacing.em).tabular() },
                softWrap = false, maxLines = 1,
            )
            // Decimals follow the digits closely, a sign on its own keeps the space it is written with.
            return NumberFace(set(whole, size, -.05f), if (tail.isEmpty()) null else set(tail.trimStart(), size * SMALL, -.02f), size, size * SMALL * if (tail.firstOrNull()?.isWhitespace() == true) .2f else .07f)
        }
    }
}

/**
 * What a screen is about: a big number on the left, a yellow slab with a second number on the right. The slanted edge moves
 * by itself, so neither the big number nor the corner text ever crosses it. Runs out to both screen edges by default.
 */
@Composable
fun EfHero(
    value: String, label: String, modifier: Modifier = Modifier, alarm: Boolean = false, size: Dp = 92.dp, height: Dp = 218.dp,
    note: String? = null, figure: String? = null, foot: String? = null, bleed: Dp = EfSpace.gutter,
) {
    var edge by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    // The number is large as it is; words grown to the full text setting would only push the edge over.
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) { Layout(
        content = {
            EfNumber(value, label, size = size, tone = if (alarm) EfNumberTone.Alarm else EfNumberTone.Plain)
            // Three lines on the slab, read aloud as one.
            val corner = listOfNotNull(note, figure, foot)
            corner.forEachIndexed { index, line ->
                Text(
                    line, Modifier.clearAndSetSemantics { if (index == 0) contentDescription = corner.joinToString(" ") }.then(if (line == figure) TIGHT else Modifier),
                    color = EfFill.ink, style = if (line == figure) EfType.figure.tabular() else EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        },
        modifier = modifier.efBleed(bleed).fillMaxWidth().drawWithCache {
            val slab = Path().apply {
                moveTo(edge.x, 0f); lineTo(this@drawWithCache.size.width, 0f)
                lineTo(this@drawWithCache.size.width, this@drawWithCache.size.height); lineTo(edge.y, this@drawWithCache.size.height); close()
            }
            val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f), from = Offset(0f, -14.dp.toPx()))
            onDrawBehind { drawSlab(slab, hatch) }
        },
    ) { parts, constraints ->
        val width = constraints.maxWidth
        val left = 28.dp.roundToPx()
        val top = 18.dp.roundToPx()
        val side = 16.dp.roundToPx()
        val digits = parts[0].measure(Constraints(maxWidth = (width * .8f).roundToInt() - left))
        val lines = parts.drop(1).map { it.measure(Constraints(maxWidth = (width * .62f).roundToInt())) }
        val block = lines.sumOf { it.height }
        // Larger text needs more room between the two; the slab simply gets taller.
        val tall = maxOf(height.roundToPx(), top + digits.height + 8.dp.roundToPx() + block + side)
        // The foot of the label is what comes closest to the edge.
        val upper = (top + digits.height).toFloat()
        var from = width * .6855f
        var to = width * .46f
        fun at(y: Float) = from + (to - from) * y / tall
        val clear = left + digits.width + 10.dp.toPx()
        (clear - at(upper)).takeIf { it > 0 }?.let { from += it; to += it }
        var y = tall - side - block
        val starts = lines.map { line -> y.also { y += line.height } }
        lines.forEachIndexed { i, line ->
            val limit = width - side - line.width - 10.dp.toPx()
            if (at(starts[i].toFloat()) > limit) {
                // Turn the edge around the foot of the digits until this line stands on yellow.
                val through = at(upper)
                val slope = (limit - through) / (starts[i] - upper)
                from = through - slope * upper
                to = through + slope * (tall - upper)
            }
        }
        edge = Offset(from, to)
        layout(width, tall) {
            digits.place(left, top)
            lines.forEachIndexed { i, line -> line.place(width - side - line.width, starts[i]) }
        }
    } }
}

/**
 * How much of a limit is used, with a mark where today should be. Both are fractions of the limit; past 1 the whole bar turns
 * red. [description] is read aloud, for example "Đã chi 705,89 € trên 800 €".
 */
@Composable
fun EfGauge(used: Float, description: String, modifier: Modifier = Modifier, today: Float? = null, rolling: Rolling? = null, whole: Long = 1) {
    val colors = Ef.colors
    Spacer(
        modifier.fillMaxWidth().height(10.dp)
            .semantics { contentDescription = description; progressBarRangeInfo = ProgressBarRangeInfo(used.coerceIn(0f, 1f), 0f..1f) }
            .drawBehind {
                val dp = 1.dp.toPx()
                drawRect(colors.borderControl, size = Size(size.width, 4 * dp))
                repeat(10) { drawRect(colors.textMuted, Offset(size.width * it / 10, 5 * dp), Size(dp, 5 * dp)) }
                fun part(value: Double) = (value / whole.coerceAtLeast(1)).coerceIn(0.0, 1.0).toFloat()
                val filled = size.width * (rolling?.let { part(it.value) } ?: used.coerceIn(0f, 1f))
                if (filled > 0) {
                    drawRect(colors.controlRim, Offset(-dp, -dp), Size(filled + 2 * dp, 6 * dp))
                    drawRect(if (used > 1f) EfFill.danger else EfFill.accent, size = Size(filled, 4 * dp))
                }
                // The stretch that was just added is red until it joins the rest.
                if (rolling != null && rolling.moving && rolling.change > 0) {
                    val from = size.width * part(rolling.start)
                    drawRect(EfFill.danger.copy(alpha = 1 - rolling.time), Offset(from, 0f), Size((size.width * part(rolling.end) - from).coerceAtLeast(0f), 4 * dp))
                }
                today?.let { drawRect(colors.text, Offset(size.width * it.coerceIn(0f, 1f), -3 * dp), Size(2 * dp, 13 * dp)) }
            },
    )
}

/** One day on a [EfDays] strip. The foot carries a word, or a tick when [closed]. */
@Immutable
data class EfDay(
    val weekday: String, val number: String, val closed: Boolean = false, val foot: String = "", val current: Boolean = false,
    val ahead: Boolean = false,
)

/** A week as upright cards: big day numbers, the outcome at the foot, a frame around the current one. */
@Composable
fun EfDays(days: List<EfDay>, modifier: Modifier = Modifier, onSelect: ((Int) -> Unit)? = null) {
    val colors = Ef.colors
    val strings = Ef.strings
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(5.dp)) {
        days.forEachIndexed { index, day ->
            val corner = 2.dp
            val ink = if (day.ahead) colors.textMuted else EfFill.ink
            val spoken = listOf(
                strings.today.takeIf { day.current && onSelect == null }.orEmpty(), day.weekday, day.number, if (day.closed) strings.done else day.foot,
            ).filter(String::isNotEmpty).joinToString(", ")
            // The foot of a day that has just been closed snaps shut.
            val shut by animateFloatAsState(if (day.closed) 1f else 0f, spring(dampingRatio = .45f, stiffness = Spring.StiffnessMediumLow), label = "Closed")
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .graphicsLayer { val pop = 1 + .22f * (shut * (1 - shut) * 4).coerceIn(-.3f, 1f); scaleX = pop; scaleY = pop }
                    .then(if (onSelect == null) Modifier else Modifier.selectable(day.current, role = Role.RadioButton, interactionSource = null, indication = null) { onSelect(index) })
                    .clearAndSetSemantics { contentDescription = spoken }
                    .drawBehind {
                        if (!day.current) return@drawBehind
                        val half = 1.dp.toPx()
                        drawRoundRect(
                            if (colors.dark) EfFill.accent else EfFill.ink, Offset(half, half), Size(size.width - 2 * half, size.height - 2 * half),
                            CornerRadius(3.dp.toPx()), Stroke(2 * half),
                        )
                    }
                    // Inside its own cell, so it neither touches the day before nor reaches over the margin.
                    .padding(if (day.current) 3.dp else 0.dp)
                    .then(if (day.ahead) Modifier.efHatch(colors.hatch) else Modifier.background(PAPER, RoundedCornerShape(corner)))
                    .efRim(if (day.ahead && colors.dark) Color.Transparent else colors.controlRim, corner),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(day.weekday, Modifier.padding(top = if (day.current) 2.dp else 5.dp), color = ink, style = EfType.captionStrong, maxLines = 1)
                EfFixedText(day.number, ink, 27.dp, 32.dp, Modifier.padding(horizontal = 1.dp))
                Spacer(Modifier.weight(1f).heightIn(min = 22.dp))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 22.dp)
                        .background(if (day.ahead) Color.Transparent else if (day.current) EfFill.accent else EfFill.slate),
                    Alignment.Center,
                ) {
                    val on = if (day.ahead) colors.textMuted else if (day.current) EfFill.ink else Color(0xFFF2F0F0)
                    if (day.closed) Icon(EfIcons.Check, null, Modifier.size(12.dp), on)
                    else Text(day.foot, color = on, style = EfType.captionStrong, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

private val PAPER = Color(0xFFF0EEEE)

/** Heavy digits that keep their size when the text setting grows, and shrink to fit a narrow cell. */
@Composable
internal fun EfFixedText(text: String, color: Color, size: Dp, line: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 2)
    var drawn by remember { mutableStateOf<TextLayoutResult?>(null) }
    Layout(
        modifier = modifier.drawBehind {
            drawn?.let {
                val px = it.layoutInput.style.fontSize.toPx()
                drawText(it, color, Offset((this.size.width - it.size.width) / 2 + px * .025f, this.size.height / 2 + px * BASELINE_DROP - it.firstBaseline))
            }
        },
    ) { _, constraints ->
        fun set(px: Float) = measurer.measure(
            text, TextStyle(fontFamily = EfFont, fontWeight = FontWeight.Black, fontSize = px.toSp(), letterSpacing = (-.05).em), softWrap = false, maxLines = 1,
        )
        var result = set(size.toPx())
        if (constraints.hasBoundedWidth && result.size.width > constraints.maxWidth) result = set(size.toPx() * constraints.maxWidth / result.size.width * .99f)
        drawn = result
        layout(result.size.width, line.roundToPx()) {}
    }
}

/** A step on an [EfTrack]: its number, what it stands for, and where the user is with it. */
@Immutable
data class EfMilestone(val number: String, val unit: String, val title: String, val note: String = "", val reached: Boolean = false)

/** Milestones on a rail, nearest first. Reached ones carry a yellow head. */
@Composable
fun EfTrack(items: List<EfMilestone>, modifier: Modifier = Modifier) {
    val colors = Ef.colors
    Column(
        modifier.fillMaxWidth().drawBehind {
            drawRect(colors.text, Offset(7.dp.toPx(), 20.dp.toPx()), Size(2.dp.toPx(), size.height - 40.dp.toPx()))
        }.padding(start = 26.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            Box(Modifier.semantics(mergeDescendants = true) {}, Alignment.CenterStart) {
                Box(Modifier.offset(x = (-23).dp).size(12.dp).background(colors.text, CircleShape))
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 68.dp)
                        .background(TRACK_CARD, RoundedCornerShape(4.dp)).efRim(colors.controlRim, 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val head = if (item.reached) EfFill.ink else Color(0xFF3C3C3C)
                    Column(
                        Modifier.width(76.dp).fillMaxHeight().background(if (item.reached) EfFill.accent else Color(0xFFE0DEDE), RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp)),
                        Arrangement.Center, Alignment.CenterHorizontally,
                    ) {
                        EfFixedText(item.number, head, 40.dp, 32.dp)
                        Text(
                            item.unit, Modifier.padding(top = 3.dp).background(Color(0xFF3C3C3C)).padding(horizontal = 8.dp),
                            color = EfFill.white, style = UNIT, maxLines = 1,
                        )
                    }
                    Text(item.title, Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 8.dp), color = EfFill.ink, style = TRACK_TITLE)
                    if (item.note.isNotEmpty())
                        Text(item.note, Modifier.padding(end = 14.dp), color = EfFill.inkMuted, style = EfType.uiStrong.tabular(), maxLines = 1)
                }
            }
        }
    }
}

private val TRACK_CARD = Brush.verticalGradient(listOf(Color(0xFFFFFDFD), Color(0xFFEEECEC)))
private val TRACK_TITLE = efStyle(15, 20, FontWeight.Medium)
private val UNIT = efStyle(12, 18, FontWeight.Medium)

/** Giant faint icon for the lower corner of a screen that has no number and no picture of its own. */
@Composable
fun EfWatermark(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 240.dp) =
    Icon(icon, null, modifier.size(size), Ef.colors.text.copy(alpha = .035f))
