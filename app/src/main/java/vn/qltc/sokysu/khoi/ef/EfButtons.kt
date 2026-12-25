package vn.qltc.sokysu.khoi.ef

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Yellow for the one main command of a group, paper for ordinary ones, grey for "later" and "cancel", red for what cannot be undone. */
enum class EfTone { Primary, Secondary, Tertiary, Danger }

/** 36, 44 and 48 dp tall. The touch target is never below 48 dp. */
enum class EfSize { Small, Medium, Large }

private class ToneColors(val fill: Color, val press: Color, val ink: Color, val inkPress: Color = ink)

private fun EfTone.colors() = when (this) {
    EfTone.Primary -> ToneColors(EfFill.accent, EfFill.accentPress, EfFill.ink)
    EfTone.Secondary -> ToneColors(EfFill.paper, EfFill.paperPress, EfFill.ink)
    EfTone.Tertiary -> ToneColors(EfFill.grey, EfFill.greyPress, EfFill.white)
    EfTone.Danger -> ToneColors(EfFill.danger, EfFill.dangerPress, EfFill.white)
}

/**
 * Pill button: hairline on the left, label, icon in a disc on the right. Pass `Modifier.fillMaxWidth()` to fill a row.
 * Disabled it is an empty outline; while [busy] the icon turns and presses are ignored.
 */
