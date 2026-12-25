package vn.qltc.sokysu

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.LedgerDao
import vn.qltc.sokysu.data.REPORT
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.currenciesByUse
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.rateOf
import vn.qltc.sokysu.ui.AppLang
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.net.URI
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.net.ssl.HttpsURLConnection

/** Keeps the reference rate of every currency in use fresh in the background around 03:30 AM daily. */
object RateSync {
    val SYNC_TIME: LocalTime = LocalTime.of(3, 30)
    private const val AUTO = "rate_auto_update"
    /** Always asked for in the same currency, so the service never learns which ones this ledger uses. */
    private const val BASE = "EUR"

    private fun prefs(context: Context) = context.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE)
    fun enabled(context: Context): Boolean = prefs(context).getBoolean(AUTO, true)

    fun enable(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(AUTO, value).apply()
        schedule(context, value)
    }

    fun nextRun(now: ZonedDateTime, time: LocalTime = SYNC_TIME): ZonedDateTime =
        now.with(time).let { if (it > now) it else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone) }

    fun schedule(context: Context, wanted: Boolean = enabled(context)) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context,
            330,
            Intent(context, RateSyncReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!wanted) return alarms.cancel(intent)
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            nextRun(ZonedDateTime.now(ZoneId.systemDefault())).toInstant().toEpochMilli(),
            intent,
        )
    }

    /** How much of each currency one [BASE] buys, from open.er-api.com (no key required). */
    suspend fun fetchTable(): Map<String, BigDecimal> = withContext(Dispatchers.IO) {
        val conn = (URI("https://open.er-api.com/v6/latest/$BASE").toURL().openConnection() as HttpsURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = false
        }
        try {
            parseTable(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseTable(body: String): Map<String, BigDecimal> {
        val json = JSONObject(body)
        check(json.optString("result") == "success") { "bad-response" }
        val rates = json.getJSONObject("rates")
        return rates.keys().asSequence().mapNotNull { code ->
            rates.optDouble(code).takeIf { it.isFinite() && it > 0 }?.let { code to BigDecimal.valueOf(it) }
        }.toMap()
    }

    /** What one [from] is worth in [to], or null when the table lacks one of them. Small figures keep enough digits to stay exact. */
    internal fun cross(table: Map<String, BigDecimal>, from: String, to: String): BigDecimal? {
        val value = (table[to] ?: return null).divide(table[from] ?: return null, MathContext.DECIMAL64)
        val scale = when {
            value >= BigDecimal(100) -> if (fractionDigits(to) == 0) 0 else 2
            value >= BigDecimal.ONE -> 4
            else -> 6
        }
        return value.setScale(scale, RoundingMode.HALF_UP).takeIf { it.signum() > 0 }
    }

    suspend fun fetchRate(from: String, to: String): BigDecimal =
        checkNotNull(cross(fetchTable(), from.trim().uppercase(), to.trim().uppercase())) { "bad-rate" }

    /** Which currencies need a new rate against [report]. One the user typed, or that rests on a typed one, is theirs. */
    internal fun outdated(rates: List<Rate>, used: Collection<String>, report: String, today: LocalDate, force: Boolean): List<String> {
        val exchange = Exchange(rates, report)
        // EUR and VND are shown side by side everywhere, so both are always wanted.
        return (used + listOf("EUR", "VND")).distinct().filter { code ->
            val current = exchange.quote(code, report)
            code != report && current?.manual != true && (force || current == null || current.date < today.toString())
        }
    }

    private suspend fun report(dao: LedgerDao, used: List<String>) = dao.preferenceValue(REPORT).orEmpty().ifEmpty { used.firstOrNull() ?: BASE }

    /** Updates every reference rate that is missing, older than [today], or all of them with [force]. Does nothing while switched off. */
    suspend fun refreshIfStale(
        context: Context,
        force: Boolean = false,
        today: LocalDate = LocalDate.now(),
        fetch: suspend () -> Map<String, BigDecimal> = ::fetchTable,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!enabled(context)) return@withContext false
        val dao = LedgerDatabase.open(context).ledger()
        val booked = currenciesByUse(dao.allEntries(), today)
        val report = report(dao, booked)
        val used = booked + dao.allCards().map { it.currency } + dao.allRates().flatMap { listOf(it.currency, it.against) }
        if (outdated(dao.allRates(), used, report, today, force).isEmpty()) return@withContext false
        runCatching {
            val table = fetch()
            // Read again: a rate may have been typed while the answer was on its way.
            outdated(dao.allRates(), used, report, today, force).forEach { code ->
                // The larger figure is the one people know: 1 EUR = 27.500 VND rather than 1 VND = 0,000036 EUR.
                val turned = (table[report] ?: return@forEach) < (table[code] ?: return@forEach)
                val (one, other) = if (turned) report to code else code to report
                cross(table, one, other)?.let { dao.quote(rateOf(one, other, it, code, today)) }
            }
            true
        }.getOrDefault(false)
    }
}

/** Runs silently around 03:30 AM daily, and reschedules itself after reboot or app update. */
class RateSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        RateSync.schedule(context)
        if (intent.action != null) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { RateSync.refreshIfStale(context, force = true) } finally { pending.finish() }
        }
    }
}
