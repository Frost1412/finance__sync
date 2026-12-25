package vn.qltc.sokysu.khoi

import android.Manifest
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.LocalLock

/** Settings that show all their values as buttons: one width for all, room to the edge of the bar, whole words. And the tabs above them. */
class SettingsGroupsTest : AppShots() {
    private val act = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    private val dp get() = app.resources.displayMetrics.density

    private fun open(lang: AppLang, dark: Boolean = true) {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Reminder.set(app, LocalTime.of(21, 0))
        show(dark, lang) {
            Box(Modifier.fillMaxSize().background(Ef.colors.canvas)) {
                CompositionLocalProvider(LocalLock provides { _, done -> done(false) }) { SettingsScreen(sample, overview(), SyncState(false), null, lang, act) {} }
            }
        }
    }

    private fun check(name: String, lang: AppLang, dark: Boolean = true) {
        open(lang, dark)
        shot("nhom-$name")
        val groups = nodes().filter { SemanticsProperties.SelectableGroup in it.config && SemanticsProperties.ContentDescription in it.config && it.boundsInRoot.height > 30 * dp }
        assertTrue("Phải thấy ít nhất ba cụm nút", groups.size >= 3)
        val first = groups.first().boundsInRoot
        groups.forEach {
            val area = it.boundsInRoot
            assertEquals("Bề rộng của ${it.words()}", first.width, area.width, 1f)
            assertEquals("Mép trái của ${it.words()}", first.left, area.left, 1f)
        }
        groups.zipWithNext { above, below -> assertTrue("Cụm nút dính vào viền thanh", below.boundsInRoot.top - above.boundsInRoot.bottom >= 20 * dp) }
        val room = nodes().first { "//" !in it.words() && SemanticsActions.ScrollBy in it.config }.boundsInRoot
        assertEquals("Cách mép phải của thanh 8 dp", 24 * dp, room.right - first.right, 1.5f)
        listOf("Tiếng Việt", "English", "1.234,56", "1,234.56").forEach { word ->
            val lines = mutableListOf<TextLayoutResult>()
            nodes(merged = false).first { it.words() == word }.config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!(lines)
            lines.single().run { assertFalse("“$word” bị cắt", isLineEllipsized(lineCount - 1)) }
        }
    }

    private fun large(block: () -> Unit) { RuntimeEnvironment.setFontScale(1.3f); try { block() } finally { RuntimeEnvironment.setFontScale(1f) } }

    @Test fun normalPhone() { check("390", AppLang.VI); check("390-sang", AppLang.VI, false) }
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun smallPhone() { check("360", AppLang.VI); check("360-en", AppLang.EN) }
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun largeText() = large { check("360-130", AppLang.VI); check("360-130-en", AppLang.EN) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun smallestPhone() { check("320", AppLang.VI); large { check("320-130", AppLang.EN) } }

    /** Every size the rules can end in, from plenty of room to none. */
    @Test fun rules() {
        val long = listOf(Group("Nhãn dài hơn bình thường", listOf("Tiếng Việt Nam", "English language")), Group("Ngắn", listOf("Hiện", "Ẩn", "Tự động")))
        listOf(390, 340, 300, 250).forEach { wide ->
            show {
                Box(Modifier.fillMaxSize().background(Ef.colors.canvas).padding(start = (390 - wide).dp)) {
                    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
                        val fit = rememberGroupFit(long, wide.dp)
                        long.forEach { group -> GroupBar(group, 0, fit) {}; Box(Modifier.height(5.dp)) }
                    }
                }
            }
            shot("nhom-luat-$wide")
        }
    }

    /** The yellow tab reaches below its row; what scrolls has to pass under it. */
    @Test @Config(qualifiers = "w360dp-h560dp-xhdpi")
    fun pageScrollsUnderTheTab() {
        open(AppLang.VI)
        nodes().first { SemanticsActions.ScrollBy in it.config }.config[SemanticsActions.ScrollBy].action!!(0f, 60 * dp)
        settle()
        shot("nhom-cuon")
        val tab = nodes().first { SemanticsProperties.Selected in it.config && it.words() == "Chung" }.boundsInRoot
        val picture = BitmapFactory.decodeFile(File(System.getenv("EF_SHOTS") ?: "build/ef-shots", "nhom-cuon.png").path)
        val y = (tab.bottom + 4 * dp).toInt()
        val shades = (24..80 step 8).map { picture.getPixel((it * dp).toInt(), y) }.toSet()
        assertEquals("Phần vàng thò xuống phải liền một màu", 1, shades.size)
        assertEquals(picture.getPixel((24 * dp).toInt(), (tab.top + 3 * dp).toInt()), shades.single())
    }
}
