package vn.qltc.sokysu.khoi

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfNavBar
import vn.qltc.sokysu.khoi.ef.EfScreen
import vn.qltc.sokysu.khoi.ef.EfTab
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.LocalStrings

/** The first screen in every state it can be in, and where each thing on it leads. */
class TodayTest : AppShots() {
    private val connected = SyncState(connected = true, message = "Đã đồng bộ")
    private val log = mutableListOf<String>()

    private fun day(back: Long) = today.minusDays(back).toString()
    private fun entry(back: Long, merchant: String, amount: Long, category: String, currency: String = "VND", kind: Kind = Kind.EXPENSE, sync: String = SYNCED) =
        Entry(id = "$merchant-$back", date = day(back), time = "12:00", amount = amount, currency = currency, merchant = merchant, category = category, cardId = "cash", kind = kind.name, sync = sync)

    private fun ledger(entries: List<Entry> = emptyList(), goals: List<Goal> = emptyList(), closed: List<Int> = emptyList(), exchange: Exchange = Exchange()) =
        Snapshot(index = LedgerIndex(entries, emptyList(), emptyList(), today), goals = goals, checks = closed.map { day(it.toLong()) }, exchange = exchange, loaded = true)

    private val vietnamese = ledger(
        listOf(
            entry(0, "Phở Hà Nội", 65_000, "Ăn uống"), entry(0, "Grab", 42_000, "Di chuyển"), entry(1, "Tiền điện tháng 12", 1_284_000, "Hóa đơn"),
            entry(2, "WinMart", 318_500, "Siêu thị"), entry(3, "Phở Hà Nội", 60_000, "Ăn uống"), entry(5, "Tiền nhà", 5_000_000, "Nhà ở"),
            entry(9, "Grab", 55_000, "Di chuyển"), entry(30, "WinMart", 402_000, "Siêu thị"),
        ),
        listOf(Goal("VND", amount = 15_000_000)), (0..6) + (10..21),
    )
    private val euro = Goal("EUR", amount = 80_000)
    /** Long names, money of three kinds, money in, a streak to repair. */
    private val rough = ledger(
        listOf(
            entry(0, "Nhà hàng Hải sản Biển Đông Nguyễn Tri Phương", 12_850, "Ăn uống", "EUR"), entry(0, "Studio Nord", 145_000, "Lương", "EUR", Kind.INCOME),
            entry(0, "IKEA", 3_995, "Mua sắm", "EUR", Kind.REFUND), entry(1, "Phở Hà Nội", 1_250_000, "Ăn uống"), entry(2, "Pret", 1_240, "Ăn uống", "GBP"),
            entry(3, "IKEA", 90_000, "Mua sắm", "EUR"), entry(40, "IKEA", 30_000, "Mua sắm", "EUR"),
        ),
        listOf(euro), (2..4).toList(), Exchange(report = "EUR"),
    )

    private fun visit(state: Snapshot, dark: Boolean = true, lang: AppLang = AppLang.VI, sync: SyncState = connected) = show(dark, lang) {
        val s = LocalStrings.current
        val tabs = listOf(EfTab(s.tabDashboard, EfIcons.Home), EfTab(s.tabJournal, EfIcons.Bill), EfTab(s.pick("Phân tích", "Analysis"), EfIcons.Chart), EfTab(s.tabCards, EfIcons.CreditCard))
        EfScreen(bottomBar = { EfNavBar(tabs, 0, {}, EfTab(s.pick("Ghi", "Log"), EfIcons.Plus), {}, insets = WindowInsets(0)) }) {
            TodayScreen(state, overview(state, lang), today, TodayActions(
                goals = { log += "goals" }, closeDay = { log += "close $it" }, add = { log += "add" }, repeat = { log += "repeat ${it.merchant}" },
                insight = { log += "insight ${it.category ?: it.merchant ?: it.entryId}" }, analysis = {}, journal = {}, entry = { log += "entry $it" },
                demo = { log += "demo" }, guide = { log += "guide" }, sync = sync, settings = { log += "settings" }, syncNow = { log += "sync" },
            ))
        }
    }

    private fun pictures(suffix: String) = listOf(true to "toi", false to "sang").forEach { (dark, surface) ->
        fun save(name: String, state: Snapshot, lang: AppLang = AppLang.VI, sync: SyncState = connected, then: () -> Unit = {}) {
            visit(state, dark, lang, sync)
            then()
            shot("$name$suffix-$surface")
        }
        save("hom-nay", sample)
        save("hom-nay-viet", vietnamese)
        save("hom-nay-quen", sample) { press("Khoản quen") }
        save("hom-nay-chu-y", sample, sync = SyncState()) { press("Đáng chú ý") }
        save("hom-nay-anh", sample, AppLang.EN) { press("Worth a look") }
        save("hom-nay-vuot", rough, sync = connected.copy(running = true))
        save("hom-nay-quy-doi", rough.copy(exchange = Exchange(listOf(Rate("VND", "30000", "EUR", "1", "2026-12-01"), Rate("GBP", "1", "EUR", "1.15", "2026-12-01")), "EUR")))
        save("hom-nay-thang-dau", ledger(vietnamese.entries.take(2), listOf(Goal("VND", amount = 15_250_000))))
        save("hom-nay-chua-dat", ledger(rough.entries, closed = listOf(1)))
        save("hom-nay-trong", ledger(), sync = SyncState())
        save("hom-nay-trong-viet", ledger(goals = listOf(Goal("VND", amount = 8_000_000))), AppLang.EN, SyncState())
        save("hom-nay-dang-tai", ledger(), sync = connected.copy(running = true))
        save("hom-nay-loi", ledger(), sync = connected.copy(message = "Không có kết nối tới Google Sheets"))
    }

