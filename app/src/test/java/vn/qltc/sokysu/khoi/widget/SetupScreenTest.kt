package vn.qltc.sokysu.khoi.widget

import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import vn.qltc.sokysu.AppLock
import vn.qltc.sokysu.Gate
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.CARD_DUE_PREFIX
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.Preference
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.encodeDueRule
import vn.qltc.sokysu.data.sampleLedger
import vn.qltc.sokysu.khoi.AppShots
import vn.qltc.sokysu.khoi.SettingsActions
import vn.qltc.sokysu.khoi.SettingsScreen
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.stringsFor
import vn.qltc.sokysu.widget.Amounts
import vn.qltc.sokysu.widget.DayNumber
import vn.qltc.sokysu.widget.GoalOrder
import vn.qltc.sokysu.widget.LedgerWidget
import vn.qltc.sokysu.widget.Part
import vn.qltc.sokysu.widget.SavingsWidget
import vn.qltc.sokysu.widget.Shortcuts
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.WidgetKind
import vn.qltc.sokysu.widget.WidgetSetup
import vn.qltc.sokysu.widget.WidgetSetupActivity
import vn.qltc.sokysu.widget.WidgetSetups
import vn.qltc.sokysu.widget.all

/** The page on which a widget is set up: what is pressed is what is kept, and nothing is kept before it is saved. */
class SetupScreenTest : AppShots() {
    private val day = LocalDate.of(2026, 12, 24)
    private val ledger = sampleLedger(day)
    private val goals = listOf(Saving("he", "Du lịch hè", "EUR", 120_000, 78_000, "2027-06-30"), Saving("anh", "Máy ảnh", "EUR", 90_000, 31_500, "2027-03-31"), Saving("quy", "Quỹ dự phòng", "EUR", 300_000, 120_000))
    private val wide = SizeF(329f, 182f)
    private var kept: WidgetSetup? = null

    @Before fun skin() {
        Skin.save(app, Skin.BLOCK)
        app.getSharedPreferences(AppLang.PREFS, 0).edit().putString(AppLang.KEY, AppLang.VI.code).commit()
    }

    private fun data(lang: AppLang = AppLang.VI) = WidgetData(
        ledger.entries, ledger.cards, emptyList(), listOf(Goal("EUR", amount = 135_000)), ledger.checks.map { it.date }, Exchange(), goals,
        ledger.cards.filterNot { it.prepaid }.map { Preference(CARD_DUE_PREFIX + it.id, encodeDueRule(CardDueRule(20, 28))) }, day, stringsFor(lang), false,
    )

    private fun open(kind: WidgetKind, saved: WidgetSetup = WidgetSetup(), size: SizeF = wide, dark: Boolean = true, lang: AppLang = AppLang.VI): ComponentActivity {
        kept = null
        return show(dark, lang) { SetupScreen(kind, size, data(lang), saved, { kept = it }, {}) }
    }

    private fun saved(): WidgetSetup { press("Lưu"); return kept!! }
    private fun row(name: String) = nodes().first { it.config.getOrNull(SemanticsProperties.ToggleableState) != null && it.words().startsWith(name) }
    private fun on(name: String) = row(name).config[SemanticsProperties.ToggleableState] == ToggleableState.On
    private fun cramped(name: String) = row(name).config.getOrNull(SemanticsProperties.StateDescription) == "Chưa đủ chỗ"

    @Test fun choicesAndPartsAreKept() {
        open(WidgetKind.DAY)
        press("Còn cả tháng"); press("Dòng chi tiết"); press("Chốt sổ"); press("Tiền ra"); press("Ẩn")
        assertFalse(on("Dòng chi tiết")); assertTrue(on("Vạch hạn mức"))
        assertEquals("Bỏ nút đầu thì nút sau lên thay", WidgetSetup(day = DayNumber.MONTH, amounts = Amounts.HIDE, off = setOf(Part.DETAIL), buttons = listOf(WidgetAction.ADD_INCOME, WidgetAction.CLOSE_DAY)), saved())
        press("Về mặc định"); assertEquals(WidgetSetup(), saved())
        press("Tiền ra"); press("Tiền ra"); press("Tiền vào"); press("Tiền vào")
        assertEquals("Chọn lại đúng như cũ thì là mặc định", WidgetSetup(), saved())
    }

