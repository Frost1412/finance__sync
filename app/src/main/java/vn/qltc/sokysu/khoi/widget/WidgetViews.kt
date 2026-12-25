package vn.qltc.sokysu.khoi.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import kotlin.math.ceil
import kotlin.math.roundToInt
import vn.qltc.sokysu.R
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.khoi.ef.splitAmount
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.openApp

private const val MEDIUM_WIDTH = 230f
private const val SIDE = 14f
private const val BUTTONS = 44f
/** Less than this and the number stops being the first thing seen. */
private const val LEAST_TOP = 62f

/**
 * One widget at one exact size, in dp. Rows that do not fit are left out rather than squeezed.
 * Colours come from resources only, never from here: the launcher then switches between light and dark without the app.
 */
internal fun widgetViews(context: Context, face: WidgetFace, size: SizeF, s: AppStrings): RemoteViews =
    (if (size.width < MEDIUM_WIDTH) small(context, face, size, s) else medium(context, face, size, s)).apply {
        setOnClickPendingIntent(android.R.id.background, openApp(context, null))
        setOnClickPendingIntent(R.id.widget_out, openApp(context, WidgetAction.ADD_EXPENSE))
    }

private fun small(context: Context, face: WidgetFace, size: SizeF, s: AppStrings) = RemoteViews(context.packageName, R.layout.khoi_small).apply {
    // The button keeps a size a thumb can hit; the number gets the rest.
    val button = (size.height - 74f).coerceIn(46f, 72f)
    headline(context, face, size.height - button, 46f, s, long = false) { size.width - 2 * SIDE }
    setContentDescription(R.id.widget_out, s.addTransactionCd)
}

private fun medium(context: Context, face: WidgetFace, size: SizeF, s: AppStrings) = RemoteViews(context.packageName, R.layout.khoi_medium).apply {
    val density = context.resources.displayMetrics.density
    val line = 18 * context.resources.configuration.fontScale + 8
    // The number and the buttons come first; the bar and the small print share what is left.
    var top = size.height - BUTTONS
    val bar = face.budget != null && top - 22 >= LEAST_TOP
    if (bar) top -= 22
    val detail = top - line - (if (bar) 0 else 5) >= LEAST_TOP
    if (detail) top -= line + if (bar) 0 else 5

    val slab = minOf(top, 104f)
    val across = slab * 138 / 84
    setViewPadding(R.id.widget_top, 0, 0, 0, ((top - slab) * density).toInt())
    headline(context, face, slab, if (slab > 92) 60f else 50f, s, long = true) { y -> size.width - SIDE - across * (.62f + .38f * y / slab) - 8 }

    setViewVisibility(R.id.widget_lines, if (bar || detail) View.VISIBLE else View.GONE)
    setViewPadding(R.id.widget_lines, (SIDE * density).roundToInt(), ((if (bar) 5 else 2) * density).roundToInt(), (SIDE * density).roundToInt(), ((if (detail) 8 else 3) * density).roundToInt())
    setViewVisibility(R.id.widget_bar, if (bar) View.VISIBLE else View.GONE)
    if (bar) budgetBar(face.budget!!, (size.width - 2 * SIDE) * density, density)
    setViewVisibility(R.id.widget_detail, if (detail) View.VISIBLE else View.GONE)
    setTextViewText(R.id.widget_detail, face.detail)

    val closed = face.streak.closedToday
    val days = face.streak.current
    val close = if (closed) s.pick("Đã chốt", "Closed") else s.pick("Chốt sổ", "Close day")
    setImageViewResource(R.id.widget_flame, if (closed) R.drawable.khoi_closed else R.drawable.khoi_flame)
    setViewVisibility(R.id.widget_days, if (days > 0) View.VISIBLE else View.GONE)
    setTextViewText(R.id.widget_days, days.toString())
    setTextViewTextSize(R.id.widget_days, TypedValue.COMPLEX_UNIT_DIP, slab * (if (days > 99) .3f else .43f))
    setTextViewText(R.id.widget_close, close)
    setTextViewTextSize(R.id.widget_close, TypedValue.COMPLEX_UNIT_DIP, fitted(close, 13 * grown(context), across * .8f - 12))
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

/** The number and its label within [height] dp, the number at most [most] tall. [room] is the width that is free down to a given depth. */
private fun RemoteViews.headline(context: Context, face: WidgetFace, height: Float, most: Float, s: AppStrings, long: Boolean, room: (Float) -> Float) {
    val density = context.resources.displayMetrics.density
    fun px(dp: Float) = (dp * density).roundToInt()
    val roomy = height >= 74
    val top = if (roomy) 10f else 5f
    val label = 11.5f * grown(context)
    val tag = maxOf(19f, label * 1.4f)
    val digits = ((height - top - (if (roomy) 10 else 4) - tag - 3) / .8f).coerceIn(16f, most)
    // The label stands clear of the plate of squares, 48 dp tall, where there is room for that.
    val gap = if (roomy) (height - top - digits * .8f - tag - 1).coerceIn(10f, maxOf(10f, 50 - digits * .8f)) else 4f
    val foot = top + digits * .8f + gap + tag
    val number = figure(context, face.figure, digits * density, room(top + digits * .8f) * density)
    setImageViewBitmap(R.id.widget_figure, number)
    setContentDescription(R.id.widget_figure, if (face.hidden) s.pick("Đang ẩn số tiền", "Amount hidden") else face.figure)
    // An amount that had to shrink leaves its height empty, so that the label stays where it always is.
    val spare = px(digits * .8f) - number.height
    setViewPadding(R.id.widget_figure, 0, spare / 2, 0, px(gap) + spare - spare / 2)
    setViewVisibility(R.id.widget_grid, if (roomy) View.VISIBLE else View.GONE)
    setViewPadding(R.id.widget_head, px(SIDE), px(top), 0, px((height - foot).coerceAtLeast(0f)))

    val wide = room(foot) - 14
    val title = if (long && fitted(face.title, label, wide) > label * .9f) face.title else face.shortTitle
    listOf(R.id.widget_title to !face.alarm, R.id.widget_alarm to face.alarm).forEach { (id, on) ->
        setViewVisibility(id, if (on) View.VISIBLE else View.GONE)
        if (!on) return@forEach
        setTextViewText(id, title)
        setContentDescription(id, face.title)
        setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, fitted(title, label, wide))
    }
}

