package vn.qltc.sokysu.data

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** How amounts are written. The keypad and stored text always use a comma inside; only what is shown changes. */
enum class NumberStyle(val group: Char, val decimal: Char, internal val locale: Locale) {
    DOTS('.', ',', Locale.forLanguageTag("vi-VN")), COMMAS(',', '.', Locale.US);

    companion object {
        const val KEY = "number_style"

        /** Set once per process from the saved choice; every amount on every screen and widget follows it. */
        @Volatile var current = DOTS

        fun of(name: String?): NumberStyle = entries.firstOrNull { it.name == name } ?: DOTS
    }
}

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
fun fractionDigits(currency: String): Int = digits(currency)
fun decimal(amount: Long, currency: String): BigDecimal = BigDecimal.valueOf(amount, digits(currency))

fun exactMinor(amount: BigDecimal, currency: String): Long {
    val minor = amount.movePointRight(digits(currency)).longValueExact()
    require(minor in -999_999_999_999_999L..999_999_999_999_999L) { "Số tiền vượt giới hạn" }
    return minor
}

fun moneyText(amount: Long, currency: String): String {
    val number = NumberFormat.getNumberInstance(NumberStyle.current.locale).apply {
        minimumFractionDigits = digits(currency)
        maximumFractionDigits = digits(currency)
    }.format(decimal(amount, currency))
    return "$number ${unitSymbol(currency)}"
}

private fun unitSymbol(currency: String) = when (currency) {
    "EUR" -> "€"
    "USD" -> "$"
    "VND" -> "₫"
    else -> currency
}

/** What the currency button offers: EUR & VND always lead (no USD default clutter), while any currency already in use stays first. */
fun currencyChoices(used: List<String>): List<String> =
    (used + listOf("EUR", "VND", "GBP", "JPY", "KRW", "CNY", "THB", "SGD", "AUD")).distinct()

const val BACKSPACE = "⌫"

/** One keypad press on an amount written as "12,5". Presses that would break it are ignored. */
fun typeAmount(text: String, key: String, currency: String): String {
    val fraction = digits(currency)
    return when {
        key == BACKSPACE -> text.dropLast(1)
        key == "," -> if (fraction == 0 || ',' in text) text else text.ifEmpty { "0" } + ","
        ',' in text -> if (text.substringAfter(',').length + key.length > fraction) text else text + key
        text.isEmpty() || text == "0" -> if (key.all { it == '0' }) text else key
        text.length + key.length > 11 -> text
        else -> text + key
    }
}

fun typedAmount(amount: Long, currency: String): String = decimal(amount, currency).toPlainString().replace('.', ',')
/** The same for a text field, where [parseMoney] accepts either mark. */
fun fieldAmount(amount: Long, currency: String): String = decimal(amount, currency).toPlainString().replace('.', NumberStyle.current.decimal)

/** The typed amount as shown while typing: grouped, but with exactly the decimals entered so far. */
fun typedText(text: String, currency: String): String {
    val style = NumberStyle.current
    val whole = text.substringBefore(',').ifEmpty { "0" }.reversed().chunked(3).joinToString(style.group.toString()).reversed()
    return whole + (if (',' in text) style.decimal + text.substringAfter(',') else "") + "\u00a0" + unitSymbol(currency)
}

/** Axis labels and narrow widgets: "250", "12,5K", "3 tr". */
fun compactMoney(amount: Long, currency: String): String {
    val major = decimal(amount, currency).toDouble()
    val (value, suffix) = when {
        abs(major) >= 1e9 -> major / 1e9 to " tỷ"
        abs(major) >= 1e6 -> major / 1e6 to " tr"
        abs(major) >= 1e4 -> major / 1e3 to "K"
        else -> major to ""
    }
    return NumberFormat.getNumberInstance(NumberStyle.current.locale).apply { maximumFractionDigits = 1 }.format(value) + suffix
}

/** Round axis step that covers [peak] in three or four intervals, never below one whole unit. */
fun niceStep(peak: Long, currency: String): Long {
    val raw = peak / 3.0
    val base = 10.0.pow(floor(log10(raw.coerceAtLeast(1.0))))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * base >= raw.coerceAtLeast(1.0) } * base
    return maxOf(step.toLong(), 10.0.pow(digits(currency)).toLong())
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

val categories = listOf(
    "Ăn uống", "Siêu thị", "Di chuyển", "Mua sắm", "Hóa đơn", "Giải trí", "Nhà ở", "Sức khỏe", "Học tập", OTHER,
)

val incomeCategories = listOf("Lương", "Thưởng", "Kinh doanh", "Được tặng", OTHER)

/** Money earned or given. Refunds undo a purchase and top-ups only move money, so neither counts. */
fun income(entries: List<Entry>): Map<String, Long> = totals(received(entries, Kind.INCOME))

/** Entries of one incoming [kind] in full: a split only concerns spending. */
fun received(entries: List<Entry>, kind: Kind): List<SpendingValue> =
    entries.filter { it.active && it.effectiveKind == kind }.map { SpendingValue(it, it.amount) }

private val accents = Regex("\\p{M}+")

