package vn.qltc.sokysu.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import vn.qltc.sokysu.MainActivity

/** Everything a widget may ask of the app. Each only opens a screen; saving always stays a tap inside the app. */
enum class WidgetAction {
    ADD_EXPENSE, ADD_INCOME, CLOSE_DAY, JOURNAL, ANALYSIS, CARDS, GOALS;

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

/** An action, with the category to start a new expense in. Only a suggestion: the app uses it if it knows the name. */
data class WidgetRequest(val action: WidgetAction, val category: String = "") {
    companion object {
        private const val SCHEME = "sokysu"

        fun data(category: String): Uri = Uri.Builder().scheme(SCHEME).authority("category").appendPath(category).build()

        fun of(intent: Intent?): WidgetRequest? {
            val action = WidgetAction.of(intent) ?: return null
            val name = intent?.data?.takeIf { action == WidgetAction.ADD_EXPENSE && it.scheme == SCHEME }?.lastPathSegment
            return WidgetRequest(action, name.orEmpty())
        }
    }
}

/** Without an [action] this is the same as tapping the app icon. */
internal fun openApp(context: Context, action: WidgetAction?, category: String = ""): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).setAction(action?.id ?: Intent.ACTION_MAIN)
        // An app that is already open gets onNewIntent instead of a second copy of itself.
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    if (action == null) intent.addCategory(Intent.CATEGORY_LAUNCHER)
    // Part of the address, because extras alone would not keep two buttons apart.
    if (category.isNotEmpty()) intent.setData(WidgetRequest.data(category))
    return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
