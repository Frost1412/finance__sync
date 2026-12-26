package vn.qltc.sokysu.khoi

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Path
import android.util.SizeF
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import java.io.File
import java.time.LocalDate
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
import vn.qltc.sokysu.ui.stringsFor
import vn.qltc.sokysu.widget.BLOCK_INFO
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.WidgetKind
import vn.qltc.sokysu.widget.blockPreview
import vn.qltc.sokysu.widget.honorLauncher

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
        repeat(40) { Thread.sleep(50); settle(50); if (yellow(name) > .25f) return }
        fail("Không thấy ảnh widget kiểu Khối trong bảng Thêm widget")
    }

    /** The second description may differ from the first in nothing but its picture, or a widget would change its size with the skin. */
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
            assertEquals("$kind", usual - "previewImage" - "previewLayout", block - "previewImage")
        }
    }

    /** Draws res/drawable*-nodpi/khoi_preview_*.webp, at twice their size in dp. Figures are made up, late in a month so that there is something to show. */
    @Test fun picturesForTheLauncher() {
        val today = LocalDate.of(2026, 12, 24)
        val ledger = sampleLedger(today)
        for (mode in listOf("notnight", "night")) for (lang in AppLang.entries) {
            RuntimeEnvironment.setQualifiers("${lang.code}-$mode-xhdpi")
            val s = stringsFor(lang)
            val data = WidgetData(
                ledger.entries.sortedWith(compareByDescending(Entry::date).thenByDescending(Entry::time)), ledger.cards, emptyList(), listOf(Goal("EUR", amount = 135_000)),
                ledger.checks.map(DayCheck::date), Exchange(),
                listOf(
                    Saving(name = s.pick("Du lịch hè", "Summer trip"), currency = "EUR", target = 120_000, saved = 78_000),
                    Saving(name = s.pick("Máy ảnh", "Camera"), currency = "EUR", target = 90_000, saved = 31_500),
                    Saving(name = s.pick("Quỹ dự phòng", "Rainy days"), currency = "EUR", target = 300_000, saved = 120_000),
                ),
                ledger.cards.filterNot { it.prepaid }.map { Preference(duePrefKey(it.id), encodeDueRule(CardDueRule(20, 28))) }, today, s, false,
            )
            Skin.save(app, Skin.BLOCK)
            WidgetKind.entries.forEach { kind ->
                val size = when (kind) {
                    WidgetKind.QUICK -> SizeF(358f, 74f)
                    WidgetKind.MONTH -> SizeF(262f, 176f)
                    WidgetKind.STREAK -> SizeF(172f, 172f)
                    WidgetKind.RECENT -> SizeF(358f, 270f)
                    else -> SizeF(358f, 176f)
                }
                val root = kind.draw(app, data, size).apply(app as Context, FrameLayout(app))
                fun exact(dp: Float) = MeasureSpec.makeMeasureSpec((dp * 2).toInt(), MeasureSpec.EXACTLY)
                repeat(2) { root.measure(exact(size.width), exact(size.height)); root.layout(0, 0, root.measuredWidth, root.measuredHeight) }
                val image = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
                Canvas(image).run {
                    clipPath(Path().apply { addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 40f, 40f, Path.Direction.CW) })
                    root.draw(this)
                }
                val folder = File(System.getenv("EF_SHOTS") ?: "build/ef-shots").apply { mkdirs() }
                File(folder, "khoi_preview_${kind.name.lowercase()}-${lang.code}-$mode.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
