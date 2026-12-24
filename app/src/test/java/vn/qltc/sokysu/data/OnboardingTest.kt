package vn.qltc.sokysu.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import vn.qltc.sokysu.data.GuideStep.CURRENCY
import vn.qltc.sokysu.data.GuideStep.DONE
import vn.qltc.sokysu.data.GuideStep.FIRST
import vn.qltc.sokysu.data.GuideStep.LANGUAGE
import vn.qltc.sokysu.data.GuideStep.LIMIT
import vn.qltc.sokysu.data.GuideStep.METHOD
import vn.qltc.sokysu.data.GuideStep.REMINDER
import vn.qltc.sokysu.data.GuideStep.WELCOME
import vn.qltc.sokysu.data.GuideStep.WISHES

class OnboardingTest {
    private val wishSets = (0 until (1 shl Wish.entries.size)).map { bits -> Wish.entries.filterTo(HashSet()) { bits shr it.ordinal and 1 == 1 } }

    private fun walk(start: Guide) = generateSequence(start) { it.next().takeIf { next -> next.step != it.step } }.toList()

    @Test
    fun wishesDecideWhichScreensFollow() {
        assertEquals(GuideStep.entries, Guide().steps)
        assertEquals(GuideStep.entries, Guide(wishes = setOf(Wish.LIMIT)).steps)
        assertEquals(GuideStep.entries - LIMIT, Guide(wishes = setOf(Wish.TRACK)).steps)
        assertEquals(GuideStep.entries - LIMIT - REMINDER, Guide(wishes = setOf(Wish.SPLIT, Wish.CARDS)).steps)
        assertEquals(GuideStep.entries, Guide(wishes = Wish.entries.toSet()).steps)
        assertEquals(listOf(LANGUAGE, WELCOME, WISHES, LIMIT, REMINDER, DONE), Guide(known = true).steps)
        assertEquals(listOf(LANGUAGE, WELCOME, WISHES, DONE), Guide(known = true, wishes = setOf(Wish.SPLIT)).steps)
    }

    @Test
    fun everyRouteReachesTheEndAndComesBackWithoutTheBarMovingTheWrongWay() {
        for (wishes in wishSets) for (known in listOf(false, true)) {
            // The wishes arrive on their own screen, as they do on the phone.
            val head = walk(Guide(known = known)).takeWhile { it.step <= WISHES }
            val route = head + walk(head.last().copy(wishes = wishes)).drop(1)
            assertEquals(route.first().copy(wishes = wishes).steps, route.map(Guide::step))
            assertEquals(DONE, route.last().step)
            assertEquals(0f, route.first().progress, 0f)
            assertEquals(1f, route.last().progress, 0f)
            assertTrue("$wishes $known", route.zipWithNext().all { (a, b) -> a.progress < b.progress })
            val back = generateSequence(route.last()) { it.back(logged = false) }.map(Guide::step).toList()
            assertEquals(route.map(Guide::step).reversed(), back)
        }
        assertEquals(DONE, Guide(DONE).next().step)
    }

    @Test
    fun backStopsAtTheStartAndSkipsAFirstEntryThatIsAlreadySaved() {
        assertNull(Guide().back(logged = false))
        assertEquals(FIRST, Guide(DONE).back(logged = false)?.step)
        assertEquals(REMINDER, Guide(DONE).back(logged = true)?.step)
        assertEquals(METHOD, Guide(DONE, setOf(Wish.CARDS)).back(logged = true)?.step)
    }

    @Test
    fun answersCountOnlyAfterTheirScreenWasLeftForward() {
        val typed = Guide(LIMIT, currency = "VND", limit = "5000000", reminder = "21:00")
        assertNull("Đang gõ dở mà bỏ qua thì không đặt hạn mức", typed.goal())
        assertEquals(Goal("VND", amount = 5_000_000), typed.typedGoal())
        assertEquals(Goal("VND", amount = 5_000_000), typed.next().goal())
        assertNull(typed.next().reminderTime())
        assertEquals(LocalTime.of(21, 0), typed.copy(step = FIRST).reminderTime())
        assertNull("Lùi lại rồi bỏ qua", typed.next().back(logged = false)?.goal())
        // Unticking the wish removes the screen, and its old answer with it.
        assertNull(typed.copy(step = DONE, wishes = setOf(Wish.SPLIT)).goal())
        assertNull(typed.copy(step = DONE, wishes = setOf(Wish.SPLIT)).reminderTime())
        assertNull(typed.copy(step = DONE, limit = "", reminder = "").goal())
        assertNull(typed.copy(step = DONE, limit = "", reminder = "").reminderTime())
    }

    @Test
    fun typedLimitsRespectTheDecimalsOfTheirCurrency() {
        fun goal(limit: String, currency: String) = Guide(DONE, currency = currency, limit = limit).goal()?.amount
        assertEquals(80_050L, goal("800,5", "EUR"))
        assertEquals(80_000L, goal("800,", "EUR"))
        assertNull(goal("0,00", "EUR"))
        assertNull(goal("0", "VND"))
        assertEquals(800_000L, goal("800", "KWD"))
        val euros = Guide(CURRENCY, currency = "EUR", limit = "800,50")
        assertEquals("", euros.withCurrency("VND").limit)
        assertEquals("800,50", euros.withCurrency("EUR").limit)
    }

