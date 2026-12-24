package vn.qltc.sokysu.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import vn.qltc.sokysu.R

// Fantasy / JRPG Dark Brass & Jade HUD Palette
val InkDeep = Color(0xFF090C0D)
val Ink = Color(0xFF0E1314)
val Panel = Color(0xFF172022)
val PanelRaised = Color(0xFF212D2F)
val OutlineInk = Color(0xFF394746)
val Paper = Color(0xFFF6E9CE)
val Muted = Color(0xFFB4B3A2)
val Antique = Color(0xFFE5C37E)
val AntiqueBright = Color(0xFFF8E2B0)
val Carmine = Color(0xFFBA3C38)
val CarmineDeep = Color(0xFF7B2120)
val Rose = Color(0xFFF8A193)
val Jade = Color(0xFF7ECAB2)
val JadeBright = Color(0xFFB4ECDA)
val JadeDeep = Color(0xFF3B7A68)

@OptIn(ExperimentalTextApi::class)
val headingFont = FontFamily(
    Font(
        R.font.playfair_display, weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.ExtraBold.weight)),
    ),
)

@Composable
fun LedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Jade, onPrimary = InkDeep, secondary = Antique, tertiary = Rose,
            background = Ink, surface = Panel, surfaceVariant = PanelRaised,
            onBackground = Paper, onSurface = Paper, onSurfaceVariant = Muted, outline = OutlineInk,
            error = Rose,
        ),
        content = content,
    )
}

/** Octagonal chamfered RPG frame (cuts top-right & bottom-left by default, or all 4 when balanced). */
class Cut(private val corner: Float = 12f, private val allCorners: Boolean = false) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { corner.dp.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2)
        return Outline.Generic(Path().apply {
            if (allCorners) {
                moveTo(c, 0f)
                lineTo(size.width - c, 0f)
                lineTo(size.width, c)
                lineTo(size.width, size.height - c)
                lineTo(size.width - c, size.height)
                lineTo(c, size.height)
                lineTo(0f, size.height - c)
                lineTo(0f, c)
            } else {
                moveTo(0f, 0f)
                lineTo(size.width - c, 0f)
                lineTo(size.width, c)
                lineTo(size.width, size.height)
                lineTo(c, size.height)
                lineTo(0f, size.height - c)
            }
            close()
        })
    }
}

/** Crisp diamond seal shape used for icon crests and the floating royal seal CTA. */
class DiamondShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        return Outline.Generic(Path().apply {
            moveTo(cx, 0f)
            lineTo(size.width, cy)
            lineTo(cx, size.height)
            lineTo(0f, cy)
            close()
        })
    }
}

/** Tactile spring press scale + subtle glow feedback without altering layout bounds. */
@Composable
fun Modifier.tactileClickable(
    role: Role = Role.Button,
    pressedScale: Float = 0.965f,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "TactileScale",
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = source, indication = null, role = role, onClick = onClick)
}

/** Draws engraved brass corner brackets and subtle inner bevel sheen over any panel. */
fun Modifier.hudFiligree(
    accent: Color = Antique,
    bracketLength: Dp = 11.dp,
    inset: Dp = 4.dp,
    cornerCut: Dp = 12.dp,
    showSheen: Boolean = true,
    allCorners: Boolean = false,
): Modifier = drawWithContent {
    drawContent()
    val pad = inset.toPx()
    val len = bracketLength.toPx().coerceAtMost(minOf(size.width, size.height) * 0.25f)
    val stroke = 1.25.dp.toPx()
    val cut = cornerCut.toPx()

    if (showSheen) {
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, accent.copy(alpha = 0.42f), Color.Transparent),
                startX = pad, endX = size.width - cut,
            ),
            start = Offset(pad, 1.dp.toPx()),
            end = Offset(size.width - cut, 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
    }

    val col = accent.copy(alpha = 0.72f)
    // Top-left corner bracket
    if (!allCorners) {
        drawLine(col, Offset(pad, pad + len), Offset(pad, pad), stroke, StrokeCap.Square)
        drawLine(col, Offset(pad, pad), Offset(pad + len, pad), stroke, StrokeCap.Square)
        drawDiamond(Offset(pad, pad), 1.9.dp.toPx(), accent)
    }
    // Bottom-right corner bracket
    if (!allCorners) {
        drawLine(col, Offset(size.width - pad - len, size.height - pad), Offset(size.width - pad, size.height - pad), stroke, StrokeCap.Square)
        drawLine(col, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), stroke, StrokeCap.Square)
        drawDiamond(Offset(size.width - pad, size.height - pad), 1.9.dp.toPx(), accent)
    }
    // Top-right & bottom-left subtle chamfer highlights
    drawLine(
        accent.copy(alpha = 0.55f),
        Offset(size.width - cut - 1.dp.toPx(), 1.dp.toPx()),
        Offset(size.width - 1.dp.toPx(), cut + 1.dp.toPx()),
        strokeWidth = 1.2.dp.toPx(),
    )
    drawLine(
        accent.copy(alpha = 0.45f),
        Offset(1.dp.toPx(), size.height - cut - 1.dp.toPx()),
        Offset(cut + 1.dp.toPx(), size.height - 1.dp.toPx()),
        strokeWidth = 1.2.dp.toPx(),
    )
}

