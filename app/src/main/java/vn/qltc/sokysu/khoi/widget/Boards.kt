package vn.qltc.sokysu.khoi.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.IdRes
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import kotlin.math.roundToInt
import vn.qltc.sokysu.R
import vn.qltc.sokysu.data.CATEGORY_PREF
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.decodeCategories
import vn.qltc.sokysu.khoi.FLAME
import vn.qltc.sokysu.khoi.cardColor
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.JadeBright
import vn.qltc.sokysu.ui.Rose
import vn.qltc.sokysu.widget.Amount
import vn.qltc.sokysu.widget.ListFace
import vn.qltc.sokysu.widget.MASK
import vn.qltc.sokysu.widget.RowFace
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.cardsFace
import vn.qltc.sokysu.widget.categoriesFace
import vn.qltc.sokysu.widget.monthFace
import vn.qltc.sokysu.widget.openApp
import vn.qltc.sokysu.widget.recentFace
import vn.qltc.sokysu.widget.savingsFace
import vn.qltc.sokysu.widget.upcomingFace

/*
 * The other widgets of the block skin. What they say comes from the same faces as in the classic one. They are built like the pages
 * of the app: a number on its plate beside a slab with one large sign, or a heading over bars with a sign at their head. Shapes are
 * masks that the layouts tint, so a launcher can turn dark without the app; only what is black on yellow either way is a picture.
 */

private const val SIDE = 12f
private const val FOOT = 42f
private const val SLAB = 0xFFFFE600.toInt()
private const val INK = 0xFF222222.toInt()

private val Context.density get() = resources.displayMetrics.density
private val Context.fontScale get() = resources.configuration.fontScale
private fun Context.px(dp: Float) = (dp * density).roundToInt()

private fun RemoteViews.show(@IdRes id: Int, visible: Boolean) = setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

/** Follows the launcher into the dark where Android can do that. */
private fun RemoteViews.ink(context: Context, @IdRes id: Int, @ColorRes color: Int) =
    if (Build.VERSION.SDK_INT >= 31) setColor(id, "setTextColor", color) else setTextColor(id, context.getColor(color))

private fun board(context: Context, layout: Int, open: WidgetAction?) =
    RemoteViews(context.packageName, layout).apply { setOnClickPendingIntent(android.R.id.background, openApp(context, open)) }

// ——— Drawing ———

private fun Canvas.sign(icon: ImageVector, size: Float, paint: Paint) {
    save()
    scale(size / icon.viewportWidth, size / icon.viewportHeight)
    for (node in icon.root) if (node is VectorPath) drawPath(
        PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
            .apply { fillType = if (node.pathFillType == PathFillType.EvenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING }, paint,
    )
    restore()
}

private fun glyph(context: Context, icon: ImageVector, size: Float): Bitmap =
    (size * context.density).let { px -> shape(context, px, px) { sign(icon, px, Paint(Paint.ANTI_ALIAS_FLAG)) } }

private fun picture(context: Context, width: Float, height: Float, draw: Canvas.(Paint) -> Unit): Bitmap =
    Bitmap.createBitmap(context.px(width).coerceAtLeast(1), context.px(height).coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
        it.density = context.resources.displayMetrics.densityDpi
        Canvas(it).draw(Paint(Paint.ANTI_ALIAS_FLAG))
    }

/** Fills [field] like every slab of the app: yellow with fine slanted lines. */
private fun Canvas.slab(context: Context, field: Path, paint: Paint) {
    val dp = context.density
    // Launchers before Android 12 do not cut the corners of a widget themselves.
    val round = context.resources.getDimension(R.dimen.khoi_radius).coerceAtMost(28 * dp)
    val corners = Path().apply { addRoundRect(0f, 0f, width.toFloat(), height * 2f, round, round, Path.Direction.CW) }
    save()
    clipPath(corners)
    clipPath(field)
    drawColor(SLAB)
    paint.color = 0x14000000
    paint.strokeWidth = dp
    var x = -height.toFloat()
    while (x < width) { drawLine(x, height.toFloat(), x + height, 0f, paint); x += 5 * dp * 1.414f }
    restore()
    paint.color = INK
}

private fun quad(vararg points: Float) = Path().apply { moveTo(points[0], points[1]); for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1]); close() }

