package vn.qltc.sokysu

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.delay

/*
 * The small moments both skins share: money that visibly leaves, a flame that flares up, an entry that arrives. They run once,
 * after something has happened, and never hold up the next tap. With animations switched off in the phone's settings every one
 * of them shows its end at once.
 */

/** Remembers what each figure said when it was last looked at, so that a change made elsewhere is still seen to happen. */
@Stable
class Moments {
    internal val figures = HashMap<String, Double>()
    /** A form or the opening lies over the page: what changes meanwhile waits until it can be seen. */
    var covered by mutableStateOf(false)
    /** The entry that was just written; its row greets it once. */
    var written by mutableStateOf<String?>(null)
}

/** Without one, as in a preview, every figure simply stands still. */
val LocalMoments = staticCompositionLocalOf<Moments?> { null }

private val settle = CubicBezierEasing(.16f, 1f, .3f, 1f)

/** A figure on its way from what was seen last to what is true now. */
@Stable
class Rolling internal constructor(start: Double) {
    internal var from = start
    internal var to by mutableStateOf(start)
    /** One clock for the digits, the bar and the tag beside them. */
    internal val clock = Animatable(1f)

    val value: Double get() = from + (to - from) * settle.transform((clock.value / .6f).coerceAtMost(1f))
    /** Stays behind for a moment and then follows, like the bar of a fighter who has been hit. */
    val ghost: Double get() = from + (to - from) * FastOutSlowInEasing.transform(((clock.value - .42f) / .5f).coerceIn(0f, 1f))
    /** Where the move began and where it ends. */
    val start: Double get() = from
    val end: Double get() = to
    val change: Double get() = to - from
    val time: Float get() = clock.value
    val moving: Boolean get() = clock.value < 1f
    fun rounded(): Long = if (moving) value.roundToLong() else to.roundToLong()

    internal suspend fun roll(next: Double) {
        from = value
        clock.snapTo(0f)
        to = next
        clock.animateTo(1f, tween(ROLL, easing = LinearEasing))
    }

    internal suspend fun jump(next: Double) {
        from = next
        to = next
        clock.snapTo(1f)
    }
}

private const val ROLL = 1_250

/** [key] names the figure across pages; a figure that means something else, such as another day's, needs another key. */
@Composable
fun rememberRolling(key: String, value: Double): Rolling {
    val moments = LocalMoments.current ?: return remember(value) { Rolling(value) }
    val rolling = remember(moments, key) { Rolling(moments.figures[key] ?: value) }
    val covered = moments.covered
    val still = motionIsOff()
    LaunchedEffect(rolling, value, covered, still) {
        if (still) {
            rolling.jump(value)
            moments.figures[key] = value
            return@LaunchedEffect
        }
        if (covered) return@LaunchedEffect
        if (rolling.value != value) {
            // The page is still landing, or the form still sinking.
            delay(260)
            moments.figures[key] = value
            rolling.roll(value)
        }
        moments.figures[key] = value
    }
    return rolling
}

@Composable
fun rememberRolling(key: String, value: Long): Rolling = rememberRolling(key, value.toDouble())

/** What just came or went, rising beside the figure and gone again. It takes no room and is not read aloud. */
@Composable
fun ChangeTag(rolling: Rolling, modifier: Modifier = Modifier, content: @Composable (Double) -> Unit) {
    if (!rolling.moving || rolling.change == 0.0) return
    Box(
        modifier.clearAndSetSemantics {}.layout { measurable, constraints ->
            val tag = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            layout(0, 0) { tag.placeWithLayer(-tag.width, 0) {
                val t = rolling.time
                alpha = (t / .08f).coerceAtMost(1f) * ((1 - t) / .3f).coerceIn(0f, 1f)
                translationY = (10 - 26 * settle.transform(t)) * density
                val pop = .7f + .3f * settle.transform((t / .2f).coerceAtMost(1f))
                scaleX = pop; scaleY = pop
            } }
        },
    ) { content(rolling.change) }
}

