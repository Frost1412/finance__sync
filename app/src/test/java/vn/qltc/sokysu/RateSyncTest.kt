package vn.qltc.sokysu

import android.app.AlarmManager
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.exchange
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RateSyncTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 25)
    private val table = mapOf("EUR" to "1", "VND" to "30000", "USD" to "1.2", "JPY" to "180").mapValues { BigDecimal(it.value) }

    @After
    fun forget() = LedgerDatabase::class.java.getDeclaredField("shared").apply { isAccessible = true }.set(null, null)

    @Test
    fun everyCurrencyInUseGetsARateButTypedOnesStay() = runBlocking {
        val dao = LedgerDatabase.open(app).ledger()
        listOf("EUR", "EUR", "USD", "JPY").forEachIndexed { i, unit ->
            dao.upsert(Entry(id = "$i", date = "2026-12-24", time = "10:00", amount = 100, currency = unit, merchant = "x"))
        }
        dao.quote(Rate("USD", "1", "EUR", "0.9", "2026-12-01", manual = true))
        var calls = 0
        val fetch = suspend { calls++; table }
        assertTrue(RateSync.refreshIfStale(app, today = today, fetch = fetch))
        val rates = dao.exchange().first()
        assertEquals("1 EUR = 30.000 ₫", rates.quote("VND", "EUR")!!.text.replace('\u00a0', ' '))
        assertEquals("1 EUR = 180 JPY", rates.quote("JPY", "EUR")!!.text.replace('\u00a0', ' '))
        assertFalse(rates.quote("JPY", "EUR")!!.manual)
        rates.quote("USD", "EUR")!!.let { assertTrue("Tỷ giá nhập tay được giữ", it.manual && it.date == "2026-12-01") }
        assertFalse("Trong ngày không hỏi lại", RateSync.refreshIfStale(app, today = today, fetch = fetch))
        assertEquals(1, calls)
        assertTrue(RateSync.refreshIfStale(app, today = today.plusDays(1), fetch = fetch))
        assertFalse("Mất mạng thì để yên", RateSync.refreshIfStale(app, today = today.plusDays(2)) { error("offline") })
        assertEquals("2026-12-26", dao.exchange().first().quote("VND", "EUR")!!.date)
    }

    @Test
    fun switchedOffMeansNoRequestAndNoAlarm() = runBlocking {
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        RateSync.schedule(app)
        assertEquals(1, alarms.scheduledAlarms.size)
        RateSync.enable(app, false)
        assertTrue(alarms.scheduledAlarms.isEmpty())
        assertFalse(RateSync.refreshIfStale(app, force = true, today = today) { error("không được gọi") })
        RateSync.enable(app, true)
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun crossRatesKeepEnoughDigits() {
        assertEquals("25000.00", RateSync.cross(table, "USD", "EUR")?.let { RateSync.cross(table, "USD", "VND")!!.setScale(2).toPlainString() })
        assertEquals("0.833333", RateSync.cross(table, "USD", "EUR")!!.toPlainString())
        assertNull(RateSync.cross(table, "USD", "GBP"))
        assertThrows(IllegalStateException::class.java) { RateSync.parseTable("""{"result":"error"}""") }
        assertEquals(setOf("EUR", "VND"), RateSync.parseTable("""{"result":"success","rates":{"EUR":1,"VND":30000,"XXX":0}}""").keys)
    }

    @Test
    fun nextRunTargetsThreeThirtyAm() {
        val zone = ZoneId.of("Europe/Rome")
        val before = ZonedDateTime.of(2026, 12, 25, 1, 25, 0, 0, zone)
        assertEquals("2026-12-25T03:30", RateSync.nextRun(before).toLocalDateTime().toString())
        val after = ZonedDateTime.of(2026, 12, 25, 8, 0, 0, 0, zone)
        assertEquals("2026-12-26T03:30", RateSync.nextRun(after).toLocalDateTime().toString())
    }
}
