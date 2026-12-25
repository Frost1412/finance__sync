package vn.qltc.sokysu.khoi.ef

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** An icon with its word, for [EfNavBar] and [EfTabRail]. */
@Immutable
data class EfTab(val label: String, val icon: ImageVector)

/**
 * Flat tabs that share one place: two to four short names. The current one is a paper plate with a yellow foot that sweeps in
 * from the left. Widths are equal unless a name needs more, and the names shrink together before one of them is cut off. The
 * shelf underneath runs out to both screen edges.
 */
@Composable
fun EfTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, bleed: Dp = EfSpace.gutter) = BoxWithConstraints(modifier) {
    val colors = Ef.colors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = remember(tabs, density, maxWidth) {
        val room = with(density) { (maxWidth - TAB_SIDES * tabs.size).toPx() }
        val fit = (room / tabs.sumOf { measurer.measure(it, TAB, softWrap = false).size.width + 1 }).coerceIn(.7f, 1f)
        // In pixels: Android enlarges small text more than large text, so a share of the sp size would not shrink by that share.
        if (fit == 1f) TAB else with(density) { TAB.copy(fontSize = (TAB.fontSize.toPx() * fit * .99f).toSp()) }
    }
    // Names start at the left edge like in a folder; where they fill their tabs anyway, both sides get the same.
    val tight = with(density) { tabs.maxOf { measurer.measure(it, style, softWrap = false).size.width } + 28.dp.toPx() > maxWidth.toPx() / tabs.size }
    Layout(
        content = {
            tabs.forEachIndexed { index, name ->
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val on = index == selected
                val sweep = rememberSweep(on)
                Box(
                    Modifier.selectable(on, source, null, role = Role.Tab) { onSelect(index) }
                        .efFocusRing(source, inside = true)
                        .drawBehind {
                            val foot = 4.dp.toPx()
                            drawRect(if (pressed && !on) EfFill.greyPress else EfFill.grey)
                            if (sweep.value > 0) {
                                val width = size.width * sweep.value
                                drawRect(EfFill.paper, size = Size(width, size.height))
                                drawRect(EfFill.accent, Offset(0f, size.height - foot), Size(width, foot))
                            }
                        }
                        .padding(start = if (tight) 9.dp else 14.dp, end = if (tight) 9.dp else 4.dp, bottom = 4.dp),
                    if (tight) Alignment.Center else Alignment.CenterStart,
                ) { Text(name, color = if (on) EfFill.ink else EfFill.white, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
            }
        },
        modifier = Modifier.efBleed(bleed).fillMaxWidth().padding(top = 18.dp, bottom = 10.dp).drawBehind {
            val foot = 4.dp.toPx()
            drawRect(colors.borderControl, Offset(0f, size.height - foot), Size(size.width, foot))
        }.padding(horizontal = bleed).selectableGroup(),
    ) { measurables, constraints ->
        val gap = 2.dp.roundToPx()
        val room = constraints.maxWidth - gap * (measurables.size - 1)
        val needs = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val even = room / measurables.size
        val total = needs.sum()
        val widths = if (needs.all { it <= even }) measurables.map { even } else needs.map { (it.toLong() * room / total).toInt() }
        val height = maxOf(44.dp.roundToPx(), measurables.maxOf { it.minIntrinsicHeight(Constraints.Infinity) })
        val placed = measurables.mapIndexed { i, tab -> tab.measure(Constraints.fixed(if (i == measurables.lastIndex) room - widths.dropLast(1).sum() else widths[i], height)) }
        layout(constraints.maxWidth, height) {
            var x = 0
            placed.forEach { it.placeRelative(x, 0); x += it.width + gap }
        }
    }
}

private val TAB = efStyle(15, 20, FontWeight.Medium)
/** Padding left and right of a name, and the gap to the next tab. */
private val TAB_SIDES = 20.dp

/** 0 when off, runs to 1 when [on] turns true, drops back at once. */
@Composable
internal fun rememberSweep(on: Boolean): State<Float> {
    val sweep = remember { Animatable(if (on) 1f else 0f) }
    val motion = Ef.motion
    LaunchedEffect(on) {
        if (!on) sweep.snapTo(0f) else if (sweep.value < 1f) sweep.animateTo(1f, tween(motion.move, easing = EfMotion.EaseOut))
    }
    return sweep.asState()
}

/**
 * Tabs with an icon above the word, hanging under the header; the current one is a yellow block that reaches 6 dp below the others.
 * Drawn over whatever follows it, so a page scrolls away underneath the yellow. For settings.
 */
@Composable
fun EfTabRail(tabs: List<EfTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = Ef.colors
    Row(
        modifier.zIndex(1f).fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 56.dp)
            .background(colors.text.copy(alpha = .07f)).efHatch(colors.hatch, 4.dp).selectableGroup(),
    ) {
        tabs.forEachIndexed { index, tab ->
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val on = index == selected
            val drop = rememberSweep(on)
            Column(
                Modifier.weight(1f).fillMaxHeight().selectable(on, source, null, role = Role.Tab) { onSelect(index) }
                    .efFocusRing(source, inside = true)
                    .drawBehind {
                        if (pressed && !on) drawRect(colors.text.copy(alpha = .08f))
                        if (drop.value > 0) drawRect(EfFill.accent, size = Size(size.width, (size.height + 6.dp.toPx()) * (.75f + .25f * drop.value)), alpha = drop.value)
                    }
                    .padding(top = 6.dp),
                Arrangement.spacedBy(1.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
            ) {
                val ink = if (on) EfFill.ink else colors.text
                Icon(tab.icon, null, Modifier.size(26.dp), ink)
                Text(tab.label, color = ink, style = EfType.tiny, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Bottom bar with the screens of the app and, in the middle, the one yellow button that starts the main task. Always dark.
 * Give it an even number of [tabs]. The add button stands 14 dp above the bar, over the content.
 */
@Composable
fun EfNavBar(
    tabs: List<EfTab>, selected: Int, onSelect: (Int) -> Unit, add: EfTab, onAdd: () -> Unit, modifier: Modifier = Modifier,
    insets: WindowInsets = WindowInsets.navigationBars,
) {
    val half = tabs.size / 2
    // The white plate slides to the chosen tab, underneath the yellow button on its way across.
    val place = animateFloatAsState((if (selected < half) selected else selected + 1).toFloat(), tween(Ef.motion.frame, easing = EfMotion.EaseOut), label = "plate")
    Row(
        modifier.fillMaxWidth().background(EfFill.band).windowInsetsPadding(insets).height(60.dp).drawBehind {
            val dp = 1.dp.toPx()
            drawRect(Color(0xFF3C3C3C), size = Size(size.width, dp))
            drawRect(Color(0xFF8F8E8E), size = Size(93 * dp, 2 * dp))
            drawRect(Color(0xFF8F8E8E), Offset(size.width - 106 * dp, 0f), Size(106 * dp, 2 * dp))
        }.drawWithCache {
            val cell = Size(size.width / (tabs.size + 1), size.height)
            val plate = raisedPlate(cell, 2.dp.toPx(), 4.dp.toPx(), 4.dp.toPx())
            onDrawBehind { translate(place.value * cell.width) { drawPath(plate, EfFill.white) } }
        }.selectableGroup(),
    ) {
        tabs.forEachIndexed { index, tab ->
            if (index == half) AddButton(add, onAdd)
            val on = index == selected
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val ink by animateColorAsState(if (on) EfFill.ink else if (pressed) EfFill.white else Color(0xFFB1B1B1), tween(Ef.motion.move), label = "ink")
            NavCell(tab, 24.dp, ink, Modifier.selectable(on, source, null, role = Role.Tab) { onSelect(index) }.efFocusRing(source, inside = true))
        }
    }
}

@Composable
private fun RowScope.AddButton(add: EfTab, onAdd: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill by pressColor(if (pressed) EfFill.accentPress else EfFill.accent)
    NavCell(
        add, 36.dp, EfFill.ink,
        Modifier.clickable(source, null, role = Role.Button, onClick = onAdd).efFocusRing(source, inside = true).drawWithCache {
            val side = 5.dp.toPx()
            val rise = 14.dp.toPx()
            val gap = 3.dp.toPx()
            val plate = raisedPlate(size, side, rise, 4.dp.toPx())
            val moat = raisedPlate(size, side - gap, rise + gap, 7.dp.toPx())
            val hatch = efHatch(Color.Black.copy(alpha = .12f), from = Offset(side, -rise))
            onDrawBehind {
                drawPath(moat, EfFill.band)
                drawPath(plate, fill)
                drawPath(plate, hatch)
            }
        },
    )
}

@Composable
private fun RowScope.NavCell(tab: EfTab, icon: Dp, ink: Color, modifier: Modifier) = Box(modifier.weight(1f).fillMaxHeight(), Alignment.BottomCenter) {
    // Icon and word stand on the same line in every cell; the bigger icon grows upwards, out of the bar.
    Layout(
        content = {
            Icon(tab.icon, null, Modifier.size(icon), ink)
            Text(tab.label, color = ink, style = EfType.tiny, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        },
        modifier = Modifier.padding(bottom = 7.dp),
    ) { (picture, word), constraints ->
        val text = word.measure(Constraints(maxWidth = constraints.maxWidth))
        val glyph = picture.measure(Constraints())
        val width = maxOf(text.width, glyph.width)
        layout(width, text.height) {
            text.place((width - text.width) / 2, 0)
            glyph.place((width - glyph.width) / 2, -glyph.height)
        }
    }
}

/** A cell's plate that rises above the bar with its two upper corners rounded. */
private fun raisedPlate(size: Size, side: Float, rise: Float, corner: Float) = Path().apply {
    val round = CornerRadius(corner)
    addRoundRect(RoundRect(Rect(side, -rise, size.width - side, size.height), topLeft = round, topRight = round))
}