/** Splinters of a bar that has just lost the stretch [lost]: they burst off and fall. [time] runs from 0 to 1. */
fun DrawScope.splinters(lost: Rect, time: Float, color: Color, square: Boolean = false) {
    if (lost.width < 1f || time <= .1f || time >= .95f) return
    val t = (time - .1f) / .85f
    val count = (lost.width / 7.dp.toPx()).toInt().coerceIn(3, 18)
    repeat(count) { i ->
        val seed = noise(i)
        val x = lost.left + lost.width * (i + .5f) / count + (seed - .5f) * 26.dp.toPx() * t
        val y = lost.center.y + (-16 * noise(i + 31) * t + 46 * t * t).dp.toPx()
        val radius = (1.4f + 2.2f * noise(i + 7)).dp.toPx() * (1 - t * .6f)
        shard(Offset(x, y), radius, color.copy(alpha = color.alpha * (1 - t)), square)
    }
}

private fun noise(i: Int): Float = (sin(i * 12.9898 + 4.1414) * 43758.5453).let { (it - kotlin.math.floor(it)).toFloat() }

private fun DrawScope.shard(at: Offset, radius: Float, color: Color, square: Boolean) {
    if (square) drawRect(color, at - Offset(radius, radius), Size(radius * 2, radius * 2))
    else drawPath(Path().apply { moveTo(at.x, at.y - radius); lineTo(at.x + radius, at.y); lineTo(at.x, at.y + radius); lineTo(at.x - radius, at.y); close() }, color)
}

/** Sparks thrown out from the middle, slowing down and sinking a little. */
fun DrawScope.sparks(time: Float, colors: List<Color>, count: Int = 22, square: Boolean = false, center: Offset = this.center, reach: Float = size.minDimension * .62f) {
    if (time <= 0f || time >= 1f) return
    val out = settle.transform(time)
    repeat(count) { i ->
        val angle = 2 * PI * (i + noise(i) * .8f) / count
        val far = reach * (.55f + .45f * noise(i + 11)) * out
        val at = center + Offset(cos(angle).toFloat() * far, sin(angle).toFloat() * far + reach * .22f * time * time)
        shard(at, (1.6f + 2.8f * noise(i + 3)).dp.toPx() * (1 - time * .7f), colors[i % colors.size].copy(alpha = (1 - time).coerceIn(0f, 1f)), square)
    }
}

/**
 * The flame of the streak. [heat] goes from 0, burnt out, to 1, burning, and may pass 1 while it flares up; [breath] is any
 * steadily growing number of turns that makes it flicker. Both are read while drawing, so a burning flame composes nothing.
 */
@Composable
fun StreakFlame(outer: List<Color>, inner: Color, ash: Color, modifier: Modifier = Modifier, core: Color = ash, heat: () -> Float, breath: () -> Float) = Canvas(modifier) {
    val warm = heat()
    val turn = breath() * 2 * PI
    val alive = warm.coerceIn(0f, 1f)
    val sway = (sin(turn) * .7 + sin(turn * 2.3) * .35).toFloat() * alive
    val stretch = 1f + (sin(turn * 1.7) * .045f).toFloat() * alive
    fun tongue(scale: Float, lean: Float) = flamePath(scale * warm.coerceAtLeast(.0f), scale * warm * stretch, lean)
    val cold = flamePath(1f, 1f, 0f)
    if (alive < 1f) {
        drawPath(cold, ash, alpha = 1 - alive)
        drawPath(flamePath(.5f, .5f, 0f), core, alpha = 1 - alive)
    }
    if (warm > .02f) {
        // Burns solid as soon as it has caught: falling back after the flare it shrinks but does not pale.
        val solid = (alive * 3).coerceAtMost(1f)
        drawPath(tongue(1f, sway), Brush.verticalGradient(outer, 0f, size.height), alpha = solid)
        drawPath(tongue(.5f, -sway * .8f), inner, alpha = solid)
    }
}

