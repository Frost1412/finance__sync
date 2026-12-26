package vn.qltc.sokysu.khoi

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Path
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import java.io.File
import java.time.LocalDate
import kotlin.math.ceil
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowBuild
import org.robolectric.shadows.ShadowToast
import org.xmlpull.v1.XmlPullParser
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.DayCheck
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Preference
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.duePrefKey
import vn.qltc.sokysu.data.encodeDueRule
import vn.qltc.sokysu.data.sampleLedger
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.stringsFor
import vn.qltc.sokysu.widget.BLOCK_INFO
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.WidgetKind
import vn.qltc.sokysu.widget.WidgetSetupActivity
import vn.qltc.sokysu.widget.blockPreview
import vn.qltc.sokysu.widget.honorLauncher
import vn.qltc.sokysu.widget.honorSizes

/** The patch for Honor's launcher works there and leaves every other phone as it was. */
class HonorWidgetsTest : AppShots() {
    private val act = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    private val placed get() = app.packageName + ".widget.PLACED"

    @After fun anyPhone() = ShadowBuild.reset()

    private fun openSheet(dark: Boolean = true) {
        Skin.save(app, Skin.BLOCK)
        shadowOf(AppWidgetManager.getInstance(app)).setRequestPinAppWidgetSupported(true)
        show(dark) { SettingsScreen(sample, overview(), SyncState(false), null, AppLang.VI, act) {} }
        press("Thêm widget")
    }

    private fun listening() = shadowOf(app).registeredReceivers.any { it.intentFilter.hasAction(placed) }

    /** Rows of the screen with the yellow of a widget on them; the page behind the sheet is dimmed. */
    private fun yellow(name: String): Float {
        shot(name)
        val image = BitmapFactory.decodeFile(File(System.getenv("EF_SHOTS") ?: "build/ef-shots", "$name.png").path)
        fun Int.yellow() = (this shr 16 and 255) > 235 && (this shr 8 and 255) in 205..240 && (this and 255) < 60
        val rows = 0 until image.height step 6
        return rows.count { y -> (0 until image.width step 6).any { x -> image.getPixel(x, y).yellow() } } / rows.count().toFloat()
    }

    @Test fun otherPhonesGetNoneOfIt() {
        ShadowBuild.setManufacturer("Google")
        assertFalse(honorLauncher)
        openSheet(); Thread.sleep(300); settle()
        assertTrue("Máy khác không có ảnh trong bảng", yellow("honor-may-khac") < .1f)
        assertFalse("Máy khác không có bộ nghe", listening())
    }

    @Test fun honorShowsPicturesAndSaysWhenItWorked() {
        ShadowBuild.setManufacturer("HONOR")
        openSheet(); drawn("honor-toi")
        assertTrue(listening())
        assertNull("Chưa thêm thì chưa báo", ShadowToast.getLatestToast())
        app.sendBroadcast(Intent(placed).setPackage(app.packageName))
        settle()
        assertTrue("trang cuối" in ShadowToast.getTextOfLatestToast())
    }

    @Test fun honorPicturesInTheLight() { ShadowBuild.setManufacturer("HONOR"); openSheet(dark = false); drawn("honor-sang") }

    /** The pictures are read on another thread. */
    private fun drawn(name: String) {
        repeat(40) { Thread.sleep(50); settle(50); if (yellow(name) > .15f) return }
        fail("Không thấy ảnh widget kiểu Khối trong bảng Thêm widget")
    }

    /** The second description may differ from the first in nothing but its picture and its settings, or a widget would change its size with the skin. */
    @Test fun bothDescriptionsAgree() {
        fun read(id: Int) = app.resources.getXml(id).run {
            while (eventType != XmlPullParser.START_TAG) next()
            (0 until attributeCount).associate { getAttributeName(it) to getAttributeValue(it) }
        }
        WidgetKind.entries.forEach { kind ->
            val data = app.packageManager.getReceiverInfo(kind.component(app), PackageManager.GET_META_DATA).metaData
            val usual = read(data.getInt(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER))
            val block = read(data.getInt(BLOCK_INFO))
            assertEquals("$kind", "@${kind.preview}", usual["previewImage"])
            assertEquals("$kind", "@${kind.blockPreview}", block["previewImage"])
            assertNull("Kiểu Cổ điển chưa có cài đặt", usual["configure"]); assertEquals(WidgetSetupActivity::class.java.name, block["configure"])
            // A single cell is what the usual description does not allow.
            val apart = setOf("previewImage", "previewLayout", "configure", "widgetFeatures") + if (kind in CELLS) setOf("minResizeWidth", "minResizeHeight") else emptySet()
            assertEquals("$kind", usual - apart, block - apart)
            if (kind in CELLS) assertTrue("$kind phải thu nhỏ được còn một ô", block["minResizeWidth"] == "40.0dip" && block["minResizeHeight"] == "40.0dip")
        }
    }

