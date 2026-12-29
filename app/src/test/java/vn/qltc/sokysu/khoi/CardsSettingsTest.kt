package vn.qltc.sokysu.khoi

import android.Manifest
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.SyncLog
import vn.qltc.sokysu.data.Topup
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.khoi.ef.EfNavBar
import vn.qltc.sokysu.khoi.ef.EfScreen
import vn.qltc.sokysu.khoi.ef.sampleAdd
import vn.qltc.sokysu.khoi.ef.sampleTabs
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.widget.LedgerWidget

/** Cards, top-ups, rates, the Sheets connection and every tab of the settings: how they look, and that they change the ledger. */
class CardsSettingsTest : AppShots() {
    private val revolut = WalletCard(id = "r", name = "Revolut", currency = "EUR", initial = 79_000, color = "#75C9B0", aliases = "Visa •• 4021", sync = SYNCED)
    private val visa = WalletCard(id = "v", name = "Visa Credit", currency = "EUR", type = "POSTPAID", color = "#AAA2D9", sync = SYNCED)
    private val linked = Connection("https://script.google.com/macros/s/AKfycb/exec", "matkhaumau2026")

    private fun spent(id: String, day: String, merchant: String, amount: Long, category: String, card: String, currency: String = "EUR", kind: Kind = Kind.EXPENSE, note: String = "") =
        Entry(id = id, date = "2026-$day", time = "12:00", merchant = merchant, amount = amount, currency = currency, category = category, cardId = card, kind = kind.name, note = note, sync = SYNCED)

    private val rows = listOf(
        spent("1", "12-25", "Trattoria Aurora", 4650, "Ăn uống", "r").copy(split = true, myShare = 1550), spent("2", "12-23", "Edeka", 6250, "Siêu thị", "r"),
        spent("3", "12-18", "Lidl", 5420, "Siêu thị", "r"), spent("4", "12-17", "dm-drogerie", 2490, "Sức khỏe", "r"), spent("5", "12-14", "BVG", 2390, "Di chuyển", "r"),
        spent("6", "12-12", "Edeka", 3106, "Siêu thị", "r"), spent("7", "12-11", "Trattoria Aurora", 2730, "Ăn uống", "r"), spent("8", "12-05", "IKEA", 18_135, "Mua sắm", "r"),
        spent("9", "11-20", "Möbelhaus", 37_279, "Mua sắm", "r"), spent("t1", "12-12", "Nạp tiền", 20_000, "Khác", "r", kind = Kind.TOPUP),
        spent("t2", "11-14", "Nạp tiền", 15_000, "Khác", "r", kind = Kind.TOPUP, note = "Từ lương"), spent("v1", "12-20", "IKEA", 26_473, "Mua sắm", "v"),
        spent("p", "12-10", "Phở Hà Nội", 65_000, "Ăn uống", CASH, "VND"), spent("u", "12-08", "Amazon", 1_999, "Mua sắm", CASH, "USD"), spent("g", "12-03", "Pret", 480, "Ăn uống", CASH, "GBP"),
        spent("x", "12-25", "Rossmann", 1185, "Mua sắm", "").copy(cardRaw = "Mastercard 9"),
    )
    private val rates = listOf(Rate("VND", "27500", "EUR", "1", "2026-12-02"), Rate("USD", "1.08", "EUR", "1", "2026-11-18"))
    private fun at(day: Long, hour: Int, minute: Int) = LocalDate.now().minusDays(day).atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val logs = listOf(
        SyncLog(9, at(0, 18, 43), "PULL", SYNCED, preview = "3 giao dịch"), SyncLog(8, at(0, 18, 43), "PUSH", FAILED, "Google Sheets phản hồi quá chậm", "card"),
        SyncLog(7, at(0, 13, 11), "PUSH", SYNCED, preview = "1 bản ghi"), SyncLog(6, at(1, 9, 0), "PUSH", SYNCED, preview = "5 bản ghi"),
        SyncLog(5, at(1, 9, 0), "PULL", FAILED, "Không đọc được 2 dòng trên Sheets: 14, 15", "2 giao dịch"),
    )

