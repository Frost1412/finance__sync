package vn.qltc.sokysu.ui

import android.Manifest
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Guide
import vn.qltc.sokysu.data.GuideStep
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.NextMove
import vn.qltc.sokysu.data.Wish
import vn.qltc.sokysu.ui.ef.Ef
import vn.qltc.sokysu.ui.ef.EfScreen

/** The guide a new ledger opens with: what each screen looks like, and what an answer really changes. */
class FirstRunTest : AppShots() {
    private val coffee = Entry(date = "2026-12-25", time = "08:15", amount = 520, currency = "EUR", merchant = "Café am Markt", category = "Ăn uống")
    private val answered = Guide(currency = "EUR", limit = "800", method = "money", reminder = "21:00", wishes = setOf(Wish.LIMIT))
    private fun logged(vararg entries: Entry) = Snapshot(loaded = true, index = LedgerIndex(entries.toList(), emptyList(), emptyList(), today))

    private fun page(name: String, guide: Guide, state: Snapshot = logged(), dark: Boolean = true, lang: AppLang = AppLang.VI) {
        val model = LedgerModel(app)
        show(dark, lang) { Onboarding(model, state, guide, today, lang, connected = false, hidden = false, {}, {}, {}, {}) }
        shot("7-$name")
        nodes().filter { SemanticsActions.OnClick in it.config }.forEach {
            assertTrue("$name: nút không tên", it.words().isNotBlank())
            assertTrue("$name: “${it.words()}” cao ${it.size.height}", it.size.height >= 48 * 2 - 1)
        }
    }

    private fun everyPage(tag: String, dark: Boolean = true, lang: AppLang = AppLang.VI) {
        GuideStep.entries.drop(1).forEach { step ->
            page("$tag-${step.ordinal}-${step.name.lowercase()}", answered.copy(step = step), if (step == GuideStep.DONE) logged(coffee) else logged(), dark, lang)
        }
    }

    @Test fun dark() = everyPage("toi")
    @Test fun light() = everyPage("sang", dark = false)

    @Test fun smallPhone() {
        // What is left of 740 dp under a status bar and above a gesture bar.
        RuntimeEnvironment.setQualifiers("w360dp-h692dp-xhdpi")
        everyPage("360", dark = false)
    }

    @Test fun largeEnglishText() {
        RuntimeEnvironment.setQualifiers("w360dp-h740dp-xhdpi")
        RuntimeEnvironment.setFontScale(1.3f)
        everyPage("130-en", lang = AppLang.EN)
        everyPage("130-vi")
    }

    @Test fun awkwardAnswers() {
        page("cho-chua-ghi", answered.copy(step = GuideStep.DONE, limit = "", reminder = "", wishes = setOf(Wish.SPLIT)))
        page("cho-da-dung", Guide(GuideStep.DONE, wishes = Wish.entries.toSet(), currency = "EUR", asked = true, known = true), logged(coffee), dark = false)
        page("tien-dong", answered.copy(step = GuideStep.LIMIT, currency = "VND", limit = "30000000"))
        page("tien-le", answered.copy(step = GuideStep.LIMIT, limit = "12345678,5"), dark = false)
        page("tien-trong", answered.copy(step = GuideStep.LIMIT, limit = ""))
        page("tien-cu", answered.copy(step = GuideStep.LIMIT, limit = ""), logged(coffee.copy(date = "2026-11-02")).copy(goals = listOf(Goal("EUR", amount = 125_000))))
        for (code in listOf("SGD", "KRW", "CHF")) page("loai-tien-$code", answered.copy(step = GuideStep.CURRENCY, currency = code), dark = code == "SGD")
        for (way in listOf("transfer", "ewallet", "bank_card")) page("tra-$way", answered.copy(step = GuideStep.METHOD, method = way), dark = way != "ewallet")
        Reminder.set(app, LocalTime.of(19, 30))
        page("gio-cu", Guide(GuideStep.REMINDER, currency = "EUR", asked = true))
    }

