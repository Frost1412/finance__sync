package vn.qltc.sokysu.khoi.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.text.TextPaint
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.ceil
import vn.qltc.sokysu.R
import vn.qltc.sokysu.data.CATEGORY_PREF
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.SavingStatus
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.compactMoney
import vn.qltc.sokysu.data.decodeCategories
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.khoi.FLAME
import vn.qltc.sokysu.khoi.cardColor
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.splitAmount
import vn.qltc.sokysu.widget.COMMANDS
import vn.qltc.sokysu.widget.DayNumber
import vn.qltc.sokysu.widget.GoalValue
import vn.qltc.sokysu.widget.MonthLine
import vn.qltc.sokysu.widget.MonthNumber
import vn.qltc.sokysu.widget.Part
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.WidgetKind
import vn.qltc.sokysu.widget.monthFace
import vn.qltc.sokysu.widget.openApp

/*
 * Widgets one cell high or wide. They are there to be read, so they are the near-square blocks in which the kit keeps data: a name, one
 * number with its label, and what that number stands in, such as a limit, the days of the month or a second card. Only what does
 * something is a field to press, and looks like one: a yellow slab, or the foot of the streak.
 */

/** Cells of a phone turned on its side are lower than this. The label goes, the name and the number stay. */
private const val LOW = 72f
private const val CORNER = 4f
private const val YELLOW = 0xFFFFEF00.toInt()
private const val SLAB = 0xFFFFE600.toInt()
private const val INK = 0xFF222222.toInt()
private const val PAPER = 0xFFFFFDFD.toInt()
private const val RED = 0xFFA32A2C.toInt()

/** Corners as the kit has them on a card. Launchers since Android 12 leave a widget alone that cuts its own. */
internal fun RemoteViews.nearSquare() = apply { setInt(android.R.id.background, "setBackgroundResource", R.drawable.khoi_card) }

/** What a tap does: [open] anywhere, unless there is a [second] half or a slab at the [end]. [said] is for a screen reader. */
private class Press(
    val said: String, val open: WidgetAction?, val second: Pair<String, WidgetAction>? = null, val end: Pair<String, WidgetAction>? = null,
    val category: String = "", val secondCategory: String = "",
)

/** Null when the widget is larger than that, or a list, which says nothing with one line left. */
internal fun blockCell(context: Context, kind: WidgetKind, data: WidgetData, size: SizeF): RemoteViews? {
    val tall = size.width < 100 && size.height >= 100
    if (!tall && size.height >= 100 || kind == WidgetKind.QUICK && size.width >= 220) return null
    val cell = Cell(context, size, tall, data)
    val press = when (kind) {
        WidgetKind.DAY -> cell.day()
        WidgetKind.QUICK -> cell.quick()
        WidgetKind.MONTH -> cell.month()
        WidgetKind.STREAK -> cell.streak()
        WidgetKind.CARDS -> cell.cards()
        WidgetKind.SAVINGS -> cell.savings()
        else -> return null
    }
    return RemoteViews(context.packageName, if (tall) R.layout.khoi_cell_tall else R.layout.khoi_cell).apply {
        cell.show(this)
        listOf(android.R.id.background, R.id.cell_main).forEach { setOnClickPendingIntent(it, openApp(context, press.open, press.category)) }
        setContentDescription(R.id.cell_main, press.said)
        listOf(Triple(R.id.cell_second, press.second, press.secondCategory), Triple(R.id.cell_end, press.end, "")).forEach { (id, part, category) ->
            setViewVisibility(id, if (part == null) View.GONE else View.VISIBLE)
            if (part == null) return@forEach
            setContentDescription(id, part.first)
            setOnClickPendingIntent(id, openApp(context, part.second, category))
        }
    }
}

/** A number and the small signs behind it, in full and as short as it gets. */
private class Money(val full: Pair<String, String>, val brief: Pair<String, String> = full)

/** One picture as large as the widget, drawn in dp. All but [Cell.art] are masks: only their shape counts, the layout has the colour. */
private class Layer(context: Context, size: SizeF, config: Bitmap.Config) {
    val dp = context.resources.displayMetrics.density
    val bitmap: Bitmap = Bitmap.createBitmap(ceil(size.width * dp).toInt().coerceAtLeast(1), ceil(size.height * dp).toInt().coerceAtLeast(1), config)
        .also { it.density = context.resources.displayMetrics.densityDpi }
    val canvas = Canvas(bitmap).apply {
        scale(dp, dp)
        clipPath(Path().apply { addRoundRect(0f, 0f, size.width, size.height, CORNER, CORNER, Path.Direction.CW) })
    }
}

private class Cell(private val context: Context, size: SizeF, private val tall: Boolean, private val data: WidgetData) {
    private val s = data.s
    private val width = size.width
    private val height = size.height
    private val small = !tall && width < 100
    private val low = height < LOW
    private val left = if (tall || small) 7f else 11f
    private val unit = data.view.currency
    private val setup = data.setup
    private val rail = Layer(context, size, Bitmap.Config.ALPHA_8)
    private val bar = Layer(context, size, Bitmap.Config.ALPHA_8)
    private val art = Layer(context, size, Bitmap.Config.ARGB_8888)
    private val ink = Layer(context, size, Bitmap.Config.ALPHA_8)
    private val soft = Layer(context, size, Bitmap.Config.ALPHA_8)
    private val dp = ink.dp
    private val black = context.resources.getFont(R.font.harmonyos_sans_black)
    private val bold = context.resources.getFont(R.font.harmonyos_sans_bold)
    private val medium = context.resources.getFont(R.font.harmonyos_sans_medium)

