package vn.qltc.sokysu.khoi.ef

import android.graphics.Matrix
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/**
 * Page background with contour lines and a soft light in the upper corner, [content] above it and [bottomBar] at the foot.
 * Insets are the caller's: pad the content for the status bar; [EfNavBar] and [EfFooter] pad themselves for the gesture bar.
 */
@Composable
fun EfScreen(modifier: Modifier = Modifier, bottomBar: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().efPage()) {
        Column(Modifier.weight(1f).fillMaxWidth(), content = content)
        bottomBar()
    }
}

/** The page itself, for screens that arrange their parts in some other way. */
@Composable
fun Modifier.efPage(): Modifier {
    val colors = Ef.colors
    return background(colors.canvas).drawWithCache {
        val light = pageLight(size, if (colors.dark) colors.text.copy(alpha = .13f) else Color(0xFFF6F4F4))
        val from = size.height * if (colors.dark) .55f else .6f
        val shade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (colors.dark) .28f else .07f)), from, size.height)
        onDrawBehind {
            drawRect(light, size = Size(size.width, size.height * .42f))
            drawRect(shade, Offset(0f, from), Size(size.width, size.height - from))
        }
    }.then(pageLines(colors.contourInk))
}

private fun pageLines(ink: Color) = Modifier.drawWithCache {
    val image = contourImage(Size(size.width, minOf(300.dp.toPx(), size.height)), 340.dp.toPx(), 1f, 0f, PAGE_FADE)
    val tint = ColorFilter.tint(ink)
    onDrawBehind { image?.let { drawImage(it, colorFilter = tint) } }
}

private val PAGE_FADE = EfFade(200f, 0f to 1f, .62f to 0f)

private fun pageLight(size: Size, color: Color): Brush {
    val center = Offset(size.width * .9f, 0f)
    val shader = RadialGradientShader(center, size.width * .9f, listOf(color, color.copy(alpha = 0f)))
    // An ellipse 90% of the width by 42% of the height.
    shader.setLocalMatrix(Matrix().apply { setScale(1f, size.height * .42f / (size.width * .9f)) })
    return ShaderBrush(shader)
}

/**
 * Screen name after "//", over a rule that breaks at the end. Buttons go in [leading] and [actions] as [EfHeaderButton].
 * An [EfTabRail] hangs right under the rule: set [below] to 3 dp for it.
 */
