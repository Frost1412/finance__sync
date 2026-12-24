package vn.qltc.sokysu.data

import java.math.BigDecimal
import java.math.BigInteger
import java.text.NumberFormat
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

private val vietnamese = Locale.forLanguageTag("vi-VN")
private val entryTime = DateTimeFormatter.ofPattern("HH:mm")
val defaultCurrency: String
    get() = runCatching { currencyCode(Currency.getInstance(Locale.getDefault()).currencyCode) }.getOrDefault("EUR")

fun nowTime(): String = LocalTime.now().format(entryTime)
fun displayDate(date: String): String = LocalDate.parse(date).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
fun dateHeading(date: String, today: LocalDate): String = when (date) {
    today.toString() -> "Hôm nay"
    today.minusDays(1).toString() -> "Hôm qua"
    else -> displayDate(date)
}

fun currencyCode(value: String): String {
    val code = value.trim().uppercase(Locale.ROOT)
    require(code.matches(Regex("[A-Z]{3}")) && Currency.getInstance(code).defaultFractionDigits >= 0) {
        "Mã tiền tệ không hợp lệ"
    }
    return code
}

private fun digits(currency: String): Int = Currency.getInstance(currency).defaultFractionDigits
fun decimal(amount: Long, currency: String): BigDecimal = BigDecimal.valueOf(amount, digits(currency))

fun exactMinor(amount: BigDecimal, currency: String): Long {
    val minor = amount.movePointRight(digits(currency)).longValueExact()
    require(minor in -999_999_999_999_999L..999_999_999_999_999L) { "Số tiền vượt giới hạn" }
    return minor
}

fun moneyText(amount: Long, currency: String): String {
    val number = NumberFormat.getNumberInstance(vietnamese).apply {
        minimumFractionDigits = digits(currency)
        maximumFractionDigits = digits(currency)
    }.format(decimal(amount, currency))
    val unit = when (currency) {
        "EUR" -> "€"
        "USD" -> "$"
        "VND" -> "₫"
        else -> currency
    }
    return "$number $unit"
}

fun inferCurrency(raw: String): String? {
    val pattern = Regex("(?<![A-Z])[A-Z]{3}(?![A-Z])")
    return pattern.findAll(raw.uppercase(Locale.ROOT))
        .mapNotNull { runCatching { currencyCode(it.value) }.getOrNull() }
        .firstOrNull() ?: when {
        '€' in raw -> "EUR"
        '₫' in raw -> "VND"
        '£' in raw -> "GBP"
        '$' in raw -> "USD"
        else -> null
    }
}

fun parseMoney(input: String, currency: String): Long {
    val fraction = digits(currency)
    val text = input.trim().replace(currency, "", ignoreCase = true)
        .replace(Regex("[€$₫£¥\\s\\u00A0\\u202F]"), "").replace('−', '-')
    val unsigned = text.removePrefix("-").removePrefix("+")
    require(unsigned.matches(Regex("[0-9]+([.,][0-9]+)*"))) { "Số tiền không hợp lệ" }
    val lastSeparator = maxOf(unsigned.lastIndexOf('.'), unsigned.lastIndexOf(','))
    val decimalSeparator = if (lastSeparator >= 0 && unsigned.length - lastSeparator - 1 in 1..fraction) {
        unsigned[lastSeparator]
    } else null
    val integer = if (decimalSeparator == null) unsigned else unsigned.substring(0, lastSeparator)
    val groups = integer.split('.', ',')
    require(groups.size == 1 || (
        groups.first().length in 1..3 && groups.drop(1).all { it.length == 3 } &&
            ('.' !in integer || ',' !in integer) &&
            (decimalSeparator == null || decimalSeparator !in integer)
        )) { "Dấu phân cách số tiền không hợp lệ" }
    val fractionText = if (decimalSeparator == null) "" else "." + unsigned.substring(lastSeparator + 1)
    val sign = if (text.startsWith("-")) "-" else ""
    return exactMinor(BigDecimal(sign + groups.joinToString("") + fractionText), currency)
}

val categories = listOf("Ăn uống", "Siêu thị", "Di chuyển", "Mua sắm", "Hóa đơn", "Giải trí", "Khác")

