package vn.qltc.sokysu.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import vn.qltc.sokysu.DayPart
import vn.qltc.sokysu.Opening
import vn.qltc.sokysu.R
import vn.qltc.sokysu.span
import vn.qltc.sokysu.sparks

private val land = CubicBezierEasing(.05f, .7f, .1f, 1f)

/** Two colours of the sky and the one of the sun or moon. */
private fun DayPart.sky(): Triple<Color, Color, Color> = when (this) {
    DayPart.MORNING -> Triple(Color(0xFF5A3A1E), Color(0xFF15211F), Color(0xFFFFD98A))
    DayPart.NOON -> Triple(Color(0xFF1F4A43), Color(0xFF10191A), Color(0xFFFFF0C2))
    DayPart.AFTERNOON -> Triple(Color(0xFF6B2A1E), Color(0xFF1A1414), Color(0xFFFFB066))
    DayPart.EVENING -> Triple(Color(0xFF4A1620), Color(0xFF0E1216), Color(0xFFF6E3B8))
    DayPart.NIGHT -> Triple(Color(0xFF1C2447), Color(0xFF0A0D14), Color(0xFFDDE6FF))
}

/**
 * The astrolabe draws itself around the ledger, the coin drops into its fold, and a carmine slash cuts the picture in two to let
 * the first page through.
 */
@Composable
fun OpeningScreen(opening: Opening, part: DayPart, s: AppStrings, streak: Int) = Box(
    Modifier.fillMaxSize().pointerInput(opening) { detectTapGestures { opening.hurried = true } }, Alignment.Center,
) {
    val (glow, deep, orb) = part.sky()
    Canvas(Modifier.fillMaxSize()) {
        val out = FastOutSlowInEasing.transform(opening.out)
        // Both halves meet along a slash from the upper right to the lower left.
        val high = size.height * .36f
        val low = size.height * .64f
        val upper = Path().apply { lineTo(size.width, 0f); lineTo(size.width, high); lineTo(0f, low); close() }
        val lower = Path().apply { moveTo(0f, low); lineTo(size.width, high); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        val away = Offset(size.width * .22f, -size.height * .68f) * out
        translate(away.x, away.y) { clipPath(upper) { sky(opening, part, glow, deep, orb) } }
        translate(-away.x, -away.y) { clipPath(lower) { sky(opening, part, glow, deep, orb) } }
        if (opening.out > 0f) {
            val cut = opening.out.span(0f, .3f)
            val fade = 1 - opening.out.span(.25f, .8f)
            val from = Offset(size.width, high)
            val to = from + (Offset(0f, low) - from) * land.transform(cut)
            listOf(-1, 1).forEach { side ->
                val move = away * side.toFloat() * -1f
                drawLine(CarmineBright.copy(alpha = fade), from + move, to + move, 7.dp.toPx() * fade, StrokeCap.Round)
                drawLine(AntiqueBright.copy(alpha = fade), from + move, to + move, 2.dp.toPx() * fade, StrokeCap.Round)
            }
        }
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = 1 - opening.out.span(0f, .4f)
            val grown = 1 + .12f * opening.out.span(0f, .4f)
            scaleX = grown; scaleY = grown
        }, Alignment.Center,
    ) {
        Ledger(opening)
        Column(Modifier.offset(y = 205.dp), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
            Text(
                part.greeting(s), Modifier.rising(opening, .26f), color = orb, fontFamily = headingFont, fontWeight = FontWeight.ExtraBold, fontSize = 31.sp,
                textAlign = TextAlign.Center,
            )
            if (streak > 0) Row(Modifier.rising(opening, .38f), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
                Flame(true, Modifier.size(18.dp))
                Text(s.pick("Chuỗi $streak ngày", "$streak-day streak"), color = Paper.copy(alpha = .88f), fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun Modifier.rising(opening: Opening, from: Float) = graphicsLayer {
    val t = land.transform(opening.into.span(from, from + .3f))
    alpha = t
    translationY = (1 - t) * 22 * density
}

/** As large as the picture Android puts up while the app starts, so the one goes over into the other. */
@Composable
private fun Ledger(opening: Opening) {
    Image(painterResource(R.drawable.opening_book), null, Modifier.size(288.dp).graphicsLayer {
        // Takes the coin with a small bow.
        val bow = sin(opening.into.span(.56f, .8f) * PI).toFloat()
        translationY = bow * 5 * density
        scaleY = 1 - bow * .035f
    })
    Image(painterResource(R.drawable.opening_coin), null, Modifier.size(288.dp).graphicsLayer {
        val up = FastOutSlowInEasing.transform(opening.into.span(.08f, .36f))
        val down = opening.into.span(.36f, .58f).let { it * it }
        translationY = (-30 * up + 66 * down) * density
        // Turns once around its upright axis on the way.
        scaleX = abs(cos(opening.into.span(.08f, .56f) * 2 * PI)).toFloat().coerceAtLeast(.06f)
        alpha = 1 - opening.into.span(.52f, .59f)
    })
    Canvas(Modifier.size(288.dp)) { sparks(opening.into.span(.56f, 1f), listOf(AntiqueBright, Antique, CarmineBright), 20, center = center + Offset(0f, 2.dp.toPx()), reach = 92.dp.toPx()) }
}

private fun DrawScope.sky(opening: Opening, part: DayPart, glow: Color, deep: Color, orb: Color) {
    val into = opening.into
    drawRect(Ink)
    val dawn = into.span(0f, .4f)
    val at = Offset(size.width * (.12f + .76f * part.height), size.height * (.30f - .16f * sin(part.height * PI).toFloat()) + (1 - land.transform(into.span(.05f, .6f))) * 90.dp.toPx())
    drawRect(Brush.verticalGradient(listOf(glow, deep, Ink)), alpha = dawn)
    drawCircle(Brush.radialGradient(listOf(orb.copy(alpha = .5f), Color.Transparent), at, 150.dp.toPx()), 150.dp.toPx(), at, alpha = dawn)
    drawCircle(orb, 26.dp.toPx(), at, alpha = dawn)
    // A bite out of it makes the moon.
    if (part.dark) drawCircle(glow, 22.dp.toPx(), at + Offset(11.dp.toPx(), -7.dp.toPx()), alpha = dawn)
    val middle = center
    listOf(Triple(158f, 1.2f, 1f), Triple(128f, .9f, -1f)).forEachIndexed { i, (radius, line, way) ->
        val r = radius.dp.toPx()
        val drawn = land.transform(into.span(.04f + .08f * i, .62f))
        rotate(way * (40 * into - 90), middle) {
            drawArc(Antique.copy(alpha = .62f), 0f, 360 * drawn, false, middle - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(line.dp.toPx(), cap = StrokeCap.Round))
            repeat(24) { n ->
                if (n / 24f > drawn) return@repeat
                val a = n * PI / 12
                val big = n % 6 == 0
                val edge = Offset(cos(a).toFloat(), sin(a).toFloat())
                if (big) drawDiamond(middle + edge * r, 3.4.dp.toPx(), AntiqueBright)
                else drawLine(Antique.copy(alpha = .45f), middle + edge * r, middle + edge * (r - 5.dp.toPx()), 1.dp.toPx())
            }
        }
    }
}