    @Test fun whatDoesNotFitSaysSo() {
        open(WidgetKind.DAY, size = SizeF(157f, 182f))
        assertTrue(cramped("Vạch hạn mức")); assertTrue(sees("chỉ đủ chỗ cho 1 nút đầu"))
        press("Vạch hạn mức"); assertFalse("Đã tắt thì không cần nói", cramped("Vạch hạn mức"))
        open(WidgetKind.SAVINGS); assertTrue(cramped("Tổng của mọi khoản"))
        open(WidgetKind.SAVINGS, size = SizeF(329f, 281f)); assertFalse(cramped("Tổng của mọi khoản"))
        open(WidgetKind.UPCOMING, WidgetSetup()); assertFalse("Không có sao kê nào không phải vì thiếu chỗ", cramped("Ngày chốt sao kê"))
    }

    @Test fun oneGoalHasTheWidgetToItself() {
        open(WidgetKind.SAVINGS)
        press("Máy ảnh"); press("Quỹ dự phòng")
        assertFalse("Một khoản thì không có tổng", sees("Tổng của mọi khoản"))
        assertEquals(WidgetSetup(order = listOf("he", "anh", "quy"), left = setOf("anh", "quy")), saved())
        press("Máy ảnh"); assertTrue(sees("Tổng của mọi khoản"))
        press("Sắp hạn"); assertEquals(GoalOrder.DUE, saved().goals)
    }

    @Test fun listsAreDraggedIntoOrder() {
        val activity = open(WidgetKind.SAVINGS)
        fun drag(name: String, rows: Float) {
            val box = row(name).boundsInRoot
            val (x, y) = box.right - 40 to box.center.y
            val start = SystemClock.uptimeMillis()
            fun send(action: Int, at: Float, time: Long) = MotionEvent.obtain(start, start + time, action, x, at, 0).let { activity.window.decorView.dispatchTouchEvent(it); it.recycle() }
            send(MotionEvent.ACTION_DOWN, y, 0)
            val way = rows * 106
            for (i in 1..20) { send(MotionEvent.ACTION_MOVE, y + way * i / 20, i * 16L); settle(16); if (i == 14) shot("cd-keo") }
            send(MotionEvent.ACTION_UP, y + way, 400); settle()
        }
        drag("Quỹ dự phòng", -2.2f)
        assertTrue("Kéo không làm tắt", on("Quỹ dự phòng"))
        assertEquals(listOf("quy", "he", "anh"), saved().order)
        drag("Quỹ dự phòng", 1.2f)
        assertEquals(listOf("he", "quy", "anh"), saved().order)
        val move = row("Máy ảnh").config[androidx.compose.ui.semantics.SemanticsActions.CustomActions]
        assertEquals(listOf("Đưa lên", "Đưa xuống"), move.map { it.label })
        assertTrue(move[0].action()); settle(); assertEquals("Bằng trình đọc màn hình cũng xếp được", listOf("he", "anh", "quy"), saved().order)
    }

    @Test fun onesOwnQuickEntryBeginsAsItWas() {
        open(WidgetKind.QUICK, size = SizeF(329f, 83f))
        assertFalse(sees("Siêu thị")); press("Tự chọn"); assertTrue(sees("Siêu thị"))
        val first = saved()
        assertEquals(Shortcuts.OWN, first.shortcuts); assertEquals(data().shortcuts, data().with(first).shortcuts)
        press("Tiền vào"); assertEquals(listOf(WidgetAction.ADD_EXPENSE, WidgetAction.CLOSE_DAY), saved().buttons)
    }

    // ——— The page as launchers and the app open it ———

    private val manager get() = AppWidgetManager.getInstance(app)
    private fun place(id: Int, kind: WidgetKind) = shadowOf(manager).run {
        addBoundWidget(id, AppWidgetProviderInfo().apply { provider = kind.component(app); initialLayout = R.layout.widget_loading })
    }

