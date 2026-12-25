package vn.qltc.sokysu.khoi.ef

import android.graphics.BlurMaskFilter
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** How a motif fades out: a CSS gradient angle and (position, opacity) stops. */
class EfFade(internal val angle: Float, internal vararg val stops: Pair<Float, Float>)

/**
 * Contour lines are two thousand line segments, so they are rendered once per size into an alpha-only bitmap, fade and
 * rounded corners included. Drawing one afterwards is a single tinted image: no clip, no mask, no extra layer.
 */
private object ContourCache {
    private val contour: Path by lazy(LazyThreadSafetyMode.NONE) { PathParser().parsePathString(CONTOUR_PATH).toPath() }
    private val images = object : LruCache<String, ImageBitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height
    }

    fun get(width: Int, height: Int, tile: Float, alignX: Float, alignY: Float, fade: EfFade?, corner: Float): ImageBitmap {
        val key = "$width $height $tile $alignX $alignY $corner ${fade?.angle} ${fade?.stops?.joinToString()}"
        images.get(key)?.let { return it }
        return render(width, height, tile, (width - tile) * alignX, (height - tile) * alignY, fade, corner).also { images.put(key, it) }
    }

    private fun render(width: Int, height: Int, tile: Float, left: Float, top: Float, fade: EfFade?, corner: Float): ImageBitmap {
        val image = ImageBitmap(width, height, ImageBitmapConfig.Alpha8)
        val canvas = Canvas(image)
        val lines = Path()
        val scaled = Path().apply { addPath(contour); transform(Matrix().apply { scale(tile / 320f, tile / 320f) }) }
        var y = top - ceil(top / tile) * tile
        while (y < height) {
            var x = left - ceil(left / tile) * tile
            while (x < width) { lines.addPath(scaled, Offset(x, y)); x += tile }
            y += tile
        }
        if (corner > 0) canvas.clipPath(
            Path().apply { addRoundRect(RoundRect(Size(width.toFloat(), height.toFloat()).toRect(), CornerRadius(corner))) },
        )
        canvas.drawPath(lines, Paint().apply {
            style = PaintingStyle.Stroke
            strokeWidth = 1.1f * tile / 320f
            fade?.let {
                val (start, end) = cssLine(it.angle, width.toFloat(), height.toFloat())
                shader = LinearGradientShader(start, end, it.stops.map { s -> Color.Black.copy(alpha = s.second) }, it.stops.map { s -> s.first })
            }
        })
        return image
    }
}

/** Start and end of a CSS gradient line at [degrees] across a box. */
internal fun cssLine(degrees: Float, width: Float, height: Float): Pair<Offset, Offset> {
    val angle = Math.toRadians(degrees.toDouble())
    val direction = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
    val half = (abs(width * direction.x) + abs(height * direction.y)) / 2
    val center = Offset(width / 2, height / 2)
    return center - direction * half to center + direction * half
}

/** Contour lines over the whole element, inset by [inset]. [tile] is the size of one repeat; align works like a CSS background position. */
fun Modifier.efContour(
    color: Color, tile: Dp, alignX: Float = .5f, alignY: Float = .5f, fade: EfFade? = null, inset: Dp = 0.dp, corner: Dp = 0.dp,
): Modifier = drawWithCache {
    val edge = inset.toPx()
    val image = contourImage(Size(size.width - edge * 2, size.height - edge * 2), tile.toPx(), alignX, alignY, fade, corner.toPx())
    val tint = ColorFilter.tint(color)
    onDrawBehind { image?.let { drawImage(it, Offset(edge, edge), colorFilter = tint) } }
}

internal fun contourImage(area: Size, tile: Float, alignX: Float, alignY: Float, fade: EfFade?, corner: Float = 0f): ImageBitmap? {
    val width = area.width.roundToInt()
    val height = area.height.roundToInt()
    return if (width <= 0 || height <= 0) null else ContourCache.get(width, height, tile, alignX, alignY, fade, minOf(corner, height / 2f))
}

/** Hairlines at 45 degrees, [line] thick, one every [period] measured across them, the first one through [from]. */
fun Density.efHatch(color: Color, period: Dp = 5.dp, line: Dp = 1.dp, from: Offset = Offset.Zero): Brush {
    val step = period.toPx() / sqrt(2f)
    val none = color.copy(alpha = 0f)
    return Brush.linearGradient(
        0f to color, line / period to color, line / period to none, 1f to none,
        start = from, end = from + Offset(step, step), tileMode = TileMode.Repeated,
    )
}

fun Modifier.efHatch(color: Color, period: Dp = 5.dp, line: Dp = 1.dp): Modifier = drawWithCache {
    val brush = (this as Density).efHatch(color, period, line)
    onDrawBehind { drawRect(brush) }
}

/**
 * The yellow slab that marks what a screen is about, cut along one slanted edge: it covers everything right of the line from
 * [top] to [bottom], both fractions of the width. [mirrored] puts it on the left instead.
 */
