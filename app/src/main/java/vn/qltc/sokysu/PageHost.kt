package vn.qltc.sokysu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * How pages change in both skins. A page is composed first and moves afterwards: composing one takes longer than a frame, so an
 * animation that starts together with it has lost its beginning by the time anything is drawn, and reads as a jump. From then on
 * only layers move, nothing is composed or measured again.
 */
private object Turning {
    /** Leaves fast, lands softly. */
    val land = CubicBezierEasing(.05f, .7f, .1f, 1f)
    val leave = CubicBezierEasing(.3f, 0f, .8f, .15f)
    const val MOVE = 320
    const val APPEAR = 200
    const val VANISH = 90
    /** How far a page travels, in dp: a neighbour a little, one that is opened from another further. */
    const val BESIDE = 36f
    const val ABOVE = 88f
    const val INSIDE = 24f
    const val RISE = 72f
}

/** The first frame carries the cost of composing, the second one is the first that comes on time. */
private suspend fun composed() = repeat(2) { withFrameNanos {} }

/** Where a page stands: [order] among the tabs, [depth] above its tab. [key] names it and keeps its scroll position. */
@Immutable
data class Place(val key: String, val order: Int, val depth: Int)

/** Which way to go from [from]: 1 onwards, −1 back, 0 for the same place shown anew. */
internal fun Place.directionFrom(from: Place): Int = if (order != from.order) order.compareTo(from.order) else depth.compareTo(from.depth)

@Stable
private class Leaf(val place: Place, shown: Boolean) {
    val alpha = Animatable(if (shown) 1f else 0f)
    /** In dp. */
    val x = Animatable(0f)
    /** Where it goes: home, or away to where it is dropped. */
    var stays by mutableStateOf(true)
    var away by mutableFloatStateOf(0f)
}

/**
 * Shows the page at [place] and moves to another one whenever that changes, also halfway through the move before. With [keep] a
 * page that is met again stands where it was left, scroll position included; without it every visit starts anew.
 */
@Composable
fun PageHost(place: Place, modifier: Modifier = Modifier, keep: Boolean = true, content: @Composable (Place) -> Unit) {
    val saved = rememberSaveableStateHolder()
    val leaves = remember { mutableStateListOf(Leaf(place, shown = true)) }
    val current = leaves.first(Leaf::stays)
    if (current.place.key != place.key) {
        val direction = place.directionFrom(current.place)
        val reach = if (place.order == current.place.order) Turning.ABOVE else Turning.BESIDE
        current.stays = false
        // The page below moves less than the one that comes over it, which is what makes one look nearer.
        current.away = -direction * (if (direction > 0) Turning.BESIDE else reach)
        // Going back at once meets the page that is still on its way out.
        val known = leaves.firstOrNull { it.place.key == place.key }
        if (known != null) known.stays = true
        else leaves += Leaf(place, shown = false).also { it.away = direction * (if (direction < 0) Turning.BESIDE else reach) }
    }
    Box(modifier) {
        leaves.toList().forEach { leaf ->
            key(leaf.place.key) {
                LaunchedEffect(leaf.stays) {
                    composed()
                    coroutineScope {
                        if (leaf.stays) {
                            if (leaf.alpha.value == 0f) leaf.x.snapTo(leaf.away)
                            launch { leaf.x.animateTo(0f, tween(Turning.MOVE, easing = Turning.land)) }
                            leaf.alpha.animateTo(1f, tween(Turning.APPEAR, 40, LinearEasing))
                        } else {
                            launch { leaf.x.animateTo(leaf.away, tween(Turning.VANISH * 2, easing = Turning.leave)) }
                            leaf.alpha.animateTo(0f, tween(Turning.VANISH, easing = LinearEasing))
                            leaves.remove(leaf)
                        }
                    }
                }
                Box(
                    Modifier.fillMaxSize().zIndex(if (leaf.stays) 1f else 0f).then(if (leaf.stays) Modifier else Modifier.gone())
                        .graphicsLayer {
                            alpha = leaf.alpha.value; translationX = leaf.x.value * density
                            picture(leaf.alpha.value < 1f || leaf.x.value != 0f)
                        },
                    Alignment.TopCenter,
                ) { if (keep) saved.SaveableStateProvider(leaf.place.key) { content(leaf.place) } else content(leaf.place) }
            }
        }
    }
}

/**
 * While a page moves it is painted once and only that picture is shifted. Otherwise the shadows and hatches of the whole page are
 * drawn again for every frame, which takes a phone's graphics chip longer than a frame lasts.
 */
private fun GraphicsLayerScope.picture(moving: Boolean) { compositingStrategy = if (moving) CompositingStrategy.Offscreen else CompositingStrategy.Auto }

/** Still drawn, but neither touched nor read aloud. */
private fun Modifier.gone() = clearAndSetSemantics {}.pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
}

/** Moves whatever follows the tabs inside a page, once per change of [selected]. Hand it to each part with [turning]. */
@Stable
class Turn internal constructor(internal val from: Float) {
    internal val done = Animatable(if (from == 0f) 1f else 0f)
}

@Composable
fun rememberTurn(selected: Int): Turn {
    val last = remember { intArrayOf(selected) }
    val turn = remember(selected) { Turn(selected.compareTo(last[0]).toFloat()).also { last[0] = selected } }
    LaunchedEffect(turn) {
        if (turn.done.value == 1f) return@LaunchedEffect
        composed()
        turn.done.animateTo(1f, tween(Turning.MOVE - 40, easing = Turning.land))
    }
    return turn
}

fun Modifier.turning(turn: Turn) = graphicsLayer {
    val done = turn.done.value
    alpha = done
    translationX = (1 - done) * turn.from * Turning.INSIDE * density
}

/** A task that comes up over the whole app. It keeps drawing the last value while it sinks, after the caller has cleared it. */
@Composable
fun <T : Any> Rising(value: T?, content: @Composable (T) -> Unit) {
    var last by remember { mutableStateOf(value) }
    if (value != null && last != value) last = value
    val shown = remember { Animatable(0f) }
    val open = value != null
    LaunchedEffect(open) {
        if (open) {
            composed()
            shown.animateTo(1f, tween(Turning.MOVE - 20, easing = Turning.land))
        } else if (last != null) {
            shown.animateTo(0f, tween(Turning.APPEAR - 20, easing = Turning.leave))
            last = null
        }
    }
    last?.let {
        Box(
            Modifier.fillMaxSize().then(if (open) Modifier else Modifier.gone()).graphicsLayer {
                val rest = 1 - shown.value
                // Solid well before it lands, or the page behind would shine through all the way.
                alpha = (shown.value * 1.6f).coerceAtMost(1f)
                picture(rest > 0f)
                translationY = rest * Turning.RISE * density
            },
        ) { content(it) }
    }
}

/** The steps of a task that fills the screen: the next one comes from the right, an earlier one from the left. */
@Composable
fun <T : Any> StepHost(step: T, index: Int, modifier: Modifier = Modifier, key: (T) -> String = { it.toString() }, content: @Composable (T) -> Unit) {
    // Observed, because a step can change without becoming another one: an answer that is picked, an entry that is edited.
    val steps = remember { mutableStateMapOf<String, T>() }
    val name = key(step)
    if (steps[name] != step) steps[name] = step
    PageHost(Place(name, index, 0), modifier, keep = false) { place -> steps[place.key]?.let { content(it) } }
}
