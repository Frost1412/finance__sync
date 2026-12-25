package vn.qltc.sokysu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class CardResetTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val opened = mutableListOf<LedgerDatabase>()

    private fun memory() = Repository(
        Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java).allowMainThreadQueries().build().also { opened += it },
    )

    @After
    fun close() = opened.forEach(LedgerDatabase::close)

    @Test
    fun clampsShortMonthResetDatesAndTracksDueState() {
        assertEquals(LocalDate.of(2026, 2, 28), cycleDateFor(LocalDate.of(2026, 2, 28), 31))
        assertEquals(LocalDate.of(2026, 1, 31), cycleDateFor(LocalDate.of(2026, 2, 10), 31))
        assertEquals(LocalDate.of(2028, 2, 29), cycleDateFor(LocalDate.of(2028, 2, 29), 31))
        assertEquals(LocalDate.of(2026, 12, 25), cycleDateFor(LocalDate.of(2026, 12, 27), 25))
        assertEquals(LocalDate.of(2027, 1, 25), nextResetDate(LocalDate.of(2026, 12, 25), 25))

        val rule = CardResetRule(day = 25, auto = true, lastReset = "2026-11-25")
        assertFalse(isResetDue(rule, LocalDate.of(2026, 12, 24)))
        assertTrue(isResetDue(rule, LocalDate.of(2026, 12, 25)))
        assertTrue(isResetDue(rule, LocalDate.of(2026, 12, 27)))
        assertEquals(rule, decodeResetRule(encodeResetRule(rule)))
    }

    @Test
    fun manualAndAutoResetRestoreVndBalanceAfterEuroSpending() = runBlocking {
        val repo = memory()
        val card = WalletCard(id = "c-vnd", name = "Vietinbank", currency = "VND", initial = 54_000_000L)
        repo.saveCard(card)
        repo.saveRate(Rate("VND", "27789", "EUR", "1", "2026-12-25"))
        repo.save(Entry(id = "e1", date = "2026-12-25", time = "10:00", amount = 5000, currency = "EUR", merchant = "LIDL", cardId = card.id), cardUpdated = true)
        val rates = Exchange(repo.dao.allRates())
        val spent = balance(card, repo.dao.allEntries(), repo.dao.allTopups(), rates)
        assertEquals(54_000_000L - 1_389_450L, spent)

        // Manual reset restores exact 54.000.000 VND while keeping the EUR entry intact.
        repo.resetCard(card.id, LocalDate.of(2026, 12, 25))
        assertEquals(54_000_000L, balance(card, repo.dao.allEntries(), repo.dao.allTopups(), rates))
        assertEquals(1, repo.dao.allEntries().size)

        // Auto reset triggers only after the next cycle day.
        repo.saveCardReset(card.id, day = 25, auto = true, today = LocalDate.of(2026, 12, 25))
        repo.save(Entry(id = "e2", date = "2026-12-26", time = "12:00", amount = 1000, currency = "EUR", merchant = "Cafe", cardId = card.id), cardUpdated = true)
        repo.autoResetDueCards(LocalDate.of(2027, 1, 24))
        assertEquals(54_000_000L - 277_890L, balance(card, repo.dao.allEntries(), repo.dao.allTopups(), rates))
        repo.autoResetDueCards(LocalDate.of(2027, 1, 25))
        assertEquals(54_000_000L, balance(card, repo.dao.allEntries(), repo.dao.allTopups(), rates))
    }

    private fun day(text: String) = LocalDate.parse(text)
    private suspend fun Repository.left() = dao.allCards().let { cards ->
        balance(dao.card("c")!!, dao.allEntries().filter { resolveCard(it, cards)?.id == "c" }, dao.allTopups(), Exchange(dao.allRates()))
    }
    private suspend fun Repository.rate(vnd: String) = saveRate(Rate("VND", vnd, "EUR", "1", "2026-12-25"))
    private suspend fun Repository.spend(id: String, date: String, cents: Long) =
        save(Entry(id = id, date = date, time = "10:00", amount = cents, currency = "EUR", merchant = "X", cardId = "c"), cardUpdated = true)

    private fun euroOnVndCard(): Repository = memory().also {
        runBlocking {
            it.saveCard(WalletCard(id = "c", name = "V", currency = "VND", initial = 54_000_000L))
            it.rate("27789")
        }
    }

    @Test
    fun newRatesNeverMoveTheBalanceOfOldEntries() = runBlocking {
        val repo = euroOnVndCard()
        repo.spend("a", "2026-12-01", 100_000)
        assertEquals(26_211_000L, repo.left())
        repo.rate("28100")
        assertEquals(26_211_000L, repo.left())
        repo.spend("b", "2026-12-02", 10_000)
        assertEquals("Khoản mới theo tỷ giá mới", 26_211_000L - 2_810_000L, repo.left())
        repo.refund("a", 50_000, "2026-12-03", "09:00")
        assertEquals("Hoàn tiền theo tỷ giá lúc mua", 26_211_000L - 2_810_000L + 13_894_500L, repo.left())
        repo.save(repo.dao.entry("b")!!.copy(amount = 20_000))
        assertEquals("Sửa số tiền giữ tỷ giá lúc ghi", 26_211_000L - 5_620_000L + 13_894_500L, repo.left())
        repo.resetCard("c", day("2026-12-25"))
        repo.rate("30000")
        assertEquals(54_000_000L, repo.left())
    }

    @Test
    fun entriesWaitForTheirFirstRateOrCard() = runBlocking {
        val repo = memory()
        repo.saveCard(WalletCard(id = "c", name = "V", currency = "VND", initial = 1_000_000L))
        repo.spend("a", "2026-12-01", 1000)
        repo.save(Entry(id = "b", date = "2026-12-01", time = "10:00", amount = 1000, currency = "EUR", merchant = "Y", cardRaw = "Visa 42"))
        assertEquals(1_000_000L, repo.left())
        repo.rate("27000")
        assertEquals(730_000L, repo.left())
        repo.rate("28000")
        repo.assign("b", "c")
        assertEquals(730_000L - 280_000L, repo.left())
    }

    @Test
    fun automaticResetCountsFromTheCycleDayNotFromTheDayTheAppOpens() = runBlocking {
        val repo = euroOnVndCard()
        repo.saveCardReset("c", 25, auto = true, today = day("2026-11-25"))
        repo.spend("before", "2026-12-24", 10_000)
        repo.spend("after", "2026-12-26", 10_000)
        repo.autoResetDueCards(day("2026-12-27"))
        assertEquals(54_000_000L - 2_778_900L, repo.left())
        repo.spend("late", "2026-12-23", 10_000)
        assertEquals("Khoản kỳ cũ về muộn không trừ vào kỳ mới", 54_000_000L - 2_778_900L, repo.left())
        val rows = repo.dao.allTopups()
        repo.autoResetDueCards(day("2026-12-28"))
        assertEquals(rows, repo.dao.allTopups())
        assertEquals("2026-12-25", decodeResetRule(repo.dao.preferenceValue(resetPrefKey("c")))!!.lastReset)
    }

    @Test
    fun resetByHandKeepsCountingTheRestOfTheDay() = runBlocking {
        val repo = euroOnVndCard()
        val today = day("2026-12-25")
        repo.spend("a", "2026-12-25", 10_000)
        repo.recordTopupOn("2026-12-25")
        repo.resetCard("c", today)
        assertEquals(54_000_000L, repo.left())
        repo.spend("b", "2026-12-25", 1_000)
        assertEquals(54_000_000L - 277_890L, repo.left())
        repo.resetCard("c", today)
        assertEquals(54_000_000L, repo.left())
        assertEquals("Reset lại trong ngày thay dòng cũ", 1, repo.dao.allTopups().count { it.isReset })
    }

    private suspend fun Repository.recordTopupOn(date: String) = save(
        Entry(id = "top", date = date, time = "11:00", amount = 500_000, currency = "VND", merchant = "Nạp", cardId = "c", kind = Kind.TOPUP.name), cardUpdated = true,
    )

    @Test
    fun aCardThatWasOnlyResetCanStillBeDeleted() = runBlocking {
        val repo = euroOnVndCard()
        repo.resetCard("c", day("2026-12-25"))
        repo.deleteCard("c")
        assertTrue(repo.dao.allCards().isEmpty())
        assertTrue(repo.dao.allTopups().single().voided)
    }
}