private fun searchText(text: String): String =
    Normalizer.normalize(text.lowercase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")

fun categorize(merchant: String): String {
    val name = searchText(merchant)
    val keywords = listOf(
        "Ăn uống" to listOf("cafe", "coffee", "restaurant", "pizza", "tra sua", "quan an", "trattoria", "ristorante"),
        "Siêu thị" to listOf("lidl", "aldi", "coop", "rewe", "conad", "market", "sieu thi", "edeka"),
        "Di chuyển" to listOf("uber", "grab", "bahn", "metro", "trenitalia", "shell", "taxi"),
        "Giải trí" to listOf("steam", "netflix", "cinema", "spotify", "rap phim"),
        "Mua sắm" to listOf("amazon", "shopee", "ikea", "uniqlo"),
        "Hóa đơn" to listOf("internet", "vodafone", "electric", "tien dien"),
    )
    return keywords.firstOrNull { (_, terms) -> terms.any { it in name } }?.first ?: "Khác"
}

fun resolveCard(entry: Entry, cards: List<WalletCard>): WalletCard? {
    if (entry.cardId == CASH || entry.cardName == "Tiền mặt") return null
    val names = listOf(entry.cardRaw.trim(), entry.cardName.trim()).filter { it.isNotBlank() && it != UNKNOWN }
    return cards.firstOrNull { it.id == entry.cardId } ?: cards.singleOrNull { card ->
        card.currency == entry.currency && (listOf(card.name) + card.aliasList).any { value ->
            names.any { it.equals(value, ignoreCase = true) }
        }
    }
}

fun balance(card: WalletCard, entries: List<Entry>, topups: List<Topup>): Long {
    val linked = entries.filter { it.currency == card.currency }
    val entryIds = linked.mapTo(HashSet(), Entry::id)
    val changes = linked.filter(Entry::active).sumOf { entry ->
        when (entry.effectiveKind) {
            Kind.EXPENSE -> -entry.amount
            Kind.REFUND, Kind.TOPUP -> entry.amount
            Kind.VOID -> 0L
        }
    }
    val additions = topups.filter {
        it.cardId == card.id && it.currency == card.currency && !it.voided && it.id !in entryIds
    }.sumOf(Topup::amount)
    return card.initial + changes + additions
}

data class SpendingValue(val entry: Entry, val amount: Long)

fun spendingValues(entries: List<Entry>, own: Boolean, allEntries: List<Entry> = entries): List<SpendingValue> {
    val byId = if (own) allEntries.associateBy(Entry::id) else emptyMap()
    val shares = if (own) refundShares(allEntries, byId) else emptyMap()
    return entries.filter(Entry::active).mapNotNull { entry ->
        when (entry.effectiveKind) {
            Kind.EXPENSE -> SpendingValue(entry, if (own) entry.myShare ?: entry.amount else entry.amount)
            Kind.REFUND -> SpendingValue(entry, -(shares[entry.id] ?: entry.amount))
            Kind.TOPUP, Kind.VOID -> null
        }
    }
}

fun spending(entries: List<Entry>, own: Boolean, allEntries: List<Entry> = entries): Map<String, Long> =
    spendingValues(entries, own, allEntries)
        .groupingBy { it.entry.currency }
        .fold(0L) { total, value -> total + value.amount }

private fun refundShares(entries: List<Entry>, byId: Map<String, Entry>): Map<String, Long> =
    entries.filter { it.active && it.effectiveKind == Kind.REFUND && byId[it.refundOf]?.myShare != null }
        .groupBy(Entry::refundOf).values.flatMap { refunds ->
            val original = byId.getValue(refunds.first().refundOf)
            val sorted = refunds.sortedWith(compareBy(Entry::date, Entry::time, Entry::id))
            val own = original.myShare ?: original.amount
            val total = sorted.sumOf(Entry::amount)
            val ownRefund = BigInteger.valueOf(own).multiply(BigInteger.valueOf(minOf(total, original.amount)))
                .add(BigInteger.valueOf(original.amount / 2))
                .divide(BigInteger.valueOf(original.amount)).toLong()
            val pieces = allocate(ownRefund, sorted.map(Entry::amount))
            sorted.zip(pieces).map { (entry, share) -> entry.id to share }
        }.toMap()

fun equalShares(amount: Long, count: Int): List<Long> {
    require(count in 2..30) { "Nhập từ 2 đến 30 người" }
    return List(count) { index -> amount / count + if (index < amount % count) 1 else 0 }
}

fun allocate(share: Long, weights: List<Long>): List<Long> {
    val total = weights.sum()
    require(total > 0 && share in 0..total && weights.all { it > 0 })
    val divisor = BigInteger.valueOf(total)
    val portions = weights.map { weight ->
        BigInteger.valueOf(weight).multiply(BigInteger.valueOf(share)).divideAndRemainder(divisor)
    }
    val result = portions.map { it[0].toLong() }.toMutableList()
    val remaining = (share - result.sum()).toInt()
    portions.indices.sortedByDescending { portions[it][1] }.take(remaining).forEach { result[it] += 1 }
    return result
}
