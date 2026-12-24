package vn.qltc.sokysu.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Guide
import vn.qltc.sokysu.data.GuideStep
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class GuideStoreTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val empty = Snapshot(loaded = true)
    private val entry = Entry(date = "2026-12-22", time = "09:00", amount = 100, currency = "EUR", merchant = "Café")
    private val used = empty.copy(index = LedgerIndex(listOf(entry), emptyList(), emptyList(), LocalDate.of(2026, 12, 22)))

    /** A new instance reads what the previous process left behind. */
    private fun reopened() = GuideStore(app)

    @Test
    fun aKilledAppComesBackToTheSameScreenAndAnswers() {
        val answered = Guide(GuideStep.LIMIT, currency = "VND", limit = "5000")
        reopened().save(answered)
        assertEquals(answered, reopened().visible(empty))
        assertNull("Dữ liệu tới từ nơi khác thì thôi", reopened().visible(used))
        assertNull("Sổ mẫu không có hướng dẫn", reopened().visible(empty.copy(demo = true)))
        assertNull(reopened().visible(Snapshot()))
    }

    @Test
    fun finishedMeansNeverAgainAndKeepsOnlyConfirmedChoices() {
        reopened().finish(Guide(GuideStep.METHOD, currency = "VND", method = "ewallet"))
        val later = reopened()
        assertNull(later.visible(empty))
        assertEquals("VND", later.currency)
        assertNull(later.method)
    }

    @Test
    fun aLinkedLedgerIsNotNew() {
        app.getSharedPreferences("sheets", 0).edit().putString("url", "https://script.google.com/x/exec").commit()
        assertNull(reopened().visible(empty))
    }

    @Test
    fun replayStartsFromCurrentChoicesAndKnowsALedgerInUse() {
        reopened().finish(Guide(GuideStep.DONE, currency = "VND", method = "ewallet"))
        reopened().reopen(used, "EUR")
        val replay = reopened().visible(used)!!
        assertTrue(replay.asked && replay.known)
        assertEquals("EUR", replay.currency)
        reopened().finish(replay.copy(step = GuideStep.DONE))
        assertEquals("Loại tiền không được hỏi thì không đổi", "VND", reopened().currency)
        reopened().reopen(empty, "VND")
        assertEquals("ewallet", reopened().visible(empty)?.method)
        assertFalse(reopened().visible(empty)!!.known)
    }

    @Test
    fun hintsWaitForTheGuideAndShowOnce() {
        assertFalse("Người dùng cũ không bị làm phiền", reopened().due(Hint.QUICK))
        reopened().finish(Guide())
        assertTrue(reopened().due(Hint.QUICK))
        reopened().shown(Hint.QUICK)
        assertFalse(reopened().due(Hint.QUICK))
        assertTrue(reopened().due(Hint.ANALYSIS))
        reopened().finish(Guide(asked = true))
        assertFalse(reopened().due(Hint.QUICK))
    }

    @Test
    fun languageFollowsThePhoneWhenTheAppSpeaksIt() {
        assertEquals(AppLang.VI, suggestedLanguage(listOf("vi")))
        assertEquals("Máy tiếng Đức, ngôn ngữ thứ hai là tiếng Việt", AppLang.VI, suggestedLanguage(listOf("de", "vi", "en")))
        assertEquals(AppLang.EN, suggestedLanguage(listOf("en", "vi")))
        assertEquals(AppLang.EN, suggestedLanguage(listOf("de")))
        assertEquals(AppLang.EN, suggestedLanguage(emptyList()))
    }
}
