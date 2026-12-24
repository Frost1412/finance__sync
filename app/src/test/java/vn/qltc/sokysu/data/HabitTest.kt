package vn.qltc.sokysu.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitTest {
    private val today = LocalDate.of(2026, 3, 1)

    @Test
    fun streakSurvivesUntilTheDayIsOverAndCrossesMonths() {
        val days = listOf("2026-02-26", "2026-02-27", "2026-02-28")
        val open = streak(days, today)
        assertEquals(3, open.current)
        assertFalse(open.closedToday)
        assertEquals(7, open.milestone)
        assertEquals(4, streak(days + "2026-03-01", today).current)
        assertEquals(0, streak(days, today.plusDays(1)).current)
        assertEquals(3, streak(days, today.plusDays(1)).best)
    }

    @Test
    fun missedYesterdayCanBeRepairedOnlyWhenThereIsAStreakToSave() {
        assertTrue(streak(listOf("2026-02-27"), today).canRepairYesterday)
        assertFalse(streak(emptyList(), today).canRepairYesterday)
        assertFalse(streak(listOf("2026-02-28"), today).canRepairYesterday)
        assertFalse(streak(listOf("2026-03-01"), today).canRepairYesterday)
    }

    @Test
    fun dailyAllowanceSpreadsWhatIsLeftAndCountsOnlyTheOwnShare() {
        val day = LocalDate.of(2026, 12, 22)
        val rows = listOf(
            entry("2026-12-05", 9000, "Chợ").copy(split = true, myShare = 3000),
            entry("2026-12-22", 500, "Café"),
            entry("2026-12-23", 9999, "Ghi trước"),
            entry("2026-11-30", 9999, "Tháng trước"),
        )
        val status = budgetStatus(Goal("EUR", amount = 13_000), spendingValues(rows, own = true), day)
        assertEquals(3500L, status.spent)
        assertEquals(10, status.daysLeft)
        assertEquals(1000L, status.allowance)
        assertEquals(500L, status.leftToday)
        val broke = budgetStatus(Goal("EUR", amount = 2000), spendingValues(rows, own = true), day)
        assertTrue(broke.over)
        assertEquals(0L, broke.allowance)
        assertEquals(0L, budgetStatus(Goal("USD", amount = 2000), spendingValues(rows, true), day).spent)
    }

    @Test
    fun aLimitInAnotherCurrencyStaysVisible() {
        val day = LocalDate.of(2026, 12, 22)
        val rows = listOf(entry("2026-12-05", 9000, "Chợ"), entry("2026-12-06", 700, "Chợ").copy(currency = "USD"), entry("2026-12-07", 100, "Chợ"))
        val view = overviewOf(rows, emptyList(), listOf(Goal("USD", amount = 1000)), emptyList(), day)
        assertEquals("EUR", view.currency)
        assertNull(view.budget)
        assertEquals(700L, view.otherBudgets.single().spent)
    }

    @Test
    fun usualMonthSkipsPartialMonths() {
        val values = spendingValues(listOf(
            entry("2026-10-20", 700, "Chợ"), entry("2026-11-10", 4000, "Chợ"), entry("2026-12-10", 6000, "Chợ"),
        ), own = false)
        assertEquals(5000L, usualMonth(values, "EUR", "", LocalDate.of(2027, 1, 10)))
        assertNull(usualMonth(values, "EUR", "", LocalDate.of(2026, 11, 10)))
        assertNull(usualMonth(values, "USD", "", LocalDate.of(2027, 1, 10)))
    }

    @Test
    fun challengeLevelsAreRoundAndBelowTheUsualMonth() {
        assertEquals(listOf(58_000L, 55_000L, 48_000L), challenges(61_234, "EUR"))
        assertEquals(listOf(7_900_000L, 7_500_000L, 6_700_000L), challenges(8_412_345, "VND"))
        assertTrue(challenges(120, "EUR").all { it in 1..120 })
    }

    @Test
    fun closingTheDayAsksOnlyWhatIsOpenSinceTheLastClose() {
        val card = WalletCard(id = "visa", name = "Visa", currency = "EUR")
        val rows = listOf(
            entry("2026-02-27", 100, "Đã chốt"),
            entry("2026-02-28", 100, "Hôm qua"),
            entry("2026-03-01", 100, "Rõ ràng").copy(category = "Ăn uống"),
            entry("2026-03-01", 100, "Wallet").copy(category = "Ăn uống", cardId = "", cardName = UNKNOWN, cardRaw = "Visa 1234"),
        )
        val open = reviews(rows, listOf(card), listOf("2026-02-27"), today)
        assertEquals(listOf("Hôm qua" to Question.CATEGORY, "Wallet" to Question.CARD), open.map { it.entry.merchant to it.question })
        assertEquals("Không hỏi thẻ khi chưa có thẻ nào", 1, reviews(rows, emptyList(), listOf("2026-02-27"), today).size)
        assertEquals("Sổ chưa chốt lần nào chỉ hỏi hôm nay", 1, reviews(rows, listOf(card), emptyList(), today).size)
    }

    @Test
    fun suggestionsFollowTheUserBeforeKeywords() {
        val rows = listOf(entry("2026-02-01", 100, "Shell 0412").copy(category = "Ăn uống"))
        assertEquals("Ăn uống", suggestCategory("SHELL 77", rows))
        assertEquals("Di chuyển", suggestCategory("Shell 77", emptyList()))
        assertEquals(OTHER, suggestCategory("  ", rows))
    }

    @Test
    fun incomeStaysOutOfBudgetsReviewsAndExpenseSuggestions() {
        val pay = entry("2026-03-01", 90_000, "Studio").copy(kind = "INCOME", category = OTHER)
        val rows = listOf(pay, entry("2026-03-01", 500, "Quán").copy(category = "Ăn uống"))
        assertEquals(500L, budgetStatus(Goal("EUR", amount = 1000), spendingValues(rows, true), today).spent)
        assertTrue(reviews(rows, emptyList(), emptyList(), today).isEmpty())
        assertEquals(OTHER, suggestCategory("Studio", rows))
        assertTrue(frequentEntries(rows + pay.copy(id = "again"), today).isEmpty())
        assertEquals("Lương", suggestIncomeCategory("", emptyList()))
        val gift = pay.copy(id = "gift", merchant = "Mẹ", category = "Được tặng", date = "2026-02-01")
        assertEquals("Được tặng", suggestIncomeCategory("mẹ", rows + gift))
    }

    private var serial = 0
    private fun entry(date: String, amount: Long, merchant: String) = Entry(
        id = "h${serial++}", date = date, time = "12:00", amount = amount, currency = "EUR", merchant = merchant, cardId = CASH,
    )
}
