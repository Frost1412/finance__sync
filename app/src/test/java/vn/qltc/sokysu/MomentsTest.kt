package vn.qltc.sokysu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.khoi.AppShots
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.LedgerTheme
import vn.qltc.sokysu.ui.stringsFor

/** Money that visibly leaves, the flame that catches and the opening: what they show, when, and that they end. */
abstract class MomentsShots(private val name: String) : AppShots() {
    protected fun finds(text: String) = nodes(merged = false).any { text in it.words().replace('\u00a0', ' ') }

    private fun spend(model: LedgerModel, amount: Long) = runBlocking {
        val card = model.snapshot.value.cards.first { it.name == "Revolut" }
        val day = model.today.value.toString()
        model.edit { save(Entry(date = day, time = "20:15", amount = amount, currency = "EUR", merchant = "Bäckerei Junge", category = "Ăn uống", cardId = card.id, cardName = card.name), false) }
    }

    @Test fun moneyLeavesBeforeYourEyes() {
        val model = showApp()
        press("Thẻ")
        val before = model.snapshot.value.let { it.index.book(it.cards.first { card -> card.name == "Revolut" }).figure }
        spend(model, 1_205)
        await { model.snapshot.value.let { it.index.book(it.cards.first { card -> card.name == "Revolut" }).figure } == before - 1_205 }
        shot("$name-1-sau")
        // Spent while another page was open: the card still counts down from what was last seen on it.
        press("Phân tích")
        spend(model, 5_000)
        await { model.snapshot.value.let { it.index.book(it.cards.first { card -> card.name == "Revolut" }).figure } == before - 6_205 }
        openCards()
        for (step in 1..5) { settle(210); shot("$name-1-the-$step") }
        settle(1_500)
        shot("$name-1-het")
        press("Hôm nay")
        for (step in 1..4) { settle(210); shot("$name-2-hom-nay-$step") }
    }

    private fun openCards() {
        nodes().last { SemanticsActions.OnClick in it.config && it.words() == "Thẻ" }.config[SemanticsActions.OnClick].action!!()
        settle(260)
    }

    @Test fun theFlameCatches() {
        val model = showApp()
        val days = model.overview.value!!.streak.current
        press("Chốt sổ hôm nay")
        repeat(4) { if (finds("Để sau")) press("Để sau") }
        shot("$name-3-xac-nhan")
        confirm()
        await0 { model.overview.value!!.streak.current == days + 1 }
        shot("$name-3-lua-0")
        await0 { finds("${days + 1} ngày liên tiếp") || finds("Cột mốc") }
        for (step in 1..6) { shot("$name-3-lua-$step"); settle(170) }
        settle(1_600)
        shot("$name-3-lua-het")
        assertTrue(finds("${days + 1} ngày liên tiếp"))
        press("Xong")
        for (step in 1..3) { settle(120); shot("$name-4-ve-$step") }
    }

    private fun confirm() {
        soon({ missing("chốt sổ") }) { nodes().lastOrNull { SemanticsActions.OnClick in it.config && "chốt sổ" in it.words() } }.config[SemanticsActions.OnClick].action!!()
    }

    /** Waits for other threads without letting the clock of the screen run on for long. */
    protected fun await0(ready: () -> Boolean) {
        repeat(500) { if (ready()) return settle(48); settle(16); Thread.sleep(10) }
        error("Chờ quá lâu")
    }

    @Test fun theOpeningPlaysOnceAndLetsYouIn() {
        val model = LedgerModel(app)
        model.setLanguage(AppLang.VI)
        runBlocking { model.showDemo() }
        model.opening = true
        // Behind the lock nothing is played.
        model.inSight = false
        show { Whole(model) }
        settle(2_000)
        assertTrue(model.opening)
        model.inSight = true
        for (step in 1..9) { settle(176); shot("$name-0-mo-app-$step") }
        await { !model.opening }
        shot("$name-0-mo-app-xong")
        assertTrue(finds("Hôm nay"))
    }

