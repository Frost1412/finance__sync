package vn.qltc.sokysu.khoi.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Build
import android.text.StaticLayout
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
import kotlin.math.min
import kotlin.math.roundToInt
import vn.qltc.sokysu.R
import vn.qltc.sokysu.data.CATEGORY_PREF
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.SavingStatus
import vn.qltc.sokysu.data.UpcomingKind
import vn.qltc.sokysu.data.decodeCategories
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.khoi.FLAME
import vn.qltc.sokysu.khoi.cardColor
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.JadeBright
import vn.qltc.sokysu.ui.Paper
import vn.qltc.sokysu.ui.Rose
import vn.qltc.sokysu.widget.Amount
import vn.qltc.sokysu.widget.COMMANDS
import vn.qltc.sokysu.widget.CategoryValue
import vn.qltc.sokysu.widget.GoalValue
import vn.qltc.sokysu.widget.ListFace
import vn.qltc.sokysu.widget.MASK
import vn.qltc.sokysu.widget.MonthLine
import vn.qltc.sokysu.widget.Part
import vn.qltc.sokysu.widget.RowFace
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.cardsFace
import vn.qltc.sokysu.widget.categoriesFace
import vn.qltc.sokysu.widget.honorLauncher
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
private const val FOOT = 44f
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

// ——— Commands ———

/** How a command is called on a widget, and what it [open]s; nothing but the app once the day is closed. The signs are those of the journal. */
internal class Command(val action: WidgetAction, val name: String, val icon: ImageVector, private val sign: String = "", val open: WidgetAction? = action) {
    val text get() = if (sign.isEmpty()) name else "$sign\u00a0$name"
}

internal fun commandOf(action: WidgetAction, s: AppStrings, closed: Boolean = false) = when (action) {
    WidgetAction.ADD_INCOME -> Command(action, s.kindTitle(Kind.INCOME), EfIcons.ArrowDown, "+")
    WidgetAction.CLOSE_DAY -> if (closed) Command(action, s.pick("Đã chốt", "Closed"), EfIcons.Check, open = null) else Command(action, s.pick("Chốt sổ", "Close day"), EfIcons.Check)
    else -> Command(WidgetAction.ADD_EXPENSE, s.pick("Tiền ra", "Money out"), EfIcons.ArrowUp, "−")
}

/** Commands side by side along the foot, the first the brightest: as many as leave each room for a thumb and a word, on one line however large the text setting is. */
internal fun RemoteViews.feet(context: Context, buttons: List<WidgetAction>, width: Float, s: AppStrings, closed: Boolean, shown: MutableSet<Any>, size: Float = 14f) {
    val row = buttons.take(if (width < 220) 2 else 3)
    show(R.id.widget_feet, row.isNotEmpty())
    removeAllViews(R.id.widget_feet)
    row.forEachIndexed { at, action ->
        shown += action
        val command = commandOf(action, s, closed)
        val done = command.open == null
        val text = if (done && row.size == 1) s.pick("Đã chốt hôm nay", "Closed today") else command.text
        addView(R.id.widget_feet, RemoteViews(context.packageName, R.layout.khoi_command_button).apply {
            setTextViewText(R.id.widget_command, text)
            setContentDescription(R.id.widget_command, if (row.size == 1) text else command.name)
            setTextViewTextSize(R.id.widget_command, TypedValue.COMPLEX_UNIT_DIP, fitted(text, size * context.fontScale, width / row.size - if (row.size == 1) 2 * SIDE else SIDE))
            ink(context, R.id.widget_command, if (at == 0 && !done) R.color.khoi_panel else R.color.khoi_text)
            // Honor's launcher shows near-square cards that cut the corners themselves; elsewhere the outer buttons follow the round ones.
            setInt(R.id.widget_command, "setBackgroundResource", when {
                row.size == 1 -> if (honorLauncher) (if (done) R.drawable.khoi_command_quiet else R.drawable.khoi_command) else if (done) R.drawable.khoi_foot_quiet else R.drawable.khoi_foot
                at == 0 && !done -> if (honorLauncher) R.drawable.khoi_command else R.drawable.khoi_button_out
                // The third stands apart from the second.
                at == 2 -> if (honorLauncher) R.drawable.khoi_command_quiet else R.drawable.khoi_button_last
                at == row.lastIndex && !honorLauncher -> R.drawable.khoi_button_in
                else -> R.drawable.khoi_command_second
            })
            setOnClickPendingIntent(R.id.widget_command, openApp(context, command.open))
        })
    }
}