/** Amounts of a list in the kit's own bold letters. */
private fun amount(context: Context, text: String, room: Float): Bitmap {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = context.resources.getFont(R.font.harmonyos_sans_bold); fontFeatureSettings = "tnum"
        textSize = 14 * context.fontScale * context.density
    }
    val wide = paint.measureText(text)
    if (wide > room * context.density) paint.textSize *= room * context.density / wide
    return shape(context, paint.measureText(text), paint.textSize * 1.16f) { drawText(text, 0f, paint.textSize * .93f, paint) }
}

// ——— The number and the slab ———

private fun RemoteViews.stage(context: Context, width: Float, height: Float, value: Amount, title: String, short: String, icon: ImageVector, s: AppStrings) {
    // In the smallest square the slab is a corner under the number; beside it neither would have room.
    val corner = width < 150
    val across = if (corner) width else minOf(height * 1.5f, width * .42f)
    val lean = if (corner) 0f else across * .38f
    setImageViewBitmap(R.id.widget_slab, picture(context, across, height) { paint ->
        val dp = context.density
        val (w, h) = this.width.toFloat() to this.height.toFloat()
        slab(context, if (corner) quad(w, h * .5f, w, h, w * .2f, h, w * .62f, h * .5f) else quad(lean * dp, 0f, w, 0f, w, h, 0f, h), paint)
        // Too low for both: the label would cover the sign.
        if (corner && height < 96) return@picture
        val size = if (corner) height * .3f else minOf(height * .62f, across * .56f)
        translate((across - size - if (corner) 13 else 14) * dp, if (corner) (height * .75f - size / 2) * dp else (height - size) / 2 * dp)
        sign(icon, size * dp, paint)
    })
    val label = 11.5f * grown(context)
    val tag = maxOf(19f, label * 1.4f)
    val digits = if (corner) 32f else ((height - 12 - 6 - tag - 4) / .8f).coerceIn(16f, 62f)
    val deep = 12 + digits * .8f
    val room = if (corner) width - 26 else width - across + lean * (1 - deep / height) - 14 - 8
    setImageViewBitmap(R.id.widget_figure, figure(context, value.fitting(room < 90), digits * context.density, room * context.density))
    setContentDescription(R.id.widget_figure, value.spoken(s))
    setViewPadding(R.id.widget_figure, 0, 0, 0, context.px((height - deep - tag - 6).coerceIn(4f, if (corner) 5f else 12f)))
    setViewPadding(R.id.widget_head, context.px(14f), context.px(12f), 0, 0)
    show(R.id.widget_grid, height >= 74 && width >= 220)
    val wide = if (corner) width * .62f else width - across - 14 - 14
    val name = if (fitted(title, label, wide) > label * .9f) title else short
    val print = fitted(name, label, wide).coerceAtLeast(8.5f)
    // Measured ten times as large: letter widths at the real size are rounded to whole pixels.
    val paint = TextPaint().apply { typeface = Typeface.DEFAULT_BOLD; textSize = print * 10 }
    setTextViewText(R.id.widget_tag, TextUtils.ellipsize(name, paint, wide * 9.6f, TextUtils.TruncateAt.END).toString())
    setContentDescription(R.id.widget_tag, title)
    setTextViewTextSize(R.id.widget_tag, TypedValue.COMPLEX_UNIT_DIP, print)
}

/** The short form only where it really is shorter: "386,3 EUR" is not. */
private fun Amount.fitting(narrow: Boolean) = if (narrow && short.length < full.length) short else full

private fun Amount.spoken(s: AppStrings) = if (full == MASK) s.pick("Đang ẩn số tiền", "Amount hidden") else full

// ——— Lists ———

/** One bar: a sign or a date at its head. [tint] colours the head, [progress] is the line along its foot. */
private class Bar(val row: RowFace, val icon: ImageVector? = null, val lead: String = "", val tint: Int? = null, val label: String = row.label)

