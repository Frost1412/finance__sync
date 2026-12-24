package vn.qltc.sokysu.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class MoteSpec(val x: Float, val speed: Float, val phase: Float, val radiusDp: Float, val crimson: Boolean)

private val ambientMotes = listOf(
    MoteSpec(0.08f, 0.9f, 0.10f, 1.8f, false),
    MoteSpec(0.19f, 0.65f, 0.55f, 1.2f, true),
    MoteSpec(0.31f, 0.8f, 0.82f, 1.5f, false),
    MoteSpec(0.44f, 0.58f, 0.34f, 1.3f, true),
    MoteSpec(0.57f, 0.95f, 0.68f, 2.0f, false),
    MoteSpec(0.69f, 0.72f, 0.21f, 1.4f, false),
    MoteSpec(0.81f, 0.88f, 0.91f, 1.9f, true),
    MoteSpec(0.92f, 0.62f, 0.44f, 1.6f, false),
    MoteSpec(0.13f, 0.52f, 0.75f, 1.1f, false),
    MoteSpec(0.38f, 1.05f, 0.15f, 1.6f, false),
    MoteSpec(0.63f, 0.56f, 0.49f, 1.2f, true),
    MoteSpec(0.87f, 0.78f, 0.05f, 1.4f, false),
    MoteSpec(0.25f, 0.85f, 0.60f, 1.7f, true),
    MoteSpec(0.76f, 0.68f, 0.39f, 1.3f, false),
)

private class Glint(val x: Float, val y: Float, val radiusDp: Float)

private val glints = listOf(Glint(0.08f, 0.20f, 4.5f), Glint(0.84f, 0.36f, 4f), Glint(0.14f, 0.62f, 3.5f), Glint(0.90f, 0.74f, 5f), Glint(0.50f, 0.06f, 3f))

/**
 * Full-screen kinetic Metaphor: ReFantazio backdrop:
 * - Counter-rotating brass armillary astrolabe rings with cardinal star pips
 * - Subtle diagonal crimson ink dry-brush wash
 * - Drifting gold-leaf & carmine ember motes
 * - Twinkling 4-point celestial stars
 *
 * Each part has a layer of its own: the wash and the rings are recorded once and the rings only turn, so a
 * frame redraws nothing but the motes and stars.
 */
