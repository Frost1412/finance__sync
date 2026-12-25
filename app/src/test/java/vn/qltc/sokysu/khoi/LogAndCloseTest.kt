package vn.qltc.sokysu.khoi

import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.streak
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.stringsFor

/** Quick entry and closing the day: how they look, and that what is pressed ends up in the ledger. */
class LogAndCloseTest : AppShots() {
    private val surfaces = listOf(true to "toi", false to "sang")
    private val model by lazy { LedgerModel(app) }

    private fun quick(
        dark: Boolean, state: Snapshot = sample, kind: Kind = Kind.EXPENSE, template: Entry? = null, lang: AppLang = AppLang.VI, guided: Boolean = false,
    ) = show(dark, lang) { QuickAdd(model, state, today.toString(), today, template, {}, {}, {}, {}, kind, guided) }

    private fun closing(dark: Boolean, state: Snapshot = sample, day: LocalDate = today, lang: AppLang = AppLang.VI) =
        show(dark, lang) { CloseDay(model, state, overview(state, lang), day, today, {}, {}) }

    private fun ledger(vararg entries: Entry, rates: List<Rate> = emptyList()) =
        sample.copy(index = LedgerIndex(entries.toList(), sample.cards, emptyList(), today), exchange = Exchange(rates, "EUR"))

    private fun entry(merchant: String, amount: Long, currency: String = "EUR", category: String = "Ăn uống", kind: Kind = Kind.EXPENSE, day: LocalDate = today) =
        Entry(date = day.toString(), time = "12:30", amount = amount, currency = currency, merchant = merchant, cardId = CASH, cardName = "Tiền mặt", category = category, kind = kind.name)

    private fun keys(vararg keys: String) = keys.forEach { key ->
        val words = if (key == BACKSPACE) "Xóa một số" else key
        soon({ missing(words) }) { nodes().firstOrNull { SemanticsActions.OnClick in it.config && it.words() == words } }.config[SemanticsActions.OnClick].action!!()
        settle(48)
    }

    private fun chosen(text: String) = nodes().any { text in it.words() && it.config.getOrNull(SemanticsProperties.Selected) == true }