/**
 * A number on its stage with bars below it, or a heading over bars. The stage shows the total of the list, else its first bar: always
 * where there is little room, and in a large widget once every other bar still fits. Otherwise the first bar is inverted when [first]
 * matters more than the rest. Only whole bars are shown.
 */
private fun list(context: Context, title: String, face: ListFace, all: List<Bar>, size: SizeF, s: AppStrings, icon: ImageVector, first: Boolean = true) =
    board(context, R.layout.khoi_list, face.open).apply {
        val scale = context.fontScale
        val row = 32 * scale + 4
        val narrow = size.width < 220
        val low = size.height < 150
        val star = if (face.total == null) all.firstOrNull() else null
        val rest = if (star == null) all else all.drop(1)
        val button = face.button && !low
        val under = if (button) FOOT + 4 else 6f
        val high = when {
            !low -> (size.height * .46f).coerceIn(74f, 100f)
            // One bar below it, or nothing at all when that would squeeze the number.
            size.width >= 150 && size.height - row - 12 >= 58 && rest.isNotEmpty() -> size.height - row - 12
            else -> size.height
        }
        val staged = (star != null || face.total != null) && (low || narrow || face.total != null || size.height - high - 8 - under >= rest.size * row)
        val bars = if (staged) rest else all
        val head = if (staged) high + 8 else 18 + 16 * scale
        val foot = button && (bars.isEmpty() || size.height - head - under >= row)
        show(R.id.widget_stage, staged)
        show(R.id.widget_section, !staged)
        if (staged) {
            if (star == null) stage(context, size.width, high, face.total!!, face.title, face.shortTitle, icon, s)
            else star.row.let { stage(context, size.width, high, it.value.takeIf { value -> value.full.isNotEmpty() } ?: Amount(star.lead), star.name(), star.name(), star.icon ?: icon, s) }
        }
        setTextViewText(R.id.widget_title, title)
        setImageViewBitmap(R.id.widget_sign, glyph(context, icon, 16f * grown(context)))

        show(R.id.widget_out, foot)
        if (foot) {
            setTextViewText(R.id.widget_out, "−\u00a0" + s.pick("Tiền ra", "Money out"))
            setOnClickPendingIntent(R.id.widget_out, openApp(context, WidgetAction.ADD_EXPENSE))
        }

        show(R.id.widget_none, all.isEmpty())
        show(R.id.widget_rows, bars.isNotEmpty() && head < size.height)
        setTextViewText(R.id.widget_empty, face.empty)
        show(R.id.widget_none_sign, size.height - head - (if (foot) FOOT else 0f) >= 70 * scale)
        setImageViewBitmap(R.id.widget_none_sign, glyph(context, icon, 34f))
        setViewPadding(R.id.widget_rows, 0, if (staged) context.px(8f) else 0, 0, 0)
        removeAllViews(R.id.widget_rows)
        val room = size.height - head - if (foot) FOOT + 4 else 6f
        if (room < row - 8) return@apply
        bars.take((room / row).toInt().coerceIn(1, WidgetData.LINES)).forEachIndexed { at, bar ->
            addView(R.id.widget_rows, line(context, bar, at == 0 && first && star.takeIf { staged } == null, narrow, size.width, s))
        }
    }

/** What the solid label says under the number of the first bar. */
private fun Bar.name() = (row.progress?.let { "${row.label} · ${(it * 100).roundToInt()}%" } ?: if (lead.isEmpty() || row.value.full.isEmpty()) row.label else "${row.label} · $lead").uppercase()

