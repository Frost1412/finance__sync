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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val chartPalette = listOf(Jade, Rose, Antique, Color(0xFFB3AEEA), Color(0xFF96BCD7), Color(0xFFE0A6BE), Muted)
private val chartDate = DateTimeFormatter.ofPattern("dd/MM")
private val ChartLight = Color(0xFF233837)
private val ChartInk = Color(0xFF142123)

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

    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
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
    val shape = Cut(10f)
    Row(
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .background(InkDeep.copy(alpha = 0.88f), shape)
            .border(1.dp, OutlineInk, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(false to "Tổng hóa đơn", true to "Phần mình chi").forEach { (key, caption) ->
            ChartChoice(caption, key == own, Modifier.weight(1f)) { setOwn(key) }
        }
    }
}

@Composable
private fun ChartChoice(label: String, selected: Boolean, modifier: Modifier = Modifier, select: () -> Unit) {
    val shape = Cut(7f)
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(Jade.copy(alpha = 0.24f), PanelRaised))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .then(if (selected) Modifier.border(0.9.dp, Jade.copy(alpha = 0.65f), shape) else Modifier)
            .selectable(selected, role = Role.Tab, onClick = select)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Canvas(Modifier.size(7.dp)) {
                drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright)
            }
        }
        Text(
            label,
            color = if (selected) Paper else Muted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
private fun Timeline(
    points: List<SpendingPoint>, total: Long, currency: String, range: DashboardRange,
    selectRange: (DashboardRange) -> Unit, openDay: (String) -> Unit, openMonth: () -> Unit,
    currencyPicker: @Composable () -> Unit,
) {
    var picked by rememberSaveable(range) { mutableStateOf<String?>(null) }
    val point = points.firstOrNull { it.period.start.toString() == picked }
        ?: points.lastOrNull { it.count > 0 } ?: points.last()
    val shape = Cut(17f)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(ChartLight, ChartInk, InkDeep)), shape)
            .border(1.1.dp, Jade.copy(alpha = 0.56f), shape)
            .hudFiligree(accent = Antique, bracketLength = 13.dp, inset = 5.dp, cornerCut = 17.dp)
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Canvas(Modifier.size(11.dp)) {
                drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, JadeBright)
            }
            Headline("Nhịp chi tiêu", Modifier.weight(1f), size = 22)
            PeriodMenu(range, selectRange)
        }
        currencyPicker()
        Row(
            Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Sigil("trend", JadeBright, Modifier.size(17.dp))
            Caption("CHI RÒNG", Jade, Modifier.weight(1f))
            Headline(moneyText(total, currency), size = 26)
        }
        if (points.any { it.count > 0 }) {
            TimelineBars(points, point, currency) { picked = it.period.start.toString() }
            val stripShape = Cut(9f)
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(InkDeep.copy(alpha = 0.78f), stripShape)
                    .border(0.9.dp, Jade.copy(alpha = 0.35f), stripShape)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Caption(periodLabel(point.period) + " · ${point.count} giao dịch", Muted)
                    Text(moneyText(point.amount, currency), color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (point.period.start == point.period.end) {
                    Link("Mở ngày ›", { openDay(point.period.start.toString()) }, color = JadeBright)
                } else {
                    Link("Xem tháng ›", openMonth, color = JadeBright)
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
    val shape = Cut(8f)
    Box {
        Row(
            Modifier
                .heightIn(min = 44.dp)
                .clip(shape)
                .background(InkDeep.copy(alpha = 0.75f))
                .border(1.dp, Antique.copy(alpha = 0.48f), shape)
                .clickable(role = Role.Button) { expanded = true }
                .padding(horizontal = 11.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(range.label, color = AntiqueBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Sigil("chevron", Antique, Modifier.size(11.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.background(PanelRaised)) {
            DashboardRange.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label, color = if (option == range) JadeBright else Paper) },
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
        Canvas(Modifier.fillMaxWidth().height(108.dp)) {
            val topPad = 10.dp.toPx()
            val usable = size.height - 16.dp.toPx()
            val baseline = topPad + usable * zero
            listOf(0.24f, 0.50f, 0.76f).forEach {
                val y = size.height * it
                drawLine(
                    OutlineInk.copy(alpha = 0.85f), Offset(0f, y), Offset(size.width, y),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())),
                )
            }
            drawLine(Jade.copy(alpha = 0.55f), Offset(0f, baseline), Offset(size.width, baseline), 1.2.dp.toPx())
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            points.forEach { point ->
                val active = point == selected
                val fraction by animateFloatAsState((point.amount / scale).toFloat(), tween(360), label = "Chi ròng")
                val color = if (point.amount < 0) Rose else Jade
                val colShape = Cut(7f)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(colShape)
                        .background(
                            if (active) Brush.verticalGradient(listOf(color.copy(alpha = 0.16f), color.copy(alpha = 0.05f)))
                            else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                        .then(if (active) Modifier.border(0.8.dp, color.copy(alpha = 0.45f), colShape) else Modifier)
                        .semantics { contentDescription = periodLabel(point.period) + ", " + moneyText(point.amount, currency) }
                        .selectable(active, role = Role.Tab) { onPick(point) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(108.dp)) {
                        val topPad = 10.dp.toPx()
                        val usable = size.height - 16.dp.toPx()
                        val y = topPad + usable * zero
                        val tip = (y - usable * fraction).coerceIn(topPad, size.height - 6.dp.toPx())
                        val width = (size.width * 0.50f).coerceAtMost(24.dp.toPx())
                        val left = (size.width - width) / 2
                        val alpha = if (active) 1f else 0.58f
                        if (tip != y) {
                            val topY = minOf(y, tip)
                            val botY = maxOf(y, tip)
                            val barH = abs(y - tip)
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(
                                        if (active) AntiqueBright else color.copy(alpha = alpha),
                                        color.copy(alpha = alpha * 0.9f),
                                        color.copy(alpha = alpha * 0.28f),
                                    ),
                                    startY = topY, endY = botY,
                                ),
                                topLeft = Offset(left, topY), size = Size(width, barH),
                                cornerRadius = CornerRadius(2.5.dp.toPx()),
                            )
                            // Energy bar crisp glowing top edge
                            drawLine(
                                if (active) AntiqueBright else color.copy(alpha = 0.85f),
                                Offset(left, tip), Offset(left + width, tip),
                                strokeWidth = if (active) 2.dp.toPx() else 1.2.dp.toPx(),
                            )
                        } else {
                            drawDiamond(Offset(size.width / 2, y), 2.dp.toPx(), color.copy(alpha = alpha))
                        }
                        if (active) {
                            // Floating diamond peak crest
                            drawDiamond(Offset(size.width / 2, (tip - 5.dp.toPx()).coerceAtLeast(4.dp.toPx())), 3.6.dp.toPx(), AntiqueBright)
                        }
                    }
                    Text(
                        if (point.period.start == point.period.end) point.period.start.dayOfMonth.toString()
                        else "${point.period.start.dayOfMonth}–${point.period.end.dayOfMonth}",
                        Modifier.padding(vertical = 4.dp),
                        color = if (active) AntiqueBright else Muted,
                        fontSize = 11.sp,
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
    LedgerPanel(accent = chartPalette[highlighted % chartPalette.size]) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Canvas(Modifier.size(10.dp)) {
                drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright)
            }
            Headline("Chi theo danh mục", size = 22)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
                BrassCompassTicks(Antique, radiusFactor = 0.49f, tickCount = 24, modifier = Modifier.fillMaxSize())
                val emphasis = slices.mapIndexed { index, _ ->
                    animateFloatAsState(if (index == highlighted) 1f else 0f, tween(250), label = "Danh mục được chọn").value
                }
                Canvas(Modifier.fillMaxSize().padding(11.dp)) {
                    val strokeWidth = 9.5.dp.toPx()
                    val bounds = Offset(strokeWidth, strokeWidth)
                    val arcSize = Size(size.width - 2 * strokeWidth, size.height - 2 * strokeWidth)
                    // Recessed track ring
                    drawArc(InkDeep, 0f, 360f, false, bounds, arcSize, style = Stroke(strokeWidth + 2.dp.toPx()))
                    var start = -90f
                    slices.forEachIndexed { index, group ->
                        val sweep = (group.amount.toDouble() * 360 / total).toFloat()
                        val gap = if (slices.size == 1) 0f else minOf(4f, sweep / 3)
                        val color = chartPalette[index % chartPalette.size]
                        val act = emphasis[index]
                        drawArc(
                            color.copy(alpha = 0.56f + 0.44f * act),
                            start, sweep - gap, false, bounds, arcSize,
                            style = Stroke(strokeWidth * (1f + 0.34f * act), cap = StrokeCap.Butt),
                        )
                        if (index == highlighted && sweep > 4f) {
                            val midRad = Math.toRadians((start + (sweep - gap) / 2f).toDouble())
                            val r = arcSize.width / 2f
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            drawDiamond(
                                Offset(cx + cos(midRad).toFloat() * r, cy + sin(midRad).toFloat() * r),
                                3.dp.toPx(), Paper,
                            )
                        }
                        start += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Headline(percentage(slice.amount, total), size = 21, color = chartPalette[highlighted % chartPalette.size])
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Caption(slice.label, chartPalette[highlighted % chartPalette.size])
                Headline(moneyText(slice.amount, currency), size = 23)
                Quiet("Trong ${moneyText(total, currency)} trước hoàn tiền")
            }
        }
        FlowRow(
            Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            slices.forEachIndexed { index, group ->
                val color = chartPalette[index % chartPalette.size]
                val active = index == highlighted
                val chipShape = Cut(7f)
                Row(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clip(chipShape)
                        .background(color.copy(alpha = if (active) 0.22f else 0.08f))
                        .border(0.9.dp, color.copy(alpha = if (active) 0.72f else 0.26f), chipShape)
                        .selectable(active, role = Role.Tab) { picked = group.label }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(Modifier.size(7.dp)) {
                        drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.48f, if (active) AntiqueBright else color)
                    }
                    Text(group.label, color = if (active) Paper else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PaymentCard(payments: List<PaymentSpending>, total: Long, currency: String, openCard: (String) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    LedgerPanel(accent = Antique) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Canvas(Modifier.size(10.dp)) {
                drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright)
            }
            Headline("Chi qua thẻ & tiền mặt", size = 22)
        }
        Quiet("Các khoản chi trước hoàn tiền")
        SegmentedShareBar(
            shares = payments.map { (it.amount.toDouble() / total).toFloat() to paymentColor(it) },
        )
        val visible = if (showAll) payments else payments.take(4)
        visible.forEach { payment ->
            val color = paymentColor(payment)
            val card = payment.card
            val rowShape = Cut(8f)
            val click = if (card == null) Modifier else Modifier.tactileClickable(role = Role.Button, pressedScale = 0.975f) { openCard(card.id) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(click)
                    .clip(rowShape)
                    .background(InkDeep.copy(alpha = 0.45f))
                    .border(0.7.dp, OutlineInk.copy(alpha = 0.7f), rowShape)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                DiamondIconCrest(if (payment.key == "cash") "diamond" else "cards", color, Modifier.size(34.dp))
                Column(Modifier.weight(1f)) {
                    Text(payment.label, color = Paper, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(percentage(payment.amount, total), color = color, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Text(moneyText(payment.amount, currency), color = Paper, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                if (card != null) Sigil("arrow", color, Modifier.size(14.dp))
            }
        }
        if (payments.size > 4) {
            Link(if (showAll) "Thu gọn" else "Xem thêm ${payments.size - 4} phương thức", { showAll = !showAll }, color = AntiqueBright)
        }
    }
}

private fun paymentColor(payment: PaymentSpending): Color =
    payment.card?.let(::cardColor) ?: if (payment.key == "cash") Antique else Muted

private fun percentage(amount: Long, total: Long): String = "${(amount.toDouble() / total * 100).roundToInt()}%"
