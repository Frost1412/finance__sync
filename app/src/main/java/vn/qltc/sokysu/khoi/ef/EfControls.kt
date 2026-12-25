package vn.qltc.sokysu.khoi.ef

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import vn.qltc.sokysu.data.BACKSPACE

/** Two to four short values, one of them on: a paper thumb slides in a grey groove. [description] names the group aloud. */
@Composable
fun EfSegmented(
    options: List<String>, selected: Int, onSelect: (Int) -> Unit, description: String, modifier: Modifier = Modifier,
    size: EfSize = EfSize.Medium, enabled: Boolean = true, style: TextStyle = EfType.uiStrong,
    height: Dp = when (size) { EfSize.Small -> 36.dp; EfSize.Medium -> 44.dp; EfSize.Large -> 48.dp },
) {
    val colors = Ef.colors
    val motion = Ef.motion
    // Half of the space beside the words is asked for, not kept: long words may use it before they break into two lines.
    val side = if (size == EfSize.Small) 6.dp else 8.dp
    val sources = remember(options.size) { List(options.size) { MutableInteractionSource() } }
    val pressed = sources.map { it.collectIsPressedAsState().value }.any { it }
    val place by animateFloatAsState(selected.toFloat(), tween(motion.move, easing = EfMotion.EaseOut), label = "thumb")
    Layout(
        content = {
            options.forEachIndexed { index, option ->
                val on = index == selected
                Box(
                    Modifier.selectable(on, sources[index], null, enabled, Role.RadioButton) { onSelect(index) }.efFocusRing(sources[index], 100.dp, inside = true)
                        .padding(horizontal = side, vertical = 4.dp)
                        // The thumb is wider than its share, so every name moves with it to stay in the middle of what is left.
                        .offset { IntOffset(((.5f - if (options.size < 2) .5f else place / (options.size - 1)) * EDGE.toPx()).roundToInt(), 0) },
                    Alignment.Center,
                ) {
                    Text(
                        option, color = if (!enabled) colors.textDisabled else if (on) EfFill.ink else EfFill.onGroove, style = style,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                }
            }
        },
        modifier = modifier.semantics { contentDescription = description }.selectableGroup().drawWithCache {
            val shade = shadowPaint(colors.shadow)
            val round = CornerRadius(this.size.height / 2)
            val thumb = Size(this.size.width / options.size + EDGE.toPx(), this.size.height)
            val step = if (options.size < 2) 0f else (this.size.width - thumb.width) / (options.size - 1)
            onDrawBehind {
                val left = place * step
                if (enabled) {
                    drawRoundRect(if (pressed) EfFill.groovePress else EfFill.groove, cornerRadius = round)
                    val drop = 2.dp.toPx()
                    drawIntoCanvas { it.drawRoundRect(left, drop, left + thumb.width, thumb.height + drop, round.x, round.x, shade) }
                } else drawRim(colors.textDisabled, this.size.height / 2)
                drawPill(if (enabled) EfFill.paper else Color.Transparent, if (enabled) colors.controlRim else colors.textDisabled, left, thumb)
            }
        },
    ) { measurables, constraints ->
        val needs = (measurables.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) } + (side * 2).roundToPx()).coerceAtLeast(56.dp.roundToPx())
        val width = (needs * measurables.size).coerceIn(constraints.minWidth, constraints.maxWidth)
        val each = width / measurables.size
        val tall = maxOf(height.roundToPx(), measurables.maxOf { it.minIntrinsicHeight(each) })
        val cells = measurables.map { it.measure(Constraints.fixed(each, tall)) }
        layout(width, tall) { cells.forEachIndexed { i, cell -> cell.placeRelative(i * each, 0) } }
    }
}

/** How far the thumb reaches over the edge of its share. */
private val EDGE = 8.dp

private fun DrawScope.drawPill(fill: Color, rim: Color, left: Float, area: Size) {
    val dp = 1.dp.toPx()
    drawRoundRect(fill, Offset(left, 0f), area, CornerRadius(area.height / 2))
    drawRoundRect(
        rim, Offset(left + dp / 2, dp / 2), Size(area.width - dp, area.height - dp), CornerRadius((area.height - dp) / 2),
        Stroke(dp),
    )
}

