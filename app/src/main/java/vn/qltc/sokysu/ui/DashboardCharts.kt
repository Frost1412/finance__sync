package vn.qltc.sokysu.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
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
private val ChartLight = Color(0xFF212E31)
private val ChartInk = Color(0xFF121B1D)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DashboardAnalytics(
    entries: List<Entry>, cards: List<WalletCard>, today: LocalDate, own: Boolean, s: AppStrings,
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
        Timeline(data.timeline, data.net, currency, range, s, { range = it }, openDay, openMonth) {
            if (currencies.size > 1) {
                FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    currencies.forEach { option ->
                        ChartChoice(option, option == currency) { selectedCurrency = option }
                    }
                }
            }
        }
        if (data.categories.isNotEmpty()) {
            CategoryCard(data.categories, data.expenses, currency, s)
            PaymentCard(data.payments, data.expenses, currency, s, openCard)
        }
    }
}

@Composable
internal fun DashboardMetricSwitch(own: Boolean, s: AppStrings, setOwn: (Boolean) -> Unit) {
    val shape = Cut(10f)
    Row(
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .background(InkDeep.copy(alpha = 0.90f), shape)
            .border(1.dp, OutlineInk, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(false to s.totalBill, true to s.myShare).forEach { (key, caption) ->
            ChartChoice(caption, key == own, Modifier.weight(1f), slanted = true) { setOwn(key) }
        }
    }
}

@Composable
private fun ChartChoice(
    label: String, selected: Boolean, modifier: Modifier = Modifier,
    slanted: Boolean = false, select: () -> Unit,
) {
    val shape = if (slanted) SlantShape(8f) else Cut(7f)
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(
                if (selected) Brush.horizontalGradient(listOf(Carmine.copy(alpha = 0.88f), CarmineDeep))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .then(if (selected) Modifier.border(0.95.dp, AntiqueBright.copy(alpha = 0.78f), shape) else Modifier)
            .selectable(selected, role = Role.Tab, onClick = select)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Canvas(Modifier.size(7.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright) }
        }
        Text(
            label,
            color = if (selected) Paper else Muted,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 0.25.sp,
        )
    }
}

@Composable
private fun Timeline(
    points: List<SpendingPoint>, total: Long, currency: String, range: DashboardRange, s: AppStrings,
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
            .border(1.1.dp, Antique.copy(alpha = 0.62f), shape)
            .hudFiligree(accent = CarmineBright, bracketLength = 13.dp, inset = 5.dp, cornerCut = 17.dp)
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Canvas(Modifier.size(11.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, CarmineBright) }
            Headline(s.spendingRhythm, Modifier.weight(1f), size = 22)
            PeriodMenu(range, s, selectRange)
        }
        currencyPicker()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Sigil("trend", JadeBright, Modifier.size(17.dp))
            Caption(s.netSpend, Jade, Modifier.weight(1f))
            Headline(moneyText(total, currency), size = 26)
        }
        if (points.any { it.count > 0 }) {
            TimelineBars(points, point, currency) { picked = it.period.start.toString() }
            val stripShape = Cut(9f)
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(InkDeep.copy(alpha = 0.80f), stripShape)
                    .border(0.9.dp, CarmineBright.copy(alpha = 0.45f), stripShape)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Caption(periodLabel(point.period) + " · " + s.txCount(point.count), Muted)
                    Text(moneyText(point.amount, currency), color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (point.period.start == point.period.end) {
                    Link(s.openDay, { openDay(point.period.start.toString()) }, color = AntiqueBright)
                } else {
                    Link(s.viewMonth, openMonth, color = AntiqueBright)
                }
            }
        } else {
            Quiet(s.noCurrencyActivity(currency))
        }
    }
}

