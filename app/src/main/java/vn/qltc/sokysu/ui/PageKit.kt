package vn.qltc.sokysu.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.qltc.sokysu.data.WalletCard

/** Side margin of every page. */
val PAGE_SIDE = 16.dp
/** The head of a page, without the gold rule under it. */
val HEAD_HEIGHT = 58.dp

/**
 * The name of the page with what can be done on it. Pages of a tab show the compass, everything opened from them a way [back].
 * The head moves with its page, so a name never stands over somebody else's figures.
 */
@Composable
fun PageHead(title: String, back: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) = Column {
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(InkDeep.copy(alpha = .95f), Ink.copy(alpha = .72f))))
            .padding(start = if (back == null) PAGE_SIDE else 8.dp, end = 8.dp).height(HEAD_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) IconAction("back", s.back, onClick = back)
        else {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                BrassCompassTicks(Antique, radiusFactor = .48f, tickCount = 12, modifier = Modifier.matchParentSize())
                Sigil("dashboard", AntiqueBright, Modifier.size(16.dp))
            }
            Spacer(Modifier.width(9.dp))
        }
        FitTitle(title, Modifier.weight(1f).padding(start = 2.dp, end = 6.dp))
        actions()
    }
    HeaderRule()
}

/** One line that shrinks before it is cut. */
@Composable
fun FitTitle(title: String, modifier: Modifier = Modifier, size: Int = 25) = BoxWithConstraints(modifier) {
    val measurer = rememberTextMeasurer(4)
    val style = TextStyle(color = Paper, fontFamily = headingFont, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, fontFeatureSettings = "lnum")
    val wide = with(LocalDensity.current) { measurer.measure(title, style, softWrap = false, maxLines = 1).size.width.toDp() }
    // The head has one height, so past a point larger text only takes room from the name.
    val fit = (maxWidth / wide.coerceAtLeast(1.dp) * .98f).coerceIn(.62f, 1f).coerceAtMost(1.25f / LocalDensity.current.fontScale)
    Text(title, Modifier.semantics { heading() }, style = style.copy(fontSize = (size * fit).sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun HeaderRule() = Canvas(Modifier.fillMaxWidth().height(5.dp)) {
    val y = size.height / 2f
    drawLine(
        Brush.horizontalGradient(listOf(Color.Transparent, Carmine.copy(alpha = .7f), AntiqueBright.copy(alpha = .92f), Carmine.copy(alpha = .7f), Color.Transparent)),
        Offset(0f, y), Offset(size.width, y), 1.1.dp.toPx(),
    )
    drawDiamond(Offset(size.width / 2f, y), 2.7.dp.toPx(), AntiqueBright)
}

/** A dot at the corner says there is news behind it ([mark]); while [busy] the sign turns. */
@Composable
fun IconAction(icon: String, label: String, mark: Boolean = false, busy: Boolean = false, onClick: () -> Unit) {
    val turn = if (!busy) null else rememberInfiniteTransition("busy").animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), "busy")
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { contentDescription = label }
            .tactileClickable(role = Role.Button, pressedScale = .88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(34.dp).background(PanelRaised, DiamondShape()).border(1.dp, Antique.copy(alpha = if (mark) .95f else .55f), DiamondShape())
                .drawWithContent { drawContent(); if (mark) drawMark() },
            contentAlignment = Alignment.Center,
        ) { Sigil(icon, AntiqueBright, Modifier.size(16.dp).graphicsLayer { rotationZ = turn?.value ?: 0f }) }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMark() {
    val at = Offset(size.width * .82f, size.height * .2f)
    drawDiamond(at, 6.5.dp.toPx(), InkDeep)
    drawDiamond(at, 4.8.dp.toPx(), CarmineBright)
}

@Composable
fun PageList(modifier: Modifier = Modifier, state: LazyListState = rememberLazyListState(), space: Dp = 14.dp, content: LazyListScope.() -> Unit) = LazyColumn(
    modifier = modifier.fillMaxSize(), state = state, verticalArrangement = Arrangement.spacedBy(space),
    contentPadding = PaddingValues(start = PAGE_SIDE, end = PAGE_SIDE, top = 14.dp, bottom = 30.dp), content = content,
)

/** Tabs inside a page: names over a gold thread, with a seal that slides to the chosen one. Names shrink together before one is cut. */
@Composable
fun Folio(names: List<String>, selected: Int, modifier: Modifier = Modifier, select: (Int) -> Unit) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val measurer = rememberTextMeasurer(8)
    val density = LocalDensity.current
    val style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)
    val side = 9.dp
    val words = remember(names, density) { names.map { with(density) { measurer.measure(it, style, softWrap = false).size.width.toDp().value } } }
    val fit = ((maxWidth - side * 2 * names.size).value / words.sum() * .985f).coerceIn(.6f, 1f)
    // Every tab takes what its name needs, and the rest is shared out evenly.
    val spare = (maxWidth.value - words.sumOf { it * fit.toDouble() }.toFloat()) / names.size
    val widths = words.map { it * fit + spare }
    val place by animateFloatAsState(selected.toFloat(), tween(300, easing = FastOutSlowInEasing), label = "Folio")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectableGroup().drawBehind {
            val from = place.toInt().coerceIn(widths.indices)
            val to = (from + 1).coerceAtMost(widths.lastIndex)
            val part = place - from
            fun start(index: Int) = widths.take(index).sum()
            val x = (start(from) + (start(to) - start(from)) * part).dp.toPx()
            val wide = (widths[from] + (widths[to] - widths[from]) * part).dp.toPx()
            val y = size.height - 3.dp.toPx()
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Carmine.copy(alpha = .30f)), 0f, y), Offset(x, 0f), Size(wide, y))
            drawLine(OutlineInk, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            drawLine(Brush.horizontalGradient(listOf(CarmineBright, AntiqueBright, CarmineBright), x, x + wide), Offset(x, y), Offset(x + wide, y), 2.dp.toPx())
            drawDiamond(Offset(x + wide / 2, y), 3.2.dp.toPx(), AntiqueBright)
        },
    ) {
        names.forEachIndexed { index, name ->
            Box(Modifier.width(widths[index].dp).heightIn(min = 48.dp).selectable(index == selected, role = Role.Tab) { select(index) }, Alignment.Center) {
                Text(name, color = if (index == selected) Paper else Muted, style = style, fontSize = style.fontSize * fit, maxLines = 1, softWrap = false)
            }
        }
    }
}