/**
 * On or off, effective at once. With a [label] the whole row is the target; without one give it a [description], or use
 * [EfSwitchBar] for a line of settings.
 */
@Composable
fun EfSwitch(
    checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, label: String? = null, hint: String? = null,
    description: String? = null, enabled: Boolean = true,
) = Choice(checked, onCheckedChange, modifier, label, hint, description, enabled, Role.Switch) { pressed -> SwitchFace(checked, enabled, pressed) }

/** A yes or no that counts once a form is saved, or one of several picks. Use [EfSwitch] for what takes effect at once. */
@Composable
fun EfCheckbox(
    checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, label: String? = null, hint: String? = null,
    description: String? = null, enabled: Boolean = true,
) = Choice(checked, onCheckedChange, modifier, label, hint, description, enabled, Role.Checkbox) { pressed -> CheckFace(checked, enabled, pressed) }

@Composable
private fun Choice(
    checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier, label: String?, hint: String?, description: String?, enabled: Boolean,
    role: Role, face: @Composable (pressed: Boolean) -> Unit,
) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier.toggleable(checked, source, null, enabled, role, onChange)
            .semantics { description?.let { contentDescription = it } }
            .efFocusRing(source, 2.dp).heightIn(min = 48.dp).padding(top = 12.dp, bottom = if (hint == null) 12.dp else 0.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        face(pressed)
        if (label != null) Column(Modifier.padding(top = 2.dp)) {
            Text(label, color = if (enabled) colors.text else colors.textDisabled, style = EfType.ui)
            hint?.let { Text(it, Modifier.padding(top = 4.dp), color = if (enabled) colors.textMuted else colors.textDisabled, style = EfType.caption) }
        }
    }
}

@Composable
internal fun SwitchFace(checked: Boolean, enabled: Boolean, pressed: Boolean) {
    val colors = Ef.colors
    val at by animateFloatAsState(if (checked) 1f else 0f, tween(Ef.motion.move, easing = EfMotion.EaseOut), label = "knob")
    val fill by pressColor(
        when {
            !enabled -> Color.Transparent
            checked -> if (pressed) EfFill.accentPress else EfFill.accent
            else -> if (pressed) EfFill.groovePress else EfFill.groove
        },
    )
    val ink = if (!enabled) colors.textDisabled else if (checked) EfFill.ink else EfFill.onGroove
    Box(
        Modifier.size(44.dp, 24.dp).drawBehind {
            drawRoundRect(fill, cornerRadius = CornerRadius(size.height / 2))
            if (!enabled) drawRim(colors.textDisabled, size.height / 2) else if (checked) drawRim(colors.controlRim, size.height / 2)
        },
    ) {
        Box(
            Modifier.offset { IntOffset((4.dp.toPx() + 20.dp.toPx() * at).toInt(), 4.dp.roundToPx()) }.size(16.dp)
                .background(if (checked && enabled) ink else Color.Transparent, CircleShape).efRim(ink, 100.dp, 2.dp),
            Alignment.Center,
        ) { if (checked) Icon(EfIcons.Check, null, Modifier.size(12.dp), if (enabled) EfFill.accent else ink) }
    }
}

@Composable
private fun CheckFace(checked: Boolean, enabled: Boolean, pressed: Boolean) {
    val colors = Ef.colors
    val frame = if (enabled) colors.borderControl else colors.textDisabled
    val sweep by rememberSweep(checked)
    Box(
        Modifier.size(24.dp).drawWithCache {
            val hatch = efHatch(colors.hatch)
            onDrawBehind {
                if (!enabled) drawRect(hatch) else if (pressed) drawRect(colors.textMuted.copy(alpha = .45f))
                if (enabled && sweep > 0) {
                    val edge = 3.dp.toPx()
                    val inner = size.width - 2 * edge
                    drawRoundRect(colors.selected, Offset(edge, edge), Size(inner * sweep, inner), CornerRadius(1.dp.toPx()))
                }
                drawRim(frame, 2.dp.toPx(), 2.dp)
            }
        },
        Alignment.Center,
    ) { if (checked) Icon(EfIcons.Check, null, Modifier.size(17.3.dp), if (enabled) colors.selectedText else colors.textDisabled) }
}

