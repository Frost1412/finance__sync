package vn.qltc.sokysu

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.reportIn
import vn.qltc.sokysu.data.saveRate
import java.time.LocalDate

/** The overview is only worked out again when something it is made of changes, so each of those needs to be on the list. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LedgerModelTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before @After
    fun freshDatabase() = LedgerDatabase::class.java.getDeclaredField("shared").run { isAccessible = true; set(null, null) }

    @Test
    fun everythingTheOverviewShowsReachesIt() = runBlocking {
        val model = LedgerModel(app)
        fun await(what: String, ready: (Overview) -> Boolean) {
            repeat(500) {
                shadowOf(Looper.getMainLooper()).idle()
                if (model.overview.value?.let(ready) == true) return
                Thread.sleep(10)
            }
            fail("Màn Hôm nay không cập nhật sau khi $what: ${model.overview.value}")
        }
        val today = LocalDate.now().toString()
        val earlier = LocalDate.now().withDayOfMonth(1).minusDays(1).toString()
        fun entry(id: String, amount: Long, currency: String, date: String = today) =
            Entry(id = id, date = date, time = "10:00", amount = amount, currency = currency, merchant = "Chợ", cardId = CASH)

        model.edit { save(entry("old", 100, "EUR", earlier)) }
        model.edit { save(entry("eur", 1_000, "EUR")) }
        await("ghi một khoản") { it.spentToday == 1_000L }
        model.edit { saveGoal(Goal("EUR", amount = 50_000)) }
        await("đặt hạn mức") { it.budget?.limit == 50_000L }
        model.edit { save(entry("usd", 1_000, "USD")) }
        await("ghi loại tiền khác") { it.budget?.unpriced == listOf("USD") && it.budget?.spent == 1_000L }
        model.edit { saveRate(Rate("USD", "1", "EUR", "0.5", today)) }
        await("nhập tỷ giá") { it.budget?.spent == 1_500L && it.budget?.unpriced?.isEmpty() == true }
        model.edit { reportIn("USD") }
        await("đổi đồng tiền báo cáo") { it.currency == "USD" }
        model.edit { closeDay(LocalDate.now()) }
        await("chốt sổ") { it.streak.closedToday }
        assertEquals(3, model.snapshot.value.entries.size)
    }
}