/**
 * One thing on one line, to be opened: a sign or a [lead] at the front, the name with a quiet [note] under it, an amount and what a
 * press does. [bright] is the one line of a list that matters now.
 */
@Composable
fun Bar(
    title: String, modifier: Modifier = Modifier, icon: String? = null, lead: String? = null, note: String? = null, amount: String? = null,
    tint: Color = Antique, ink: Color = Paper, tail: String? = null, bright: Boolean = false, dim: Boolean = false, onClick: (() -> Unit)? = null,
) {
    val shape = Cut(9f)
    Row(
        modifier.fillMaxWidth().then(if (onClick == null) Modifier.semantics(mergeDescendants = true) {} else Modifier.tactileClickable(pressedScale = .98f, onClick = onClick))
            .background(if (bright) Brush.horizontalGradient(listOf(Carmine.copy(alpha = .42f), PanelRaised)) else Brush.horizontalGradient(listOf(PanelRaised.copy(alpha = .92f), Panel)), shape)
            .border(if (bright) 1.3.dp else .9.dp, if (bright) AntiqueBright.copy(alpha = .8f) else OutlineInk, shape)
            .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 7.dp),
        Arrangement.spacedBy(11.dp), Alignment.CenterVertically,
    ) {
        if (icon != null) Sigil(icon, if (dim) Muted else tint, Modifier.size(20.dp))
        if (lead != null) Text(lead, Modifier.sizeIn(minWidth = 36.dp), color = tint, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Text(title, color = if (dim) Muted else Paper, fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!note.isNullOrEmpty()) Text(note, color = Muted, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
        if (amount != null) Text(amount, color = if (dim) Muted else ink, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        if (tail != null) Sigil(tail, Muted, Modifier.size(13.dp))
    }
}

/** A choice of the user that stays in force until it is pressed away. */
@Composable
fun Chip(text: String, clear: () -> Unit) {
    val s = LocalStrings.current
    Row(
        Modifier.heightIn(min = 48.dp).tactileClickable(pressedScale = .95f, onClick = clear).semantics { stateDescription = s.pick("Bấm để bỏ", "Press to clear") }
            .padding(vertical = 6.dp).background(Carmine.copy(alpha = .28f), Cut(7f)).border(1.dp, AntiqueBright.copy(alpha = .6f), Cut(7f)).padding(horizontal = 11.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f, fill = false), color = Paper, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Sigil("close", AntiqueBright, Modifier.size(10.dp))
    }
}

/** What is meant by the words on a page, for whoever asks. */
@Composable
fun Explained(title: String, parts: List<Pair<String?, String>>, close: () -> Unit) = Leaflet(title, close) {
    parts.forEach { (name, text) ->
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (name != null) Text(name, color = AntiqueBright, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(text, color = Paper.copy(alpha = .9f), fontSize = 14.5.sp, lineHeight = 21.sp)
        }
    }
}

/** Asks once more before something that cannot be taken back lightly. */
@Composable
fun Confirm(title: String, text: String, yes: String, no: () -> Unit, danger: Boolean = false, act: () -> Unit) {
    val s = LocalStrings.current
    Leaflet(title, no, foot = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Action(s.cancel, Modifier.weight(1f), primary = false, onClick = no)
            if (danger) DangerAction(yes, Modifier.weight(1f), act) else Action(yes, Modifier.weight(1f), onClick = act)
        }
    }) { Text(text, color = Paper.copy(alpha = .9f), fontSize = 15.sp, lineHeight = 22.sp) }
}

