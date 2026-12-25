package vn.qltc.sokysu

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import vn.qltc.sokysu.data.CARD_DUE_PREFIX
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.Upcoming
import vn.qltc.sokysu.data.UpcomingKind
import vn.qltc.sokysu.data.decodeDueRule
import vn.qltc.sokysu.data.streak
import vn.qltc.sokysu.data.upcoming
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.stringsFor
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** One quiet evening notification, off until the user asks for it and silent once the day is closed. */
object Reminder {
    private const val CHANNEL = "close-day"
    private fun prefs(context: Context) = context.getSharedPreferences("reminder", Context.MODE_PRIVATE)

    fun time(context: Context): LocalTime? = prefs(context).getString("time", null)?.let(LocalTime::parse)

    fun set(context: Context, time: LocalTime?) {
        prefs(context).edit().apply { if (time == null) remove("time") else putString("time", time.toString()) }.apply()
        schedule(context, time)
    }

    fun nextAt(time: LocalTime, now: ZonedDateTime): ZonedDateTime =
        now.with(time).let { if (it > now) it else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone) }

    /** Inexact on purpose: a few minutes late is fine and needs no exact-alarm permission. */
    fun schedule(context: Context, time: LocalTime? = time(context)) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (time == null) alarms.cancel(intent)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
            nextAt(time, ZonedDateTime.now(ZoneId.systemDefault())).toInstant().toEpochMilli(), intent)
    }

    fun allowed(context: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    suspend fun notifyIfOpen(context: Context, today: LocalDate = LocalDate.now()) {
        if (!allowed(context)) return
        val dao = LedgerDatabase.open(context).ledger()
        val checks = dao.allDayChecks()
        val isClosed = today.toString() in checks
        val rules = dao.preferencesList(CARD_DUE_PREFIX).mapNotNull { pref ->
            decodeDueRule(pref.value)?.let { pref.name.removePrefix(CARD_DUE_PREFIX) to it }
        }.toMap()
        val dueSoon = upcoming(dao.allEntries(), dao.allCards(), rules, today, DUE_NOTICE_DAYS)
            .filter { it.kind != UpcomingKind.BILL || it.date <= today.plusDays(2) }
        if (isClosed && dueSoon.isEmpty()) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val run = streak(checks, today).current
        // No amounts: this can show on a locked screen.
        val s = stringsFor(AppLang.saved(context))
        val billHint = dueSoon.firstOrNull()?.let { first ->
            hint(first, today, s) + (if (dueSoon.size > 1) " (+${dueSoon.size - 1})" else "") + "."
        }
        val title = if (isClosed) when (dueSoon.first().kind) {
            UpcomingKind.BILL -> s.pick("Hóa đơn sắp đến hạn", "Upcoming bill")
            UpcomingKind.DUE -> s.pick("Sắp đến hạn trả thẻ", "Card payment due soon")
            UpcomingKind.STATEMENT -> s.pick("Thẻ sắp chốt sao kê", "Card statement coming up")
        } else s.pick("Chốt sổ hôm nay", "Close today")
        val text = when {
            isClosed && billHint != null -> billHint
            run > 0 -> s.pick("Một phút để giữ chuỗi $run ngày.", "One minute to keep your $run-day streak.") + (billHint?.let { " $it" }.orEmpty())
            else -> s.pick("Một phút xem lại các khoản hôm nay.", "One minute to review today.") + (billHint?.let { " $it" }.orEmpty())
        }
        manager.createNotificationChannel(NotificationChannel(CHANNEL, s.pick("Nhắc chốt sổ", "Evening reminder"), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(1, android.app.Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_flame).setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true).build())
    }

    private fun hint(item: Upcoming, today: LocalDate, s: AppStrings): String {
        val day = s.whenDue(item.date, today)
        return when (item.kind) {
            UpcomingKind.BILL -> s.pick("Sắp đến hạn: ${item.name}", "Due soon: ${item.name}")
            UpcomingKind.DUE -> s.pick("Trả thẻ ${item.name} $day", "Pay ${item.name} $day")
            UpcomingKind.STATEMENT -> s.pick("${item.name} chốt sao kê $day", "${item.name} statement closes $day")
        }
    }

    fun clear(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(1)
}

/** Fires for the alarm itself, and after a reboot or update because Android drops alarms then. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Reminder.time(context) == null) return
        Reminder.schedule(context)
        if (intent.action != null) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { Reminder.notifyIfOpen(context) } finally { pending.finish() }
        }
    }
}
