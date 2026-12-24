package vn.qltc.sokysu.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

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
): String = JSONObject().apply {
    put("format", "so-ky-su-backup-v1")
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
            })
        }
    })
}.toString(2)
