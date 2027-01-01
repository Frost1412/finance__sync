package vn.qltc.sokysu.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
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
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import vn.qltc.sokysu.LocalScenery
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Rolling
import vn.qltc.sokysu.StreakFlame
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.splinters

// Metaphor: ReFantazio — Obsidian Ink, Illuminated Parchment, Royal Carmine & Gilded Brass
val InkDeep = Color(0xFF080A0C)
val Ink = Color(0xFF0C1012)
val Panel = Color(0xFF141A1D)
val PanelRaised = Color(0xFF1C2528)
val OutlineInk = Color(0xFF394645)
val Paper = Color(0xFFF5E9CE)
val Muted = Color(0xFFAEAC9B)
val Antique = Color(0xFFE8C576)
val AntiqueBright = Color(0xFFFAE6B5)
val Carmine = Color(0xFFC6332D)
val CarmineBright = Color(0xFFE34B42)
val CarmineDeep = Color(0xFF741B19)
val Rose = Color(0xFFF9A496)
val Jade = Color(0xFF75C9B0)
val JadeBright = Color(0xFFB2EEDB)
val JadeDeep = Color(0xFF357565)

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
    ) { CompositionLocalProvider(LocalScenery provides ClassicScenery, content = content) }
}

/** Octagonal chamfered RPG frame. */
class Cut(private val corner: Float = 12f, private val allCorners: Boolean = false) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { corner.dp.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2)
        return Outline.Generic(Path().apply {
            if (allCorners) {
                moveTo(c, 0f); lineTo(size.width - c, 0f); lineTo(size.width, c)
                lineTo(size.width, size.height - c); lineTo(size.width - c, size.height)
                lineTo(c, size.height); lineTo(0f, size.height - c); lineTo(0f, c)
            } else {
                moveTo(0f, 0f); lineTo(size.width - c, 0f); lineTo(size.width, c)
                lineTo(size.width, size.height); lineTo(c, size.height); lineTo(0f, size.height - c)
            }
            close()
        })
    }
}

/** Kinetic slanted parallelogram inspired by Metaphor: ReFantazio command strips. */
class SlantShape(private val slantDp: Float = 10f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { slantDp.dp.toPx() }.coerceAtMost(size.width * 0.25f)
        return Outline.Generic(Path().apply {
            moveTo(s, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width - s, size.height)
            lineTo(0f, size.height)
            close()
        })
    }
}

/**
 * One slot of a segmented control: slanted towards its neighbours, but following the frame at either end.
 * The frame is a [Cut] of 10 dp with 4 dp of padding; a 7.7 dp cut keeps that gap even around the corner.
 */
class SegmentShape(private val first: Boolean, private val last: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val slant = with(density) { 8.dp.toPx() }.coerceAtMost(size.width * 0.25f)
        val cut = with(density) { 7.7.dp.toPx() }.coerceAtMost(size.height / 2)
        return Outline.Generic(Path().apply {
            moveTo(if (first) 0f else slant, 0f)
            if (last) { lineTo(size.width - cut, 0f); lineTo(size.width, cut); lineTo(size.width, size.height) }
            else { lineTo(size.width, 0f); lineTo(size.width - slant, size.height) }
            if (first) { lineTo(cut, size.height); lineTo(0f, size.height - cut) } else lineTo(0f, size.height)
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
            moveTo(cx, 0f); lineTo(size.width, cy); lineTo(cx, size.height); lineTo(0f, cy); close()
        })
    }
}

/** Tactile spring press scale feedback without altering layout bounds. */
@Composable
fun Modifier.tactileClickable(
    role: Role = Role.Button,
    pressedScale: Float = 0.962f,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "TactileScale",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, role = role, onClick = onClick)
}

