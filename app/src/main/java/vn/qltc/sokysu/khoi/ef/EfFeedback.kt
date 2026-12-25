package vn.qltc.sokysu.khoi.ef

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/** What a message is about. The word is always read aloud, so colour is never the only sign. */
enum class EfMood { Info, Success, Warning, Danger }

@Composable
private fun EfMood.word() = with(Ef.strings) {
    when (this@word) { EfMood.Info -> info; EfMood.Success -> success; EfMood.Warning -> warning; EfMood.Danger -> danger }
}

private fun EfMood.icon() = when (this) {
    EfMood.Info -> EfIcons.AlertCircle; EfMood.Success -> EfIcons.CheckCircle; EfMood.Warning -> EfIcons.Warning; EfMood.Danger -> EfIcons.Ban
}

enum class EfTagTone { Neutral, Quiet, Accent, Success, Warning, Danger, Info }

/** One to three words of state stuck on something, not a button. [value] follows behind a hairline: "Tồn │ 5". */
@Composable
fun EfTag(text: String, modifier: Modifier = Modifier, tone: EfTagTone = EfTagTone.Neutral, value: String? = null, icon: ImageVector? = null, pill: Boolean = false) {
    val colors = Ef.colors
    val fill = when (tone) {
        EfTagTone.Neutral -> EfFill.grey; EfTagTone.Quiet -> colors.text.copy(alpha = .1f); EfTagTone.Accent -> EfFill.accent
        EfTagTone.Success -> EfFill.success; EfTagTone.Warning -> EfFill.warning; EfTagTone.Danger -> EfFill.danger; EfTagTone.Info -> EfFill.info
    }
    val ink = when (tone) { EfTagTone.Neutral, EfTagTone.Danger -> EfFill.white; EfTagTone.Quiet -> colors.text; else -> EfFill.ink }
    Row(
        modifier.background(fill, RoundedCornerShape(if (pill) 100.dp else 2.dp)).heightIn(min = 20.dp).padding(horizontal = if (pill) 9.dp else 5.dp)
            .semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, Modifier.size(15.dp), ink) }
        Text(text, Modifier.weight(1f, fill = false), color = ink, style = if (pill && tone == EfTagTone.Accent) EfType.uiStrong else EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis)
        value?.let {
            Spacer(Modifier.size(1.dp, 12.dp).background(ink.copy(alpha = .4f)))
            Text(it, color = ink, style = EfType.uiStrong.tabular(), maxLines = 1)
        }
    }
}

/** Stays in the page next to what it talks about, until that is settled. For the result of a tap use a toast instead. */
@Composable
fun EfAlert(
    message: String, mood: EfMood, modifier: Modifier = Modifier, title: String? = null, onClose: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = Ef.colors
    val (back, ink, tile) = when (mood) {
        EfMood.Info -> Triple(colors.infoBg, colors.infoText, EfFill.info)
        EfMood.Success -> Triple(colors.successBg, colors.successText, EfFill.success)
        EfMood.Warning -> Triple(colors.warningBg, colors.warningText, EfFill.warning)
        EfMood.Danger -> Triple(colors.dangerBg, colors.dangerText, EfFill.danger)
    }
    val word = mood.word()
    Column(
        modifier.fillMaxWidth().background(back, RoundedCornerShape(2.dp))
            .drawWithContent { drawContent(); drawCorners(ink.copy(alpha = .55f), 45.dp.toPx(), 5.dp.toPx(), 5.dp.toPx(), 3.dp.toPx()) },
    ) {
        Row(
            Modifier.height(IntrinsicSize.Min).semantics(mergeDescendants = true) {
                liveRegion = if (mood == EfMood.Danger) LiveRegionMode.Assertive else LiveRegionMode.Polite
            },
        ) {
            Box(Modifier.width(40.dp).fillMaxHeight().background(tile, RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp)).padding(top = if (title == null) 10.dp else 12.dp), Alignment.TopCenter) {
                Icon(mood.icon(), word, Modifier.size(24.dp), if (mood == EfMood.Danger) EfFill.white else EfFill.ink)
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 12.dp)) {
                title?.let { Text(it, style = EfType.body) }
                Text(message, color = if (title == null) colors.text else colors.textMuted, style = EfType.ui)
            }
            onClose?.let { EfIconButton(EfIcons.Close, Ef.strings.close, it, size = EfSize.Small) }
        }
        if (actions != null) Row(
            Modifier.fillMaxWidth().drawWithCache {
                val step = 7.dp.toPx()
                val dots = List((size.height / step).toInt() + 1) { y -> List((size.width / step).toInt() + 1) { x -> Offset(size.width - (x + .5f) * step, (y + .5f) * step) } }.flatten()
                onDrawBehind {
                    drawRect(ink.copy(alpha = .13f))
                    clipRect { drawPoints(dots, PointMode.Points, ink.copy(alpha = .45f), 2.dp.toPx(), StrokeCap.Round) }
                }
            }.padding(horizontal = 12.dp, vertical = 8.dp),
            Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically, actions,
        )
    }
}