    private fun ledger(cards: List<WalletCard> = listOf(revolut, visa), entries: List<Entry> = rows, pending: Int = 2) = Snapshot(
        index = LedgerIndex(entries.mapIndexed { i, entry -> if (i < pending) entry.copy(sync = "PENDING") else entry }, cards,
            listOf(Topup("a", "r", "2026-12-01", -310, "EUR", "Khớp số dư thực tế", adjustment = true)), today),
        logs = logs, exchange = Exchange(rates, "EUR"), loaded = true,
    )

    @Composable private fun Stage(tab: Int = 3, content: @Composable () -> Unit) =
        EfScreen(bottomBar = { EfNavBar(sampleTabs, tab, {}, sampleAdd, {}) }) { Box(Modifier.fillMaxSize().statusBarsPadding()) { content() } }

    private val cardActions = CardActions({}, {}, {}, { _, _ -> }, {}, {}, {})
    private val settingsActions = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})

    /** The nth thing that says exactly [text]; the sheets lie over the screen, so theirs come last. */
    private fun tap(text: String) {
        soon({ missing(text) }) { nodes().lastOrNull { SemanticsActions.OnClick in it.config && it.words() == text } }.config[SemanticsActions.OnClick].action!!()
        settle()
    }

    /** Lazy lists here are only measured when the screen is drawn, so a page has to be drawn before anything in it can be pressed. */
    private fun open(text: String) { press(text); shot("app-luc-nay") }

    private fun album(tag: String, dark: Boolean, lang: AppLang = AppLang.VI) {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(AppWidgetManager.getInstance(app)).setRequestPinAppWidgetSupported(true)
        Reminder.set(app, LocalTime.of(21, 0))
        val state = ledger()
        val view = overview(state, lang)
        val model = LedgerModel(app)
        fun page(name: String, content: @Composable () -> Unit) { show(dark, lang, content); shot("$tag-$name") }
        page("27-the") { Stage { CardsScreen(state, today, cardActions) } }
        page("28-chi-tiet") { Stage { CardScreen(state, revolut, today, cardActions) {} } }
        press(if (lang == AppLang.VI) "Tháng này" else "This month"); shot("$tag-28b-thang")
        press(if (lang == AppLang.VI) "Nạp, khớp" else "Top-ups"); shot("$tag-28c-nap")
        page("29-them-the") { CardForm(model, revolut.copy(name = "Thẻ phụ", initial = 15_000), close = {}) }
        page("30-nap") { Stage { CardScreen(state, revolut, today, cardActions) {} }; FundForm(model, state, revolut, false) {} }
        tap("2"); tap("0"); tap("0"); shot("$tag-30-nap")
        page("30b-khop") { Stage { CardScreen(state, revolut, today, cardActions) {} }; FundForm(model, state, revolut, true) {} }
        page("31-chung") { Stage(0) { SettingsScreen(state, view, SyncState(true), linked, lang, settingsActions) {} } }
        press(if (lang == AppLang.VI) "Giờ nhắc" else "Reminder time"); shot("$tag-31b-gio")
        show(dark, lang) { Stage(0) { SettingsScreen(state, view, SyncState(true), linked, lang, settingsActions) {} } }
        press(if (lang == AppLang.VI) "Giải thích" else "What these"); shot("$tag-31c-giai-thich")
        show(dark, lang) { Stage(0) { SettingsScreen(state, view, SyncState(true), linked, lang, settingsActions) {} } }
        tap(if (lang == AppLang.VI) "Tiền tệ" else "Currency"); shot("$tag-32-tien")
        tap(if (lang == AppLang.VI) "Đồng bộ" else "Sync"); shot("$tag-35-dong-bo")
        tap(if (lang == AppLang.VI) "Sổ" else "Ledger"); shot("$tag-35b-so")
        press("HarmonyOS"); await { sees("License Agreement") }; shot("$tag-35c-giay-phep")
        page("33-ty-gia") { RateForm(model, view, "VND", rows.first { it.id == "p" }, today) {} }
        page("34-ket-noi") { ConnectionForm(model, linked) {} }
    }

    @Test fun darkAt390() = album("toi", true)
    @Test fun lightAt390() = album("sang", false)
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun smallPhone() = album("360", true)
    @Test fun largeText() { RuntimeEnvironment.setFontScale(1.3f); try { album("chu130", false) } finally { RuntimeEnvironment.setFontScale(1f) } }
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun smallPhoneLargeEnglish() { RuntimeEnvironment.setFontScale(1.3f); try { album("360-130-en", true, AppLang.EN) } finally { RuntimeEnvironment.setFontScale(1f) } }

    /** What the approved pictures do not show: nothing yet, too much, other currencies, no connection, no permission. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun awkwardLedgers() {
        val model = LedgerModel(app)
        fun page(name: String, dark: Boolean = true, content: @Composable () -> Unit) { show(dark, content = content); shot("kho-$name") }
        page("chua-co-the") { Stage { CardsScreen(ledger(emptyList(), emptyList()), today, cardActions) } }
        val dong = WalletCard(id = "d", name = "Thẻ lương ngân hàng thương mại chi nhánh Hà Nội", currency = "VND", initial = 125_000_000, color = "#E69A79")
        val over = WalletCard(id = "o", name = "Quỹ chung", currency = "GBP", initial = 10_000, color = "#79B9A6")
        val many = ledger(listOf(dong, over, visa, revolut), listOf(
            spent("a", "12-24", "Siêu thị điện máy và nội thất gia đình Thủ Đức", 12_500_000, "Mua sắm", "d", "VND"), spent("b", "12-23", "Phở", 65_000, "Ăn uống", "d", "VND", Kind.VOID),
            spent("c", "12-22", "Hoàn tiền vé", 1_250_000, "Giải trí", "d", "VND", Kind.REFUND), spent("d", "12-21", "Pret", 14_080, "Ăn uống", "o", "GBP"),
            spent("e", "12-20", "Cũ", 1_000, "Khác", "r").copy(date = "2025-12-30"),
        ), 5)
        page("nhieu-the", false) { Stage { CardsScreen(many, today, cardActions) } }
        page("the-dong") { Stage { CardScreen(many, dong, today, cardActions) {} } }
        page("the-am", false) { Stage { CardScreen(many, over, today, cardActions) {} } }
        page("the-trong") { Stage { CardScreen(ledger(listOf(visa), emptyList()), visa, today, cardActions) {} } }
        page("sua-mau-la") { CardForm(model, over, close = {}) }
        page("sua-the-dong", false) { CardForm(model, dong, close = {}) }
        page("khop-dong") { FundForm(model, many, dong, true) {} }
        page("the-moi-tra-sau", false) { CardForm(model, visa, close = {}) }

        val bridged = many.copy(exchange = Exchange(rates + Rate("THB", "1", "USD", "0.03", "2025-10-02"), "EUR"), index = LedgerIndex(rows + spent("h", "12-01", "Bangkok", 5_000, "Khác", CASH, "THB"), listOf(visa), emptyList(), today))
        val view = overview(bridged)
        page("bac-cau") { RateForm(model, view, "THB", null, today) {} }
        assertTrue(sees("tính qua USD"))
        assertFalse("Tỷ giá bắc cầu không phải của loại này nên không có gì để bỏ", sees("Bỏ tỷ giá"))
        page("chua-co-ty-gia", false) { RateForm(model, view, "GBP", null, today) {} }

        fun settings(name: String, tab: String, state: Snapshot, sync: SyncState = SyncState(), connection: Connection? = null) {
            show { Stage(0) { SettingsScreen(state, overview(state), sync, connection, AppLang.VI, settingsActions) {} } }
            tap(tab); shot("kho-$name")
        }
        settings("tien-bac-cau", "Tiền tệ", bridged)
        settings("mot-loai-tien", "Tiền tệ", sample)
        settings("chua-ket-noi", "Đồng bộ", many.copy(logs = emptyList(), index = LedgerIndex(rows.map { it.copy(sync = "PENDING") } + List(120) { spent("n$it", "12-01", "A", 100, "Khác", CASH).copy(sync = "PENDING") }, listOf(visa), emptyList(), today)))
        assertTrue(sees("Chưa kết nối")); assertTrue(sees("Chưa có lần đồng bộ nào."))
        settings("dang-dong-bo", "Đồng bộ", many, SyncState(true, running = true), linked)
        assertTrue(sees("Đang đồng bộ…"))
        settings("loi-dong-bo", "Đồng bộ", many, SyncState(true, message = "Đã đồng bộ, bỏ qua 2 dòng lỗi"), linked)
        tap("Thất bại Google Sheets phản hồi quá chậm 18:43"); shot("kho-chi-tiet-loi")
        settings("so-mau", "Đồng bộ", many.copy(demo = true))
        assertTrue(sees("Đang mở sổ mẫu"))
        Reminder.set(app, LocalTime.of(20, 15))
        settings("chan-thong-bao", "Chung", many)
        assertTrue(sees("Android đang chặn thông báo"))
        press("Thêm widget"); shot("kho-them-widget")
        assertTrue("Máy không cho ghim thì chỉ cách làm tay", sees("Nhấn giữ một chỗ trống") || sees("nhấn giữ một chỗ trống"))
    }

    @Test @Config(qualifiers = "+night")
    fun cardsCanBeAddedEditedAndFunded() {
        val model = showApp()
        val state = { model.snapshot.value }
        press("Thẻ")
        shot("app-the")
        open("Thêm thẻ")
        type("Tên thẻ", "Du lịch")
        press("Tím")
        tap("Mã tiền tệ")
        press("Khác…")
        type("Mã tiền tệ", "xx")
        type("Mã tiền tệ", "chf")
        shot("app-ma-tien-khac")
        press("Dùng loại tiền này")
        type("Số dư ban đầu", "150,5")
        type("Bí danh Wallet", "Visa 77")
        press("Lưu thẻ")
        await { state().cards.any { it.name == "Du lịch" } && !sees("Lưu thẻ") }
        val added = state().cards.first { it.name == "Du lịch" }
        assertEquals(listOf("CHF", "15050", "#AAA2D9", "Visa 77", "PREPAID"), listOf(added.currency, "${added.initial}", added.color, added.aliases, added.type))

        shot("app-ba-the")
        open("Du lịch")
        open("Sửa thẻ")
        type("Tên thẻ", " ")
        press("Lưu thẻ")
        await { sees("Nhập tên thẻ hợp lệ") }
        shot("app-loi-ten-the")
        type("Tên thẻ", "Du lịch hè")
        press("Lưu thẻ")
        await { state().cards.any { it.name == "Du lịch hè" } && !sees("Lưu thẻ") }

        open("Nạp tiền")
        "120,5".forEach { tap("$it") }
        type("Ghi chú", "Từ lương")
        press("Ghi nhận tiền nạp")
        await { state().entries.any { it.cardId == added.id } && !sees("Ghi nhận tiền nạp") }
        val topup = state().entries.first { it.cardId == added.id }
        assertEquals(listOf("TOPUP", "12050", "Từ lương"), listOf(topup.kind, "${topup.amount}", topup.note))
        open("Khớp số dư")
        assertTrue(sees("271,00\u00a0CHF"))
        tap("9"); tap("0")
        press("Lưu kết quả đối soát")
        await { state().index.book(state().cards.first { it.id == added.id }).figure == 9_000L && !sees("Lưu kết quả đối soát") }
        open("Nạp, khớp")
        assertTrue(sees("Nạp tiền · Từ lương")); assertTrue(sees("−181,00\u00a0CHF"))
        shot("app-the-moi")
    }

    @Test
    fun settingsTakeEffect() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val model = showApp()
        open("Thẻ")
        open("Cài đặt")
        fun reminderSwitch(label: String) {
            val option = soon({ missing("Nhắc chốt sổ · $label") }) {
                nodes().firstOrNull { SemanticsProperties.SelectableGroup in it.config && it.words() == "Nhắc chốt sổ" }
                    ?.children?.firstOrNull { SemanticsActions.OnClick in it.config && it.words() == label }
            }
            option.config[SemanticsActions.OnClick].action!!()
            settle()
        }
        assertNull(Reminder.time(app))
        reminderSwitch("Bật")
        assertEquals(LocalTime.of(21, 0), Reminder.time(app))
        // Taken away behind the app's back, so only saving the time can bring the alarm back.
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        assertEquals(1, alarms.scheduledAlarms.size)
        Reminder.schedule(app, null)
        assertTrue(alarms.scheduledAlarms.isEmpty())
        open("Giờ nhắc")
        press("Dùng giờ này")
        assertEquals(LocalTime.of(21, 0), Reminder.time(app))
        assertEquals("Lưu giờ thì đặt lại lịch nhắc", 1, alarms.scheduledAlarms.size)
        assertFalse("Hộp giờ phải đóng lại", sees("Dùng giờ này"))
        reminderSwitch("Tắt")
        assertNull(Reminder.time(app))
        tap("Ẩn")
        assertTrue(LedgerWidget.hidden(app))

        tap("Tiền tệ")
        shot("app-tien")
        press("Đổi loại tiền")
        press("GBP")
        await { model.overview.value?.currency == "GBP" }
        shot("app-tien-gbp")
        open("Chưa có tỷ giá")
        "1,08".forEach { tap("$it") }
        assertTrue(sees("Thử với khoản gần nhất"))
        press("Lưu tỷ giá")
        await { !sees("Lưu tỷ giá") && sees("1 EUR = 1,08") && model.overview.value?.exchange?.quote("EUR", "GBP") != null }
        assertEquals("1 EUR = 1,08\u00a0GBP", model.overview.value!!.exchange.quote("EUR", "GBP")!!.text)
        shot("app-luc-nay")
        open("1 EUR = 1,08\u00a0GBP")
        press("Đổi chiều")
        "0,9".forEach { tap("$it") }
        press("Lưu tỷ giá")
        await { !sees("Lưu tỷ giá") && sees("1 GBP = 0,9") && model.overview.value?.exchange?.quote("EUR", "GBP")?.text == "1 GBP = 0,9\u00a0€" }
        shot("app-luc-nay")
        open("1 GBP = 0,9\u00a0€")
        press("Bỏ tỷ giá")
        await { model.overview.value!!.exchange.quote("EUR", "GBP") == null }

        tap("Chung")
        shot("app-luc-nay")
        press("English")
        assertEquals(AppLang.EN, model.language.value)
        shot("app-luc-nay")
        tap("Ledger")
        shot("app-luc-nay")
        press("Exit sample")
        await { !model.snapshot.value.demo && model.snapshot.value.loaded }
        assertFalse(sees("Exit sample"))
    }

    /** Reports a system keyboard of [height] dp to the window [view] belongs to. */
    private fun keyboard(view: View, height: Int) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (height * view.resources.displayMetrics.density).toInt())).setVisible(WindowInsetsCompat.Type.ime(), true).build()
        ViewCompat.dispatchApplyWindowInsets(view, insets)
        settle(300)
    }

    @Test
    fun savingStaysPossibleWhileTheKeyboardIsOpen() {
        val model = LedgerModel(app)
        fun foot(text: String) = nodes().last { SemanticsActions.OnClick in it.config && text in it.words() }.boundsInWindow.bottom
        val activity = show { CardForm(model, revolut, close = {}) }
        keyboard(activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0), 300)
        shot("ban-phim-the")
        assertTrue("Nút lưu nằm dưới bàn phím", foot("Lưu thẻ") <= (844 - 300) * 2)
        show { FundForm(model, ledger(), revolut, false) {} }
        assertTrue(nodes().any { it.words() == "7" })
        keyboard(ShadowDialog.getShownDialogs().last { it.isShowing }.window!!.decorView, 300)
        shot("ban-phim-nap")
        assertFalse("Hai bàn phím chồng nhau", nodes().any { it.words() == "7" })
        assertTrue("Nút lưu nằm dưới bàn phím", foot("Ghi nhận") <= (844 - 300) * 2)
    }

    @Test
    fun connectionIsCheckedBeforeItIsSaved() {
        val model = LedgerModel(app)
        var closed = false
        show { ConnectionForm(model, null) { closed = true } }
        assertTrue(sees("Chưa kết nối")); assertFalse(sees("Ngắt kết nối"))
        type("URL Apps Script", linked.url)
        type("API token", "ngan")
        press("Lưu kết nối")
        await { sees("Nhập API token có ít nhất 16 ký tự") }
        shot("ket-noi-loi")
        assertFalse(closed)
        assertFalse("Token không đọc được trên màn hình", nodes(false).any { "ngan" == it.config.getOrNull(SemanticsProperties.EditableText)?.text })
        press("Đóng")
        assertTrue(closed)
    }
}