    @Test
    fun onlyAnEmptyLedgerNeverSeenBeforeStartsTheGuide() {
        fun show(saved: Guide? = null, seen: Boolean = false, loaded: Boolean = true, logged: Boolean = false, used: Boolean = logged, linked: Boolean = false) =
            guideFor(saved, seen, loaded, logged, used, linked)?.step
        assertEquals(LANGUAGE, show())
        assertNull("Chưa nạp xong thì chưa quyết định", show(loaded = false))
        assertNull(show(saved = Guide(DONE, asked = true), loaded = false))
        assertNull(show(logged = true))
        assertNull("Chỉ có thẻ hoặc hạn mức cũng là đã dùng", show(used = true))
        assertNull(show(linked = true))
        assertNull(show(seen = true))
        // Unfinished guide: same screen again, unless the ledger filled up some other way meanwhile.
        assertEquals(LIMIT, show(saved = Guide(LIMIT)))
        assertNull(show(saved = Guide(LIMIT), logged = true))
        assertNull(show(saved = Guide(LIMIT), linked = true))
    }

    @Test
    fun theFirstEntryIsPartOfTheGuide() {
        fun show(saved: Guide, logged: Boolean, used: Boolean = logged) = guideFor(saved, seen = false, loaded = true, logged, used, linked = false)?.step
        assertEquals(FIRST, show(Guide(FIRST), logged = false))
        assertEquals("Thêm thẻ trong lúc ghi chưa phải là đã ghi", FIRST, show(Guide(FIRST), logged = false, used = true))
        assertEquals(DONE, show(Guide(FIRST), logged = true))
        assertEquals(DONE, show(Guide(DONE), logged = true))
        // Stepping back over it must not mistake that entry, or a card added on the way, for an older ledger.
        assertEquals(REMINDER, show(Guide(DONE).back(logged = true)!!, logged = true))
        assertEquals(METHOD, show(Guide(DONE).back(logged = true)!!.back(logged = true)!!, logged = true))
        assertEquals(REMINDER, show(Guide(FIRST).back(logged = false)!!, logged = false, used = true))
        assertEquals(DONE, show(Guide(DONE).back(logged = true)!!.next(), logged = true))
    }

    @Test
    fun openedFromSettingsItCoversALedgerInUse() {
        val asked = Guide(LIMIT, asked = true, known = true, currency = "EUR")
        assertEquals(asked, guideFor(asked, seen = true, loaded = true, logged = true, used = true, linked = true))
        assertNull(guideFor(null, seen = true, loaded = true, logged = true, used = true, linked = true))
    }

    @Test
    fun savedProgressSurvivesAndBrokenProgressStartsOver() {
        val guide = Guide(REMINDER, linkedSetOf(Wish.LIMIT, Wish.CARDS), "VND", "5000000", "ewallet", "21:00", asked = true, offered = true)
        assertEquals(guide, guideOf(guide.json()))
        assertEquals(Guide(), guideOf(Guide().json()))
        assertNull(guideOf(null))
        assertNull(guideOf(""))
        assertNull(guideOf("{}"))
        assertNull(guideOf(guide.json().replace("REMINDER", "GONE")))
        assertNull(guideOf(guide.json().replace("CARDS", "GONE")))
        assertNull(guideOf(guide.json().replace("VND", "???")))
        assertNull(guideOf(guide.json().replace("5000000", "5..0")))
        assertNull(guideOf(guide.json().replace("21:00", "25:00")))
        assertNull("Màn sau cần loại tiền", guideOf(Guide(LIMIT).json()))
        assertEquals("Màn không còn trong luồng", CURRENCY, guideOf(Guide(LIMIT, setOf(Wish.SPLIT), "EUR").json())?.step)
    }

    @Test
    fun closingSuggestionFollowsTheWishes() {
        fun move(vararg wishes: Wish, limited: Boolean = false) = Guide(DONE, wishes.toSet()).nextMove(limited)
        assertEquals(NextMove.CLOSE_DAY, move())
        assertEquals(NextMove.ANALYSIS, move(Wish.TRACK))
        assertEquals(NextMove.LIMIT, move(*Wish.entries.toTypedArray()))
        assertEquals(NextMove.CARD, move(*Wish.entries.toTypedArray(), limited = true))
        assertEquals(NextMove.SPLIT, move(Wish.TRACK, Wish.SPLIT))
        assertEquals(NextMove.CATEGORY_LIMIT, move(Wish.TRACK, Wish.LIMIT, limited = true))
    }

    @Test
    fun dailyFigureUsesTheWholeMonthAndStaysRound() {
        assertEquals(161_000L, perDay(5_000_000, LocalDate.of(2026, 12, 25)))
        assertEquals(178_000L, perDay(5_000_000, LocalDate.of(2026, 2, 1)))
        assertEquals(2_580L, perDay(80_000, LocalDate.of(2026, 1, 31)))
        assertEquals(0L, perDay(10, LocalDate.of(2026, 1, 31)))
        assertEquals(999L, roughly(999))
        assertEquals(1_000L, roughly(1_009))
    }

    @Test
    fun chosenCurrencyLeadsOnlyUntilTheLedgerSpeaksForItself() {
        val today = LocalDate.of(2026, 12, 22)
        val entry = Entry(date = "2026-12-22", time = "09:00", amount = 100, currency = "EUR", merchant = "Café")
        fun view(entries: List<Entry> = emptyList(), goals: List<Goal> = emptyList()) = overviewOf(entries, emptyList(), goals, emptyList(), today)
        assertEquals("JPY", view().startingIn("JPY").currency)
        assertEquals(view().currency, view().startingIn(null).currency)
        assertEquals("EUR", view(listOf(entry)).startingIn("JPY").currency)
        assertEquals("USD", view(goals = listOf(Goal("USD", amount = 100))).startingIn("JPY").currency)
        assertFalse(view(listOf(entry)).currencies.isEmpty())
    }
}