@Composable
fun DangerAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 48.dp).tactileClickable(onClick = onClick).background(Brush.verticalGradient(listOf(CarmineBright, CarmineDeep)), Cut(8f))
        .border(1.dp, Rose.copy(alpha = .8f), Cut(8f)).padding(horizontal = 14.dp, vertical = 10.dp),
    Alignment.Center,
) { Text(text, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }

/** A task with the whole screen to itself: its name and a way out above, what it is about in the middle, the next step at the foot. */
@Composable
fun TaskPage(
    title: String, work: FormWork, close: () -> Unit, actions: @Composable RowScope.() -> Unit = {}, foot: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val s = LocalStrings.current
    val leave = { if (!work.busy) close() }
    Overlay(leave) {
        Row(Modifier.fillMaxWidth().height(HEAD_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
            IconAction("close", s.close, onClick = leave)
            FitTitle(title, Modifier.weight(1f).padding(horizontal = 6.dp), 23)
            actions()
        }
        HeaderRule()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 14.dp), Arrangement.spacedBy(12.dp), content = content)
        if (work.busy || work.error.isNotBlank()) Text(
            if (work.busy) s.saving else work.error, Modifier.padding(vertical = 8.dp), color = if (work.busy) JadeBright else Rose, fontWeight = FontWeight.SemiBold,
        )
        foot?.let { Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp), content = it) }
    }
}

/** How full something is, with the figures at both ends. */
internal fun startingShare(card: WalletCard, value: Long): Float? =
    if (card.prepaid && card.initial > 0) (value.toDouble() / card.initial).coerceIn(0.0, 1.0).toFloat() else null
