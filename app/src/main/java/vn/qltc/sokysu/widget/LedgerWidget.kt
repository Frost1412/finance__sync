package vn.qltc.sokysu.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.exchange
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.stringsFor
import java.time.LocalDate
import java.time.ZonedDateTime

/** Added or resized: draws again. What it shows is decided by its [WidgetKind]. */
abstract class DeskWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        LedgerWidget.scope.launch {
            try {
                WidgetSetups.follow(context, intent)
                LedgerWidget.refresh(context.applicationContext, WidgetKind.of(this@DeskWidget))
            } finally { pending?.finish() }
        }
    }
}

class QuickWidget : DeskWidget()
class MonthWidget : DeskWidget()
class CategoriesWidget : DeskWidget()
class CardsWidget : DeskWidget()
class StreakWidget : DeskWidget()
class RecentWidget : DeskWidget()
class UpcomingWidget : DeskWidget()
class SavingsWidget : DeskWidget()

/**
 * The first widget, and the one that keeps all of them current. Redraws when the ledger or a setting changes, when the clock is moved, and once after midnight.
 * Always reads the real ledger; the sample one lives in memory and is unknown here.
 */
class LedgerWidget : DeskWidget() {
    companion object {
        private const val NEW_DAY = "vn.qltc.sokysu.widget.NEW_DAY"
        private const val HIDDEN = "widget_hide_amounts"
        private const val WINDOW = 10 * 60_000L
        internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        /** Reading and drawing are one step, so an older reading can never land on top of a newer one. */
        private val turn = Mutex()
        private var watched: LedgerDatabase? = null
        private var watching: Job? = null

        private fun prefs(context: Context) = context.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE)
        fun hidden(context: Context): Boolean = prefs(context).getBoolean(HIDDEN, false)
        fun hide(context: Context, value: Boolean) = prefs(context).edit().putBoolean(HIDDEN, value).apply()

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
            val ledger = database.invalidationTrackerFlow("Transactions", "Cards", "Goals", "DayChecks", "Rates", "Preferences", "CardTopups", "Savings").map {}
            watching = scope.launch {
                if (honorLauncher) launch { settings.onStart { emit(Unit) }.collect { dressPreviews(app) } }
                merge(ledger, settings).conflate().collect {
                    refresh(app)
                    // The first change shows at once; a sync that touches many rows is drawn a few times, not hundreds.
                    delay(250)
                }
            }
        }

        /** Draws every placed widget, or only those of one kind. */
        internal suspend fun refresh(context: Context, only: WidgetKind? = null) = turn.withLock {
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return@withLock
            val placed = WidgetKind.entries.associateWith { manager.getAppWidgetIds(it.component(context)) }.filterValues { it.isNotEmpty() }
            scheduleNewDay(context, placed.isNotEmpty())
            val wanted = placed.filterKeys { only == null || it == only }
            if (wanted.isEmpty()) return@withLock
            val data = widgetData(context)
            wanted.forEach { (kind, ids) ->
                ids.forEach { id ->
                    val own = data.with(WidgetSetups.load(context, id))
                    manager.updateAppWidget(id, everySize(manager.getAppWidgetOptions(id), kind.sizes) { kind.draw(context, own, it) })
                }
            }
        }

        /** After its settings were changed. Goes on when the page that asked for it is gone. */
        internal fun redraw(context: Context, kind: WidgetKind) { scope.launch { refresh(context, kind) } }

        internal suspend fun widgetData(context: Context): WidgetData {
            // The app may not have been opened since the phone started.
            NumberStyle.current = NumberStyle.of(prefs(context).getString(NumberStyle.KEY, null))
            val dao = LedgerDatabase.open(context).ledger()
            // The same queries, in the same order, as the snapshot behind Today.
            return WidgetData(
                dao.entries().first(), dao.cards().first(), dao.topups().first(), dao.goals().first(), dao.dayChecks().first(), dao.exchange().first(),
                dao.savings().first(), dao.preferences("").first(), LocalDate.now(), stringsFor(AppLang.saved(context)), hidden(context),
            )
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

/** For launchers that do not say how large they show it. */
internal val usualSizes = listOf(SizeF(110f, 110f), SizeF(250f, 110f), SizeF(250f, 180f))

/** Draws each size the launcher may show: portrait, landscape, and both halves of a foldable. */
internal fun everySize(options: Bundle, usual: List<SizeF> = usualSizes, draw: (SizeF) -> RemoteViews): RemoteViews {
    if (Build.VERSION.SDK_INT >= 31) {
        // Android refuses more than 16 variants.
        return RemoteViews(reported(options, usual).distinct().take(16).associateWith(draw))
    }
    return RemoteViews(
        draw(size(options, usual, AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)),
        draw(size(options, usual, AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)),
    )
}

private fun reported(options: Bundle, usual: List<SizeF>) = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java).orEmpty()
    .ifEmpty { honorSizes(options) }.ifEmpty { usual }

private fun size(options: Bundle, usual: List<SizeF>, width: String, height: String) =
    SizeF(options.getInt(width).toFloat().takeIf { it > 0 } ?: usual[1].width, options.getInt(height).toFloat().takeIf { it > 0 } ?: usual[1].height)

/** As large as the launcher shows it while the phone stands upright, which is the narrowest it gets. */
internal fun shownSize(options: Bundle, usual: List<SizeF>): SizeF =
    if (Build.VERSION.SDK_INT < 31) size(options, usual, AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    else reported(options, usual).let { sizes -> if (sizes == usual) usual[1] else sizes.minBy(SizeF::getWidth) }