/** Stands on the foot of a 24-unit square; the higher a point, the more it leans. */
private fun DrawScope.flamePath(wide: Float, tall: Float, lean: Float): Path = Path().apply {
    val u = size.minDimension / 24
    val left = (size.width - 24 * u) / 2
    val top = (size.height - 24 * u) / 2
    fun x(v: Float, y: Float) = left + (12 + (v - 12) * wide + lean * (21 - y) / 19 * wide) * u
    fun y(v: Float) = top + (21 + (v - 21) * tall) * u
    fun curve(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) = cubicTo(x(a, b), y(b), x(c, d), y(d), x(e, f), y(f))
    moveTo(x(12f, 2f), y(2f))
    curve(13f, 6f, 18.5f, 8f, 18.5f, 14f); curve(18.5f, 18.4f, 15.6f, 21f, 12f, 21f); curve(8.4f, 21f, 5.5f, 18.4f, 5.5f, 14f)
    curve(5.5f, 11f, 7.8f, 10f, 8.4f, 7f); curve(9.9f, 8f, 10.4f, 9.5f, 10.4f, 11f); curve(12f, 9f, 12.6f, 5f, 12f, 2f)
    close()
}

/**
 * How a day joins the streak: the flame of yesterday stands there cold, catches, flares up and burns on while the number turns
 * over. [caught] is the moment for the haptic; [heat] and [burst] are read while drawing.
 */
@Stable
class Ignition internal constructor() {
    var caught by mutableStateOf(false)
        internal set
    internal val warm = Animatable(0f)
    internal val sparks = Animatable(0f)
    val heat: Float get() = warm.value
    val burst: Float get() = sparks.value
}

@Composable
fun rememberIgnition(ready: Boolean, catch: () -> Unit): Ignition {
    val ignition = remember { Ignition() }
    val still = motionIsOff()
    LaunchedEffect(ready, still) {
        if (!ready || ignition.caught) return@LaunchedEffect
        // Long enough to read the old number once the page has landed.
        if (!still) delay(700)
        ignition.caught = true
        catch()
    }
    // Apart from the wait above, so that nothing that changes on the page can cut the flame off halfway.
    LaunchedEffect(ignition.caught, still) {
        if (ignition.caught) {
            if (still) ignition.warm.snapTo(1f)
            else ignition.warm.animateTo(1f, spring(dampingRatio = .4f, stiffness = Spring.StiffnessLow))
        }
    }
    LaunchedEffect(ignition.caught, still) {
        if (ignition.caught) {
            if (still) ignition.sparks.snapTo(1f)
            else ignition.sparks.animateTo(1f, tween(1_100, easing = LinearEasing))
        }
    }
    return ignition
}

/** A count whose old figure is pushed out by the new one: upwards when it grows. */
@Composable
fun TurningCount(count: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) = AnimatedContent(
    count, modifier, contentAlignment = Alignment.Center, label = "Count",
    transitionSpec = {
        val way = if (targetState > initialState) 1 else -1
        (slideInVertically(spring(.62f, Spring.StiffnessMediumLow)) { it * way } + fadeIn(tween(160))) togetherWith (slideOutVertically(tween(220)) { -it * way } + fadeOut(tween(160)))
    },
) { content(it) }

/** The row of the entry that was just written slides in under a passing light, once. */
@Composable
fun Modifier.arriving(id: String, light: Color): Modifier {
    val moments = LocalMoments.current ?: return this
    val here = moments.written == id
    val shown = remember(id) { Animatable(1f) }
    val covered = moments.covered
    LaunchedEffect(here, covered) {
        if (!here || covered) return@LaunchedEffect
        shown.snapTo(0f)
        shown.animateTo(1f, tween(900, easing = LinearEasing))
        moments.written = null
    }
    return graphicsLayer {
        val t = settle.transform((shown.value / .5f).coerceAtMost(1f))
        alpha = t
        translationX = (t - 1) * 40 * density
    }.drawWithContent {
        drawContent()
        val t = shown.value
        if (t >= 1f) return@drawWithContent
        val x = size.width * (t * 1.7f - .35f)
        val band = size.width * .3f
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, light.copy(alpha = .34f * (1 - t * .6f)), Color.Transparent), x - band, x + band))
    }
}

/** A short jump of a figure whenever [key] changes, such as at every digit that is typed. */
@Composable
fun Modifier.nudge(key: Any): Modifier {
    val size = remember { Animatable(1f) }
    val first = remember { arrayOf(key) }
    LaunchedEffect(key) {
        if (first[0] == key) return@LaunchedEffect
        first[0] = key
        size.snapTo(1.07f)
        size.animateTo(1f, spring(dampingRatio = .5f, stiffness = Spring.StiffnessMedium))
    }
    return graphicsLayer { scaleX = size.value; scaleY = size.value }
}
