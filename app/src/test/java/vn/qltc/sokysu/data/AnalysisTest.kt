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
