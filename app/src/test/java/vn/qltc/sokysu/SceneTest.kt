package vn.qltc.sokysu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.qltc.sokysu.khoi.AppShots
import vn.qltc.sokysu.khoi.BlockScenery
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.ClassicScenery
import vn.qltc.sokysu.ui.LedgerTheme
import vn.qltc.sokysu.ui.stringsFor

/** Every single frame is only worth its time to somebody who looks at it. */
private val FILMING = System.getenv("EF_SHOTS") != null

/** What is seen between two pages, and that every page is really there once it is over. */
abstract class SceneShots(private val name: String, private val scenery: Scenery, private val add: String) : AppShots() {
    /** Presses without waiting, so the way there can be watched. */
    private fun touch(text: String) {
        soon({ missing(text) }) { nodes().lastOrNull { SemanticsActions.OnClick in it.config && text in it.words() } }.config[SemanticsActions.OnClick].action!!()
        settle(48)
    }

    private fun film(scene: String, frames: Int = 6, step: Long = 64) {
        for (i in 1..frames) { settle(step); if (FILMING) shot("$name-$scene-$i") }
        settle(700)
        if (FILMING) shot("$name-$scene-het")
    }

    @Test fun theAppMovesFromPageToPage() {
        val model = showApp()
        touch("Phân tích"); film("1-tab-toi")
        touch("Nhật ký"); film("2-tab-lui")
        touch("Hôm nay"); settle(700)
        touch("Cài đặt"); film("3-mo-trang")
        touch("Quay lại"); film("4-dong-trang")
        // Change direction while the transition is still running.
        touch("Phân tích"); touch("Hôm nay"); film("5-voi", 4)
        touch(add); film("6-viec")
        touch("Đóng"); film("7-xong-viec")
        assertTrue(sees("Hôm nay"))
        model.setLanguage(AppLang.EN); film("8-tieng-anh")
        assertTrue(sees("Today"))
    }

    private var place by mutableStateOf(Place("a", 0, 0))

    @Composable private fun Pages() = CompositionLocalProvider(LocalScenery provides scenery) {
        PageHost(place, Modifier.fillMaxSize().background(Color.Black)) { Text(it.key, color = Color.White) }
    }

    private fun go(key: String, order: Int, depth: Int = 0, wait: Long) { place = Place(key, order, depth); settle(wait) }

    /** Someone who taps faster than the pages move ends where the last tap led, and nothing else is left behind. */
    @Test fun hurryingLeavesOnePage() {
        show { Pages() }
        for (wait in listOf(16L, 64L, 160L, 320L)) {
            go("b", 1, wait = wait); go("c", 2, wait = wait); go("b", 1, wait = wait); go("d", 3, wait = wait)
            go("a", 0, wait = wait); go("a/x", 0, 1, wait); go("a", 0, wait = wait); go("a/x", 0, 1, wait); go("c", 2, wait = wait)
            go("c2", 2, wait = wait); go("c", 2, wait = wait)
            settle(1_200)
            assertEquals("$wait", listOf("c"), listOf("a", "b", "c", "d", "a/x", "c2").filter { word -> nodes(merged = false).any { it.words() == word } })
        }
    }

