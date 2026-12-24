package vn.qltc.sokysu.ui

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AmbientMotionTest {
    /** Plays frames 16 ms apart until motion rests, at most [limit] of them, and returns how far each one moved. */
    private fun MotionPace.play(from: Long, limit: Int = 1_000): List<Double> = buildList {
        repeat(limit) { i ->
            val before = played
            val moving = frame(from + i * 16L)
            add(played - before)
            if (!moving) return@buildList
        }
    }

    @Test
    fun motionEasesToAStopFourSecondsAfterTheLastTouch() {
        val pace = MotionPace()
        pace.touch()
        val steps = pace.play(from = 0)
        assertEquals(4_000 / 16 + 1, steps.size)
        assertEquals("Đứng hẳn, không trôi thêm", 0f, pace.speed)
        assertTrue("Không bao giờ chạy lùi", steps.all { it >= 0 })
        assertTrue("Không khựng: mỗi khung chỉ đổi tốc độ một chút", steps.zipWithNext().all { (a, b) -> abs(a - b) <= 16 * 16 / 250.0 + 1e-3 })
        assertTrue("Khung cuối gần như đứng yên", steps.last() < 0.5)
    }

    @Test
    fun aTouchContinuesFromWhereMotionStopped() {
        val pace = MotionPace()
        pace.touch(); pace.play(from = 0)
        val rested = pace.played
        assertFalse("Chưa chạm thì vẫn nghỉ", pace.frame(60_000))
        assertEquals(rested, pace.played, 0.0)
        pace.touch()
        assertTrue(pace.frame(90_000))
        assertEquals("Khoảng nghỉ không làm nhảy vị trí", rested, pace.played, 0.0)
        pace.frame(90_016)
        assertTrue(pace.played > rested && pace.played < rested + 16)
    }

    @Test
    fun touchingKeepsItGoingAndAStallNeverLeaps() {
        val pace = MotionPace()
        repeat(1_000) { pace.touch(); assertTrue(pace.frame(it * 16L)) }
        assertEquals(1f, pace.speed)
        val before = pace.played
        assertTrue("Máy đứng 10 phút giữa chừng", pace.frame(1_000 * 16L + 600_000))
        assertTrue(pace.played - before <= 100)
        assertTrue("Đồng hồ lùi không làm hỏng gì", pace.frame(0))
    }

    /** The real loop on a hand-driven frame clock: `hasAwaiters` tells whether it is asking for another frame. */
    private fun stage(scale: Float = 1f, test: suspend (AmbientMotion, BroadcastFrameClock, frames: (Int) -> Int) -> Unit) = runBlocking {
        val clock = BroadcastFrameClock()
        val motion = AmbientMotion()
        val job = launch(Dispatchers.Unconfined + clock + object : MotionDurationScale { override val scaleFactor get() = scale }) { motion.run() }
        var now = 0L
        test(motion, clock) { wanted ->
            var drawn = 0
            repeat(wanted) { now += 16_000_000; if (clock.hasAwaiters) { clock.sendFrame(now); drawn++ } }
            drawn
        }
        job.cancel()
    }

    @Test
    fun noFrameIsRequestedAtRest() = stage { motion, clock, frames ->
        assertFalse("Chưa ai chạm", clock.hasAwaiters)
        motion.wake()
        assertTrue(clock.hasAwaiters)
        assertEquals("4 giây chuyển động trong một phút", 4_000 / 16 + 1, frames(60_000 / 16))
        assertFalse(clock.hasAwaiters)
        assertEquals(0f, motion.strength)
        val stopped = motion.loop(42_000)
        assertEquals(0, frames(1_000))
        motion.wake()
        frames(1)
        assertEquals("Chạy tiếp từ chỗ dừng", stopped, motion.loop(42_000), 0f)
        assertTrue(clock.hasAwaiters)
    }

    @Test
    fun manyTouchesLeaveNothingRunningBehind() = stage { motion, clock, frames ->
        repeat(500) { motion.wake(); motion.wake(); frames(1) }
        assertEquals(1f, motion.strength)
        assertEquals("Đếm từ lần chạm cuối", 4_000 / 16 - 1, frames(2_000))
        assertFalse(clock.hasAwaiters)
    }

    @Test
    fun removedAnimationsAndBatterySaverKeepEverythingStill() {
        stage(scale = 0f) { motion, clock, frames ->
            motion.wake()
            assertFalse(clock.hasAwaiters)
            assertEquals(0, frames(100))
            assertEquals(0f, motion.loop(1_000))
        }
        stage { motion, clock, frames ->
            motion.allowed = false
            motion.wake()
            assertEquals(0, frames(100))
            motion.allowed = true
            motion.wake()
            assertEquals(50, frames(50))
            motion.allowed = false
            assertTrue("Bật tiết kiệm pin giữa chừng thì dừng ngay", frames(100) <= 1)
            assertFalse(clock.hasAwaiters)
        }
    }

    @Test
    fun slowerSystemAnimationsSlowTheMotionToo() {
        var normal = 0f
        stage { motion, _, frames -> motion.wake(); frames(100); normal = motion.loop(100_000) }
        stage(scale = 2f) { motion, _, frames -> motion.wake(); frames(100); assertEquals(normal / 2, motion.loop(100_000), 1e-4f) }
    }

    @Test
    fun loopsStayInRangeAndSwingBothWays() = stage { motion, _, frames ->
        val seen = List(400) { motion.wake(); frames(1); motion.swing(1_000) }
        assertTrue(seen.all { it in 0f..1f })
        assertTrue(seen.min() < .05f && seen.max() > .95f)
        assertTrue("Không giật ở chỗ quay đầu", seen.zipWithNext().all { (a, b) -> abs(a - b) < .08f })
    }
}