fun DrawScope.drawDiamond(center: Offset, radius: Float, color: Color, strokeOnly: Boolean = false, strokeWidth: Float = 1.5f) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    if (strokeOnly) drawPath(path, color, style = Stroke(strokeWidth, join = StrokeJoin.Miter))
    else drawPath(path, color)
}

/** Atmospheric astrolabe rings and subtle starlight behind the scrollable ledger. */
@Composable
fun AstrolabeBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        // Soft top-right brass nebula glow & bottom-left jade depth glow
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Antique.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.14f),
                radius = size.width * 0.95f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Jade.copy(alpha = 0.06f), Color.Transparent),
                center = Offset(size.width * 0.1f, size.height * 0.58f),
                radius = size.width * 0.85f,
            ),
        )
        // Engraved background astrolabe arcs
        val center = Offset(size.width * 0.95f, size.height * 0.16f)
        listOf(0.42f, 0.56f, 0.72f).forEachIndexed { i, factor ->
            drawCircle(
                color = Antique.copy(alpha = if (i == 1) 0.07f else 0.045f),
                radius = size.width * factor,
                center = center,
                style = Stroke(width = if (i == 1) 1.dp.toPx() else 0.6.dp.toPx()),
            )
        }
        // Subtle 4-point celestial glints in background margins
        val stars = listOf(
            Triple(0.08f, 0.22f, 4.dp.toPx()),
            Triple(0.86f, 0.34f, 3.5.dp.toPx()),
            Triple(0.14f, 0.66f, 3.dp.toPx()),
            Triple(0.91f, 0.76f, 4.5.dp.toPx()),
            Triple(0.48f, 0.07f, 2.5.dp.toPx()),
        )
        stars.forEach { (fx, fy, r) ->
            val p = Offset(size.width * fx, size.height * fy)
            drawLine(Antique.copy(alpha = 0.16f), p - Offset(r, 0f), p + Offset(r, 0f), 0.9.dp.toPx())
            drawLine(Antique.copy(alpha = 0.16f), p - Offset(0f, r), p + Offset(0f, r), 0.9.dp.toPx())
        }
    }
}

/** Tactile segmented energy gauge bar for card balances and spending share. */
@Composable
fun SegmentedEnergyBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    segments: Int = 10,
    height: Dp = 8.dp,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gap = 2.5.dp.toPx()
        val totalGap = gap * (segments - 1)
        val segWidth = ((size.width - totalGap) / segments).coerceAtLeast(1f)
        val filledFloat = clamped * segments
        repeat(segments) { index ->
            val x = index * (segWidth + gap)
            val fill = (filledFloat - index).coerceIn(0f, 1f)
            // Recessed dark groove
            drawRoundRect(
                color = InkDeep.copy(alpha = 0.9f),
                topLeft = Offset(x, 0f),
                size = Size(segWidth, size.height),
                cornerRadius = CornerRadius(1.5.dp.toPx()),
            )
            drawRoundRect(
                color = OutlineInk.copy(alpha = 0.45f),
                topLeft = Offset(x, 0f),
                size = Size(segWidth, size.height),
                cornerRadius = CornerRadius(1.5.dp.toPx()),
                style = Stroke(0.6.dp.toPx()),
            )
            if (fill > 0f) {
                val activeBrush = Brush.horizontalGradient(
                    listOf(color.copy(alpha = 0.78f), color, if (fill < 1f) AntiqueBright else color),
                    startX = x, endX = x + segWidth * fill,
                )
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(x, 0f),
                    size = Size(segWidth * fill, size.height),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
        }
    }
}