    @Test fun onlyWidgetsOfThisAppCanBeChanged() {
        fun result(id: Int?) = Robolectric.buildActivity(WidgetSetupActivity::class.java, Intent().apply { id?.let { putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, it) } }).create().let { ctrl ->
            val out = ctrl.get().let { shadowOf(it).resultCode to it.isFinishing }
            ctrl.destroy()
            out
        }
        place(31, WidgetKind.SAVINGS)
        shadowOf(manager).addBoundWidget(32, AppWidgetProviderInfo().apply { provider = android.content.ComponentName("other.app", SavingsWidget::class.java.name) })
        assertEquals("Bỏ ngang lúc đặt widget thì widget vẫn ở lại", android.app.Activity.RESULT_OK to false, result(31))
        listOf(null, 0, 32, 99).forEach { assertEquals("$it", android.app.Activity.RESULT_CANCELED to true, result(it)) }
        Skin.save(app, Skin.CLASSIC)
        assertEquals("Kiểu Cổ điển chưa có cài đặt", android.app.Activity.RESULT_OK to true, result(31))
    }

    @Test fun savingRedrawsTheWidgetAndLeavingDoesNot() = runBlocking {
        val dao = LedgerDatabase.open(app).ledger()
        listOf(41, 42).forEach {
            place(it, WidgetKind.SAVINGS)
            manager.updateAppWidgetOptions(it, Bundle().apply { putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(wide)) })
        }
        goals.forEach { dao.upsert(it) }
        LedgerWidget.refresh(app)
        fun rows(id: Int) = shadowOf(manager).getViewFor(id).all().filter { it.id == R.id.widget_row_label }.map { (it as TextView).text.toString().substringBefore(" · ") }
        val all = rows(41)
        assertEquals(goals.map(Saving::name).toSet(), all.toSet())
        fun open(id: Int) = launch(WidgetSetupActivity::class.java, WidgetSetupActivity.open(app, id)).also { await { sees("Máy ảnh") } }
        open(41).let { page ->
            press("Máy ảnh"); page.onBackPressedDispatcher.onBackPressed(); settle()
            assertTrue(page.isFinishing); assertEquals("Quay lại thì không giữ gì", WidgetSetup(), WidgetSetups.load(app, 41))
        }
        open(41).let { page -> press("Máy ảnh"); press("Lưu"); assertTrue(page.isFinishing) }
        await { rows(41) == all - "Máy ảnh" }
        // Drawn right after the first one, row by row on another thread.
        await { rows(42) == all }
        app.sendBroadcast(Intent(app, SavingsWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_DELETED).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 41))
        await { WidgetSetups.load(app, 41) == WidgetSetup() }
    }

    /** The page shows what the lock is there to hide. */
    @Test fun theLockCoversThePage() {
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        AppLock.choose(app, true)
        Gate::class.java.getDeclaredField("left").run { isAccessible = true; set(null, null) }
        place(51, WidgetKind.CARDS)
        val page = launch(WidgetSetupActivity::class.java, WidgetSetupActivity.open(app, 51))
        assertTrue(page.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
        assertTrue("Đang khóa thì phủ kín", sees("Mở khóa"))
        AppLock.choose(app, false)
    }

    // ——— Looking at it ———

    @Test fun picturesInTheDark() { WidgetKind.entries.forEach { open(it, size = if (it == WidgetKind.QUICK) SizeF(329f, 83f) else wide); shot("cd-toi-${it.name}") } }

    @Test fun picturesInTheLightAndInEnglish() {
        listOf(WidgetKind.DAY, WidgetKind.SAVINGS, WidgetKind.CATEGORIES, WidgetKind.QUICK).forEach { open(it, WidgetSetup(shortcuts = Shortcuts.OWN), if (it == WidgetKind.DAY) SizeF(157f, 182f) else SizeF(329f, 281f), dark = false, lang = AppLang.EN); shot("cd-sang-${it.name}") }
        RuntimeEnvironment.setFontScale(1.5f)
        listOf(WidgetKind.DAY, WidgetKind.CARDS).forEach { open(it); shot("cd-to-${it.name}") }
    }

    @Test fun placedWidgetsAreListed() {
        val act = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        show { SettingsScreen(sample, overview(), SyncState(false), null, AppLang.VI, act) {} }
        assertFalse("Chưa đặt cái nào thì không có gì để sửa", sees("Sửa widget đang đặt"))
        val kinds = listOf(WidgetKind.DAY, WidgetKind.SAVINGS, WidgetKind.CARDS)
        val ids = kinds.map { shadowOf(manager).createWidget(it.provider, R.layout.widget_loading) }
        WidgetSetups.save(app, ids[2], WidgetSetup(off = setOf(Part.FIRST)))
        show { SettingsScreen(sample, overview(), SyncState(false), null, AppLang.VI, act) {} }
        shot("cd-cai-dat"); press("Sửa widget đang đặt")
        repeat(20) { Thread.sleep(50); settle(50) }
        shot("cd-dang-dat")
        assertTrue(sees("Mặc định")); assertTrue(sees("Đã chỉnh"))
        press("Số dư thẻ")
        shadowOf(app).nextStartedActivity.let { assertEquals(WidgetSetupActivity::class.java.name, it.component!!.className); assertEquals(ids[2], it.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)) }
    }
}
