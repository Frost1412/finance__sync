package vn.qltc.sokysu.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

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
    fun incomeRaisesABalanceButNeverLowersSpending() {
        val card = WalletCard(id = "card", name = "Ví", currency = "EUR", initial = 1000)
        val rows = listOf(entry("buy", 400), entry("back", 100, Kind.REFUND), entry("pay", 5000, Kind.INCOME), entry("top", 700, Kind.TOPUP),
            entry("gone", 900, Kind.INCOME).copy(deleted = true), entry("usd", 50, Kind.INCOME).copy(currency = "USD"))
        assertEquals(mapOf("EUR" to 300L), spending(rows, own = true))
        assertEquals("Hoàn tiền và nạp thẻ không phải thu nhập", mapOf("EUR" to 5000L, "USD" to 50L), income(rows))
        assertEquals(1000L - 400 + 100 + 5000 + 700, balance(card, rows, emptyList()))
        val synced = decodeEntry(entry("pay", 5000, Kind.INCOME).copy(category = "Lương").json())
        assertEquals(Kind.INCOME to "Lương", synced.effectiveKind to synced.category)
    }

    @Test
    fun paymentsWithoutACardAreKnownMethodsAndSurviveSync() {
        val card = WalletCard(id = "own", name = "Ví điện tử", currency = "EUR")
        val rows = PayMethod.entries.map { entry(it.id, 100).copy(cardId = it.id, cardName = it.storedName) }
        assertEquals(PayMethod.entries.toList(), rows.map { payMethod(decodeEntry(it.json())) })
        assertTrue(rows.none { needsCard(it, listOf(card)) })
        assertTrue("Thẻ trùng tên không được nhận nhầm", rows.all { resolveCard(it, listOf(card)) == null })
        val charts = dashboardCharts(spendingValues(rows, false), listOf(card), dashboardPeriods(LocalDate.of(2026, 12, 24), DashboardRange.WEEK), "EUR")
        assertEquals(PayMethod.entries.map { it.id }.toSet(), charts.payments.map { it.key }.toSet())
        // A card of the user's own keeps working even when it is called the same.
        val own = entry("mine", 100).copy(cardId = "own", cardName = "Ví điện tử")
        assertNull(payMethod(own))
        assertEquals(card, resolveCard(own, listOf(card)))
        assertThrows(IllegalArgumentException::class.java) { decodeCard(card.copy(id = "transfer").json()) }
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

    @Test
    fun oneUnreadableSheetRowDoesNotBlockTheRest() {
        fun row(id: String, date: String) = JSONObject().put("id", id).put("amount", 5).put("currency", "EUR")
            .put("date", date).put("time", "10:00").put("merchant", "Lidl")
        val reply = JSONObject().put("server_time", "2026-12-24T10:00:00.000Z")
            .put("transactions", JSONArray(listOf(row("good", "2026-12-24"), row("typed-by-hand", "24/12/2026"))))
        val ledger = decodeLedger(reply)
        assertEquals(listOf("good"), ledger.entries.map(Entry::id))
        assertEquals(listOf("typed-by-hand"), ledger.skipped)
        assertThrows(JSONException::class.java) { decodeLedger(JSONObject().put("server_time", "2026-12-24T10:00:00.000Z")) }
    }

    @Test
    fun merchantKeywordsMatchTheSheetScript() {
        // Keep in step with "guesses the same categories as the Android app" in Code.test.cjs.
        val expected = mapOf(
            "Phúc Long Nguyễn Huệ" to "Ăn uống", "WinMart+" to "Siêu thị", "Grab" to "Di chuyển", "Tiền nước tháng 12" to "Hóa đơn",
            "Nhà thuốc Long Châu" to "Sức khỏe", "Tiền nhà" to "Nhà ở", "Nhà sách Fahasa" to "Học tập", "Kiosk" to "Khác",
        )
        assertEquals(expected, expected.mapValues { (merchant, _) -> categorize(merchant) })
        assertTrue(categories.containsAll(expected.values))
    }

    @Test
    fun keypadNeverProducesAnAmountThatCannotBeSaved() {
        fun type(keys: String, currency: String) = keys.map { if (it == 'k') "000" else if (it == '<') BACKSPACE else "$it" }
            .fold("") { text, key -> typeAmount(text, key, currency) }
        assertEquals("12,50", type("12,509", "EUR"))
        assertEquals("0,5", type(",5", "EUR"))
        assertEquals("5", type("005", "EUR"))
        assertEquals("12", type("12,<", "EUR"))
        assertEquals("50000", type("50,k", "VND"))
        assertEquals("", type("k0", "VND"))
        assertEquals("1.250,5\u00a0€", typedText("1250,5", "EUR"))
        assertEquals("0\u00a0₫", typedText("", "VND"))
        for ((text, currency) in listOf("12,5" to "EUR", "1250,50" to "EUR", "99999999999" to "VND", "1234" to "KWD")) {
            assertEquals(moneyText(parseMoney(text, currency), currency).replace(Regex("[,.]?0+(?=\u00a0)"), ""),
                moneyText(parseMoney(typedAmount(parseMoney(text, currency), currency), currency), currency).replace(Regex("[,.]?0+(?=\u00a0)"), ""))
        }
    }

    @Test
    fun currencyButtonOffersValidCodesWithTheOnesInUseFirst() {
        val choices = currencyChoices(listOf("CHF", "EUR"))
        assertEquals(listOf("CHF", "EUR"), choices.take(2))
        assertEquals(choices.distinct(), choices)
        assertTrue("VND" in choices)
        assertTrue("USD" !in currencyChoices(emptyList()))
        assertEquals(listOf("EUR", "VND"), currencyChoices(emptyList()).take(2))
        assertEquals(choices, choices.map(::currencyCode))
    }

    @Test
    fun crossCurrencyVndCardLinksAndDeductsEuroExpenses() {
        val vndCard = WalletCard(id = "vn-card", name = "Nguyen Kim Dinh", aliases = "Visa VN", currency = "VND", initial = 54_000_000L)
        val euroBuy = Entry(id = "e-lidl", date = "2026-12-25", time = "10:00", amount = 5000, currency = "EUR", merchant = "LIDL", cardRaw = "Visa VN")
        assertEquals(vndCard, resolveCard(euroBuy, listOf(vndCard)))
        val rates = Exchange(listOf(Rate("VND", "27813", "EUR", "1", "2026-12-25")))
        assertEquals(54_000_000L - 1_390_650L, balance(vndCard, listOf(euroBuy), emptyList(), rates))
        assertEquals("≈\u00a01.390.650\u00a0₫", dualMoneyText(5000, "EUR", rates))
        assertEquals("≈\u00a050,00\u00a0€", dualMoneyText(1_390_650L, "VND", rates))
    }

    @Test
    fun axisStepsAreRoundInEveryCurrency() {
        assertEquals(20_000L, niceStep(55_000, "EUR"))
        assertEquals(100L, niceStep(90, "EUR"))
        assertEquals(2_000_000L, niceStep(5_400_000, "VND"))
        assertEquals("250", compactMoney(25_000, "EUR"))
        assertEquals("12,5K", compactMoney(1_250_000, "EUR"))
        assertEquals("2 tr", compactMoney(2_000_000, "VND"))
    }

    private fun entry(id: String, amount: Long, kind: Kind = Kind.EXPENSE) = Entry(
        id = id, date = "2026-12-24", time = "12:00", amount = amount, currency = "EUR",
        merchant = "Merchant", cardId = "card", kind = kind.name,
    )
}
