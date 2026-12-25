package vn.qltc.sokysu.data

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.time.LocalDate

private const val BACKUP_FORMAT = "so-ky-su-backup-v1"

/** Local CSV and JSON backup helpers; zero permissions when paired with Android SAF CreateDocument. */
fun exportCsv(entries: List<Entry>, cards: List<WalletCard>): String {
    val byId = cards.associateBy(WalletCard::id)
    val header = listOf(
        "id", "date", "time", "type", "amount", "currency", "merchant",
        "category", "card", "is_split", "my_share", "note", "refund_of", "sync_status",
    )
    val lines = buildList {
        add(header.joinToString(","))
        entries.filter(Entry::active).sortedWith(compareByDescending<Entry> { it.date }.thenByDescending { it.time }).forEach { entry ->
            val card = resolveCard(entry, cards) ?: byId[entry.cardId]
            val cardLabel = card?.name ?: PayMethod.of(entry.cardId)?.storedName ?: entry.cardName
            val cols = listOf(
                entry.id,
                entry.date,
                entry.time,
                entry.effectiveKind.name,
                decimal(entry.amount, entry.currency).toPlainString(),
                entry.currency,
                entry.merchant,
                entry.category,
                cardLabel,
                if (entry.split) "true" else "false",
                entry.myShare?.let { decimal(it, entry.currency).toPlainString() }.orEmpty(),
                entry.note,
                entry.refundOf,
                entry.sync,
            )
            add(cols.joinToString(",", transform = ::csvCell))
        }
    }
    // UTF-8 BOM lets Excel open Vietnamese diacritics cleanly.
    return "\uFEFF" + lines.joinToString("\r\n") + "\r\n"
}

private fun csvCell(raw: String): String {
    // Prefix spreadsheet formula characters to avoid CSV injection in Excel/Sheets.
    val safe = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@')) "'$raw" else raw
    return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"" + safe.replace("\"", "\"\"") + "\""
    } else safe
}

fun exportBackupJson(
    entries: List<Entry>,
    cards: List<WalletCard>,
    topups: List<Topup>,
    goals: List<Goal>,
    checks: List<String>,
    exchange: Exchange,
    today: LocalDate = LocalDate.now(),
    resetRules: Map<String, CardResetRule> = emptyMap(),
    dueRules: Map<String, CardDueRule> = emptyMap(),
    categories: CategoryBook = CategoryBook(),
    debts: List<Debt> = emptyList(),
    savings: List<Saving> = emptyList(),
): String = JSONObject().apply {
    put("format", BACKUP_FORMAT)
    put("exported_at", today.toString())
    put("report_currency", exchange.report)
    put("entries", JSONArray().apply {
        entries.forEach { put(it.json()) }
    })
    put("cards", JSONArray().apply {
        cards.forEach { put(it.json()) }
    })
    put("topups", JSONArray().apply {
        topups.forEach { put(it.json()) }
    })
    put("goals", JSONArray().apply {
        goals.forEach { goal ->
            put(JSONObject().apply {
                put("currency", goal.currency)
                put("category", goal.category)
                put("amount", decimal(goal.amount, goal.currency).toPlainString())
            })
        }
    })
    put("day_checks", JSONArray(checks))
    put("rates", JSONArray().apply {
        exchange.rates.forEach { rate ->
            put(JSONObject().apply {
                put("currency", rate.currency)
                put("units", rate.units)
                put("against", rate.against)
                put("worth", rate.worth)
                put("date", rate.date)
                put("manual", rate.manual)
            })
        }
    })
    put("reset_rules", JSONObject().apply { resetRules.forEach { (card, rule) -> put(card, encodeResetRule(rule)) } })
    put("due_rules", JSONObject().apply { dueRules.forEach { (card, rule) -> put(card, encodeDueRule(rule)) } })
    put("categories", JSONObject(categories.json()))
    put("debts", JSONArray().apply {
        debts.forEach { debt ->
            put(JSONObject().put("id", debt.id).put("entry_id", debt.entryId).put("person", debt.person).put("currency", debt.currency)
                .put("amount", decimal(debt.amount, debt.currency).toPlainString()).put("paid", decimal(debt.paid, debt.currency).toPlainString())
                .put("date", debt.date).put("paid_on", debt.paidOn))
        }
    })
    put("savings", JSONArray().apply {
        savings.forEach { saving ->
            put(JSONObject().put("id", saving.id).put("name", saving.name).put("currency", saving.currency).put("due", saving.due)
                .put("target", decimal(saving.target, saving.currency).toPlainString()).put("saved", decimal(saving.saved, saving.currency).toPlainString()))
        }
    })
}.toString(2)