private fun line(context: Context, bar: Bar, on: Boolean, narrow: Boolean, width: Float, s: AppStrings) =
    RemoteViews(context.packageName, if (on) R.layout.khoi_row_on else R.layout.khoi_row).apply {
        val headed = !narrow
        show(R.id.widget_row_head, headed)
        show(R.id.widget_row_sign, bar.icon != null && bar.lead.isEmpty())
        show(R.id.widget_row_lead, headed && bar.lead.isNotEmpty())
        bar.icon?.let { setImageViewBitmap(R.id.widget_row_sign, glyph(context, it, 17f * grown(context))) }
        setTextViewText(R.id.widget_row_lead, bar.lead)
        bar.tint?.let { setInt(R.id.widget_row_head, "setBackgroundColor", it); setInt(R.id.widget_row_sign, "setColorFilter", INK) }
        setTextViewText(R.id.widget_row_label, bar.label)
        val value = bar.row.value
        val room = (width - 2 * SIDE) * (if (narrow) .56f else .46f)
        val id = when (bar.row.color) { Rose -> R.id.widget_row_warning; JadeBright -> R.id.widget_row_gain; else -> R.id.widget_row_value }
        if (value.full.isNotEmpty()) {
            show(id, true)
            setImageViewBitmap(id, amount(context, value.fitting(narrow), room))
            setContentDescription(id, value.spoken(s))
        } else if (id == R.id.widget_row_warning) ink(context, R.id.widget_row_label, if (on) R.color.khoi_warning_on else R.color.khoi_warning)
        val progress = bar.row.progress.takeIf { headed }
        show(R.id.widget_row_bar, progress != null)
        progress?.let { setProgressBar(R.id.widget_row_bar, 1000, (it * 1000).roundToInt().coerceAtLeast(if (it > 0) 20 else 0), false) }
    }

internal fun blockCategories(context: Context, data: WidgetData, size: SizeF): RemoteViews {
    val book = decodeCategories(data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value)
    val face = categoriesFace(data)
    val rows = data.charts.categories
    return list(
        context, data.s.pick("Tiền đi đâu", "Where it goes"), face, face.rows.zip(rows) { row, category -> Bar(row, efCategoryIcon(category.label, book)) },
        size, data.s, rows.firstOrNull()?.let { efCategoryIcon(it.label, book) } ?: EfIcons.Chart,
    )
}

internal fun blockCards(context: Context, data: WidgetData, size: SizeF): RemoteViews = cardsFace(data).let { face ->
    list(context, data.s.pick("Số dư thẻ", "Card balances"), face, face.rows.zip(data.cards) { row, card -> Bar(row, EfIcons.CreditCard, tint = cardColor(card).toArgb()) },
        size, data.s, EfIcons.CreditCard, first = false)
}

internal fun blockRecent(context: Context, data: WidgetData, size: SizeF): RemoteViews {
    val book = decodeCategories(data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value)
    val face = recentFace(data)
    return list(context, data.s.pick("Khoản gần đây", "Latest entries"), face, face.rows.zip(data.recent) { row, entry ->
        Bar(row, when (entry.effectiveKind) { Kind.TOPUP -> EfIcons.CreditCard; Kind.REFUND -> EfIcons.Undo; else -> efCategoryIcon(entry.category, book) },
            label = if (size.width >= 260) "${row.label} · ${row.lead}" else row.label)
    }, size, data.s, EfIcons.Bill)
}

internal fun blockUpcoming(context: Context, data: WidgetData, size: SizeF): RemoteViews = upcomingFace(data).let { face ->
    list(context, data.s.pick("Sắp đến hạn", "Coming up"), face, face.rows.map { Bar(it, lead = it.lead) }, size, data.s, EfIcons.Calendar)
}

internal fun blockSavings(context: Context, data: WidgetData, size: SizeF): RemoteViews = savingsFace(data).let { face ->
    list(context, data.s.pick("Để dành", "Savings"), face, face.rows.map { Bar(it, EfIcons.Coins) }, size, data.s, EfIcons.Coins)
}

// ——— This month ———

