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
}
