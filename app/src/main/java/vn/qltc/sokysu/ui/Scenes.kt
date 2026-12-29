package vn.qltc.sokysu.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import vn.qltc.sokysu.Crossing
import vn.qltc.sokysu.Entrance
import vn.qltc.sokysu.Passage
import vn.qltc.sokysu.Scenery
import vn.qltc.sokysu.SkinChange
import vn.qltc.sokysu.diamondIn
import vn.qltc.sokysu.orElse
import vn.qltc.sokysu.reachIn
import vn.qltc.sokysu.span
import vn.qltc.sokysu.sparks

/**
 * Tabs glide in with a narrow edge of light. Details open inside a brass ring, and tasks grow out of the carmine seal.
 */
object ClassicScenery : Scenery {
    private val glide = CubicBezierEasing(.2f, .65f, .25f, 1f)
    private val widen = CubicBezierEasing(.35f, 0f, .15f, 1f)
    /** Without a long end, or a tiny ring would linger where it closed. */
    private val narrow = CubicBezierEasing(.4f, 0f, .5f, 1f)

    override fun pace(kind: Passage, opening: Boolean) = when (kind) {
        Passage.BESIDE -> tween<Float>(260, easing = glide)
        Passage.WITHIN -> if (opening) tween(340, easing = widen) else tween(240, easing = narrow)
        Passage.TASK -> if (opening) tween(480, easing = widen) else tween(340, easing = narrow)
        Passage.RENEWED -> tween(280, easing = glide)
    }

    override fun DrawScope.above(crossing: Crossing, page: DrawScope.() -> Unit) {
        val shown = crossing.shown
        when (crossing.kind) {
            Passage.BESIDE -> {
                val fromRight = crossing.way > 0
                val edge = size.width * if (fromRight) 1f - shown else shown
                val drift = crossing.way * (1f - shown) * 14.dp.toPx()
                clipRect(left = if (fromRight) edge else 0f, right = if (fromRight) size.width else edge) {
                    translate(left = drift) { page() }
                }
                val light = sin(PI * shown).toFloat()
                val gleam = 13.dp.toPx()
                clipRect {
                    translate(left = edge - gleam) {
                        scale(2 * gleam / size.width, 1f, Offset.Zero) {
                            drawRect(if (fromRight) washRight else washLeft, alpha = .35f * light)
                        }
                    }
                    drawLine(AntiqueBright, Offset(edge, 0f), Offset(edge, size.height), 1.dp.toPx(), alpha = .58f * light)
                }
            }
            Passage.WITHIN -> {
                val middle = crossing.origin.orElse(center)
                val radius = ring(middle, shown)
                clipPath(circle(middle, radius)) { scale(.9f + .1f * shown, middle) { page() } }
                brassRing(middle, radius, shown)
            }
            Passage.TASK -> {
                val middle = crossing.origin.orElse(Offset(center.x, size.height * .93f))
                drawRect(InkDeep, alpha = .6f * shown)
                seal(middle, shown) { scale(.86f + .14f * shown, middle) { page() } }
            }
            Passage.RENEWED -> {
                val y = size.height * shown
                clipRect(bottom = y) { page() }
                translate(top = y) { scale(1f, 34.dp.toPx() / size.height, Offset.Zero) { translate(top = -size.height) { drawRect(FOIL, alpha = .22f) } } }
                drawLine(AntiqueBright, Offset(0f, y), Offset(size.width, y), 1.6.dp.toPx())
                drawDiamond(Offset(center.x, y), 5.dp.toPx(), AntiqueBright)
            }
        }
    }

    override fun DrawScope.below(crossing: Crossing, page: DrawScope.() -> Unit) {
        val shown = crossing.shown
        when (crossing.kind) {
            Passage.BESIDE -> {
                val fromRight = crossing.way > 0
                val edge = size.width * if (fromRight) 1f - shown else shown
                clipRect(left = if (fromRight) 0f else edge, right = if (fromRight) edge else size.width) {
                    translate(left = -crossing.way * shown * 9.dp.toPx()) { page() }
                    drawRect(InkDeep, alpha = .24f * shown)
                }
            }
            Passage.WITHIN -> {
                val middle = crossing.origin.orElse(center)
                clipPath(circle(middle, ring(middle, shown)), ClipOp.Difference) {
                    scale(1 + .06f * shown, middle) { page() }
                    drawRect(InkDeep, alpha = .5f * shown)
                }
            }
            Passage.RENEWED -> clipRect(top = size.height * shown) { page() }
            Passage.TASK -> page()
        }
    }