internal fun blockMonth(context: Context, data: WidgetData, size: SizeF): RemoteViews = board(context, R.layout.khoi_month, WidgetAction.ANALYSIS).apply {
    val face = monthFace(data)
    val high = (size.height * .5f).coerceIn(70f, 100f)
    stage(context, size.width, high, face.figure, face.title, data.s.pick("THÁNG NÀY", "THIS MONTH"), EfIcons.Chart, data.s)
    var left = size.height - high - 18
    val line = 18 * context.fontScale + 4
    // The sentence needs a certain width even in its smallest print.
    val detail = left - line >= 24 && size.width >= 170
    if (detail) left -= line
    show(R.id.widget_detail, detail)
    setTextViewText(R.id.widget_detail, face.detail)
    val bars = left >= 14
    show(R.id.widget_bars, bars)
    if (!bars) return@apply
    val width = size.width - 28
    val step = width / face.days.size
    val thick = step * .72f
    val most = face.days.max().coerceAtLeast(1)
    val dp = context.density
    /** Bars of the days that [chosen] picks, from one floor; a day without spending keeps a thin mark, so a gap reads as zero. */
    fun Canvas.days(paint: Paint, inset: Float = 0f, chosen: (Int) -> Boolean) = face.days.forEachIndexed { at, amount ->
        if (!chosen(at + 1)) return@forEachIndexed
        val tall = (amount.toDouble() / most * left).toFloat().coerceAtLeast(2f)
        val x = at * step + (step - thick) / 2
        drawRect((x + inset) * dp, (left - tall + inset) * dp, (x + thick - inset) * dp, (left - inset) * dp, paint)
    }
    fun mask(chosen: (Int) -> Boolean) = shape(context, width * dp, left * dp) { days(Paint(Paint.ANTI_ALIAS_FLAG), chosen = chosen) }
    setImageViewBitmap(R.id.widget_chart, mask { it < face.today })
    setImageViewBitmap(R.id.widget_chart_ahead, mask { it > face.today })
    // Yellow needs a dark edge on a light launcher; on a dark one the edge sinks into the panel.
    setImageViewBitmap(R.id.widget_chart_today, picture(context, width, left) { paint ->
        paint.color = INK
        days(paint) { it == face.today }
        paint.color = SLAB
        days(paint, .8f) { it == face.today }
    })
}

// ——— The streak ———

internal fun blockStreak(context: Context, data: WidgetData, size: SizeF): RemoteViews = board(context, R.layout.khoi_streak, null).apply {
    val s = data.s
    val streak = data.view.streak
    val high = size.height - FOOT
    val wide = size.width >= 220
    val field = if (wide) size.width * .5f else size.width
    setImageViewBitmap(R.id.widget_figure, picture(context, size.width, high) { paint ->
        val dp = context.density
        val (w, h) = field * dp to high * dp
        slab(context, if (wide) quad(0f, 0f, w, 0f, w * .8f, h, 0f, h) else quad(0f, 0f, w, 0f, w, h * .84f, 0f, h), paint)
        // The flame of the closing page, with the number cut out of it in yellow.
        val flame = high * (if (wide) 1.04f else .96f) * dp
        val middle = w * (if (wide) .43f else .5f)
        translate(middle - flame / 2, h - flame * 1.0f + flame * .06f)
        sign(FLAME, flame, paint)
        paint.typeface = context.resources.getFont(R.font.harmonyos_sans_black)
        paint.letterSpacing = -.05f
        paint.textAlign = Paint.Align.CENTER
        val text = "${streak.current}"
        paint.textSize = flame * .44f
        paint.textSize = minOf(paint.textSize, paint.textSize * flame * .46f / paint.measureText(text))
        paint.color = 0xFFFFEF00.toInt()
        drawText(text, flame * .495f, flame * .62f + paint.textSize * .36f, paint)
    })
    setContentDescription(R.id.widget_figure, s.pick("Chuỗi ${s.days(streak.current)}", "Streak: ${s.days(streak.current)}"))
    show(R.id.widget_side, wide)
    if (wide) {
        val room = size.width - field * .9f - 14 - SIDE
        val label = 11.5f * grown(context)
        val title = s.pick("NGÀY LIÊN TIẾP", if (streak.current == 1) "DAY IN A ROW" else "DAYS IN A ROW")
        setTextViewText(R.id.widget_title, title)
        setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_DIP, fitted(title, label, room - 14))
        val week = high >= 74
        show(R.id.widget_week, week)
        removeAllViews(R.id.widget_week)
        val count = if (room / 7 >= 20) 7 else 5
        val plate = (room / count - 9).coerceIn(11f, 20f)
        if (week) streak.week.takeLast(count).forEachIndexed { at, (day, closed) ->
            val today = at == count - 1
            addView(R.id.widget_week, RemoteViews(context.packageName, if (closed) (if (today) R.layout.khoi_day_today else R.layout.khoi_day) else R.layout.khoi_day_open).apply {
                val dp = context.density
                setImageViewBitmap(R.id.widget_day, shape(context, plate * dp, plate * .82f * dp) {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = context.resources.getFont(R.font.harmonyos_sans_black); textSize = plate * .84f * dp; textAlign = Paint.Align.CENTER; letterSpacing = -.03f
                    }
                    drawText("${day.dayOfMonth}", plate / 2 * dp, plate * .71f * dp, paint)
                })
                if (closed) setImageViewBitmap(R.id.widget_day_sign, glyph(context, EfIcons.Check, 8f))
            })
        }
        val done = streak.week.count { it.second }
        setContentDescription(R.id.widget_week, s.pick("Đã chốt $done trong 7 ngày qua", "$done of the last 7 days closed"))
    }
    val closed = streak.closedToday
    setTextViewText(R.id.widget_close, if (closed) s.pick("Đã chốt hôm nay", "Closed today") else s.pick("Chốt sổ", "Close day"))
    ink(context, R.id.widget_close, if (closed) R.color.khoi_text else R.color.khoi_panel)
    setInt(R.id.widget_close, "setBackgroundResource", if (closed) R.drawable.khoi_foot_quiet else R.drawable.khoi_foot)
    setOnClickPendingIntent(R.id.widget_close, openApp(context, WidgetAction.CLOSE_DAY.takeUnless { closed }))
}

