package vn.qltc.sokysu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics

/** The first frame carries the cost of composing, the second one is the first that comes on time. */
internal suspend fun composed() = repeat(2) { withFrameNanos {} }

/** Where a page stands: [order] among the tabs, [depth] above its tab. [key] names it and keeps its scroll position. */
@Immutable
data class Place(val key: String, val order: Int, val depth: Int)

/** Which way to go from [from]: 1 onwards, −1 back, 0 for the same place shown anew. */
internal fun Place.directionFrom(from: Place): Int = if (order != from.order) order.compareTo(from.order) else depth.compareTo(from.depth)

@Stable
private class Leaf(val place: Place, crossing: Crossing) {
    /** How it lies over the leaves below it. */
    var crossing by mutableStateOf(crossing)
}

/**
 * Shows the page at [place] and moves to another one whenever that changes, also halfway through the move before. With [keep] a
 * page that is met again stands where it was left, scroll position included; without it every visit starts anew.
 *
 * A page is composed first and moves afterwards: composing one takes longer than a frame, so an animation that starts together with
 * it has lost its beginning by the time anything is drawn, and reads as a jump. How it moves is up to the [Scenery] of the skin.
 */
@Composable
fun PageHost(place: Place, modifier: Modifier = Modifier, keep: Boolean = true, content: @Composable (Place) -> Unit) {
    val saved = rememberSaveableStateHolder()
    val scenery = LocalScenery.current
    val finger = rememberFinger()
    val still = motionIsOff()
    /** The last one lies on top. */
    val leaves = remember { mutableStateListOf(Leaf(place, Crossing(Passage.BESIDE, 1, Offset.Unspecified, 1f))) }
    val shown = remember { arrayOf(place) }
    if (still) {
        val leaf = leaves.singleOrNull()
        if (leaf == null || leaf.place.key != place.key || leaf.crossing.shown != 1f || !leaf.crossing.opening) {
            leaves.clear()
            leaves.add(Leaf(place, Crossing(Passage.BESIDE, 1, Offset.Unspecified, 1f)))
        }
        shown[0] = place
    } else if (shown[0].key != place.key) {
        val from = leaves.first { it.place.key == shown[0].key }
        shown[0] = place
        val known = leaves.indexOfFirst { it.place.key == place.key }
        // Going back at once meets the page that is still there: what covers it is taken off the way it came.
        if (known >= 0) leaves.forEachIndexed { i, leaf -> leaf.crossing.opening = i <= known }
        else {
            val way = place.directionFrom(from.place)
            val kind = if (way == 0) Passage.RENEWED else if (place.order != from.place.order) Passage.BESIDE else Passage.WITHIN
            if (kind == Passage.WITHIN && way < 0) {
                // A page goes back into the spot it was opened from. One that is still moving finishes the way it began.
                if (from.crossing.shown == 1f && !(kind == Passage.WITHIN && from.crossing.kind == kind)) from.crossing = Crossing(kind, way, Offset.Unspecified, 1f)
                from.crossing.opening = false
                leaves.add(leaves.indexOf(from), Leaf(place, Crossing(kind, way, Offset.Unspecified, 1f)))
            } else leaves += Leaf(place, Crossing(kind, way, finger.origin(), 0f))
        }
    }
    Box(modifier.then(finger.modifier)) {
        leaves.toList().forEach { leaf ->
            key(leaf.place.key) {
                val crossing = leaf.crossing
                if (!still) LaunchedEffect(crossing, crossing.opening) {
                    if (crossing.shown == 0f || crossing.shown == 1f) composed()
                    crossing.play(scenery)
                    if (!crossing.opening) leaves.remove(leaf)
                    else if (leaf.place.key == shown[0].key) leaves.indexOf(leaf).let { if (it > 0) leaves.removeRange(0, it) }
                }
                // Two layers: the inner one is the picture of the page, the outer one says where its parts go.
                val scene = if (still) Modifier else Modifier.graphicsLayer().drawWithContent {
                    val page: DrawScope.() -> Unit = { this@drawWithContent.drawContent() }
                    val over = leaves.indexOf(leaf) + 1
                    // Taken away already, but drawn once more before the next composition: it must not flash up again.
                    if (over == 0) return@drawWithContent
                    if (leaves.size == 1) drawContent() else covered(scenery, leaves, leaves.lastIndex, over) { lying(scenery, leaf.crossing, page) }
                }.graphicsLayer { picture(leaves.size > 1) }
                Box(
                    Modifier.fillMaxSize().then(if (leaf.place.key == place.key) Modifier else Modifier.gone()).then(scene),
                    Alignment.TopCenter,
                ) { if (keep) saved.SaveableStateProvider(leaf.place.key) { content(leaf.place) } else content(leaf.place) }
            }
        }
    }
}