    override fun turning(way: Float, done: () -> Float) = Modifier.graphicsLayer {
        val rest = 1 - done()
        alpha = 1 - rest * rest
        translationX = way * rest * 16 * density
    }

    private fun DrawScope.ring(middle: Offset, shown: Float) = (middle.reachIn(size) + 24.dp.toPx()) * shown

    private val washRight = Brush.horizontalGradient(0f to Color.Transparent, .5f to AntiqueBright, 1f to Color.Transparent)
    private val washLeft = Brush.horizontalGradient(0f to Color.Transparent, .5f to CarmineBright, 1f to Color.Transparent)
    private val FOIL = Brush.verticalGradient(listOf(AntiqueBright.copy(alpha = 0f), AntiqueBright))
}

internal fun circle(middle: Offset, radius: Float) = Path().apply { addOval(Rect(middle, radius)) }

internal fun diamond(middle: Offset, radius: Float) = Path().apply {
    moveTo(middle.x, middle.y - radius); lineTo(middle.x + radius, middle.y); lineTo(middle.x, middle.y + radius); lineTo(middle.x - radius, middle.y); close()
}

/** The graduated ring of the astrolabe around what it lets you see. It turns while it widens. */
internal fun DrawScope.brassRing(middle: Offset, radius: Float, shown: Float) {
    drawCircle(Carmine, radius + 9.dp.toPx(), middle, .22f, Stroke(18.dp.toPx()))
    drawCircle(CarmineBright, radius + 18.dp.toPx(), middle, .7f, Stroke(1.dp.toPx()))
    drawCircle(AntiqueBright, radius, middle, 1f, Stroke(2.4.dp.toPx()))
    rotate(80 * shown, middle) {
        repeat(48) { i ->
            val angle = i * PI / 24
            val out = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            if (i % 12 == 0) drawDiamond(middle + out * (radius + 9.dp.toPx()), 6.dp.toPx(), AntiqueBright)
            else drawLine(Antique, middle + out * (radius + 3.dp.toPx()), middle + out * (radius + (if (i % 4 == 0) 14 else 8).dp.toPx()), 1.2.dp.toPx(), alpha = .85f)
        }
    }
}

/** The rim runs ahead and is thinnest at the start, when it is as small as the seal itself. */
private fun DrawScope.sealRim(shown: Float) = 30.dp.toPx() * (.35f + .65f * shown)

/** A diamond with a carmine rim that opens on [inside], from nothing at 0 to the whole screen at 1. */
internal fun DrawScope.seal(middle: Offset, shown: Float, inside: DrawScope.() -> Unit) {
    val radius = middle.diamondIn(size) * shown + 1
    val outer = radius + sealRim(shown)
    drawPath(diamond(middle, outer), RIM)
    drawDiamond(middle, outer, AntiqueBright, strokeOnly = true, strokeWidth = 1.6.dp.toPx())
    clipPath(diamond(middle, radius)) { drawRect(Ink); inside() }
    drawDiamond(middle, radius, AntiqueBright, strokeOnly = true, strokeWidth = 2.6.dp.toPx())
    for (corner in listOf(Offset(0f, -1f), Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f))) drawDiamond(middle + corner * outer, 7.dp.toPx(), AntiqueBright)
}

private val RIM = Brush.linearGradient(listOf(CarmineBright, CarmineDeep, Carmine))

/**
 * The classic skin closes the other one like an eye, down to the point that was touched. What is left is the night sky with the
 * astrolabe, and a carmine seal opens in its middle on the ledger.
 */
object ClassicEntrance : Entrance {
    override fun DrawScope.leaving(change: SkinChange, app: DrawScope.() -> Unit) {
        val middle = change.origin.orElse(center)
        val left = 1 - close.transform(change.covered.span(0f, .72f))
        if (left > 0f) clipPath(circle(middle, middle.reachIn(size) * left)) { scale(1.3f - .3f * left, middle) { app() } }
    }

