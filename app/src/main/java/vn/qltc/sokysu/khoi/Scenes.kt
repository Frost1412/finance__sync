package vn.qltc.sokysu.khoi

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.roundToInt
import vn.qltc.sokysu.Crossing
import vn.qltc.sokysu.Entrance
import vn.qltc.sokysu.Passage
import vn.qltc.sokysu.Scenery
import vn.qltc.sokysu.SkinChange
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efStyle
import vn.qltc.sokysu.orElse
import vn.qltc.sokysu.span

/**
 * The block skin is a machine: a page is cut into rows that run through one after another, each pulled by a slab. What is opened
 * from a page is driven in behind a slanted yellow bar, and a task is put up column by column.
 */
object BlockScenery : Scenery {
    private const val ROWS = 7
    private const val COLUMNS = 5
    private val drive = CubicBezierEasing(.45f, 0f, .12f, 1f)

    override fun pace(kind: Passage, opening: Boolean) = when (kind) {
        Passage.BESIDE -> tween<Float>(480, easing = CubicBezierEasing(.3f, .1f, .3f, 1f))
        Passage.WITHIN -> tween(if (opening) 420 else 340, easing = drive)
        Passage.TASK -> tween(if (opening) 460 else 340, easing = CubicBezierEasing(.3f, .1f, .3f, 1f))
        Passage.RENEWED -> tween(380, easing = drive)
    }

    override fun DrawScope.above(crossing: Crossing, page: DrawScope.() -> Unit) {
        val shown = crossing.shown
        when (crossing.kind) {
            Passage.BESIDE -> clipRect {
                val hatch = (this as Density).efHatch(HATCH)
                rows(shown) { row, top, bottom, at ->
                    val x = crossing.way * (1 - at) * (size.width + slab)
                    translate(x) { clipRect(0f, top, size.width, bottom) { page() } }
                    if (at < 1f) slab(row, Offset(if (crossing.way > 0) x - slab else x + size.width, top), Size(slab, bottom - top), hatch)
                }
            }
            Passage.WITHIN -> {
                val edge = edge(shown)
                clipPath(slanted(edge, size.width * 2)) { translate((1 - shown) * size.width * .3f) { page() } }
                val hatch = (this as Density).efHatch(HATCH)
                val bar = slanted(edge - 30.dp.toPx(), 30.dp.toPx())
                drawPath(bar, EfFill.accent)
                drawPath(bar, hatch)
                drawPath(slanted(edge - 38.dp.toPx(), 4.dp.toPx()), EfFill.groove)
            }
            Passage.TASK -> {
                drawRect(Color.Black, alpha = .45f * shown)
                val from = (crossing.origin.orElse(center).x / size.width * COLUMNS - .5f).coerceIn(0f, COLUMNS - 1f)
                val cap = 16.dp.toPx()
                repeat(COLUMNS) { i ->
                    val left = (size.width * i / COLUMNS).roundToInt().toFloat()
                    val right = (size.width * (i + 1) / COLUMNS).roundToInt().toFloat()
                    val start = abs(i - from) * .085f
                    val y = (1 - FastOutSlowInEasing.transform(shown.span(start, start + .6f))) * (size.height + cap)
                    translate(0f, y) { clipRect(left, 0f, right, size.height) { page() } }
                    if (y > 0f) drawRect(if (i % 2 == 0) EfFill.accent else EfFill.groove, Offset(left, y - cap), Size(right - left, cap))
                }
            }
            Passage.RENEWED -> {
                val y = size.height * shown
                clipRect(bottom = y) { page() }
                drawRect(EfFill.accent, Offset(0f, y - 5.dp.toPx()), Size(size.width, 10.dp.toPx()))
            }
        }
    }

    override fun DrawScope.below(crossing: Crossing, page: DrawScope.() -> Unit) {
        val shown = crossing.shown
        when (crossing.kind) {
            Passage.BESIDE -> clipRect {
                rows(shown) { _, top, bottom, at ->
                    if (at < 1f) translate(-crossing.way * at * (size.width + slab)) { clipRect(0f, top, size.width, bottom) { page() } }
                }
            }
            Passage.WITHIN -> clipPath(slanted(edge(shown) - size.width * 3, size.width * 3)) { translate(-shown * size.width * .3f) { page() } }
            Passage.RENEWED -> clipRect(top = size.height * shown) { page() }
            Passage.TASK -> page()
        }
    }

    /** One short, hard cut to the side. */
    override fun turning(way: Float, done: () -> Float) = Modifier.drawWithContent {
        val at = done()
        if (at == 1f || way == 0f) return@drawWithContent drawContent()
        val hidden = (1 - at) * size.width
        clipRect(if (way > 0) hidden else 0f, -size.height, if (way > 0) size.width else size.width - hidden, size.height * 2) {
            translate(way * (1 - at) * 64.dp.toPx()) { this@drawWithContent.drawContent() }
        }
    }

    private val DrawScope.slab get() = 44.dp.toPx()

    /** Whole pixels, or the page behind would shine through as lines. */
    private inline fun DrawScope.rows(shown: Float, row: (Int, Float, Float, Float) -> Unit) = repeat(ROWS) { i ->
        row(i, (size.height * i / ROWS).roundToInt().toFloat(), (size.height * (i + 1) / ROWS).roundToInt().toFloat(), FastOutSlowInEasing.transform(shown.span(.06f * i, .06f * i + .62f)))
    }

