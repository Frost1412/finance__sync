package vn.qltc.sokysu.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class FinanceTest {
    @Test
    fun localizedAmountsPreserveMinorUnits() {
        assertEquals(1250L, parseMoney("€12,50", "EUR"))
        assertEquals(123456L, parseMoney("1.234,56 EUR", "EUR"))
        assertEquals(123456L, parseMoney("1,234.56", "EUR"))
        assertEquals(12500L, parseMoney("12.500 ₫", "VND"))
        assertEquals(-123L, parseMoney("-0,123", "KWD"))
        assertThrows(IllegalArgumentException::class.java) { parseMoney("1,20", "VND") }
        assertThrows(IllegalArgumentException::class.java) { parseMoney("1,2.50", "EUR") }
    }

    @Test
    fun splitAllocatesEveryMinorUnitAcrossPeopleAndInvoices() {
        assertEquals(listOf(34L, 34L, 33L), equalShares(101, 3))
        assertEquals(listOf(2L, 1L, 2L), allocate(5, listOf(2, 2, 3)))
        assertEquals(listOf(0L, 0L), allocate(0, listOf(99, 2)))
        assertEquals(listOf(99L, 2L), allocate(101, listOf(99, 2)))
    }

    @Test
    fun prepaidBalancesUseOriginalChargesAndCountMirroredTopupsOnce() {
        val card = WalletCard(id = "card", name = "Ví", currency = "EUR", initial = 10000)
        val rows = listOf(
            entry("paid", 2500).copy(split = true, myShare = 900),
            entry("refund", 500, Kind.REFUND),
            entry("topup", 2500, Kind.TOPUP),
            entry("cancelled", 1700, Kind.VOID),
            entry("deleted", 3000).copy(deleted = true),
        )
        val topups = listOf(
            Topup("topup", card.id, rows[0].date, 2500, "EUR", ""),
            Topup("remote", card.id, rows[0].date, 1000, "EUR", ""),
            Topup("adjust", card.id, rows[0].date, -200, "EUR", "", adjustment = true),
        )
        assertEquals(11300L, balance(card, rows, topups))
        assertEquals(8800L, balance(card, rows.map { if (it.id == "topup") it.copy(kind = "VOID") else it }, topups))
    }

    @Test
    fun personalRefundsStayExactAcrossPartialRefundsAndCurrencies() {
        val paid = entry("paid", 100).copy(split = true, myShare = 33)
        val first = entry("a", 50, Kind.REFUND).copy(refundOf = paid.id)
        val second = entry("b", 50, Kind.REFUND).copy(refundOf = paid.id)
        val dollars = entry("usd", 200).copy(currency = "USD")
        val all = listOf(paid, first, second, dollars)
        assertEquals(mapOf("EUR" to 0L, "USD" to 200L), spending(all, own = true))
        assertEquals(mapOf("EUR" to -17L), spending(listOf(first), own = true, allEntries = all))
        assertEquals(mapOf("EUR" to -16L), spending(listOf(second), own = true, allEntries = all))
    }

    @Test
    fun walletAliasesMatchWithinCurrencyAndAvoidAmbiguousCards() {
        val imported = entry("wallet", 1290).copy(cardRaw = " REVOLUT Virtual ", cardId = "", cardName = UNKNOWN)
        val account = WalletCard(id = "eur", name = "Revolut", aliases = "Revolut Virtual", currency = "EUR")
        val dissimilarUnit = account.copy(id = "usd", currency = "USD")
        assertEquals(account, resolveCard(imported, listOf(account, dissimilarUnit)))
        assertNull(resolveCard(imported, listOf(account, account.copy(id = "duplicate"))))
        assertEquals(account, resolveCard(imported.copy(cardId = account.id), listOf(account, dissimilarUnit)))
    }

    @Test
    fun jsonRoundTripKeepsTombstonesAndNormalizesApplePay() {
        val imported = decodeEntry(JSONObject()
            .put("id", "apple").put("amount", "€12,50").put("date", "2026-12-24").put("time", "18:21")
            .put("merchant", "  REWE   City  ").put("card_raw", "Visa "))
        assertEquals("EUR", imported.currency)
        assertEquals(1250L, imported.amount)
        assertEquals("Siêu thị", imported.category)
        assertEquals("REWE City", imported.merchant)
        val tombstone = imported.copy(kind = "VOID", deleted = true)
        assertEquals(tombstone, decodeEntry(tombstone.json()).copy(revision = tombstone.revision))
    }

    private fun entry(id: String, amount: Long, kind: Kind = Kind.EXPENSE) = Entry(
        id = id, date = "2026-12-24", time = "12:00", amount = amount, currency = "EUR",
        merchant = "Merchant", cardId = "card", kind = kind.name,
    )
}
