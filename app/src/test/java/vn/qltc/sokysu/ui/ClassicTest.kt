package vn.qltc.sokysu.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.khoi.AppShots

/** The classic skin on the sample ledger: every page opens, says what it should and leads where it promises. */
abstract class ClassicShots : AppShots() {
    @Composable
    override fun Look(dark: Boolean, lang: AppLang, content: @Composable () -> Unit) = LedgerTheme(content)

    @Composable
    override fun Whole(model: LedgerModel) = LedgerApp(model)

    /** Amounts hold a space that never breaks; here they are written with an ordinary one. */
    protected fun finds(text: String) = nodes(merged = false).any { text in it.words().replace('\u00a0', ' ') }

    /** The one drawn last lies on top. */
    protected fun tap(text: String, exact: Boolean = false) {
        val all = nodes().filter { SemanticsActions.OnClick in it.config && SemanticsProperties.Disabled !in it.config }
        val target = all.lastOrNull { node -> node.words().replace('\u00a0', ' ').let { if (exact) it == text else text in it } }
            ?: error("Không có nút “$text”. Đang có: " + all.joinToString(" | ") { it.words() })
        target.config[SemanticsActions.OnClick].action!!()
        settle(900)
    }

    protected fun scroll(rows: Int) {
        nodes().last { SemanticsActions.ScrollBy in it.config && SemanticsProperties.VerticalScrollAxisRange in it.config }.config[SemanticsActions.ScrollBy].action!!(0f, rows * 100f)
        settle(600)
    }
}

class ClassicPagesTest : ClassicShots() {
    @Test fun tabsAndTheirPages() {
        showApp()
        shot("c1-hom-nay")
        assertTrue(finds("Khoản quen"))
        tap("Khoản quen"); scroll(6); shot("c1-khoan-quen")
        tap("Đáng chú ý"); shot("c1-chu-y")
        assertTrue(finds("Netflix vừa tăng giá"))
    }

    @Test fun journal() {
        showApp()
        tap("Nhật ký", exact = true)
        await { finds("Hôm nay") }
        shot("c2-nhat-ky")
        scroll(9); shot("c2-nhat-ky-2")
        tap("Lọc", exact = true); shot("c2-loc")
        tap("Mua sắm"); tap("Xem ")
        await { finds("TIỀN RA") || finds("Bỏ lọc") }
        shot("c2-ket-qua")
        tap("Bỏ lọc")
        await { finds("Hôm nay,") }
        tap("Hôm nay,")
        await { finds("Ngày trước") }
        shot("c3-ngay")
        tap("Chia chung"); shot("c3-chia-chung")
        tap("Ngày trước")
        settle(600)
        shot("c3-ngay-truoc")
    }

    @Test fun cards() {
        showApp()
        tap("Thẻ", exact = true)
        shot("c4-the")
        assertTrue(finds("Thêm thẻ"))
        tap("Revolut"); shot("c4-chi-tiet")
        tap("Tháng này"); shot("c4-thang-nay")
        tap("Nạp, khớp"); shot("c4-nap")
        tap("Reset số dư"); shot("c4-reset")
        assertTrue(finds("→"))
    }

    @Test fun analysis() {
        showApp()
        tap("Phân tích", exact = true)
        await { finds("Có gì đáng chú ý?") || finds("Cuối tháng sẽ ra sao?") }
        shot("c5-tong-quan")
        tap("Tiền đi đâu", exact = true); shot("c5-tien-di-dau")
        tap("Nơi chi"); shot("c5-noi-chi")
        tap("Cách trả"); shot("c5-cach-tra")
        tap("Nhịp chi", exact = true); shot("c5-nhip-chi")
        scroll(7); shot("c5-nhip-chi-2")
        tap("Vào và ra", exact = true); shot("c5-vao-va-ra")
        tap("Lọc", exact = true); shot("c5-loc")
        tap("Xem phân tích")
        tap("Cách tính"); shot("c5-cach-tinh")
    }

    @Test fun settings() {
        val model = showApp()
        tap("Cài đặt"); shot("c6-chung")
        scroll(12); shot("c6-chung-2")
        tap("Tiền tệ", exact = true); shot("c6-tien-te")
        tap("Đồng bộ", exact = true); shot("c6-dong-bo-mau")
        tap("Sổ", exact = true); shot("c6-so")
        tap("Giải thích"); shot("c6-giai-thich")
        tap("Đóng", exact = true)
        tap("Danh mục"); shot("c6-danh-muc")
        tap("Quay lại")
        tap("Đồng bộ", exact = true)
        model.exitDemo()
        await { !model.snapshot.value.demo }
        shot("c0-huong-dan")
        tap("Bỏ qua")
        tap("Hôm nay", exact = true)
        await { finds("Ghi khoản đầu tiên") }
        shot("c1-so-trong")
        tap("Phân tích", exact = true)
        assertTrue(finds("Chưa có gì để phân tích"))
    }