/** Engraved brass corner brackets, rivets, and top specular bevel over any panel. */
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
                listOf(Color.Transparent, accent.copy(alpha = 0.48f), Color.Transparent),
                startX = pad, endX = size.width - cut,
            ),
            start = Offset(pad, 1.dp.toPx()),
            end = Offset(size.width - cut, 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
    }
    val col = accent.copy(alpha = 0.78f)
    if (!allCorners) {
        drawLine(col, Offset(pad, pad + len), Offset(pad, pad), stroke, StrokeCap.Square)
        drawLine(col, Offset(pad, pad), Offset(pad + len, pad), stroke, StrokeCap.Square)
        drawDiamond(Offset(pad, pad), 2.dp.toPx(), accent)
        drawLine(col, Offset(size.width - pad - len, size.height - pad), Offset(size.width - pad, size.height - pad), stroke, StrokeCap.Square)
        drawLine(col, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), stroke, StrokeCap.Square)
        drawDiamond(Offset(size.width - pad, size.height - pad), 2.dp.toPx(), accent)
    }
    drawLine(accent.copy(alpha = 0.6f), Offset(size.width - cut - 1.dp.toPx(), 1.dp.toPx()), Offset(size.width - 1.dp.toPx(), cut + 1.dp.toPx()), 1.2.dp.toPx())
    drawLine(accent.copy(alpha = 0.48f), Offset(1.dp.toPx(), size.height - cut - 1.dp.toPx()), Offset(cut + 1.dp.toPx(), size.height - 1.dp.toPx()), 1.2.dp.toPx())
}

/** Reused because motes and halos draw diamonds on every frame; a recorded drawing keeps its own copy of the path. */
private object Scratch { val path = Path() }

fun DrawScope.drawDiamond(center: Offset, radius: Float, color: Color, strokeOnly: Boolean = false, strokeWidth: Float = 1.5f) {
    val path = Scratch.path.apply {
        rewind()
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius, center.y)
        close()
    }
    if (strokeOnly) drawPath(path, color, style = Stroke(strokeWidth, join = StrokeJoin.Miter))
    else drawPath(path, color)
}

/** Tactile animated segmented energy gauge bar for card balances. */
@Composable
fun SegmentedEnergyBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    segments: Int = 10,
    height: Dp = 8.dp,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessVeryLow),
        label = "GaugeFill",
    )
    Canvas(modifier.fillMaxWidth().height(height)) { drawEnergy(animated, animated, color, segments) }
}

/** The bar of an amount that moves: what was spent stays behind in red for a moment, then breaks off. */
@Composable
fun SegmentedEnergyBar(rolling: Rolling, whole: Long, color: Color, modifier: Modifier = Modifier, segments: Int = 10, height: Dp = 8.dp) =
    Canvas(modifier.fillMaxWidth().height(height)) {
        fun part(value: Double) = (value / whole).coerceIn(0.0, 1.0).toFloat()
        val now = part(rolling.value)
        val ghost = part(rolling.ghost)
        drawEnergy(now, ghost, color, segments)
        val before = part(rolling.end)
        val lost = part(rolling.start)
        if (rolling.moving && lost > before) splinters(Rect(size.width * before, 0f, size.width * lost, size.height), rolling.time, Rose)
    }

private fun DrawScope.drawEnergy(now: Float, ghost: Float, color: Color, segments: Int) {
    val gap = 2.5.dp.toPx()
    val segWidth = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
    val corner = CornerRadius(1.5.dp.toPx())
    repeat(segments) { index ->
        val x = index * (segWidth + gap)
        val fill = (now * segments - index).coerceIn(0f, 1f)
        val left = (ghost * segments - index).coerceIn(0f, 1f)
        drawRoundRect(InkDeep.copy(alpha = 0.92f), Offset(x, 0f), Size(segWidth, size.height), corner)
        drawRoundRect(OutlineInk.copy(alpha = 0.45f), Offset(x, 0f), Size(segWidth, size.height), corner, style = Stroke(0.6.dp.toPx()))
        if (left > fill) drawRoundRect(CarmineBright, Offset(x, 0f), Size(segWidth * left, size.height), corner)
        if (fill > 0f) drawRoundRect(
            Brush.horizontalGradient(listOf(color.copy(alpha = 0.8f).compositeOver(InkDeep), color, if (fill < 1f) AntiqueBright else color), startX = x, endX = x + segWidth * fill),
            Offset(x, 0f), Size(segWidth * fill, size.height), corner,
        )
    }
}

