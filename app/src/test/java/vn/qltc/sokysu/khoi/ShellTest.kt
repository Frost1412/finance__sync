package vn.qltc.sokysu.khoi

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** The bar at the foot reaches every screen, and leaving the sample ledger is always one tap away. */
class ShellTest : AppShots() {
    @Test @Config(qualifiers = "+night")
    fun everyTabOpens() {
        val model = showApp()
        shot("app-hom-nay")
        for ((tab, name) in listOf("Nhật ký" to "app-nhat-ky", "Phân tích" to "app-phan-tich", "Thẻ" to "app-the")) {
            press(tab)
            shot(name)
        }
        press("Hôm nay")
        assertTrue(sees("Thoát sổ mẫu"))
        press("Thoát sổ mẫu")
        await { !model.snapshot.value.demo && model.snapshot.value.loaded }
        assertFalse(sees("Thoát sổ mẫu"))
    }
}