@Composable
fun EfHeader(
    title: String, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null, below: Dp = 14.dp, actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = Ef.colors
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = below).heightIn(min = 52.dp).drawBehind {
            val dp = 1.dp.toPx()
            val ink = colors.text.copy(alpha = .55f)
            val top = size.height - 4 * dp
            drawRect(ink, Offset(0f, top), Size(64 * dp, 3 * dp))
            drawRect(ink, Offset(68 * dp, top + dp), Size(size.width - 108 * dp, dp))
            drawBreak(ink, size.width, top, 34.dp, 3.dp)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 48 dp targets around 22 dp icons: pulled out so the icons, not the targets, line up with the margins.
        if (leading != null) Box(Modifier.offset(x = (-6).dp)) { leading() }
        EfSlashTitle(title, Modifier.weight(1f).offset(x = if (leading == null) 0.dp else (-4).dp), barcode = true)
        Row(Modifier.offset(x = 6.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
internal fun EfSlashTitle(title: String, modifier: Modifier = Modifier, barcode: Boolean = false) {
    val color = LocalContentColor.current
    // Larger text needs the room between the name and the rule.
    val coded = barcode && LocalDensity.current.fontScale <= 1.1f
    Row(
        modifier.clearAndSetSemantics { contentDescription = title; heading() }
            .drawBehind { if (coded) drawBarcode(color.copy(alpha = .3f), Offset(29.5.dp.toPx(), size.height / 2 + 15.5.dp.toPx()), 6.dp.toPx()) },
    ) {
        Text("//", Modifier.padding(end = 8.dp), style = EfType.screen.copy(letterSpacing = .08.em), maxLines = 1)
        EfFitText(title.uppercase(), color, style = EfType.screen, least = EfType.section, align = TextAlign.Start)
    }
}

/** Icon in a header. While [busy] it turns, for a sync button. */
@Composable
fun EfHeaderButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, busy: Boolean = false) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = LocalContentColor.current
    Box(
        modifier.size(EfSpace.touch).clickable(source, null, role = Role.Button, onClick = onClick).semantics { contentDescription = label }
            .efFocusRing(source, 100.dp, inside = true)
            .drawBehind { if (pressed) drawCircle(ink.copy(alpha = .24f), 18.dp.toPx()) },
        Alignment.Center,
    ) { Glyph(icon, 22.dp, ink, busy) }
}

/**
 * Name of a section: yellow tick, name, a rule that breaks at the end. [count] follows the name; [action] stands at the far
 * end and is a button when [onAction] is set. Its own margins are 22 dp above and 10 dp below, as everywhere in the kit.
 */
@Composable
fun EfSection(
    title: String, modifier: Modifier = Modifier, count: String? = null, action: String? = null, actionIcon: ImageVector? = null,
    onAction: (() -> Unit)? = null, above: Dp = 22.dp,
) {
    val colors = Ef.colors
    // The name takes what it needs, the rule what is left; a long name is cut before it pushes the action out.
    TitleRow(modifier.fillMaxWidth().padding(top = above, bottom = 10.dp).heightIn(min = 24.dp)) {
        Row(Modifier, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Spacer(Modifier.size(4.dp, 16.dp).drawBehind {
                val dp = 1.dp.toPx()
                drawRect(colors.controlRim, Offset(-dp, -dp), Size(size.width + 2 * dp, size.height + 2 * dp))
                drawRect(EfFill.accent)
            })
            Text(title, Modifier.weight(1f, fill = false).semantics { heading() }, style = EfType.section, maxLines = 1, overflow = TextOverflow.Ellipsis)
            count?.let { Text(it, color = colors.textMuted, style = EfType.ui.tabular(), maxLines = 1) }
        }
        EfRule()
        if (action != null || actionIcon != null) {
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            Row(
                (if (onAction == null) Modifier else REACH.clickable(source, null, role = Role.Button, onClick = onAction)).efFocusRing(source)
                    .padding(top = if (onAction == null) 0.dp else 6.dp, bottom = if (onAction == null) 0.dp else 2.dp),
                Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
            ) {
                val ink = if (pressed) colors.text else colors.textMuted
                actionIcon?.let { Glyph(it, 14.dp, ink, false) }
                action?.let { Text(it, color = ink, style = EfType.ui.tabular(), maxLines = 1) }
            }
        }
    }
}

/** Takes 4 dp from the empty space above, so that a full 48 dp can be pressed although a bar starts 10 dp below. */
private val REACH = Modifier.layout { measurable, constraints ->
    val box = measurable.measure(constraints)
    val up = 4.dp.roundToPx()
    layout(box.width, box.height - up) { box.place(0, -up) }
}

/** Name, rule and an optional action, in that order. */
@Composable
private fun TitleRow(modifier: Modifier, content: @Composable () -> Unit) = Layout(content, modifier) { measurables, constraints ->
    val gap = 10.dp.roundToPx()
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    val action = measurables.getOrNull(2)?.measure(loose)
    val end = action?.let { it.width + gap } ?: 0
    val name = measurables[0].measure(loose.copy(maxWidth = (constraints.maxWidth - end).coerceAtLeast(0)))
    val rule = measurables[1].measure(Constraints.fixedWidth((constraints.maxWidth - end - name.width - gap).coerceAtLeast(0)))
    val height = maxOf(constraints.minHeight, name.height, action?.height ?: 0)
    layout(constraints.maxWidth, height) {
        name.placeRelative(0, (height - name.height) / 2)
        rule.placeRelative(name.width + gap, (height - rule.height) / 2)
        action?.placeRelative(constraints.maxWidth - action.width, (height - action.height) / 2)
    }
}

/** Hairline that ends in short dashes. */
@Composable
fun EfRule(modifier: Modifier = Modifier) {
    val ink = Ef.colors.borderControl
    Spacer(modifier.fillMaxWidth().height(3.dp).drawBehind {
        val dp = 1.dp.toPx()
        if (size.width < 30 * dp) return@drawBehind
        drawRect(ink, Offset(0f, dp), Size(size.width - 26 * dp, dp))
        drawBreak(ink, size.width, 0f, 22.dp, 3.dp)
    })
}

/** Dark strip at the foot of a screen for its main button; put `Modifier.weight(1f)` on the buttons inside. */
@Composable
fun EfFooter(modifier: Modifier = Modifier, insets: WindowInsets = WindowInsets.navigationBars, content: @Composable RowScope.() -> Unit) {
    // Always dark, on both surfaces.
    EfSurface(dark = true) {
        Row(
            modifier.fillMaxWidth().background(EfFill.band).efHatch(Color.White.copy(alpha = .05f), 4.dp)
                .windowInsetsPadding(insets).padding(horizontal = 16.dp, vertical = 12.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically, content,
        )
    }
}
