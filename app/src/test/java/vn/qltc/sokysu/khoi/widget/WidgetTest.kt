package vn.qltc.sokysu.khoi.widget

import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.encodeDueRule
import vn.qltc.sokysu.data.CARD_DUE_PREFIX
import vn.qltc.sokysu.data.Preference
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.sampleLedger
import android.app.AlarmManager
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.os.Bundle
import android.os.Looper
import android.text.TextPaint
import android.util.SizeF
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.qltc.sokysu.MainActivity
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.data.DayCheck
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.overviewOf
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.stringsFor
import vn.qltc.sokysu.widget.LedgerWidget
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.WidgetKind
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.widget.checkLayout
import vn.qltc.sokysu.widget.everySize
import vn.qltc.sokysu.widget.onScreen
import vn.qltc.sokysu.widget.openApp

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "xhdpi")
class WidgetTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val vi = stringsFor(AppLang.VI)
    private val en = stringsFor(AppLang.EN)
    /** 22 days left, today included. */
    private val today = LocalDate.of(2026, 12, 10)

    /** A phone has one process per ledger; tests share one process, so nothing may outlive its test. */
    @Before @After
    fun forgetTheLedger() = runBlocking {
        fun field(type: Class<*>, name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        (field(LedgerWidget::class.java, "watching").get(null) as Job?)?.cancelAndJoin()
        field(LedgerWidget::class.java, "watched").set(null, null)
        field(LedgerDatabase::class.java, "shared").set(null, null)
        Skin.save(app, Skin.BLOCK)
        NumberStyle.current = NumberStyle.DOTS
    }

    private fun spent(amount: Long, date: LocalDate = today, currency: String = "EUR", kind: Kind = Kind.EXPENSE) =
        Entry(date = date.toString(), time = "12:00", amount = amount, currency = currency, merchant = "Test", kind = kind.name)

    private fun face(entries: List<Entry>, limit: Long? = null, hidden: Boolean = false, lang: AppLang = AppLang.VI, checks: List<String> = emptyList()): WidgetFace {
        val s = stringsFor(lang)
        val currency = entries.firstOrNull()?.currency ?: "EUR"
        // A ledger that began earlier gets the whole limit; the first month is covered with the budget itself.
        val known = if (limit == null) entries else entries + spent(1, today.withDayOfMonth(1).minusDays(1), currency)
        return widgetFace(overviewOf(known, emptyList(), listOfNotNull(limit?.let { Goal(currency, amount = it) }), checks, today, s), hidden, s)
    }

    private val noLimit = listOf(spent(1_250), spent(3_000, today.minusDays(2)), spent(90_000, kind = Kind.INCOME))

    @Test
    fun saysWhatTodaySays() {
        face(noLimit).let {
            assertEquals("HÔM NAY ĐÃ CHI", it.title)
            assertEquals("Tiền vào không phải tiền đã chi", moneyText(1_250, "EUR"), it.figure)
            assertEquals("Tháng này " + moneyText(4_250, "EUR"), it.detail)
            assertNull(it.budget)
        }
        // (250,00 − 30,00) / 22 days = 10,00 a day.
        val before = spent(3_000, today.minusDays(2))
        face(listOf(before, spent(400)), 25_000).let {
            assertEquals("HÔM NAY CÒN CHI ĐƯỢC", it.title)
            assertEquals(moneyText(600, "EUR"), it.figure)
            assertEquals("${moneyText(3_400, "EUR")} / ${moneyText(25_000, "EUR")} · còn 22 ngày", it.detail)
        }
        assertEquals("Vừa hết phần hôm nay thì chưa phải quá nhịp", moneyText(0, "EUR"), face(listOf(before, spent(1_000)), 25_000).figure)
        face(listOf(before, spent(1_250)), 25_000, lang = AppLang.EN).let {
            assertEquals("OVER TODAY'S PACE", it.title)
            assertEquals(moneyText(250, "EUR"), it.figure)
            assertTrue(it.detail.endsWith(" · 22 days left"))
        }
        face(listOf(before, spent(1_250)), 4_000).let {
            assertEquals("ĐÃ VƯỢT HẠN MỨC THÁNG", it.title)
            assertEquals(moneyText(250, "EUR"), it.figure)
        }
        assertEquals("SPENT TODAY", face(emptyList(), lang = AppLang.EN).title)
        assertEquals("1.234.567.890\u00a0₫", face(listOf(spent(1_234_567_890, currency = "VND"))).figure.replace(' ', '\u00a0'))
    }

    @Test
    fun hiddenAmountsLeaveNoDigitOfMoneyAnywhere() {
        val open = listOf(face(noLimit, hidden = true), face(noLimit, 25_000, hidden = true), face(noLimit, 100, hidden = true, lang = AppLang.EN))
        open.forEach { face ->
            assertEquals(MASK, face.figure)
            listOf(SMALL, MEDIUM).forEach { size ->
                val root = show(face, size, vi)
                val said = root.all().filter { it.seen() }.flatMap { listOfNotNull((it as? TextView)?.text?.toString(), it.contentDescription?.toString()) }
                val allowed = said.map { it.replace("22 ngày", "").replace("22 days", "").replace("0 ngày", "") }
                assertTrue("Lộ số: $said", allowed.none { text -> text.any(Char::isDigit) })
                assertTrue(root.findViewById<View>(R.id.widget_out).hasOnClickListeners())
            }
        }
    }

    @Test
    fun everyTapOpensExactlyItsOwnScreen() {
        val open = show(face(noLimit, 25_000), MEDIUM, vi)
        assertEquals(WidgetAction.ADD_EXPENSE, tap(open, R.id.widget_out))
        assertEquals(WidgetAction.ADD_INCOME, tap(open, R.id.widget_in))
        assertEquals(WidgetAction.CLOSE_DAY, tap(open, R.id.widget_streak))
        assertNull(tap(open, android.R.id.background))
        val closed = show(face(noLimit, 25_000, checks = listOf(today.toString())), MEDIUM, vi)
        assertNull("Đã chốt thì chỉ mở app", tap(closed, R.id.widget_streak))
        val small = show(face(noLimit), SMALL, en)
        assertEquals(WidgetAction.ADD_EXPENSE, tap(small, R.id.widget_out))
        assertEquals("Add transaction", small.findViewById<View>(R.id.widget_out).contentDescription)
        assertNull(tap(small, android.R.id.background))
        (WidgetAction.entries + null).forEach { assertTrue("$it", openApp(app, it).isImmutable) }
        assertEquals("Mỗi nút một PendingIntent riêng", WidgetAction.entries.size + 1, (WidgetAction.entries + null).map { openApp(app, it) }.distinct().size)
    }

    private fun tap(root: View, id: Int): WidgetAction? {
        assertTrue(root.findViewById<View>(id).performClick())
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(MainActivity::class.java.name, intent.component!!.className)
        val needed = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        assertEquals(needed, intent.flags and needed)
        return WidgetAction.of(intent)
    }

    @Test
    fun onlyKnownActionsAreAccepted() {
        WidgetAction.entries.forEach { assertEquals(it, WidgetAction.of(Intent(it.id))) }
        listOf(null, Intent(), Intent(Intent.ACTION_MAIN), Intent(Intent.ACTION_VIEW), Intent("ADD_EXPENSE"),
            Intent(WidgetAction.ADD_EXPENSE.id.lowercase()), Intent(WidgetAction.ADD_EXPENSE.id + " "), Intent("vn.qltc.sokysu.widget.DELETE_ALL"),
        ).forEach { assertNull("$it", WidgetAction.of(it)) }
        assertNull("Mở lại từ Recents không được lặp lại yêu cầu cũ",
            WidgetAction.of(Intent(WidgetAction.ADD_EXPENSE.id).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)))
    }

    /** Smallest cells, common phones, a stretched one; at the text sizes Android offers. */
    @Test
    fun nothingIsCutOffAtAnySizeOrTextScale() {
        val long = listOf(spent(1_234_567_890, currency = "VND"))
        val week = (0L..6L).map { today.minusDays(it).toString() }
        val sizes = listOf(SizeF(110f, 110f), SMALL, SizeF(229f, 110f), SizeF(230f, 110f), SizeF(250f, 130f), SizeF(300f, 150f), MEDIUM, SizeF(400f, 320f))
        for (scale in listOf(1f, 1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            for (lang in AppLang.entries) for (size in sizes) {
                val s = stringsFor(lang)
                listOf(face(long, lang = lang), face(long, 9_876_543_210, lang = lang, checks = week), face(long, 1_000, lang = lang), face(noLimit, 2_000, lang = lang),
                    face(noLimit, 25_000, hidden = true, lang = lang)).forEach { checkLayout(show(it, size, s), "$scale $lang $size ${it.title}") }
            }
        }
    }

    private fun checkLayout(root: View, where: String) {
        val density = app.resources.displayMetrics.density
        root.all().filter { it.seen() }.forEach { view ->
            val name = where + " " + runCatching { app.resources.getResourceEntryName(view.id) }.getOrDefault("?")
            val parent = view.parent as View
            assertTrue("$name lọt khung", view === root || view.left >= 0 && view.top >= 0 && view.right <= parent.width && view.bottom <= parent.height)
            if (view is TextView) {
                assertEquals("$name một dòng", 1, view.lineCount)
                assertEquals("$name bị cắt bằng dấu …", 0, view.layout.getEllipsisCount(0))
                assertTrue("$name tràn ngang", view.layout.getLineWidth(0) <= view.width - view.paddingLeft - view.paddingRight + 1)
                assertTrue("$name tràn dọc", view.layout.height <= view.height + density)
            }
            if (view is ImageView && view.drawable != null && view.scaleType == ImageView.ScaleType.FIT_CENTER)
                assertTrue("$name bị thu nhỏ", view.drawable.intrinsicWidth <= view.width + 1 && view.drawable.intrinsicHeight <= view.height - view.paddingTop - view.paddingBottom + 1)
            if (view.hasOnClickListeners()) assertTrue("$name nhỏ hơn 44dp", minOf(view.width, view.height) >= 44 * density - 1)
        }
    }

    /** Not View.isShown, which is always false without a window. */
    private fun View.seen(): Boolean = generateSequence(this) { it.parent as? View }.all { it.visibility == View.VISIBLE }

    @Test
    fun placedWidgetFollowsTheRealLedgerAndSettings() = runBlocking {
        app.getSharedPreferences(AppLang.PREFS, 0).edit().putString(AppLang.KEY, AppLang.EN.code).commit()
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        LedgerWidget.refresh(app)
        assertTrue("Chưa có widget thì không hẹn giờ", alarms.scheduledAlarms.isEmpty())
        place()
        LedgerWidget.refresh(app)
        assertEquals("SPENT TODAY", text(R.id.widget_title))
        alarms.scheduledAlarms.single().let {
            assertEquals("Không đánh thức máy", AlarmManager.RTC, it.type)
            assertTrue("Không phải chuông chính xác", it.windowLengthMs > 0)
        }
        LedgerWidget.watch(app)
        LedgerWidget.watch(app)
        val dao = LedgerDatabase.open(app).ledger()
        val now = LocalDate.now()
        val entry = spent(1_250, now)
        dao.upsert(entry); await("ghi") { text(R.id.widget_figure) == moneyText(1_250, "EUR") }
        dao.upsert(entry.copy(amount = 2_000)); await("sửa") { text(R.id.widget_figure) == moneyText(2_000, "EUR") }
        dao.upsert(entry.copy(kind = Kind.VOID.name)); await("hủy, sổ trống thì về tiền mặc định như màn Hôm nay") { text(R.id.widget_figure) == moneyText(0, defaultCurrency) }
        dao.upsert(entry)
        dao.upsert(spent(1, now.withDayOfMonth(1).minusDays(1)))
        dao.upsert(Goal("EUR", amount = 1_000)); await("đặt hạn mức") { text(R.id.widget_figure) == moneyText(250, "EUR") }
        dao.deleteGoal("EUR", ""); await("bỏ hạn mức") { text(R.id.widget_figure) == moneyText(1_250, "EUR") }
        assertEquals("Close day", text(R.id.widget_close))
        dao.upsert(DayCheck(now.toString())); await("chốt sổ") { text(R.id.widget_close) == "Closed" }
        LedgerWidget.hide(app, true); await("ẩn số") { text(R.id.widget_figure) == "Amount hidden" }
        LedgerWidget.hide(app, false)
        app.getSharedPreferences(AppLang.PREFS, 0).edit().putString(AppLang.KEY, AppLang.VI.code).apply()
        await("đổi ngôn ngữ") { text(R.id.widget_close) == "Đã chốt" && text(R.id.widget_figure) == moneyText(1_250, "EUR") }
        assertEquals("Vẽ lại nhiều lần vẫn chỉ một lần hẹn", 1, alarms.scheduledAlarms.size)
    }

    @Test
    fun theWidgetWearsTheSkinOfTheApp() = runBlocking {
        place()
        for (skin in listOf(Skin.BLOCK, Skin.CLASSIC, Skin.BLOCK)) {
            Skin.save(app, skin)
            LedgerWidget.refresh(app)
            // Only this skin draws the number as a picture.
            assertEquals(skin == Skin.BLOCK, manager.getViewFor(id).findViewById<View>(R.id.widget_figure) is ImageView)
        }
    }

    /** Nothing watches the ledger here, so only the broadcast itself can bring the new amount in. */
    @Test
    fun rebootClockChangesAndMidnightRedrawWithoutTheApp() = runBlocking {
        place()
        LedgerWidget.refresh(app)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val dao = LedgerDatabase.open(app).ledger()
        val entry = spent(100, LocalDate.now())
        listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, null).forEachIndexed { i, action ->
            dao.upsert(entry.copy(amount = 1_000L + i))
            if (action == null) alarms.scheduledAlarms.single {
                shadowOf(it.operation!!).savedIntent.component?.className == LedgerWidget::class.java.name
            }.operation!!.send() else app.sendBroadcast(Intent(action))
            await(action ?: "nửa đêm") { text(R.id.widget_figure) == moneyText(1_000L + i, "EUR") }
        }
    }

    /** Every state on a launcher's grey, light and dark; the pictures for the widget picker of Android 11 and older come from here. */
    /** Every kind with a full ledger and with an empty one, in the sizes people place them, on a light and a dark launcher. */
    @Test
    fun everyBoard() {
        val sample = sampleLedger(today)
        val savings = listOf(Saving(name = "Du lịch mùa thu", currency = "EUR", target = 60_000, saved = 27_500), Saving(name = "Máy ảnh", currency = "EUR", target = 90_000, saved = 90_000),
            Saving(name = "Quỹ dự phòng", currency = "VND", target = 50_000_000, saved = 12_500_000))
        val cards = sample.cards
        val rules = sample.cards.filterNot { it.prepaid }.map { Preference(CARD_DUE_PREFIX + it.id, encodeDueRule(CardDueRule(20, 26))) }
        val sizes = listOf(SizeF(358f, 176f), SizeF(172f, 172f), SizeF(250f, 110f), SizeF(110f, 110f), SizeF(358f, 270f))
        for (mode in listOf("night", "notnight")) {
            RuntimeEnvironment.setQualifiers("vi-$mode-xhdpi")
            Skin.save(app, Skin.BLOCK)
            fun data(full: Boolean, hidden: Boolean = false) = if (!full) WidgetData(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), Exchange(), emptyList(), emptyList(), today, vi, hidden)
                else WidgetData(sample.entries, cards, emptyList(), sample.goals, sample.checks.map { it.date }, Exchange(), savings, rules, today, vi, hidden)
            fun board(kind: WidgetKind, data: WidgetData, size: SizeF) = frame(kind.draw(app, data, size).apply(app as Context, FrameLayout(app)), size)
            val views = WidgetKind.entries.drop(1).flatMap { kind ->
                (if (kind == WidgetKind.QUICK) listOf(SizeF(358f, 74f), SizeF(250f, 50f), SizeF(110f, 50f)) + sizes.take(3) else sizes).map { board(kind, data(true), it) } + board(kind, data(false), SizeF(250f, 110f))
            } + board(WidgetKind.MONTH, data(true, hidden = true), sizes[0]) + board(WidgetKind.CARDS, data(true, hidden = true), sizes[0])
            sheet("boards-$mode", views, if (mode == "night") 0xFF5B6468.toInt() else 0xFFA9B2B6.toInt())
        }
    }

    /** Two, three and four cells of common launchers. */
    private val cells = listOf(SizeF(157f, 182f), SizeF(172f, 172f), SizeF(243f, 182f), SizeF(329f, 182f), SizeF(157f, 281f), SizeF(243f, 281f), SizeF(329f, 281f), SizeF(250f, 110f), SizeF(110f, 110f))

    /** The sample ledger with names of [prepaid] and [credit], the credit card first. */
    private fun sampled(prepaid: String = "Revolut", credit: String = "Visa Credit", goal: String = "Máy ảnh", times: Long = 1, currency: String = "EUR", lang: AppLang = AppLang.VI): WidgetData {
        val sample = sampleLedger(today)
        return WidgetData(
            sample.entries.map { it.copy(amount = it.amount * times, myShare = it.myShare?.times(times), currency = currency) },
            sample.cards.map { it.copy(name = if (it.prepaid) prepaid else credit, initial = it.initial * times, currency = currency) }.sortedBy { it.prepaid }, emptyList(),
            listOf(Goal(currency, amount = 80_000 * times)), emptyList(), Exchange(),
            listOf(Saving(name = goal, currency = currency, target = 60_000 * times, saved = 27_500 * times, due = "2027-06-30"), Saving(name = "Du lịch hè", currency = currency, target = 90_000 * times, saved = 90_000 * times)),
            sample.cards.filterNot { it.prepaid }.map { Preference(CARD_DUE_PREFIX + it.id, encodeDueRule(CardDueRule(20, 26))) }, today, stringsFor(lang), false,
        )
    }

    private fun board(kind: WidgetKind, data: WidgetData, size: SizeF) = onScreen(app, kind.draw(app, data, size), size)
    private fun View.texts(id: Int) = all().filter { it.id == id && it.seen() }.map { (it as TextView).text.toString() }

    @Test
    fun everyBoardFitsItsCells() {
        for ((scale, lang) in listOf(1f to AppLang.VI, 1.3f to AppLang.EN, 2f to AppLang.VI, 2f to AppLang.EN)) {
            RuntimeEnvironment.setFontScale(scale)
            for (data in listOf(sampled(lang = lang), sampled("Thẻ lương trả trước tên rất dài", "Techcombank Visa Signature", "Quỹ dự phòng khẩn cấp", 27_000, "VND", lang)))
                for (kind in WidgetKind.entries) for (size in cells) board(kind, data, size).let { root ->
                    checkLayout(app, root, "$kind $scale $lang $size")
                    root.all().filter { it.seen() && it is TextView && it.id in listOf(R.id.widget_tag, R.id.widget_title, R.id.widget_alarm, R.id.widget_row_label) }.forEach {
                        assertTrue("$kind $scale $lang $size chữ quá nhỏ: ${(it as TextView).text}", it.textSize / app.resources.displayMetrics.density >= 8.9f)
                    }
                }
        }
    }

    /** What the user did not type, and names of an ordinary length, are read in full; longer names lose their end, never what follows them. */
    @Test
    fun namesAreCutLastAndTailsNever() {
        for (size in cells.filter { it.height > 150 }) {
            for (kind in listOf(WidgetKind.CATEGORIES, WidgetKind.SAVINGS, WidgetKind.UPCOMING)) board(kind, sampled(credit = "Visa"), size).let { root ->
                (root.texts(R.id.widget_row_label) + root.texts(R.id.widget_tag)).forEach { assertFalse("$kind $size: $it", '…' in it) }
            }
            board(WidgetKind.CARDS, sampled(credit = "Techcombank Visa Signature"), size).texts(R.id.widget_tag).single().let { assertTrue("$size: $it", it.endsWith("ĐÃ CHI")) }
            board(WidgetKind.SAVINGS, sampled(goal = "Quỹ dự phòng khẩn cấp gia đình"), size).texts(R.id.widget_row_label).first().let { assertTrue("$size: $it", size.width < 300 || it.endsWith("45%")) }
        }
        val paint = TextPaint().apply { textSize = 100f }
        val whole = "Du lịch Nhật Bản · 46%"
        assertEquals(whole, withTail("Du lịch Nhật Bản", "46%", paint, paint.measureText(whole)))
        withTail("Du lịch Nhật Bản", "46%", paint, paint.measureText(whole) * .7f).let { assertTrue(it, it.startsWith("Du l") && it.endsWith("… · 46%") && " …" !in it) }
        assertEquals("Không còn chỗ cho tên", "46%", withTail("Du lịch Nhật Bản", "46%", paint, paint.measureText("D… · 46%")))
    }

    /** Several goals are a list of all of them. A single one says what is missing and what that takes, as its page does. */
    @Test
    fun savingsAreAListAndASingleGoalSaysMore() {
        fun rows(saving: Saving, size: SizeF, others: Int = 0) = WidgetData(noLimit, emptyList(), emptyList(), emptyList(), emptyList(), Exchange(),
            listOf(saving) + List(others) { Saving(name = "Khác $it", currency = "EUR", target = 90_000, saved = 9_000) }, emptyList(), today, vi, false).let { board(WidgetKind.SAVINGS, it, size).texts(R.id.widget_row_label) }
        val trip = Saving(name = "Du lịch", currency = "EUR", target = 60_000, saved = 27_500, due = "2027-06-30")
        val (wide, high) = SizeF(329f, 182f) to SizeF(329f, 281f)
        assertEquals(listOf("Còn thiếu", "Mỗi tháng"), rows(trip, wide))
        assertEquals(listOf("Còn thiếu", "Mỗi tháng", "Hạn", "Đích"), rows(trip, high))
        assertEquals(listOf("Du lịch · 45%", "Khác 0 · 10%"), rows(trip, wide, others = 1))
        assertEquals("Dư chỗ thì mỗi khoản thêm một dòng", listOf("Du lịch · 45%", "Còn thiếu", "Khác 0 · 10%", "Còn thiếu"), rows(trip, high, others = 1))
        assertEquals("Ba khoản thì bỏ số tổng để đủ chỗ", listOf("Du lịch · 45%", "Khác 0 · 10%", "Khác 1 · 10%"), rows(trip, wide, others = 2))
        assertEquals(listOf("Du lịch", "Khác 0"), rows(trip, SizeF(157f, 182f), others = 1))
        fun of(saved: Long, target: Long, currency: String = "EUR") = WidgetData(noLimit, emptyList(), emptyList(), emptyList(), emptyList(), Exchange(), emptyList(), emptyList(), today, vi, false)
            .ofTarget(Saving(name = "x", currency = currency, target = target, saved = saved)).let { it.full.replace('\u00a0', ' ') to it.brief.replace('\u00a0', ' ') }
        assertEquals("275 / 600 €" to "275 / 600 €", of(27_500, 60_000))
        assertEquals("Có xu lẻ thì ghi đủ", "275,40 / 600 €" to "275 / 600 €", of(27_540, 60_000))
        assertEquals("74.250.000 / 162.000.000 ₫" to "74,2 / 162 tr ₫", of(74_250_000, 162_000_000, "VND"))
        assertEquals("950.000 / 1.200.000.000 ₫" to "950K / 1,2 tỷ ₫", of(950_000, 1_200_000_000, "VND"))
        assertEquals(listOf("Còn thiếu", "Đích"), rows(trip.copy(due = ""), high))
        assertEquals(listOf("Còn thiếu", "Trễ hạn", "Đích"), rows(trip.copy(due = "2026-11-30"), high))
        assertEquals(listOf("Đã đủ"), rows(trip.copy(saved = 60_000), high))
    }

    /** A comma and the letters of "tỷ" reach below the digits. */
    @Test
    fun numbersAreNotCutOffAtTheirFoot() {
        assertEquals("1" to ",8 tỷ ₫", splitBrief("1,8 tỷ ₫"))
        assertEquals("Ngày thì giữ nguyên", "20.12" to "", splitBrief("20.12"))
        fun check(text: String) = figure(app, text, 100f, 2_000f).let { figure ->
            val last = figure.image.height - 1
            assertTrue("$text bị xén chân", (0 until figure.image.width).none { figure.image.getPixel(it, last) ushr 24 > 40 })
            assertTrue("$text", figure.tall <= figure.image.height)
        }
        listOf("1,8 tỷ ₫", "678,44 €", "6", "128").forEach(::check)
        NumberStyle.current = NumberStyle.COMMAS
        listOf("1,831,788 ₫", "1,234.56 €", "1.8 tỷ ₫").forEach(::check)
    }

    @Test
    fun theFlameStaysOnItsSlab() {
        for (size in cells) {
            val picture = (board(WidgetKind.STREAK, sampled(), size).findViewById<ImageView>(R.id.widget_figure).drawable as android.graphics.drawable.BitmapDrawable).bitmap
            fun ink(x: Int) = (0 until picture.height).any { picture.getPixel(x, it) == 0xFF222222.toInt() }
            assertFalse("$size chạm mép trái", ink(4))
            if (size.width >= 220) assertFalse("$size lấn sang các ngày", ink((size.width * .5f * 2).toInt()))
            else assertFalse("$size chạm mép phải", ink(picture.width - 5))
        }
    }

    @Test
    fun allNineFollowSkinAndLanguage() {
        for (lang in AppLang.entries) for (mode in listOf("night", "notnight")) {
            RuntimeEnvironment.setQualifiers("${lang.code}-$mode-xhdpi")
            val data = WidgetData(noLimit, emptyList(), emptyList(), emptyList(), emptyList(), Exchange(),
                emptyList(), emptyList(), today, stringsFor(lang), false)
            WidgetKind.entries.forEach { kind ->
                Skin.save(app, Skin.CLASSIC)
                val classic = kind.draw(app, data, MEDIUM)
                Skin.save(app, Skin.BLOCK)
                val block = kind.draw(app, data, MEDIUM)
                assertTrue(app.resources.getResourceEntryName(block.layoutId).startsWith("khoi_"))
                assertFalse(classic.layoutId == block.layoutId)
                val view = frame(block.apply(app as Context, FrameLayout(app)), MEDIUM)
                picture("nine-${lang.code}-$mode-${kind.name}", view)
            }
        }
    }

    @Test
    fun drawsEveryState() {
        val before = spent(3_000, today.minusDays(2))
        val week = (0L..6L).map { today.minusDays(it).toString() }
        for (mode in listOf("notnight", "night")) for (lang in AppLang.entries) {
            RuntimeEnvironment.setQualifiers((if (lang == AppLang.VI) "vi" else "en") + "-$mode-xhdpi")
            val s = stringsFor(lang)
            val faces = listOf(
                face(listOf(spent(61_240, today.minusDays(2))), 80_000, lang = lang), face(listOf(before, spent(400)), 25_000, lang = lang, checks = week),
                face(listOf(before, spent(1_250)), 25_000, lang = lang, checks = week.drop(1)), face(listOf(before, spent(1_250)), 4_000, lang = lang),
                face(listOf(before, spent(400)), 25_000, hidden = true, lang = lang), face(noLimit, lang = lang), face(emptyList(), lang = lang),
                face(listOf(spent(1_234_567_890, currency = "VND")), 9_876_543_210, lang = lang),
            )
            val views = faces.flatMap { face -> listOf(SizeF(358f, 176f), SizeF(172f, 172f), SizeF(230f, 110f), SizeF(110f, 110f)).map { show(face, it, s) } } +
                sample() + show(faces[1], SizeF(400f, 320f), s)
            sheet("widget-${lang.code}-$mode", views, if (mode == "night") 0xFF33393C.toInt() else 0xFFA9B2B6.toInt())
            picture("widget_preview-${lang.code}-$mode", sample())
        }
    }

    /** What the widget picker shows. */
    private fun sample() = frame(LayoutInflater.from(app).inflate(R.layout.khoi_medium, null), MEDIUM)

    private fun sheet(name: String, views: List<View>, back: Int) = save(name, 2_260, 5_000) { canvas ->
        canvas.drawColor(back)
        var x = 20f; var y = 20f; var tall = 0
        views.forEach { view ->
            if (x + view.width > 2_250) { x = 20f; y += tall + 20; tall = 0 }
            canvas.save(); canvas.translate(x, y); rounded(canvas, view); canvas.restore()
            x += view.width + 20; tall = maxOf(tall, view.height)
        }
    }

    private fun picture(name: String, view: View) = save(name, view.width, view.height) { rounded(it, view) }

    /** A software canvas ignores clipToOutline, which the launcher does. */
    private fun rounded(canvas: Canvas, view: View) {
        val radius = 16 * app.resources.displayMetrics.density
        canvas.clipPath(Path().apply { addRoundRect(0f, 0f, view.width.toFloat(), view.height.toFloat(), radius, radius, Path.Direction.CW) })
        view.draw(canvas)
    }

    private fun save(name: String, width: Int, height: Int, draw: (Canvas) -> Unit) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
        val folder = File(System.getenv("EF_SHOTS") ?: "build/ef-shots").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val manager get() = shadowOf(AppWidgetManager.getInstance(app))
    private var id = 0

    private fun place() {
        id = manager.createWidget(LedgerWidget::class.java, R.layout.widget_loading)
        AppWidgetManager.getInstance(app).updateAppWidgetOptions(id, Bundle().apply { putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(MEDIUM)) })
    }

    /** The number is a picture in the kit's digits, so what it says is its description. */
    private fun text(view: Int) = manager.getViewFor(id).findViewById<View>(view)?.let { if (it is TextView) it.text else it.contentDescription }?.toString()

    private fun await(what: String, check: () -> Boolean) {
        val end = System.currentTimeMillis() + 8_000
        while (!check()) {
            assertTrue("$what, đang là ${text(R.id.widget_title)} ${text(R.id.widget_figure)}", System.currentTimeMillis() < end)
            shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(20)
        }
    }

    @Test
    fun nextRedrawIsTheFirstMomentOfTomorrow() {
        fun next(zone: String, year: Int, month: Int, day: Int, hour: Int, minute: Int) =
            LedgerWidget.nextDay(ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneId.of(zone))).toLocalDateTime().toString()
        assertEquals("2027-01-01T00:00", next("Asia/Ho_Chi_Minh", 2026, 12, 31, 23, 59))
        assertEquals("2026-03-02T00:00", next("Europe/Berlin", 2026, 3, 1, 0, 0))
        assertEquals("Nửa đêm bị bỏ qua khi đổi giờ", "2018-11-04T01:00", next("America/Sao_Paulo", 2018, 11, 3, 22, 0))
    }

    @Test
    fun drawsEachSizeTheLauncherReports() {
        fun drawn(options: Bundle) = mutableListOf<SizeF>().also { seen ->
            everySize(options) { seen += it; widgetViews(app, face(noLimit), it, en) }
        }
        val sizes = arrayListOf(SizeF(165f, 180f), SizeF(330f, 120f), SizeF(165f, 180f))
        assertEquals(sizes.distinct(), drawn(Bundle().apply { putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, sizes) }))
        assertEquals("Launcher không báo cỡ vẫn có bản nhỏ và vừa", listOf(110f, 250f, 250f), drawn(Bundle()).map { it.width })
        assertFalse(drawn(Bundle()).isEmpty())
    }

    private fun show(face: WidgetFace, size: SizeF, s: vn.qltc.sokysu.ui.AppStrings): View = frame(widgetViews(app, face, size, s).apply(app as Context, FrameLayout(app)), size)

    private fun frame(root: View, size: SizeF): View {
        val density = app.resources.displayMetrics.density
        fun exact(dp: Float) = MeasureSpec.makeMeasureSpec((dp * density).toInt(), MeasureSpec.EXACTLY)
        // Shrinking text settles on the second pass, exactly as it does on screen.
        repeat(2) { root.measure(exact(size.width), exact(size.height)); root.layout(0, 0, root.measuredWidth, root.measuredHeight) }
        return FrameLayout(app).apply { addView(root); layout(0, 0, root.width, root.height) }.getChildAt(0)
    }

    private fun View.all(): List<View> =
        listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()

    private companion object {
        val SMALL = SizeF(165f, 180f)
        val MEDIUM = SizeF(330f, 180f)
    }
}
