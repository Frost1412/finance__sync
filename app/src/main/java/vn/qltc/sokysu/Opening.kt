package vn.qltc.sokysu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import vn.qltc.sokysu.ui.AppStrings

/** The part of the day the app is opened in; each has a greeting and a sky of its own. */
enum class DayPart {
    MORNING, NOON, AFTERNOON, EVENING, NIGHT;

    fun greeting(s: AppStrings) = when (this) {
        MORNING -> s.pick("Chào buổi sáng", "Good morning")
        NOON -> s.pick("Chào buổi trưa", "Good day")
        AFTERNOON -> s.pick("Chào buổi chiều", "Good afternoon")
        EVENING -> s.pick("Chào buổi tối", "Good evening")
        NIGHT -> s.pick("Khuya rồi đấy", "Up late")
    }

    /** Where the sun or moon stands on its way over the screen, from 0 at the left to 1 at the right. */
    val height get() = when (this) { MORNING -> .2f; NOON -> .5f; AFTERNOON -> .74f; EVENING -> .3f; NIGHT -> .62f }
    val dark get() = this == EVENING || this == NIGHT

    companion object {
        fun at(time: LocalTime): DayPart = when (time.hour) { in 5..10 -> MORNING; in 11..13 -> NOON; in 14..17 -> AFTERNOON; in 18..22 -> EVENING; else -> NIGHT }
    }
}

/**
 * What is played over the first page when the app starts: it takes over from the still picture Android shows, bridges the moment
 * the ledger needs to load, and parts. [into] and [out] run from 0 to 1 and are read while drawing.
 */
@Stable
class Opening internal constructor() {
    private val enter = Animatable(0f)
    private val leave = Animatable(0f)
    val into: Float get() = enter.value
    val out: Float get() = leave.value
    /** A tap is enough to be let in at once. */
    var hurried by mutableStateOf(false)

    internal suspend fun play(ready: () -> Boolean) {
        // Composing the first page costs several frames, and the picture must not jump because of it.
        repeat(3) { withFrameNanos {} }
        enter.animateTo(1f, tween(ENTER, easing = LinearEasing))
        withTimeoutOrNull(PATIENCE) { snapshotFlow(ready).first { it } }
        part()
    }

    internal suspend fun part() { leave.animateTo(1f, tween(LEAVE, easing = LinearEasing)) }

    private companion object {
        const val ENTER = 1_050
        const val LEAVE = 420
        const val PATIENCE = 4_000L
    }
}

/** [seen] is false for as long as the lock screen lies over the app: nothing is played to nobody. */
@Composable
fun rememberOpening(seen: Boolean, ready: Boolean, done: () -> Unit): Opening {
    val opening = remember { Opening() }
    val loaded by rememberUpdatedState(ready)
    LaunchedEffect(seen, opening.hurried) {
        if (!seen) return@LaunchedEffect
        if (opening.hurried) opening.part() else opening.play { loaded }
        done()
    }
    return opening
}

/** The stretch of [from]..[to] within a clock that runs from 0 to 1. */
fun Float.span(from: Float, to: Float): Float = ((this - from) / (to - from)).coerceIn(0f, 1f)
