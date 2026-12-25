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

    private val rates = Exchange(listOf(Rate("USD", "1", "EUR", "0.9", "2026-12-20")))

    @Test
    fun aLimitCountsOtherCurrenciesOnlyOnceEveryOneOfThemHasARate() {
        val day = LocalDate.of(2026, 12, 22)
        val dollars = entry("2026-12-22", 1000, "Bar").copy(currency = "USD", split = true, myShare = 500)
        val yen = entry("2026-12-06", 3000, "Ramen").copy(currency = "JPY")
        val rows = listOf(entry("2026-12-05", 9000, "Chợ"), dollars, entry("2026-11-05", 9000, "Cũ").copy(currency = "GBP"))
        fun status(rows: List<Entry>, exchange: Exchange) = budgetStatus(Goal("EUR", amount = 20_000), spendingValues(rows, own = true), day, exchange)

        val full = status(rows, rates)
        assertEquals("Chỉ phần mình chi được quy đổi", 9000L + 450, full.spent)
        assertEquals(450L to 450L, full.converted to full.spentToday)
        assertEquals(mapOf("USD" to 500L), full.foreign)
        assertTrue("Bảng Anh của tháng trước không cản tháng này", full.approx && full.unpriced.isEmpty())

        val partly = status(rows + yen, rates)
        assertEquals("Thiếu một tỷ giá thì không cộng nửa vời", 9000L to 0L, partly.spent to partly.converted)
        assertEquals(listOf("JPY"), partly.unpriced)
        assertEquals(mapOf("USD" to 500L, "JPY" to 3000L), partly.foreign)
        assertFalse(partly.approx)
    }

    @Test
    fun moneyIsWatchedByOneLimitOnly() {
        val euro = Goal("EUR", amount = 1)
        val dollar = Goal("USD", amount = 1)
        val food = Goal("EUR", "Ăn uống", 1)
        val goals = listOf(euro, dollar, food)
        assertTrue(watches(euro, goals, "EUR", "GBP"))
        assertFalse("Đô la có hạn mức riêng", watches(euro, goals, "EUR", "USD"))
        assertFalse(watches(dollar, goals, "EUR", "GBP"))
        assertTrue("Hạn mức danh mục không có đối thủ nào", watches(food, goals, "EUR", "USD"))
        assertTrue("Hạn mức duy nhất tính cả loại tiền báo cáo", watches(dollar, listOf(dollar), "VND", "VND"))
    }

    @Test
    fun theFirstScreenFollowsTheReportCurrencyAndNamesTheRest() {
        val day = LocalDate.of(2026, 12, 22)
        val rows = listOf(
            entry("2026-12-05", 9000, "Chợ"), entry("2026-12-22", 100, "Chợ"), entry("2026-12-22", 1000, "Bar").copy(currency = "USD"),
            entry("2026-12-01", 500, "Lương").copy(currency = "USD", kind = "INCOME"),
        )
        fun view(exchange: Exchange, vararg goals: Goal) = overviewOf(rows, emptyList(), goals.toList(), emptyList(), day, exchange = exchange)
        val plain = view(Exchange())
        assertEquals(Triple("EUR", 100L, 9100L), Triple(plain.currency, plain.spentToday, plain.spentMonth))
        assertEquals(OtherSpending(mapOf("USD" to 1000L), mapOf("USD" to 1000L), converted = null), plain.others)
        assertEquals(900L, view(rates).others.converted)
        val chosen = view(rates.copy(report = "USD"))
        assertEquals(Triple("USD", 1000L, 1000L), Triple(chosen.currency, chosen.spentToday, chosen.spentMonth))
        assertEquals(mapOf("EUR" to 9100L), chosen.others.month)
        assertEquals(10_000L, view(rates, Goal("EUR", amount = 50_000)).budget!!.spent)
        val separate = view(rates, Goal("EUR", amount = 50_000), Goal("USD", amount = 5000))
        assertEquals(9100L to 1000L, separate.budget!!.spent to separate.otherBudgets.single().spent)
    }

    @Test
    fun theFirstMonthOnlyGetsItsShareOfTheDaysLeft() {
        val goal = Goal("VND", amount = 5_000_000)
        val day = LocalDate.of(2026, 12, 25)
        fun view(rows: List<Entry>, today: LocalDate = day) = overviewOf(rows, emptyList(), listOf(goal), emptyList(), today).budget!!
        fun spent(date: String, amount: Long) = entry(date, amount, "Chợ").copy(currency = "VND")

        val fresh = view(listOf(spent("2026-12-25", 45_000)))
        assertEquals("7 trong 31 ngày", 1_129_032L, fresh.limit)
        assertEquals(day, fresh.since)
        assertEquals(161_290L, fresh.allowance)
        assertEquals(161_290L - 45_000, fresh.leftToday)
        assertEquals(1f / 7, fresh.elapsed, .001f)

        val later = view(listOf(spent("2026-12-25", 45_000)), LocalDate.of(2026, 12, 31))
        assertEquals("Hạn mức không trôi theo ngày", fresh.limit, later.limit)
        assertEquals(fresh.limit - 45_000, later.allowance)
        assertEquals(1f, later.elapsed, .001f)

        assertEquals("Ghi bù khoản cũ hơn thì tính từ ngày đó", 5_000_000L * 12 / 31, view(listOf(spent("2026-12-25", 1), spent("2026-12-20", 1))).limit)
        for (known in listOf("2026-12-01", "2026-11-30")) view(listOf(spent(known, 1), spent("2026-12-25", 1))).run {
            assertEquals(5_000_000L, limit)
            assertNull(since)
        }
        val next = view(listOf(spent("2026-12-25", 45_000)), LocalDate.of(2027, 1, 2))
        assertEquals("Tháng sau tính đủ", 5_000_000L to null, next.limit to next.since)
        assertEquals("Khoản ghi trước ngày không kéo mốc lên", 5_000_000L * 7 / 31, view(listOf(spent("2026-12-28", 1))).limit)
        assertEquals(1L, budgetStatus(Goal("VND", amount = 1), emptyList(), day, start = day).limit)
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
        fun levels(usual: Long) = listOf(5, 10, 20).map { lessThanUsual(usual, it) }
        assertEquals(listOf(58_000L, 55_000L, 49_000L), levels(61_234))
        assertEquals(listOf(8_000_000L, 7_600_000L, 6_700_000L), levels(8_412_345))
        assertTrue(levels(120).all { it in 1..120 })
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
