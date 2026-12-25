package vn.qltc.sokysu.khoi.ef

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * A sheet that floats 8 dp off the foot of the screen. Drag it down, press outside, Back or the cross to leave. It scrolls when
 * its content is taller than the screen, all but the [foot] with its commands. Show it while a flag is on and clear the flag in [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EfSheet(
    title: String, onDismiss: () -> Unit, modifier: Modifier = Modifier, watermark: ImageVector? = null, foot: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Ef.colors
    ModalBottomSheet(
        onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = RectangleShape,
        containerColor = Color.Transparent, contentColor = colors.text, tonalElevation = 0.dp, scrimColor = colors.scrim, dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        val below = WindowInsets.navigationBars.union(WindowInsets.ime)
        // The strip under the sheet is dark: scraps of the bottom bar would show there otherwise.
        Box(Modifier.drawBehind { (below.getBottom(this) + 14.dp.toPx()).let { drawRect(EfFill.band, Offset(0f, size.height - it), Size(size.width, it)) } }) {
            // The dimmed screen sets it apart already, and the window would cut a shadow off above it.
            SheetPanel(title, onDismiss, raised = false, modifier.windowInsetsPadding(below).padding(8.dp), watermark, foot, content)
        }
    }
}

/** The sheet itself, without the dimmed screen behind it. */
@Composable
fun EfSheetPanel(title: String, onClose: () -> Unit, modifier: Modifier = Modifier, watermark: ImageVector? = null, content: @Composable ColumnScope.() -> Unit) =
    SheetPanel(title, onClose, raised = true, modifier, watermark, null, content)

@Composable
private fun SheetPanel(
    title: String, onClose: () -> Unit, raised: Boolean, modifier: Modifier, watermark: ImageVector?, foot: (@Composable RowScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Ef.colors
    val round = RoundedCornerShape(4.dp)
    Box(
        modifier.fillMaxWidth().semantics { paneTitle = title }
            .efShadow(if (raised) .5f else 0f, 4.dp, 12.dp, 40.dp)
            .drawBehind {
                val line = 1.dp.toPx()
                drawRoundRect(colors.border, Offset(-line, -line), Size(size.width + 2 * line, size.height + 2 * line), CornerRadius(5 * line))
            }
            .background(colors.surface, round).clip(round),
    ) {
        watermark?.let { EfWatermark(it, Modifier.align(Alignment.BottomEnd).offset(30.dp, 40.dp)) }
        Column {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                EfSlashTitle(title, Modifier.weight(1f))
                EfHeaderButton(EfIcons.Close, Ef.strings.close, onClose, Modifier.offset(x = 14.dp))
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), content = content)
            foot?.let { EfFooter(insets = WindowInsets(0), content = it) }
        }
    }
}

/** A list to pick one value from: press is choose and close. */
@Composable
fun <T> EfChoiceSheet(title: String, options: List<EfOption<T>>, selected: T?, onSelect: (T) -> Unit, onDismiss: () -> Unit, watermark: ImageVector? = null) =
    EfSheet(title, onDismiss, watermark = watermark) { EfChoices(options, selected, onSelect) }

/** The same list on its own, for a sheet that holds more than one group. */
@Composable
fun <T> EfChoices(options: List<EfOption<T>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier) =
    Column(modifier.selectableGroup(), Arrangement.spacedBy(EfSpace.bars)) {
        options.forEach { option ->
            val on = option.value == selected
            EfBar(
                option.label, icon = option.icon, lead = option.lead, note = option.note, selected = on, enabled = option.enabled,
                tail = EfIcons.Check.takeIf { on }, role = Role.RadioButton, onClick = { onSelect(option.value) },
            )
        }
    }

/**
 * Asks for one thing before anything else can go on. Paper by default; [dark] for entering or filtering. Put the main command
 * last in [actions] and `Modifier.weight(1f)` on each button. [flush] leaves the margins to the content.
 */
@Composable
fun EfDialog(
    title: String, onDismiss: () -> Unit, modifier: Modifier = Modifier, dark: Boolean = false, closable: Boolean = true, flush: Boolean = false,
    actions: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit,
) = Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
    EfDialogPanel(title, onDismiss, modifier.padding(16.dp), dark, closable, flush, actions, content)
}