/** Multi-segment distribution bar with dark bevel dividers and luminous top rim. */
@Composable
fun SegmentedShareBar(
    shares: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier.fillMaxWidth().height(11.dp)
            .clip(Cut(3f))
            .background(InkDeep)
            .border(0.8.dp, OutlineInk.copy(alpha = 0.8f), Cut(3f))
    ) {
        var x = 0f
        val divider = 2.dp.toPx()
        shares.forEachIndexed { index, (fraction, color) ->
            val w = (size.width * fraction).coerceAtLeast(0f)
            if (w > 0f) {
                val segW = if (index < shares.lastIndex) (w - divider).coerceAtLeast(1f) else w
                drawRect(
                    brush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.65f))),
                    topLeft = Offset(x, 0f),
                    size = Size(segW, size.height),
                )
                drawLine(
                    Paper.copy(alpha = 0.35f),
                    Offset(x, 1.dp.toPx()),
                    Offset(x + segW, 1.dp.toPx()),
                    1.dp.toPx(),
                )
            }
            x += w
        }
    }
}

@Composable
fun Caption(text: String, color: Color = Muted, modifier: Modifier = Modifier) {
    Text(text, modifier, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
}

@Composable
fun Headline(text: String, modifier: Modifier = Modifier, size: Int = 29, color: Color = Paper) {
    Text(
        text, modifier, color = color, fontFamily = headingFont, fontWeight = FontWeight.ExtraBold,
        fontSize = size.sp, lineHeight = (size * 1.12f).sp,
        // Playfair defaults to old-style digits that dip below the line; amounts need level ones.
        style = TextStyle(fontFeatureSettings = "lnum"),
    )
}

@Composable
fun Section(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Ornate JRPG diamond crest marker
        Canvas(Modifier.size(16.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawDiamond(c, size.minDimension * 0.44f, Antique.copy(alpha = 0.85f), strokeOnly = true, strokeWidth = 1.4.dp.toPx())
            drawDiamond(c, size.minDimension * 0.21f, AntiqueBright)
        }
        Headline(title, Modifier.padding(start = 9.dp).weight(1f), size = 24)
        if (action != null && onAction != null) Link(action, onAction)
    }
    Box(Modifier.fillMaxWidth().padding(top = 5.dp).height(5.dp)) {
        Canvas(Modifier.fillMaxWidth().height(5.dp)) {
            val y = size.height / 2f
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(AntiqueBright.copy(alpha = 0.9f), Antique.copy(alpha = 0.65f), OutlineInk, Color.Transparent),
                ),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.2.dp.toPx(),
            )
            drawDiamond(Offset(26.dp.toPx(), y), 2.2.dp.toPx(), AntiqueBright)
        }
    }
}

@Composable
fun LedgerPanel(
    modifier: Modifier = Modifier,
    accent: Color = Antique,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = Cut(13f)
    Column(
        modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(PanelRaised.copy(alpha = 0.92f), Panel, Ink.copy(alpha = 0.95f)),
                ),
                shape,
            )
            .border(1.dp, accent.copy(alpha = 0.34f), shape)
            .hudFiligree(accent = accent, bracketLength = 10.dp, inset = 4.dp, cornerCut = 13.dp)
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        content = content,
    )
}

@Composable
fun Link(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Jade) {
    Box(
        modifier.heightIn(min = 48.dp).tactileClickable(role = Role.Button, pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.2.sp)
    }
}