private fun RemoteViews.feet(context: Context, data: WidgetData, buttons: List<WidgetAction>, width: Float) = feet(context, buttons, width, data.s, data.view.streak.closedToday, data.shown)

// ——— Drawing ———

internal fun Canvas.sign(icon: ImageVector, size: Float, paint: Paint) {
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

internal fun picture(context: Context, width: Float, height: Float, draw: Canvas.(Paint) -> Unit): Bitmap =
    Bitmap.createBitmap(context.px(width).coerceAtLeast(1), context.px(height).coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
        it.density = context.resources.displayMetrics.densityDpi
        Canvas(it).draw(Paint(Paint.ANTI_ALIAS_FLAG))
    }

/** Fills [field] like every slab of the app: yellow with fine slanted lines. */
internal fun Canvas.slab(context: Context, field: Path, paint: Paint) {
    val dp = context.density
    // Launchers before Android 12 do not cut the corners of a widget themselves.
    val round = if (honorLauncher) 0f else context.resources.getDimension(R.dimen.khoi_radius).coerceAtMost(28 * dp)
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

internal fun quad(vararg points: Float) = Path().apply { moveTo(points[0], points[1]); for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1]); close() }

/** Amounts of a list are in the kit's own bold letters. */
private fun amountPaint(context: Context, size: Float) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
    typeface = context.resources.getFont(R.font.harmonyos_sans_bold); fontFeatureSettings = "tnum"; textSize = size
}

private fun amount(context: Context, text: String, size: Float): Bitmap {
    val paint = amountPaint(context, size * context.density)
    return shape(context, paint.measureText(text), paint.textSize * 1.16f) { drawText(text, 0f, paint.textSize * .93f, paint) }
}

// ——— The number and the slab ———

private fun RemoteViews.stage(context: Context, width: Float, height: Float, value: Amount, title: String, short: String, icon: ImageVector, s: AppStrings, tail: String = "") {
    // In the smallest square the slab is a corner under the number; beside it neither would have room.
    val corner = width < 150
    // Two cells wide, the name under the number needs every letter it can get.
    val across = if (corner) width else minOf(height * 1.5f, width * if (width < 220) .38f else .42f)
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
    fun set(text: String) = figure(context, text, digits * context.density, room * context.density)
    // Every digit as long as they stay large enough.
    val figure = set(value.full).takeIf { value.full == MASK || it.tall >= 17 * context.density } ?: set(value.brief)
    val gap = (height - deep - tag - 6).coerceIn(4f, if (corner) 5f else 12f)
    setImageViewBitmap(R.id.widget_figure, figure.image)
    setContentDescription(R.id.widget_figure, value.spoken(s))
    setViewPadding(R.id.widget_figure, 0, 0, 0, (context.px(gap) - figure.below).coerceAtLeast(0))
    setViewPadding(R.id.widget_head, context.px(14f), context.px(12f), 0, 0)
    show(R.id.widget_grid, height >= 74 && width >= 220)
    // The slab leans away from the number, so a label that sits higher up may run further.
    val foot = 12 + figure.tall / context.density + gap + tag
    val wide = if (corner) width * .62f else width - across + maxOf(0f, lean * (1 - foot / height) - 6) - 14 - 14
    val end = if (tail.isEmpty()) "" else " · $tail"
    val name = if (fitted(title + end, label, wide) > label * .9f) title else short
    val print = fitted(name + end, label, wide).coerceAtLeast(LEAST_PRINT)
    setTextViewText(R.id.widget_tag, withTail(name, tail, launcherPaint(print, bold = true), wide * 10 / WIDER))
    setContentDescription(R.id.widget_tag, title + end)
    setTextViewTextSize(R.id.widget_tag, TypedValue.COMPLEX_UNIT_DIP, print)
}

private fun Amount.spoken(s: AppStrings) = if (full == MASK) s.pick("Đang ẩn số tiền", "Amount hidden") else full

// ——— Lists ———