/** The usual question: [confirm] does it, [dismiss] leaves everything as it was. */
@Composable
fun EfConfirm(
    title: String, message: String, confirm: String, dismiss: String, onConfirm: () -> Unit, onDismiss: () -> Unit,
    danger: Boolean = false, confirmIcon: ImageVector = if (danger) EfIcons.Trash else EfIcons.Check,
) = EfDialog(
    title, onDismiss,
    actions = {
        EfButton(dismiss, onDismiss, Modifier.weight(1f), EfIcons.Close, EfTone.Tertiary)
        EfButton(confirm, onConfirm, Modifier.weight(1f), confirmIcon, if (danger) EfTone.Danger else EfTone.Primary)
    },
) { Text(message) }

/** The dialog itself, without the dimmed screen behind it. */
@Composable
fun EfDialogPanel(
    title: String, onClose: () -> Unit, modifier: Modifier = Modifier, dark: Boolean = false, closable: Boolean = true, flush: Boolean = false,
    actions: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().widthIn(max = 400.dp).semantics { paneTitle = title }.efShadow(.48f, 4.dp, 12.dp, 32.dp).clip(RoundedCornerShape(4.dp))) {
        // Head and foot are dark on every surface.
        EfSurface(dark = true) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = if (dark) 50.dp else 70.dp).background(if (dark) BODY_DARK else EfFill.ink)
                    .then(if (dark) Modifier.drawBehind { drawRect(HEAD_LINE, Offset(0f, size.height - 1.dp.toPx())) } else Modifier.efContour(Color(0xFF393939), 480.dp, .3f, .2f, HEAD_FADE).dotted()),
                Alignment.Center,
            ) {
                Text(title, Modifier.padding(horizontal = 48.dp, vertical = 8.dp).semantics { heading() }, style = EfType.name, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (closable) EfIconButton(EfIcons.Close, Ef.strings.close, onClose, Modifier.align(Alignment.CenterEnd).padding(end = 2.dp))
            }
        }
        EfSurface(dark) {
            Column(
                Modifier.weight(1f, fill = false).fillMaxWidth().background(if (dark) BODY_DARK else EfFill.paper).bodyLines(Ef.colors.text.copy(alpha = .05f))
                    .verticalScroll(rememberScrollState()).then(if (flush) Modifier else Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 32.dp)),
                Arrangement.spacedBy(16.dp), content = content,
            )
        }
        EfSurface(dark = true) {
            Row(
                Modifier.fillMaxWidth().background(if (dark) Color(0xFF403F3F) else Color(0xFF262624))
                    .efHatch(if (dark) Color.Black.copy(alpha = .16f) else Color.White.copy(alpha = .045f), 3.dp)
                    .drawBehind { if (dark) drawRect(Color(0xFF575656), size = Size(size.width, 1.dp.toPx())) }
                    .heightIn(min = 60.dp).padding(start = 24.dp, end = 24.dp, top = 9.dp, bottom = 8.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically, actions,
            )
        }
    }
}

private val BODY_DARK = Color(0xFF141313)
private val HEAD_LINE = Color(0xFF232323)
private val HEAD_FADE = EfFade(90f, 0f to 0f, .25f to 1f, .75f to 1f, 1f to 0f)
private val BODY_FADE = EfFade(115f, .15f to 0f, .8f to 1f)

/** Contour lines over the right 55% of a dialog body. */
private fun Modifier.bodyLines(ink: Color) = drawWithCache {
    val left = size.width * .45f
    val image = contourImage(Size(size.width - left, size.height), 352.dp.toPx(), .6f, .3f, BODY_FADE)
    val tint = ColorFilter.tint(ink)
    onDrawBehind { image?.let { drawImage(it, Offset(left, 0f), colorFilter = tint) } }
}

/** Small field of dots under a dialog's name. */
private fun Modifier.dotted() = drawWithCache {
    val step = 7.47.dp.toPx()
    val left = (size.width - step * 9) / 2
    val top = size.height - 18.dp.toPx()
    val dots = List(2) { y -> List(9) { x -> Offset(left + (x + .5f) * step, top + (y + .5f) * step) } }.flatten()
    onDrawBehind { drawPoints(dots, PointMode.Points, Color(0xFF6A6A6A), 1.5.dp.toPx(), StrokeCap.Round) }
}