// ——— Quick entry ———

/** Tiles like the categories of quick entry. One row fills up with categories, more rows are all categories. */
internal fun blockQuick(context: Context, data: WidgetData, size: SizeF): RemoteViews = board(context, R.layout.khoi_quick, null).apply {
    val s = data.s
    val book = decodeCategories(data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value)
    val rows = ((size.height - 10) / 46).toInt().coerceIn(1, 3)
    val cells = ((size.width - 14) / 56).toInt().coerceIn(1, 6)
    val high = (size.height - 14) / rows - 5 - 17 * context.fontScale
    val lines = listOf(R.id.widget_quick_main, R.id.widget_quick_first, R.id.widget_quick_second)
    fun tile(@IdRes line: Int, name: String, spoken: String, icon: ImageVector, action: WidgetAction, category: String = "", main: Boolean = false) =
        addView(line, RemoteViews(context.packageName, if (main) R.layout.khoi_tile_main else R.layout.khoi_tile).apply {
            setTextViewText(R.id.widget_button_name, name)
            setContentDescription(R.id.widget_button, spoken)
            setImageViewBitmap(R.id.widget_button_sign, glyph(context, icon, (high - 6).coerceIn(12f, 24f)))
            setOnClickPendingIntent(R.id.widget_button, openApp(context, action, category))
        })
    lines.forEach { removeAllViews(it) }
    val (out, income, close) = Triple(s.pick("Tiền ra", "Money out"), s.kindTitle(Kind.INCOME), s.pick("Chốt sổ", "Close day"))
    tile(lines[0], out, out, EfIcons.ArrowUp, WidgetAction.ADD_EXPENSE, main = true)
    if (cells > 1) tile(lines[0], income, income, EfIcons.ArrowDown, WidgetAction.ADD_INCOME)
    if (cells > 2) tile(lines[0], close, close, EfIcons.Check, WidgetAction.CLOSE_DAY)
    fun shortcut(line: Int, name: String) = s.categoryLabel(name).let {
        tile(line, it, s.pick("Ghi khoản chi: $it", "Log an expense: $it"), efCategoryIcon(name, book), WidgetAction.ADD_EXPENSE, name)
    }
    if (rows == 1) data.shortcuts.take((cells - 3).coerceAtLeast(0)).forEach { shortcut(lines[0], it) }
    val groups = data.shortcuts.chunked(cells.coerceAtMost(4))
    lines.drop(1).forEachIndexed { at, line ->
        val group = groups.getOrNull(at).orEmpty()
        show(line, rows > at + 1 && group.isNotEmpty())
        if (rows > at + 1) group.forEach { shortcut(line, it) }
    }
}
