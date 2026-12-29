package vn.qltc.sokysu

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import kotlinx.coroutines.delay
import vn.qltc.sokysu.khoi.BlockEntrance
import vn.qltc.sokysu.khoi.LedgerApp as BlockApp
import vn.qltc.sokysu.ui.ClassicEntrance
import vn.qltc.sokysu.ui.LedgerApp as ClassicApp
import vn.qltc.sokysu.ui.stringsFor

/**
 * From one skin to the other. The new one covers the old with a picture of its own, stands still for the moment it takes to compose
 * a whole other app, and then opens on it: both can move freely, because neither is composed while anything moves.
 */
@Stable
class SkinChange internal constructor(first: Skin) {
    /** The skin that is on screen. It follows the chosen one once the picture covers everything. */
    var worn by mutableStateOf(first)
        private set
    /** The skin that is arriving, null while nothing changes. */
    var next by mutableStateOf<Skin?>(null)
        private set
    var origin by mutableStateOf(Offset.Unspecified)
        private set
    private val cover = Animatable(0f)
    private val open = Animatable(0f)
    /** From the first touch to all covered, 0 to 1; and from there to all open. */
    val covered: Float get() = cover.value
    val opened: Float get() = open.value

    internal suspend fun to(skin: Skin, from: Offset, still: Boolean = false) {
        if (skin == worn) return
        if (still || !ValueAnimator.areAnimatorsEnabled()) { worn = skin; return }
        origin = from
        cover.snapTo(0f)
        open.snapTo(0f)
        next = skin
        try {
            composed()
            cover.animateTo(1f, tween(COVER, easing = LinearEasing))
            worn = skin
            // The first frames carry the whole new app; what follows gives the eye time to read the title.
            repeat(4) { withFrameNanos {} }
            delay(REST)
            open.animateTo(1f, tween(OPEN, easing = LinearEasing))
        } finally {
            worn = skin
            next = null
        }
    }

    private companion object {
        const val COVER = 620
        const val REST = 140L
        const val OPEN = 720
    }
}

/** How a skin takes over. Its two halves are drawn over the skin that leaves and the one that is there afterwards. */
interface Entrance {
    /** The old skin while it is covered, and the new one while it is uncovered. Neither may be drawn where the picture is. */
    fun DrawScope.leaving(change: SkinChange, app: DrawScope.() -> Unit)
    fun DrawScope.arriving(change: SkinChange, app: DrawScope.() -> Unit)

    /** The picture between the two. */
    fun DrawScope.picture(change: SkinChange, text: TextMeasurer, title: String, line: String)
}

private val Skin.entrance: Entrance get() = when (this) { Skin.CLASSIC -> ClassicEntrance; Skin.BLOCK -> BlockEntrance }

@Composable
fun rememberSkinChange(model: LedgerModel): SkinChange {
    val change = remember(model) { SkinChange(model.skin.value) }
    val touch = LocalTouch.current
    val still = motionIsOff()
    LaunchedEffect(change, still) { model.skin.collect { change.to(it, touch.recent(), still) } }
    return change
}

@Composable
fun SkinnedApp(model: LedgerModel, change: SkinChange = rememberSkinChange(model)) {
    val touch = LocalTouch.current
    Box(Modifier.fillMaxSize().noting(touch)) {
        Box(
            Modifier.fillMaxSize().then(if (change.next == null) Modifier else Modifier.gone())
                .graphicsLayer().drawWithContent {
                    val next = change.next ?: return@drawWithContent drawContent()
                    val app: DrawScope.() -> Unit = { this@drawWithContent.drawContent() }
                    with(next.entrance) { if (change.covered < 1f) leaving(change, app) else if (change.opened > 0f) arriving(change, app) }
                }
                .graphicsLayer { picture(change.next != null) },
        ) {
            when (change.worn) {
                Skin.CLASSIC -> ClassicApp(model)
                Skin.BLOCK -> BlockApp(model)
            }
        }
        change.next?.let { skin ->
            val s = stringsFor(model.language.value)
            val text = rememberTextMeasurer()
            Canvas(Modifier.fillMaxSize().graphicsLayer()) { with(skin.entrance) { picture(change, text, skin.title(s), s.pick("Kiểu giao diện", "Skin")) } }
        }
    }
}