/** The size, at most [most], at which [text] takes no more than three lines of [width] and no more than [height]. */
private fun wrapped(text: String, most: Float, width: Float, height: Float): Float = generateSequence(most) { it - .5f }.takeWhile { it > LEAST_PRINT }.firstOrNull { size ->
    StaticLayout.Builder.obtain(text, 0, text.length, launcherPaint(size), (width * 10 / WIDER).toInt().coerceAtLeast(1)).build().lineCount.let { it <= 3 && it * size * 1.3f <= height }
} ?: LEAST_PRINT

/** One bar: a sign or a date at its head. [tint] colours the head. A long [name] is cut, what follows it in [tail] never is. */
private class Bar(
    val row: RowFace, val icon: ImageVector? = null, val lead: String = "", val tint: Int? = null, val name: String = row.label, val tail: String = "",
    /** What it stands for in the ledger. */
    val id: String = "",
    /** Under the number of the first bar: how far it is, else when it is. */
    val stageTail: String = row.progress?.let { "${(it * 100).toInt()}%" } ?: tail.ifEmpty { if (row.value.full.isEmpty()) "" else lead },
)

/**
 * How the bars of one list share their width: all amounts in the same form and all texts at the same [scale], small enough for the names to
 * be read in full. Only a name too long for that is cut. In a [narrow] list a date takes the place of the amount.
 */
private class Share(context: Context, bars: List<Bar>, private val narrow: Boolean, private val width: Float) {
    private val font = context.fontScale
    private val name = launcherPaint(13 * font)
    private val amount = amountPaint(context, 140 * font)
    private val date = launcherPaint(11.5f * font, bold = true)
    /** Amounts in thousands or millions go without their currency where all have the same: the number above them has it. */
    private val plain = narrow && bars.map { it.row.value.brief.substringAfterLast('\u00a0') }.distinct().size == 1
    private val brief: Boolean
    private val scale: Float
    val nameSize get() = 13 * font * scale
    val amountSize get() = 14 * font * scale

    init {
        // Text made very large has more to give before a name has to be cut.
        val least = .85f * minOf(1f, 1.3f / font)
        fun part(bar: Bar, brief: Boolean, name: Float) = free(bar) / (name + wide(value(bar, brief)))
        fun whole(bar: Bar, brief: Boolean) = part(bar, brief, full(bar)) >= least
        brief = bars.any { !whole(it, false) && (narrow && whole(it, true) || part(it, false, cut(it)) < least) }
        scale = (bars.minOfOrNull { part(it, brief, if (whole(it, brief)) full(it) else cut(it)) } ?: 1f).coerceIn(least, 1f)
    }

    fun headed(bar: Bar) = bar.lead.isNotEmpty() || !narrow && bar.icon != null
    private fun value(bar: Bar, brief: Boolean) = when {
        narrow && bar.lead.isNotEmpty() -> ""
        !brief -> bar.row.value.full
        else -> bar.row.value.brief.let { text -> text.substringBeforeLast('\u00a0').takeIf { plain && it.last().isLetter() } ?: text }
    }
    fun value(bar: Bar) = value(bar, brief)
    private fun wide(value: String) = amount.measureText(value) / 10
    /** What is left between the margins of khoi_row.xml. */
    private fun free(bar: Bar): Float {
        val head = if (!headed(bar)) 0f else if (bar.lead.isEmpty()) 34f else maxOf(34f, date.measureText(bar.lead) / 10 * WIDER + 10)
        return width - 2 * SIDE - head - 18 - if (value(bar, false).isEmpty()) 0 else 10
    }
    private fun full(bar: Bar) = name.measureText(bar.said()) / 10 * WIDER
    /** What a name that has to be cut gets: a good half, and more if that is what its tail needs. */
    private fun cut(bar: Bar) = min(full(bar), maxOf(free(bar) * .55f, if (bar.tail.isEmpty()) 0f else name.measureText("Abcd… · ${bar.tail}") / 10 * WIDER))
    fun name(bar: Bar) = withTail(bar.name, bar.tail, launcherPaint(nameSize), (free(bar) - wide(value(bar)) * scale) * 10 / WIDER)
}

private fun Bar.said() = if (tail.isEmpty()) name else "$name · $tail"