    @Test fun hintsAndTheSettingsLine() {
        val store = LedgerModel(app).guide.apply { finish(Guide()) }
        for (dark in listOf(true, false)) {
            show(dark) {
                EfScreen(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                        QuickHint(store, guided = true, typed = false)
                        QuickHint(store, guided = true, typed = true)
                        OneTimeHint(GuideStore(app), if (dark) Hint.QUICK else Hint.CLOSE_DAY, "Chốt sổ là xác nhận đã ghi đủ. Ngày không chi cũng tính.")
                        GuidePanel {}
                        androidx.compose.material3.Text("", color = Ef.colors.text)
                    }
                }
            }
            shot("7-goi-y-" + if (dark) "toi" else "sang")
            assertTrue(sees("Chốt sổ là xác nhận"))
            press("Tắt gợi ý")
            assertFalse(sees("Chốt sổ là xác nhận"))
        }
        assertFalse(store.due(Hint.QUICK))
    }

    /** The whole way through on a real, empty ledger. */
    @Test fun answersReachTheLedgerOnlyAtTheEnd() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val model = LedgerModel(app)
        model.setLanguage(AppLang.VI)
        show { LedgerApp(model) }
        await { model.snapshot.value.loaded && model.overview.value != null }
        assertTrue(sees("Sổ Ký Sự"))
        assertFalse("Bìa không có nút quay lại", nodes().any { it.words() == "Quay lại" })
        press("English")
        assertTrue(sees("Get started") && sees("Sổ Ký Sự"))
        press("Tiếng Việt")
        press("Bắt đầu")
        assertTrue("Ngôn ngữ và lời chào là một màn", sees("Bước 1 trên 7") && sees("Bạn muốn sổ giúp gì?"))
        press("Quay lại")
        press("Bắt đầu")
        press("Giữ hạn mức tháng")
        press("Tiếp tục")
        press("VND")
        assertTrue(nodes().single { it.words().startsWith("VND,") }.config.getOrNull(SemanticsProperties.Selected) == true)
        press("Tiếp tục")
        listOf("5", "000", "000").forEach(::press)
        assertTrue(sees("5.000.000 ₫"))
        assertTrue("Chưa xong thì chưa ghi gì", model.snapshot.value.goals.isEmpty())
        press("Đặt hạn mức")
        press("Ví điện tử")
        press("Tiếp tục")
        assertTrue(sees("Bước 5 trên 7"))
        press("22:00")
        press("Nhắc lúc 22:00")
        assertNull(Reminder.time(app))
        assertTrue(sees("Thử ghi một khoản"))
        runBlocking { model.edit { save(coffee.copy(date = LocalDate.now().toString(), currency = "VND", amount = 45_000)) } }
        await { sees("KHOẢN ĐẦU TIÊN ĐÃ VÀO SỔ") }
        assertTrue(sees("Ăn uống") && sees("22:00") && sees("Đặt hạn mức riêng cho danh mục"))
        press("Vào sổ")
        await { model.snapshot.value.goals.isNotEmpty() && !sees("KHOẢN ĐẦU TIÊN") }
        assertEquals(listOf(Goal("VND", amount = 5_000_000)), model.snapshot.value.goals)
        assertEquals(LocalTime.of(22, 0), Reminder.time(app))
        assertEquals("VND" to "ewallet", model.guide.currency to model.guide.method)
        assertNull(GuideStore(app).visible(model.snapshot.value))
    }

    @Test fun skippingKeepsWhatWasConfirmedAndTheLastMoveLeadsOn() {
        val model = LedgerModel(app)
        var left: NextMove? = null
        var ended = 0
        fun open(guide: Guide, state: Snapshot = logged()) {
            show { Onboarding(model, state, guide, today, AppLang.VI, connected = false, hidden = false, {}, {}, {}) { left = it; ended++ } }
        }
        open(answered.copy(step = GuideStep.METHOD))
        press("Bỏ qua")
        await { ended == 1 && runBlocking { model.snapshot.value.goals.size == 1 } }
        assertNull("Chưa qua màn giờ nhắc", Reminder.time(app))
        assertNull(left)
        open(Guide(GuideStep.DONE, wishes = setOf(Wish.CARDS), currency = "EUR", method = "money"), logged(coffee))
        press("Thêm từng thẻ vào sổ")
        await { ended == 2 }
        assertEquals(NextMove.CARD, left)
        // Opened again from Settings: the cover closes instead of leaving the app.
        open(Guide(asked = true, known = true, currency = "EUR"), logged(coffee))
        press("Đóng")
        await { ended == 3 }
        assertTrue(model.guide.due(Hint.QUICK))
    }

    @Test fun coverCountsAsNoStepWhereverSomeoneStopped() {
        assertEquals(GuideStep.WISHES, Guide().begin().step)
        assertEquals("Dừng ở lời chào của bản cũ", GuideStep.WISHES, Guide(GuideStep.WELCOME, wishes = setOf(Wish.CARDS)).begin().step)
        assertTrue(Guide(GuideStep.WISHES).back(logged = false)!!.onCover)
        for (known in listOf(false, true)) for (bits in 0 until 16) {
            val wishes = Wish.entries.filterTo(HashSet()) { bits shr it.ordinal and 1 == 1 }
            val route = generateSequence(Guide(known = known).begin()) { it.copy(wishes = wishes).next().takeIf { next -> next.step != it.step } }.toList()
            val places = route.map { it.place() }
            assertEquals(1, places.first().first)
            assertTrue("$known $wishes", places.last().let { it.first == it.second })
            assertTrue("$known $wishes $places", places.map { (at, all) -> at / all.toFloat() }.zipWithNext().all { (a, b) -> a < b })
        }
        assertEquals(1 to 7, Guide(GuideStep.WISHES).place())
        assertEquals(1 to 4, Guide(GuideStep.WISHES, known = true).place())
    }
}
