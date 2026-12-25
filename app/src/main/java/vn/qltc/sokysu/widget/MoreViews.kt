package vn.qltc.sokysu.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.IdRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.ui.Rose
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.ui.Antique
import vn.qltc.sokysu.ui.AntiqueBright
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.Jade
import vn.qltc.sokysu.ui.JadeBright
import vn.qltc.sokysu.ui.OutlineInk
import vn.qltc.sokysu.ui.Paper
import kotlin.math.roundToInt

private const val BUTTON = 44
private const val GAP = 8

private fun Context.scale() = resources.configuration.fontScale
private fun RemoteViews.show(@IdRes id: Int, visible: Boolean) = setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

private fun RemoteViews.frame(context: Context, edge: Float, open: WidgetAction?) {
    val density = context.resources.displayMetrics.density
    val side = (SIDE * density).roundToInt()
    val top = (edge * density).roundToInt()
    setViewPadding(R.id.widget_content, side, top, side, top)
    setOnClickPendingIntent(android.R.id.background, openApp(context, open))
}

/** As many whole rows as fit; a button only where two rows still remain above it. */
internal fun Skin.listViews(context: Context, face: ListFace, size: SizeF, s: AppStrings) = RemoteViews(context.packageName, if (this == Skin.BLOCK) R.layout.khoi_list else R.layout.widget_list).apply {
    val scale = context.scale()
    frame(context, margin(size), face.open)
    val width = size.width - 2 * SIDE
    setTextViewText(R.id.widget_title, if (width / scale / (if (face.total == null) 1f else 2f) >= 150) face.title else face.shortTitle)
    setContentDescription(R.id.widget_title, face.title)
    val block = this@listViews == Skin.BLOCK
    fun ink(color: Color) = if (!block) color.toArgb() else context.getColor(
        if (color == Rose) R.color.khoi_warning else R.color.khoi_text
    )
    if (!block) setTextColor(R.id.widget_title, face.color.toArgb())
    show(R.id.widget_total, face.total != null)

    val hasLead = face.rows.any { it.lead.isNotEmpty() }
    val hasDot = face.rows.any { it.dot != null }
    val column = (width - (if (hasLead) 44 * scale else 0f) - (if (hasDot) 16 else 0)) / 2
    fun RemoteViews.amount(@IdRes id: Int, value: Amount, narrow: Boolean) {
        setTextViewText(id, if (narrow) value.short else value.full)
        setContentDescription(id, if (value.full == MASK) s.pick("Đang ẩn số tiền", "Amount hidden") else value.full)
    }
    face.total?.let { amount(R.id.widget_total, it, width / 2 < 90) }

    val row = 24 * scale + if (face.rows.any { it.progress != null }) 7 else 0
    var room = size.height - 2 * margin(size) - 17 * scale - 4
    val button = face.button && (room - BUTTON - 6 >= 2 * row || face.rows.isEmpty() && room - BUTTON - 6 >= row)
    if (button) room -= BUTTON + 6
    show(R.id.widget_out, button)
    if (button) {
        setTextViewText(R.id.widget_out, "−\u00a0" + s.pick("Tiền ra", "Money out"))
        setOnClickPendingIntent(R.id.widget_out, openApp(context, WidgetAction.ADD_EXPENSE))
    }

    show(R.id.widget_empty, face.rows.isEmpty())
    show(R.id.widget_rows, face.rows.isNotEmpty())
    setTextViewText(R.id.widget_empty, face.empty)
    removeAllViews(R.id.widget_rows)
    face.rows.take((room / row).toInt().coerceIn(1, WidgetData.LINES)).forEach { item ->
        addView(R.id.widget_rows, RemoteViews(context.packageName, if (this@listViews == Skin.BLOCK) R.layout.khoi_row else R.layout.widget_row).apply {
            show(R.id.widget_row_dot, item.dot != null)
            item.dot?.let { setInt(R.id.widget_row_dot, "setColorFilter", it.toArgb()) }
            show(R.id.widget_row_lead, item.lead.isNotEmpty())
            setTextViewText(R.id.widget_row_lead, item.lead)
            setTextViewText(R.id.widget_row_label, item.label)
            // Without an amount the name carries the warning.
            if (item.value.full.isEmpty()) setTextColor(R.id.widget_row_label, ink(item.color))
            show(R.id.widget_row_value, item.value.full.isNotEmpty())
            amount(R.id.widget_row_value, item.value, column < 90)
            setTextColor(R.id.widget_row_value, ink(item.color))
            show(R.id.widget_row_bar, item.progress != null)
            item.progress?.let { setProgressBar(R.id.widget_row_bar, 100, (it * 100).roundToInt().coerceAtLeast(if (it > 0) 2 else 0), false) }
        })
    }
}