/** Label above, then the field, then [hint] or [error]. An error replaces the hint and is announced. */
@Composable
fun EfTextField(
    value: String, onValueChange: (String) -> Unit, label: String?, modifier: Modifier = Modifier, placeholder: String = "",
    hint: String? = null, error: String? = null, description: String? = null, icon: ImageVector? = null, prefix: String? = null,
    suffix: String? = null, clearable: Boolean = false, required: Boolean = false, enabled: Boolean = true, singleLine: Boolean = true, minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = Ef.colors
    val strings = Ef.strings
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val ink = if (enabled) colors.text else colors.textDisabled
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
        label?.let { FieldLabel(it, required) }
        BasicTextField(
            value, onValueChange,
            Modifier.fillMaxWidth().semantics {
                (description ?: label)?.let { contentDescription = it }
                error?.let { error(it) }
            },
            enabled = enabled, singleLine = singleLine, minLines = minLines, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            interactionSource = source, textStyle = EfType.body.copy(color = ink), cursorBrush = SolidColor(if (colors.dark) EfFill.accent else EfFill.ink),
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).drawWithCache {
                        val hatch = efHatch(colors.hatch)
                        val round = 4.dp.toPx()
                        val edge = if (colors.dark || !enabled) colors.border else colors.borderControl
                        onDrawBehind {
                            if (enabled) drawRoundRect(colors.surfaceInset, cornerRadius = CornerRadius(round)) else drawRect(hatch)
                            when {
                                error != null -> drawRim(colors.dangerText, round, if (focused) 2.dp else 1.dp)
                                focused -> drawRim(colors.focus, round, 2.dp)
                                else -> {
                                    drawRim(edge, round)
                                    val dp = 1.dp.toPx()
                                    if (enabled) drawRect(colors.borderControl, Offset(round / 2, size.height - dp), Size(size.width - round, dp))
                                }
                            }
                        }
                    }.padding(horizontal = 17.dp, vertical = 10.dp),
                    Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                ) {
                    val quiet = if (enabled) colors.textMuted else colors.textDisabled
                    icon?.let { Icon(it, null, Modifier.size(20.dp), quiet) }
                    prefix?.let { Text(it, color = quiet, style = EfType.ui, maxLines = 1) }
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder.isNotEmpty())
                            Text(placeholder, Modifier.clearAndSetSemantics {}, color = quiet, style = EfType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        inner()
                    }
                    suffix?.let { Text(it, color = quiet, style = EfType.ui, maxLines = 1) }
                    if (clearable && enabled && value.isNotEmpty()) Box(
                        Modifier.size(24.dp).clickable(null, null, role = Role.Button) { onValueChange("") }.semantics { contentDescription = strings.clear },
                        Alignment.Center,
                    ) { Icon(EfIcons.Close, null, Modifier.size(16.dp), quiet) }
                }
            },
        )
        FieldNote(hint, error)
    }
}

@Composable
private fun FieldLabel(text: String, required: Boolean) = Row(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(8.dp)) {
    Text(text, Modifier.alignByBaseline(), style = EfType.uiStrong)
    if (required) Text(Ef.strings.required, Modifier.alignByBaseline(), color = Ef.colors.textMuted, style = EfType.caption)
}

@Composable
private fun FieldNote(hint: String?, error: String?) {
    val colors = Ef.colors
    if (error != null) Row(Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, Arrangement.spacedBy(4.dp)) {
        Icon(EfIcons.AlertCircle, null, Modifier.size(16.dp), colors.dangerText)
        Text(error, color = colors.dangerText, style = EfType.caption)
    } else if (hint != null) Text(hint, color = colors.textMuted, style = EfType.caption)
}

/** One choice in a list: what it stands for, its name, and whatever helps to tell it apart. */
@Immutable
data class EfOption<T>(val value: T, val label: String, val icon: ImageVector? = null, val lead: String? = null, val note: String? = null, val enabled: Boolean = true)

