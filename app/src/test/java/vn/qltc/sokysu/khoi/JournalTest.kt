package vn.qltc.sokysu.khoi

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Debt
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.Owed
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.owed
import vn.qltc.sokysu.data.savedSplit
import vn.qltc.sokysu.data.splitShares
import vn.qltc.sokysu.data.splitSummary
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfNavBar
import vn.qltc.sokysu.khoi.ef.EfScreen
import vn.qltc.sokysu.khoi.ef.EfTab
import vn.qltc.sokysu.ui.AppLang

/** The journal, a day, one entry and its forms: how they look on both surfaces, and that every command reaches the ledger. */
class JournalTest : AppShots() {
    private val surfaces = listOf(true to "toi", false to "sang")
    private val demo = sample.copy(demo = true)
    private fun entry(id: String, date: String, amount: Long, merchant: String, currency: String = "EUR", category: String = "Ăn uống", kind: Kind = Kind.EXPENSE) =
        Entry(id = id, date = date, time = "20:05", amount = amount, currency = currency, merchant = merchant, category = category, kind = kind.name, cardId = CASH, cardName = "Tiền mặt")

    private val dinner = listOf(
        entry("long", "2026-12-25", 125_000_000, "Nhà hàng Hải sản Biển Đông chi nhánh Quận 7", "VND").copy(
            note = "Tiệc cuối năm của nhóm, An trả trước. Nhớ hỏi lại hóa đơn đỏ.", location = "12 Nguyễn Hữu Thọ, Quận 7, Thành phố Hồ Chí Minh", sync = FAILED,
        ),
        entry("group", "2026-12-25", 4_200_000, "Trà sữa", "VND"),
    ).let { bills -> bills.map { it.copy(split = true, myShare = it.amount / 4, splitNote = splitSummary(bills, List(4) { bills.sumOf(Entry::amount) / 4 })) } }

    /** Everything a real ledger has and the sample does not: two currencies, long names, a voided entry, refunds, a top-up, two years. */
    private val messy = Snapshot(
        index = LedgerIndex(
            dinner + listOf(
                entry("void", "2026-12-25", 4_990, "Đặt nhầm", category = "Mua sắm", kind = Kind.VOID),
                entry("pay", "2026-12-24", 2_500_000, "Công ty TNHH Thương mại Studio Nord", category = "Lương", kind = Kind.INCOME),
                entry("coffee", "2026-12-24", 520, "Café am Markt"),
                entry("back", "2026-12-22", 3_995, "IKEA", category = "Mua sắm", kind = Kind.REFUND),
                entry("top", "2026-12-21", 45_000, "Nạp tiền", category = "Khác", kind = Kind.TOPUP).copy(cardId = "demo-revolut", cardName = "Revolut"),
                entry("nov", "2026-11-30", 12_495, "IKEA", category = "Mua sắm"),
                entry("old", "2025-12-31", 8_800, "Uniqlo", category = "Mua sắm"),
            ), sample.cards, emptyList(), today,
        ),
        loaded = true, exchange = Exchange(listOf(Rate("VND", "27500", "EUR", "1", "2026-12-01")), "EUR"),
    )

    private val quiet = JournalActions({}, {}, {}, {}, {})

    @Composable
    private fun Frame(content: @Composable () -> Unit) = EfScreen(bottomBar = {
        EfNavBar(listOf(EfTab("Hôm nay", EfIcons.Home), EfTab("Nhật ký", EfIcons.Bill), EfTab("Phân tích", EfIcons.Chart), EfTab("Thẻ", EfIcons.CreditCard)), 1, {}, EfTab("Ghi", EfIcons.Plus), {})
    }) { Box(Modifier.fillMaxSize()) { content() } }

    @Composable
    private fun Journal(state: Snapshot, start: JournalFilter = JournalFilter(), lang: AppLang = AppLang.VI, own: Boolean = true) = Frame {
        var filter by remember { mutableStateOf(start) }
        val view = remember { overview(state, lang) }
        JournalScreen(state, view, today, own, filter, JournalActions({ filter = it }, {}, {}, {}, {}))
    }

    @Composable
    private fun Day(state: Snapshot, date: String = today.toString(), act: JournalActions = quiet) = Frame { DayScreen(state, remember { overview(state) }, today, date, true, act) {} }

    @Composable
    private fun Detail(model: LedgerModel, state: Snapshot, id: String) = EntryDetail(model, state, state.entries.first { it.id == id }, {}, {}, {}, {}, {})

