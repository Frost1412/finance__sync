package vn.qltc.sokysu.khoi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import vn.qltc.sokysu.khoi.ef.Ef
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.isReset
import vn.qltc.sokysu.ui.AppLang

class CardCycleTest : AppShots() {
    private fun tap(text: String) {
        soon({ missing(text) }) { nodes().lastOrNull { SemanticsActions.OnClick in it.config && it.words().trim() == text } }.config[SemanticsActions.OnClick].action!!()
        settle()
    }

    @Test fun saveScheduleAndReset() {
        val model = showApp()
        press("Thẻ")
        press("Thêm thẻ")
        type("Tên thẻ", "Du lịch")
        press("Ngày reset số dư gốc")
        shot("cycle-day")
        tap("26")
        press("Lưu thẻ")
        await { model.snapshot.value.resetRules.values.any { it.day == 26 } && !sees("Lưu thẻ") }
        val card = model.snapshot.value.cards.first { it.name == "Du lịch" }
        press("Du lịch")
        press("Reset số dư")
        shot("cycle-confirm")
        assertTrue(model.snapshot.value.topups.none { it.cardId == card.id && it.isReset })
        tap("Reset")
        await { model.snapshot.value.topups.any { it.cardId == card.id && it.isReset } }
        press("Nạp, khớp")
        assertTrue(sees("RESET SỐ DƯ"))
    }

    private fun album(tag: String, dark: Boolean, lang: AppLang = AppLang.VI) {
        val card = WalletCard(name = "Visa", currency = "EUR", type = "POSTPAID")
        val state = sample.copy(index = LedgerIndex(emptyList(), listOf(card), emptyList(), today),
            dueRules = mapOf(card.id to CardDueRule(20, 26)))
        val actions = CardActions({}, {}, {}, { _, _ -> }, {}, {}, {})
        show(dark, lang) {
            Box(Modifier.fillMaxSize().background(Ef.colors.canvas)) { CardScreen(state, card, today, actions) {} }
        }
        press(if (lang == AppLang.VI) "Tháng này" else "This month")
        shot("cycle-$tag")
        assertTrue(sees(if (lang == AppLang.VI) "Kỳ vừa chốt" else "Last statement"))
    }

    @Test fun dark() = album("dark", true)
    @Test fun light() = album("light", false)
    @Test fun english() = album("en", true, AppLang.EN)
    @Test @Config(qualifiers = "w360dp-h740dp-mdpi") fun narrow() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
        try { album("narrow", true) } finally { org.robolectric.RuntimeEnvironment.setFontScale(1f) }
    }
}
