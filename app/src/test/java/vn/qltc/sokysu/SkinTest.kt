package vn.qltc.sokysu

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.qltc.sokysu.khoi.AppShots
import vn.qltc.sokysu.ui.AppLang

class SkinTest : AppShots() {
    private fun start(): LedgerModel {
        val model = LedgerModel(app)
        model.setLanguage(AppLang.VI)
        runBlocking { model.showDemo() }
        show { SkinnedApp(model) }
        await { model.overview.value != null && model.snapshot.value.demo && model.snapshot.value.loaded }
        settle()
        return model
    }

    /** Someone who updates the app keeps the look they know, and trying the other one never leaves Settings. */
    @Test fun theOldLookStaysUntilAnotherIsPicked() {
        val model = start()
        assertEquals(Skin.CLASSIC, model.skin.value)
        shot("skin-co-dien-hom-nay")
        press("Cài đặt")
        shot("skin-co-dien-cai-dat")
        press("Khối")
        assertEquals(Skin.BLOCK, Skin.saved(app))
        assertTrue(sees("Kiểu giao diện") && sees("Nhắc chốt sổ"))
        shot("skin-khoi-cai-dat")
        press("Cổ điển")
        assertEquals(Skin.CLASSIC, Skin.saved(app))
        assertTrue(sees("Kiểu giao diện"))
        shot("skin-co-dien-tro-lai")
    }

    @Test fun thePickedLookIsThereOnTheNextStart() {
        Skin.save(app, Skin.BLOCK)
        assertEquals(Skin.BLOCK, start().skin.value)
        shot("skin-khoi-hom-nay")
    }

    @Test fun theOldScreensStillOpen() {
        start()
        for (tab in listOf("Nhật ký", "Phân tích", "Thẻ")) { press(tab); shot("skin-co-dien-$tab") }
    }
}