    private fun DrawScope.slab(row: Int, at: Offset, size: Size, hatch: Brush) {
        drawRect(when (row % 3) { 0 -> EfFill.accent; 1 -> EfFill.paper; else -> EfFill.groove }, at, size)
        if (row % 3 == 0) drawRect(hatch, at, size)
    }

    private val DrawScope.slant get() = size.height * .2f

    /** The foot of the slanted edge; both the bar and the edge are out of sight at either end. */
    private fun DrawScope.edge(shown: Float) = (size.width + 40.dp.toPx()) * (1 - shown) - slant * shown

    /** Everything between the slanted line with its foot at [x] and the one [width] further. */
    private fun DrawScope.slanted(x: Float, width: Float) = Path().apply {
        moveTo(x + slant, 0f); lineTo(x + slant + width, 0f); lineTo(x + width, size.height); lineTo(x, size.height); close()
    }

    private val HATCH = Color.Black.copy(alpha = .16f)
}

/**
 * The block skin runs over the other one like a conveyor: every row pushes the old picture out with a yellow slab, the slabs join
 * into one board with its name, and leave again with the new app in tow. Rows next to each other run in opposite directions.
 */
object BlockEntrance : Entrance {
    private const val ROWS = 7

    override fun DrawScope.leaving(change: SkinChange, app: DrawScope.() -> Unit) = rows(change, change.covered) { way, top, bottom, at ->
        if (at < 1f) translate(way * at * size.width) { clipRect(0f, top, size.width, bottom) { app() } }
    }

    override fun DrawScope.arriving(change: SkinChange, app: DrawScope.() -> Unit) = rows(change, change.opened) { way, top, bottom, at ->
        if (at > 0f) translate(-way * (1 - at) * size.width) { clipRect(0f, top, size.width, bottom) { app() } }
    }

    override fun DrawScope.picture(change: SkinChange, text: TextMeasurer, title: String, line: String) {
        val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f))
        val large = text.measure(title.uppercase(), efStyle(92, 100, FontWeight.Black, (-.02).em), maxLines = 1, softWrap = false)
        val small = text.measure("// " + line.uppercase(), efStyle(18, 24, FontWeight.Bold), maxLines = 1, softWrap = false)
        val opening = change.opened > 0f
        rows(change, if (opening) change.opened else change.covered) { way, top, bottom, at ->
            if (at == if (opening) 1f else 0f) return@rows
            val x = if (opening) way * at * size.width else -way * (1 - at) * size.width
            translate(x) {
                clipRect(0f, top, size.width, bottom) { board(change, hatch, large, small) }
                // The joint between a slab and what it pushes or pulls.
                if (at > 0f && at < 1f) {
                    val wide = 12.dp.toPx()
                    drawRect(EfFill.ink, Offset(if (way > 0 == opening) -wide else size.width, top), Size(wide, bottom - top))
                }
            }
        }
    }

    private fun DrawScope.board(change: SkinChange, hatch: Brush, large: TextLayoutResult, small: TextLayoutResult) {
        drawRect(EfFill.slab)
        drawRect(hatch)
        // A black band through the middle, cut along the slant every slab of this skin has.
        val half = 78.dp.toPx()
        val lean = 34.dp.toPx()
        val middle = center.y
        drawPath(Path().apply {
            moveTo(0f, middle - half); lineTo(size.width, middle - half - lean); lineTo(size.width, middle + half - lean); lineTo(0f, middle + half); close()
        }, EfFill.ink)
        val left = 24.dp.toPx()
        val fit = minOf(1f, (size.width - left * 2) / large.size.width)
        rotate(-Math.toDegrees(atan(lean / size.width).toDouble()).toFloat(), Offset(0f, middle)) {
            scale(fit, Offset(left, middle)) { drawText(large, EfFill.slab, Offset(left, middle - large.size.height / 2f)) }
            drawText(small, EfFill.ink, Offset(left, middle - half - small.size.height - 12.dp.toPx()))
            // Ten teeth that fill up while the board stands.
            val tooth = (size.width - left * 2) / 10
            val filled = change.covered.span(.35f, 1f) * 10
            repeat(10) { i -> drawRect(EfFill.ink, Offset(left + tooth * i, middle + half + 14.dp.toPx()), Size(tooth - 5.dp.toPx(), 12.dp.toPx()), alpha = .16f + .84f * (filled - i).coerceIn(0f, 1f)) }
        }
        val mark = 26.dp.toPx()
        repeat(3) { i -> chevron(Offset(size.width - left - mark * (3 - i), size.height * .84f), mark) }
    }

    private fun DrawScope.chevron(at: Offset, wide: Float) = drawPath(Path().apply {
        moveTo(at.x, at.y); lineTo(at.x + wide * .4f, at.y); lineTo(at.x + wide, at.y + wide); lineTo(at.x + wide * .4f, at.y + wide * 2)
        lineTo(at.x, at.y + wide * 2); lineTo(at.x + wide * .6f, at.y + wide); close()
    }, EfFill.ink)

    /** The row that was touched goes first, the others follow to both sides of it. */
    private inline fun DrawScope.rows(change: SkinChange, time: Float, row: (Int, Float, Float, Float) -> Unit) {
        val first = change.origin.orElse(center).y / size.height * ROWS - .5f
        repeat(ROWS) { i ->
            val start = abs(i - first).coerceAtMost(6f) * .06f
            row(if (i % 2 == 0) 1 else -1, (size.height * i / ROWS).roundToInt().toFloat(), (size.height * (i + 1) / ROWS).roundToInt().toFloat(), run.transform(time.span(start, start + .64f)))
        }
    }

    private val run = CubicBezierEasing(.6f, 0f, .15f, 1f)
}