/**
 * A number on its stage with bars below it, or a heading over bars. The stage shows the total of the list, else its first bar: always
 * where there is little room, and in a large widget once every other bar still fits. Otherwise the first bar is inverted when [first]
 * matters more than the rest. Only whole bars are shown. Room that is left goes to [more] about the number on the stage.
 * Where all bars are [equal] none of them goes on the stage, and their total only does if every bar still fits. Then [more] has one for
 * each, which follows it if there is room for all. Without a [stage] only a total goes there.
 */
private fun list(
    context: Context, title: String, face: ListFace, all: List<Bar>, size: SizeF, data: WidgetData, icon: ImageVector, first: Boolean = true, more: List<Bar> = emptyList(),
    equal: Boolean = false, stage: Boolean = true,
) =
    board(context, R.layout.khoi_list, face.open).apply {
        val s = data.s
        val scale = context.fontScale
        val row = 32 * scale + 4
        val narrow = size.width < 220
        val low = size.height < 150
        // The smallest square has no room for a line beside its name, only for one number.
        val star = if (face.total == null && !equal && (stage || size.width < 150)) all.firstOrNull() else null
        val rest = if (star == null) all else all.drop(1)
        val buttons = if (low) emptyList() else data.setup.buttons ?: if (face.button) listOf(WidgetAction.ADD_EXPENSE) else emptyList()
        val button = buttons.isNotEmpty()
        val under = if (button) FOOT + 4 else 6f
        val high = when {
            !low -> (size.height * .46f).coerceIn(74f, 100f)
            // One bar below it, or nothing at all when that would squeeze the number.
            size.width >= 150 && size.height - row - 12 >= 58 && (rest + more).isNotEmpty() -> size.height - row - 12
            else -> size.height
        }
        val staged = (star != null || face.total != null) && (low || !equal && (narrow || face.total != null) || size.height - high - 8 - under >= rest.size * row)
        val head = if (staged) high + 8 else 18 + 16 * scale
        val free = ((size.height - head - under) / row).toInt() - rest.size
        val bars = when {
            equal -> if (more.size == all.size && free >= all.size) all.zip(more).flatMap { it.toList() } else all
            staged -> more.take(free.coerceAtLeast(0)) + rest
            else -> all
        }
        val foot = button && (bars.isEmpty() || size.height - head - under >= row)
        show(R.id.widget_stage, staged)
        show(R.id.widget_section, !staged)
        if (staged) {
            if (star == null) stage(context, size.width, high, face.total!!, face.title, face.shortTitle, icon, s)
            else star.row.let { stage(context, size.width, high, it.value.takeIf { value -> value.full.isNotEmpty() } ?: Amount(star.lead), star.name.uppercase(), star.name.uppercase(), star.icon ?: icon, s, star.stageTail.uppercase()) }
        }
        setTextViewText(R.id.widget_title, title)
        // In a narrow list the name needs the room of the sign, and may have to be smaller even then.
        val print = 13 * scale
        val signed = fitted(title, print, size.width - 52 - 16 * grown(context)) >= print
        show(R.id.widget_sign, signed)
        if (signed) setImageViewBitmap(R.id.widget_sign, glyph(context, icon, 16f * grown(context)))
        else setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_DIP, fitted(title, print, size.width - 52))

        feet(context, data, buttons.takeIf { foot }.orEmpty(), size.width)
        if (staged) { star?.let { data.shown += it.id }; data.shown += if (star == null) Part.TOTAL else Part.FIRST }

        show(R.id.widget_none, all.isEmpty())
        show(R.id.widget_rows, bars.isNotEmpty() && head < size.height)
        val open = size.height - head - if (foot) FOOT else 0f
        val signs = open >= 70 * scale
        setTextViewText(R.id.widget_empty, face.empty)
        setTextViewTextSize(R.id.widget_empty, TypedValue.COMPLEX_UNIT_DIP, wrapped(face.empty, 12.5f * scale, size.width - 2 * SIDE, open - 8 - if (signs) 40 else 0))
        show(R.id.widget_none_sign, signs)
        setImageViewBitmap(R.id.widget_none_sign, glyph(context, icon, 34f))
        setViewPadding(R.id.widget_rows, 0, if (staged) context.px(8f) else 0, 0, 0)
        removeAllViews(R.id.widget_rows)
        val room = size.height - head - if (foot) FOOT + 4 else 6f
        if (room < row - 8) return@apply
        val shown = bars.take((room / row).toInt().coerceIn(1, WidgetData.LINES))
        val share = Share(context, shown, narrow, size.width)
        data.shown.addAll(shown.map(Bar::id))
        shown.forEachIndexed { at, bar -> addView(R.id.widget_rows, line(context, bar, at == 0 && first && star.takeIf { staged } == null, share, s)) }
    }