    @Test fun goals() {
        showApp()
        tap("HÔM NAY"); shot("c7-muc-tieu")
        scroll(8); shot("c7-muc-tieu-2")
        tap("Hạn mức tính thế nào"); shot("c7-giai-thich")
        tap("Đóng", exact = true)
        tap("Thêm mục tiêu để dành"); shot("c7-de-danh")
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi")
    fun smallPhoneInEnglish() = tour("cs", AppLang.EN)

    @Test fun largeText() {
        RuntimeEnvironment.setFontScale(1.5f)
        tour("cl", AppLang.VI)
    }

    private fun tour(name: String, lang: AppLang) {
        val s = stringsFor(lang)
        showApp(lang)
        shot("$name-1")
        tap(s.tabJournal, exact = true); await { finds(s.pick("Hôm nay", "Today")) }; shot("$name-2")
        tap(s.pick("Phân tích", "Analysis"), exact = true); settle(1500); shot("$name-3")
        tap(s.pick("Tiền đi đâu", "Where to")); shot("$name-4")
        tap(s.tabCards, exact = true); shot("$name-5")
        tap("Revolut"); shot("$name-6")
        tap(s.back); tap(s.settingsTitle); shot("$name-7")
        // Nothing may run off the side of the screen.
        val width = app.resources.displayMetrics.widthPixels
        assertEquals(emptyList<String>(), nodes().filter { SemanticsActions.OnClick in it.config && it.size.width > width }.map { it.words() })
    }
}

class ClassicFormsTest : ClassicShots() {
    @Test fun oneEntryAndItsForms() {
        showApp()
        tap("Trattoria Aurora")
        shot("c8-chi-tiet")
        tap("Lệnh khác"); shot("c8-lenh-khac")
        tap("Đóng", exact = true)
        tap("Hoàn tiền", exact = true); shot("c8-hoan-tien")
        tap("Đóng", exact = true)
        assertTrue("Hoàn tiền nằm trên trang của khoản", finds("Lệnh khác"))
        tap("Sửa", exact = true); shot("c8-sua")
        tap("Trả bằng", exact = true); shot("c8-sua-tra-bang")
        tap("Thời gian", exact = true); shot("c8-sua-thoi-gian")
        tap("Đóng", exact = true)
        assertFalse(finds("Lệnh khác"))
    }

    @Test fun splittingAdds() {
        val model = showApp()
        val bill = model.snapshot.value.activeEntries.first { it.merchant == "Trattoria Aurora" }
        tap("Trattoria Aurora")
        tap("Chia")
        shot("c9-chia")
        tap("Chia đều", exact = true)
        tap("Thêm một người")
        type("Tên người 2", "An")
        shot("c9-chia-3")
        tap("Lưu")
        await { model.snapshot.value.entries.first { it.id == bill.id }.splitNote.contains("An") }
        shot("c9-da-chia")
        assertEquals((bill.amount / 3.0).roundToInt().toLong(), model.snapshot.value.entries.first { it.id == bill.id }.myShare!!, 1)
    }

    private fun assertEquals(expected: Long, actual: Long, slack: Long) = assertTrue("$expected ≠ $actual", actual in expected - slack..expected + slack)

    @Test fun cardForms() {
        showApp()
        tap("Thẻ", exact = true)
        tap("Thêm thẻ"); shot("c10-the-moi")
        tap("Mã tiền tệ")
        shot("c10-loai-tien")
        tap("Đóng", exact = true)
        tap("Đóng", exact = true)
        tap("Revolut"); tap("Sửa thẻ"); shot("c10-sua-the")
        tap("Đóng", exact = true)
        tap("Nạp tiền"); shot("c10-nap")
    }

    @Test fun quickAddLimitAndDay() {
        showApp()
        tap("Thêm giao dịch"); shot("c11-ghi-nhanh")
        tap("Đóng", exact = true)
        tap("HÔM NAY"); tap("Đổi hạn mức tháng"); shot("c11-han-muc")
        tap("Đóng", exact = true)
        tap("Quay lại")
        tap("hôm nay"); shot("c12-chot-so")
    }
}