    override fun DrawScope.arriving(change: SkinChange, app: DrawScope.() -> Unit) = seal(center, open.transform(change.opened)) { scale(1.14f - .14f * open.transform(change.opened), center) { app() } }

    override fun DrawScope.picture(change: SkinChange, text: TextMeasurer, title: String, line: String) {
        val middle = change.origin.orElse(center)
        val left = 1 - close.transform(change.covered.span(0f, .72f))
        val open = open.transform(change.opened)
        if (left > 0f) clipPath(circle(middle, middle.reachIn(size) * left), ClipOp.Difference) { night(change, text, title, line) }
        else if (open == 0f) night(change, text, title, line)
        else clipPath(diamond(center, center.diamondIn(size) * open + sealRim(open)), ClipOp.Difference) { night(change, text, title, line) }
        if (left > 0f) brassRing(middle, middle.reachIn(size) * left, 1 - left)
        // Where the eye closed, a spark is left.
        translate(middle.x - center.x, middle.y - center.y) { sparks(change.covered.span(.66f, 1f), listOf(AntiqueBright, Antique, CarmineBright), 26, reach = 130.dp.toPx()) }
    }

    private fun DrawScope.night(change: SkinChange, text: TextMeasurer, title: String, line: String) {
        val into = change.covered
        val out = change.opened
        drawRect(InkDeep)
        drawRect(Brush.radialGradient(listOf(Carmine.copy(alpha = .42f), CarmineDeep.copy(alpha = .16f), Color.Transparent), center, size.height * .55f), alpha = into)
        repeat(34) { i ->
            val at = Offset(size.width * ((i * .7549f) % 1f), size.height * ((i * .5698f + .07f) % 1f))
            drawDiamond(at, (1f + i % 3).dp.toPx(), (if (i % 5 == 0) Rose else AntiqueBright).copy(alpha = (.25f + .5f * ((i * .27f) % 1f)) * into))
        }
        for ((i, radius) in listOf(168f, 138f, 196f).withIndex()) {
            val r = radius.dp.toPx() * (1 + .5f * open.transform(out))
            val drawn = close.transform(into.span(.1f + .08f * i, 1f))
            rotate((if (i == 1) -1 else 1) * (70 * into + 50 * out) - 90, center) {
                drawArc(if (i == 1) CarmineBright else Antique, 0f, 360 * drawn, false, center - Offset(r, r), Size(2 * r, 2 * r), alpha = .7f, style = Stroke((1.6f - .4f * i).dp.toPx()))
                repeat(36) { n ->
                    if (n / 36f > drawn) return@repeat
                    val out2 = Offset(cos(n * PI / 18).toFloat(), sin(n * PI / 18).toFloat())
                    if (n % 9 == 0) drawDiamond(center + out2 * r, 4.4.dp.toPx(), AntiqueBright)
                    else drawLine(Antique, center + out2 * r, center + out2 * (r - 6.dp.toPx()), 1.dp.toPx(), alpha = .5f)
                }
            }
        }
        val shown = close.transform(into.span(.42f, .9f))
        if (shown == 0f) return
        val large = text.measure(title, TextStyle(fontFamily = headingFont, fontWeight = FontWeight.ExtraBold, fontSize = 46.sp), maxLines = 1, softWrap = false)
        val small = text.measure(line, TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 1.sp), maxLines = 1, softWrap = false)
        val rise = (1 - shown) * 26.dp.toPx()
        drawText(large, AntiqueBright, Offset(center.x - large.size.width / 2f, center.y - large.size.height * .62f + rise), alpha = shown)
        val rule = center.y + large.size.height * .5f
        val wide = 74.dp.toPx() * shown
        drawLine(CarmineBright, Offset(center.x - wide, rule), Offset(center.x + wide, rule), 1.6.dp.toPx())
        drawDiamond(Offset(center.x, rule), 5.dp.toPx(), AntiqueBright)
        drawText(small, Paper, Offset(center.x - small.size.width / 2f, rule + 12.dp.toPx() - rise * .5f), alpha = shown * .85f)
    }

    private val close = CubicBezierEasing(.5f, 0f, .15f, 1f)
    private val open = CubicBezierEasing(.55f, 0f, .15f, 1f)
}
