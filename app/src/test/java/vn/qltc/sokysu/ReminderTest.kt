package vn.qltc.sokysu

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import vn.qltc.sokysu.data.CardType
import vn.qltc.sokysu.data.DayCheck
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.Repository
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.ui.AppLang
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ReminderTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @After
    fun forget() = LedgerDatabase::class.java.getDeclaredField("shared").apply { isAccessible = true }.set(null, null)

    @Test
    fun nextReminderMovesToTomorrowOnceTheTimeHasPassed() {
        val zone = ZoneId.of("Europe/Berlin")
        val evening = LocalTime.of(21, 0)
        fun next(day: Int, hour: Int, minute: Int) =
            Reminder.nextAt(evening, ZonedDateTime.of(2026, 3, day, hour, minute, 0, 0, zone)).toLocalDateTime().toString()
        assertEquals("2026-03-28T21:00", next(28, 20, 59))
        assertEquals("2026-03-29T21:00", next(28, 21, 0))
        assertEquals("Đổi giờ mùa hè vẫn giữ 21:00", "2026-03-29T21:00", next(28, 21, 5))
    }

    @Test
    fun cardDatesAreMentionedEvenOnAClosedDayWithoutAmounts() = runBlocking {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java))
        val today = LocalDate.of(2026, 12, 24)
        val repository = Repository(LedgerDatabase.open(app))
        app.getSharedPreferences(AppLang.PREFS, 0).edit().putString(AppLang.KEY, AppLang.VI.code).commit()
        repository.saveCard(WalletCard(id = "v", name = "Visa", currency = "EUR", type = CardType.POSTPAID.name))
        repository.saveCardDue("v", 20, 27)
        repository.dao.upsert(DayCheck(today.toString()))
        Reminder.notifyIfOpen(app, today)
        shown.allNotifications.single().extras.let {
            assertEquals("Sắp đến hạn trả thẻ", it.getString(Notification.EXTRA_TITLE))
            assertEquals("Trả thẻ Visa trong 3 ngày.", it.getString(Notification.EXTRA_TEXT))
        }
        Reminder.clear(app)
        repository.markCardPaid("v", today)
        Reminder.notifyIfOpen(app, today)
        assertTrue("Đã trả thì không nhắc nữa", shown.allNotifications.isEmpty())
    }

    @Test
    fun remindsOnlyWhileTheDayIsOpenAndShowsNoAmounts() = runBlocking {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java))
        val today = LocalDate.of(2026, 12, 24)
        val dao = LedgerDatabase.open(app).ledger()
        app.getSharedPreferences(AppLang.PREFS, 0).edit().putString(AppLang.KEY, AppLang.VI.code).commit()
        dao.upsert(DayCheck("2026-12-23"))
        Reminder.notifyIfOpen(app, today)
        val text = shown.allNotifications.single().extras.getString(Notification.EXTRA_TEXT)
        assertEquals("Một phút để giữ chuỗi 1 ngày.", text)
        app.getSharedPreferences(AppLang.PREFS, 0).edit().putString(AppLang.KEY, AppLang.EN.code).commit()
        Reminder.notifyIfOpen(app, today)
        assertEquals("One minute to keep your 1-day streak.", shown.allNotifications.single().extras.getString(Notification.EXTRA_TEXT))
        Reminder.clear(app)
        dao.upsert(DayCheck("2026-12-24"))
        Reminder.notifyIfOpen(app, today)
        assertTrue(shown.allNotifications.isEmpty())

        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        Reminder.set(app, LocalTime.of(21, 0))
        Reminder.set(app, LocalTime.of(20, 0))
        assertEquals(1, alarms.scheduledAlarms.size)
        Reminder.set(app, null)
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }
}
