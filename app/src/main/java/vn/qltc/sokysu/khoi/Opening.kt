package vn.qltc.sokysu.khoi

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.PI
import kotlin.math.sin
import vn.qltc.sokysu.DayPart
import vn.qltc.sokysu.Opening
import vn.qltc.sokysu.R
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfMotion
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efStyle
import vn.qltc.sokysu.span
import vn.qltc.sokysu.sparks
import vn.qltc.sokysu.ui.AppStrings

private const val STRIPS = 6

/** Yellow drives in behind the ledger, a black ribbon carries the greeting, and the whole picture leaves in strips to both sides. */
@Composable
fun OpeningScreen(opening: Opening, part: DayPart, s: AppStrings, streak: Int) = Box(
    Modifier.fillMaxSize().pointerInput(opening) { detectTapGestures { opening.hurried = true } }, Alignment.Center,
) {
    val canvas = Ef.colors.canvas
    DarkStatusIcons()
    Canvas(Modifier.fillMaxSize()) {
        val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f))
        val field = size.width * 1.4f * EfMotion.EaseOut.transform(opening.into.span(.02f, .42f))
        val slant = size.width * .28f
        val slab = Path().apply { moveTo(size.width - field + slant, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width - field, size.height); close() }
        // The sun stands high or low; at night a second disc bites into it.
        val up = EfMotion.EaseOut.transform(opening.into.span(.2f, .62f))
        val radius = size.width * .3f
        val sun = Offset(size.width * (.1f + .8f * part.height), size.height * (.33f - .17f * sin(part.height * PI).toFloat()) + (1 - up) * radius)
        repeat(STRIPS) { i ->
            val top = size.height * i / STRIPS
            // Strips overlap by a pixel, or the page behind would shine through as lines.
            val bottom = size.height * (i + 1) / STRIPS + 1
            val gone = FastOutSlowInEasing.transform(opening.out.span(.06f * i, .06f * i + .7f))
            translate((if (i % 2 == 0) 1 else -1) * gone * size.width * 1.02f, 0f) {
                clipRect(0f, top, size.width, bottom) {
                    drawRect(canvas)
                    clipPath(slab) {
                        drawRect(EfFill.slab)
                        if (part.dark) {
                            drawCircle(EfFill.ink, radius, sun, alpha = .92f * up)
                            drawCircle(EfFill.slab, radius * .86f, sun + Offset(radius * .42f, -radius * .26f))
                        } else {
                            drawCircle(EfFill.ink, radius * .56f, sun, alpha = .92f * up)
                            // Twelve beams that turn a little while they grow.
                            repeat(12) { n -> rotate(30f * n + 40 * up, sun) {
                                val long = radius * (if (n % 2 == 0) .34f else .2f) * up
                                drawRect(EfFill.ink, sun + Offset(-radius * .05f, -radius * .7f - long), Size(radius * .1f, long), alpha = .92f * up)
                            } }
                        }
                        drawRect(hatch)
                    }
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1 - opening.out.span(0f, .3f) }, Alignment.Center) {
        // As large as the picture Android puts up while the app starts, so the one goes over into the other.
        Image(painterResource(R.drawable.opening_book), null, Modifier.size(288.dp).graphicsLayer {
            translationY = sin(opening.into.span(.5f, .72f) * PI).toFloat() * 8 * density
        })
        Image(painterResource(R.drawable.opening_coin), null, Modifier.size(288.dp).graphicsLayer {
            val lift = FastOutSlowInEasing.transform(opening.into.span(.06f, .32f))
            val fall = opening.into.span(.32f, .52f).let { it * it }
            translationY = (-34 * lift + 70 * fall) * density
            rotationZ = 90 * FastOutSlowInEasing.transform(opening.into.span(.06f, .4f))
            alpha = 1 - opening.into.span(.46f, .53f)
        })
        Canvas(Modifier.size(288.dp)) { sparks(opening.into.span(.5f, .95f), listOf(EfFill.ink, EfFill.white), 16, square = true, reach = 96.dp.toPx()) }
        Box(Modifier.offset(y = 138.dp).fillMaxWidth().graphicsLayer {
            translationX = -size.width * (1 - EfMotion.EaseOut.transform(opening.into.span(.24f, .56f)))
        }.background(EfFill.ink).padding(vertical = 11.dp, horizontal = 16.dp), Alignment.Center) {
            Text(part.greeting(s).uppercase(s.dateLocale), color = EfFill.white, style = GREETING, textAlign = TextAlign.Center)
        }
        if (streak > 0) Box(Modifier.offset(y = 194.dp).graphicsLayer {
            translationX = size.width * 3 * (1 - EfMotion.EaseOut.transform(opening.into.span(.34f, .66f)))
        }.background(EfFill.ink).padding(horizontal = 12.dp, vertical = 5.dp)) {
            Text(s.pick("Chuỗi $streak ngày", "$streak-day streak"), color = EfFill.accent, style = STREAK)
        }
    }
}

private val GREETING = efStyle(27, 34, FontWeight.Black, (-.01).em)
private val STREAK = efStyle(15, 20, FontWeight.Bold)