    private fun Snapshot.named(name: String) = entries.first { it.merchant == name }

    /** Of several things with the same words the one drawn last lies on top. */
    private fun top(text: String, exact: Boolean = false): SemanticsNode = soon({ missing(text) }) { fresh(); nodes().lastOrNull { node ->
        SemanticsActions.OnClick in node.config && SemanticsProperties.Disabled !in node.config && (if (exact) node.plain() == text else text in node.plain())
    } }

    /** Lists fill in when they are measured, and here nothing asks for that until a picture is taken. */
    @OptIn(ExperimentalComposeUiApi::class)
    private fun fresh() = nodes().mapNotNull { it.root }.distinct().forEach { it.measureAndLayoutForTest() }

    /** Amounts hold a space that never breaks; here they are written with an ordinary one. */
    private fun SemanticsNode.plain() = words().replace('\u00a0', ' ')
    private fun finds(text: String): Boolean { fresh(); return nodes(merged = false).any { text in it.plain() } }
    private fun wait(ready: () -> Boolean) = await { fresh(); ready() }

    private fun tap(text: String, exact: Boolean = false) { fresh(); top(text, exact).config[SemanticsActions.OnClick].action!!(); settle(); fresh() }

    private fun fill(field: String, text: String) {
        fresh()
        soon({ "Không có ô “$field”" }) { fresh(); nodes().lastOrNull { SemanticsActions.SetText in it.config && field in it.words() } }.config[SemanticsActions.SetText].action!!(AnnotatedString(text))
        settle(200)
        fresh()
    }

    @Test fun screensOfTheDemo() {
        val model = LedgerModel(app)
        val shopping = JournalFilter(category = "Mua sắm", from = "2026-12-01", to = "2026-12-25")
        for ((dark, name) in surfaces) {
            show(dark) { Journal(demo) }
            wait { finds("64,85 €") }
            shot("1-nhat-ky-$name")
            show(dark) { Journal(demo, shopping) }
            wait { finds("TIỀN RA") }
            shot("2-ket-qua-$name")
            tap("Lọc, đang lọc")
            shot("2-loc-$name")
            show(dark) { Day(demo) }
            wait { finds("Trattoria Aurora") }
            shot("3-ngay-$name")
            tap("Chia chung")
            shot("3-ngay-chia-$name")
            show(dark) { Detail(model, demo, demo.named("Trattoria Aurora").id) }
            shot("4-chi-tiet-$name")
            tap("Lệnh khác")
            shot("4-lenh-khac-$name")
            tap("Xóa khỏi sổ")
            shot("4-xoa-$name")
            show(dark) { Detail(model, demo, "demo-loose-card") }
            shot("5-gan-the-$name")
            show(dark) { EntryForm(model, demo, demo.named("Trattoria Aurora")) {} }
            shot("6-sua-$name")
            tap("Trả bằng")
            tap("Tiền mặt")
            shot("6-sua-tra-bang-$name")
            tap("Thời gian")
            shot("6-sua-thoi-gian-$name")
            tap("Ngày", exact = true)
            shot("6-chon-ngay-$name")
            tap("Đóng")
            tap("Giờ")
            shot("6-chon-gio-$name")
            show(dark) { SplitForm(model, demo, listOf(demo.named("Trattoria Aurora")), {}) {} }
            // It opens on the uneven shares saved before.
            tap("Chia đều")
            tap("Thêm người")
            shot("7-chia-$name")
            tap("Tùy chỉnh")
            shot("7-chia-tay-$name")
            show(dark) { RefundForm(model, demo, demo.named("IKEA")) {} }
            fill("Số tiền hoàn", "39,95")
            shot("8-hoan-$name")
        }
    }