/** One row of buttons, and further rows of categories as the widget gets taller. */
internal fun Skin.quickViews(context: Context, categories: List<String>, size: SizeF, s: AppStrings) = RemoteViews(context.packageName, if (this == Skin.BLOCK) R.layout.khoi_quick else R.layout.widget_quick).apply {
    val rows = ((size.height - 4 + GAP) / (BUTTON + GAP)).toInt().coerceIn(1, 3)
    frame(context, ((size.height - rows * BUTTON - (rows - 1) * GAP) / 2).coerceIn(2f, 12f), null)
    val width = size.width - 2 * SIDE + GAP
    fun RemoteViews.button(@IdRes row: Int, text: String, description: String, background: Int, color: Color, action: WidgetAction, category: String = "") =
        addView(row, RemoteViews(context.packageName, if (this@quickViews == Skin.BLOCK) R.layout.khoi_quick_button else R.layout.widget_quick_button).apply {
            setTextViewText(R.id.widget_button, text)
            setContentDescription(R.id.widget_button, description)
            val primary = action == WidgetAction.ADD_EXPENSE && category.isEmpty()
            val block = this@quickViews == Skin.BLOCK
            setTextColor(R.id.widget_button, if (!block) color.toArgb() else context.getColor(if (primary) R.color.khoi_panel else R.color.khoi_text))
            setInt(R.id.widget_button, "setBackgroundResource", when {
                !block -> background
                primary -> R.drawable.khoi_button_out
                else -> R.drawable.khoi_button_in
            })
            setOnClickPendingIntent(R.id.widget_button, openApp(context, action, category))
        })
    listOf(R.id.widget_quick_main, R.id.widget_quick_first, R.id.widget_quick_second).forEach { removeAllViews(it) }
    val money = s.pick("Tiền ra", "Money out")
    val main = (width / (72 + GAP)).toInt().coerceIn(1, 3)
    button(R.id.widget_quick_main, "−\u00a0$money", money, R.drawable.widget_button_out, Paper, WidgetAction.ADD_EXPENSE)
    if (main > 1) button(R.id.widget_quick_main, "+\u00a0" + s.kindTitle(Kind.INCOME), s.kindTitle(Kind.INCOME), R.drawable.widget_button_in, JadeBright, WidgetAction.ADD_INCOME)
    if (main > 2) s.pick("Chốt sổ", "Close day").let { button(R.id.widget_quick_main, it, it, R.drawable.widget_chip_open, AntiqueBright, WidgetAction.CLOSE_DAY) }
    val across = (width / (60 + GAP)).toInt().coerceIn(1, 4)
    val groups = categories.chunked(across)
    listOf(R.id.widget_quick_first, R.id.widget_quick_second).forEachIndexed { at, id ->
        val group = groups.getOrNull(at).orEmpty()
        show(id, rows > at + 1 && group.isNotEmpty())
        group.forEach { name ->
            val label = s.categoryLabel(name)
            button(id, label, s.pick("Ghi khoản chi: $label", "Log an expense: $label"), R.drawable.widget_chip_open, Paper, WidgetAction.ADD_EXPENSE, name)
        }
    }
}

internal fun Skin.monthViews(context: Context, face: MonthFace, size: SizeF) = RemoteViews(context.packageName, if (this == Skin.BLOCK) R.layout.khoi_month else R.layout.widget_month).apply {
    val density = context.resources.displayMetrics.density
    val scale = context.scale()
    frame(context, margin(size), WidgetAction.ANALYSIS)
    setTextViewText(R.id.widget_title, face.title)
    val width = size.width - 2 * SIDE
    setTextViewText(R.id.widget_figure, if (width < 110) face.figure.short else face.figure.full)
    setContentDescription(R.id.widget_figure, face.figure.full)
    // Title and figure come first, then the chart, then the small print.
    var spare = size.height - 2 * margin(size) - 17 * scale - 30 * scale.coerceAtMost(1.3f)
    val chart = spare >= 30
    if (chart) spare -= 30
    // The sentence needs a certain width even in its smallest print.
    val detail = spare >= 19 * scale && width >= 150
    if (detail) spare -= 19 * scale
    show(R.id.widget_detail, detail)
    setTextViewText(R.id.widget_detail, face.detail)
    show(R.id.widget_chart, chart)
    if (chart) setImageViewBitmap(R.id.widget_chart, dayBars(this@monthViews, context, face, (width * density).roundToInt(), ((24 + spare * .6f).coerceAtMost(110f) * density).roundToInt(), density))
}