private fun line(context: Context, bar: Bar, on: Boolean, share: Share, s: AppStrings) =
    RemoteViews(context.packageName, if (on) R.layout.khoi_row_on else R.layout.khoi_row).apply {
        val headed = share.headed(bar)
        show(R.id.widget_row_head, headed)
        show(R.id.widget_row_sign, bar.icon != null && bar.lead.isEmpty())
        show(R.id.widget_row_lead, headed && bar.lead.isNotEmpty())
        bar.icon?.let { setImageViewBitmap(R.id.widget_row_sign, glyph(context, it, 17f * grown(context))) }
        setTextViewText(R.id.widget_row_lead, bar.lead)
        bar.tint?.let { setInt(R.id.widget_row_head, "setBackgroundColor", it); setInt(R.id.widget_row_sign, "setColorFilter", INK) }
        setTextViewText(R.id.widget_row_label, share.name(bar))
        setContentDescription(R.id.widget_row_label, bar.said())
        setTextViewTextSize(R.id.widget_row_label, TypedValue.COMPLEX_UNIT_DIP, share.nameSize)
        val value = share.value(bar)
        val id = when (bar.row.color) { Rose -> R.id.widget_row_warning; JadeBright -> R.id.widget_row_gain; else -> R.id.widget_row_value }
        if (value.isNotEmpty()) {
            show(id, true)
            setImageViewBitmap(id, amount(context, value, share.amountSize))
            setContentDescription(id, bar.row.value.spoken(s))
        } else if (id == R.id.widget_row_warning) ink(context, R.id.widget_row_label, if (on) R.color.khoi_warning_on else R.color.khoi_warning)
        // Without a head the line begins at the edge, which a launcher can be told since Android 12.
        val progress = bar.row.progress.takeIf { headed || Build.VERSION.SDK_INT >= 31 }
        if (!headed && Build.VERSION.SDK_INT >= 31) setViewLayoutMargin(R.id.widget_row_bar, RemoteViews.MARGIN_START, 0f, TypedValue.COMPLEX_UNIT_DIP)
        show(R.id.widget_row_bar, progress != null)
        progress?.let { setProgressBar(R.id.widget_row_bar, 1000, (it * 1000).roundToInt().coerceAtLeast(if (it > 0) 20 else 0), false) }
    }

internal fun blockCategories(context: Context, data: WidgetData, size: SizeF): RemoteViews {
    val book = decodeCategories(data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value)
    val face = categoriesFace(data)
    val rows = data.categories
    val whole = data.spending.charts.expenses.coerceAtLeast(1)
    return list(
        context, data.s.pick("Tiền đi đâu", "Where it goes"), face, face.rows.zip(rows) { row, category ->
            val share = "${(category.amount * 100.0 / whole).roundToInt()}%"
            Bar(if (data.setup.category == CategoryValue.SHARE) row.copy(value = Amount(share)) else row, efCategoryIcon(category.label, book),
                tail = if (data.setup.category == CategoryValue.BOTH) share else "", id = category.label)
        },
        size, data, rows.firstOrNull()?.let { efCategoryIcon(it.label, book) } ?: EfIcons.Chart, stage = Part.TOTAL in data.setup,
    )
}

internal fun blockCards(context: Context, data: WidgetData, size: SizeF): RemoteViews = cardsFace(data).let { face ->
    list(context, data.s.pick("Số dư thẻ", "Card balances"), face, face.rows.zip(data.cards) { row, card ->
        // What was spent with a credit card must not pass for a balance.
        Bar(row, EfIcons.CreditCard, tint = cardColor(card).toArgb(), name = card.name, tail = if (card.prepaid) "" else data.s.pick("đã chi", "spent"), id = card.id)
    },
        size, data, EfIcons.CreditCard, first = false, stage = Part.FIRST in data.setup)
}

