package vn.qltc.sokysu.khoi.ef

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * One item, one line: a dark cell at the head with [icon] or a short [lead] such as a day, the [title], then up to one [note]
 * and one [amount]. Long titles are cut at the end, so the head has to tell bars apart.
 *
 * [selected] turns it into the one inverted item of a screen. [progress] draws a yellow line along the foot. [tail] is a small
 * icon at the very end, usually [EfIcons.ChevronRight] for "opens something". [control] replaces the tail with a switch or a pill.
 * Bars stand [EfSpace.bars] apart.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EfBar(
    title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, lead: String? = null, note: String? = null,
    amount: String? = null, tail: ImageVector? = null, selected: Boolean = false, progress: Float? = null, muted: Boolean = false,
    enabled: Boolean = true, role: Role = Role.Button, onLongClick: (() -> Unit)? = null, onClick: (() -> Unit)? = null,
    control: (@Composable () -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val touch = when {
        onClick == null -> Modifier
        role == Role.RadioButton -> Modifier.selectable(selected, source, null, enabled, role, onClick)
        else -> Modifier.combinedClickable(source, null, enabled, role = role, onLongClick = onLongClick, onClick = onClick)
            .semantics { if (selected) this.selected = true }
    }
    BarFrame(modifier.then(touch), source, icon, lead, selected, progress, enabled) {
        val colors = Ef.colors
        val ink = when { !enabled -> colors.textDisabled; selected -> colors.selectedText; else -> colors.text }
        val quiet = when { !enabled -> colors.textDisabled; selected -> colors.selectedText; else -> colors.textMuted }
        val headed = icon != null || lead != null
        Text(
            title, Modifier.weight(1f).padding(start = if (headed) 14.dp else 16.dp, end = 12.dp),
            color = if (muted && enabled) quiet else ink, style = EfType.bar, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        note?.let {
            Text(it, Modifier.padding(end = 12.dp), color = quiet, style = (if (selected) EfType.uiStrong else EfType.ui).tabular(), maxLines = 1)
        }
        amount?.let { Text(it, Modifier.padding(end = 12.dp), color = ink, style = EfType.barStrong.tabular(), maxLines = 1) }
        tail?.let { Icon(it, null, Modifier.padding(end = 12.dp).size(14.dp), quiet) }
        control?.let { Box(Modifier.padding(end = 8.dp)) { it() } }
    }
}

@Composable
private fun BarFrame(
    modifier: Modifier, source: MutableInteractionSource, icon: ImageVector?, lead: String?, selected: Boolean, progress: Float?,
    enabled: Boolean, content: @Composable RowScope.() -> Unit,
) {
    val colors = Ef.colors
    val pressed by source.collectIsPressedAsState()
    val headed = icon != null || lead != null
    val head = 46.dp
    val face = when {
        !enabled -> SolidColor(Color.Transparent)
        selected -> colors.selected
        pressed -> SolidColor(colors.barPress)
        else -> colors.bar
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = if (selected) 56.dp else 48.dp)
            .semantics { progress?.let { progressBarRangeInfo = ProgressBarRangeInfo(it.coerceIn(0f, 1f), 0f..1f) } }
            .efFocusRing(source, inside = true)
            .drawBehind {
                val dp = 1.dp.toPx()
                drawRect(face)
                if (!selected) drawRim(if (enabled) colors.barRim else colors.textDisabled, 0f)
                if (headed && enabled) {
                    val cell = Size(head.toPx(), size.height)
                    drawRect(if (selected) EfFill.accent else colors.barLead, size = cell)
                    if (selected) drawRect(colors.controlRim, Offset(dp / 2, dp / 2), Size(cell.width - dp, cell.height - dp), style = Stroke(dp))
                }
                if (progress != null) {
                    val from = if (headed) head.toPx() else 0f
                    val done = (size.width - from) * progress.coerceIn(0f, 1f)
                    if (done > 0) {
                        if (enabled) drawRect(colors.controlRim, Offset(from, size.height - 4 * dp), Size(done + dp, 4 * dp))
                        drawRect(if (enabled) EfFill.accent else colors.textDisabled, Offset(from, size.height - 3 * dp), Size(done, 3 * dp))
                    }
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (headed) Box(Modifier.width(head), Alignment.Center) {
            val ink = when { !enabled -> colors.textDisabled; selected -> EfFill.ink; else -> colors.text }
            if (icon != null) Icon(icon, null, Modifier.size(22.dp), ink)
            else {
                // A time or a date just fits the head, so it stops growing before it touches the edges.
                val size = EfType.uiStrong.fontSize
                val most = with(LocalDensity.current) { if (lead.orEmpty().length < 5) size else minOf(size.toPx(), size.value * 1.15f * density).toSp() }
                Text(lead.orEmpty(), color = ink, style = EfType.uiStrong.tabular().copy(fontSize = most), maxLines = 1, softWrap = false)
            }
        }
        content()
    }
}

/** A setting that is on or off: pressing anywhere on the bar flips it. */
@Composable
fun EfSwitchBar(
    title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    BarFrame(modifier.toggleable(checked, source, null, enabled, Role.Switch, onCheckedChange), source, icon, null, false, null, enabled) {
        Text(
            title, Modifier.weight(1f).padding(start = if (icon != null) 14.dp else 16.dp, end = 12.dp),
            color = if (enabled) Ef.colors.text else Ef.colors.textDisabled, style = EfType.bar, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.padding(end = 12.dp)) { SwitchFace(checked, enabled, pressed) }
    }
}

/** A setting with a few values: the current one sits in a pill, pressing the bar opens the list as a sheet. */
@Composable
fun <T> EfSelectBar(
    title: String, options: List<EfOption<T>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier,
    icon: ImageVector? = null, enabled: Boolean = true,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    EfBar(title, modifier, icon, enabled = enabled, role = Role.DropdownList, onClick = { open = true }) {
        PillFace(options.firstOrNull { it.value == selected }?.label ?: Ef.strings.choose, enabled)
    }
    if (open) EfChoiceSheet(title, options, selected, onSelect = { open = false; onSelect(it) }, onDismiss = { open = false })
}