/** One value out of a longer list. Pressing the pill opens the list as a sheet from the foot of the screen. */
@Composable
fun <T> EfSelect(
    label: String, options: List<EfOption<T>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier,
    placeholder: String = Ef.strings.choose, hint: String? = null, error: String? = null, enabled: Boolean = true, required: Boolean = false,
) {
    val colors = Ef.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val current = options.firstOrNull { it.value == selected }
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
        FieldLabel(label, required)
        Row(
            Modifier.fillMaxWidth().clickable(source, null, enabled, role = Role.DropdownList) { open = true }
                .clearAndSetSemantics { contentDescription = label; stateDescription = current?.label ?: placeholder; error?.let { error(it) } }
                .efFocusRing(source, 100.dp)
                .then(if (enabled) Modifier.efShadow(colors.shadow, 100.dp) else Modifier)
                .drawBehind {
                    if (enabled) drawRoundRect(if (pressed) EfFill.paperPress else EfFill.paper, cornerRadius = CornerRadius(size.height / 2))
                    drawRim(if (!enabled) colors.textDisabled else if (error != null) colors.dangerText else colors.controlRim, size.height / 2, if (error != null) 2.dp else 1.dp)
                }
                .heightIn(min = 48.dp).padding(horizontal = 24.dp, vertical = 4.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            val ink = if (!enabled) colors.textDisabled else if (current == null && !pressed) EfFill.inkMuted else EfFill.ink
            Text(current?.label ?: placeholder, Modifier.weight(1f), color = ink, style = EfType.ui, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Icon(EfIcons.CaretDown, null, Modifier.size(16.dp), if (enabled) EfFill.ink else colors.textDisabled)
        }
        FieldNote(hint, error)
    }
    if (open) EfChoiceSheet(label, options, selected, onSelect = { open = false; onSelect(it) }, onDismiss = { open = false })
}

/** Small pill with a value and a caret, for places that open a list of their own. */
@Composable
fun EfPill(text: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier.clickable(source, null, enabled, role = Role.DropdownList, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description; stateDescription = text }.efFocusRing(source, 100.dp),
    ) { PillFace(text, enabled, pressed) }
}

@Composable
internal fun PillFace(text: String, enabled: Boolean = true, pressed: Boolean = false) {
    val colors = Ef.colors
    val ink = if (enabled) EfFill.ink else colors.textDisabled
    Row(
        Modifier.drawBehind {
            if (enabled) drawRoundRect(if (pressed) EfFill.paperPress else EfFill.paper, cornerRadius = CornerRadius(size.height / 2))
            drawRim(if (enabled) colors.controlRim else colors.textDisabled, size.height / 2)
        }.widthIn(min = 96.dp, max = 200.dp).heightIn(min = 34.dp).padding(horizontal = 14.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f, fill = false), color = ink, style = EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.size(8.dp))
        Icon(EfIcons.CaretDown, null, Modifier.size(12.dp), ink)
    }
}

/** Number keys. Sends the digit pressed, [extra] ("," or "000") or [BACKSPACE], ready for `typeAmount`. */
@Composable
fun EfKeypad(onKey: (String) -> Unit, modifier: Modifier = Modifier, extra: String = ",", enabled: Boolean = true, keyHeight: Dp = 50.dp) {
    val back = BACKSPACE
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp)) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(extra, "0", back)).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(5.dp)) {
                row.forEach { key -> Key(key, key == extra || key == back, enabled, Modifier.weight(1f).heightIn(min = keyHeight)) { onKey(key) } }
            }
        }
    }
}

@Composable
private fun Key(key: String, quiet: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = Ef.colors
    val strings = Ef.strings
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val erase = key == BACKSPACE
    val ink = if (!enabled) colors.textDisabled else if (pressed) EfFill.ink else colors.text
    Box(
        modifier.clickable(source, null, enabled, role = Role.Button, onClick = onClick)
            .semantics { if (erase) contentDescription = strings.backspace }
            .efFocusRing(source, inside = true)
            .drawBehind {
                when {
                    pressed -> drawRect(EfFill.accent)
                    quiet || !enabled -> drawRect(colors.text.copy(alpha = .05f))
                    else -> drawRect(colors.bar)
                }
                drawRim(colors.barRim, 0f)
            },
        Alignment.Center,
    ) {
        if (erase) Icon(EfIcons.Backspace, null, Modifier.size(24.dp), ink)
        else Text(key, color = ink, style = KEY, maxLines = 1)
    }
}

private val KEY = efStyle(24, 30, FontWeight.Medium).tabular()
