package vn.qltc.sokysu.khoi.ef

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.semantics.getTextLayoutResult

/**
 * Sets [words] side by side in one size: in [style] while the longest fits into [room] pixels, else smaller, down to [least].
 * Only then do they take a second line.
 */
internal fun Density.fitWords(measurer: TextMeasurer, words: List<String>, room: Int, style: TextStyle, least: TextStyle = EfType.captionStrong): List<TextLayoutResult> {
    val natural = words.map { measurer.measure(it, style, softWrap = false, maxLines = 1) }
    val widest = natural.maxOfOrNull { it.size.width } ?: 0
    if (room == Constraints.Infinity || widest <= room) return natural
    // In pixels: Android enlarges small text more than large text, so a share of the sp size would not shrink by that share.
    val size = style.fontSize.toPx() * room / widest * .985f
    return if (size >= least.fontSize.toPx()) style.copy(fontSize = size.toSp()).let { small -> words.map { measurer.measure(it, small, softWrap = false, maxLines = 1) } }
    else least.copy(textAlign = style.textAlign).let { small -> words.map { measurer.measure(it, small, TextOverflow.Ellipsis, maxLines = 2, constraints = Constraints(maxWidth = room.coerceAtLeast(1))) } }
}

/** A short command or name that rather shrinks a little than breaks into two lines; see [fitWords]. */
@Composable
internal fun EfFitText(text: String, color: Color, modifier: Modifier = Modifier, style: TextStyle = EfType.uiStrong, least: TextStyle = EfType.captionStrong, align: TextAlign = TextAlign.Center) {
    val measurer = rememberTextMeasurer(4)
    val set = remember(style, align) { style.copy(textAlign = align) }
    var shown by remember { mutableStateOf<TextLayoutResult?>(null) }
    Layout(modifier.semantics { this.text = AnnotatedString(text); getTextLayoutResult { all -> shown?.let(all::add) ?: false } }.drawBehind { shown?.let { drawText(it, color) } }) { _, constraints ->
        val words = fitWords(measurer, listOf(text), constraints.maxWidth, set, least).single()
        shown = words
        layout(words.size.width.coerceIn(constraints.minWidth, constraints.maxWidth), words.size.height) {}
    }
}