fun Modifier.efSlab(top: Float, bottom: Float, mirrored: Boolean = false, color: Color = EfFill.slab): Modifier = drawWithCache {
    val far = if (mirrored) 0f else size.width
    val slab = Path().apply {
        moveTo(size.width * top, 0f); lineTo(far, 0f); lineTo(far, size.height); lineTo(size.width * bottom, size.height); close()
    }
    val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f))
    onDrawBehind { drawSlab(slab, hatch, color) }
}

internal fun DrawScope.drawSlab(slab: Path, hatch: Brush, color: Color = EfFill.slab) = clipRect {
    drawPath(slab, color)
    drawPath(slab, hatch)
}

/** Squares of 5 dp every 8 dp, the plate behind a big number. One draw call however many squares there are. */
fun Modifier.efGrid(color: Color): Modifier = drawWithCache {
    val dots = gridPoints(size)
    onDrawBehind { drawGrid(dots, color, size) }
}

internal fun Density.gridPoints(area: Size): List<Offset> {
    val step = 8.dp.toPx()
    val half = 2.5.dp.toPx()
    return List(ceil(area.height / step).toInt()) { row -> List(ceil(area.width / step).toInt()) { Offset(it * step + half, row * step + half) } }.flatten()
}

internal fun DrawScope.drawGrid(points: List<Offset>, color: Color, area: Size) =
    clipRect(0f, 0f, area.width, area.height) { drawPoints(points, PointMode.Points, color, 5.dp.toPx(), StrokeCap.Square) }

/** Decorative bar code, [height] tall; its width follows at 7 to 1. */
@Composable
fun EfBarcode(color: Color, modifier: Modifier = Modifier, height: Dp = 7.dp) =
    Canvas(modifier.size(height * 7, height)) { drawBarcode(color, Offset.Zero, height.toPx()) }

private val barcode: Path by lazy(LazyThreadSafetyMode.NONE) { PathParser().parsePathString(BARCODE_PATH).toPath() }

internal fun DrawScope.drawBarcode(color: Color, at: Offset, height: Float) = drawContext.canvas.run {
    save()
    translate(at.x, at.y)
    scale(height / 20f, height / 20f, Offset.Zero) { drawPath(barcode, color) }
    restore()
}

/** Short dashes that end a rule: 2 dp on, 2 dp off, right-aligned to [right]. */
internal fun DrawScope.drawBreak(color: Color, right: Float, top: Float, width: Dp, height: Dp) {
    val dash = 2.dp.toPx()
    val y = top + height.toPx() / 2
    drawLine(color, Offset(right - width.toPx(), y), Offset(right, y), height.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
}

/** The CSS box shadow `0 [y] [blur] black`, drawn around a rounded box. */
internal fun Modifier.efShadow(opacity: Float, corner: Dp, y: Dp = 2.dp, blur: Dp = 6.dp): Modifier = if (opacity == 0f) this else drawWithCache {
    val paint = shadowPaint(opacity, blur)
    val drop = y.toPx()
    val radius = minOf(corner.toPx(), size.minDimension / 2)
    onDrawBehind { drawIntoCanvas { it.drawRoundRect(0f, drop, size.width, size.height + drop, radius, radius, paint) } }
}

internal fun Density.shadowPaint(opacity: Float, blur: Dp = 6.dp) = Paint().apply {
    color = Color.Black.copy(alpha = opacity)
    val sigma = blur.toPx() / 2
    asFrameworkPaint().maskFilter = BlurMaskFilter(((sigma - .5f) / .57735f).coerceAtLeast(.5f), BlurMaskFilter.Blur.NORMAL)
}

/** A hairline just inside a rounded box, like an inset box shadow without blur. */
internal fun DrawScope.drawRim(color: Color, corner: Float, width: Dp = 1.dp, inset: Float = 0f) {
    if (color.alpha == 0f) return
    val line = width.toPx()
    val edge = inset + line / 2
    drawRoundRect(
        color, Offset(edge, edge), Size(size.width - edge * 2, size.height - edge * 2),
        CornerRadius((minOf(corner, size.minDimension / 2) - edge).coerceAtLeast(0f)), Stroke(line),
    )
}

internal fun Modifier.efRim(color: Color, corner: Dp = 0.dp, width: Dp = 1.dp): Modifier = drawBehind { drawRim(color, corner.toPx(), width) }

/** Lets one element run out to the screen edges although its parent has side margins. */
fun Modifier.efBleed(by: Dp = EfSpace.gutter): Modifier = layout { measurable, constraints ->
    val side = by.roundToPx()
    val width = constraints.maxWidth + side * 2
    val placeable = measurable.measure(if (constraints.hasBoundedWidth) constraints.copy(minWidth = width, maxWidth = width) else constraints)
    layout(placeable.width - side * 2, placeable.height) { placeable.placeRelative(-side, 0) }
}