/** Four small squares that hold a strip at its corners. */
private fun DrawScope.drawCorners(color: Color, left: Float, right: Float, edge: Float, dot: Float) {
    for (x in listOf(left, size.width - right - dot)) for (y in listOf(edge, size.height - edge - dot)) drawRect(color, Offset(x, y), Size(dot, dot))
}

/**
 * The strip a toast is drawn on. Usually shown through [EfToastHost]; on its own it is a still picture of one. [action] is a
 * word such as "Hoàn tác" with [actionIcon] in front.
 */
@Composable
fun EfToastStrip(
    message: String, modifier: Modifier = Modifier, mood: EfMood = EfMood.Info, action: String? = null, actionIcon: ImageVector? = EfIcons.Undo,
    onAction: () -> Unit = {},
) {
    val colors = EfColors.Dark
    val accent = when (mood) { EfMood.Success -> colors.successText; EfMood.Warning -> colors.warningText; else -> EfFill.white }
    val word = mood.word()
    Row(
        modifier.widthIn(max = 500.dp).heightIn(min = 28.dp)
            .then(if (mood != EfMood.Danger) Modifier.background(TOAST) else Modifier.drawWithCache {
                // A red strip that thins out at both ends. The stripes stop where it does; that saves a layer for a mask.
                val end = 32.dp.toPx().coerceAtMost(size.width / 2)
                val strip = Brush.horizontalGradient(0f to BLOCKED.copy(alpha = .2f), end / size.width to BLOCKED, 1 - end / size.width to BLOCKED, 1f to BLOCKED.copy(alpha = .2f))
                val hatch = efHatch(Color.White.copy(alpha = .1f), 2.5.dp, 1.2.dp)
                onDrawBehind {
                    drawRect(strip)
                    drawRect(hatch, Offset(end / 2, 0f), Size(size.width - end, size.height))
                }
            })
            .drawBehind { drawCorners(accent.copy(alpha = .8f), 14.dp.toPx(), 14.dp.toPx(), 5.dp.toPx(), 1.5.dp.toPx()) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f, fill = action != null).padding(start = if (action == null) 42.dp else 26.dp, end = if (action == null) 42.dp else 12.dp, top = 4.dp, bottom = 4.dp)
                .semantics(mergeDescendants = true) { liveRegion = if (mood == EfMood.Danger) LiveRegionMode.Assertive else LiveRegionMode.Polite },
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            if (mood != EfMood.Info) Icon(mood.icon(), word, Modifier.size(20.dp), if (mood == EfMood.Danger) EfFill.white else accent)
            Text(message, color = EfFill.white, style = EfType.ui, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (action == null) TextAlign.Center else TextAlign.Start)
        }
        if (action != null) {
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val ink = if (pressed) EfFill.white else EfFill.accent
            Row(
                Modifier.heightIn(min = 48.dp).clickable(source, null, role = Role.Button, onClick = onAction).efFocusRing(source, inside = true)
                    .drawBehind { drawRect(Color.White.copy(alpha = .2f), Offset(0f, size.height / 2 - 8.dp.toPx()), Size(1.dp.toPx(), 16.dp.toPx())) }
                    .padding(start = 12.dp, end = 26.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                actionIcon?.let { Icon(it, null, Modifier.size(16.dp), ink) }
                Text(action, color = ink, style = EfType.uiStrong, maxLines = 1)
            }
        }
    }
}