@Composable
fun Action(text: String, modifier: Modifier = Modifier, primary: Boolean = true, onClick: () -> Unit) {
    val shape = Cut(10f)
    val bgBrush = if (primary) {
        Brush.verticalGradient(listOf(Carmine, CarmineDeep))
    } else {
        Brush.verticalGradient(listOf(PanelRaised, Panel))
    }
    val edge = if (primary) Antique.copy(alpha = 0.72f) else OutlineInk
    Box(
        modifier
            .heightIn(min = 48.dp)
            .tactileClickable(role = Role.Button, pressedScale = 0.96f, onClick = onClick)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, edge, shape)
            .drawWithContent {
                drawContent()
                val inset = 4.dp.toPx()
                val rimColor = if (primary) Rose.copy(alpha = 0.48f) else Antique.copy(alpha = 0.28f)
                drawLine(rimColor, Offset(inset, 1.5.dp.toPx()), Offset(size.width - 10.dp.toPx(), 1.5.dp.toPx()), 1.dp.toPx())
                drawDiamond(Offset(inset + 3.5.dp.toPx(), size.height / 2f), 2.dp.toPx(), if (primary) AntiqueBright.copy(alpha = 0.85f) else Jade.copy(alpha = 0.65f))
            }
            .padding(start = 20.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)
    }
}

/** The single next step on a screen. The solid lip sinks on press, so it reads as a physical button. */
@Composable
fun BigAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink by animateFloatAsState(if (pressed || !enabled) 1f else 0f, tween(80), label = "Nút lún")
    val shape = Cut(12f)
    Box(
        modifier.fillMaxWidth().height(58.dp)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(54.dp).background(if (enabled) JadeDeep else OutlineInk.copy(alpha = .5f), shape))
        Box(
            Modifier.fillMaxWidth().height(54.dp).graphicsLayer { translationY = sink * 4.dp.toPx() }
                .background(if (enabled) Jade else PanelRaised, shape),
            contentAlignment = Alignment.Center,
        ) { Text(text, color = if (enabled) InkDeep else Muted, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1) }
    }
}

@Composable
fun Flame(lit: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24
        val left = (size.width - 24 * u) / 2
        val top = (size.height - 24 * u) / 2
        fun flame(scale: Float) = Path().apply {
            fun x(v: Float) = left + (12 + (v - 12) * scale) * u
            fun y(v: Float) = top + (21 + (v - 21) * scale) * u
            moveTo(x(12f), y(2f))
            cubicTo(x(13f), y(6f), x(18.5f), y(8f), x(18.5f), y(14f))
            cubicTo(x(18.5f), y(18.4f), x(15.6f), y(21f), x(12f), y(21f))
            cubicTo(x(8.4f), y(21f), x(5.5f), y(18.4f), x(5.5f), y(14f))
            cubicTo(x(5.5f), y(11f), x(7.8f), y(10f), x(8.4f), y(7f))
            cubicTo(x(9.9f), y(8f), x(10.4f), y(9.5f), x(10.4f), y(11f))
            cubicTo(x(12f), y(9f), x(12.6f), y(5f), x(12f), y(2f))
            close()
        }
        drawPath(flame(1f), if (lit) Brush.verticalGradient(listOf(Antique, Carmine), top, top + 21 * u) else Brush.verticalGradient(listOf(OutlineInk, PanelRaised)))
        drawPath(flame(.5f), if (lit) AntiqueBright else OutlineInk)
    }
}

fun categoryIcon(category: String): String = when (category) {
    "Ăn uống" -> "food"
    "Siêu thị" -> "store"
    "Di chuyển" -> "travel"
    "Mua sắm" -> "bag"
    "Hóa đơn" -> "bill"
    "Giải trí" -> "play"
    "Nhà ở" -> "home"
    "Sức khỏe" -> "heart"
    "Học tập" -> "book"
    else -> "diamond"
}