    /** Made-up figures, late in a month so that there is something to show. */
    private fun made(s: AppStrings, limit: Long = 135_000, hidden: Boolean = false, closed: Boolean = false, times: Long = 1, currency: String = "EUR", empty: Boolean = false): WidgetData {
        val today = LocalDate.of(2026, 12, 24)
        val ledger = sampleLedger(today)
        fun Long.more() = this * times
        if (empty) return WidgetData(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), Exchange(), emptyList(), emptyList(), today, s, hidden)
        return WidgetData(
            ledger.entries.sortedWith(compareByDescending(Entry::date).thenByDescending(Entry::time)).map { it.copy(amount = it.amount.more(), myShare = it.myShare?.more(), currency = currency) },
            ledger.cards.map { it.copy(initial = it.initial.more(), currency = currency) }, emptyList(), listOf(Goal(currency, amount = limit.more())),
            ledger.checks.map(DayCheck::date) + if (closed) listOf(today.toString()) else emptyList(), Exchange(),
            listOf(
                Saving(name = s.pick("Du lịch hè", "Summer trip"), currency = currency, target = 120_000L.more(), saved = 78_000L.more(), due = "2027-06-30"),
                Saving(name = s.pick("Máy ảnh", "Camera"), currency = currency, target = 90_000L.more(), saved = 31_500L.more()),
                Saving(name = s.pick("Quỹ dự phòng", "Rainy days"), currency = currency, target = 300_000L.more(), saved = 120_000L.more()),
            ),
            ledger.cards.filterNot { it.prepaid }.map { Preference(duePrefKey(it.id), encodeDueRule(CardDueRule(20, 28))) }, today, s, hidden,
        )
    }

    private fun lay(kind: WidgetKind, data: WidgetData, size: SizeF): View {
        val root = kind.draw(app, data, size).apply(app as Context, FrameLayout(app))
        fun exact(dp: Float) = MeasureSpec.makeMeasureSpec((dp * 2).toInt(), MeasureSpec.EXACTLY)
        repeat(2) { root.measure(exact(size.width), exact(size.height)); root.layout(0, 0, root.measuredWidth, root.measuredHeight) }
        return root
    }

    /** Cut to the outline of its background, as a launcher does it. */
    private fun image(kind: WidgetKind, data: WidgetData, size: SizeF): Bitmap = lay(kind, data, size).let { root ->
        Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
            Canvas(it).run {
                clipPath(Path().apply { addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 8f, 8f, Path.Direction.CW) })
                root.draw(this)
            }
        }
    }

    private val one = SizeF(70f, 83f)
    private val flat = SizeF(157f, 83f)
    private val tall = SizeF(70f, 182f)

    @Test fun oneCellHasItsOwnDrawing() {
        val data = made(stringsFor(AppLang.VI))
        fun layout(kind: WidgetKind, size: SizeF) = app.resources.getResourceEntryName(kind.draw(app, data, size).layoutId)
        Skin.save(app, Skin.BLOCK)
        WidgetKind.entries.forEach { kind ->
            ShadowBuild.setManufacturer("Google")
            listOf(one, flat, tall).forEach { assertFalse("$kind trên máy khác", layout(kind, it).startsWith("khoi_cell")) }
            ShadowBuild.setManufacturer("HONOR")
            if (kind in CELLS) assertEquals("$kind", listOf("khoi_cell", "khoi_cell", "khoi_cell_tall"), listOf(one, flat, tall).map { layout(kind, it) })
            assertFalse("$kind", layout(kind, SizeF(157f, 182f)).startsWith("khoi_cell"))
        }
        assertEquals("Bốn ô thì vẫn là các ô danh mục", "khoi_quick", layout(WidgetKind.QUICK, SizeF(329f, 83f)))
        Skin.save(app, Skin.CLASSIC)
        assertTrue("Kiểu Cổ điển giữ nguyên", layout(WidgetKind.DAY, flat).startsWith("widget_"))
    }

    @Test fun everyPartDoesWhatItSays() {
        ShadowBuild.setManufacturer("HONOR"); Skin.save(app, Skin.BLOCK)
        val s = stringsFor(AppLang.VI)
        fun tap(kind: WidgetKind, size: SizeF, id: Int, data: WidgetData = made(s)): WidgetAction? {
            assertTrue(lay(kind, data, size).findViewById<View>(id).performClick())
            return WidgetAction.of(shadowOf(app).nextStartedActivity)
        }
        for (size in listOf(flat, tall)) {
            assertEquals(WidgetAction.ADD_EXPENSE, tap(WidgetKind.DAY, size, R.id.cell_end)); assertNull(tap(WidgetKind.DAY, size, R.id.cell_main))
            assertEquals(WidgetAction.CLOSE_DAY, tap(WidgetKind.STREAK, size, R.id.cell_main))
            assertNull("Đã chốt thì chỉ mở app", tap(WidgetKind.STREAK, size, R.id.cell_main, made(s, closed = true)))
            assertEquals(WidgetAction.ADD_EXPENSE, tap(WidgetKind.QUICK, size, R.id.cell_main)); assertEquals(WidgetAction.ADD_INCOME, tap(WidgetKind.QUICK, size, R.id.cell_second))
            assertEquals(WidgetAction.ANALYSIS, tap(WidgetKind.MONTH, size, R.id.cell_main))
            // Two things to press need two places a thumb can tell apart.
            listOf(WidgetKind.DAY to R.id.cell_end, WidgetKind.QUICK to R.id.cell_main, WidgetKind.QUICK to R.id.cell_second).forEach { (kind, id) ->
                lay(kind, made(s), size).findViewById<View>(id).let { assertTrue("$kind", minOf(it.width, it.height) >= 44 * 2) }
            }
            // What is only there to be read has nothing that looks or acts like a button.
            listOf(WidgetKind.MONTH, WidgetKind.CARDS, WidgetKind.SAVINGS).forEach { kind ->
                listOf(R.id.cell_end, R.id.cell_second).forEach { assertEquals("$kind", View.GONE, lay(kind, made(s), size).findViewById<View>(it).visibility) }
            }
            // Without a card or a goal the whole block is there to add one.
            assertEquals(WidgetAction.CARDS, tap(WidgetKind.CARDS, size, R.id.cell_main, made(s, empty = true))); assertEquals(WidgetAction.GOALS, tap(WidgetKind.SAVINGS, size, R.id.cell_main, made(s, empty = true)))
        }
        assertEquals(WidgetAction.CLOSE_DAY, tap(WidgetKind.STREAK, one, R.id.cell_main))
        assertEquals(WidgetAction.CARDS, tap(WidgetKind.CARDS, one, R.id.cell_main))
        CELLS.forEach { kind -> listOf(one, flat, tall).forEach { size ->
            val root = lay(kind, made(s, hidden = true), size)
            val said = listOf(R.id.cell_main, R.id.cell_second, R.id.cell_end).mapNotNull { root.findViewById<View>(it).contentDescription?.toString() }
            if (kind in listOf(WidgetKind.DAY, WidgetKind.MONTH, WidgetKind.CARDS)) assertTrue("$kind lộ số: $said", said.none { text -> text.replace("THÁNG 12", "").any(Char::isDigit) })
        } }
    }

    /** At one cell there is no room for the word itself, but a screen reader says it. */
    @Test fun whatACreditCardSpentIsNoBalance() {
        ShadowBuild.setManufacturer("HONOR"); Skin.save(app, Skin.BLOCK)
        val credit = made(stringsFor(AppLang.VI)).let { WidgetData(sampleLedger(today).entries, it.cards.sortedBy { card -> card.prepaid }, emptyList(), emptyList(), emptyList(), Exchange(), emptyList(), emptyList(), today, it.s, false) }
        listOf(one, flat, tall).forEach { size -> lay(WidgetKind.CARDS, credit, size).findViewById<View>(R.id.cell_main).contentDescription.let { assertTrue("$it", "đã chi" in it) } }
    }

    /** What the launcher of a Magic5 Pro reported, beside what a widget measured on its screen. */
    @Test fun sizesAreThoseOnTheScreen() {
        fun options(narrow: Int, high: Int, wide: Int, low: Int) = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, narrow); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, high)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wide); putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, low)
        }
        ShadowBuild.setManufacturer("HONOR")
        listOf(options(64, 84, 90, 58) to SizeF(70.3f, 83.1f), options(144, 84, 196, 58) to SizeF(156.6f, 83.1f), options(144, 184, 196, 132) to SizeF(156.6f, 182.3f), options(64, 184, 90, 132) to SizeF(70.3f, 182.3f))
            .forEach { (told, real) ->
                val drawn = honorSizes(told).first()
                // The rule by which Android decides whether a drawing fits, and little enough for nobody to see it stretched.
                assertTrue("$drawn quá to cho $real", drawn.width < ceil(real.width) + 1 && drawn.height < ceil(real.height) + 1)
                assertEquals(real.width, drawn.width, 1.1f); assertEquals(real.height, drawn.height, 1.1f)
            }
        assertTrue("Không báo gì thì theo cỡ thường dùng", honorSizes(Bundle()).isEmpty())
        ShadowBuild.setManufacturer("Google")
        assertTrue("Máy khác giữ nguyên", honorSizes(options(64, 84, 90, 58)).isEmpty())
    }

    /** Every block and card in every state, on a launcher's grey, for looking at. */
    @Test fun cellsForLookingAt() {
        ShadowBuild.setManufacturer("HONOR")
        for (mode in listOf("notnight", "night")) for (lang in AppLang.entries) {
            RuntimeEnvironment.setQualifiers("${lang.code}-$mode-xhdpi"); Skin.save(app, Skin.BLOCK)
            val s = stringsFor(lang)
            val states = listOf(made(s), made(s, limit = 70_000), made(s, limit = 60_000, times = 3_000, currency = "VND"), made(s, times = 270, currency = "VND"), made(s, hidden = true), made(s, closed = true), made(s, empty = true))
            val rows = states.map { data -> CELLS.flatMap { kind -> listOf(flat, one, tall).map { image(kind, data, it) } } } +
                listOf(CELLS.filter { it != WidgetKind.QUICK }.map { image(it, states[0], SizeF(243f, 83f)) } + CELLS.take(4).map { image(it, states[0], SizeF(70f, 281f)) }) +
                listOf(listOf(WidgetKind.DAY to SizeF(157f, 182f), WidgetKind.DAY to SizeF(329f, 182f), WidgetKind.QUICK to SizeF(329f, 83f), WidgetKind.CARDS to SizeF(329f, 182f), WidgetKind.STREAK to SizeF(157f, 182f), WidgetKind.RECENT to SizeF(329f, 281f)).map { image(it.first, states[0], it.second) })
            val sheet = Bitmap.createBitmap(rows.maxOf { row -> row.sumOf { it.width + 24 } } + 24, rows.sumOf { row -> row.maxOf { it.height } + 24 } + 24, Bitmap.Config.ARGB_8888)
            Canvas(sheet).run {
                drawColor(if (mode == "night") 0xFF3B4245.toInt() else 0xFFAAB3B7.toInt())
                var y = 24f
                rows.forEach { row -> var x = 24f; row.forEach { drawBitmap(it, x, y, null); x += it.width + 24 }; y += row.maxOf { it.height } + 24 }
            }
            val folder = File(System.getenv("EF_SHOTS") ?: "build/ef-shots").apply { mkdirs() }
            File(folder, "mot-o-${lang.code}-$mode.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Draws res/drawable*-nodpi/khoi_preview_*.webp, at twice their size in dp. Figures are made up, late in a month so that there is something to show. */
    @Test fun picturesForTheLauncher() {
        ShadowBuild.setManufacturer("HONOR")
        for (mode in listOf("notnight", "night")) for (lang in AppLang.entries) {
            RuntimeEnvironment.setQualifiers("${lang.code}-$mode-xhdpi")
            val s = stringsFor(lang)
            val data = made(s)
            Skin.save(app, Skin.BLOCK)
            WidgetKind.entries.forEach { kind ->
                val size = when (kind) {
                    WidgetKind.QUICK -> SizeF(358f, 74f)
                    WidgetKind.MONTH -> SizeF(262f, 176f)
                    WidgetKind.STREAK -> SizeF(172f, 172f)
                    WidgetKind.RECENT -> SizeF(358f, 270f)
                    else -> SizeF(358f, 176f)
                }
                val image = image(kind, data, size)
                val folder = File(System.getenv("EF_SHOTS") ?: "build/ef-shots").apply { mkdirs() }
                File(folder, "khoi_preview_${kind.name.lowercase()}-${lang.code}-$mode.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}

private val CELLS = listOf(WidgetKind.DAY, WidgetKind.QUICK, WidgetKind.MONTH, WidgetKind.STREAK, WidgetKind.CARDS, WidgetKind.SAVINGS)
