package vn.qltc.sokysu.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DashboardTest {
    @Test
    fun calendarHandlesCrossMonthWeeksAndLeapYearBoundaries() {
        val week = dashboardPeriods(LocalDate.of(2028, 3, 2), DashboardRange.WEEK)
        assertEquals(listOf(25, 26, 27, 28, 29, 1, 2), week.map { it.start.dayOfMonth })
        val feb = dashboardPeriods(LocalDate.of(2028, 2, 1), DashboardRange.MONTH)
        assertEquals((1..29).toList(), feb.map { it.start.dayOfMonth })
        val year = dashboardPeriods(LocalDate.of(2028, 5, 1), DashboardRange.YEAR)
        assertEquals(12, year.size)
        assertEquals(LocalDate.of(2028, 2, 29), year[1].end)
    }

    @Test
    fun trendsCountRefundsWhileBreakdownsSeparateCurrenciesAndPaymentMethods() {
        val card = WalletCard(id = "card", name = "Ví xanh", aliases = "Ví Apple", currency = "EUR")
        val entries = listOf(
            Entry(id = "old", date = "2026-12-10", time = "10:00", amount = 1000, currency = "EUR",
                merchant = "Chợ", cardId = CASH, myShare = 400),
            Entry(id = "refund", date = "2026-12-23", time = "10:00", amount = 500, currency = "EUR",
                merchant = "Chợ", kind = "REFUND", refundOf = "old"),
            Entry(id = "meal", date = "2026-12-24", time = "10:00", amount = 3000, currency = "EUR",
                merchant = "Café", cardRaw = "VÍ APPLE", category = "Ăn uống", myShare = 1100),
            Entry(id = "tickets", date = "2026-12-24", time = "10:00", amount = 900, currency = "EUR",
                merchant = "Vé tàu", cardId = CASH, category = "Di chuyển"),
            Entry(id = "foreign", date = "2026-12-24", time = "10:00", amount = 250, currency = "USD",
                merchant = "Café", cardId = CASH),
            Entry(id = "topup", date = "2026-12-24", time = "10:00", amount = 3000, currency = "EUR",
                merchant = "Nạp tiền", cardId = card.id, kind = "TOPUP"),
        )
        val periods = dashboardPeriods(LocalDate.of(2026, 12, 24), DashboardRange.WEEK)
        val chart = dashboardCharts(spendingValues(entries, own = true), listOf(card), periods, "EUR")

        assertEquals(1800L, chart.net)
        assertEquals(2000L, chart.expenses)
        assertEquals(-200L, chart.timeline[5].amount)
        assertEquals(2, chart.timeline.last().count)
        assertEquals(listOf(CategorySpending("Ăn uống", 1100), CategorySpending("Di chuyển", 900)), chart.categories)
        assertEquals(listOf("Ví xanh" to 1100L, "Tiền mặt" to 900L), chart.payments.map { it.label to it.amount })
    }
}