@Composable
fun Badge(text: String, color: Color = Jade) {
    val shape = Cut(5f)
    Text(
        text,
        Modifier
            .background(color.copy(alpha = 0.14f), shape)
            .border(0.8.dp, color.copy(alpha = 0.42f), shape)
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        color = color, fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
        letterSpacing = 0.1.sp,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = Muted, fontSize = 13.5.sp, lineHeight = 20.sp)

@Composable
fun Rule(accent: Color = OutlineInk) = Spacer(
    Modifier.fillMaxWidth().height(1.dp).background(
        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.3f), accent, accent.copy(alpha = 0.3f)))
    )
)

@Composable
fun DiamondIconCrest(
    icon: String,
    color: Color,
    modifier: Modifier = Modifier.size(38.dp),
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.48f
            val path = Path().apply {
                moveTo(c.x, c.y - r)
                lineTo(c.x + r, c.y)
                lineTo(c.x, c.y + r)
                lineTo(c.x - r, c.y)
                close()
            }
            drawPath(
                path,
                brush = Brush.linearGradient(listOf(color.copy(alpha = 0.24f), InkDeep.copy(alpha = 0.85f))),
            )
            drawPath(path, color.copy(alpha = 0.65f), style = Stroke(1.1.dp.toPx()))
            val inner = r * 0.78f
            drawDiamond(c, inner, color.copy(alpha = 0.24f), strokeOnly = true, strokeWidth = 0.6.dp.toPx())
        }
        Sigil(icon, color, Modifier.size(16.dp))
    }
}

@Composable
fun BrassCompassTicks(
    color: Color,
    radiusFactor: Float = 0.47f,
    tickCount: Int = 24,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val rOuter = size.minDimension * radiusFactor
        drawCircle(color.copy(alpha = 0.28f), rOuter, c, style = Stroke(0.75.dp.toPx()))
        for (i in 0 until tickCount) {
            val angle = Math.toRadians(i * (360.0 / tickCount))
            val major = i % (tickCount / 4) == 0
            val len = if (major) 5.dp.toPx() else 2.5.dp.toPx()
            val start = Offset(c.x + cos(angle).toFloat() * (rOuter - len), c.y + sin(angle).toFloat() * (rOuter - len))
            val end = Offset(c.x + cos(angle).toFloat() * rOuter, c.y + sin(angle).toFloat() * rOuter)
            drawLine(color.copy(alpha = if (major) 0.7f else 0.3f), start, end, if (major) 1.3.dp.toPx() else 0.75.dp.toPx())
        }
    }
}

