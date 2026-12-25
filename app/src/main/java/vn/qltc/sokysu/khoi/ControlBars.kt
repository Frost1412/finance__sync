package vn.qltc.sokysu.khoi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfSegmented
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.ui.AppStrings
import androidx.compose.ui.platform.LocalConfiguration

/** Height of a bar that holds a control: 40 dp of control with 8 dp of bar on every side of it. */
internal val CONTROL_BAR = 56.dp

/**
 * A labelled control on a bar. The label may take two lines, so it stays readable next to a wide control. With a [share] the
 * control takes that part of the bar, which lines up the controls of a form; with a [fit] it is as wide as the other groups of
 * buttons on the screen. Controls stand 40 dp tall and bring 4 dp of their own above and below, so 48 dp can be pressed.
 */
@Composable
internal fun ControlBar(label: String, modifier: Modifier = Modifier, share: Float = 0f, fit: GroupFit? = null, enabled: Boolean = true, control: @Composable () -> Unit) {
    val colors = Ef.colors
    Layout(
        content = {
            Text(label, color = if (enabled) colors.text else colors.textMuted, style = EfType.bar, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Box(propagateMinConstraints = true) { control() }
        },
        modifier = modifier.background(colors.bar).efRim(colors.barRim),
    ) { (name, tool), constraints ->
        val full = constraints.maxWidth
        val start = START.roundToPx()
        val gap = GAP.roundToPx()
        val room = full - start - gap * 2
        if (fit != null && fit.width == null) {
            val text = name.measure(Constraints(maxWidth = full - start * 2))
            val box = tool.measure(Constraints.fixedWidth(full - gap * 2))
            val top = 10.dp.roundToPx()
            layout(full, top + text.height + box.height + gap) {
                text.placeRelative(start, top)
                box.placeRelative(gap, top + text.height + gap / 2)
            }
        } else {
            val most = (room - name.minIntrinsicWidth(Constraints.Infinity)).coerceAtLeast(0)
            val wide = minOf(fit?.width?.roundToPx() ?: (full * share).toInt(), most)
            val box = tool.measure(if (wide > 0) Constraints.fixedWidth(wide) else Constraints(maxWidth = most))
            val text = name.measure(Constraints(maxWidth = (room - box.width).coerceAtLeast(0)))
            val height = maxOf(CONTROL_BAR.roundToPx(), maxOf(box.height, text.height) + gap)
            layout(full, height) {
                text.placeRelative(start, (height - text.height) / 2)
                box.placeRelative(full - gap - box.width, (height - box.height) / 2)
            }
        }
    }
}

/** A setting with two to four short values, all in sight. */
internal class Group(val label: String, val options: List<String>)

/** One size for every [Group] on a screen: [width] and [style] of the buttons. Without a width they stand below their label. */
internal class GroupFit(val width: Dp?, val style: TextStyle)

@Composable
internal fun GroupBar(group: Group, selected: Int, fit: GroupFit, modifier: Modifier = Modifier, enabled: Boolean = true, onSelect: (Int) -> Unit) =
    ControlBar(group.label, modifier, fit = fit, enabled = enabled) {
        EfSegmented(group.options, selected, onSelect, group.label, Modifier.padding(vertical = 4.dp), enabled = enabled, style = fit.style, height = 40.dp)
    }

/** A setting that is on or off. Both words are in sight, "on" first, like every other choice on the page. */
internal fun switchGroup(label: String, s: AppStrings) = Group(label, listOf(s.pick("Bật", "On"), s.pick("Tắt", "Off")))

@Composable
internal fun SwitchBar(group: Group, on: Boolean, fit: GroupFit, modifier: Modifier = Modifier, enabled: Boolean = true, change: (Boolean) -> Unit) =
    GroupBar(group, if (on) 0 else 1, fit, modifier, enabled) { if ((it == 0) != on) change(it == 0) }

/**
 * The widest group sets the width of all [groups], on bars of width [bar]. When it does not fit beside the longest label, the
 * words on the buttons get smaller, down to the size of a caption. After that labels take two lines, then the buttons do, and as
 * a last resort the buttons move below their labels.
 */
@Composable
internal fun rememberGroupFit(groups: List<Group>, bar: Dp = barWidth()): GroupFit {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(48)
    val words = groups.flatMap { it.options + it.label }
    return remember(words, bar, density) { density.fitGroups(groups, bar) { text, style -> measurer.measure(text, style, softWrap = false).size.width.toFloat() } }
}

/** A bar between the margins of the screen. */
@Composable
internal fun barWidth() = (LocalConfiguration.current.screenWidthDp.coerceAtMost(680) - 32).dp

/** One width for all the controls of a form: a good half of the bar, less where the longest word of a label needs the room. */
@Composable
internal fun rememberFormFit(labels: List<String>): GroupFit {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(24)
    val bar = barWidth()
    val share = if (largeText()) .67f else .57f
    return remember(labels, bar, density) {
        val word = labels.flatMap { it.split(' ') }.maxOf { measurer.measure(it, EfType.bar, softWrap = false).size.width }
        GroupFit(with(density) { minOf(bar * share, bar - START - GAP * 2 - (word + 1).toDp()) }, EfType.uiStrong)
    }
}

private fun Density.fitGroups(groups: List<Group>, bar: Dp, wide: (String, TextStyle) -> Float): GroupFit {
    val normal = EfType.uiStrong
    val least = EfType.captionStrong
    fun wrapped(text: String, style: TextStyle): Float {
        val words = text.split(' ')
        if (words.size == 1) return wide(text, style)
        return (1 until words.size).minOf { cut -> maxOf(wide(words.take(cut).joinToString(" "), style), wide(words.drop(cut).joinToString(" "), style)) }
    }
    fun need(side: Dp, width: (String) -> Float) = groups.maxOf { group -> group.options.size * (group.options.maxOf(width) + 2 * side.toPx()) }
    /** The words at the largest size that fits into [room], or null when that would be too small to read. */
    fun shrunk(room: Float): TextStyle? {
        val share = groups.minOf { group -> (room / group.options.size - 2 * SNUG.toPx()) / group.options.maxOf { wide(it, normal) } } * .99f
        // In pixels: Android enlarges small text more than large text, so a share of the sp size would not shrink by that share.
        val size = normal.fontSize.toPx() * share
        return if (share >= 1f) normal else if (size < least.fontSize.toPx()) null else normal.copy(fontSize = size.toSp())
    }
    fun beside(label: (String) -> Float) = bar.toPx() - (START + BETWEEN + GAP).toPx() - groups.maxOf { label(it.label) }

    val oneLine = beside { wide(it, EfType.bar) }
    val twoLines = beside { wrapped(it, EfType.bar) }
    for (room in listOf(oneLine, twoLines)) {
        if (need(SNUG) { wide(it, normal) } <= room) return GroupFit(minOf(need(ROOMY) { wide(it, normal) }, room).toDp(), normal)
        shrunk(room)?.let { return GroupFit(room.toDp(), it) }
    }
    if (need(SNUG) { wrapped(it, least) } <= twoLines) return GroupFit(twoLines.toDp(), least)
    return GroupFit(null, shrunk((bar - GAP * 2).toPx()) ?: least)
}

private val START = 16.dp
private val GAP = 8.dp
/** Between a label and the group beside it, at the least. */
private val BETWEEN = 14.dp
/** Space left and right of the words on a button: what is wanted, and the least. */
private val ROOMY = 18.dp
private val SNUG = 10.dp