internal fun blockRecent(context: Context, data: WidgetData, size: SizeF): RemoteViews {
    val book = decodeCategories(data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value)
    val face = recentFace(data)
    val time = Part.TIME in data.setup && size.width >= 260
    if (time) data.shown += Part.TIME
    return list(context, data.s.pick("Khoản gần đây", "Latest entries"), face, face.rows.zip(data.recent) { row, entry ->
        Bar(row, when (entry.effectiveKind) { Kind.TOPUP -> EfIcons.CreditCard; Kind.REFUND -> EfIcons.Undo; else -> efCategoryIcon(entry.category, book) },
            tail = if (time) row.lead else "")
    }, size, data, EfIcons.Bill)
}

internal fun blockUpcoming(context: Context, data: WidgetData, size: SizeF): RemoteViews = upcomingFace(data).let { face ->
    list(context, data.s.pick("Sắp đến hạn", "Coming up"), face, face.rows.zip(data.ahead) { row, item ->
        // What is due comes first, as in "Trả thẻ Visa", so that a long name is what gets cut.
        val statement = data.s.pick(if (size.width < 220) "Sao kê" else "Chốt sao kê", "Statement")
        Bar(row, lead = row.lead, name = if (item.kind == UpcomingKind.STATEMENT) "$statement ${item.name}" else row.label)
    }, size, data, EfIcons.Calendar)
}

/** A list of all goals and what they come to. A single one has the widget to itself, so there it says all it knows. */
internal fun blockSavings(context: Context, data: WidgetData, size: SizeF): RemoteViews {
    val s = data.s
    val several = data.savings.size > 1
    val says = data.setup.goal
    val total = data.savedInAll.takeIf { Part.TOTAL in data.setup }
    val (title, short) = s.pick("ĐÃ ĐỂ DÀNH", "SAVED SO FAR") to s.pick("ĐÃ CÓ", "SAVED")
    val target = data.targetInAll?.takeUnless { data.hidden }?.let { "/ ${it.brief}" }
    val face = savingsFace(data).copy(title = if (target == null) title else "$title $target", shortTitle = target ?: short, total = total)
    val same = data.savings.map(Saving::currency).distinct().size == 1
    // Two cells need every letter for the name, so the currency goes where all have the same.
    fun short(saving: Saving) = data.ofTarget(saving).brief.let { if (same) it.substringBeforeLast('\u00a0') else it }
    val narrow = size.width < 220
    // At the smallest a row gets, both amounts have to leave a name three letters. Else all say how far they are.
    val words = says == GoalValue.BOTH && (!narrow || data.hidden || context.fontScale.let { minOf(it, 1.3f) * .85f }.let { scale ->
        val (amount, name) = amountPaint(context, 140 * scale) to launcherPaint(13 * scale)
        data.savings.all { amount.measureText(short(it)) + min(name.measureText(it.name), name.measureText("Abc…")) * WIDER <= (size.width - 2 * SIDE - 28) * 10 }
    })
    fun missing(saving: Saving) = data.money(SavingStatus(saving, data.today).left, saving.currency)
    val bars = face.rows.zip(data.savings) { row, saving ->
        // The line along its foot says the share as well, so the words for it are the first to go.
        val share = "${((row.progress ?: 0f) * 100).toInt()}%"
        val value = when {
            says == GoalValue.MISSING -> missing(saving)
            !several && says == GoalValue.BOTH -> row.value
            !several || !words -> Amount(share)
            narrow && !data.hidden -> Amount(short(saving))
            else -> data.ofTarget(saving)
        }
        val known = value.full == share
        if (several) Bar(row.copy(value = value), EfIcons.Coins, tail = if (!known && (size.width >= 300 || data.hidden && !narrow)) share else "", id = saving.id)
        // The number on the stage says what it is where it is not what was saved.
        else Bar(row.copy(value = value), EfIcons.Coins, id = saving.id, stageTail = if (says == GoalValue.MISSING) s.pick("còn thiếu", "to go") else if (known) s.pick("đã có", "saved") else share)
    }
    val more = when {
        several -> if (says == GoalValue.BOTH) data.savings.map { data.facts(it).first() } else emptyList()
        // What was saved, where the number is another one, in place of what the number says already.
        else -> data.savings.flatMap { saving ->
            val saved = RowFace(s.pick("Đã có", "Saved"), data.money(saving.saved, saving.currency))
            if (says == GoalValue.BOTH) data.facts(saving) else listOf(saved) + data.facts(saving).drop(if (says == GoalValue.MISSING && !SavingStatus(saving, data.today).done) 1 else 0)
        }
    }
    return list(context, s.pick("Để dành", "Savings"), face, bars, size, data, EfIcons.Coins, first = false, more = more.map(::Bar), equal = several)
}