@Composable
private fun PeriodMenu(range: DashboardRange, s: AppStrings, select: (DashboardRange) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val shape = SlantShape(6f)
    Box {
        Row(
            Modifier
                .heightIn(min = 44.dp)
                .clip(shape)
                .background(InkDeep.copy(alpha = 0.78f))
                .border(1.dp, Antique.copy(alpha = 0.55f), shape)
                .clickable(role = Role.Button) { expanded = true }
                .padding(horizontal = 13.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(s.rangeLabel(range), color = AntiqueBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Sigil("chevron", Antique, Modifier.size(11.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.background(PanelRaised)) {
            DashboardRange.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(s.rangeLabel(option), color = if (option == range) AntiqueBright else Paper) },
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
    val zero by animateFloatAsState(if (gain == 0L && loss == 0L) 1f else (gain / scale).toFloat(), tween(320), label = "Baseline")
    val pulse = rememberInfiniteTransition(label = "PeakPulse").animateFloat(
        initialValue = 0.85f, targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "PeakDiamond",
    ).value

    Box {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val topPad = 12.dp.toPx()
            val usable = size.height - 18.dp.toPx()
            val baseline = topPad + usable * zero
            listOf(0.24f, 0.50f, 0.76f).forEach {
                val y = size.height * it
                drawLine(OutlineInk.copy(alpha = 0.85f), Offset(0f, y), Offset(size.width, y), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
            }
            drawLine(Antique.copy(alpha = 0.55f), Offset(0f, baseline), Offset(size.width, baseline), 1.2.dp.toPx())
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            points.forEachIndexed { idx, point ->
                val active = point == selected
                var shown by remember(points) { mutableStateOf(false) }
                LaunchedEffect(points) { shown = true }
                val fraction by animateFloatAsState(
                    if (shown) (point.amount / scale).toFloat() else 0f,
                    spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessVeryLow + idx * 8f),
                    label = "BarRise",
                )
                val color = if (point.amount < 0) Rose else Jade
                val colShape = Cut(7f)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(colShape)
                        .background(
                            if (active) Brush.verticalGradient(listOf(CarmineBright.copy(alpha = 0.24f), Antique.copy(alpha = 0.08f)))
                            else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                        )
                        .then(if (active) Modifier.border(0.85.dp, Antique.copy(alpha = 0.58f), colShape) else Modifier)
                        .semantics { contentDescription = periodLabel(point.period) + ", " + moneyText(point.amount, currency) }
                        .selectable(active, role = Role.Tab) { onPick(point) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                        val topPad = 12.dp.toPx()
                        val usable = size.height - 18.dp.toPx()
                        val y = topPad + usable * zero
                        val tip = (y - usable * fraction).coerceIn(topPad, size.height - 6.dp.toPx())
                        val width = (size.width * 0.50f).coerceAtMost(24.dp.toPx())
                        val left = (size.width - width) / 2
                        val alpha = if (active) 1f else 0.58f
                        if (tip != y) {
                            val topY = minOf(y, tip)
                            val botY = maxOf(y, tip)
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    if (active) listOf(AntiqueBright, CarmineBright, CarmineDeep.copy(alpha = 0.55f))
                                    else listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.25f)),
                                    startY = topY, endY = botY,
                                ),
                                topLeft = Offset(left, topY), size = Size(width, abs(y - tip)),
                                cornerRadius = CornerRadius(2.5.dp.toPx()),
                            )
                            drawLine(if (active) AntiqueBright else color.copy(alpha = 0.85f), Offset(left, tip), Offset(left + width, tip), if (active) 2.2.dp.toPx() else 1.2.dp.toPx())
                        } else {
                            drawDiamond(Offset(size.width / 2, y), 2.dp.toPx(), color.copy(alpha = alpha))
                        }
                        if (active) {
                            drawDiamond(Offset(size.width / 2, (tip - 6.dp.toPx()).coerceAtLeast(4.dp.toPx())), 3.6.dp.toPx() * pulse, AntiqueBright)
                        }
                    }
                    Text(
                        if (point.period.start == point.period.end) point.period.start.dayOfMonth.toString()
                        else "${point.period.start.dayOfMonth}–${point.period.end.dayOfMonth}",
                        Modifier.padding(vertical = 4.dp),
                        color = if (active) AntiqueBright else Muted,
                        fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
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
private fun CategoryCard(slices: List<CategorySpending>, total: Long, currency: String, s: AppStrings) {
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val slice = slices.firstOrNull { it.label == picked } ?: slices.first()
    val highlighted = slices.indexOf(slice)
    var revealStarted by remember(slices) { mutableStateOf(false) }
    LaunchedEffect(slices) { revealStarted = true }
    val sweepReveal by animateFloatAsState(if (revealStarted) 1f else 0.08f, tween(680, easing = FastOutSlowInEasing), label = "DonutReveal")
    val spin by rememberInfiniteTransition(label = "CompassSpin").animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart),
        label = "TickAngle",
    )

    LedgerPanel(accent = chartPalette[highlighted % chartPalette.size]) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Canvas(Modifier.size(10.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright) }
            Headline(s.byCategory, size = 22)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(126.dp), contentAlignment = Alignment.Center) {
                BrassCompassTicks(Antique, radiusFactor = 0.49f, tickCount = 24, modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = spin })
                val emphasis = slices.mapIndexed { index, _ ->
                    animateFloatAsState(if (index == highlighted) 1f else 0f, tween(250), label = "SliceEmphasis").value
                }
                Canvas(Modifier.fillMaxSize().padding(12.dp)) {
                    val strokeWidth = 9.5.dp.toPx()
                    val bounds = Offset(strokeWidth, strokeWidth)
                    val arcSize = Size(size.width - 2 * strokeWidth, size.height - 2 * strokeWidth)
                    drawArc(InkDeep, 0f, 360f, false, bounds, arcSize, style = Stroke(strokeWidth + 2.dp.toPx()))
                    var start = -90f
                    slices.forEachIndexed { index, group ->
                        val fullSweep = (group.amount.toDouble() * 360 / total).toFloat()
                        val sweep = fullSweep * sweepReveal
                        val gap = if (slices.size == 1) 0f else minOf(4f, sweep / 3)
                        val color = chartPalette[index % chartPalette.size]
                        val act = emphasis[index]
                        drawArc(
                            color.copy(alpha = 0.58f + 0.42f * act),
                            start, (sweep - gap).coerceAtLeast(0.5f), false, bounds, arcSize,
                            style = Stroke(strokeWidth * (1f + 0.36f * act), cap = StrokeCap.Butt),
                        )
                        if (index == highlighted && sweep > 8f) {
                            val midRad = Math.toRadians((start + (sweep - gap) / 2f).toDouble())
                            val r = arcSize.width / 2f
                            drawDiamond(
                                Offset(size.width / 2f + cos(midRad).toFloat() * r, size.height / 2f + sin(midRad).toFloat() * r),
                                3.2.dp.toPx(), Paper,
                            )
                        }
                        start += fullSweep * sweepReveal
                    }
                }
                Headline(percentage(slice.amount, total), size = 21, color = chartPalette[highlighted % chartPalette.size])
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Caption(s.categoryLabel(slice.label), chartPalette[highlighted % chartPalette.size])
                Headline(moneyText(slice.amount, currency), size = 23)
                Quiet(s.ofBeforeRefund(moneyText(total, currency)))
            }
        }
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            slices.forEachIndexed { index, group ->
                val color = chartPalette[index % chartPalette.size]
                val active = index == highlighted
                val chipShape = Cut(7f)
                Row(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clip(chipShape)
                        .background(color.copy(alpha = if (active) 0.24f else 0.08f))
                        .border(0.95.dp, color.copy(alpha = if (active) 0.78f else 0.26f), chipShape)
                        .selectable(active, role = Role.Tab) { picked = group.label }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(Modifier.size(7.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.48f, if (active) AntiqueBright else color) }
                    Text(s.categoryLabel(group.label), color = if (active) Paper else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PaymentCard(payments: List<PaymentSpending>, total: Long, currency: String, s: AppStrings, openCard: (String) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    LedgerPanel(accent = Antique) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Canvas(Modifier.size(10.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright) }
            Headline(s.byPayment, size = 22)
        }
        Quiet(s.beforeRefunds)
        SegmentedShareBar(shares = payments.map { (it.amount.toDouble() / total).toFloat() to paymentColor(it) })
        val visible = if (showAll) payments else payments.take(4)
        visible.forEach { payment ->
            val color = paymentColor(payment)
            val card = payment.card
            val rowShape = Cut(8f)
            val click = if (card == null) Modifier else Modifier.tactileClickable(role = Role.Button, pressedScale = 0.972f) { openCard(card.id) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(click)
                    .clip(rowShape)
                    .background(InkDeep.copy(alpha = 0.48f))
                    .border(0.7.dp, OutlineInk.copy(alpha = 0.72f), rowShape)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                DiamondIconCrest(if (payment.key == "cash") "diamond" else "cards", color, Modifier.size(34.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.paymentLabel(payment.key, payment.label), color = Paper, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(percentage(payment.amount, total), color = color, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Text(moneyText(payment.amount, currency), color = Paper, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                if (card != null) Sigil("arrow", color, Modifier.size(14.dp))
            }
        }
        if (payments.size > 4) {
            Link(if (showAll) s.showLess else s.showMoreMethods(payments.size - 4), { showAll = !showAll }, color = AntiqueBright)
        }
    }
}

private fun paymentColor(payment: PaymentSpending): Color =
    payment.card?.let(::cardColor) ?: if (payment.key == "cash") Antique else Muted

private fun percentage(amount: Long, total: Long): String = "${(amount.toDouble() / total * 100).roundToInt()}%"
