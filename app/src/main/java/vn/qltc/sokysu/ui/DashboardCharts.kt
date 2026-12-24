package vn.qltc.sokysu.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.qltc.sokysu.data.CategorySpending
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.PaymentSpending
import vn.qltc.sokysu.data.SpendingPeriod
import vn.qltc.sokysu.data.SpendingPoint
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.dashboardCharts
import vn.qltc.sokysu.data.dashboardPeriods
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.spendingValues
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val chartPalette = listOf(Jade, Rose, Antique, Color(0xFFB3AEEA), Color(0xFF96BCD7), Color(0xFFE0A6BE), Muted)
private val chartDate = DateTimeFormatter.ofPattern("dd/MM")
private val ChartInk = Color(0xFF192628)
private val ChartLight = Color(0xFF273C3B)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DashboardAnalytics(
    entries: List<Entry>, cards: List<WalletCard>, today: LocalDate, own: Boolean,
    openDay: (String) -> Unit, openMonth: () -> Unit, openCard: (String) -> Unit,
) {
    val values = remember(entries, own) { spendingValues(entries, own) }
    if (values.isEmpty()) return

    var range by rememberSaveable { mutableStateOf(DashboardRange.WEEK) }
    val periods = remember(today, range) { dashboardPeriods(today, range) }
    val activeCurrencies = remember(values, periods) {
        values.filter { value -> periods.any { value.entry.date in it } }.map { it.entry.currency }.distinct().sorted()
    }
    val currencies = activeCurrencies.ifEmpty { values.map { it.entry.currency }.distinct().sorted() }
    var selectedCurrency by rememberSaveable { mutableStateOf(currencies.first()) }
    val currency = selectedCurrency.takeIf { it in currencies } ?: currencies.first()
    val data = remember(values, cards, periods, currency) { dashboardCharts(values, cards, periods, currency) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Timeline(data.timeline, data.net, currency, range, { range = it }, openDay, openMonth) {
            if (currencies.size > 1) {
                FlowRow(
                    Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    currencies.forEach { option ->
                        ChartChoice(option, option == currency) { selectedCurrency = option }
                    }
                }
            }
        }
        if (data.categories.isNotEmpty()) {
            CategoryCard(data.categories, data.expenses, currency)
            PaymentCard(data.payments, data.expenses, currency, openCard)
        }
    }
}

@Composable
internal fun DashboardMetricSwitch(own: Boolean, setOwn: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectableGroup().background(Ink.copy(alpha = .7f), Cut(8f))
            .border(1.dp, OutlineInk, Cut(8f)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        listOf(false to "Tổng hóa đơn", true to "Phần mình chi").forEach { (key, caption) ->
            ChartChoice(caption, key == own, Modifier.weight(1f)) { setOwn(key) }
        }
    }
}

@Composable
private fun ChartChoice(label: String, selected: Boolean, modifier: Modifier = Modifier, select: () -> Unit) {
    Box(
        modifier.heightIn(min = 45.dp).clip(Cut(6f)).background(if (selected) Jade.copy(alpha = .16f) else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = select).padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) Jade else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Timeline(
    points: List<SpendingPoint>, total: Long, currency: String, range: DashboardRange,
    selectRange: (DashboardRange) -> Unit, openDay: (String) -> Unit, openMonth: () -> Unit,
    currencyPicker: @Composable () -> Unit,
) {
    var picked by rememberSaveable(range) { mutableStateOf<String?>(null) }
    val point = points.firstOrNull { it.period.start.toString() == picked } ?:
        points.lastOrNull { it.count > 0 } ?: points.last()
    val shape = Cut(16f)
    Column(
        Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(ChartLight, ChartInk, Ink)), shape)
            .border(1.dp, Jade.copy(alpha = .44f), shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Headline("Nhịp chi tiêu", Modifier.weight(1f), size = 21)
            PeriodMenu(range, selectRange)
        }
        currencyPicker()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Sigil("trend", Jade, Modifier.size(17.dp))
            Caption("CHI RÒNG", Jade, Modifier.weight(1f))
            Headline(moneyText(total, currency), size = 26)
        }
        if (points.any { it.count > 0 }) {
            TimelineBars(points, point, currency) { picked = it.period.start.toString() }
            Row(
                Modifier.fillMaxWidth().background(Ink.copy(alpha = .6f), Cut(9f))
                    .padding(start = 11.dp, end = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(vertical = 7.dp)) {
                    Caption(periodLabel(point.period) + " · ${point.count} giao dịch", Muted)
                    Text(moneyText(point.amount, currency), color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (point.period.start == point.period.end) {
                    Link("Mở ngày ›", { openDay(point.period.start.toString()) })
                } else {
                    Link("Xem tháng ›", openMonth)
                }
            }
        } else {
            Quiet("Chưa có giao dịch bằng $currency trong kỳ này.")
        }
    }
}