/** What all goals hold together; null for a single one, and where they are in different currencies. */
internal val WidgetData.savedInAll: Amount? get() = inAll(Saving::saved)
internal val WidgetData.targetInAll: Amount? get() = inAll(Saving::target)
private fun WidgetData.inAll(amount: (Saving) -> Long) =
    savings.takeIf { it.size > 1 }?.map(Saving::currency)?.distinct()?.singleOrNull()?.let { unit -> money(savings.sumOf(amount), unit) }

/** "275 / 600 €", "74,2 / 162 tr ₫": what both amounts have in common is said once, and cents only where there are any. */
internal fun WidgetData.ofTarget(saving: Saving): Amount {
    if (hidden) return Amount(MASK)
    fun join(saved: String, target: String): String {
        val common = target.drop(target.indexOfLast(Char::isDigit) + 1)
        return (if (saved.endsWith(common)) saved.removeSuffix(common) else saved.substringBeforeLast('\u00a0')) + "\u00a0/\u00a0" + target
    }
    fun whole(text: String) = text.replace(' ', '\u00a0').replace(Regex("\\${NumberStyle.current.decimal}00(?=\\D)"), "")
    val (saved, target) = money(saving.saved, saving.currency) to money(saving.target, saving.currency)
    return join(saved.brief, target.brief).let { Amount(join(whole(saved.full), whole(target.full)), it, it) }
}

/** What its page says about a goal besides its number, the most useful first. */
internal fun WidgetData.facts(saving: Saving): List<RowFace> = SavingStatus(saving, today).let { status ->
    fun fact(vi: String, en: String, value: Amount, color: androidx.compose.ui.graphics.Color = Paper) = RowFace(s.pick(vi, en), value, color = color)
    val target = money(saving.target, saving.currency)
    if (status.done) listOf(fact("Đã đủ", "Complete", target, JadeBright)) else listOfNotNull(
        fact("Còn thiếu", "To go", money(status.left, saving.currency)),
        status.monthly?.let { fact("Mỗi tháng", "A month", money(it, saving.currency)) },
        saving.due.takeIf(String::isNotEmpty)?.let { if (status.late) fact("Trễ hạn", "Overdue", Amount(displayDate(it)), Rose) else fact("Hạn", "Due", Amount(displayDate(it))) },
        fact("Đích", "Target", target),
    )
}

// ——— This month ———

