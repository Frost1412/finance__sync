package vn.qltc.sokysu.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import vn.qltc.sokysu.R
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.ui.Antique
import vn.qltc.sokysu.ui.AntiqueBright
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.InkDeep
import vn.qltc.sokysu.ui.Jade
import vn.qltc.sokysu.ui.JadeBright
import vn.qltc.sokysu.ui.Paper
import vn.qltc.sokysu.ui.Rose
import kotlin.math.roundToInt

private const val MEDIUM_WIDTH = 230f
internal const val SIDE = 14f

/** One widget at one exact size, in dp. Rows that do not fit are left out rather than squeezed. */
internal fun widgetViews(context: Context, face: WidgetFace, size: SizeF, s: AppStrings): RemoteViews =
    (if (size.width < MEDIUM_WIDTH) small(context, face, s) else medium(context, face, size, s)).apply {
        val density = context.resources.displayMetrics.density
        val side = (SIDE * density).roundToInt()
        val edge = (margin(size) * density).roundToInt()
        setViewPadding(R.id.widget_content, side, edge, side, edge)
        setTextColor(R.id.widget_title, face.color.toArgb())
        setTextViewText(R.id.widget_figure, face.figure)
        if (face.hidden) setContentDescription(R.id.widget_figure, s.pick("Đang ẩn số tiền", "Amount hidden"))
        setOnClickPendingIntent(android.R.id.background, openApp(context, null))
        setOnClickPendingIntent(R.id.widget_out, openApp(context, WidgetAction.ADD_EXPENSE))
    }

internal fun margin(size: SizeF) = if (size.height < 130) 6f else 12f

private fun small(context: Context, face: WidgetFace, s: AppStrings) = RemoteViews(context.packageName, R.layout.widget_small).apply {
    setTextViewText(R.id.widget_title, face.shortTitle)
    setContentDescription(R.id.widget_title, face.title)
    setContentDescription(R.id.widget_out, s.addTransactionCd)
}

private fun medium(context: Context, face: WidgetFace, size: SizeF, s: AppStrings) = RemoteViews(context.packageName, R.layout.widget_medium).apply {
    val density = context.resources.displayMetrics.density
    val scale = context.resources.configuration.fontScale
    // Title, a readable number and the buttons come first; the bar and the small print share what is left.
    var spare = size.height - 2 * margin(size) - 17 * scale - 28 - 50
    val bar = face.budget != null && spare >= 18
    if (bar) spare -= 18
    val detail = spare >= 2 + 17 * scale

    setTextViewText(R.id.widget_title, if (size.width / scale >= 300) face.title else face.shortTitle)
    setContentDescription(R.id.widget_title, face.title)
    setViewVisibility(R.id.widget_bar, if (bar) View.VISIBLE else View.GONE)
    if (bar) setImageViewBitmap(R.id.widget_bar, budgetBar(face.budget!!, ((size.width - 2 * SIDE) * density).roundToInt(), density))
    setViewVisibility(R.id.widget_detail, if (detail) View.VISIBLE else View.GONE)
    setTextViewText(R.id.widget_detail, face.detail)

    val closed = face.streak.closedToday
    val days = face.streak.current
    setInt(R.id.widget_streak, "setBackgroundResource", if (closed) R.drawable.widget_chip_closed else R.drawable.widget_chip_open)
    setInt(R.id.widget_flame, "setColorFilter", (if (closed) Jade else Antique).toArgb())
    setViewVisibility(R.id.widget_days, if (days > 0) View.VISIBLE else View.GONE)
    setTextViewText(R.id.widget_days, days.toString())
    setTextViewText(R.id.widget_close, if (closed) s.pick("Đã chốt", "Closed") else s.pick("Chốt sổ", "Close day"))
    setTextColor(R.id.widget_close, (if (closed) JadeBright else AntiqueBright).toArgb())
    setContentDescription(R.id.widget_streak, s.pick("Chuỗi ${s.days(days)}", "Streak: ${s.days(days)}") + ". " +
        if (closed) s.pick("Hôm nay đã chốt", "Today is closed") else s.pick("Chốt sổ hôm nay", "Close today"))
    setOnClickPendingIntent(R.id.widget_streak, openApp(context, WidgetAction.CLOSE_DAY.takeUnless { closed }))

    // The same signs as in the journal.
    listOf(Triple(R.id.widget_out, "−", s.pick("Tiền ra", "Money out")), Triple(R.id.widget_in, "+", s.kindTitle(Kind.INCOME))).forEach { (id, sign, label) ->
        setTextViewText(id, "$sign\u00a0$label")
        setContentDescription(id, label)
    }
    setOnClickPendingIntent(R.id.widget_in, openApp(context, WidgetAction.ADD_INCOME))
}

/** The same bar as on Today: fill = money used, tick = where the calendar stands. */
private fun budgetBar(budget: BudgetStatus, width: Int, density: Float): Bitmap {
    val height = 14 * density
    val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.roundToInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val color = when { budget.over -> Rose; budget.tight -> Antique; else -> Jade }
    fun bar(end: Float) = canvas.drawRoundRect(0f, 3 * density, end, 11 * density, 4 * density, 4 * density, paint)
    paint.color = color.copy(alpha = .22f).toArgb()
    bar(width.toFloat())
    paint.color = color.toArgb()
    val fill = budget.used.coerceIn(0f, 1f)
    if (fill > 0) bar(maxOf(width * fill, 8 * density))
    val x = (width * budget.elapsed).coerceIn(density, width - density)
    for ((tick, half) in listOf(InkDeep to 2.5f, Paper to 1f)) {
        paint.color = tick.toArgb()
        canvas.drawRect(x - half * density, 0f, x + half * density, height, paint)
    }
    return bitmap
}