// The design has 62% over a blur. Without the blur what lies underneath would show through the words.
private val TOAST = Color(0xFF0E0E0E).copy(alpha = .92f)
private val BLOCKED = Color(0xFF8A3235)

/** Holds the one toast on screen; a new one takes the place of the old. */
@Stable
class EfToasts {
    internal class Item(val message: String, val mood: EfMood, val action: String?, val icon: ImageVector?, val duration: Long) {
        val answer = CompletableDeferred<Boolean>()
    }

    internal var current by mutableStateOf<Item?>(null)
        private set

    /** Shows [message] and waits until it is gone. True when [action] was pressed. */
    suspend fun show(message: String, mood: EfMood = EfMood.Info, action: String? = null, icon: ImageVector? = EfIcons.Undo, duration: Long? = null): Boolean {
        val item = Item(message, mood, action, icon, duration ?: maxOf(if (action == null) 3_000L else 6_000L, message.length * 70L))
        current?.answer?.complete(false)
        current = item
        return try { item.answer.await() } finally { if (current === item) current = null }
    }

    internal fun close(item: Item, acted: Boolean) { item.answer.complete(acted) }
}

/** Where toasts appear. Put it above everything else, for example at the foot of the screen just over [EfNavBar]. */
@Composable
fun EfToastHost(toasts: EfToasts, modifier: Modifier = Modifier) {
    val item = toasts.current ?: return
    val open = remember(item) { Animatable(0f) }
    val patience = LocalAccessibilityManager.current
    val opening = if (Ef.motion.still) 0 else 220
    LaunchedEffect(item) {
        open.animateTo(1f, tween(opening, easing = EfMotion.EaseOut))
        // People who need longer to read or reach the button get it; nobody gets less than was asked for.
        val longer = patience?.calculateRecommendedTimeoutMillis(item.duration, containsIcons = item.mood != EfMood.Info, containsText = true, containsControls = item.action != null)
        delay(maxOf(item.duration, longer ?: 0))
        toasts.close(item, acted = false)
    }
    EfToastStrip(
        item.message, modifier.drawWithContent {
            // Opens from the middle to both sides.
            val half = size.width / 2 * (.06f + .94f * open.value)
            clipRect(size.width / 2 - half, 0f, size.width / 2 + half, size.height) { this@drawWithContent.drawContent() }
        },
        item.mood, item.action, item.icon,
    ) { toasts.close(item, acted = true) }
}

enum class EfProgressTone { Plain, Accent, Success, Danger }