/** Multi-segment distribution bar with dark bevel dividers and luminous top rim. */
@Composable
fun SegmentedShareBar(
    shares: List<Pair<Float, Color>>,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier.fillMaxWidth().height(12.dp)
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
                drawRect(Brush.verticalGradient(listOf(color, color.copy(alpha = 0.65f))), Offset(x, 0f), Size(segW, size.height))
                drawLine(Paper.copy(alpha = 0.4f), Offset(x, 1.dp.toPx()), Offset(x + segW, 1.dp.toPx()), 1.dp.toPx())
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

/** Metaphor-style section header with crimson brush slash behind diamond crest & gold rule. */
@Composable
fun Section(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth()) {
        // A carmine ink stroke that runs out under the title. Any higher it would cross the words out.
        Canvas(Modifier.fillMaxWidth().height(34.dp)) {
            val slash = Path().apply {
                moveTo(0f, size.height * 0.90f)
                lineTo(size.width * 0.46f, size.height * 0.98f)
                lineTo(size.width * 0.40f, size.height * 1.12f)
                lineTo(0f, size.height * 1.12f)
                close()
            }
            drawPath(slash, Brush.horizontalGradient(listOf(Carmine.copy(alpha = 0.34f), Color.Transparent)))
        }
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(16.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawDiamond(c, size.minDimension * 0.45f, Antique.copy(alpha = 0.9f), strokeOnly = true, strokeWidth = 1.4.dp.toPx())
                    drawDiamond(c, size.minDimension * 0.21f, CarmineBright)
                }
                Headline(title, Modifier.padding(start = 9.dp).weight(1f), size = 24)
                if (action != null && onAction != null) Link(action, onAction)
            }
            Canvas(Modifier.fillMaxWidth().padding(top = 4.dp).height(5.dp)) {
                val y = size.height / 2f
                drawLine(
                    brush = Brush.horizontalGradient(listOf(CarmineBright.copy(alpha = 0.85f), AntiqueBright.copy(alpha = 0.9f), OutlineInk, Color.Transparent)),
                    start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.3.dp.toPx(),
                )
                drawDiamond(Offset(28.dp.toPx(), y), 2.3.dp.toPx(), AntiqueBright)
            }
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
            .background(Brush.linearGradient(listOf(PanelRaised.copy(alpha = 0.94f), Panel, InkDeep.copy(alpha = 0.95f))), shape)
            .border(1.dp, accent.copy(alpha = 0.38f), shape)
            .hudFiligree(accent = accent, bracketLength = 10.dp, inset = 4.dp, cornerCut = 13.dp)
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
        content = content,
    )
}

@Composable
fun Link(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = JadeBright) {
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
    val bgBrush = if (primary) Brush.verticalGradient(listOf(CarmineBright, Carmine, CarmineDeep))
    else Brush.verticalGradient(listOf(PanelRaised, Panel))
    val edge = if (primary) AntiqueBright.copy(alpha = 0.78f) else OutlineInk
    Box(
        modifier
            .heightIn(min = 48.dp)
            .tactileClickable(role = Role.Button, pressedScale = 0.955f, onClick = onClick)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, edge, shape)
            .drawWithContent {
                drawContent()
                val inset = 4.dp.toPx()
                val rimColor = if (primary) Rose.copy(alpha = 0.55f) else Antique.copy(alpha = 0.32f)
                drawLine(rimColor, Offset(inset, 1.5.dp.toPx()), Offset(size.width - 10.dp.toPx(), 1.5.dp.toPx()), 1.dp.toPx())
                drawDiamond(Offset(inset + 3.5.dp.toPx(), size.height / 2f), 2.dp.toPx(), if (primary) AntiqueBright else Jade.copy(alpha = 0.7f))
            }
            .padding(start = 20.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.35.sp)
    }
}