/** The text setting, as far as a widget can follow it before labels push the number out. */
internal fun grown(context: Context) = context.resources.configuration.fontScale.coerceIn(.85f, 1.3f)

/** The size, at most [most], at which a bold [text] is no wider than [room]. The launcher's own font may run a little wider. */
internal fun fitted(text: String, most: Float, room: Float): Float {
    val width = Paint().apply { typeface = Typeface.DEFAULT_BOLD; textSize = 100f }.measureText(text) * 1.04f / 100
    return minOf(most, room / width)
}

/**
 * An amount in the kit's heavy digits, which no launcher has, set like EfNumber: cents and the currency small and raised.
 * Only its shape: the layout tints it, so it follows the launcher into dark mode.
 */
internal fun figure(context: Context, text: String, size: Float, room: Float): Bitmap {
    if (text == MASK) return dots(context, minOf(size, room / 2))
    val (whole, tail) = splitAmount(text).let { (whole, tail) -> whole to tail.trimStart() }
    val heavy = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = context.resources.getFont(R.font.harmonyos_sans_black); fontFeatureSettings = "tnum" }
    fun main(px: Float) = heavy.apply { textSize = px; letterSpacing = -.05f }
    fun rest(px: Float) = heavy.apply { textSize = px * .42f; letterSpacing = -.02f }
    fun width(px: Float) = main(px).measureText(whole) + if (tail.isEmpty()) 0f else rest(px).measureText(tail) + px * .03f
    val px = minOf(size, size * room / width(size) * .99f)
    return shape(context, width(px), px * .8f) {
        // Android puts half of the letter spacing in front of the first digit.
        drawText(whole, px * .025f, px * .7925f, main(px))
        val start = main(px).measureText(whole) + px * .03f
        if (tail.isNotEmpty()) drawText(tail, start, px * .42f * .8925f, rest(px))
    }
}

/** One dot for each sign of [MASK], closer together than the font would set them. */
private fun dots(context: Context, size: Float) = shape(context, size * 1.95f, size * .8f) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    MASK.indices.forEach { drawCircle(size * (.17f + .4f * it), size * .45f, size * .15f, paint) }
}

internal fun shape(context: Context, width: Float, height: Float, draw: Canvas.() -> Unit): Bitmap =
    Bitmap.createBitmap(ceil(width).toInt().coerceAtLeast(1), ceil(height).toInt().coerceAtLeast(1), Bitmap.Config.ALPHA_8).also {
        it.density = context.resources.displayMetrics.densityDpi
        Canvas(it).draw()
    }

/** The same bar as on Today: fill = money used, tick = where the calendar stands. */
private fun RemoteViews.budgetBar(budget: BudgetStatus, width: Float, density: Float) {
    setViewVisibility(R.id.widget_used, if (budget.over) View.GONE else View.VISIBLE)
    setViewVisibility(R.id.widget_over, if (budget.over) View.VISIBLE else View.GONE)
    setProgressBar(R.id.widget_used, 1000, (budget.used.coerceIn(0f, 1f) * 1000).roundToInt(), false)
    setViewPadding(R.id.widget_tick, (width * budget.elapsed - 3 * density).coerceIn(0f, width - 6 * density).roundToInt(), 0, 0, 0)
}
