package vn.qltc.sokysu.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import vn.qltc.sokysu.MainActivity

/** Everything the widget may ask of the app. Each only opens a screen; saving always stays a tap inside the app. */
enum class WidgetAction {
    ADD_EXPENSE, ADD_INCOME, CLOSE_DAY;

    val id = "vn.qltc.sokysu.widget.$name"

    companion object {
        /** MainActivity is exported, so only the action is compared and nothing else in the intent is read. */
        fun of(intent: Intent?): WidgetAction? {
            // Reopening from Recents replays the first intent of the task; that tap was answered long ago.
            if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
            return entries.firstOrNull { it.id == intent.action }
        }
    }
}

/** Without an [action] this is the same as tapping the app icon. */
internal fun openApp(context: Context, action: WidgetAction?): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).setAction(action?.id ?: Intent.ACTION_MAIN)
        // An app that is already open gets onNewIntent instead of a second copy of itself.
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    if (action == null) intent.addCategory(Intent.CATEGORY_LAUNCHER)
    return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
