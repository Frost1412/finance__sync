package vn.qltc.sokysu.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.qltc.sokysu.ui.enStrings
import vn.qltc.sokysu.ui.viStrings
import java.time.DayOfWeek
import java.time.LocalDate

class AnalysisTest {
    private val today = LocalDate.of(2026, 12, 24)

    @Test
    fun runningMonthIsComparedWithTheSameDaysOfTheMonthBefore() {
        val rows = listOf(
            entry("2026-11-01", 1000, "Chợ"), entry("2026-11-24", 500, "Chợ"), entry("2026-11-28", 9900, "Chợ"),
            entry("2026-12-02", 1800, "Chợ"), entry("2026-12-30", 7700, "Chợ"),
        )
        val running = analyze(rows, emptyList(), windowOf(DashboardRange.MONTH, today), "EUR", own = false)
        assertEquals(1500L, running.previousNet)
        assertEquals("Khoản ghi trước ngày chưa được tính", 1800L, running.net)
        assertEquals(24, running.pace.size)
        assertEquals(11400L, running.previousPace.last())

        val closed = windowOf(DashboardRange.MONTH, LocalDate.of(2026, 3, 31))
        assertEquals(LocalDate.of(2026, 2, 28), closed.previous.end)
        val leap = windowOf(DashboardRange.YEAR, LocalDate.of(2028, 2, 29))
        assertEquals(LocalDate.of(2027, 2, 28), leap.previous.end)
    }

    @Test
    fun comparisonStaysSilentWhenTheEarlierPeriodIsOnlyHalfRecorded() {
        val rows = listOf(entry("2026-11-15", 1000, "Chợ"), entry("2026-12-02", 4000, "Chợ"))
        val data = analyze(rows, emptyList(), windowOf(DashboardRange.MONTH, today), "EUR", own = false)
        assertNull(data.previousNet)
        assertNull(data.categories.single().previous)
        assertTrue(insights(data).none { "so với" in it.title })
    }

    @Test
    fun recurringNeedsSteadyRhythmAndPriceAndForgetsCancelledPlans() {
        val monthly = (0L..3L).map { entry(today.minusDays(6).minusMonths(it).toString(), if (it == 0L) 1499 else 1299, "Netflix #$it") }
        val groceries = (0L..8L).map { entry(today.minusDays(it * 7).toString(), 1500 + it * 400, "Lidl") }
        val cancelled = (3L..6L).map { entry(today.minusMonths(it).toString(), 990, "Spotify") }
        val found = recurring(spendingValues(monthly + groceries + cancelled, false), today).single()
        assertEquals(Cadence.MONTHLY, found.cadence)
        assertEquals(200L, found.increase)
        assertEquals(1499L * 12, found.yearly)
        assertEquals(today.minusDays(6).plusMonths(1), found.next)
    }

    @Test
    fun lookingBackAtAnOldMonthNeverAnnouncesUpcomingBills() {
        val rows = (0L..4L).map { entry(today.plusDays(3).minusMonths(it + 1).toString(), if (it == 0L) 1500 else 1200, "Netflix") }
        fun titles(offset: Int) = insights(analyze(rows, emptyList(), windowOf(DashboardRange.MONTH, today, offset), "EUR", false)).map { it.title }
        assertTrue(titles(0).containsAll(listOf("Netflix vừa tăng giá", "Sắp đến hạn: Netflix")))
        assertTrue(titles(-1).none { "Netflix" in it })
    }

    @Test
    fun incomeIsCountedForTheSameStretchAsSpending() {
        val rows = listOf(entry("2026-12-02", 4000, "Chợ"), entry("2026-12-05", 90_000, "Studio").copy(kind = "INCOME"),
            entry("2026-12-28", 5000, "Ghi trước").copy(kind = "INCOME"), entry("2026-11-05", 80_000, "Studio").copy(kind = "INCOME"))
        fun month(offset: Int) = analyze(rows, emptyList(), windowOf(DashboardRange.MONTH, today, offset), "EUR", own = true)
        assertEquals(90_000L to 4000L, month(0).income to month(0).net)
        assertEquals(80_000L, month(-1).income)
        assertTrue(month(0).recurring.isEmpty() && month(0).merchants.single().name == "Chợ")
    }

    private val rates = Exchange(listOf(Rate("EUR", "1", "VND", "27500", "2026-12-20")), "VND")