/** Everything from [last] down to [first] lies over the page and takes its share of it. */
private fun DrawScope.covered(scenery: Scenery, leaves: List<Leaf>, last: Int, first: Int, page: DrawScope.() -> Unit) {
    if (last < first) page() else with(scenery) { below(leaves[last].crossing) { covered(scenery, leaves, last - 1, first, page) } }
}

private fun DrawScope.lying(scenery: Scenery, crossing: Crossing, page: DrawScope.() -> Unit) = when (crossing.shown) {
    1f -> page()
    0f -> Unit
    else -> with(scenery) { above(crossing, page) }
}

/**
 * While a page moves it is painted once and only that picture is shifted. Otherwise the shadows and hatches of the whole page are
 * drawn again for every frame, which takes a phone's graphics chip longer than a frame lasts.
 */
internal fun GraphicsLayerScope.picture(moving: Boolean) { compositingStrategy = if (moving) CompositingStrategy.Offscreen else CompositingStrategy.Auto }

/** Still drawn, but neither touched nor read aloud. */
internal fun Modifier.gone() = clearAndSetSemantics {}.pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
}

/** Moves whatever follows the tabs inside a page, once per change of [selected]. Hand it to each part with [turning]. */
@Stable
class Turn internal constructor(from: Float, scenery: Scenery) {
    internal val done = Animatable(if (from == 0f) 1f else 0f)
    internal val modifier = scenery.turning(from) { done.value }
}

@Composable
fun rememberTurn(selected: Int): Turn {
    val scenery = LocalScenery.current
    val last = remember { intArrayOf(selected) }
    val still = motionIsOff()
    val turn = remember(selected, still) {
        val way = if (still) 0f else selected.compareTo(last[0]).toFloat()
        Turn(way, scenery).also { last[0] = selected }
    }
    LaunchedEffect(turn) {
        if (turn.done.value == 1f) return@LaunchedEffect
        composed()
        turn.done.animateTo(1f, tween(300, easing = CubicBezierEasing(.05f, .7f, .1f, 1f)))
    }
    return turn
}

fun Modifier.turning(turn: Turn) = then(turn.modifier)

/** A task that comes up over the whole app. It keeps drawing the last value while it leaves, after the caller has cleared it. */
@Composable
fun <T : Any> Rising(value: T?, content: @Composable (T) -> Unit) {
    val scenery = LocalScenery.current
    val finger = rememberFinger()
    val still = motionIsOff()
    var last by remember { mutableStateOf(value) }
    if (value != null && last != value) last = value
    val open = value != null
    // It goes back to where it came from, even if it was closed from somewhere else.
    var crossing by remember { mutableStateOf(Crossing(Passage.TASK, 1, Offset.Unspecified, 0f)) }
    if (still) {
        last = value
        val shown = if (open) 1f else 0f
        if (crossing.shown != shown) crossing = Crossing(Passage.TASK, 1, Offset.Unspecified, shown)
    } else if (open && !crossing.opening && crossing.shown == 0f) {
        crossing = Crossing(Passage.TASK, 1, finger.origin(), 0f)
    }
    val now = crossing
    if (now.opening != open) now.opening = open
    if (!still) LaunchedEffect(now, open) {
        if (open && now.shown == 0f) composed()
        if (last != null) now.play(scenery)
        if (!open) last = null
    }
    // Always there, so the place of the finger can be told before the task itself exists.
    Box(Modifier.fillMaxSize().then(finger.modifier)) {
        last?.let {
            val scene = if (still) Modifier else Modifier.graphicsLayer()
                .drawWithContent { lying(scenery, now) { this@drawWithContent.drawContent() } }
                .graphicsLayer { picture(now.shown < 1f) }
            Box(
                Modifier.fillMaxSize().then(if (open) Modifier else Modifier.gone()).then(scene),
            ) { content(it) }
        }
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
