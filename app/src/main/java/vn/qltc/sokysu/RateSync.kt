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
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.rateOf
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.net.ssl.HttpsURLConnection

/** Keeps the EUR <-> VND reference rate fresh in the background around 03:30 AM daily. */
object RateSync {
    val SYNC_TIME: LocalTime = LocalTime.of(3, 30)

    fun nextRun(now: ZonedDateTime, time: LocalTime = SYNC_TIME): ZonedDateTime =
        now.with(time).let { if (it > now) it else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone) }

    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context,
            330,
            Intent(context, RateSyncReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            nextRun(ZonedDateTime.now(ZoneId.systemDefault())).toInstant().toEpochMilli(),
            intent,
        )
    }

    /** Shared HTTPS rate lookup against open.er-api.com (no key required). */
    suspend fun fetchRate(from: String, to: String): BigDecimal = withContext(Dispatchers.IO) {
        val base = from.trim().uppercase()
        val target = to.trim().uppercase()
        val endpoint = URI("https://open.er-api.com/v6/latest/$base").toURL()
        val conn = (endpoint.openConnection() as HttpsURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = false
        }
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            check(json.optString("result") == "success") { "bad-response" }
            val value = json.getJSONObject("rates").getDouble(target)
            check(value > 0.0 && value.isFinite()) { "bad-rate" }
            val scale = if (fractionDigits(target) == 0 && value >= 100) 0 else if (value >= 100) 2 else 4
            BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP)
        } finally {
            conn.disconnect()
        }
    }

    /** Updates EUR <-> VND when missing, older than [today], or when [force] is true. A rate the user typed is never replaced. */
    suspend fun refreshIfStale(
        context: Context,
        force: Boolean = false,
        today: LocalDate = LocalDate.now(),
    ): Boolean = withContext(Dispatchers.IO) {
        val dao = LedgerDatabase.open(context).ledger()
        val current = Exchange(dao.allRates()).quote("EUR", "VND")
        if (current?.manual == true) return@withContext false
        if (!force && current != null && current.date >= today.toString()) return@withContext false
        runCatching {
            val value = fetchRate("EUR", "VND")
            dao.quote(rateOf("EUR", "VND", value, "VND", today))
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