    /** Status bar, gesture bar and keyboard as a phone would report them, in dp. */
    private fun ComponentActivity.insets(top: Int = 0, bottom: Int = 0, keyboard: Int = 0) {
        fun px(dp: Int) = (dp * resources.displayMetrics.density).toInt()
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, px(top), 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, px(bottom)))
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px(keyboard))).setVisible(WindowInsetsCompat.Type.ime(), keyboard > 0).build()
        ViewCompat.dispatchApplyWindowInsets(findViewById<ViewGroup>(android.R.id.content).getChildAt(0), insets)
        settle(200)
    }

    @Test fun shortcutWithAnOldCategoryAndDecimalPoint() {
        try {
            model.setNumbers(NumberStyle.COMMAS)
            show(true) {
                QuickAdd(model, sample, today.toString(), today, null, {}, {}, {}, {}, startCategory = "Old category")
            }
            assertTrue(chosen("Old category"))
            keys("1", "2", "3", "4", ".", "5")
            assertTrue(sees("1,234.5"))
            assertEquals(Triple("1,234", ".5", "€"), typedParts(typedText("1234,5", "EUR"), "EUR"))
            shot("ghi-number-style")
        } finally {
            model.setNumbers(NumberStyle.DOTS)
        }
    }

    @Test fun entryPictures() = surfaces.forEach { (dark, surface) ->
        quick(dark)
        shot("ghi-trong-$surface")
        type("Ở đâu?", "Trattoria Aurora")
        keys("4", "6", ",", "5")
        assertTrue(sees("Lưu 46,50\u00a0€"))
        shot("ghi-ra-$surface")
        press("Cách trả")
        shot("ghi-cach-tra-$surface")
        press("Visa Credit")
        press("Lúc nào")
        shot("ghi-luc-nao-$surface")
        press("T4")
        assertFalse("Chỉ ngày vừa chọn sáng", chosen("Bây giờ"))
        shot("ghi-luc-khac-$surface")
        press("Dùng lúc này")
        press("Đổi loại tiền")
        shot("ghi-loai-tien-$surface")
        press("Đồng")
        press("Tiền vào")
        repeat(4) { keys(BACKSPACE) }
        keys("1", "8", "5", "0", "0", "000")
        shot("ghi-vao-$surface")
    }

    @Test fun pickerPictures() = surfaces.forEach { (dark, surface) ->
        quick(dark)
        press("Lúc nào")
        press("Ngày khác")
        shot("ghi-lich-$surface")
        press("Đóng")
    }

    @Test fun clockPicture() {
        quick(true)
        press("Lúc nào")
        press("Đổi giờ")
        shot("ghi-gio-toi")
    }

    /** Material's clock face sets the wrong hour when a screen reader presses a number. */
    @Test fun aScreenReaderTypesTheTime() {
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)).setEnabled(true)
        var picked: LocalTime? = null
        show { PickTime(LocalTime.of(9, 5), {}) { picked = it } }
        assertEquals(2, nodes().count { SemanticsActions.SetText in it.config })
        nodes().first { SemanticsActions.SetText in it.config }.config[SemanticsActions.SetText].action!!(AnnotatedString("20"))
        settle()
        shot("ghi-gio-go")
        press("Dùng giờ này")
        assertEquals(LocalTime.of(20, 5), picked)
    }

    @Test fun closingPictures() = surfaces.forEach { (dark, surface) ->
        val (kiosk, rossmann) = listOf("Kiosk 24", "Rossmann").map { name -> sample.entries.first { it.merchant == name && it.date == today.toString() } }
        closing(dark, ledger(kiosk))
        shot("chot-danh-muc-$surface")
        closing(dark, ledger(rossmann))
        shot("chot-the-$surface")
        press("Để sau")
        val settled = sample.entries.map { if (it.id == kiosk.id) it.copy(category = "Ăn uống") else if (it.id == rossmann.id) it.copy(cardId = "demo-visa") else it }
        closing(dark, sample.copy(index = LedgerIndex(settled, sample.cards, emptyList(), today)))
        shot("chot-xac-nhan-$surface")
        closing(dark, ledger(entry("Nạp tiền", 45_000, category = OTHER, kind = Kind.TOPUP)))
        shot("chot-khong-chi-$surface")
        val view = overview().run { copy(streak = streak((0L..6L).map { today.minusDays(it).toString() }, today)) }
        // Closing really writes, so the last screen comes from pressing the button.
        val activity = show(dark) { CloseDay(model, ledger(entry("Edeka", 1_568)), view, LocalDate.now(), LocalDate.now(), {}, {}) }
        press("chốt sổ")
        await { sees("ngày liên tiếp") }
        shot("chot-xong-$surface")
        activity.insets(top = 32, bottom = 24)
        shot("chot-xong-thanh-$surface")
    }

    /** What a tidy sample never shows: long names, dong, several currencies, money in and back, a card without digits. */
    @Test fun roughData() {
        val long = "Nhà hàng Hải sản Biển Đông chi nhánh Quận 7"
        quick(true, ledger(entry(long, 1_250_000, "VND")), template = entry(long, 123_456_789, "VND", day = today))
        press("Ăn uống")
        shot("kho-ghi-dai")
        closing(false, ledger(entry(long, 1_250_000, "VND", OTHER)))
        shot("kho-danh-muc")
        closing(true, ledger(entry(long, 1_185).copy(cardId = "", cardName = "Unknown Card", cardRaw = "Sparkasse Girocard Gemeinschaftskonto")))
        shot("kho-the-khong-so")
        closing(true, ledger(entry("Rossmann", 1_185, day = today.minusDays(1)).copy(cardId = "", cardName = "Unknown Card")), today.minusDays(1))
        shot("kho-the-khong-ten")
        val bought = entry("Uniqlo", 4_000, category = "Mua sắm")
        val day = arrayOf(
            entry("Phở Hà Nội", 1_250_000, "VND"), bought, entry("Uniqlo", 1_500, category = "Mua sắm", kind = Kind.REFUND).copy(refundOf = bought.id),
            entry("Studio Nord", 145_000, category = "Lương", kind = Kind.INCOME), entry("Nạp tiền", 45_000, category = OTHER, kind = Kind.TOPUP),
        )
        closing(true, ledger(*day, rates = listOf(Rate("VND", "27500", "EUR", "1", today.toString()))))
        assertTrue(sees("theo tỷ giá bạn nhập"))
        assertTrue(sees("Đã trừ 15,00\u00a0€ hoàn tiền."))
        shot("kho-nhieu-tien")
        closing(false, ledger(*day))
        assertFalse(sees("theo tỷ giá bạn nhập"))
        closing(false, ledger(day[3]))
        shot("kho-chi-tien-vao")
        closing(false, ledger())
        assertTrue(sees("Hôm nay không chi gì?"))
        shot("kho-so-trong")
        closing(true, ledger(), today.minusDays(1), AppLang.EN)
        assertTrue(sees("Nothing spent yesterday?"))
        shot("kho-hom-qua-en")
    }

    private fun tightPictures(name: String, height: Int) {
        val first = quick(true)
        keys("1", "2", "8", ",", "5", "0")
        shot("$name-ghi-ra")
        press("Tiền vào")
        shot("$name-ghi-vao")
        press("Tiền ra")
        first.insets(top = 28, bottom = 24)
        shot("$name-ghi-thanh")
        first.insets(top = 28, bottom = 24, keyboard = height * 2 / 5)
        shot("$name-ghi-ban-phim")
        quick(true, ledger(entry("Phở", 65_000, "VND")), template = entry("Nhà hàng Hải sản Biển Đông", 123_456_789, "VND"))
        press("Lúc nào")
        press("Hôm qua")
        shot("$name-ghi-dai")
        quick(false, lang = AppLang.EN, guided = true)
        keys("4", "5", "6")
        shot("$name-ghi-en")
        val (kiosk, rossmann) = listOf("Kiosk 24", "Rossmann").map { merchant -> sample.entries.first { it.merchant == merchant && it.date == today.toString() } }
        closing(true, ledger(kiosk))
        shot("$name-danh-muc")
        closing(false, ledger(rossmann))
        shot("$name-the")
        closing(true, ledger(entry("Edeka", 1_568)))
        shot("$name-xac-nhan")
        show(true) { CloseDay(model, ledger(entry("Edeka", 1_568)), overview(), LocalDate.now(), LocalDate.now(), {}, {}) }.insets(top = 28, bottom = 24)
        press("chốt sổ")
        await { sees("liên tiếp") }
        shot("$name-xong")
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun smallPhone() = tightPictures("360", 740)

    @Test fun largeText() {
        RuntimeEnvironment.setFontScale(1.3f)
        tightPictures("130", 844)
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun smallPhoneLargeText() {
        RuntimeEnvironment.setFontScale(1.3f)
        tightPictures("360-130", 740)
    }

    private fun LedgerModel.newest() = snapshot.value.entries.first { !it.id.startsWith("demo-") }

    @Test fun anExpenseIsWrittenAsTyped() {
        val model = showApp()
        press("Ghi")
        assertFalse(sees("Lưu "))
        keys("1", "1", ",", "8", "5", "9", BACKSPACE, "0")
        assertTrue(sees("Lưu 11,80\u00a0€"))
        // The category follows the merchant until one is chosen.
        type("Ở đâu?", "Rossmann")
        assertTrue(chosen("Mua sắm"))
        press("Cách trả")
        press("Visa Credit")
        press("Lưu 11,80")
        await { model.snapshot.value.entries.any { !it.id.startsWith("demo-") } }
        model.newest().run {
            assertEquals("Rossmann", merchant)
            assertEquals(1_180L, amount)
            assertEquals("Mua sắm", category)
            assertEquals("demo-visa", cardId)
            assertEquals(LocalDate.now().toString(), date)
        }
        press("Hoàn tác")
        await { model.snapshot.value.activeEntries.all { it.id.startsWith("demo-") } }
        // The next entry starts from the payment used last.
        press("Ghi")
        assertTrue(sees("Cách trả: Revolut"))
    }

    @Test fun incomeInDongOnAnotherDay() {
        val model = showApp()
        press("Ghi")
        press("Tiền vào")
        assertTrue(sees("Cách nhận: Chuyển khoản"))
        assertTrue(chosen("Lương"))
        press("Đổi loại tiền, đang là EUR")
        press("Đồng")
        keys("1", "8", "5", "0", "0", "000")
        assertTrue(sees("18.500.000\u00a0₫"))
        press("Thưởng")
        press("Lúc nào")
        val day = LocalDate.now().minusDays(3)
        press("${stringsFor(AppLang.VI).shortWeekday(day.dayOfWeek)}, ${day.dayOfMonth}")
        press("Dùng lúc này")
        press("Lưu")
        await { model.snapshot.value.entries.any { !it.id.startsWith("demo-") } }
        model.newest().run {
            assertEquals(Kind.INCOME, effectiveKind)
            assertEquals("VND", currency)
            assertEquals(18_500_000L, amount)
            assertEquals("Thưởng", category)
            assertEquals(PayMethod.TRANSFER.id, cardId)
            assertEquals(day.toString(), date)
        }
    }

    @Test fun yesterdayIsOnePressAndPaymentKeepsBothCurrencies() {
        val model = showApp()
        press("Ghi")
        press("Cách trả")
        press("Revolut")
        press("Đổi loại tiền")
        press("Đồng")
        assertTrue(sees("Cách trả: Revolut"))
        press("Cách trả")
        press("Revolut")
        assertTrue(sees("đang là VND"))
        press("Lúc nào")
        press("Hôm qua")
        keys("7")
        press("Lưu 7")
        await { model.snapshot.value.entries.any { !it.id.startsWith("demo-") } }
        assertEquals("VND", model.newest().currency)
        assertEquals("Revolut", model.newest().cardName)
        assertEquals(LocalDate.now().minusDays(1).toString(), model.newest().date)
    }

    @Test fun detailsTakeTheDraftAlong() {
        var draft: Entry? = null
        var cards = 0
        show { QuickAdd(model, sample, today.toString(), today, null, { cards++ }, {}, { draft = it }, {}) }
        keys("9")
        press("Cách trả")
        press("Thêm thẻ")
        assertEquals(1, cards)
        assertNull(draft)
        press("Chi tiết")
        await { draft != null }
        assertEquals(900L, draft!!.amount)
    }

    @Test fun closingAsksThenWrites() {
        val model = showApp()
        press("Chốt sổ hôm nay")
        assertTrue(sees("Bước 1 trên 3"))
        assertTrue(sees("Bạn trả bằng thẻ nào?"))
        press("Visa Credit")
        await { sees("Bước 2 trên 3") }
        press("Ăn uống")
        await { sees("Sổ hôm nay đủ chưa?") }
        model.snapshot.value.entries.run {
            assertEquals("demo-visa", first { it.id == "demo-loose-card" }.cardId)
            assertEquals("Ăn uống", first { it.id == "demo-loose-category" }.category)
        }
        assertTrue(sees("Hóa đơn 46,50\u00a0€, đã chia"))
        assertTrue(sees("PHẦN CỦA BẠN · 5 GIAO DỊCH: 64,85\u00a0€"))
        press("Đủ rồi, chốt sổ")
        await { sees("7 ngày liên tiếp") }
        assertTrue(LocalDate.now().toString() in model.snapshot.value.checks)
        press("Xong")
        assertFalse(sees("ngày liên tiếp"))
    }

    @Test fun laterSkipsAndAFailureIsShown() {
        closing(true, sample, today.minusDays(2))
        while (sees("Để sau")) press("Để sau")
        press("chốt sổ")
        await { sees("Chỉ chốt được hôm nay hoặc hôm qua") }
        shot("chot-loi")
    }

    /** The currency is joined by a no-break space; cut at a plain one, the whole amount was drawn twice. */
    @Test fun typedAmountsAreCutOnce() {
        fun parts(typed: String, currency: String) = typedParts(typedText(typed, currency), currency)
        assertEquals(Triple("200", "", "€"), parts("200", "EUR"))
        assertEquals(Triple("46", ",5", "€"), parts("46,5", "EUR"))
        assertEquals(Triple("18.500", ".000", "₫"), parts("18500000", "VND"))
        assertEquals(Triple("0", "", "JPY"), parts("", "JPY"))
    }

    @Test fun walletNamesSplitAtTheDigits() {
        assertEquals("Visa" to "4021", walletName("Visa •• 4021"))
        assertEquals("Mastercard" to "1234", walletName("Mastercard ****1234"))
        assertEquals("Girocard Sparkasse" to null, walletName(" Girocard Sparkasse "))
        assertEquals("" to "4021", walletName("4021"))
        assertEquals("" to null, walletName(""))
    }
}