internal fun Skin.streakViews(context: Context, streak: Streak, size: SizeF, s: AppStrings) = RemoteViews(context.packageName, if (this == Skin.BLOCK) R.layout.khoi_streak else R.layout.widget_streak).apply {
    val density = context.resources.displayMetrics.density
    val scale = context.scale()
    val closed = streak.closedToday
    frame(context, margin(size), null)
    val spare = size.height - 2 * margin(size) - 17 * scale - BUTTON - 6 - 24
    val title = s.pick("CHUỖI CHỐT SỔ", "CLOSING STREAK")
    setTextViewText(R.id.widget_title, if ((size.width - 2 * SIDE) / scale >= 100) title else s.pick("CHUỖI", "STREAK"))
    setContentDescription(R.id.widget_title, title)
    setTextViewText(R.id.widget_figure, s.days(streak.current))
    val block = this@streakViews == Skin.BLOCK
    setInt(R.id.widget_flame, "setColorFilter", if (block) context.getColor(R.color.khoi_highlight) else (if (closed) Jade else Antique).toArgb())
    show(R.id.widget_week, spare >= 24)
    if (spare >= 24) {
        setImageViewBitmap(R.id.widget_week, weekDots(this@streakViews, context, streak, ((size.width - 2 * SIDE).coerceAtMost(200f) * density).roundToInt(), density))
        val count = streak.week.count { it.second }
        setContentDescription(R.id.widget_week, s.pick("Đã chốt $count trong 7 ngày qua", "$count of the last 7 days closed"))
    }
    setTextViewText(R.id.widget_close, if (closed) s.pick("Đã chốt hôm nay", "Closed today") else s.pick("Chốt sổ", "Close day"))
    setTextColor(R.id.widget_close, if (block) context.getColor(if (closed) R.color.khoi_text else R.color.khoi_panel) else (if (closed) JadeBright else Paper).toArgb())
    setInt(R.id.widget_close, "setBackgroundResource", when {
        block -> if (closed) R.drawable.khoi_button_in else R.drawable.khoi_button_out
        closed -> R.drawable.widget_button_in
        else -> R.drawable.widget_button_out
    })
    setOnClickPendingIntent(R.id.widget_close, openApp(context, WidgetAction.CLOSE_DAY.takeUnless { closed }))
}

private fun picture(width: Int, height: Int, draw: Canvas.(Paint) -> Unit): Bitmap =
    Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { Canvas(it).draw(Paint(Paint.ANTI_ALIAS_FLAG)) }

/** One bar a day from a shared floor; a day without spending keeps a thin mark, so gaps read as zero and not as missing. */
private fun dayBars(skin: Skin, context: Context, face: MonthFace, width: Int, height: Int, density: Float) = picture(width, height) { paint ->
    val step = width.toFloat() / face.days.size
    val thick = (step * .68f).coerceAtLeast(1f)
    val most = face.days.max().coerceAtLeast(1)
    val floor = height - 1f
    face.days.forEachIndexed { at, amount ->
        val day = at + 1
        paint.color = if (skin == Skin.BLOCK) context.getColor(when {
            day > face.today -> R.color.khoi_rail
            day == face.today -> R.color.khoi_highlight
            else -> R.color.khoi_text
        }) else when { day > face.today -> OutlineInk; day == face.today -> AntiqueBright; else -> Jade }.toArgb()
        val tall = (amount.toDouble() / most * (height - 2 * density)).toFloat().coerceAtLeast(1.5f * density)
        val left = at * step + (step - thick) / 2
        drawRoundRect(left, floor - tall, left + thick, floor, density, density, paint)
    }
}

/** Oldest first, today last. Filled means closed; today still open is an outline. */
private fun weekDots(skin: Skin, context: Context, streak: Streak, width: Int, density: Float) = picture(width, (16 * density).roundToInt()) { paint ->
    val step = width / streak.week.size.toFloat()
    val radius = minOf(6 * density, step * .36f)
    streak.week.forEachIndexed { at, (_, closed) ->
        paint.style = if (closed) Paint.Style.FILL else Paint.Style.STROKE
        paint.strokeWidth = 1.6f * density
        paint.color = if (skin == Skin.BLOCK) context.getColor(if (closed) R.color.khoi_text else R.color.khoi_muted) else (if (closed) Jade else if (at == streak.week.lastIndex) AntiqueBright else OutlineInk).toArgb()
        drawCircle(step * (at + .5f), 8 * density, radius, paint)
    }
}