@Composable
private fun PeriodMenu(range: DashboardRange, select: (DashboardRange) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.heightIn(min = 45.dp).clip(Cut(7f)).background(Ink.copy(alpha = .7f))
                .border(1.dp, Jade.copy(alpha = .36f), Cut(7f))
                .clickable(role = Role.Button) { expanded = true }.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(range.label, color = Jade, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Sigil("chevron", Jade, Modifier.size(11.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DashboardRange.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, color = if (option == range) Jade else Paper) },
                    onClick = { select(option); expanded = false },
                )
            }
        }
    }
}

@Composable
private fun TimelineBars(
    points: List<SpendingPoint>, selected: SpendingPoint, currency: String, onPick: (SpendingPoint) -> Unit,
) {
    val gain = points.maxOf { it.amount }.coerceAtLeast(0)
    val loss = -points.minOf { it.amount }.coerceAtMost(0)
    val scale = (gain.toDouble() + loss).coerceAtLeast(1.0)
    val zero by animateFloatAsState(
        if (gain == 0L && loss == 0L) 1f else (gain / scale).toFloat(),
        tween(320), label = "Mốc 0",
    )
    Box {
        Canvas(Modifier.fillMaxWidth().height(98.dp)) {
            val baseline = 6.dp.toPx() + (size.height - 12.dp.toPx()) * zero
            listOf(.28f, .52f, .76f).forEach {
                val y = size.height * it
                drawLine(OutlineInk, Offset(0f, y), Offset(size.width, y),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
            }
            drawLine(Jade.copy(alpha = .42f), Offset(0f, baseline), Offset(size.width, baseline))
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            points.forEach { point ->
                val active = point == selected
                val fraction by animateFloatAsState((point.amount / scale).toFloat(), tween(340), label = "Chi ròng")
                val color = if (point.amount < 0) Rose else Jade
                Column(
                    Modifier.weight(1f).clip(Cut(7f)).background(if (active) color.copy(alpha = .12f) else Color.Transparent)
                        .semantics { contentDescription = periodLabel(point.period) + ", " + moneyText(point.amount, currency) }
                        .selectable(active, role = Role.Tab) { onPick(point) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(98.dp)) {
                        val height = size.height - 12.dp.toPx()
                        val y = 6.dp.toPx() + height * zero
                        val tip = (y - height * fraction).coerceIn(6.dp.toPx(), size.height - 6.dp.toPx())
                        val width = (size.width * .48f).coerceAtMost(24.dp.toPx())
                        val left = (size.width - width) / 2
                        val alpha = if (active) 1f else .62f
                        if (tip != y) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * .38f)),
                                    startY = minOf(y, tip), endY = maxOf(y, tip),
                                ),
                                topLeft = Offset(left, minOf(y, tip)), size = Size(width, kotlin.math.abs(y - tip)),
                                cornerRadius = CornerRadius(3.dp.toPx()),
                            )
                        } else {
                            drawCircle(color.copy(alpha = alpha), 1.6.dp.toPx(), Offset(size.width / 2, y))
                        }
                        if (active) drawCircle(Paper, 2.4.dp.toPx(), Offset(size.width / 2, tip))
                    }
                    Text(
                        if (point.period.start == point.period.end) point.period.start.dayOfMonth.toString()
                        else "${point.period.start.dayOfMonth}–${point.period.end.dayOfMonth}",
                        Modifier.padding(vertical = 4.dp),
                        color = if (active) Paper else Muted, fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private fun periodLabel(period: SpendingPeriod): String {
    val first = period.start.format(chartDate)
    return if (period.start == period.end) first else "$first – ${period.end.format(chartDate)}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryCard(slices: List<CategorySpending>, total: Long, currency: String) {
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val slice = slices.firstOrNull { it.label == picked } ?: slices.first()
    val highlighted = slices.indexOf(slice)
    LedgerPanel {
        Headline("Chi theo danh mục", size = 22)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                val emphasis = slices.mapIndexed { index, _ ->
                    animateFloatAsState(if (index == highlighted) 1f else 0f, tween(250), label = "Danh mục được chọn").value
                }
                Canvas(Modifier.fillMaxSize().padding(4.dp)) {
                    val strokeWidth = 9.dp.toPx()
                    val bounds = Offset(strokeWidth, strokeWidth)
                    val arcSize = Size(size.width - 2 * strokeWidth, size.height - 2 * strokeWidth)
                    var start = -90f
                    slices.forEachIndexed { index, group ->
                        val sweep = (group.amount.toDouble() * 360 / total).toFloat()
                        val gap = if (slices.size == 1) 0f else minOf(3.5f, sweep / 3)
                        val color = chartPalette[index % chartPalette.size]
                        drawArc(
                            color.copy(alpha = .62f + .38f * emphasis[index]),
                            start, sweep - gap, false, bounds, arcSize,
                            style = Stroke(strokeWidth * (1f + .35f * emphasis[index]), cap = StrokeCap.Butt),
                        )
                        start += sweep
                    }
                }
                Headline(percentage(slice.amount, total), size = 22, color = chartPalette[highlighted % chartPalette.size])
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Caption(slice.label, chartPalette[highlighted % chartPalette.size])
                Headline(moneyText(slice.amount, currency), size = 23)
                Quiet("Trong ${moneyText(total, currency)} trước hoàn tiền")
            }
        }
        FlowRow(
            Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            slices.forEachIndexed { index, group ->
                val color = chartPalette[index % chartPalette.size]
                val active = index == highlighted
                Row(
                    Modifier.heightIn(min = 44.dp).clip(Cut(6f))
                        .background(color.copy(alpha = if (active) .18f else .07f))
                        .selectable(active, role = Role.Tab) { picked = group.label }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(7.dp).background(color, CircleShape))
                    Text(group.label, color = if (active) Paper else Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun PaymentCard(payments: List<PaymentSpending>, total: Long, currency: String, openCard: (String) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    LedgerPanel {
        Headline("Chi qua thẻ & tiền mặt", size = 22)
        Quiet("Các khoản chi trước hoàn tiền")
        Canvas(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)) {
            var x = 0f
            payments.forEach { payment ->
                val width = size.width * (payment.amount.toDouble() / total).toFloat()
                drawRect(paymentColor(payment), Offset(x, 0f), Size(width, size.height))
                x += width
            }
        }
        val visible = if (showAll) payments else payments.take(4)
        visible.forEach { payment ->
            val color = paymentColor(payment)
            val card = payment.card
            val click = if (card == null) Modifier else Modifier.clickable(role = Role.Button) { openCard(card.id) }
            Row(
                Modifier.fillMaxWidth().then(click).heightIn(min = 46.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(31.dp).background(color.copy(alpha = .12f), Cut(6f)), contentAlignment = Alignment.Center) {
                    Sigil(if (payment.key == "cash") "diamond" else "cards", color, Modifier.size(16.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(payment.label, color = Paper, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(percentage(payment.amount, total), color = color, fontSize = 12.sp)
                }
                Text(moneyText(payment.amount, currency), color = Paper, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (card != null) Sigil("arrow", color, Modifier.size(14.dp))
            }
        }
        if (payments.size > 4) {
            Link(if (showAll) "Thu gọn" else "Xem thêm ${payments.size - 4} phương thức", { showAll = !showAll })
        }
    }
}

private fun paymentColor(payment: PaymentSpending): Color =
    payment.card?.let(::cardColor) ?: if (payment.key == "cash") Antique else Muted

private fun percentage(amount: Long, total: Long): String = "${(amount.toDouble() / total * 100).roundToInt()}%"