/** The single next step on a screen. The solid lip sinks on press, so it reads as a physical button. */
@Composable
fun BigAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink by animateFloatAsState(if (pressed || !enabled) 1f else 0f, tween(80), label = "ButtonSink")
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
    val ambient = LocalAmbientMotion.current
    StreakFlame(FlameColors, AntiqueBright, OutlineInk, modifier, heat = { if (lit) 1f else 0f }, breath = { if (lit) ambient.turns(1_900).toFloat() else 0f })
}

val FlameColors = listOf(Antique, CarmineBright, Carmine)

fun methodIcon(method: PayMethod): String = when (method) {
    PayMethod.MONEY -> "cash"
    PayMethod.TRANSFER -> "transfer"
    PayMethod.EWALLET -> "phone"
    PayMethod.BANK_CARD -> "cards"
}

fun methodColor(method: PayMethod): Color = when (method) {
    PayMethod.MONEY -> Antique
    PayMethod.TRANSFER -> Color(0xFF4C8BCB)
    PayMethod.EWALLET -> Color(0xFFE58BB0)
    PayMethod.BANK_CARD -> Color(0xFFC9D3D8)
}

@Composable
@ReadOnlyComposable
fun categoryIcon(category: String): String = LocalCategories.current.icon(category) ?: builtInIcon(category)

private fun builtInIcon(category: String): String = when (category) {
    "Ăn uống" -> "food"
    "Siêu thị" -> "store"
    "Di chuyển" -> "travel"
    "Mua sắm" -> "bag"
    "Hóa đơn" -> "bill"
    "Giải trí" -> "play"
    "Nhà ở" -> "home"
    "Sức khỏe" -> "heart"
    "Học tập" -> "book"
    "Lương" -> "cash"
    "Thưởng" -> "star"
    "Kinh doanh" -> "chart"
    "Được tặng" -> "gift"
    else -> "diamond"
}

