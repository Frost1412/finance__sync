package vn.qltc.sokysu.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.util.SizeF
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.ui.AppStrings

/*
 * What is different on Honor phones, and only there. Their launcher puts a new widget on a page at the far end of the home screen
 * and returns to the app at once, so it looks as if nothing had happened. Its dialog knows no other pictures than those named in
 * res/xml, not even the ones an app hands to Android 15, and those are of the classic skin. Every other phone keeps the usual way:
 * nothing in this file runs there.
 */
internal val honorLauncher: Boolean get() = Build.MANUFACTURER.equals("HONOR", ignoreCase = true)

// ——— How large a widget is ———

/** The margin around a widget is part of its cells but not of its size. */
private const val MARGIN = 16
private const val WIDER = 1.078f
private const val LOWER = .99f

/**
 * Their launcher leaves out the list of sizes that Android 12 asks for and only fills in the least and the most, as before. What it
 * says is not quite what it does either: measured on MagicOS 10, a cell is 86 dp wide where it reports 80, and a hair lower. Android
 * takes the largest one that fits, so the reported size stays in the list for phones that do as they say.
 */
internal fun honorSizes(options: Bundle): List<SizeF> {
    if (!honorLauncher) return emptyList()
    fun dp(name: String) = options.getInt(name).toFloat()
    val (narrow, wide) = dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) to dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
    val (low, high) = dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) to dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    if (minOf(narrow, wide, low, high) <= 0) return emptyList()
    val upright = SizeF(((narrow + MARGIN) * WIDER - MARGIN).toInt().toFloat(), ((high + MARGIN) * LOWER - MARGIN).toInt().toFloat())
    return listOf(upright, SizeF(narrow, high), SizeF(wide, low))
}

// ——— Saying that it worked ———

private const val PLACED = ".widget.PLACED"

/** To be given along with a request for a new widget: the user is told once the launcher has really placed it. Null on every other phone. */
@Composable
internal fun rememberPlacedNotice(s: AppStrings): PendingIntent? {
    if (!honorLauncher) return null
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val message by rememberUpdatedState(s.pick("Đã thêm widget. Nếu chưa thấy, vuốt tới trang cuối màn hình chính.",
        "Widget added. If you cannot see it, swipe to the last page of your home screen."))
    val action = context.packageName + PLACED
    DisposableEffect(context, owner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(from: Context, intent: Intent) {
                // The dialog of the launcher is still in front; Android may drop a toast from behind it.
                owner.lifecycleScope.launch { owner.lifecycle.withResumed { Toast.makeText(context, message, Toast.LENGTH_LONG).show() } }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return remember(context) {
        PendingIntent.getBroadcast(context, 0, Intent(action).setPackage(context.packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

// ——— Pictures in the skin of the app ———

/** Each receiver in the manifest names a second description under this, the same but for its picture. */
internal const val BLOCK_INFO = "vn.qltc.sokysu.widget.BLOCK"
private const val WORN = "skin"

/** Points the launcher to the pictures of the skin in use. Android remembers it over restarts and updates, so it is told only of changes. */
internal fun dressPreviews(context: Context) {
    if (!honorLauncher || Build.VERSION.SDK_INT < 28) return
    val manager = context.getSystemService(AppWidgetManager::class.java) ?: return
    val told = context.getSharedPreferences("widget_previews", Context.MODE_PRIVATE)
    val skin = Skin.saved(context)
    if (told.getString(WORN, null) == skin.code) return
    // A picture is not worth a crash. Without this the launcher goes on showing the classic one.
    runCatching { WidgetKind.entries.forEach { manager.updateAppWidgetProviderInfo(it.component(context), BLOCK_INFO.takeIf { skin == Skin.BLOCK }) } }
        .onSuccess { told.edit().putString(WORN, skin.code).apply() }
}

@get:DrawableRes
internal val WidgetKind.blockPreview get() = when (this) {
    WidgetKind.DAY -> R.drawable.khoi_preview_day
    WidgetKind.QUICK -> R.drawable.khoi_preview_quick
    WidgetKind.MONTH -> R.drawable.khoi_preview_month
    WidgetKind.CATEGORIES -> R.drawable.khoi_preview_categories
    WidgetKind.CARDS -> R.drawable.khoi_preview_cards
    WidgetKind.STREAK -> R.drawable.khoi_preview_streak
    WidgetKind.RECENT -> R.drawable.khoi_preview_recent
    WidgetKind.UPCOMING -> R.drawable.khoi_preview_upcoming
    WidgetKind.SAVINGS -> R.drawable.khoi_preview_savings
}

/** The same picture for the app itself, in the language of the app; null while it is being read. */
@Composable
internal fun rememberBlockPreview(kind: WidgetKind, s: AppStrings): ImageBitmap? {
    val context = LocalContext.current
    val setup = LocalConfiguration.current
    val image by produceState<ImageBitmap?>(null, kind, s.lang, setup) {
        value = withContext(Dispatchers.IO) {
            val spoken = Configuration(setup).apply { setLocales(LocaleList(Locale.forLanguageTag(s.lang.code))) }
            BitmapFactory.decodeResource(context.createConfigurationContext(spoken).resources, kind.blockPreview)?.asImageBitmap()
        }
    }
    return image
}