    /** Otherwise the logo would jump where the picture of Android hands over to the app. */
    @Test fun theLogoStartsAndEndsWhole() = repeat(3) { bar ->
        for (time in listOf(0f, 1f)) assertEquals(1f, column(time, bar), .001f)
    }

    @Test fun aTapSkipsTheOpening() {
        lateinit var opening: Opening
        var done by mutableStateOf(false)
        show {
            opening = rememberOpening(seen = true, ready = false) { done = true }
            Screen(opening, DayPart.NOON)
        }
        settle(100)
        assertFalse(done)
        opening.hurried = true
        settle(600)
        assertTrue(done)
    }

    @Test fun everyPartOfTheDayHasItsSky() = DayPart.entries.forEach { part ->
        lateinit var opening: Opening
        show { opening = rememberOpening(seen = true, ready = false) {}; Screen(opening, part) }
        settle(900)
        shot("$name-0-${part.name.lowercase()}")
    }

    @Test @Config(qualifiers = "w320dp-h568dp-xhdpi") fun theOpeningFitsASmallScreen() {
        lateinit var opening: Opening
        show { opening = rememberOpening(seen = true, ready = false) {}; Screen(opening, DayPart.AFTERNOON) }
        settle(1_300)
        shot("$name-0-nho")
    }

    @Composable protected abstract fun Screen(opening: Opening, part: DayPart)
}

class ClassicMomentsTest : MomentsShots("mc") {
    @Composable override fun Look(dark: Boolean, lang: AppLang, content: @Composable () -> Unit) = LedgerTheme(content)
    @Composable override fun Whole(model: LedgerModel) = vn.qltc.sokysu.ui.LedgerApp(model)
    @Composable override fun Screen(opening: Opening, part: DayPart) = vn.qltc.sokysu.ui.OpeningScreen(opening, part, stringsFor(AppLang.VI), 6)
}

class BlockMomentsTest : MomentsShots("mk") {
    @Composable override fun Screen(opening: Opening, part: DayPart) = vn.qltc.sokysu.khoi.OpeningScreen(opening, part, stringsFor(AppLang.VI), 6)
}

class RollingTest : AppShots() {
    @Test fun aFigureCountsOnFromWhatWasSeenLast() {
        val moments = Moments()
        var value by mutableIntStateOf(100)
        var shown by mutableStateOf(true)
        var now = 0L
        show { CompositionLocalProvider(LocalMoments provides moments) { if (shown) { val r = rememberRolling("a", value.toLong()); now = r.rounded(); Column(Modifier.padding(4.dp)) { Box(Modifier) } } } }
        assertEquals(100, now)
        // Covered by a form: the old figure stays until it can be seen to change.
        moments.covered = true
        value = 60
        settle(2_000)
        assertEquals(100, now)
        moments.covered = false
        // The pause before it starts is measured by the clock on the wall.
        await { now < 100 }
        assertTrue("$now", now in 61..99)
        settle(2_600)
        assertEquals(60, now)
        // Away from the page, and back.
        shown = false
        settle(100)
        value = 20
        shown = true
        settle(48)
        assertEquals(60, now)
        await { now < 60 }
        settle(2_000)
        assertEquals(20, now)
    }

    @Test fun theDayIsDividedWithoutGaps() {
        assertEquals(DayPart.NIGHT, DayPart.at(LocalTime.of(23, 0)))
        assertEquals(DayPart.NIGHT, DayPart.at(LocalTime.of(4, 59)))
        assertEquals(DayPart.MORNING, DayPart.at(LocalTime.of(5, 0)))
        assertEquals(DayPart.NOON, DayPart.at(LocalTime.NOON))
        assertEquals(DayPart.AFTERNOON, DayPart.at(LocalTime.of(17, 59)))
        assertEquals(DayPart.EVENING, DayPart.at(LocalTime.of(18, 0)))
    }
}