    fun show(views: RemoteViews) = listOf(R.id.cell_rail to rail, R.id.cell_bar to bar, R.id.cell_art to art, R.id.cell_ink to ink, R.id.cell_soft to soft)
        .forEach { (id, layer) -> views.setImageViewBitmap(id, layer.bitmap) }

    // ——— Shapes ———

    private fun paint(color: Int = INK) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val clear = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)

    private fun rect(layer: Layer, x: Float, y: Float, w: Float, h: Float, color: Int = INK) = layer.canvas.drawRect(x, y, x + w, y + h, paint(color))
    private fun field(vararg points: Float) = Path().apply { moveTo(points[0], points[1]); for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1]); close() }

    /** Yellow with fine slanted lines, like every slab of the app. */
    private fun slab(field: Path) = art.canvas.run {
        drawPath(field, paint(SLAB))
        save()
        clipPath(field)
        // Not those of the canvas, which counts in pixels.
        val (wide, high) = this@Cell.width to this@Cell.height
        var x = -high
        while (x < wide) { drawLine(x, high, x + high, 0f, paint(0x14000000).apply { strokeWidth = 1f }); x += 7.07f }
        restore()
    }

    private fun sign(layer: Layer, icon: ImageVector, x: Float, y: Float, size: Float, cut: Boolean = false) = layer.canvas.run {
        save(); translate(x, y); sign(icon, size, paint().apply { if (cut) xfermode = clear }); restore()
    }

    /** The plate of squares behind a number. */
    private fun grid(x: Float, y: Float, w: Float, h: Float) {
        var top = y
        while (top + 4.5f <= y + h) { var at = x; while (at < x + w) { rect(ink, at, top, 4.5f, 4.5f, 0x1F000000); at += 7 }; top += 7 }
    }

    /** What is used of a limit, along the whole foot. The mark is where the calendar stands. */
    private fun foot(part: Float, tick: Float? = null) {
        val h = if (low) 6f else if (small) 9f else 8f
        rect(rail, 0f, height - h, width, h)
        rect(art, 0f, height - h, width * part.coerceIn(0f, 1f), h, if (part > 1) RED else YELLOW)
        tick?.let { mark(width * it - 1, height - h - 3, 2f, h + 3, 1.5f, 0f) }
    }

    /** A line with a gap on both sides. */
    private fun mark(x: Float, y: Float, w: Float, h: Float, gapX: Float, gapY: Float) {
        listOf(rail, art).forEach { it.canvas.drawRect(x - gapX, y - gapY, x + w + gapX, y + h + gapY, paint().apply { xfermode = clear }) }
        rect(ink, x, y, w, h)
    }

    // ——— Words and numbers ———

    /** [text] and [tail] on the baseline [y], from [x] on or up to it. Smaller where there is no [room], then without the end of the name. Returns its width. */
    private fun text(
        layer: Layer, text: String, x: Float, y: Float, size: Float, room: Float, font: android.graphics.Typeface = bold, align: Paint.Align = Paint.Align.LEFT,
        tail: String = "", color: Int = INK, cut: Boolean = false,
    ): Float {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply { typeface = font; this.color = color; if (cut) xfermode = clear }
        val whole = if (tail.isEmpty()) text else "$text · $tail"
        // Measured ten times as large: letter widths at the real size are rounded to whole pixels.
        paint.textSize = size * grown(context) * 10
        val print = (size * grown(context) * minOf(1f, room * 10 / paint.measureText(whole))).coerceAtLeast(LEAST_PRINT)
        paint.textSize = print * 10
        val shown = withTail(text, tail, paint, room * 10)
        val wide = paint.measureText(shown) / 10
        paint.textSize = print
        layer.canvas.drawText(shown, when (align) { Paint.Align.LEFT -> x; Paint.Align.RIGHT -> x - wide; Paint.Align.CENTER -> x - wide / 2 }, y, paint)
        return wide
    }

    private fun wide(text: String, size: Float, font: android.graphics.Typeface) = TextPaint(Paint.LINEAR_TEXT_FLAG).apply { typeface = font; textSize = size * 10 }.measureText(text) / 10

    /** The name of the widget, small and quiet at its head. */
    private fun name(text: String, x: Float = left, y: Float = if (low) 12.5f else if (small) 14f else 15f, room: Float = width - x - 4, align: Paint.Align = Paint.Align.LEFT) =
        text(soft, "// $text", x, y, 8.75f, room, align = align)

    /** The solid label of a number: what it says stands out of the strip in the colour below it. Returns its width. */
    private fun label(text: String, x: Float, y: Float, room: Float, bad: Boolean = false, tail: String = "", align: Paint.Align = Paint.Align.LEFT, pad: Float = 5f): Float {
        val paint = TextPaint(Paint.LINEAR_TEXT_FLAG).apply { typeface = bold }
        val whole = if (tail.isEmpty()) text else "$text · $tail"
        paint.textSize = 90 * grown(context)
        val print = (9 * grown(context) * minOf(1f, (room - 2 * pad) * 10 / paint.measureText(whole))).coerceAtLeast(LEAST_PRINT)
        paint.textSize = print * 10
        val shown = withTail(text, tail, paint, (room - 2 * pad) * 10)
        val wide = paint.measureText(shown) / 10 + 2 * pad
        val from = if (align == Paint.Align.RIGHT) x - wide else x
        rect(if (bad) art else ink, from, y, wide, 16f, if (bad) RED else INK)
        text(if (bad) art else ink, shown, from + pad, y + 8 + print * .36f, print / grown(context), wide, color = if (bad) PAPER else INK, cut = !bad)
        return wide
    }

    /** Its digits begin at [y] and are set at most [size] large: every one as long as they can still be read, else the short form. */
    private fun number(money: Money, x: Float, y: Float, size: Float, room: Float) {
        fun set(text: Pair<String, String>) = if (text.first == MASK) figure(context, MASK, size * dp, room * dp) else number(context, text.first, text.second, size * dp, room * dp)
        val figure = set(money.full).takeIf { it.tall >= 15 * .8f * dp || money.full.first == MASK } ?: set(money.brief)
        val top = y + (size * .8f - figure.tall / dp) / 2
        ink.canvas.drawBitmap(figure.image, null, RectF(x, top, x + figure.image.width / dp, top + figure.image.height / dp), paint().apply { isFilterBitmap = true })
    }

    /** "385 K", "12,5 tr", and below ten thousand the currency: "27,2 €". */
    private fun money(text: String, amount: Long, currency: String = unit): Money {
        if (text == MASK) return Money(MASK to "")
        val short = compactMoney(amount, currency)
        val end = short.indexOfLast(Char::isDigit) + 1
        val whole = short.take(end).substringBefore(NumberStyle.current.decimal)
        val sign = short.drop(end).trim().ifEmpty { moneyText(amount, currency).takeLastWhile { it != ' ' && it != '\u00a0' } }
        return Money(splitAmount(text), (if ('≈' in text) "≈" else "") + whole to short.take(end).drop(whole.length) + "\u00a0" + sign)
    }

    private fun said(label: String, text: String) = "$label: " + if (text == MASK) s.pick("Đang ẩn số tiền", "Amount hidden") else text

    // ——— Today ———

    fun day(): Press {
        val face = widgetFace(data.view, data.hidden, s, setup.day)
        val budget = face.budget
        val bar = budget != null && Part.BAR in setup
        val detail = Part.DETAIL in setup
        val command = (setup.buttons ?: USUAL).firstOrNull()?.takeUnless { small }?.let { data.shown += it; commandOf(it, s, data.view.streak.closedToday) }
        // A plus for the usual one, and its own sign for any other.
        val sign = if (command?.action == WidgetAction.ADD_EXPENSE) EfIcons.Plus else command?.icon
        val money = money(face.figure, face.amount)
        val brief = tall || small
        val label = when {
            budget == null || setup.day == DayNumber.SPENT -> s.pick("ĐÃ CHI", "SPENT")
            budget.over -> if (brief) s.pick("VƯỢT", "OVER") else s.pick("VƯỢT HẠN MỨC", "OVER LIMIT")
            setup.day == DayNumber.MONTH -> if (brief) s.pick("CẢ THÁNG", "MONTH") else s.pick("THÁNG NÀY CÒN", "LEFT THIS MONTH")
            budget.leftToday < 0 -> s.pick("QUÁ NHỊP", if (brief) "OVER" else "OVER PACE")
            else -> if (brief) s.pick("CÒN LẠI", "LEFT") else s.pick("CÒN CHI ĐƯỢC", "LEFT TO SPEND")
        }
        name(s.pick("HÔM NAY", "TODAY"))
        if (tall) {
            grid(6f, 21f, width, 26f)
            number(money, left, 21f, 29f, width - 12)
            label(label, left, 51f, width - 12, face.alarm)
            val top = if (sign == null) height else height - 48
            if (sign != null) {
                slab(field(0f, top + 14, width, top, width, height, 0f, height))
                sign(art, sign, width / 2 - 11, height - 32, 22f)
            }
            if (budget == null) {
                if (detail && top > 122) {
                    data.shown += Part.DETAIL
                    text(soft, s.pick("Tháng này", "This month"), left, 92f, 9f, width - 12, medium)
                    number(money(if (data.hidden) MASK else moneyText(data.view.spentMonth, unit), data.view.spentMonth), left, 97f, 21f, width - 14)
                }
            } else if (bar && top > 122) gauge(budget.used, budget.elapsed, 80f, top - 88, budget.daysLeft, detail)
        } else {
            val slab = if (sign == null) 0f else 51f
            // A longer block has room for what the limit is made of.
            val more = width >= 220 && budget != null && !data.hidden && detail
            number(money, left, if (low) 16f else 20f, if (low) 26f else if (small) 29f else 33f, if (small) width - 12 else width - 12 - slab - if (width >= 220) 92 else 0)
            if (!low) label(label, left, if (small) 48f else 53f, if (small) width - 12 else width - 16 - slab, face.alarm)
            if (!small) {
                val end = height - if (!bar) 0f else if (low) 6f else 8f
                if (!low) grid(8f, 20f, width - 11 - slab - if (width >= 220) 92 else 0, 27f)
                if (sign != null) {
                    slab(field(width - 33, 0f, width, 0f, width, end, width - 55, end))
                    sign(art, sign, width - 35, end / 2 - 12, 25f)
                }
                if (more) budget?.let {
                    data.shown += Part.DETAIL
                    text(ink, data.money(it.spent, unit).brief, width - 11 - slab, if (low) 25f else 34f, 12f, 88f, align = Paint.Align.RIGHT)
                    text(soft, "/ ${data.money(it.limit, unit).brief} · ${s.days(it.daysLeft)}", width - 11 - slab, if (low) 38f else 47f, 9.5f, 88f, medium, Paint.Align.RIGHT)
                }
            }
            if (bar) budget?.let { data.shown += Part.BAR; foot(it.used, it.elapsed) }
        }
        val end = command?.open?.let { (if (it == WidgetAction.ADD_EXPENSE) s.pick("Ghi khoản chi", "Log an expense") else command.name) to it }
        return Press(said(face.title, face.figure), null, end = end)
    }

    /** The limit as a column, filled as far as it is used. */
    private fun gauge(used: Float, elapsed: Float, y: Float, h: Float, days: Int, words: Boolean) {
        data.shown += Part.BAR
        rect(rail, 8f, y, 16f, h)
        val part = used.coerceIn(0f, 1f)
        rect(art, 8f, y + h * (1 - part), 16f, h * part, if (used > 1) RED else YELLOW)
        mark(5f, y + h * (1 - elapsed) - 1, 22f, 2f, 0f, 1.5f)
        if (!words) return
        data.shown += Part.DETAIL
        val room = width - 35
        text(ink, "${(used * 100).toInt()}%", 31f, y + 12, 14f, room, black)
        text(soft, s.pick("đã dùng", "used"), 31f, y + 22, 9f, room, medium)
        text(ink, s.days(days), 31f, y + h, 9f, room)
        text(soft, s.pick("còn", "left"), 31f, y + h - 10, 9f, room, medium)
    }

    // ——— This month ———

    fun month(): Press {
        val face = monthFace(data)
        val money = money(face.figure.full, face.amount)
        val spent = when (setup.month) { MonthNumber.SPENT -> s.pick("ĐÃ CHI", "SPENT"); MonthNumber.INCOME -> s.pick("TIỀN VÀO", "MONEY IN"); MonthNumber.LEFT -> s.pick("CÒN LẠI", "LEFT") }
        val over = if (setup.month == MonthNumber.SPENT) data.view.budget?.over == true else face.alarm
        val charted = Part.CHART in setup
        if (charted) data.shown += Part.CHART
        name(s.pick("THÁNG ${data.today.monthValue}", if (tall || small) "MONTH" else "THIS MONTH"))
        if (tall) {
            grid(6f, 21f, width, 26f)
            number(money, left, 21f, 27f, width - 12)
            label(spent, left, 49f, width - 12, over)
            // The last days one below the other, as many as there is room for.
            val rows = if (charted) ((height - 84) / 14).toInt().coerceIn(0, 14) else 0
            val first = maxOf(1, face.today - rows + 1)
            val shown = (first until first + rows).filter { it <= face.days.size }
            val most = shown.maxOfOrNull { face.days[it - 1] }?.coerceAtLeast(1) ?: 1
            shown.forEachIndexed { at, day ->
                val y = 77.5f + at * 14
                text(if (day == face.today) ink else soft, "$day", 19f, y + 7.7f, 9f, 14f, align = Paint.Align.RIGHT)
                rect(bar, 23f, y, width - 30, 9f)
                if (day <= face.today) rect(if (day == face.today) art else ink, 23f, y, maxOf(1.5f, (width - 30) * face.days[day - 1] / most), 9f, if (day == face.today) YELLOW else INK)
            }
        } else if (small) {
            number(money, left, if (low) 16f else 19f, if (low) 26f else 27f, width - 12)
            // Over the limit the word is a red label, for which the bars make room.
            if (over && !low) label(spent, left, 42f, width - 12, bad = true) else if (!low) text(soft, spent.lowercase(), left, 51f, 9f, width - 12, medium)
            val first = maxOf(1, face.today - 9)
            val high = if (low) 12f else if (over) 14f else 20f
            if (charted) chart(face.days, first until first + 10, face.today, left, height - 7 - high + if (low) 2 else 0, width - 14, high)
        } else {
            val day = data.charts.net / data.today.dayOfMonth
            if (setup.line != MonthLine.NONE) data.shown += Part.DETAIL
            if (!data.hidden && setup.line != MonthLine.NONE) text(soft, data.money(day, unit).brief + s.pick("/ngày", "/day"), width - 10, 15f, 9f, width - 90, medium, Paint.Align.RIGHT)
            number(money, left, if (low) 16f else 19f, if (low) 26f else 31f, width - 66)
            // Beside the number there is room for one word only.
            val word = when (setup.month) { MonthNumber.SPENT -> spent; MonthNumber.INCOME -> s.pick("VÀO", "IN"); MonthNumber.LEFT -> s.pick("CÒN", "LEFT") }
            if (!low) label(word, width - 10, 24f, 44f, over, align = Paint.Align.RIGHT)
            if (charted) chart(face.days, 1..face.days.size, face.today, left, if (low) 41f else 50f, width - 22, height - if (low) 46f else 57f)
        }
        return Press(said(face.title, face.figure.full), WidgetAction.ANALYSIS)
    }

    /** One bar a day from a common floor. A day without spending and those ahead keep a thin mark, so that a gap reads as zero. */
    private fun chart(days: List<Long>, shown: IntRange, today: Int, x: Float, y: Float, w: Float, h: Float) {
        val step = w / shown.count()
        val most = shown.maxOf { days.getOrElse(it - 1) { 0 } }.coerceAtLeast(1)
        shown.forEachIndexed { at, day ->
            val tall = maxOf(1.5f, h * days.getOrElse(day - 1) { 0 } / most)
            rect(if (day > today) rail else if (day == today) art else ink, x + at * step, y + h - tall, step * .72f, tall, if (day == today) YELLOW else INK)
        }
    }

    // ——— The streak ———

    fun streak(): Press {
        val streak = data.view.streak
        val days = streak.week.map { it.second }
        val button = (setup.buttons ?: listOf(WidgetAction.CLOSE_DAY)).firstOrNull()?.let { data.shown += it; commandOf(it, s, streak.closedToday) }
        val week = Part.WEEK in setup
        if (tall) {
            // What a longer block has over goes to the flame.
            val more = (height - 182).coerceAtLeast(0f)
            slab(field(0f, 0f, width, 0f, width, 76 + more * .6f, 0f, 86 + more * .6f))
            flame(streak.current, width / 2, 5 + more * .3f, 77f)
            if (height >= 175) {
                name(s.pick("CHUỖI", "STREAK"), y = 102 + more * .7f)
                if (week) listOf(days.take(4), days.drop(4)).forEachIndexed { row, part -> week(part, 8f, 109 + more * .7f + row * 16, 14f) }
            }
            button?.let { close(0f, height - 35, 35f, it) }
        } else if (small) {
            val foot = if (button == null) 0f else if (low) 22f else 25f
            slab(field(0f, 0f, width, 0f, width, height - foot - 6, 0f, height - foot))
            flame(streak.current, width / 2, 1f, height - foot - 2)
            button?.let { close(0f, height - foot, foot, it) }
        } else {
            slab(field(0f, 0f, 66f, 0f, 54f, height, 0f, height))
            flame(streak.current, 30f, if (low) 2f else 4f, if (low) 54f else 72f)
            name(if (width >= 180) s.pick("CHUỖI CHỐT SỔ", "CLOSING STREAK") else s.pick("CHUỖI NGÀY", "STREAK"), width - 7, room = width - 77, align = Paint.Align.RIGHT)
            val step = minOf(14f, (width - 77) / 7)
            if (week) week(days, width - 5 - 7 * step, if (low) 19f else 22f, step)
            if (!low) text(ink, s.pick("ngày liên tiếp", if (streak.current == 1) "day in a row" else "days in a row"), width - 7, 47f, 9.5f, width - 77, medium, Paint.Align.RIGHT)
            button?.let { close(62f, height - if (low) 24f else 27f, if (low) 24f else 27f, it) }
        }
        val does = when {
            streak.closedToday -> s.pick("Hôm nay đã chốt", "Today is closed")
            button?.action == WidgetAction.CLOSE_DAY -> s.pick("Chốt sổ hôm nay", "Close today")
            else -> button?.name
        }
        return Press(s.pick("Chuỗi ${s.days(streak.current)}", "Streak: ${s.days(streak.current)}") + does?.let { ". $it" }.orEmpty(), button?.open)
    }

    /** The flame of the closing page with the number in it. */
    private fun flame(count: Int, middle: Float, y: Float, size: Float) {
        sign(art, FLAME, middle - size / 2, y, size)
        val text = "$count"
        val paint = paint(YELLOW).apply { typeface = black; textAlign = Paint.Align.CENTER; letterSpacing = -.04f; textSize = size * when (text.length) { 1 -> .42f; 2 -> .34f; 3 -> .25f; else -> .2f } }
        art.canvas.drawText(text, middle, y + size * .62f + paint.textSize * .37f, paint)
    }

    private fun week(days: List<Boolean>, x: Float, y: Float, step: Float) = days.forEachIndexed { at, closed ->
        data.shown += Part.WEEK
        val side = step - 2
        rect(if (closed) ink else rail, x + at * step, y, side, side)
        if (closed) sign(ink, EfIcons.Check, x + at * step + side * .15f, y + side * .15f, side * .7f, cut = true)
    }

    private fun close(x: Float, y: Float, h: Float, button: Command) {
        val closed = button.open == null
        rect(if (closed) bar else ink, x, y, width - x, h)
        text(ink, button.name, (x + width) / 2, y + h / 2 + 4, 11f, width - x - 8, align = Paint.Align.CENTER, cut = !closed)
    }

    // ——— Cards ———

    private val WalletCard.figure get() = data.index.book(this).figure
    /** What was spent with a credit card must not pass for a balance. */
    private val WalletCard.tail get() = if (prepaid) "" else s.pick("đã chi", "spent")
    private val WalletCard.says get() = if (prepaid) s.pick("số dư", "balance") else tail
    private val WalletCard.short get() = prepaid && figure < 0

    fun cards(): Press {
        val name = s.pick("SỐ DƯ THẺ", "CARDS")
        if (data.cards.isEmpty()) return nothing(name, if (data.allCards.isEmpty()) s.pick("Chưa có thẻ", "No cards yet") else s.pick("Chưa chọn thẻ", "No card chosen"), s.pick("Thêm thẻ", "Add a card"), WidgetAction.CARDS, data.allCards.isNotEmpty())
        val shown = data.cards.take(if (small) 1 else if (tall && height >= 260) 3 else 2)
        data.shown.addAll(shown.map(WalletCard::id))
        if (shown.size == 1) data.shown += Part.FIRST
        val first = shown.first()
        fun Money(card: WalletCard) = money(data.money(card.figure, card.currency).full, card.figure, card.currency)
        fun tint(card: WalletCard) = cardColor(card).toArgb()
        if (small || tall && shown.size == 1) {
            rect(art, 0f, 0f, width, 5f, tint(first))
            name(first.name.uppercase(), y = if (low) 17f else 19f)
            number(Money(first), left, if (low) 21f else 26f, 28f, width - 12)
            if (!low) label(first.says.uppercase(), left, 57f, width - 12, first.short)
            if (tall && height >= 150) {
                art.canvas.drawPath(field(0f, 106f, width, 90f, width, height, 0f, height), paint(tint(first)))
                sign(art, EfIcons.CreditCard, width / 2 - 17, (98 + height) / 2 - 17, 34f)
            }
        } else if (tall) {
            name(name)
            val h = (height - 22 - 6 - 3 * (shown.size - 1)) / shown.size
            shown.forEachIndexed { at, card ->
                val y = 22 + at * (h + 3)
                rect(bar, 6f, y, width - 12, h)
                rect(art, 6f, y, width - 12, 5f, tint(card))
                val roomy = h >= 70
                text(ink, card.name, 12f, y + 20, 10.5f, width - 22, medium, tail = if (roomy) "" else card.tail)
                number(Money(card), 12f, y + 26, 25f, width - 22)
                if (roomy && card.short) label(card.says.uppercase(), 12f, y + 54, width - 22, bad = true) else if (roomy) text(soft, card.says, 12f, y + 64, 9f, width - 22, medium)
            }
        } else if (shown.size == 1) {
            rect(art, 0f, 0f, 8f, height, tint(first))
            name(if (low) first.name.uppercase() else name, 18f)
            if (!low) grid(16f, 20f, 84f, 27f)
            number(Money(first), 18f, if (low) 18f else 20f, 33f, width - 28)
            if (!low) label(first.name.uppercase(), 18f, 54f, width - 26, first.short, first.tail.uppercase())
        } else {
            if (!low) name(name, 7f)
            val top = if (low) 4f else 20f
            val h = (height - top - 7) / 2
            // Both amounts in the same form and size: the largest that leaves each name its first letters and what follows it.
            fun amount(card: WalletCard, brief: Boolean) = data.money(card.figure, card.currency).let { if (brief) it.brief else it.full }
            fun fits(brief: Boolean, scale: Float) = shown.all { card ->
                val end = if (card.tail.isEmpty()) "" else " · ${card.tail}"
                minOf(wide(card.name + end, LEAST_PRINT, medium), wide("Abcd…$end", LEAST_PRINT, medium)) <= width - 40 - wide(amount(card, brief), 12.5f * scale, bold)
            }
            val (brief, scale) = listOf(false, true).flatMap { brief -> listOf(grown(context), 1f, .9f).map { brief to it } }.firstOrNull { (brief, scale) -> fits(brief, scale) } ?: (true to .9f)
            shown.forEachIndexed { at, card -> row(card, amount(card, brief), top + at * (h + 3), h, tint(card), scale / grown(context)) }
        }
        return Press(shown.joinToString(". ") { said(if (it.prepaid) it.name else "${it.name} · ${it.tail}", data.money(it.figure, it.currency).full) }, WidgetAction.CARDS)
    }

    private fun row(card: WalletCard, amount: String, y: Float, h: Float, tint: Int, scale: Float) {
        rect(bar, 6f, y, width - 12, h)
        rect(art, 6f, y, 5f, h, tint)
        val end = width - 14
        val line = y + h / 2 + 4.3f
        val wide = if (amount == MASK) {
            repeat(5) { ink.canvas.drawCircle(end - 3 - it * 9, y + h / 2, 3f, paint()) }; 42f
        } else if (card.short) {
            val paint = TextPaint(Paint.LINEAR_TEXT_FLAG).apply { typeface = bold; textSize = 125f * scale * grown(context) }
            val w = minOf(paint.measureText(amount) / 10, width * .5f)
            rect(art, end - w - 4, y + h / 2 - 9, w + 8, 18f, RED)
            text(art, amount, end, line, 12.5f * scale, width * .5f, align = Paint.Align.RIGHT, color = PAPER) + 4
        } else text(ink, amount, end, line, 12.5f * scale, width * .5f, align = Paint.Align.RIGHT)
        text(ink, card.name, 18f, line, 11.5f * scale, end - wide - 8 - 18, medium, tail = card.tail)
    }

    // ——— Savings ———

    fun savings(): Press {
        val name = s.pick("ĐỂ DÀNH", "SAVINGS")
        val goal = data.savings.firstOrNull() ?: return nothing(name, if (data.allSavings.isEmpty()) s.pick("Chưa có mục tiêu", "No goal yet") else s.pick("Chưa chọn khoản", "No goal chosen"), s.pick("Đặt mục tiêu", "Set a goal"), WidgetAction.GOALS, data.allSavings.isNotEmpty())
        // A single cell has room for one number: the sum of all, else the first of them.
        if (data.savings.size > 1 && (!small || Part.TOTAL in setup)) return goals(name)
        data.shown += goal.id
        val part = SavingStatus(goal, data.today).progress
        // Cut, not rounded, as on its page: 100 % is for a goal that is reached.
        val share = Money("${(part * 100).toInt()}" to "%")
        val (saved, target) = data.money(goal.saved, goal.currency).brief to data.money(goal.target, goal.currency).brief
        val status = SavingStatus(goal, data.today)
        // Dots in place of an amount say nothing here.
        val facts = (listOf(s.pick("Đã có", "Saved") to saved) + data.facts(goal).map { it.label to it.value.brief }).filter { it.second != MASK }
        name(name)
        if (tall) {
            number(share, left, 21f, 29f, width - 12)
            label(goal.name.uppercase(), 5f, 51f, width - 9, status.late, pad = 4f)
            val shown = facts.take(((height - 106) / 25).toInt().coerceAtLeast(0))
            shown.forEachIndexed { at, (says, value) ->
                text(soft, says, left, 81f + at * 25, 9f, width - 12, medium)
                text(ink, value, left, 92.5f + at * 25, 12f, width - 12)
            }
            val top = 76f + shown.size * 25
            if (height - top < 28) foot(part) else {
                // The rest of the block fills up like a tank.
                rect(rail, 0f, top, width, height - top)
                val full = (height - top) * part
                fun level(shift: Float) = maxOf(top, height - full + shift)
                if (part > 0) slab(field(0f, level(6f), width, level(-6f), width, height, 0f, height))
                if (full >= 40) sign(art, EfIcons.Coins, width / 2 - 13, height - full / 2 - 13, 26f)
                else if (height - top - full >= 40) sign(soft, EfIcons.Coins, width / 2 - 13, top + 6, 26f)
            }
        } else {
            if (!small && !low) grid(8f, 20f, 70f, 27f)
            number(share, left, if (low) 16f else 20f, if (low) 26f else if (small) 29f else 33f, if (small) width - 12 else 74f)
            val end = if (low) 0f else if (small) label(goal.name.uppercase(), 5f, 48f, width - 9, status.late, pad = 4f) else left + label(goal.name.uppercase(), left, 53f, width - 19, status.late)
            // A longer block has a column for each fact, a short one a line where there is room for it.
            val columns = if (small || low) 0 else ((width - 96) / 72).toInt()
            if (columns >= 2) facts.take(columns).let { shown ->
                shown.forEachIndexed { at, (says, value) ->
                    val x = width - 8 - (shown.size - at) * 72 + 6
                    text(soft, says, x, 31f, 9f, 66f, medium)
                    text(ink, value, x, 45f, 12f, 66f)
                }
            } else if (!small && !data.hidden) {
                text(ink, saved, width - 8, if (low) 25f else 32f, 12f, width - 95, align = Paint.Align.RIGHT)
                text(soft, "/ $target", width - 8, if (low) 38f else 45f, 9.5f, width - 95, medium, Paint.Align.RIGHT)
                val monthly = status.monthly?.let { data.money(it, goal.currency).brief + s.pick("/tháng", "/month") }
                val left = data.money(status.left, goal.currency).brief.let { s.pick("thiếu $it", "$it to go") }
                if (!status.done) {
                    if (!low) text(soft, monthly ?: left, width - 8, 15f, 9f, width - 80, medium, Paint.Align.RIGHT)
                    if (monthly != null && !low && width - 8 - end >= 62) text(soft, left, width - 8, 64f, 9f, width - 14 - end, medium, Paint.Align.RIGHT)
                }
            }
            foot(part)
        }
        return Press((listOf("${goal.name}: ${share.full.first}%") + facts.map { "${it.first}: ${it.second}" }).joinToString(". "), WidgetAction.GOALS)
    }

    /** Several goals are a list, in which all are the same: a line for each with what it holds of its target. At a single cell there is only their sum. */
    private fun goals(name: String): Press {
        val all = data.savings
        fun part(goal: Saving) = SavingStatus(goal, data.today).progress
        fun share(goal: Saving) = "${(part(goal) * 100).toInt()}%"
        fun of(goal: Saving) = data.ofTarget(goal).brief
        fun line(x: Float, y: Float, w: Float, h: Float, goal: Saving) { rect(rail, x, y, w, h); rect(art, x, y, w * part(goal), h, YELLOW) }
        val count = s.pick("${all.size} khoản", "${all.size} goals")
        val total = data.savedInAll.takeIf { small || Part.TOTAL in setup }
        val says = setup.goal
        fun missing(goal: Saving) = data.money(SavingStatus(goal, data.today).left, goal.currency).brief
        val sum = all.sumOf(Saving::saved)
        val target = data.targetInAll?.takeUnless { data.hidden }?.let { "/ ${it.brief}" }
        name(name, if (small) left else 7f)
        if (tall) {
            // As many as fit. A few of them get taller lines, and what is still left goes to the sum.
            val room = width - 13
            val rows = ((height - 24) / 36).toInt().coerceIn(1, all.size)
            val h = ((height - 24) / rows).coerceIn(36f, 58f)
            val roomy = h >= 48 && !data.hidden && says != GoalValue.SHARE
            val shown = all.take(rows)
            // One short line has room for both amounts only while they are small; then all say it that way.
            val words = !data.hidden && says != GoalValue.SHARE && shown.all { wide(if (says == GoalValue.MISSING) missing(it) else of(it), LEAST_PRINT, bold) <= room }
            data.shown.addAll(shown.map(Saving::id))
            shown.forEachIndexed { at, goal ->
                val y = 24 + at * h
                text(ink, goal.name, left, y + 9, 10.5f, room, medium)
                if (roomy) {
                    text(ink, if (says == GoalValue.MISSING) missing(goal) else data.money(goal.saved, goal.currency).brief, left, y + 25, 15f, room, black)
                    text(soft, if (says == GoalValue.MISSING) s.pick("còn thiếu", "to go") else "/ ${data.money(goal.target, goal.currency).brief}", left, y + 37, 9.5f, room, medium)
                } else if (words) text(ink, if (says == GoalValue.MISSING) missing(goal) else of(goal), left, y + 22, 11f, room) else text(ink, share(goal), left, y + 23, 13.5f, room, black)
                line(left, y + if (roomy) 41 else 27, room, 4f, goal)
            }
            if (total != null && height - 24 - rows * h >= 54) {
                data.shown += Part.TOTAL
                text(soft, s.pick("Tất cả", "In all"), left, height - 46, 9f, room, medium)
                number(money(total.full, sum, all.first().currency), left, height - 42, 27f, width - 12)
                target?.let { text(soft, it, left, height - 8, 9.5f, room, medium) }
            }
        } else if (small) {
            data.shown += Part.TOTAL
            val (y, size) = if (low) 16f to 26f else 20f to 29f
            number(if (total == null) Money("${all.size}" to "") else money(total.full, sum, all.first().currency), left, y, size, width - 12)
            if (!low) {
                if (target == null) label(if (total == null) s.pick("KHOẢN", "GOALS") else count.uppercase(), left, 48f, width - 12)
                else { text(ink, target, left, 53f, 10f, width - 12); text(soft, count, left, 66f, 9f, width - 12, medium) }
            }
            if (total != null) foot((sum.toDouble() / all.sumOf(Saving::target)).coerceIn(0.0, 1.0).toFloat())
        } else {
            val top = if (low) 18f else 20f
            val h = (height - top - if (low) 6 else 7) / 2
            val shown = all.take(2)
            // Both amounts as long as each name keeps its first letters, else how far it is.
            fun value(goal: Saving) = if (says == GoalValue.MISSING) missing(goal) else of(goal)
            data.shown.addAll(shown.map(Saving::id))
            val words = !data.hidden && says != GoalValue.SHARE && shown.all { width - 34 - wide(value(it), 11.5f, bold) >= minOf(wide(it.name, LEAST_PRINT, medium), wide("Abcde…", LEAST_PRINT, medium)) }
            if (all.size > 2 || width >= 220) text(soft, count, width - 8, if (low) 12.5f else 15f, 9f, width - 80, medium, Paint.Align.RIGHT)
            shown.forEachIndexed { at, goal ->
                val y = top + at * (h + 3)
                rect(bar, 6f, y, width - 12, h)
                val base = y + (h - 4) / 2 + 4.3f
                val end = width - 13
                val used = if (width >= 220) {
                    text(ink, share(goal), end, base, 12.5f, 44f, align = Paint.Align.RIGHT)
                    42 + if (data.hidden || says == GoalValue.SHARE) 0f else text(soft, value(goal), end - 42, base, 10.5f, width - 130, medium, Paint.Align.RIGHT)
                } else text(ink, if (words) value(goal) else share(goal), end, base, if (words) 11.5f / grown(context) else 12.5f, width - 60, align = Paint.Align.RIGHT)
                text(ink, goal.name, 13f, base, 11.5f, end - 13 - 8 - used, medium)
                line(6f, y + h - 4, width - 12, 4f, goal)
            }
        }
        return Press(all.joinToString(". ") { "${it.name}: ${share(it)}" + if (data.hidden) "" else ", ${of(it)}" }, WidgetAction.GOALS)
    }

    /** Nothing to show yet, so the block is there to begin; or everything was left out, and there is something to choose. */
    private fun nothing(name: String, says: String, does: String, action: WidgetAction, leftOut: Boolean): Press {
        name(name)
        if (tall || small) {
            if (!low) text(ink, if (leftOut) s.pick("Chưa chọn", "None chosen") else s.pick("Chưa có", "None yet"), left, 33f, 12f, width - 12, medium)
            val h = if (tall) height / 2 else if (low) 32f else 38f
            val size = if (tall) 32f else 20f
            slab(field(0f, height - h + 9, width, height - h, width, height, 0f, height))
            sign(art, EfIcons.Plus, (width - size) / 2, height - h / 2 + 4 - size / 2, size)
        } else {
            text(ink, says, left, height / 2 + 8, 13f, width - 72, medium)
            slab(field(width - 33, 0f, width, 0f, width, height, width - 55, height))
            sign(art, EfIcons.Plus, width - 35, height / 2 - 12, 25f)
        }
        return Press("$says. $does", action)
    }

    // ——— Quick entry ———

    /** Nothing but commands, so two of them share the block: the first on the slab, the second on the rest. At one cell there is only the first. */
    fun quick(): Press {
        class Tile(val name: String, val icon: ImageVector, val action: WidgetAction, val category: String = "")
        val book = decodeCategories(data.prefs.firstOrNull { it.name == CATEGORY_PREF }?.value)
        val commands = (setup.buttons ?: COMMANDS).map { action -> commandOf(action, s).let { Tile(it.name, it.icon, action) } }
        val tiles = (commands + data.shortcuts.map { Tile(s.categoryLabel(it), efCategoryIcon(it, book), WidgetAction.ADD_EXPENSE, it) })
            .ifEmpty { listOf(commandOf(WidgetAction.ADD_EXPENSE, s).let { Tile(it.name, it.icon, it.action) }) }.take(if (small) 1 else 2)
        data.shown.addAll(tiles.map { it.category.ifEmpty { it.action } })
        val first = tiles.first()
        val second = tiles.getOrNull(1)
        val size = if (low) 26f else 34f
        val centre = Paint.Align.CENTER
        fun half(layer: Layer, tile: Tile, y: Float) { sign(layer, tile.icon, width / 2 - 17, y - 34, 34f); text(layer, tile.name, width / 2, y + 22, 12.5f, width - 10, align = centre) }
        if (tall) {
            val (upper, lower) = if (second == null) height to height else height * .485f to height * .57f
            slab(field(0f, 0f, width, 0f, width, upper, 0f, lower))
            half(art, first, height * if (second == null) .53f else .285f)
            second?.let { half(ink, it, height * .775f) }
        } else if (second == null) {
            slab(field(0f, 0f, width, 0f, width, height, 0f, height))
            sign(art, first.icon, width / 2 - size / 2, if (low) 6f else 13f, size)
            text(art, first.name, width / 2, height - if (low) 9 else 15, 12.5f, width - 10, align = centre)
        } else {
            slab(field(0f, 0f, width * .573f, 0f, width * .446f, height, 0f, height))
            val line = height - if (low) 9 else 13
            sign(art, first.icon, 9f, if (low) 5f else 11f, size)
            text(art, first.name, 12f, line, 13f, width * .47f - 18)
            sign(ink, second.icon, width - 10 - size, if (low) 5f else 11f, size)
            text(ink, second.name, width - 12, line, 13f, width * .53f - 20, align = Paint.Align.RIGHT)
        }
        return Press(first.name, first.action, second = second?.let { it.name to it.action }, category = first.category, secondCategory = second?.category.orEmpty())
    }
}