@Composable
fun EfButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, tone: EfTone = EfTone.Primary,
    size: EfSize = EfSize.Medium, enabled: Boolean = true, busy: Boolean = false, line: Boolean = true,
) {
    val colors = Ef.colors
    val strings = Ef.strings
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val set = tone.colors()
    val fill by pressColor(if (pressed) set.press else set.fill)
    val ink = if (!enabled) colors.textDisabled else if (pressed) set.inkPress else set.ink
    val ring = if (tone == EfTone.Secondary) EfFill.ink else colors.fillRing
    val height = when (size) { EfSize.Small -> 36.dp; EfSize.Medium -> 44.dp; EfSize.Large -> 48.dp }
    val disc = when (size) { EfSize.Small -> 20.dp; EfSize.Medium -> 24.dp; EfSize.Large -> 26.dp }
    val glyph = if (busy) EfIcons.Refresh else icon
    val start = when (size) { EfSize.Small -> 12.dp; EfSize.Medium -> 16.dp; EfSize.Large -> 24.dp }
    val end = if (glyph == null) start else when (size) { EfSize.Small -> 8.dp; EfSize.Medium -> 12.dp; EfSize.Large -> 14.dp }
    val gap = if (size == EfSize.Small) 8.dp else 12.dp
    val least = when (size) { EfSize.Small -> 64.dp; EfSize.Medium -> 80.dp; EfSize.Large -> 96.dp }
    val ruled = line && size != EfSize.Small
    Layout(
        content = {
            Text(
                label, color = ink, style = EfType.uiStrong, maxLines = 2, overflow = TextOverflow.Ellipsis,
                textAlign = if (glyph == null && !ruled) TextAlign.Center else TextAlign.End,
            )
            if (glyph != null) Box(
                Modifier.size(disc).background(if (enabled) ink else Color.Transparent, CircleShape), Alignment.Center,
            ) { Glyph(glyph, disc * .74f, if (enabled) fill else ink, busy) }
            if (ruled) Spacer(Modifier.drawBehind {
                val dot = 2.5.dp.toPx()
                val left = minOf(8.dp.toPx(), this.size.width * .12f)
                val right = this.size.width - minOf(10.dp.toPx(), this.size.width * .16f)
                if (right - left <= 12.dp.toPx()) return@drawBehind
                val tint = ink.copy(alpha = .45f)
                val y = this.size.height / 2
                drawCircle(tint, 1.4.dp.toPx(), Offset(left + dot, y))
                drawCircle(tint, 1.4.dp.toPx(), Offset(right - dot, y))
                drawLine(tint, Offset(left + dot, y), Offset(right - dot, y), 1.dp.toPx())
            })
        },
        modifier = modifier
            .clickable(source, null, enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .semantics { if (busy) stateDescription = strings.busy }
            .efFocusRing(source, 100.dp)
            .then(
                if (!enabled) Modifier.efRim(colors.textDisabled, 100.dp)
                else Modifier.efShadow(colors.shadow, 100.dp)
                    .drawBehind {
                        val round = CornerRadius(this.size.height / 2)
                        drawRoundRect(fill, cornerRadius = round)
                        drawRim(ring, this.size.height / 2, inset = 2.dp.toPx())
                    }
                    .efContour(ink.copy(alpha = .2f), 152.dp, .3f, .4f, BUTTON_FADE, inset = 3.dp, corner = 100.dp),
            ),
    ) { measurables, constraints ->
        val text = measurables[0]
        val dial = measurables.getOrNull(1).takeIf { glyph != null }?.measure(Constraints())
        val rule = measurables.lastOrNull().takeIf { ruled }
        val tail = (dial?.let { it.width + gap.roundToPx() } ?: 0) + end.roundToPx()
        val head = start.roundToPx()
        val between = gap.roundToPx()
        val room = if (constraints.hasBoundedWidth) (constraints.maxWidth - head - tail).coerceAtLeast(0) else Constraints.Infinity
        val words = text.measure(Constraints(maxWidth = room))
        val natural = head + tail + words.width + if (rule == null) 0 else 28.dp.roundToPx() + between
        val width = natural.coerceAtLeast(least.roundToPx()).coerceIn(constraints.minWidth, constraints.maxWidth)
        val tall = maxOf(height.roundToPx(), words.height + 8.dp.roundToPx(), constraints.minHeight)
        val spare = width - head - tail - words.width - between
        val hairline = rule?.takeIf { spare > 0 }?.measure(Constraints.fixed(spare.coerceAtMost(108.dp.roundToPx()), 5.dp.roundToPx()))
        layout(width, tall) {
            hairline?.placeRelative(head, (tall - hairline.height) / 2)
            val x = if (glyph == null && !ruled) (width - words.width) / 2 else width - tail - words.width
            words.placeRelative(x, (tall - words.height) / 2)
            dial?.placeRelative(width - end.roundToPx() - dial.width, (tall - dial.height) / 2)
        }
    }
}

private val BUTTON_FADE = EfFade(90f, .4f to 0f, .8f to 1f)

enum class EfIconTone { Primary, Secondary, Tertiary, Outline, Ghost }

/** Round button with an icon only. [label] is its spoken name. Takes 48 dp of room whatever the size of the disc. */
@Composable
fun EfIconButton(
    icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tone: EfIconTone = EfIconTone.Ghost,
    size: EfSize = EfSize.Medium, enabled: Boolean = true,
) {
    val colors = Ef.colors
    val here = LocalContentColor.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val quiet = here.copy(alpha = if (pressed) .24f else 0f)
    val fill by pressColor(
        when (tone) {
            EfIconTone.Primary -> if (pressed) EfFill.accentPress else EfFill.accent
            EfIconTone.Secondary -> if (pressed) EfFill.paperPress else EfFill.paper
            EfIconTone.Tertiary -> if (pressed) EfFill.greyPress else EfFill.grey
            EfIconTone.Outline, EfIconTone.Ghost -> quiet
        },
    )
    val ink = if (!enabled) colors.textDisabled else when (tone) {
        EfIconTone.Primary, EfIconTone.Secondary -> EfFill.ink
        EfIconTone.Tertiary -> EfFill.white
        EfIconTone.Outline, EfIconTone.Ghost -> here
    }
    val rim = if (!enabled) (if (tone == EfIconTone.Ghost) Color.Transparent else colors.textDisabled) else when (tone) {
        EfIconTone.Outline -> here
        EfIconTone.Secondary -> colors.controlRim
        else -> Color.Transparent
    }
    val disc = when (size) { EfSize.Small -> 36.dp; EfSize.Medium -> 44.dp; EfSize.Large -> 48.dp }
    val glyph = when (size) { EfSize.Small -> 20.dp; EfSize.Medium -> 24.dp; EfSize.Large -> 28.dp }
    Box(
        modifier.size(EfSpace.touch).clickable(source, null, enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        Alignment.Center,
    ) {
        Box(
            Modifier.size(disc).efFocusRing(source, 100.dp).background(if (enabled) fill else Color.Transparent, CircleShape)
                .efRim(rim, 100.dp, if (enabled) 2.dp else 1.dp),
            Alignment.Center,
        ) { Icon(icon, null, Modifier.size(glyph), ink) }
    }
}

/** An icon that turns while something is under way, or stands still when the system has animations off. */
@Composable
internal fun Glyph(icon: ImageVector, size: Dp, tint: Color, turning: Boolean) {
    val still = Ef.motion.still
    if (!turning || still) return Icon(icon, null, Modifier.size(size), tint)
    val turn by rememberInfiniteTransition(label = "busy").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn")
    Icon(icon, null, Modifier.size(size).graphicsLayer { rotationZ = turn }, tint)
}

/** Colour changes on press take 80 ms; shapes never move. */
@Composable
internal fun pressColor(target: Color) = animateColorAsState(target, tween(Ef.motion.press), label = "press")

/** Double outline around the element that has keyboard focus. Touch never shows it. */
@Composable
internal fun Modifier.efFocusRing(source: InteractionSource, corner: Dp = 0.dp, inside: Boolean = false): Modifier {
    val focused by source.collectIsFocusedAsState()
    val color = Ef.colors.focus
    return if (!focused) this else drawWithContent {
        drawContent()
        val out = if (inside) -3.dp.toPx() else 3.dp.toPx()
        val radius = (minOf(corner.toPx(), size.minDimension / 2) + out).coerceAtLeast(0f)
        drawRoundRect(color, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), CornerRadius(radius), Stroke(2.dp.toPx()))
    }
}