    @Test fun everyStateOnBothSurfaces() = pictures("")

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun narrowPhone() = pictures("-360")

    @Test fun largerText() {
        RuntimeEnvironment.setFontScale(1.3f)
        pictures("-130")
    }

    private fun leads(button: String, to: String) {
        log.clear()
        press(button.replace(" €", "\u00a0€"))
        assertEquals(button, listOf(to), log)
    }

    @Test fun everythingLeadsSomewhere() {
        visit(sample)
        leads("QUÁ NHỊP HÔM NAY: 42,15 €", "goals")
        leads("Đồng bộ", "sync")
        leads("Cài đặt", "settings")
        leads("Chốt sổ hôm nay", "close $today")
        // The user's own share of a split bill, as in the figure above.
        leads("Trattoria Aurora 15,50 €", "entry demo-0")
        press("Khoản quen")
        val regular = overview().frequent.first()
        leads(regular.merchant, "repeat ${regular.merchant}")
        press("Đáng chú ý")
        val (linked, plain) = overview().insights.take(2).partition { (it.category ?: it.entryId ?: it.merchant) != null }
        linked.forEach { leads(it.title, "insight ${it.category ?: it.merchant ?: it.entryId}") }
        assertTrue(plain.isNotEmpty())
        plain.forEach { note ->
            assertTrue(sees(note.title) && sees(note.detail))
            assertFalse(nodes().any { note.title in it.words() && SemanticsActions.OnClick in it.config })
        }
    }

    @Test fun aClosedDayCanBeReviewedAndAMissedOneRepaired() {
        visit(vietnamese)
        leads("Xem lại hôm nay", "close $today")
        assertFalse(sees("Chốt sổ hôm nay") || sees("Chốt bù"))
        visit(rough)
        leads("Chốt bù hôm qua", "close ${today.minusDays(1)}")
    }

    @Test fun moneyOutsideTheLimitIsNamed() {
        visit(rough)
        assertTrue(sees("Chưa tính 12,40\u00a0GBP + 1.250.000\u00a0₫: thiếu tỷ giá GBP, VND"))
        assertTrue(sees("+1.450,00\u00a0€") && sees("+39,95\u00a0€"))
        visit(ledger(rough.entries, exchange = Exchange(report = "EUR")))
        assertTrue(sees("HÔM NAY ĐÃ CHI") && sees("phần mình chi"))
        assertTrue(sees("Loại tiền khác: tháng này 12,40\u00a0GBP + 1.250.000\u00a0₫"))
        leads("Đặt hạn mức tháng", "goals")
        visit(ledger(vietnamese.entries.take(2), listOf(Goal("VND", amount = 15_250_000))))
        assertTrue(sees("Tháng đầu chỉ tính từ 25.12. Từ tháng sau: 15.250.000\u00a0₫."))
    }

    @Test fun syncButtonSaysWhatIsWaiting() {
        fun label() = nodes().first { "ồng bộ" in it.words() }.words()
        visit(sample)
        assertEquals("Đồng bộ", label())
        visit(sample, sync = SyncState())
        assertEquals("Đồng bộ, chưa kết nối", label())
        visit(sample, sync = connected.copy(running = true))
        assertEquals("Đang đồng bộ", label())
        val waiting = ledger(listOf(entry(0, "Grab", 42_000, "Di chuyển", sync = "PENDING")))
        visit(waiting)
        assertEquals("Đồng bộ, 1 thay đổi chờ gửi", label())
        visit(waiting.copy(demo = true), sync = SyncState())
        assertFalse(sees("ồng bộ"))
    }

    @Test fun anEmptyLedgerOffersOneStep() {
        visit(ledger())
        leads("Ghi khoản đầu tiên", "add")
        leads("Xem sổ mẫu", "demo")
        leads("Xem hướng dẫn", "guide")
        leads("HÔM NAY ĐÃ CHI", "goals")
        // Nobody restoring a ledger is told to start over.
        visit(ledger(), sync = connected.copy(running = true))
        assertTrue(sees("Đang tải sổ của bạn về"))
        assertFalse(sees("Ghi khoản đầu tiên") || sees("Xem sổ mẫu"))
        visit(ledger(), sync = connected.copy(message = "Không có kết nối tới Google Sheets"))
        assertTrue(sees("Không có kết nối tới Google Sheets") && sees("Ghi khoản đầu tiên"))
        assertFalse("Tên dịch vụ không lặp hai lần trong một câu", sees("Google Sheets: "))
    }

    @Test fun oneEntryNeedsNoTabs() {
        visit(ledger(listOf(entry(0, "Grab", 42_000, "Di chuyển"))))
        assertTrue(sees("Ghi chép gần đây") && sees("Bắt đầu chuỗi chốt sổ"))
        assertFalse(nodes().any { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab && "Gần đây" in it.words() })
    }

    /** What changes in the ledger shows here at once, and the buttons open the real thing. */
    @Test fun followsTheLedger() {
        val model = showApp()
        val now = model.today.value
        assertTrue(sees("Chốt sổ hôm nay"))
        runBlocking { model.edit { closeDay(now, now) } }
        await { model.overview.value!!.streak.closedToday }
        assertTrue(sees("Xem lại hôm nay") && sees("Chuỗi 7 ngày"))
        // High enough for what the sample ledger spends today, even when a month of 31 days has only begun.
        runBlocking { model.edit { saveGoal(Goal("EUR", amount = 500_000)) } }
        await { model.overview.value!!.budget!!.leftToday > 0 }
        assertTrue(sees("CÒN CHI ĐƯỢC HÔM NAY") && sees("trên 5.000 ·"))
        press("CÒN CHI ĐƯỢC HÔM NAY")
        assertFalse(sees("Khoản quen"))
    }
}