/** How far something with an end has come. [value] is what stands on the right, "72%" or "3/5". A null [progress] means nobody knows yet. */
@Composable
fun EfProgress(label: String, progress: Float?, modifier: Modifier = Modifier, value: String? = null, hint: String? = null, tone: EfProgressTone = EfProgressTone.Plain) {
    val colors = Ef.colors
    val still = Ef.motion.still
    val reached by animateFloatAsState(progress?.coerceIn(0f, 1f) ?: 0f, tween(Ef.motion.frame, easing = EfMotion.EaseOut), label = "progress")
    val run = if (progress != null || still) null else rememberInfiniteTransition(label = "wait").animateFloat(0f, 1f, infiniteRepeatable(tween(600, easing = LinearEasing)), label = "run")
    val fill = when (tone) { EfProgressTone.Plain -> colors.text; EfProgressTone.Accent -> EfFill.accent; EfProgressTone.Success -> colors.successText; EfProgressTone.Danger -> colors.dangerText }
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {
        progressBarRangeInfo = progress?.let { ProgressBarRangeInfo(it.coerceIn(0f, 1f), 0f..1f) } ?: ProgressBarRangeInfo.Indeterminate
    }) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), Arrangement.spacedBy(12.dp)) {
            Text(label, Modifier.weight(1f), style = EfType.ui)
            value?.let { Text(it, style = EfType.ui.tabular(), maxLines = 1) }
        }
        Spacer(Modifier.fillMaxWidth().height(7.dp).drawWithCache {
            val dp = 1.dp.toPx()
            val stripes = efHatch(fill, 8.dp, 3.dp)
            val step = 8.dp.toPx() * 1.4142f
            onDrawBehind {
                if (progress == null) return@onDrawBehind clipRect {
                    drawRect(colors.track)
                    val shift = step * (run?.value ?: 0f)
                    drawContext.canvas.save()
                    drawContext.canvas.translate(shift - step, 0f)
                    drawRect(stripes, size = Size(size.width + step, size.height))
                    drawContext.canvas.restore()
                }
                drawRect(colors.track, Offset(0f, 1.5f * dp), Size(size.width, 4 * dp))
                val width = size.width * reached
                if (width > 0) {
                    if (tone == EfProgressTone.Accent) drawRect(colors.controlRim, Offset(-dp, -dp), Size(width + 2 * dp, size.height + 2 * dp))
                    drawRect(fill, size = Size(maxOf(width, 3 * dp), size.height))
                }
            }
        })
        hint?.let { Text(it, Modifier.padding(top = 4.dp), color = if (tone == EfProgressTone.Danger) colors.dangerText else colors.textMuted, style = EfType.caption) }
    }
}

/** Waiting for a whole screen or a file: "// label (40%)" over a bracketed line, with a turning mark. */
@Composable
fun EfLoading(label: String, modifier: Modifier = Modifier, progress: Float? = null) {
    val colors = Ef.colors
    val still = Ef.motion.still
    val turn = if (still) null else rememberInfiniteTransition(label = "loading").animateFloat(0f, 360f, infiniteRepeatable(tween(1_100, easing = LinearEasing)), label = "turn")
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {
        progressBarRangeInfo = progress?.let { ProgressBarRangeInfo(it.coerceIn(0f, 1f), 0f..1f) } ?: ProgressBarRangeInfo.Indeterminate
    }) {
        Text(
            "// $label" + (progress?.let { "  (${(it * 100).roundToInt()}%)" } ?: ""), Modifier.fillMaxWidth().padding(end = 48.dp, bottom = 4.dp),
            style = EfType.ui.tabular(), textAlign = TextAlign.Center,
        )
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f).height(9.dp).drawWithCache {
                val dp = 1.dp.toPx()
                val rail = efHatch(colors.track, 3.6.dp, 1.4.dp)
                val inner = size.width - 12 * dp
                onDrawBehind {
                    drawRect(rail, Offset(6 * dp, 3 * dp), Size(inner, 3 * dp))
                    drawRect(colors.text, Offset(6 * dp, 3 * dp), Size(inner * (progress ?: 0f).coerceIn(0f, 1f), 3 * dp))
                    for (right in listOf(false, true)) {
                        val x = if (right) size.width - dp else 0f
                        val arm = if (right) size.width - 3 * dp else 0f
                        drawRect(colors.borderControl, Offset(x, 0f), Size(dp, size.height))
                        drawRect(colors.borderControl, Offset(arm, 0f), Size(3 * dp, dp))
                        drawRect(colors.borderControl, Offset(arm, size.height - dp), Size(3 * dp, dp))
                    }
                }
            })
            Spacer(Modifier.size(24.dp).graphicsLayer { rotationZ = turn?.value ?: 0f }.drawBehind {
                val ring = 6.75.dp.toPx()
                val edge = ring / 2
                drawArc(
                    Brush.sweepGradient(0f to colors.text, .5f to colors.text.copy(alpha = 0f), .5f to colors.text.copy(alpha = 0f), 1f to colors.text),
                    180f, 180f, false, Offset(edge, edge), Size(size.width - ring, size.height - ring), style = Stroke(ring),
                )
            })
        }
    }
}