@Composable
fun Sigil(name: String, color: Color, modifier: Modifier = Modifier.size(23.dp)) {
    Canvas(modifier) {
        val unit = minOf(size.width, size.height)
        val origin = Offset((size.width - unit) / 2, (size.height - unit) / 2)
        fun point(x: Float, y: Float) = origin + Offset(x * unit / 24, y * unit / 24)
        val stroke = unit / 12.5f
        fun wire(vararg p: Pair<Int, Int>) {
            p.toList().zipWithNext().forEach { (a, b) ->
                drawLine(
                    color, point(a.first.toFloat(), a.second.toFloat()),
                    point(b.first.toFloat(), b.second.toFloat()), stroke, StrokeCap.Round,
                )
            }
        }
        fun ring(radius: Int, x: Int = 12, y: Int = 12) {
            drawCircle(color, unit * radius / 24, point(x.toFloat(), y.toFloat()), style = Stroke(stroke))
        }
        when (name) {
            "dashboard" -> {
                ring(9)
                wire(12 to 1, 15 to 9, 23 to 12, 15 to 15, 12 to 23, 9 to 15, 1 to 12, 9 to 9, 12 to 1)
            }
            "journal" -> {
                wire(4 to 3, 17 to 3, 21 to 7, 21 to 21, 4 to 21, 4 to 3)
                wire(8 to 8, 15 to 8)
                wire(8 to 12, 17 to 12)
                wire(8 to 16, 15 to 16)
            }
            "cards" -> {
                wire(2 to 5, 18 to 5, 21 to 8, 21 to 18, 5 to 18, 2 to 15, 2 to 5)
                wire(2 to 10, 21 to 10)
                wire(6 to 14, 9 to 14)
            }
            "settings" -> {
                ring(7); ring(2)
                wire(12 to 1, 12 to 4); wire(12 to 20, 12 to 23)
                wire(1 to 12, 4 to 12); wire(20 to 12, 23 to 12)
                wire(4 to 4, 6 to 6); wire(18 to 18, 20 to 20)
                wire(4 to 20, 6 to 18); wire(18 to 6, 20 to 4)
            }
            "add" -> { wire(12 to 5, 12 to 19); wire(5 to 12, 19 to 12) }
            "arrow" -> { wire(4 to 12, 19 to 12); wire(13 to 6, 19 to 12, 13 to 18) }
            "back" -> { wire(20 to 12, 5 to 12); wire(11 to 6, 5 to 12, 11 to 18) }
            "chevron" -> wire(5 to 9, 12 to 16, 19 to 9)
            "trend" -> {
                wire(3 to 20, 3 to 5); wire(3 to 20, 21 to 20)
                wire(6 to 16, 11 to 10, 15 to 13, 21 to 5); wire(16 to 5, 21 to 5, 21 to 10)
            }
            "refresh" -> {
                drawArc(
                    color, 35f, 285f, false, point(4f, 4f), Size(unit * 16 / 24, unit * 16 / 24),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                wire(20 to 4, 20 to 9, 15 to 9)
            }
            "food" -> {
                wire(5 to 3, 5 to 9, 9 to 12, 9 to 21); wire(12 to 3, 12 to 9, 9 to 12)
                wire(18 to 3, 16 to 12, 19 to 12, 19 to 21, 19 to 3)
            }
            "store" -> { wire(3 to 9, 21 to 9, 18 to 20, 6 to 20, 3 to 9); wire(8 to 9, 12 to 3, 16 to 9) }
            "travel" -> {
                wire(5 to 5, 19 to 5, 19 to 18, 5 to 18, 5 to 5); wire(5 to 11, 19 to 11)
                wire(8 to 18, 6 to 22); wire(16 to 18, 18 to 22)
            }
            "close" -> { wire(6 to 6, 18 to 18); wire(18 to 6, 6 to 18) }
            "check" -> wire(4 to 13, 10 to 19, 20 to 6)
            "erase" -> { wire(8 to 5, 21 to 5, 21 to 19, 8 to 19, 2 to 12, 8 to 5); wire(11 to 9, 17 to 15); wire(17 to 9, 11 to 15) }
            "alert" -> { wire(12 to 3, 22 to 20, 2 to 20, 12 to 3); wire(12 to 10, 12 to 14); wire(12 to 17, 12 to 17) }
            "search" -> { ring(7, 10, 10); wire(15 to 15, 21 to 21) }
            "chart" -> { wire(3 to 21, 21 to 21); wire(6 to 17, 6 to 12); wire(12 to 17, 12 to 4); wire(18 to 17, 18 to 8) }
            "bag" -> { wire(5 to 8, 19 to 8, 21 to 21, 3 to 21, 5 to 8); wire(8 to 11, 8 to 6, 10 to 3, 14 to 3, 16 to 6, 16 to 11) }
            "bill" -> { wire(5 to 2, 19 to 2, 19 to 22, 16 to 20, 12 to 22, 8 to 20, 5 to 22, 5 to 2); wire(9 to 8, 15 to 8); wire(9 to 13, 15 to 13) }
            "play" -> { ring(10); wire(10 to 8, 16 to 12, 10 to 16, 10 to 8) }
            "home" -> { wire(2 to 12, 12 to 3, 22 to 12); wire(5 to 10, 5 to 21, 19 to 21, 19 to 10); wire(10 to 21, 10 to 15, 14 to 15, 14 to 21) }
            "heart" -> wire(12 to 21, 3 to 12, 3 to 7, 6 to 4, 9 to 4, 12 to 7, 15 to 4, 18 to 4, 21 to 7, 21 to 12, 12 to 21)
            "book" -> { wire(12 to 6, 3 to 4, 3 to 19, 12 to 21, 21 to 19, 21 to 4, 12 to 6); wire(12 to 6, 12 to 21) }
            else -> wire(12 to 2, 22 to 12, 12 to 22, 2 to 12, 12 to 2)
        }
    }
}
