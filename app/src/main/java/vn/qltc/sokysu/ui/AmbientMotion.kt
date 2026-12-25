package vn.qltc.sokysu.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext

/**
 * How fast ambient motion plays: full speed around a touch, easing to a standstill once the screen has been left
 * alone. Plain arithmetic on frame times, so resting can be tested without a screen.
 */
class MotionPace(private val restAfter: Long = 4_000, private val easeOut: Long = 900, private val easeIn: Long = 250) {
    /** Milliseconds of motion shown so far. It never goes back, so everything resumes exactly where it stopped. */
    var played = 0.0
        private set
    var speed = 0f
        private set
    private var quiet = 0L
    private var last: Long? = null

    fun touch() { quiet = 0 }

    /** Moves on to the frame at [now]; false once motion has come to rest and needs no further frames. */
    fun frame(now: Long): Boolean {
        // A stall, or time spent in the background, must not show up as a leap.
        val step = (now - (last ?: now)).coerceIn(0, 100)
        quiet += step
        speed = minOf(((restAfter - quiet).toFloat() / easeOut).coerceIn(0f, 1f), speed + step.toFloat() / easeIn)
        played += step * speed.toDouble()
        val moving = quiet < restAfter
        last = if (moving) now else null
        return moving
    }

    fun stop() { speed = 0f; last = null }
}

/** One clock behind every looping effect. At rest it asks for no frame at all, so an idle screen costs nothing. */
@Stable
class AmbientMotion {
    private val pace = MotionPace()
    private val touched = Channel<Unit>(Channel.CONFLATED)
    private var running = false

    /** Off while the battery saver is on. */
    var allowed = true

    /** Read these only while drawing or in a graphicsLayer block; anywhere else they recompose every frame. */
    private var time by mutableDoubleStateOf(0.0)
    var strength by mutableFloatStateOf(0f)
        private set

    /** Progress of a loop that starts over every [period] ms. */
    fun loop(period: Int): Float = (time % period / period).toFloat()

    /** Progress of a loop that eases there and back again, [period] ms each way. */
    fun swing(period: Int): Float = loop(period * 2).let { FastOutSlowInEasing.transform(if (it < .5f) it * 2 else 2 - it * 2) }

    /** Whole and part loops since the start, for motion whose speed differs per element. */
    fun turns(period: Int): Double = time / period

    fun wake() {
        pace.touch()
        if (!running) touched.trySend(Unit)
    }

    suspend fun run() {
        // The system setting that slows down or removes animations; it can change while the app is open.
        val scale = currentCoroutineContext()[MotionDurationScale]
        while (true) {
            touched.receive()
            running = true
            do {
                val factor = scale?.scaleFactor ?: 1f
                if (!allowed || factor <= 0f) break
                val moving = withInfiniteAnimationFrameMillis { now ->
                    val before = pace.played
                    pace.frame(now).also {
                        time += (pace.played - before) / factor
                        strength = pace.speed
                    }
                }
            } while (moving)
            pace.stop()
            strength = 0f
            running = false
        }
    }
}

val LocalAmbientMotion = staticCompositionLocalOf { AmbientMotion() }

/** Gives everything inside one ambient clock and wakes it on any touch, before the touched element sees it. */
@Composable
fun AmbientStage(content: @Composable () -> Unit) {
    val ambient = remember { AmbientMotion() }
    val context = LocalContext.current
    DisposableEffect(context, ambient) {
        val power = context.getSystemService(PowerManager::class.java)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { ambient.allowed = !power.isPowerSaveMode }
        }
        ambient.allowed = !power.isPowerSaveMode
        context.registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(ambient) { ambient.run() }
    LifecycleResumeEffect(ambient) {
        ambient.wake()
        onPauseOrDispose {}
    }
    CompositionLocalProvider(LocalAmbientMotion provides ambient) {
        Box(
            // Its own layer: whatever stands still is recorded once instead of along with every ambient frame.
            Modifier.fillMaxSize().graphicsLayer().pointerInput(ambient) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        ambient.wake()
                    }
                }
            },
        ) { content() }
    }
}
