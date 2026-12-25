package vn.qltc.sokysu

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class RateSyncTest {
    @Test
    fun nextRunTargetsThreeThirtyAm() {
        val zone = ZoneId.of("Europe/Rome")
        val before = ZonedDateTime.of(2026, 12, 25, 1, 25, 0, 0, zone)
        assertEquals("2026-12-25T03:30", RateSync.nextRun(before).toLocalDateTime().toString())
        val after = ZonedDateTime.of(2026, 12, 25, 8, 0, 0, 0, zone)
        assertEquals("2026-12-26T03:30", RateSync.nextRun(after).toLocalDateTime().toString())
    }
}
