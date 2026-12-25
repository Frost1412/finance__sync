package vn.qltc.sokysu.khoi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.CategoryBook
import vn.qltc.sokysu.data.CustomCategory
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.LocalLock

class SettingsPagesTest : AppShots() {
    private fun tap(label: String) {
        soon({ missing(label) }) { nodes().lastOrNull { SemanticsActions.OnClick in it.config && it.words() == label } }.config[SemanticsActions.OnClick].action!!()
        settle()
    }

    @Test fun settingsAndCategories() {
        val model = showApp()
        press("Thẻ")
        press("Cài đặt")
        try {
            press("1,234.56")
            assertEquals(NumberStyle.COMMAS, model.numbers.value)
            press("1.234,56")
            assertEquals(NumberStyle.DOTS, model.numbers.value)
        } finally {
            model.setNumbers(NumberStyle.DOTS)
        }
        tap("Sổ")
        assertFalse(sees("Sao lưu JSON"))
        press("Danh mục")
        press("Ăn uống")
        await { "Ăn uống" in model.snapshot.value.categories.hidden }
        press("Hiện lại")
        await { "Ăn uống" !in model.snapshot.value.categories.hidden }
        press("Thêm danh mục")
        type("Tên danh mục", "Dụng cụ học vẽ")
        press("Biểu tượng 3")
        press("Lưu danh mục")
        await { model.snapshot.value.categories.icon("Dụng cụ học vẽ") == "store" && !sees("Lưu danh mục") }
        press("Dụng cụ học vẽ")
        type("Tên danh mục", "Họa cụ")
        press("Lưu danh mục")
        await { model.snapshot.value.categories.knows("Họa cụ") && !sees("Lưu danh mục") }
        press("Họa cụ")
        press("Xóa danh mục")
        assertTrue(model.snapshot.value.categories.knows("Họa cụ"))
        tap("Xóa")
        await { !model.snapshot.value.categories.knows("Họa cụ") }
    }

    @Test fun lockCoverOffersUnlock() {
        var called = false
        LedgerModel(app).setLanguage(AppLang.VI)
        show { LockCover { called = true } }
        shot("d-khoa")
        press("Mở khóa")
        assertTrue(called)
    }

    private fun album(tag: String, dark: Boolean, lang: AppLang) {
        val model = LedgerModel(app)
        val category = CustomCategory("Dụng cụ học vẽ và thiết kế cho trẻ em", "gift")
        val book = CategoryBook(listOf(category), setOf("Siêu thị"))
        val actions = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        show(dark, lang) {
            Box(Modifier.fillMaxSize().background(Ef.colors.canvas)) {
                CompositionLocalProvider(LocalLock provides { _, done -> done(false) }) {
                    SettingsScreen(sample, overview(), SyncState(false), null, lang, actions) {}
                }
            }
        }
        shot("d-$tag-chung")
        tap(if (lang == AppLang.VI) "Tiền tệ" else "Currency")
        shot("d-$tag-tien")
        tap(if (lang == AppLang.VI) "Sổ" else "Ledger")
        shot("d-$tag-so")
        assertTrue(sees(if (lang == AppLang.VI) "Sao lưu JSON" else "Backup JSON"))
        show(dark, lang) {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().background(Ef.colors.canvas)) {
                ExportPanel(sample, actions.restore)
            }
        }
        shot("d-$tag-sao-luu")
        press(if (lang == AppLang.VI) "Tháng báo cáo" else "Report month")
        shot("d-$tag-thang")
        show(dark, lang) {
            Box(Modifier.fillMaxSize().background(Ef.colors.canvas)) {
                CategoriesScreen(book, { _, _ -> }, { _, _ -> }) {}
            }
        }
        shot("d-$tag-danh-muc")
        show(dark, lang) { CategoryForm(model, category, false) {} }
        shot("d-$tag-sua")
    }

    @Test fun layouts() {
        album("toi", true, AppLang.VI)
        album("sang", false, AppLang.VI)
    }

    @Test @Config(qualifiers = "w360dp-h740dp-night-xhdpi")
    fun largeEnglish() {
        RuntimeEnvironment.setFontScale(1.3f)
        try {
            album("en", true, AppLang.EN)
            show { LockCover {} }
            shot("d-khoa-toi")
        } finally {
            RuntimeEnvironment.setFontScale(1f)
        }
    }
}