    @Test fun realLedgersAreMessier() = messyShots("xau", AppLang.VI)

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun narrowWithLargeText() {
        RuntimeEnvironment.setFontScale(1.3f)
        messyShots("360-130", AppLang.VI)
        val model = LedgerModel(app)
        show { Journal(demo) }
        wait { finds("64,85 €") }
        shot("360-130-nhat-ky")
        show { Detail(model, demo, "demo-loose-card") }
        shot("360-130-gan-the")
        show { EntryForm(model, demo, demo.named("Trattoria Aurora")) {} }
        shot("360-130-sua")
        show { SplitForm(model, messy, listOf(messy.entries[0], messy.entries[1], demo.named("IKEA")), {}) {} }
        repeat(10) { tap("Thêm người") }
        shot("360-130-chia")
        show { RefundForm(model, messy, messy.entries[0]) {} }
        shot("360-130-hoan")
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun narrowEnglish() = messyShots("360-en", AppLang.EN)

    private fun messyShots(name: String, lang: AppLang) {
        val model = LedgerModel(app)
        fun words(vi: String, en: String) = if (lang == AppLang.VI) vi else en
        show(lang = lang) { Journal(messy, lang = lang) }
        wait { finds("Trà sữa") }
        shot("$name-nhat-ky")
        show(dark = false, lang = lang) { Journal(messy, JournalFilter(from = "2025-01-01", to = "2026-12-25", open = false), lang) }
        wait { finds(words("9 giao dịch", "9 entries")) }
        shot("$name-ket-qua")
        show(lang = lang) { Day(messy, "2026-12-24") }
        wait { finds("Café am Markt") }
        shot("$name-ngay")
        show(lang = lang) { Detail(model, messy, "long") }
        shot("$name-chi-tiet")
        show(dark = false, lang = lang) { Detail(model, messy, "void") }
        shot("$name-da-huy")
        show(lang = lang) { SplitForm(model, demo, dinner, {}) {} }
        shot("$name-chia")
    }

    @Test fun nothingToShow() {
        var added: String? = "chưa"
        show { Frame { JournalScreen(Snapshot(loaded = true), remember { overview(Snapshot(loaded = true)) }, today, true, JournalFilter(), JournalActions({}, {}, {}, {}, { added = it })) } }
        shot("0-trong")
        assertFalse("Sổ trống không có gì để tìm", finds("Tìm"))
        tap("Ghi khoản chi")
        assertEquals(null, added)
        show { Journal(demo, JournalFilter(query = "không có đâu")) }
        wait { finds("Không có giao dịch nào khớp.") }
        shot("0-khong-khop")
        tap("Bỏ lọc", exact = true)
        wait { finds("64,85 €") }
        show(dark = false) { Day(demo, "2026-12-22", JournalActions({}, {}, {}, {}, { added = it })) }
        wait { finds("Chưa có giao dịch trong ngày này.") }
        shot("0-ngay-trong")
        tap("Ghi khoản chi")
        assertEquals("2026-12-22", added)
    }

    @Test fun figuresAddUp() {
        show { Journal(messy) }
        // A quarter of each bill, the voided entry left out.
        wait { finds("32.300.000 ₫") }
        assertTrue(finds("31.250.000 ₫") && finds("1.050.000 ₫") && finds("Đã hủy"))
        // Money in and money out of one day stay apart.
        assertTrue(finds("Hôm qua, 24.12.2026, +25.000,00 €, 5,20 €"))
        assertTrue("Tiền hoàn là tiền vào", finds("22.12.2026, +39,95 €"))
        assertTrue(finds("Tháng 11"))
        show { Journal(messy, JournalFilter(flow = Kind.EXPENSE.name)) }
        wait { finds("TIỀN RA · PHẦN MÌNH: ≈ 1.") }
        assertTrue("Từng loại tiền vẫn còn", finds("32.300.000 ₫") && finds("Đã trừ 39,95 € hoàn tiền."))
        // Whole bills when the analysis page counts whole bills, and it says so.
        show { Journal(demo, own = false) }
        wait { finds("Hôm nay · Tổng hóa đơn, 25.12.2026, 95,85 €") }
        assertTrue(finds("46,50 €") && !finds("15,50 €"))
    }

    @Test fun searchingAndFiltering() {
        show { Journal(demo) }
        wait { finds("64,85 €") }
        tap("Tìm", exact = true)
        fill("Tìm nơi chi", "pho ha noi")
        wait { finds("PHẦN MÌNH") }
        assertTrue("Tìm không dấu", finds("Phở Hà Nội"))
        assertTrue(finds("Bỏ lọc “pho ha noi”"))
        tap("Bỏ lọc", exact = true)
        wait { finds("Xem ${demo.index.visible.size} giao dịch") }
        tap("Mua sắm")
        tap("Bật", exact = true)
        wait { finds("Xem 1 giao dịch") }
        tap("Xem 1 giao dịch")
        assertFalse(finds("Tìm và lọc"))
        assertTrue(finds("Bỏ lọc Mua sắm") && finds("Bỏ lọc Cần xử lý"))
        tap("Bỏ lọc Mua sắm")
        wait { finds("2 giao dịch") }
        tap("Lọc, đang lọc")
        tap("Tiền vào")
        tap("Tắt", exact = true)
        wait { finds("TIỀN VÀO") }
    }

    @Test fun filterByCardOrMethod() {
        show { Journal(demo) }
        wait { finds("64,85 €") }
        tap("Lọc", exact = true)
        wait { finds("Trả bằng") }
        tap("Trả bằng")
        tap("Visa Credit")
        wait { finds("Bỏ lọc Visa Credit") }
        tap("Xem ")
        wait { finds("REWE City") }
        assertFalse(finds("Trattoria Aurora"))
        tap("Bỏ lọc Visa Credit")
        wait { finds("Trattoria Aurora") }
        show { Journal(demo, JournalFilter(payer = CASH)) }
        wait { finds("Bỏ lọc Tiền mặt") }
        assertFalse(finds("Trattoria Aurora"))
    }

    @Test fun namedSplitAndPartialPayment() {
        val model = showApp()
        press("Nhật ký")
        wait { finds("Café am Markt") }
        tap("Café am Markt")
        tap("Chia hóa đơn")
        fill("Tên người 2", "An")
        shot("no-chia")
        tap("Lưu kết quả chia")
        wait { model.snapshot.value.debts.any { it.person == "An" } }
        val state = model.snapshot.value
        val who = owed(state.debts, state.entries).single { it.person == "An" }
        assertEquals(260L, who.left)
        assertEquals(listOf(260L, 260L), splitShares(state.named("Café am Markt").splitNote, "EUR"))
        show {
            var paying by remember { mutableStateOf<Owed?>(null) }
            Frame { DebtsScreen(state, { paying = it }, {}, {}) }
            paying?.let { ReceiveForm(model, it) { paying = null } }
        }
        tap("Đã trả lại")
        listOf("1", ",", "2", "0").forEach { tap(it, exact = true) }
        shot("no-nhan")
        tap("Ghi nhận")
        wait { model.snapshot.value.debts.any { it.person == "An" && it.left == 140L } }
        show {
            val now by model.snapshot.collectAsStateWithLifecycle()
            Detail(model, now, who.rows.first().entryId)
        }
        assertTrue(finds("còn nợ 1,40 €"))
    }

    @Test fun debtScreens() {
        surfaces.forEach { (dark, suffix) -> debtShots(suffix, dark, AppLang.VI) }
        debtShots("en", true, AppLang.EN)
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun narrowDebtScreens() {
        RuntimeEnvironment.setFontScale(1.3f)
        debtShots("360-130", true, AppLang.VI)
    }

    private fun debtShots(name: String, dark: Boolean, lang: AppLang) {
        val state = messy.copy(debts = listOf(
            Debt(entryId = "long", person = "Hà Anh", amount = 31_250_000, paid = 2_000_000, currency = "VND", date = "2026-12-25"),
            Debt(entryId = "group", person = "Minh", amount = 1_050_000, paid = 1_050_000, currency = "VND", date = "2026-12-25", paidOn = "2026-12-26"),
        ))
        show(dark, lang) { Frame { DebtsScreen(state, {}, {}, {}) } }
        wait { finds("29.250.000 ₫") }
        shot("no-$name")
        val model = LedgerModel(app)
        val bill = dinner.last().copy(cardId = "demo-visa", cardName = "Visa Credit", split = false, splitNote = "", myShare = null)
        show(dark, lang) { EntryDetail(model, state, bill, {}, {}, {}, {}, {}) }
        assertTrue(finds(if (lang == AppLang.VI) "Đã quy đổi sang" else "Converted to"))
        assertTrue(finds(if (lang == AppLang.VI) "Chọn ảnh" else "Choose photo"))
        shot("no-quy-doi-$name")
        show(dark, lang) { EntryDetail(model, state.copy(exchange = Exchange()), bill, {}, {}, {}, {}, {}) }
        assertTrue(finds(if (lang == AppLang.VI) "Chưa có tỷ giá" else "Missing VND"))
    }

    @Test fun turningDays() {
        var added: String? = null
        var opened = ""
        show { Day(demo, act = JournalActions({}, {}, { opened = it }, {}, { added = it })) }
        wait { finds("Trattoria Aurora") }
        assertTrue("Ngày mai chưa mở được", nodes().first { "Ngày sau" in it.words() }.config.contains(SemanticsProperties.Disabled))
        tap("Ngày trước")
        wait { finds("Deutsche Bahn") }
        tap("Thêm khoản cho ngày này")
        assertEquals("2026-12-24", added)
        tap("Deutsche Bahn")
        assertEquals(demo.named("Deutsche Bahn").id, opened)
        tap("Ngày sau")
        wait { finds("Trattoria Aurora") }
    }

    @Test @Config(qualifiers = "+night")
    fun oneEntryFromEndToEnd() {
        val model = showApp()
        fun now() = model.snapshot.value
        fun find(name: String) = now().named(name)
        press("Nhật ký")
        wait { finds("Trattoria Aurora") }
        shot("app-nhat-ky")

        // A card for the one nobody knows.
        tap("Rossmann")
        shot("app-gan-the")
        tap("Lưu thẻ và bí danh")
        wait { find("Rossmann").cardId == "demo-visa" }
        assertTrue("Visa •• 4021" in now().cards.first { it.id == "demo-visa" }.aliasList)

        // Edit: amount, name, category, payment.
        tap("Kiosk 24")
        tap("Sửa", exact = true)
        fill("Số tiền", "4,5")
        fill("Nơi giao dịch", "Kiosk am Eck")
        tap("Danh mục")
        tap("Mua sắm")
        tap("Trả bằng")
        tap("Tiền mặt")
        fill("Mã tiền tệ", "zz")
        fill("Số tiền", "4,75")
        tap("Lưu giao dịch")
        assertTrue("Lỗi biểu mẫu nằm trên trang", finds("Mã tiền tệ không hợp lệ"))
        shot("app-loi")
        fill("Mã tiền tệ", "usd")
        tap("Lưu giao dịch")
        wait { now().entries.any { it.merchant == "Kiosk am Eck" } }
        find("Kiosk am Eck").let { assertEquals(listOf<Any>(475L, "USD", "Mua sắm"), listOf(it.amount, it.currency, it.category)) }

        // Two partial refunds, then one too many.
        wait { finds("REWE City") }
        tap("REWE City 28,90 €")
        repeat(2) { time ->
            wait { finds("Hoàn tiền") }
            tap("Hoàn tiền")
            fill("Số tiền hoàn", if (time == 0) "10" else "50")
            if (time == 0) shot("app-hoan")
            tap("Lưu khoản hoàn")
            wait { now().entries.any { it.effectiveKind == Kind.REFUND } && (time == 1 || !finds("Lưu khoản hoàn")) }
        }
        assertEquals(1_000L, now().entries.single { it.effectiveKind == Kind.REFUND }.amount)
        assertTrue(finds("Số tiền hoàn vượt quá phần có thể hoàn") && finds("18,90 €"))
        shot("app-hoan-loi")
        // The entry is still open under the refund.
        tap("Đóng")
        assertTrue(finds("Hoàn tiền"))
        tap("Quay lại")

        // Split, copy, take the split back.
        wait { finds("Café am Markt") }
        tap("Café am Markt")
        tap("Chia hóa đơn")
        tap("Thêm người")
        tap("Lưu kết quả chia")
        wait { find("Café am Markt").split }
        assertEquals(174L, find("Café am Markt").myShare)
        shot("app-da-chia")
        tap("Copy tóm tắt")
        assertTrue("Người 3" in app.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text)
        tap("Café am Markt")
        shot("app-chi-tiet-chia")
        tap("Copy tóm tắt")
        assertTrue("Chép xong thì nút nói vậy", finds("Đã copy tóm tắt"))
        tap("Lệnh khác")
        tap("Bỏ chia")
        tap("Xác nhận")
        wait { !find("Café am Markt").split }

        // Void stays in the journal, delete does not.
        tap("Café am Markt")
        tap("Lệnh khác")
        tap("Hủy giao dịch")
        tap("Xác nhận")
        wait { find("Café am Markt").effectiveKind == Kind.VOID && finds("Đã hủy") }
        tap("Café am Markt")
        tap("Xóa khỏi sổ")
        tap("Quay lại")
        assertFalse(find("Café am Markt").deleted)
        tap("Xóa khỏi sổ")
        tap("Xác nhận")
        wait { find("Café am Markt").deleted }
    }

    @Test @Config(qualifiers = "+night")
    fun aWholeDayIsSplit() {
        val model = showApp()
        press("Nhật ký")
        wait { finds("Trattoria Aurora") }
        tap("Hôm nay, " + vn.qltc.sokysu.data.displayDate(model.today.value.toString()))
        wait { finds("Chia chung") }
        tap("Chia chung")
        tap("Kiosk 24")
        tap("Café am Markt")
        wait { finds("Chia 2 khoản · 40,75 €") }
        tap("Chia 2 khoản")
        assertTrue(finds("Rossmann") && finds("40,75 €"))
        tap("Tùy chỉnh")
        fill("Phần mình", "10,75")
        fill("Người 2", "30")
        shot("app-chia-ngay")
        tap("Lưu kết quả chia")
        wait { model.snapshot.value.named("REWE City").split }
        val shares = listOf("REWE City", "Rossmann").map { model.snapshot.value.named(it).myShare }
        assertNotNull(shares[0])
        assertEquals(1_075L, shares.sumOf { it ?: 0 })
    }

    /** Thousands of lines: the first screen comes quickly and the far end is reachable. */
    @Test fun aLongLedger() {
        val many = List(6_000) { entry("e$it", today.minusDays(it / 5L).toString(), 100L + it, "Quán số ${it % 40}") }
        val state = Snapshot(index = LedgerIndex(many, emptyList(), emptyList(), today), loaded = true)
        show { Journal(state) }
        val from = System.nanoTime()
        wait { finds("Hôm nay, 25.12.2026, 5,10 €") }
        println("6.000 khoản: hiện sau ${(System.nanoTime() - from) / 1_000_000} ms")
        nodes().first { SemanticsActions.ScrollToIndex in it.config }.config[SemanticsActions.ScrollToIndex].action!!(7_199)
        settle()
        assertTrue(finds("60,99 €"))
        shot("0-dai")
    }

    @Test fun typingAnAmount() {
        fun typed(vararg presses: String, currency: String = "EUR") = presses.fold("") { text, key -> typedInput(text, text + key, currency) }
        assertEquals("12,5", typed("1", "2", ".", "5"))
        assertEquals("12,50", typed("1", "2", ",", "5", "0", "7", ","))
        assertEquals("0,5", typed("0", ",", "5"))
        assertEquals("1250", typed("1", "2", ",", "5", "0", currency = "VND"))
        assertEquals("46,5", typedInput("46,50", "46,5", "EUR"))
        assertEquals("1250,50", typedInput("", "1.250,50 €", "EUR"))
        assertEquals("1250", typedInput("7", "71.250", "EUR"))
        assertEquals("Ba phím đến cùng lúc vẫn là gõ", "1234", typedInput("1", "1234", "EUR"))
        assertEquals("1250000", typedInput("", "1.250.000 ₫", "VND"))
        assertEquals("15,50", typedInput("15,50", "15,530", "EUR"))
    }

    /** Saving at once must not turn 15,50 and 31,00 into two halves. */
    @Test fun splittingAgainStartsFromWhatWasSaved() {
        val bill = demo.named("Trattoria Aurora")
        assertEquals(listOf("" to 1_550L, "" to 3_100L), savedSplit(listOf(bill)))
        show { SplitForm(LedgerModel(app), demo, listOf(bill), {}) {} }
        assertTrue(finds("15,50") && finds("31,00") && !finds("23,25"))
        tap("Chia đều")
        assertTrue(finds("23,25 €"))
    }

    @Test fun readingAStoredSplit() {
        // One bill of two: everyone's part of it, in the proportion of the whole.
        assertEquals(List(4) { "" to 32_300_000L }, savedSplit(dinner))
        assertEquals(List(4) { "" to 31_250_000L }, savedSplit(dinner.take(1)))
        val (first, second) = listOf(entry("a", "2026-12-25", 6_000, "Edeka"), entry("b", "2026-12-25", 4_000, "Lidl"))
        val note = splitSummary(listOf(first, second), listOf(1_000L, 3_000L, 6_000L), listOf("An"))
        assertEquals(listOf("" to 600L, "An" to 1_800L, "" to 3_600L), savedSplit(listOf(first.copy(split = true, myShare = 600, splitNote = note))))
        assertEquals("Không có tóm tắt", listOf("" to 600L, "" to 5_400L), savedSplit(listOf(first.copy(split = true, myShare = 600))))
        assertEquals(emptyList<Pair<String, Long>>(), savedSplit(listOf(first)))
        assertEquals(List(4) { 32_300_000L }, splitShares(dinner[0].splitNote, "VND"))
        assertEquals(emptyList<Long>(), splitShares("Chia với An, mỗi người một nửa", "EUR"))
        assertEquals(emptyList<Long>(), splitShares("Phần mình — nhiều", "EUR"))
    }
}