@Composable
fun Badge(text: String, color: Color = Jade) {
    val shape = Cut(5f)
    Text(
        text,
        Modifier
            .background(color.copy(alpha = 0.14f), shape)
            .border(0.8.dp, color.copy(alpha = 0.44f), shape)
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        color = color, fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
        letterSpacing = 0.1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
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
fun DiamondIconCrest(icon: String, color: Color, modifier: Modifier = Modifier.size(38.dp)) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.48f
            val path = Path().apply {
                moveTo(c.x, c.y - r); lineTo(c.x + r, c.y); lineTo(c.x, c.y + r); lineTo(c.x - r, c.y); close()
            }
            drawPath(path, Brush.linearGradient(listOf(color.copy(alpha = 0.26f), InkDeep.copy(alpha = 0.88f))))
            drawPath(path, color.copy(alpha = 0.72f), style = Stroke(1.1.dp.toPx()))
            drawDiamond(c, r * 0.78f, color.copy(alpha = 0.26f), strokeOnly = true, strokeWidth = 0.6.dp.toPx())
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
        drawCircle(color.copy(alpha = 0.30f), rOuter, c, style = Stroke(0.8.dp.toPx()))
        for (i in 0 until tickCount) {
            val angle = Math.toRadians(i * (360.0 / tickCount))
            val major = i % (tickCount / 4) == 0
            val len = if (major) 5.dp.toPx() else 2.5.dp.toPx()
            val start = Offset(c.x + cos(angle).toFloat() * (rOuter - len), c.y + sin(angle).toFloat() * (rOuter - len))
            val end = Offset(c.x + cos(angle).toFloat() * rOuter, c.y + sin(angle).toFloat() * rOuter)
            drawLine(color.copy(alpha = if (major) 0.78f else 0.32f), start, end, if (major) 1.35.dp.toPx() else 0.75.dp.toPx())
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
                drawLine(color, point(a.first.toFloat(), a.second.toFloat()), point(b.first.toFloat(), b.second.toFloat()), stroke, StrokeCap.Round)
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
                wire(8 to 8, 15 to 8); wire(8 to 12, 17 to 12); wire(8 to 16, 15 to 16)
            }
            "cards" -> {
                wire(2 to 5, 18 to 5, 21 to 8, 21 to 18, 5 to 18, 2 to 15, 2 to 5)
                wire(2 to 10, 21 to 10); wire(6 to 14, 9 to 14)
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
            "filter" -> { wire(3 to 5, 21 to 5, 14 to 13, 14 to 21, 10 to 18, 10 to 13, 3 to 5) }
            "sliders" -> { wire(3 to 6, 21 to 6); wire(3 to 12, 21 to 12); wire(3 to 18, 21 to 18); wire(8 to 4, 8 to 8); wire(16 to 10, 16 to 14); wire(10 to 16, 10 to 20) }
            "help" -> { ring(10); wire(9 to 9, 10 to 7, 14 to 7, 15 to 9, 14 to 11, 12 to 13); wire(12 to 17, 12 to 17) }
            "target" -> { ring(10); ring(5); wire(12 to 12, 12 to 12) }
            "more" -> { ring(1, 12, 4); ring(1, 12, 12); ring(1, 12, 20) }
            "edit" -> { wire(4 to 20, 5 to 15, 16 to 4, 20 to 8, 9 to 19, 4 to 20); wire(13 to 7, 17 to 11) }
            "calendar" -> { wire(3 to 5, 21 to 5, 21 to 21, 3 to 21, 3 to 5); wire(3 to 10, 21 to 10); wire(8 to 2, 8 to 6); wire(16 to 2, 16 to 6) }
            "undo" -> { wire(9 to 4, 4 to 9, 9 to 14); wire(4 to 9, 15 to 9, 20 to 13, 20 to 17, 15 to 21, 9 to 21) }
            "split" -> { wire(12 to 21, 12 to 13, 5 to 6); wire(12 to 13, 19 to 6); wire(5 to 11, 5 to 6, 10 to 6); wire(14 to 6, 19 to 6, 19 to 11) }
            "person" -> { ring(4, 12, 7); wire(4 to 21, 5 to 16, 9 to 14, 15 to 14, 19 to 16, 20 to 21) }
            "minus" -> wire(5 to 12, 19 to 12)
            "down" -> { wire(12 to 4, 12 to 19); wire(6 to 13, 12 to 19, 18 to 13) }
            "up" -> { wire(12 to 20, 12 to 5); wire(6 to 11, 12 to 5, 18 to 11) }
            "refresh" -> {
                drawArc(color, 35f, 285f, false, point(4f, 4f), Size(unit * 16 / 24, unit * 16 / 24), style = Stroke(stroke, cap = StrokeCap.Round))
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
            "cash" -> { wire(2 to 6, 22 to 6, 22 to 18, 2 to 18, 2 to 6); ring(3) }
            "transfer" -> { wire(3 to 8, 20 to 8); wire(16 to 4, 20 to 8, 16 to 12); wire(21 to 16, 4 to 16); wire(8 to 12, 4 to 16, 8 to 20) }
            "phone" -> { wire(7 to 2, 17 to 2, 17 to 22, 7 to 22, 7 to 2); wire(11 to 18, 13 to 18) }
            "star" -> wire(12 to 2, 15 to 9, 22 to 10, 17 to 15, 18 to 22, 12 to 18, 6 to 22, 7 to 15, 2 to 10, 9 to 9, 12 to 2)
            "gift" -> { wire(3 to 8, 21 to 8, 21 to 12, 3 to 12, 3 to 8); wire(5 to 12, 5 to 21, 19 to 21, 19 to 12); wire(12 to 8, 12 to 21); wire(12 to 8, 7 to 3, 12 to 5, 17 to 3, 12 to 8) }
            "clock" -> { ring(9); wire(12 to 7, 12 to 12, 16 to 14) }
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
            "lock" -> { wire(4 to 11, 20 to 11, 20 to 21, 4 to 21, 4 to 11); wire(8 to 11, 8 to 6, 10 to 3, 14 to 3, 16 to 6, 16 to 11); wire(12 to 15, 12 to 17) }
            "book" -> { wire(12 to 6, 3 to 4, 3 to 19, 12 to 21, 21 to 19, 21 to 4, 12 to 6); wire(12 to 6, 12 to 21) }
            else -> wire(12 to 2, 22 to 12, 12 to 22, 2 to 12, 12 to 2)
        }
    }
}