    @Test
    fun convertedAnalysisCountsEveryCurrencyThatHasARateAndNamesTheRest() {
        val card = WalletCard(id = "visa", name = "Visa", currency = "EUR")
        val rows = listOf(
            entry("2026-11-02", 100_000, "Chợ").copy(currency = "VND"), entry("2026-11-10", 700, "Kiosk").copy(currency = "USD"),
            entry("2026-11-05", 10_000, "Studio").copy(kind = "INCOME"),
            entry("2026-12-02", 200_000, "Chợ", "Ăn uống").copy(currency = "VND"),
            entry("2026-12-03", 1000, "Bar", "Ăn uống").copy(cardId = "", cardName = "visa"),
            entry("2026-12-04", 300, "Bar", "Ăn uống").copy(kind = "REFUND"),
            entry("2026-12-05", 20_000, "Studio").copy(kind = "INCOME"),
            entry("2026-12-06", 5_000, "Nạp tiền").copy(kind = "TOPUP"),
            entry("2026-12-07", 900, "Kiosk").copy(currency = "USD"), entry("2026-12-08", 400, "Kiosk").copy(currency = "USD", kind = "INCOME"),
        )
        fun month(unit: String, exchange: Exchange?) = analyze(rows, listOf(card), windowOf(DashboardRange.MONTH, today), unit, own = true, exchange)
        val all = month("VND", rates)
        assertTrue(all.converted)
        assertEquals(200_000L + 275_000 - 82_500, all.net)
        assertEquals(82_500L, all.refunds)
        assertEquals("Kỳ trước cũng quy đổi", 100_000L to 2_750_000L, all.previousNet to all.previousIncome)
        assertEquals(5_500_000L, all.income)
        assertEquals("Kỳ này và kỳ trước tính phần còn lại cùng một chiều", 5_107_500L to 2_650_000L, all.left to all.previousLeft)
        assertEquals("Nạp thẻ không quy đổi và không nằm trong tổng nào", mapOf("EUR" to 5_000L), all.topups)
        assertEquals(listOf(LeftOut("USD", spent = 900, income = 400, spentBefore = 700, incomeBefore = 0)), all.leftOut)
        assertEquals("Thẻ EUR vẫn được nhận ra sau khi quy đổi", 275_000L, all.charts.payments.single { it.card == card }.amount)
        assertEquals(475_000L, all.categories.single().amount)
        assertEquals("Biểu đồ cộng lại đúng tổng", all.net, all.charts.timeline.sumOf { it.amount })

        val euros = month("EUR", null)
        assertEquals(700L to 20_000L, euros.net to euros.income)
        assertTrue(!euros.converted && euros.leftOut.isEmpty())
        val none = month("VND", Exchange(report = "VND"))
        assertEquals("Chưa có tỷ giá thì chỉ còn đúng loại tiền báo cáo", 200_000L, none.net)
        assertEquals(listOf("EUR", "USD"), none.leftOut.map(LeftOut::currency))
        assertTrue(!none.converted)
        val notes = insights(all).map { it.title + it.detail }
        assertTrue(notes.any { '₫' in it })
        assertEquals("Mọi số tiền trong nhận xét đều mang dấu ≈", notes.map { note -> note.count { it == '₫' } }, notes.map { note -> note.count { it == '≈' } })
    }

    @Test
    fun previousIncomeIsKnownEvenBeforeTheFirstExpense() {
        val rows = listOf(entry("2026-11-01", 80_000, "Studio").copy(kind = "INCOME"), entry("2026-12-02", 4000, "Chợ"))
        val data = analyze(rows, emptyList(), windowOf(DashboardRange.MONTH, today), "EUR", own = true)
        assertNull(data.previousNet)
        assertEquals(80_000L, data.previousIncome)
        assertNull(analyze(rows.drop(1), emptyList(), windowOf(DashboardRange.MONTH, today), "EUR", own = true).previousIncome)
    }

    /** On the first days nearly all of the estimate is last month's habit, and a warning would be about money nobody has spent. */
    @Test
    fun theLimitIsNotJudgedBeforeTheMonthIsUnderWay() {
        fun on(day: Int): List<Insight> {
            val now = LocalDate.of(2027, 1, day)
            val rows = (0L..40L).map { entry(now.minusDays(it).toString(), 1000, "Quán $it") }
            val data = analyze(rows, emptyList(), windowOf(DashboardRange.MONTH, now), "EUR", own = false)
            assertEquals(day < 5, data.forecast!!.early)
            return insights(data, BudgetStatus(Goal("EUR", amount = 20_000), data.net, 1000, 31 - day, 500, day / 31f))
        }
        assertTrue(on(1).none { "hạn mức" in it.title } && on(4).none { "hạn mức" in it.title })
        assertTrue(on(5).any { "Có thể vượt hạn mức" in it.title })
    }

