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
import vn.qltc.sokysu.widget.everySize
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
