package vn.qltc.sokysu.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.math.abs

class RatesTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val euro = rate("EUR", "VND", "27500")
    private val dollar = rate("USD", "VND", "25000")
    private val dinar = rate("KWD", "VND", "85000")

    @Test
    fun convertsBetweenCurrenciesWithNoTwoAndThreeDecimals() {
        val rates = Exchange(listOf(euro, dollar, dinar))
        fun convert(amount: Long, from: String, to: String) = rates.quote(from, to)!!.convert(amount)
        assertEquals("12,50 € = 343.750 ₫", 343_750L, convert(1250, "EUR", "VND"))
        assertEquals(1250L, convert(343_750, "VND", "EUR"))
        assertEquals("1,234 KWD = 104.890 ₫", 104_890L, convert(1234, "KWD", "VND"))
        assertEquals("1 KWD = 3,09 €", 309L, convert(1000, "KWD", "EUR"))
        assertEquals("1 € = 0,324 KWD", 324L, convert(100, "EUR", "KWD"))
        assertEquals("Cùng loại tiền giữ nguyên", 77L, convert(77, "EUR", "EUR"))
    }

    @Test
    fun roundsOnceHalfAwayFromZeroSoRefundsCancel() {
        val rates = Exchange(listOf(rate("USD", "VND", "2")))
        fun convert(amount: Long) = rates.quote("USD", "VND")!!.convert(amount)
        assertEquals("0,25 $ × 2 = 0,5 ₫", 1L, convert(25))
        assertEquals(-1L, convert(-25))
        assertEquals(0L, convert(24))
        for (amount in listOf(1L, 25, 49, 12_345, 99_999)) assertEquals(convert(amount), -convert(-amount)!!)
    }

    @Test
    fun bothDirectionsAndTheWayThroughAThirdCurrencyAgree() {
        val rates = Exchange(listOf(euro, dollar, dinar))
        val direct = Exchange(listOf(Rate("USD", "27500", "EUR", "25000", "2026-12-24")))
        for (amount in listOf(1L, 99, 1250, 333_333, 12_345_678)) {
            assertEquals(direct.quote("USD", "EUR")!!.convert(amount), rates.quote("USD", "EUR")!!.convert(amount))
            assertEquals(direct.quote("EUR", "USD")!!.convert(amount), rates.quote("EUR", "USD")!!.convert(amount))
        }
        // Towards the finer unit and back nothing is lost; the other way at most half a coarse unit is.
        for (amount in 1L..2000L) assertEquals(amount, rates.quote("VND", "EUR")!!.convert(rates.quote("EUR", "VND")!!.convert(amount)!!))
        for (amount in listOf(1L, 137, 45_000, 1_234_567)) {
            val back = rates.quote("EUR", "VND")!!.convert(rates.quote("VND", "EUR")!!.convert(amount)!!)!!
            assertTrue("$amount → $back", abs(back - amount) <= 138)
        }
        assertEquals(listOf("VND"), rates.quote("USD", "EUR")!!.via)
        assertNull(rates.quote("GBP", "VND"))
    }

    @Test
    fun changingTheReportCurrencyNeverChangesAnyRate() {
        val start = Exchange(listOf(euro, dollar))
        // Reports move to euros; the user then corrects the đồng and adds the pound.
        val edited = Exchange(requoted(start.rates, rateOf("EUR", "VND", BigDecimal("28000"), foreign = "VND", today)))
        assertEquals("1 EUR = 28.000\u00a0₫", edited.quote("VND", "EUR")!!.text)
        assertEquals("1 EUR = 28.000\u00a0₫", edited.quote("EUR", "VND")!!.text)
        assertEquals("Đô la vẫn 25.000 ₫", 2_500_000L, edited.quote("USD", "VND")!!.convert(10_000))
        val more = Exchange(requoted(edited.rates, rate("GBP", "EUR", "1.2")))
        assertEquals(33_600L, more.quote("GBP", "VND")!!.convert(100))
        assertEquals("Mỗi loại tiền một dòng", more.rates.size, more.rates.map(Rate::currency).distinct().size)
        // Back to đồng: the pound now gets its own rate there, and the chain that led to it stays intact.
        val again = Exchange(requoted(more.rates, rate("GBP", "VND", "33000")))
        assertEquals(33_000L, again.quote("GBP", "VND")!!.convert(100))
        assertEquals(28_000L, again.quote("EUR", "VND")!!.convert(100))
        val removed = Exchange(unquoted(again.rates, "EUR", "VND"))
        assertNull(removed.quote("EUR", "VND"))
        assertEquals(33_000L, removed.quote("GBP", "VND")!!.convert(100))
    }

    @Test
    fun removingWorksOnWhicheverSideTheRowIsStored() {
        val stored = listOf(rateOf("EUR", "VND", BigDecimal("27500"), foreign = "VND", today))
        assertTrue("Báo cáo bằng VND, dòng lại nằm ở VND", unquoted(stored, "EUR", "VND").isEmpty())
        assertTrue(unquoted(stored, "VND", "EUR").isEmpty())
        assertEquals(stored, unquoted(stored, "USD", "EUR"))
    }

    @Test
    fun ratesReadTheWayTheyWereTypedAndCarryTheOldestDate() {
        val yen = rateOf("EUR", "JPY", BigDecimal("165.5"), foreign = "JPY", today)
        assertEquals("1 EUR = 165,5\u00a0JPY", Exchange(listOf(yen)).quote("JPY", "EUR")!!.text)
        val chain = Exchange(listOf(euro.copy(date = "2026-01-05"), dollar))
        val quote = chain.quote("USD", "EUR")!!
        assertEquals("1 EUR ≈ 1,1\u00a0$", quote.text)
        assertEquals("2026-01-05", quote.date)
        assertEquals("2026-12-24", chain.quote("USD", "VND")!!.date)
    }

    @Test
    fun amountsBeyondAnyRealSumAreLeftOutInsteadOfOverflowing() {
        val rates = Exchange(listOf(rate("EUR", "VND", "99999999")))
        assertNull(rates.quote("EUR", "VND")!!.convert(999_999_999_999_999))
        val huge = SpendingValue(entry("huge", 999_999_999_999_999, "EUR"), 999_999_999_999_999)
        assertEquals(listOf(huge), rates.unify(listOf(huge), "VND"))
        assertNull(rates.total(listOf(huge), "VND"))
    }

    @Test
    fun aTotalAppearsOnlyWhenEveryPartHasARate() {
        val values = spendingValues(listOf(entry("a", 50_000, "VND"), entry("b", 1000, "EUR"), entry("c", 500, "USD")), own = true)
        val partly = Exchange(listOf(euro))
        assertNull(partly.total(values, "VND"))
        assertEquals("Phần thiếu tỷ giá giữ nguyên loại tiền", listOf("VND", "VND", "USD"), partly.unify(values, "VND").map(SpendingValue::currency))
        assertEquals(50_000L + 275_000 + 125_000, Exchange(listOf(euro, dollar)).total(values, "VND"))
        assertEquals("Không bao giờ cộng thẳng hai loại tiền", mapOf("VND" to 50_000L, "EUR" to 1000L, "USD" to 500L), totals(values))
    }

    @Test
    fun keypadBuildsOnlyRatesThatCanBeSaved() {
        fun type(keys: String) = keys.map { if (it == '<') BACKSPACE else "$it" }.fold("", ::typeRate)
        assertEquals("27500", type("27500"))
        assertEquals("0,0364", type("0,0364"))
        assertEquals("0,5", type(",5"))
        assertEquals("165,5", type("165,,5"))
        assertEquals("0,123456", type("0,1234567"))
        assertEquals("12345678", type("123456789"))
        assertEquals("2", type("27<"))
        assertEquals(0, BigDecimal("0.0364").compareTo(rateValue("0,0364")))
        assertEquals(0, BigDecimal("27").compareTo(rateValue("27,")))
        listOf("", "0", "0,", "0,000").forEach { assertNull(it, rateValue(it)) }
        assertEquals("27500", typedRate(BigDecimal("27500.00")))
        assertEquals("100000", typedRate(BigDecimal("1E+5")))
        assertFalse('E' in rateOf("KWD", "VND", BigDecimal("1E+5"), "KWD", today).worth)
    }

    private fun rate(currency: String, against: String, worth: String) = Rate(currency, "1", against, worth, "2026-12-24")
    private fun entry(id: String, amount: Long, currency: String) = Entry(
        id = id, date = "2026-12-24", time = "12:00", amount = amount, currency = currency, merchant = "Chợ", cardId = CASH,
    )

    @Test
    fun aRateTypedByHandStaysMarkedThroughEveryChange() {
        val typed = Rate("VND", "28000", "EUR", "1", "2026-12-24", manual = true)
        val more = requoted(listOf(typed), Rate("USD", "1", "VND", "26000", "2026-12-25"))
        assertEquals(true, Exchange(more).quote("EUR", "VND")!!.manual)
        assertEquals(true, Exchange(more).quote("USD", "EUR")!!.manual)
        assertEquals(false, Exchange(more).quote("USD", "VND")!!.manual)
        assertEquals(false, Exchange(requoted(more, typed.copy(manual = false))).quote("EUR", "VND")!!.manual)
    }
}
