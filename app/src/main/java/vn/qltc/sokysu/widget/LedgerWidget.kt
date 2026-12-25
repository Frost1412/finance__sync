package vn.qltc.sokysu.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.os.BundleCompat
import androidx.room.invalidationTrackerFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.exchange
import vn.qltc.sokysu.data.overviewOf
import vn.qltc.sokysu.khoi.widget.widgetFace as blockFace
import vn.qltc.sokysu.khoi.widget.widgetViews as blockViews
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.stringsFor
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Redraws when the ledger or a setting changes, when the clock is moved, and once after midnight.
 * Always reads the real ledger; the sample one lives in memory and is unknown here.
 */
class LedgerWidget : AppWidgetProvider() {
    /** Added, resized, removed, rebooted, new day, new time zone: the answer is always to draw again. */
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try { refresh(context.applicationContext) } finally { pending?.finish() }
        }
    }

    companion object {
        private const val NEW_DAY = "vn.qltc.sokysu.widget.NEW_DAY"
        private const val HIDDEN = "widget_hide_amounts"
        private const val WINDOW = 10 * 60_000L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        /** Reading and drawing are one step, so an older reading can never land on top of a newer one. */
        private val turn = Mutex()
        private var watched: LedgerDatabase? = null
        private var watching: Job? = null

        private fun prefs(context: Context) = context.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE)
        fun hidden(context: Context): Boolean = prefs(context).getBoolean(HIDDEN, false)
        fun hide(context: Context, value: Boolean) = prefs(context).edit().putBoolean(HIDDEN, value).apply()

        internal fun component(context: Context) = ComponentName(context, LedgerWidget::class.java)

        /** Follows the ledger and the app settings for as long as the process lives; calling it again is harmless. */
        @Synchronized
        fun watch(context: Context) {
            val app = context.applicationContext
            val database = LedgerDatabase.open(app)
            if (database === watched) return
            watched = database
            watching?.cancel()
            val settings = callbackFlow<Unit> {
                val listener = OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
                prefs(app).registerOnSharedPreferenceChangeListener(listener)
                awaitClose { prefs(app).unregisterOnSharedPreferenceChangeListener(listener) }
            }
            val ledger = database.invalidationTrackerFlow("Transactions", "Cards", "Goals", "DayChecks", "Rates", "Preferences").map {}
            watching = scope.launch {
                merge(ledger, settings).conflate().collect {
                    refresh(app)
                    // The first change shows at once; a sync that touches many rows is drawn a few times, not hundreds.
                    delay(250)
                }
            }
        }

        suspend fun refresh(context: Context) = turn.withLock {
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return@withLock
            val ids = manager.getAppWidgetIds(component(context))
            scheduleNewDay(context, ids.isNotEmpty())
            if (ids.isEmpty()) return@withLock
            val s = stringsFor(AppLang.saved(context))
            val dao = LedgerDatabase.open(context).ledger()
            // The same queries, in the same order, as the snapshot behind Today.
            val view = overviewOf(dao.entries().first(), dao.cards().first(), dao.goals().first(), dao.dayChecks().first(), LocalDate.now(), s, dao.exchange().first())
            val draw: (SizeF) -> RemoteViews = when (Skin.saved(context)) {
                Skin.CLASSIC -> widgetFace(view, hidden(context), s).let { face -> { widgetViews(context, face, it, s) } }
                Skin.BLOCK -> blockFace(view, hidden(context), s).let { face -> { blockViews(context, face, it, s) } }
            }
            ids.forEach { id -> manager.updateAppWidget(id, everySize(manager.getAppWidgetOptions(id), draw)) }
        }

        internal fun nextDay(now: ZonedDateTime): ZonedDateTime = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)

        /** Neither exact nor a wake-up: a phone asleep at midnight redraws when its screen next turns on. */
        private fun scheduleNewDay(context: Context, needed: Boolean) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val intent = PendingIntent.getBroadcast(context, 0, Intent(context, LedgerWidget::class.java).setAction(NEW_DAY),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            if (needed) alarms.setWindow(AlarmManager.RTC, nextDay(ZonedDateTime.now()).toInstant().toEpochMilli(), WINDOW, intent)
            else alarms.cancel(intent)
        }
    }
}

/** Draws each size the launcher may show: portrait, landscape, and both halves of a foldable. */
internal fun everySize(options: Bundle, draw: (SizeF) -> RemoteViews): RemoteViews {
    if (Build.VERSION.SDK_INT >= 31) {
        val sizes = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java).orEmpty()
            .ifEmpty { listOf(SizeF(110f, 110f), SizeF(250f, 110f), SizeF(250f, 180f)) }
        // Android refuses more than 16 variants.
        return RemoteViews(sizes.distinct().take(16).associateWith(draw))
    }
    fun size(width: String, height: String) =
        SizeF(options.getInt(width).toFloat().takeIf { it > 0 } ?: 250f, options.getInt(height).toFloat().takeIf { it > 0 } ?: 110f)
    return RemoteViews(
        draw(size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)),
        draw(size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)),
    )
}