internal fun blockMonth(context: Context, data: WidgetData, size: SizeF): RemoteViews = board(context, R.layout.khoi_month, WidgetAction.ANALYSIS).apply {
    val face = monthFace(data)
    val buttons = data.setup.buttons.orEmpty().takeIf { size.height >= 150 }.orEmpty()
    feet(context, data, buttons, size.width)
    val all = size.height - if (buttons.isEmpty()) 0f else FOOT
    val line = 18 * context.fontScale + 4
    // The sentence needs a certain width even in its smallest print.
    val says = data.setup.line != MonthLine.NONE && size.width >= 170
    val chart = Part.CHART in data.setup
    // Without the days the number has the widget to itself.
    val high = if (chart) (all * .5f).coerceIn(70f, 100f) else all - if (says) line + 18 else 0f
    stage(context, size.width, high, face.figure, face.title, face.shortTitle, EfIcons.Chart, data.s)
    var left = all - high - 18
    val detail = says && (!chart || left - line >= 24)
    if (detail) { left -= line; data.shown += Part.DETAIL }
    show(R.id.widget_detail, detail)
    setTextViewText(R.id.widget_detail, face.detail)
    val bars = chart && left >= 14
    // Even without the days their place keeps the buttons at the foot.
    setViewVisibility(R.id.widget_bars, if (bars) View.VISIBLE else if (detail && buttons.isNotEmpty()) View.INVISIBLE else View.GONE)
    if (!bars) return@apply
    data.shown += Part.CHART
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
    val buttons = data.setup.buttons ?: listOf(WidgetAction.CLOSE_DAY)
    val high = size.height - if (buttons.isEmpty()) 0f else FOOT
    val wide = size.width >= 220
    val field = if (wide) size.width * .5f else size.width
    setImageViewBitmap(R.id.widget_figure, picture(context, size.width, high) { paint ->
        val dp = context.density
        val (w, h) = field * dp to high * dp
        slab(context, if (wide) quad(0f, 0f, w, 0f, w * .8f, h, 0f, h) else quad(0f, 0f, w, 0f, w, h * .84f, 0f, h), paint)
        // The flame of the closing page, with the number cut out of it in yellow.
        val middle = w * (if (wide) .43f else .5f)
        // It takes 58 % of its square, and has to stay on the slab in a widget taller than wide.
        val most = high * (if (wide) 1.04f else .96f) * dp
        val flame = minOf(most, (middle - 8 * dp) / .292f)
        translate(middle - flame / 2, h - flame * .94f - (most - flame) * .4f)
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
        val week = high >= 74 && Part.WEEK in data.setup
        if (week) data.shown += Part.WEEK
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
    feet(context, data, buttons, size.width)
}

// ——— Quick entry ———

/** Tiles like the categories of quick entry. One row begins with the commands and fills up with categories; of more rows the first has the commands. */
internal fun blockQuick(context: Context, data: WidgetData, size: SizeF): RemoteViews = board(context, R.layout.khoi_quick, null).apply {
    val s = data.s
    val book = decodeCategories(data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value)
    val rows = ((size.height - 10) / 46).toInt().coerceIn(1, 3)
    val cells = ((size.width - 12) / 56).toInt().coerceIn(1, 6)
    val high = (size.height - 12) / rows - 5 - 17 * context.fontScale
    val lines = listOf(R.id.widget_quick_main, R.id.widget_quick_first, R.id.widget_quick_second)
    fun tile(@IdRes line: Int, name: String, spoken: String, icon: ImageVector, action: WidgetAction, category: String = "", main: Boolean = false) =
        addView(line, RemoteViews(context.packageName, if (main) R.layout.khoi_tile_main else R.layout.khoi_tile).apply {
            setTextViewText(R.id.widget_button_name, name)
            setContentDescription(R.id.widget_button, spoken)
            setImageViewBitmap(R.id.widget_button_sign, glyph(context, icon, (high - 6).coerceIn(12f, 24f)))
            setOnClickPendingIntent(R.id.widget_button, openApp(context, action, category))
        })
    lines.forEach { removeAllViews(it) }
    val commands = data.setup.buttons ?: COMMANDS
    val shortcuts = data.shortcuts
    // An empty widget would be of no use to anyone.
    val main = (if (commands.isEmpty() && shortcuts.isEmpty()) COMMANDS.take(1) else commands).take(cells)
    val rest = if (rows == 1) listOf(shortcuts.take(cells - main.size)) else shortcuts.chunked(cells.coerceAtMost(4))
    val tiles: List<List<(Int) -> Unit>> = listOf(main.map { action ->
        { line: Int -> commandOf(action, s).let { data.shown += action; tile(line, it.name, it.name, it.icon, action, main = action == main.first()) } }
    }) + rest.mapIndexed { row, names -> names.mapIndexed { at, name ->
        { line: Int -> s.categoryLabel(name).let {
            data.shown += name
            tile(line, it, s.pick("Ghi khoản chi: $it", "Log an expense: $it"), efCategoryIcon(name, book), WidgetAction.ADD_EXPENSE, name, main = main.isEmpty() && row == 0 && at == 0)
        } }
    } }
    val shown = (if (rows == 1) listOf(tiles.flatten()) else tiles).filter { it.isNotEmpty() }.take(rows)
    lines.forEachIndexed { at, line ->
        show(line, at < shown.size)
        shown.getOrNull(at)?.forEach { it(line) }
    }
}