/** Stands where a list would be: what is missing, why or what next, and one button. [icon] lies large and faint behind it. */
@Composable
fun EfEmpty(
    title: String, modifier: Modifier = Modifier, hint: String? = null, icon: ImageVector? = null, action: String? = null,
    actionIcon: ImageVector? = null, onAction: () -> Unit = {},
) = Notice(title, modifier, hint, icon, action, actionIcon, onAction, signs = true)

/** The same for a place that is not empty but waiting, so without the signs for "nothing here" beside the title. */
@Composable
fun EfWaiting(
    title: String, modifier: Modifier = Modifier, hint: String? = null, icon: ImageVector? = null, action: String? = null,
    actionIcon: ImageVector? = null, onAction: () -> Unit = {},
) = Notice(title, modifier, hint, icon, action, actionIcon, onAction, signs = false)

@Composable
private fun Notice(
    title: String, modifier: Modifier, hint: String?, icon: ImageVector?, action: String?, actionIcon: ImageVector?, onAction: () -> Unit, signs: Boolean,
) {
    val colors = Ef.colors
    Box(modifier.fillMaxWidth().heightIn(min = 200.dp), Alignment.Center) {
        icon?.let { Icon(it, null, Modifier.size(200.dp), colors.text.copy(alpha = .06f)) }
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
            Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
        ) {
            EmptyTitle(title, signs = signs)
            hint?.let { Text(it, Modifier.widthIn(max = 352.dp), color = colors.textMuted, style = EfType.ui, textAlign = TextAlign.Center) }
            action?.let { EfButton(it, onAction, Modifier.padding(top = 12.dp), actionIcon, EfTone.Secondary) }
        }
    }
}

/** The same in one line, inside a tab or under a filter. */
@Composable
fun EfEmptyLine(title: String, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).padding(8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
) {
    EmptyDash(Modifier.weight(1f, fill = false).width(70.dp))
    EmptyTitle(title, underline = false)
    EmptyDash(Modifier.weight(1f, fill = false).width(70.dp))
}

@Composable
private fun EmptyDash(modifier: Modifier) {
    val ink = Ef.colors.text.copy(alpha = .55f)
    Spacer(modifier.height(4.dp).drawWithCache {
        val hatch = efHatch(ink, 2.6.dp, .8.dp)
        val dp = 1.dp.toPx()
        onDrawBehind {
            // Two stumps beside a long title would look like dirt.
            if (size.width < 30 * dp) return@onDrawBehind
            drawRect(ink, Offset(0f, 1.5f * dp), Size(5 * dp, dp))
            drawRect(ink, Offset(size.width - 5 * dp, 1.5f * dp), Size(5 * dp, dp))
            drawRect(hatch, Offset(9 * dp, 0f), Size(size.width - 18 * dp, size.height))
        }
    })
}

@Composable
private fun EmptyTitle(title: String, modifier: Modifier = Modifier, underline: Boolean = true, signs: Boolean = true) {
    val colors = Ef.colors
    Row(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        if (signs) Icon(EfIcons.Empty, null, Modifier.size(20.dp), colors.text)
        Text(
            title, Modifier.weight(1f, fill = false).drawBehind {
                if (underline) drawRect(colors.borderControl, Offset(size.width * .06f, size.height - 2.dp.toPx()), Size(size.width * .92f, 2.dp.toPx()))
            }.padding(bottom = if (underline) 4.dp else 0.dp),
            style = EfType.body, textAlign = TextAlign.Center,
        )
        if (signs) Icon(EfIcons.Empty, null, Modifier.size(20.dp), colors.text)
    }
}
