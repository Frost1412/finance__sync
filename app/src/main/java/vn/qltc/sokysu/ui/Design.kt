package vn.qltc.sokysu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.qltc.sokysu.R

val Ink = Color(0xFF131718)
val Panel = Color(0xFF1E2626)
val OutlineInk = Color(0xFF46504C)
val Paper = Color(0xFFF2E5C8)
val Muted = Color(0xFFB7B6A7)
val Antique = Color(0xFFE0BF83)
val Carmine = Color(0xFFAF4541)
val Rose = Color(0xFFF29689)
val Jade = Color(0xFF91C4B2)

@OptIn(ExperimentalTextApi::class)
val headingFont = FontFamily(
    Font(
        R.font.playfair_display, weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.ExtraBold.weight)),
    ),
)

@Composable
fun LedgerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Jade, onPrimary = Ink, secondary = Antique, tertiary = Rose,
            background = Ink, surface = Panel, surfaceVariant = Panel,
            onBackground = Paper, onSurface = Paper, onSurfaceVariant = Muted, outline = OutlineInk,
            error = Rose,
        ),
        content = content,
    )
}

class Cut(private val corner: Float = 12f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cut = with(density) { corner.dp.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2)
        return Outline.Generic(Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width - cut, 0f)
            lineTo(size.width, cut)
            lineTo(size.width, size.height)
            lineTo(cut, size.height)
            lineTo(0f, size.height - cut)
            close()
        })
    }
}

@Composable
fun Caption(text: String, color: Color = Muted, modifier: Modifier = Modifier) {
    Text(text, modifier, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.05.sp)
}

@Composable
fun Headline(text: String, modifier: Modifier = Modifier, size: Int = 29, color: Color = Paper) {
    Text(text, modifier, color = color, fontFamily = headingFont, fontWeight = FontWeight.ExtraBold,
        fontSize = size.sp, lineHeight = (size * 1.12f).sp)
}

@Composable
fun Section(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Sigil("diamond", color = Antique, modifier = Modifier.size(15.dp))
        Headline(title, Modifier.padding(start = 9.dp).weight(1f), size = 25)
        if (action != null && onAction != null) Link(action, onAction)
    }
    Box(Modifier.fillMaxWidth().padding(top = 5.dp).height(1.dp).background(
        Brush.horizontalGradient(listOf(Antique.copy(alpha = .7f), OutlineInk, Color.Transparent))
    ))
}

@Composable
fun LedgerPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(Panel, Cut()).border(1.dp, OutlineInk, Cut()).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp), content = content,
    )
}

@Composable
fun Link(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Jade) {
    Box(
        modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun Action(text: String, modifier: Modifier = Modifier, primary: Boolean = true, onClick: () -> Unit) {
    val shape = Cut(9f)
    Box(
        modifier.heightIn(min = 48.dp).clip(shape).background(if (primary) Carmine else Panel)
            .border(1.dp, if (primary) Rose.copy(alpha = .55f) else OutlineInk, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 15.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Badge(text: String, color: Color = Jade) {
    Text(
        text, Modifier.background(color.copy(alpha = .10f), Cut(5f)).padding(horizontal = 7.dp, vertical = 3.dp),
        color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)

@Composable
fun Rule() = Spacer(Modifier.fillMaxWidth().height(1.dp).background(OutlineInk))

@Composable
fun Sigil(name: String, color: Color, modifier: Modifier = Modifier.size(23.dp)) {
    Canvas(modifier) {
        val unit = minOf(size.width, size.height)
        val origin = Offset((size.width - unit) / 2, (size.height - unit) / 2)
        fun point(x: Float, y: Float) = origin + Offset(x * unit / 24, y * unit / 24)
        val stroke = unit / 13
        fun wire(vararg p: Pair<Int, Int>) {
            p.toList().zipWithNext().forEach { (a, b) ->
                drawLine(color, point(a.first.toFloat(), a.second.toFloat()),
                    point(b.first.toFloat(), b.second.toFloat()), stroke, StrokeCap.Round)
            }
        }
        fun ring(radius: Int, x: Int = 12, y: Int = 12) {
            drawCircle(color, unit * radius / 24, point(x.toFloat(), y.toFloat()), style = Stroke(stroke))
        }
        when (name) {
            "dashboard" -> {
                ring(9)
                wire(12 to 1, 15 to 9, 23 to 12, 15 to 15, 12 to 23, 9 to 15, 1 to 12, 9 to 9, 12 to 1)
            }
            "journal" -> {
                wire(4 to 3, 17 to 3, 21 to 7, 21 to 21, 4 to 21, 4 to 3)
                wire(8 to 8, 15 to 8)
                wire(8 to 12, 17 to 12)
                wire(8 to 16, 15 to 16)
            }
            "cards" -> {
                wire(2 to 5, 18 to 5, 21 to 8, 21 to 18, 5 to 18, 2 to 15, 2 to 5)
                wire(2 to 10, 21 to 10)
                wire(6 to 14, 9 to 14)
            }
            "settings" -> {
                ring(7); ring(2)
                wire(12 to 1, 12 to 4); wire(12 to 20, 12 to 23)
                wire(1 to 12, 4 to 12); wire(20 to 12, 23 to 12)
                wire(4 to 4, 6 to 6); wire(18 to 18, 20 to 20)
                wire(4 to 20, 6 to 18); wire(18 to 6, 20 to 4)
            }
            "add" -> { wire(12 to 5, 12 to 19); wire(5 to 12, 19 to 12) }
            "arrow" -> { wire(4 to 12, 19 to 12); wire(13 to 6, 19 to 12, 13 to 18) }
            "back" -> { wire(20 to 12, 5 to 12); wire(11 to 6, 5 to 12, 11 to 18) }
            "chevron" -> wire(5 to 9, 12 to 16, 19 to 9)
            "trend" -> { wire(3 to 20, 3 to 5); wire(3 to 20, 21 to 20)
                wire(6 to 16, 11 to 10, 15 to 13, 21 to 5); wire(16 to 5, 21 to 5, 21 to 10) }
            "refresh" -> {
                drawArc(color, 35f, 285f, false, point(4f, 4f), Size(unit * 16 / 24, unit * 16 / 24),
                    style = Stroke(stroke, cap = StrokeCap.Round))
                wire(20 to 4, 20 to 9, 15 to 9)
            }
            "food" -> { wire(5 to 3, 5 to 9, 9 to 12, 9 to 21); wire(12 to 3, 12 to 9, 9 to 12)
                wire(18 to 3, 16 to 12, 19 to 12, 19 to 21, 19 to 3) }
            "store" -> { wire(3 to 9, 21 to 9, 18 to 20, 6 to 20, 3 to 9); wire(8 to 9, 12 to 3, 16 to 9) }
            "travel" -> { wire(5 to 5, 19 to 5, 19 to 18, 5 to 18, 5 to 5); wire(5 to 11, 19 to 11)
                wire(8 to 18, 6 to 22); wire(16 to 18, 18 to 22) }
            else -> wire(12 to 2, 22 to 12, 12 to 22, 2 to 12, 12 to 2)
        }
    }
}
