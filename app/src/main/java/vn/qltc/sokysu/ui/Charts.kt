package vn.qltc.sokysu.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import vn.qltc.sokysu.data.CategoryTrend
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.PaymentSpending
import vn.qltc.sokysu.data.SpendingPoint
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.compactMoney
import vn.qltc.sokysu.data.niceStep

/** One hue from quiet to loud; the last two steps are light enough to need dark digits. */
private val heat = listOf(Color(0xFF23453E), Color(0xFF2F6B5D), Color(0xFF45947F), Jade)

@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, select: (T) -> Unit) {
    val shape = Cut(10f)
    Row(
        modifier.fillMaxWidth().selectableGroup().background(InkDeep.copy(alpha = 0.88f), shape)
            .border(1.dp, OutlineInk, shape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, (key, label) ->
            Pill(label, key == selected, Modifier.weight(1f), shape = SegmentShape(index == 0, index == options.lastIndex)) { select(key) }
        }
    }
}

@Composable
fun Pill(
    label: String, selected: Boolean, modifier: Modifier = Modifier, outlined: Boolean = false, shape: Shape = Cut(7f), select: () -> Unit,
) {
    val edge = when { selected -> AntiqueBright.copy(alpha = 0.78f); outlined -> OutlineInk; else -> Color.Transparent }
    Box(
        modifier.heightIn(min = 44.dp).clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(Carmine.copy(alpha = 0.88f), CarmineDeep))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .border(0.95.dp, edge, shape)
            .selectable(selected, role = Role.Tab, onClick = select)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Large text in a narrow pill shrinks before it loses a word.
        var size by remember(label, LocalDensity.current.fontScale) { mutableFloatStateOf(13.5f) }
        Text(label, color = if (selected) Paper else Muted, fontSize = size.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false,
            onTextLayout = { if (it.hasVisualOverflow && size > 8f) size -= 1f })
    }
}