@Composable
fun MetaphorBackdrop(modifier: Modifier = Modifier) {
    val ambient = LocalAmbientMotion.current
    Box(modifier) {
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            // Atmospheric obsidian radial vignettes: warm crimson upper-right, deep jade lower-left
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Carmine.copy(alpha = 0.14f), Antique.copy(alpha = 0.05f), Color.Transparent),
                    center = Offset(size.width * 0.90f, size.height * 0.10f),
                    radius = size.width * 0.98f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Jade.copy(alpha = 0.07f), Color.Transparent),
                    center = Offset(size.width * 0.06f, size.height * 0.66f),
                    radius = size.width * 0.85f,
                ),
            )

            // Subtle sweeping diagonal crimson brush-stroke ribbons in the background
            val brushPath = Path().apply {
                moveTo(-40f, size.height * 0.30f)
                lineTo(size.width + 40f, size.height * 0.12f)
                lineTo(size.width + 40f, size.height * 0.165f)
                lineTo(-40f, size.height * 0.345f)
                close()
            }
            drawPath(
                brushPath,
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Carmine.copy(alpha = 0.08f), Antique.copy(alpha = 0.045f), Color.Transparent)
                ),
            )
        }

        // Counter-rotating brass armillary astrolabe centered off upper-right edge
        Canvas(Modifier.matchParentSize().graphicsLayer { transformOrigin = astrolabe; rotationZ = 360f * ambient.loop(42_000) }) {
            val center = Offset(size.width * astrolabe.pivotFractionX, size.height * astrolabe.pivotFractionY)
            val rOuter = size.width * 0.64f
            drawCircle(Antique.copy(alpha = 0.10f), rOuter, center, style = Stroke(1.dp.toPx()))
            for (i in 0 until 24) {
                val rad = i * (2 * PI / 24)
                val major = i % 6 == 0
                val len = if (major) 10.dp.toPx() else 4.dp.toPx()
                val p1 = Offset(center.x + cos(rad).toFloat() * (rOuter - len), center.y + sin(rad).toFloat() * (rOuter - len))
                val p2 = Offset(center.x + cos(rad).toFloat() * rOuter, center.y + sin(rad).toFloat() * rOuter)
                drawLine(Antique.copy(alpha = if (major) 0.22f else 0.09f), p1, p2, if (major) 1.4.dp.toPx() else 0.7.dp.toPx())
                if (major) {
                    drawDiamond(p2, 2.8.dp.toPx(), AntiqueBright.copy(alpha = 0.24f))
                }
            }
        }
        Canvas(Modifier.matchParentSize().graphicsLayer { transformOrigin = astrolabe; rotationZ = -360f * ambient.loop(29_000) }) {
            val center = Offset(size.width * astrolabe.pivotFractionX, size.height * astrolabe.pivotFractionY)
            val rInner = size.width * 0.44f
            drawCircle(CarmineBright.copy(alpha = 0.10f), rInner, center, style = Stroke(0.9.dp.toPx()))
            drawCircle(Antique.copy(alpha = 0.06f), rInner * 0.76f, center, style = Stroke(0.7.dp.toPx()))
            for (i in 0 until 4) {
                val rad = i * (PI / 2)
                val p = Offset(center.x + cos(rad).toFloat() * rInner, center.y + sin(rad).toFloat() * rInner)
                drawDiamond(p, 3.2.dp.toPx(), Rose.copy(alpha = 0.25f))
            }
        }

        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            // Drifting gold-leaf motes & crimson embers
            val drift = ambient.turns(14_000)
            for (idx in ambientMotes.indices) {
                val mote = ambientMotes[idx]
                val progress = ((drift * mote.speed + mote.phase) % 1).toFloat()
                val sway = sin(progress * 2 * PI + idx).toFloat() * 14.dp.toPx()
                val at = Offset(size.width * mote.x + sway, size.height * (1.06f - progress * 1.12f))
                val fade = sin(progress * PI).toFloat().coerceIn(0f, 1f)
                val baseColor = if (mote.crimson) Rose else AntiqueBright
                val r = mote.radiusDp.dp.toPx()
                drawCircle(baseColor.copy(alpha = 0.14f * fade), r * 2.2f, at)
                drawDiamond(at, r, baseColor.copy(alpha = 0.42f * fade))
            }

            // Subtle twinkling 4-point celestial glints
            val twinkle = 0.25f + 0.75f * ambient.swing(2_600)
            for (i in glints.indices) {
                val glint = glints[i]
                val t = if (i % 2 == 0) twinkle else 1.25f - twinkle
                val color = AntiqueBright.copy(alpha = (0.12f + 0.22f * t).coerceIn(0.08f, 0.36f))
                val reach = glint.radiusDp.dp.toPx() * t
                val p = Offset(size.width * glint.x, size.height * glint.y)
                drawLine(color, p - Offset(reach, 0f), p + Offset(reach, 0f), 1.dp.toPx(), StrokeCap.Round)
                drawLine(color, p - Offset(0f, reach), p + Offset(0f, reach), 1.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

private val astrolabe = TransformOrigin(0.96f, 0.15f)

/**
 * Periodic diagonal metallic gold-leaf sheen sweeping across Cover Banners and Wallet Cards. It fades with the
 * ambient motion instead of freezing as a bright stripe halfway across.
 */
@Composable
fun Modifier.foilShimmer(
    periodMs: Int = 4600,
    shimmerColor: Color = AntiqueBright,
    alpha: Float = 0.20f,
): Modifier {
    val ambient = LocalAmbientMotion.current
    return this.drawWithCache {
        val band = size.width * 0.28f
        val sheen = Brush.linearGradient(
            colors = listOf(Color.Transparent, shimmerColor.copy(alpha = alpha), Color.Transparent),
            start = Offset(-band, 0f),
            end = Offset(band * 0.35f, size.height),
        )
        onDrawWithContent {
            drawContent()
            val progress = -0.35f + 2f * FastOutSlowInEasing.transform(ambient.loop(periodMs))
            if (ambient.strength > 0f && progress in -0.25f..1.25f) {
                val x = progress * size.width
                translate(left = x) { drawRect(sheen, Offset(-x, 0f), size, ambient.strength) }
            }
        }
    }.graphicsLayer() // The banner underneath keeps its recording while the sheen passes over it.
}

/**
 * Staggered JRPG entrance animation: crisp upward/diagonal snap + spring settle + fade-in.
 */
@Composable
fun Modifier.metaphorEntrance(
    key: Any = Unit,
    delayMs: Int = 0,
    offsetYDp: Float = 18f,
): Modifier {
    var visible by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (delayMs > 0) delay(delayMs.toLong())
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "EntranceAlpha",
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else offsetYDp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "EntranceY",
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.965f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "EntranceScale",
    )
    return this.graphicsLayer {
        this.alpha = alpha
        this.translationY = offsetY * density
        this.scaleX = scale
        this.scaleY = scale
    }
}

/**
 * Brief sweeping carmine/gold slash glint across the top edge whenever a route or tab changes.
 */
@Composable
fun RouteSlashEffect(routeKey: String, modifier: Modifier = Modifier) {
    val sweep = remember { Animatable(1.3f) }
    LaunchedEffect(routeKey) {
        sweep.snapTo(-0.3f)
        sweep.animateTo(1.3f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
    }
    Canvas(modifier.graphicsLayer()) {
        if (sweep.value !in -0.2f..1.25f) return@Canvas
        val w = size.width * 0.42f
        val x = sweep.value * size.width
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, CarmineBright.copy(alpha = 0.75f), AntiqueBright, Color.Transparent),
                startX = x - w, endX = x + w * 0.2f,
            ),
            start = Offset(x - w, size.height / 2f),
            end = Offset(x + w * 0.2f, size.height / 2f),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Subtle rotating brass halo ring used around the floating center Royal Seal "+" crest.
 */
@Composable
fun RotatingSealHalo(
    modifier: Modifier = Modifier,
    color: Color = Antique,
) {
    val ambient = LocalAmbientMotion.current
    Spacer(modifier.graphicsLayer().drawWithCache {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.50f
        val glow = Brush.radialGradient(
            listOf(CarmineBright.copy(alpha = 0.30f), Antique.copy(alpha = 0.14f), Color.Transparent),
            center = c, radius = r,
        )
        val ring = Stroke(0.9.dp.toPx())
        onDrawBehind {
            val pulse = 0.55f + 0.45f * ambient.swing(1_800)
            drawCircle(glow, r, c, alpha = pulse)
            rotate(360f * ambient.loop(12_000), pivot = c) {
                val ringR = size.minDimension * 0.45f
                drawCircle(color.copy(alpha = 0.38f * pulse), ringR, c, style = ring)
                for (i in 0 until 4) {
                    val rad = i * (PI / 2)
                    val p = Offset(c.x + cos(rad).toFloat() * ringR, c.y + sin(rad).toFloat() * ringR)
                    drawDiamond(p, 2.dp.toPx(), AntiqueBright.copy(alpha = 0.75f * pulse))
                }
            }
        }
    })
}