    /** Between leaving the list and leaving the composition a page is drawn once more. */
    @Test fun aPageThatWasTakenAwayNeverFlashesUp() {
        val drawn = mutableListOf<String>()
        show {
            CompositionLocalProvider(LocalScenery provides scenery) {
                PageHost(place, Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize().drawBehind { drawRect(if (it.depth > 0) Color.Red else Color.Blue) }) }
            }
        }
        go("a/x", 0, 1, 900)
        place = Place("a", 0, 0)
        settle(32)
        repeat(40) {
            settle(16)
            val picture = snap()
            // A corner far from the middle is let go early on and must stay that way.
            drawn += if (picture.getPixel(picture.width - 6, picture.height - 6) == android.graphics.Color.RED) "x" else "a"
        }
        assertTrue(drawn.joinToString(""), Regex("x*a+").matches(drawn.joinToString("")))
    }

    @Test fun aTaskIsGoneOnceItHasLeft() {
        var task by mutableStateOf<String?>(null)
        show { CompositionLocalProvider(LocalScenery provides scenery) { Rising(task) { Text(it) } } }
        assertFalse(sees("việc"))
        task = "việc"; settle(160)
        assertTrue(sees("việc"))
        // Closed and opened again before it has gone.
        task = null; settle(96); task = "việc khác"; settle(900)
        assertTrue(sees("việc khác"))
        task = null; settle(900)
        assertFalse(sees("việc"))
    }

    @Test fun reducingMotionShowsTheNewPageAndFormImmediately() {
        val motion = AppMotion(app)
        val systemScale = motion.scaleFactor
        var task by mutableStateOf(false)
        show {
            CompositionLocalProvider(LocalAppMotion provides motion, LocalScenery provides scenery) {
                Box(Modifier.fillMaxSize()) {
                    PageHost(place, Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().background(if (it.key == "a") Color.Red else Color.Blue))
                    }
                    Rising(Unit.takeIf { task }) { Box(Modifier.fillMaxSize().background(Color.Green)) }
                }
            }
        }
        fun centerPixel(): Int = snap().let { it.getPixel(it.width / 2, it.height / 2) }

        motion.setReducedMotion(true)
        assertTrue(AppMotion(app).reduced)
        assertEquals(0f, motion.scaleFactor, 0f)
        go("b", 1, wait = 48)
        assertEquals(android.graphics.Color.BLUE, centerPixel())
        task = true; settle(48)
        assertEquals(android.graphics.Color.GREEN, centerPixel())
        task = false; settle(48)
        assertEquals(android.graphics.Color.BLUE, centerPixel())
        motion.setReducedMotion(false)
        assertFalse(AppMotion(app).reduced)
        assertEquals(systemScale, motion.scaleFactor, 0f)
    }
}

class ClassicSceneTest : SceneShots("sc", ClassicScenery, stringsFor(AppLang.VI).addTransactionCd) {
    @Composable override fun Look(dark: Boolean, lang: AppLang, content: @Composable () -> Unit) = LedgerTheme(content)
    @Composable override fun Whole(model: LedgerModel) = vn.qltc.sokysu.ui.LedgerApp(model)
}

class BlockSceneTest : SceneShots("sk", BlockScenery, "Ghi")

class SkinChangeTest : AppShots() {
    @Test fun oneSkinTakesOverFromTheOther() {
        val model = LedgerModel(app)
        model.setLanguage(AppLang.VI)
        runBlocking { model.showDemo() }
        lateinit var change: SkinChange
        lateinit var touch: Touch
        show { touch = LocalTouch.current; change = rememberSkinChange(model); Box(Modifier.fillMaxSize()) { SkinnedApp(model, change) } }
        await { model.overview.value != null && model.snapshot.value.loaded }
        press("Cài đặt")
        for ((skin, name) in listOf(Skin.BLOCK to "sd-1", Skin.CLASSIC to "sd-2")) {
            touch.down(Offset(560f, 560f))
            model.setSkin(skin)
            assertEquals(skin, Skin.saved(app))
            // The old one stays until it is out of sight.
            settle(160)
            assertFalse(change.worn == skin)
            for (i in 1..16) { if (FILMING) shot("$name-%02d".format(i)); settle(96) }
            await { change.next == null }
            assertEquals(skin, change.worn)
            assertTrue(sees("Kiểu giao diện") && sees("Nhắc chốt sổ"))
            shot("$name-het")
        }
    }

    @Test fun changingYourMindEndsOnTheLastChoice() {
        val model = LedgerModel(app)
        lateinit var change: SkinChange
        show { change = rememberSkinChange(model); SkinnedApp(model, change) }
        model.setSkin(Skin.BLOCK); settle(300); model.setSkin(Skin.CLASSIC); settle(100); model.setSkin(Skin.BLOCK); settle(48); model.setSkin(Skin.CLASSIC)
        settle(6_000)
        await { change.next == null }
        assertEquals(Skin.CLASSIC, change.worn)
    }
}