/** Seven days or twelve months. Every column is a full-height tap target; the caller shows the picked value. */
@Composable
fun SpendingBars(
    points: List<SpendingPoint>, selected: SpendingPoint, currency: String, label: (SpendingPoint) -> String, pick: (SpendingPoint) -> Unit,
) {
    val gain = points.maxOf { it.amount }.coerceAtLeast(0)
    val loss = -points.minOf { it.amount }.coerceAtMost(0)
    val scale = (gain.toDouble() + loss).coerceAtLeast(1.0)
    val money = moneyFormat()
    Row(Modifier.fillMaxWidth().selectableGroup()) {
        points.forEach { point ->
            val active = point == selected
            val fraction by animateFloatAsState((point.amount / scale).toFloat(), tween(320), label = "SpendingBar")
            Column(
                Modifier.weight(1f).clip(Cut(6f))
                    .background(if (active) Jade.copy(alpha = .12f) else Color.Transparent)
                    .semantics { contentDescription = "${label(point)}: ${money(point.amount, currency)}" }
                    .selectable(active, role = Role.Tab) { pick(point) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.fillMaxWidth().height(124.dp)) {
                    val top = 8.dp.toPx()
                    val usable = size.height - top
                    val zero = top + usable * (gain / scale).toFloat().let { if (gain + loss == 0L) 1f else it }
                    drawLine(OutlineInk, Offset(0f, zero), Offset(size.width, zero), 1.dp.toPx())
                    val width = (size.width * .56f).coerceAtMost(24.dp.toPx())
                    val length = usable * abs(fraction)
                    if (length > .5f) {
                        val color = if (point.amount < 0) Antique else Jade
                        val left = (size.width - width) / 2
                        val up = point.amount >= 0
                        val round = CornerRadius(4.dp.toPx())
                        val rect = if (up) Rect(left, zero - length, left + width, zero) else Rect(left, zero, left + width, zero + length)
                        drawPath(Path().apply {
                            addRoundRect(if (up) RoundRect(rect, topLeft = round, topRight = round)
                            else RoundRect(rect, bottomLeft = round, bottomRight = round))
                        }, if (active) color else color.copy(alpha = .55f))
                    }
                }
                Text(label(point), Modifier.padding(vertical = 6.dp), color = if (active) AntiqueBright else Muted,
                    fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/** Running total of this month against the whole month before; drag to read any day. */
@Composable
fun PaceChart(
    now: List<Long>, before: List<Long>, limit: Long?, days: Int, picked: Int, currency: String, pick: (Int) -> Unit,
) {
    val s = LocalStrings.current
    val measurer = rememberTextMeasurer()
    val small = TextStyle(color = Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    val peak = listOfNotNull(now.maxOrNull(), before.maxOrNull(), limit).max().coerceAtLeast(1)
    val step = niceStep(peak, currency)
    val top = ceil(peak.toDouble() / step).toLong() * step
    val span = maxOf(days, before.size)
    val summary = amountText(now.getOrElse(picked - 1) { now.lastOrNull() ?: 0 }, currency)
        .let { s.pick("Tổng dồn theo ngày. Ngày $picked: $it", "Running total by day. Day $picked: $it") }
    Canvas(
        Modifier.fillMaxWidth().height(190.dp).semantics { contentDescription = summary }
            .pointerInput(now.size, span) {
                val gutter = 46.dp.toPx()
                fun dayAt(x: Float) = (((x - gutter) / (size.width - gutter)) * (span - 1)).roundToInt() + 1
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pick(dayAt(down.position.x).coerceIn(1, now.size))
                    horizontalDrag(down.id) { change ->
                        pick(dayAt(change.position.x).coerceIn(1, now.size))
                        change.consume()
                    }
                }
            },
    ) {
        val gutter = 46.dp.toPx()
        val floor = size.height - 22.dp.toPx()
        val head = 10.dp.toPx()
        fun x(day: Int) = gutter + (size.width - gutter - 5.dp.toPx()) * (day - 1) / (span - 1)
        fun y(amount: Long) = floor - (floor - head) * (amount.toDouble() / top).toFloat().coerceAtLeast(0f)
        generateSequence(0L) { it + step }.takeWhile { it <= top }.forEach { tick ->
            drawLine(OutlineInk.copy(alpha = .6f), Offset(gutter, y(tick)), Offset(size.width, y(tick)), 1.dp.toPx())
            val text = measurer.measure(compactMoney(tick, currency), small)
            drawText(text, topLeft = Offset(gutter - 7.dp.toPx() - text.size.width, y(tick) - text.size.height / 2f))
        }
        listOf(1, 8, 15, 22, 29).filter { it <= span }.forEach { day ->
            val text = measurer.measure("$day", small)
            drawText(text, topLeft = Offset((x(day) - text.size.width / 2f).coerceAtMost(size.width - text.size.width), floor + 5.dp.toPx()))
        }
        if (limit != null) {
            drawLine(Paper.copy(alpha = .75f), Offset(gutter, y(limit)), Offset(size.width, y(limit)), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
            val text = measurer.measure(s.pick("Hạn mức", "Limit") + " " + compactMoney(limit, currency), small.copy(color = Paper))
            drawText(text, topLeft = Offset(gutter + 4.dp.toPx(), y(limit) + 3.dp.toPx()))
        }
        fun line(values: List<Long>, color: Color) {
            if (values.isEmpty()) return
            val path = Path().apply {
                values.forEachIndexed { i, value -> if (i == 0) moveTo(x(1), y(value)) else lineTo(x(i + 1), y(value)) }
            }
            drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        line(before, Muted.copy(alpha = .6f))
        line(now, Jade)
        if (now.isNotEmpty()) {
            val point = Offset(x(picked), y(now[picked - 1]))
            drawLine(Paper.copy(alpha = .35f), Offset(point.x, head), Offset(point.x, floor), 1.dp.toPx())
            drawCircle(Panel, 7.dp.toPx(), point)
            drawCircle(Jade, 5.dp.toPx(), point)
        }
    }
}

@Composable
fun LineKey(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Spacer(Modifier.size(16.dp, 3.dp).background(color))
        Text(text, color = Paper.copy(alpha = .9f), fontSize = 12.5.sp)
    }
}

/** Shades are quartiles of the days with spending, so one rent payment does not wash out the month. */
@Composable
fun SpendingCalendar(points: List<SpendingPoint>, today: LocalDate, picked: LocalDate?, currency: String, pick: (LocalDate) -> Unit) {
    val s = LocalStrings.current
    val money = moneyFormat()
    val sorted = points.map { it.amount }.filter { it > 0 }.sorted()
    fun level(amount: Long) = if (sorted.size < 4) heat.lastIndex else (1..3).count { amount > sorted[(sorted.size * it / 4).coerceAtMost(sorted.lastIndex)] }
    val lead = points.first().period.start.dayOfWeek.ordinal
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(s.shortWeekday(it), color = Muted, fontSize = 12.sp) }
            }
        }
        (List<SpendingPoint?>(lead) { null } + points).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(7) { index ->
                    val point = week.getOrNull(index)
                    if (point == null) Spacer(Modifier.weight(1f)) else {
                        val day = point.period.start
                        val shade = if (point.amount > 0) level(point.amount) else -1
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(Cut(5f))
                                .background(if (shade >= 0) heat[shade] else InkDeep.copy(alpha = if (day > today) .2f else .6f))
                                .border(if (day == picked) 2.dp else .7.dp,
                                    if (day == picked) Paper else if (day == today) Antique else Color.Transparent, Cut(5f))
                                .semantics { contentDescription = s.pick("Ngày", "Day") + " ${day.dayOfMonth}: ${money(point.amount, currency)}" }
                                .selectable(day == picked, enabled = day <= today, role = Role.Button) { pick(day) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${day.dayOfMonth}", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                color = when { shade >= 2 -> InkDeep; shade >= 0 -> Paper; day > today -> OutlineInk; else -> Muted })
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(s.pick("Không chi", "None"), color = Muted, fontSize = 12.sp)
            Spacer(Modifier.size(15.dp).background(InkDeep, Cut(3f)))
            Spacer(Modifier.size(6.dp))
            Text(s.pick("Ít", "Low"), color = Muted, fontSize = 12.sp)
            heat.forEach { Spacer(Modifier.size(15.dp).background(it, Cut(3f))) }
            Text(s.pick("Nhiều", "High"), color = Muted, fontSize = 12.sp)
        }
    }
}

/** Length carries the amount and the icon carries the name, so one hue is enough for any number of categories. */
@Composable
fun CategoryBar(row: CategoryTrend, largest: Long, total: Long, currency: String, open: () -> Unit) {
    val s = LocalStrings.current
    val color = if (row.label == OTHER) Muted else Jade
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).tactileClickable(role = Role.Button, pressedScale = .98f, onClick = open),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Sigil(categoryIcon(row.label), Antique, Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row {
                Text(s.categoryLabel(row.label), Modifier.weight(1f), color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                Text(amountText(row.amount, currency), color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            }
            Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                val width = (size.width * (row.amount.toDouble() / largest).toFloat()).coerceAtLeast(3.dp.toPx())
                val round = CornerRadius(4.dp.toPx())
                drawPath(Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, width, size.height), topRight = round, bottomRight = round)) }, color)
            }
            Row {
                Text(shareText(row.amount, total, s), Modifier.weight(1f), color = Muted, fontSize = 12.5.sp)
                row.previous?.let { before ->
                    val change = row.amount - before
                    Text(when {
                        before == 0L -> s.pick("Mới so với kỳ trước", "New this period")
                        change == 0L -> s.pick("Bằng kỳ trước", "Same as before")
                        else -> "${if (change > 0) "▲" else "▼"} ${amountText(abs(change), currency)}"
                    }, color = Muted, fontSize = 12.5.sp)
                }
            }
        }
    }
}