    @Test
    fun forecastAddsDueBillsAndIsNotStretchedByOneBigPurchase() {
        val daily = (1L..28L).map { entry(today.minusDays(it).toString(), 1000, "Quán $it") }
        val bill = (1L..3L).map { entry(LocalDate.of(2026, 12, 28).minusMonths(it).toString(), 3000, "Vodafone") }
        val sofa = entry(today.minusDays(5).toString(), 90_000, "IKEA")
        val data = analyze(daily + bill + sofa, emptyList(), windowOf(DashboardRange.MONTH, today), "EUR", own = false)
        val forecast = data.forecast!!
        assertEquals(23 * 1000L + 90_000, forecast.spent)
        assertEquals(3000L, forecast.bills)
        assertEquals("Trung vị tuần 7.000 × 7 ngày còn lại", 7000L, forecast.routine)
        assertEquals(4, forecast.weeks)
        assertTrue(forecast.low <= forecast.total && forecast.total < forecast.high)
        assertNull(analyze(daily.take(5), emptyList(), windowOf(DashboardRange.MONTH, today), "EUR", false).forecast)
    }

    @Test
    fun anomaliesNeedHistoryAndWeekdaysIgnoreThem() {
        val meals = (1L..56L).map { day ->
            val date = today.minusDays(day - 1)
            entry(date.toString(), if (date.dayOfWeek == DayOfWeek.SATURDAY) 3000 else 1000, "Quán", "Ăn uống")
        }
        val feast = entry(today.minusDays(2).toString(), 40_000, "Nhà hàng", "Ăn uống")
        val first = entry(today.minusDays(3).toString(), 50_000, "Tủ lạnh", "Mua sắm")
        val data = analyze(meals + feast + first, emptyList(), windowOf(DashboardRange.MONTH, today), "EUR", own = false)
        assertEquals(listOf(feast.id), data.anomalies.map { it.entry.id })
        assertEquals(1000L, data.anomalies.single().typical)
        assertEquals(3000L, data.weekdays[DayOfWeek.SATURDAY])
        assertEquals(1000L, data.weekdays[DayOfWeek.TUESDAY])
    }

    @Test
    fun sampleLedgerExercisesEveryAnalysisOnAnyDay() {
        for (offset in 0L..364L step 13) {
            val day = LocalDate.of(2026, 1, 1).plusDays(offset)
            val sample = sampleLedger(day)
            val view = overviewOf(sample.entries, sample.cards, sample.goals, sample.checks.map(DayCheck::date), day)
            assertNotNull(day.toString(), view.budget)
            assertEquals(6, view.streak.current)
            assertTrue(day.toString(), view.insights.isNotEmpty())
            assertEquals(listOf("EUR"), view.currencies)
            val data = analyze(sample.entries, sample.cards, windowOf(DashboardRange.MONTH, day), "EUR", own = true)
            assertTrue(day.toString(), data.recurring.map { it.name }.containsAll(listOf("Netflix", "Vodafone", "FitX")))
            val revolut = sample.cards.first()
            val left = balance(revolut, sample.entries.filter { resolveCard(it, sample.cards) == revolut }, emptyList())
            assertTrue("Số dư mẫu $left ngày $day", left > 0)
            assertEquals(2, reviews(sample.entries, sample.cards, sample.checks.map(DayCheck::date), day).size)
        }
    }

    @Test
    fun englishInsightsCarryTheSameNumbersWithoutVietnamese() {
        val day = LocalDate.of(2026, 12, 25)
        val sample = sampleLedger(day)
        val checks = sample.checks.map(DayCheck::date)
        // Merchant names belong to the user and stay as written.
        val entries = sample.entries.map { it.copy(merchant = if (it.merchant == "Phở Hà Nội") "Pho" else it.merchant) }
        val vi = overviewOf(entries, sample.cards, sample.goals, checks, day, viStrings).insights
        val en = overviewOf(entries, sample.cards, sample.goals, checks, day, enStrings).insights
        assertTrue(en.size >= 5)
        assertEquals(vi.map { it.tone to it.category }, en.map { it.tone to it.category })
        en.zip(vi).forEach { (english, vietnamese) ->
            val text = "${english.title} ${english.detail}"
            assertTrue(text, text.none { it in 'À'..'ỹ' && it !in "é" })
            fun amounts(insight: Insight) = Regex("[0-9.]+,[0-9]{2}").findAll(insight.title + insight.detail).map { it.value }.toSet()
            assertEquals(amounts(vietnamese), amounts(english))
        }
    }

    private var serial = 0
    private fun entry(date: String, amount: Long, merchant: String, category: String = "Khác") = Entry(
        id = "e${serial++}", date = date, time = "12:00", amount = amount, currency = "EUR",
        merchant = merchant, cardId = CASH, category = category,
    )
}
