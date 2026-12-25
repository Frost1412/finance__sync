package vn.qltc.sokysu.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate

/** Marks a figure that rests on a rate. The space does not break, so the sign stays with its number. */
const val APPROX = "≈\u00a0"
internal const val REPORT = "report_currency"
private const val RATE_DECIMALS = 6
private const val RATE_DIGITS = 8

/** The companion currency shown inline next to EUR or VND figures. */
fun pairCurrency(currency: String): String? = when (currency.uppercase()) {
    "EUR" -> "VND"
    "VND" -> "EUR"
    else -> null
}

/** Formats the EUR <-> VND equivalent when a rate exists, e.g. "≈ 1.390.650 ₫" or "≈ 50,00 €". */
fun dualMoneyText(amount: Long, currency: String, exchange: Exchange): String? {
    val target = pairCurrency(currency) ?: return null
    val converted = exchange.quote(currency, target)?.convert(amount) ?: return null
    return APPROX + moneyText(converted, target)
}

/** How much [to] one [from] is worth, kept as an exact fraction so that only the final amount is ever rounded. */
data class Quote(val from: String, val to: String, val times: BigDecimal, val per: BigDecimal, val date: String, val via: List<String>, val manual: Boolean = false) {
    /** Half a minor unit rounds away from zero, so a refund always cancels the purchase it undoes. Null when the result is beyond any real amount. */
    fun convert(amount: Long): Long? = runCatching {
        exactMinor(decimal(amount, from).multiply(times).divide(per, fractionDigits(to), RoundingMode.HALF_UP), to)
    }.getOrNull()

    /** "1 EUR = 27.500 ₫" the way it was typed. Worked out through a third currency it is rounded, and the larger figure is easier to read. */
    val text: String
        get() = when {
            via.isEmpty() && per.compareTo(BigDecimal.ONE) == 0 -> "1 $from = ${rateText(times, to)}"
            via.isEmpty() -> "1 $to = ${rateText(per, from)}"
            times >= per -> "1 $from ≈ ${rateText(times.divide(per, MathContext(5)), to)}"
            else -> "1 $to ≈ ${rateText(per.divide(times, MathContext(5)), from)}"
        }
}

private fun rateText(value: BigDecimal, currency: String) = typedText(typedRate(value), currency)
fun typedRate(value: BigDecimal): String = value.stripTrailingZeros().toPlainString().replace('.', ',')

/** The user's own rates and the currency reports are written in; an empty [report] follows the currency used most. */
data class Exchange(val rates: List<Rate> = emptyList(), val report: String = "") {
    private val rows = rates.associateBy(Rate::currency)

    internal fun path(currency: String): List<Rate> =
        generateSequence(rows[currency]) { rows[it.against] }.take(rows.size).toList()

    fun quote(from: String, to: String): Quote? {
        val up = path(from)
        val down = path(to)
        val upwards = listOf(from) + up.map(Rate::against)
        val downwards = listOf(to) + down.map(Rate::against)
        val meeting = upwards.firstOrNull { it in downwards } ?: return null
        val out = up.take(upwards.indexOf(meeting))
        val back = down.take(downwards.indexOf(meeting))
        fun product(numbers: List<String>) = numbers.fold(BigDecimal.ONE) { total, number -> total * BigDecimal(number) }
        return Quote(
            from, to,
            times = product(out.map(Rate::worth) + back.map(Rate::units)), per = product(out.map(Rate::units) + back.map(Rate::worth)),
            // A chain is only as fresh as its oldest link.
            date = (out + back).minOfOrNull(Rate::date).orEmpty(),
            via = (upwards.take(out.size + 1) + downwards.take(back.size)).distinct() - from - to,
            manual = (out + back).any(Rate::manual),
        )
    }

    /** Everything in [to]. A value without a usable rate keeps its own currency, so nothing disappears unnoticed. */
    fun unify(values: List<SpendingValue>, to: String): List<SpendingValue> {
        val quotes = HashMap<String, Quote?>()
        return values.map { value ->
            if (value.currency == to) value
            else quotes.getOrPut(value.currency) { quote(value.currency, to) }?.convert(value.amount)
                ?.let { value.copy(amount = it, currency = to) } ?: value
        }
    }

    /** One total in [to], or null while any part of it cannot be converted. */
    fun total(values: List<SpendingValue>, to: String): Long? =
        unify(values, to).takeIf { rows -> rows.all { it.currency == to } }?.sumOf(SpendingValue::amount)
}

fun totals(values: List<SpendingValue>): Map<String, Long> =
    values.groupingBy(SpendingValue::currency).fold(0L) { total, value -> total + value.amount }

/** "120,00 € + 40,00 $": side by side, never added up. */
fun amountsText(amounts: Map<String, Long>): String =
    amounts.toSortedMap().map { (currency, amount) -> moneyText(amount, currency) }.joinToString(" + ")

/** Turns the rows around so that [root] is what everything else is compared with. Both sides are kept as typed, so no rate changes. */
private fun rerooted(rates: List<Rate>, root: String): List<Rate> {
    val path = Exchange(rates).path(root)
    val turned = path.map { Rate(it.against, it.worth, it.currency, it.units, it.date, it.manual) }
    val moved = path.map(Rate::currency) + turned.map(Rate::currency)
    return rates.filter { it.currency !in moved } + turned
}

/** Replaces what [rate] says about its currency and leaves every other pair as it was. */
fun requoted(rates: List<Rate>, rate: Rate): List<Rate> =
    rerooted(rates, rate.against).filter { it.currency != rate.currency } + rate

fun unquoted(rates: List<Rate>, currency: String, report: String): List<Rate> =
    rerooted(rates, report).filter { it.currency != currency }

/** "1 [one] = [value] [other]", filed under whichever of the two is [foreign]. */
fun rateOf(one: String, other: String, value: BigDecimal, foreign: String, date: LocalDate): Rate {
    val number = value.stripTrailingZeros().toPlainString()
    return if (foreign == one) Rate(one, "1", other, number, date.toString()) else Rate(other, number, one, "1", date.toString())
}

/** One keypad press on a rate such as "27500" or "0,0364"; a rate needs more decimals than the money it is quoted in. */
fun typeRate(text: String, key: String): String = when {
    key == BACKSPACE -> text.dropLast(1)
    key == "," -> if (',' in text) text else text.ifEmpty { "0" } + ","
    ',' in text -> if (text.substringAfter(',').length >= RATE_DECIMALS) text else text + key
    text.isEmpty() || text == "0" -> if (key == "0") text else key
    text.length >= RATE_DIGITS -> text
    else -> text + key
}

fun rateValue(text: String): BigDecimal? =
    text.trimEnd(',').replace(',', '.').toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

fun LedgerDao.exchange(): Flow<Exchange> = combine(rates(), preference(REPORT)) { rates, report -> Exchange(rates, report.orEmpty()) }

suspend fun Repository.reportIn(currency: String) = dao.upsert(Preference(REPORT, currencyCode(currency)))

suspend fun Repository.saveRate(rate: Rate) {
    require(currencyCode(rate.currency) != currencyCode(rate.against) && listOf(rate.units, rate.worth).all { BigDecimal(it).signum() > 0 }) {
        "Tỷ giá phải lớn hơn 0"
    }
    dao.quote(rate)
    settleCharges()
}

suspend fun Repository.removeRate(currency: String, report: String) = dao.unquote(currency, report)