fun searchText(text: String): String {
    val plain = text.lowercase(Locale.ROOT).replace('đ', 'd')
    // Nothing to strip from plain ASCII, and long ledgers normalize thousands of names.
    return if (plain.all { it < '\u0080' }) plain else Normalizer.normalize(plain, Normalizer.Form.NFD).replace(accents, "")
}

fun categorize(merchant: String): String {
    val name = searchText(merchant)
    val keywords = listOf(
        "Ăn uống" to listOf("cafe", "coffee", "restaurant", "pizza", "tra sua", "quan an", "trattoria", "ristorante", "highlands", "phuc long", "nha hang"),
        "Siêu thị" to listOf("lidl", "aldi", "coop", "rewe", "conad", "market", "sieu thi", "edeka", "winmart", "bach hoa"),
        "Di chuyển" to listOf("uber", "grab", "bahn", "metro", "trenitalia", "shell", "taxi"),
        "Giải trí" to listOf("steam", "netflix", "cinema", "spotify", "rap phim"),
        "Mua sắm" to listOf("amazon", "shopee", "ikea", "uniqlo"),
        "Hóa đơn" to listOf("internet", "vodafone", "electric", "tien dien", "tien nuoc"),
        "Sức khỏe" to listOf("apotheke", "pharmac", "farmacia", "nha thuoc", "benh vien", "phong kham", "fitness"),
        "Nhà ở" to listOf("miete", "tien nha", "tien phong"),
        "Học tập" to listOf("udemy", "coursera", "nha sach", "hoc phi"),
    )
    return keywords.firstOrNull { (_, terms) -> terms.any { it in name } }?.first ?: OTHER
}

fun resolveCard(entry: Entry, cards: List<WalletCard>): WalletCard? {
    if (payMethod(entry) != null) return null
    val names = listOf(entry.cardRaw.trim(), entry.cardName.trim()).filter { it.isNotBlank() && it != UNKNOWN }
    cards.firstOrNull { it.id == entry.cardId }?.let { return it }
    if (names.isEmpty()) return null
    val matched = cards.filter { card ->
        (listOf(card.name) + card.aliasList).any { value -> names.any { it.equals(value, ignoreCase = true) } }
    }
    val sameUnit = matched.filter { it.currency == entry.currency }
    return sameUnit.singleOrNull() ?: if (sameUnit.isEmpty()) matched.singleOrNull() else null
}

/** What [entry] took from [card]: the amount fixed when it was booked, or today's rate until one is fixed. Null without any rate. */
fun entryInCardCurrency(entry: Entry, card: WalletCard, exchange: Exchange = Exchange()): Long? = when {
    entry.currency == card.currency -> entry.amount
    entry.charged != null && entry.chargedCurrency == card.currency -> entry.charged
    else -> exchange.quote(entry.currency, card.currency)?.convert(entry.amount)
}

/** [amount] for a part of something that cost [whole] and was charged as [charged]; keeps the rate of that day. */
fun chargedPart(charged: Long, amount: Long, whole: Long): Long =
    BigDecimal.valueOf(charged).multiply(BigDecimal.valueOf(amount)).divide(BigDecimal.valueOf(whole), 0, RoundingMode.HALF_UP).toLong()

/** Starts from the opening balance again at the last reset; whatever is dated before it no longer counts, however late it arrives. */
fun balance(card: WalletCard, entries: List<Entry>, topups: List<Topup>, exchange: Exchange = Exchange()): Long {
    val since = cycleStart(card, topups)
    val entryIds = entries.mapTo(HashSet(), Entry::id)
    val changes = entries.filter { it.active && it.date >= since }.sumOf { entry ->
        val converted = entryInCardCurrency(entry, card, exchange) ?: return@sumOf 0L
        when (entry.effectiveKind) {
            Kind.EXPENSE -> -converted
            Kind.REFUND, Kind.TOPUP, Kind.INCOME -> converted
            Kind.VOID -> 0L
        }
    }
    val additions = topups.filter {
        it.cardId == card.id && it.currency == card.currency && !it.voided && it.date >= since && it.id !in entryIds
    }.sumOf(Topup::amount)
    return card.initial + changes + additions
}

/** [currency] is what [amount] is written in; it differs from the entry once a rate has been applied. */
data class SpendingValue(val entry: Entry, val amount: Long, val currency: String = entry.currency) {
    val isExpense get() = entry.effectiveKind == Kind.EXPENSE && amount > 0
}

fun spendingValues(entries: List<Entry>, own: Boolean, allEntries: List<Entry> = entries): List<SpendingValue> {
    val byId = if (own) allEntries.associateBy(Entry::id) else emptyMap()
    val shares = if (own) refundShares(allEntries, byId) else emptyMap()
    return entries.filter(Entry::active).mapNotNull { entry ->
        when (entry.effectiveKind) {
            Kind.EXPENSE -> SpendingValue(entry, if (own) entry.myShare ?: entry.amount else entry.amount)
            Kind.REFUND -> SpendingValue(entry, -(shares[entry.id] ?: entry.amount))
            Kind.TOPUP, Kind.INCOME, Kind.VOID -> null
        }
    }
}

fun spending(entries: List<Entry>, own: Boolean, allEntries: List<Entry> = entries): Map<String, Long> =
    totals(spendingValues(entries, own, allEntries))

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
