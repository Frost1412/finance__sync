package vn.qltc.sokysu

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import kotlin.math.abs
import kotlin.math.hypot

/** What leads from one page to the next. */
enum class Passage {
    /** To a neighbour: another tab, another step of a task. */
    BESIDE,
    /** Into something the page shows, and out of it again. */
    WITHIN,
    /** To a task that lies over the whole app. */
    TASK,
    /** The same page told anew, in another language or from another ledger. */
    RENEWED,
}

/**
 * One page lying over another, for as long as either of them moves. [way] is 1 onwards and −1 back; [origin] is where the finger
 * asked for it, unspecified if none did.
 */
@Stable
class Crossing internal constructor(val kind: Passage, val way: Int, val origin: Offset, shown: Float) {
    internal val clock = Animatable(shown)
    /** How much of the upper page is there, from 0 to 1. Read it while drawing. */
    val shown: Float get() = clock.value
    /** Whether the upper page is on its way in, or being taken away. */
    var opening by mutableStateOf(true)
        internal set

    internal suspend fun play(scenery: Scenery) { clock.animateTo(if (opening) 1f else 0f, scenery.pace(kind, opening)) }
}

/**
 * How a skin changes its pages. Everything here is called while drawing and gets a page as a finished picture, so whatever it does
 * with it costs neither composition nor measuring. Pages have no ground of their own: two of them must never lie on the same spot.
 */
interface Scenery {
    fun pace(kind: Passage, opening: Boolean): FiniteAnimationSpec<Float>

    /** Whether going this [way] takes the old page off the new one, instead of laying the new one over it. */
    fun lifts(way: Int): Boolean = false

    /** Draws the upper page and whatever runs along its edge. */
    fun DrawScope.above(crossing: Crossing, page: DrawScope.() -> Unit)

    /** Draws a page underneath, leaving out all that [above] covers. */
    fun DrawScope.below(crossing: Crossing, page: DrawScope.() -> Unit)

    /** The part of a page that changes with its tabs. [done] runs from 0 to 1; [way] is 0 if there is nothing to show. */
    fun turning(way: Float, done: () -> Float): Modifier
}

/** Set by each skin for everything inside it. */
val LocalScenery = staticCompositionLocalOf<Scenery> { error("No skin") }

/** Where the screen was touched last, so a page can come out of what was pressed. */
class Touch {
    private var at = Offset.Unspecified
    private var time = 0L

    fun down(position: Offset) { at = position; time = SystemClock.uptimeMillis() }

    /** Unspecified if the last touch is too old to have been the reason. */
    fun recent(): Offset = if (SystemClock.uptimeMillis() - time < 900) at else Offset.Unspecified
}

val LocalTouch = staticCompositionLocalOf { Touch() }

/** Sees every touch before the element that is touched. */
fun Modifier.noting(touch: Touch) = pointerInput(touch) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.changedToDownIgnoreConsumed() }?.let { touch.down(it.position) }
    }
}

/** Tells where the last touch was, as seen from the element that carries [modifier]. */
@Stable
internal class Finger(private val touch: Touch) {
    private var spot: LayoutCoordinates? = null
    val modifier = Modifier.onPlaced { spot = it }

    fun origin(): Offset {
        val at = touch.recent()
        val here = spot
        return if (at.isSpecified && here != null && here.isAttached) here.windowToLocal(at) else Offset.Unspecified
    }
}

@Composable
internal fun rememberFinger(): Finger = LocalTouch.current.let { remember(it) { Finger(it) } }

/** How far a circle around [this] has to reach to cover all of [size]. */
fun Offset.reachIn(size: Size): Float = hypot(maxOf(abs(x), abs(size.width - x)), maxOf(abs(y), abs(size.height - y)))

/** The same for a diamond, whose radius is measured along its axes. */
fun Offset.diamondIn(size: Size): Float = maxOf(abs(x), abs(size.width - x)) + maxOf(abs(y), abs(size.height - y))

fun Offset.orElse(other: Offset): Offset = if (isSpecified) this else other