class Backup(
    val entries: List<Entry>, val cards: List<WalletCard>, val topups: List<Topup>, val goals: List<Goal>,
    val checks: List<DayCheck>, val rates: List<Rate>, val report: String, val resetRules: Map<String, CardResetRule>,
    val dueRules: Map<String, CardDueRule>, val categories: CategoryBook, val debts: List<Debt>, val savings: List<Saving>,
)

/** Reads a file written by [exportBackupJson]. All or nothing: a damaged file is refused before anything is stored. */
fun decodeBackup(text: String): Backup = try {
    val json = JSONObject(text.removePrefix("\uFEFF"))
    require(json.getString("format") == BACKUP_FORMAT)
    fun <T> read(key: String, decode: (JSONObject) -> T): List<T> =
        json.getJSONArray(key).let { rows -> List(rows.length()) { decode(rows.getJSONObject(it)) } }
    /** For tables that files from earlier versions do not have. */
    fun <T> readNew(key: String, decode: (JSONObject) -> T): List<T> = if (json.has(key)) read(key, decode) else emptyList()
    fun JSONObject.money(key: String, unit: String) = exactMinor(BigDecimal(getString(key)), unit)
    fun JSONObject.day(key: String) = optString(key).also { if (it.isNotEmpty()) LocalDate.parse(it) }
    Backup(
        entries = read("entries", ::decodeEntry).map { it.copy(sync = RESTORED) },
        cards = read("cards", ::decodeCard).map { it.copy(sync = RESTORED) },
        topups = read("topups", ::decodeTopup).map { it.copy(sync = RESTORED) },
        goals = read("goals") { row ->
            val unit = currencyCode(row.getString("currency"))
            Goal(unit, row.getString("category"), exactMinor(BigDecimal(row.getString("amount")), unit)).also { require(it.amount > 0) }
        },
        checks = json.getJSONArray("day_checks").let { days -> List(days.length()) { DayCheck(LocalDate.parse(days.getString(it)).toString()) } },
        rates = read("rates") { row ->
            Rate(
                currencyCode(row.getString("currency")), row.getString("units"), currencyCode(row.getString("against")), row.getString("worth"),
                LocalDate.parse(row.getString("date")).toString(), row.optBoolean("manual"),
            ).also { require(it.currency != it.against && BigDecimal(it.units).signum() > 0 && BigDecimal(it.worth).signum() > 0) }
        },
        report = json.optString("report_currency").let { if (it.isBlank()) "" else currencyCode(it) },
        // Files from version 1.4.0 have no rules.
        resetRules = json.optJSONObject("reset_rules")?.let { rules ->
            rules.keys().asSequence().mapNotNull { card -> decodeResetRule(rules.getString(card))?.let { card to it } }.toMap()
        }.orEmpty(),
        dueRules = json.optJSONObject("due_rules")?.let { rules ->
            rules.keys().asSequence().mapNotNull { card -> decodeDueRule(rules.getString(card))?.let { card to it } }.toMap()
        }.orEmpty(),
        categories = decodeCategories(json.optJSONObject("categories")?.toString()),
        debts = readNew("debts") { row ->
            val unit = currencyCode(row.getString("currency"))
            Debt(row.getString("id"), row.getString("entry_id"), row.getString("person"), row.money("amount", unit), unit,
                LocalDate.parse(row.getString("date")).toString(), row.money("paid", unit), row.day("paid_on"),
            ).also { require(it.person.isNotBlank() && it.amount > 0 && it.paid in 0..it.amount) }
        },
        savings = readNew("savings") { row ->
            val unit = currencyCode(row.getString("currency"))
            Saving(row.getString("id"), row.getString("name"), unit, row.money("target", unit), row.money("saved", unit), row.day("due"))
                .also { require(it.name.isNotBlank() && it.target > 0 && it.saved >= 0) }
        },
    )
} catch (_: Exception) {
    throw IllegalArgumentException("Tệp không phải bản sao lưu Sổ Ký Sự hoặc đã bị hỏng")
}