fun shareText(amount: Long, total: Long, s: AppStrings): String =
    (amount.toDouble() / total * 100).let { if (it < 1) s.pick("dưới 1%", "under 1%") else "${it.roundToInt()}%" }

@Composable
fun PaymentCard(payments: List<PaymentSpending>, total: Long, currency: String, openCard: (String) -> Unit) {
    val s = LocalStrings.current
    var showAll by rememberSaveable { mutableStateOf(false) }
    LedgerPanel(accent = Antique) {
        Headline(s.pick("Trả bằng gì?", "Paid with what?"), size = 22)
        SegmentedShareBar(shares = payments.map { (it.amount.toDouble() / total).toFloat() to paymentColor(it) })
        (if (showAll) payments else payments.take(4)).forEach { payment ->
            val color = paymentColor(payment)
            val card = payment.card
            Row(
                Modifier.fillMaxWidth()
                    .then(if (card == null) Modifier else Modifier.tactileClickable(role = Role.Button, pressedScale = 0.975f) { openCard(card.id) })
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DiamondIconCrest(PayMethod.of(payment.key)?.let(::methodIcon) ?: "cards", color, Modifier.size(34.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.paymentLabel(payment.key, payment.label), color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(shareText(payment.amount, total, s), color = Muted, fontSize = 12.5.sp)
                }
                Text(amountText(payment.amount, currency), color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (card != null) Sigil("arrow", Muted, Modifier.size(14.dp))
            }
        }
        if (payments.size > 4) Link(if (showAll) s.showLess else s.showMoreMethods(payments.size - 4), { showAll = !showAll }, color = AntiqueBright)
    }
}

private fun paymentColor(payment: PaymentSpending): Color =
    payment.card?.let(::cardColor) ?: PayMethod.of(payment.key)?.let(::methodColor) ?: Muted
