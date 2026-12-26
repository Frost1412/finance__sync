package vn.qltc.sokysu.khoi.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.util.SizeF
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBuild
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.data.CARD_DUE_PREFIX
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Preference
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.encodeDueRule
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.sampleLedger
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.stringsFor
import vn.qltc.sokysu.widget.Ahead
import vn.qltc.sokysu.widget.Amounts
import vn.qltc.sokysu.widget.COMMANDS
import vn.qltc.sokysu.widget.CategoryValue
import vn.qltc.sokysu.widget.DayNumber
import vn.qltc.sokysu.widget.Flow
import vn.qltc.sokysu.widget.GoalOrder
import vn.qltc.sokysu.widget.GoalValue
import vn.qltc.sokysu.widget.MonthLine
import vn.qltc.sokysu.widget.MonthNumber
import vn.qltc.sokysu.widget.Part
import vn.qltc.sokysu.widget.Shortcuts
import vn.qltc.sokysu.widget.WidgetAction
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.WidgetKind
import vn.qltc.sokysu.widget.WidgetSetup
import vn.qltc.sokysu.widget.WidgetSetups
import vn.qltc.sokysu.widget.all
import vn.qltc.sokysu.widget.checkLayout
import vn.qltc.sokysu.widget.onScreen
import vn.qltc.sokysu.widget.seen

/** What was chosen for a widget is what it shows, and what was not chosen stays as it always was. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "xhdpi")
class SetupTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 24)
    private val sample = sampleLedger(today)
    private val wide = SizeF(329f, 182f)
    private val high = SizeF(329f, 281f)
    private val narrow = SizeF(157f, 182f)
    private val goals = listOf(
        Saving("he", "Du lịch hè", "EUR", 120_000, 78_000, "2027-06-30"), Saving("anh", "Máy ảnh", "EUR", 90_000, 31_500, "2027-03-31"), Saving("quy", "Quỹ dự phòng", "EUR", 300_000, 120_000),
        Saving("xe", "Xe đạp", "EUR", 40_000, 40_000, "2026-12-30"),
    )

    @Before fun skin() = Skin.save(app, Skin.BLOCK)
    @After fun anyPhone() = ShadowBuild.reset()

    private fun data(setup: WidgetSetup = WidgetSetup(), times: Long = 1, currency: String = "EUR", lang: AppLang = AppLang.VI, hidden: Boolean = false, limit: Boolean = true) = WidgetData(
        sample.entries.map { it.copy(amount = it.amount * times, myShare = it.myShare?.times(times), currency = currency) }, sample.cards.map { it.copy(initial = it.initial * times, currency = currency) }, emptyList(),
        if (limit) listOf(Goal(currency, amount = 135_000 * times)) else emptyList(), sample.checks.map { it.date }, Exchange(), goals.map { it.copy(currency = currency, target = it.target * times, saved = it.saved * times) },
        sample.cards.filterNot { it.prepaid }.map { Preference(CARD_DUE_PREFIX + it.id, encodeDueRule(CardDueRule(20, 28))) }, today, stringsFor(lang), hidden,
    ).with(setup)

    private fun board(kind: WidgetKind, data: WidgetData, size: SizeF) = onScreen(app, kind.draw(app, data, size), size)
    private fun View.texts(vararg ids: Int) = all().filter { it.id in ids && it.seen() }.map { ((it as? TextView)?.text ?: it.contentDescription).toString().replace('\u00a0', ' ') }
    private fun rows(kind: WidgetKind, setup: WidgetSetup, size: SizeF = high) = board(kind, data(setup), size).texts(R.id.widget_row_label)
    private fun number(kind: WidgetKind, setup: WidgetSetup, size: SizeF = wide, data: WidgetData = data(setup)) = board(kind, data, size).texts(R.id.widget_figure).single()
    private fun buttons(kind: WidgetKind, setup: WidgetSetup, size: SizeF = wide) = board(kind, data(setup), size).texts(R.id.widget_command)

    // ——— Keeping ———

    @Test fun whatWasChosenCanBeReadAgain() {
        assertEquals("{}", WidgetSetup().encode())
        val much = WidgetSetup(
            DayNumber.MONTH, MonthNumber.LEFT, MonthLine.NONE, DashboardRange.YEAR, CategoryValue.BOTH, GoalOrder.DUE, GoalValue.SHARE, Flow.IN, Ahead.WEEK, Shortcuts.OWN, Amounts.HIDE,
            Part.entries.toSet(), listOf(WidgetAction.CLOSE_DAY, WidgetAction.ADD_EXPENSE), listOf("b", "a \"x\"", "Ăn uống"), setOf("a \"x\""),
        )
        assertEquals(much, WidgetSetup.decode(much.encode()))
        assertEquals("Không nút nào khác với nút mặc định", emptyList<WidgetAction>(), WidgetSetup.decode(WidgetSetup(buttons = emptyList()).encode()).buttons)
        listOf(null, "", "x", "[]", """{"day":"TOMORROW","off":["NOTHING",3],"buttons":["DELETE_ALL"],"amounts":7}""").forEach { text ->
            assertEquals("$text", WidgetSetup(), WidgetSetup.decode(text).copy(buttons = null))
        }
        assertTrue("Lệnh lạ không lên nút", WidgetSetup.decode("""{"buttons":["JOURNAL","DELETE_ALL"]}""").buttons!!.isEmpty())
    }

    @Test fun everyWidgetKeepsItsOwn() {
        val (one, two) = WidgetSetup(day = DayNumber.SPENT) to WidgetSetup(amounts = Amounts.HIDE)
        WidgetSetups.save(app, 7, one); WidgetSetups.save(app, 8, two)
        assertEquals(listOf(one, two, WidgetSetup()), listOf(7, 8, 9).map { WidgetSetups.load(app, it) })
        // Two widgets may swap their numbers when a phone is restored.
        WidgetSetups.follow(app, Intent(AppWidgetManager.ACTION_APPWIDGET_RESTORED).putExtra(AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS, intArrayOf(7, 8)).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(8, 21)))
        assertEquals(listOf(WidgetSetup(), one, two), listOf(7, 8, 21).map { WidgetSetups.load(app, it) })
        WidgetSetups.follow(app, Intent(AppWidgetManager.ACTION_APPWIDGET_DELETED).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 21))
        assertEquals("Gỡ widget thì gỡ luôn cài đặt", listOf(one, WidgetSetup()), listOf(8, 21).map { WidgetSetups.load(app, it) })
        WidgetSetups.save(app, 8, WidgetSetup())
        assertTrue("Mặc định thì không ghi gì", app.getSharedPreferences("widget_setups", 0).all.isEmpty())
    }

    @Test fun listsFollowTheUser() {
        fun ask(setup: WidgetSetup, vararg all: String) = setup.arrange(all.toList()) { it }
        assertEquals(listOf("a", "b", "c"), ask(WidgetSetup(), "a", "b", "c"))
        assertEquals("Thứ mới thêm đứng cuối", listOf("c", "a", "mới"), ask(WidgetSetup(order = listOf("c", "b", "a"), left = setOf("b")), "a", "b", "mới", "c"))
        val alone = WidgetSetup(order = listOf("a", "b", "c"), left = setOf("b", "c"))
        assertEquals("Widget riêng cho một khoản thì khoản mới không chen vào", listOf("a"), ask(alone, "a", "b", "c", "mới"))
        assertEquals("Khoản đó bị xóa thì không tự hiện khoản khác", emptyList<String>(), ask(alone, "b", "c", "mới"))
        assertEquals("Bỏ hết", emptyList<String>(), ask(WidgetSetup(order = listOf("a"), left = setOf("a")), "a"))
    }

    // ——— Showing ———

    @Test fun todayCountsWhatItIsAskedTo() {
        val budget = data().view.budget!!
        fun says(number: DayNumber, limit: Boolean = true, size: SizeF = wide) = board(WidgetKind.DAY, data(WidgetSetup(day = number), limit = limit), size).texts(R.id.widget_title, R.id.widget_figure)
        fun money(amount: Long) = budget.text(amount).replace('\u00a0', ' ')
        assertEquals(listOf(money(budget.leftToday), "HÔM NAY CÒN CHI ĐƯỢC"), says(DayNumber.LEFT))
        assertEquals(listOf(money(budget.spentToday), "HÔM NAY ĐÃ CHI"), says(DayNumber.SPENT))
        assertEquals(listOf(money(budget.remaining), "THÁNG NÀY CÒN"), says(DayNumber.MONTH))
        DayNumber.entries.forEach { assertEquals("Chưa có hạn mức thì luôn là số đã chi", "HÔM NAY ĐÃ CHI", says(it, limit = false)[1]) }

        val bare = board(WidgetKind.DAY, data(WidgetSetup(off = setOf(Part.BAR, Part.DETAIL, Part.STREAK), buttons = emptyList())), wide)
        listOf(R.id.widget_bar, R.id.widget_detail, R.id.widget_flame, R.id.widget_days, R.id.widget_close, R.id.widget_feet).forEach { assertFalse(app.resources.getResourceEntryName(it), bare.findViewById<View>(it).seen()) }
        assertTrue(bare.findViewById<View>(R.id.widget_streak).performClick())
        assertEquals("Không còn chuỗi thì mảng vàng chỉ mở app", null, WidgetAction.of(shadowOf(app).nextStartedActivity))
        assertEquals(listOf("Chốt sổ", "+ Tiền vào", "− Tiền ra"), buttons(WidgetKind.DAY, WidgetSetup(buttons = listOf(WidgetAction.CLOSE_DAY, WidgetAction.ADD_INCOME, WidgetAction.ADD_EXPENSE))))
    }

    @Test fun oneButtonFitsTheCornerOfASmallWidget() {
        fun corner(buttons: List<WidgetAction>?) = board(WidgetKind.DAY, data(WidgetSetup(buttons = buttons)), narrow).findViewById<View>(R.id.widget_out)
        fun tap(view: View): WidgetAction? { assertTrue(view.performClick()); return WidgetAction.of(shadowOf(app).nextStartedActivity) }
        assertEquals(WidgetAction.ADD_EXPENSE, tap(corner(null)))
        assertEquals(WidgetAction.CLOSE_DAY, tap(corner(listOf(WidgetAction.CLOSE_DAY, WidgetAction.ADD_INCOME))))
        assertEquals("Chốt sổ", corner(listOf(WidgetAction.CLOSE_DAY)).contentDescription)
        assertFalse(corner(emptyList()).seen())
    }

    @Test fun theMonthInThreeWays() {
        val whole = data()
        val (income, spent) = whole.income to whole.charts.net
        fun money(amount: Long) = moneyText(amount, "EUR").replace('\u00a0', ' ')
        assertEquals(money(spent), number(WidgetKind.MONTH, WidgetSetup()))
        assertEquals(money(income), number(WidgetKind.MONTH, WidgetSetup(month = MonthNumber.INCOME)))
        assertEquals(money(income - spent), number(WidgetKind.MONTH, WidgetSetup(month = MonthNumber.LEFT)))
        fun line(setup: WidgetSetup, size: SizeF = wide) = board(WidgetKind.MONTH, data(setup), size).texts(R.id.widget_detail)
        assertEquals("Dòng phụ không lặp lại số to", listOf("Đã chi ${money(spent)}"), line(WidgetSetup(month = MonthNumber.INCOME)))
        assertEquals(listOf("Vào ${money(income)} · ra ${money(spent)}"), line(WidgetSetup(month = MonthNumber.LEFT)))
        assertTrue(line(WidgetSetup(line = MonthLine.AVERAGE)).single().startsWith("Trung bình"))
        assertEquals(emptyList<String>(), line(WidgetSetup(line = MonthLine.NONE)))
        val bare = WidgetSetup(off = setOf(Part.CHART), buttons = listOf(WidgetAction.ADD_EXPENSE))
        assertFalse(board(WidgetKind.MONTH, data(bare), wide).findViewById<View>(R.id.widget_bars).seen())
        assertEquals("Bỏ biểu đồ thì dòng phụ vẫn còn", 1, line(bare).size); assertEquals(listOf("− Tiền ra"), buttons(WidgetKind.MONTH, bare))
    }

    @Test fun categoriesInOtherRangesAndForms() {
        val usual = rows(WidgetKind.CATEGORIES, WidgetSetup())
        val skipped = rows(WidgetKind.CATEGORIES, WidgetSetup(left = setOf(data().categories.first().label)))
        assertEquals("Bỏ một danh mục thì các dòng còn lại giữ thứ tự", usual.drop(1), skipped.take(usual.size - 1))
        assertEquals("Tổng vẫn tính đủ", number(WidgetKind.CATEGORIES, WidgetSetup()), number(WidgetKind.CATEGORIES, WidgetSetup(left = setOf(data().categories.first().label))))
        assertTrue("Tắt tổng thì mọi dòng ngang hàng", board(WidgetKind.CATEGORIES, data(WidgetSetup(off = setOf(Part.TOTAL))), wide).texts(R.id.widget_figure).isEmpty())
        val shares = board(WidgetKind.CATEGORIES, data(WidgetSetup(category = CategoryValue.SHARE)), high).texts(R.id.widget_row_value)
        assertTrue("$shares", shares.isNotEmpty() && shares.all { it.endsWith("%") } && shares.sumOf { it.dropLast(1).toInt() } <= 101)
        assertTrue(rows(WidgetKind.CATEGORIES, WidgetSetup(category = CategoryValue.BOTH)).all { it.endsWith("%") })
        DashboardRange.entries.forEach { range -> data(WidgetSetup(range = range)).let { assertTrue("$range", it.spending.charts.net > 0 && it.spending.values.size <= data(WidgetSetup(range = DashboardRange.YEAR)).spending.values.size) } }
        assertNotEquals(number(WidgetKind.CATEGORIES, WidgetSetup(range = DashboardRange.WEEK)), number(WidgetKind.CATEGORIES, WidgetSetup(range = DashboardRange.YEAR)))
        val none = data(WidgetSetup(left = data().allCategories.toSet()))
        assertEquals("Chưa chọn danh mục nào", board(WidgetKind.CATEGORIES, none, wide).texts(R.id.widget_empty).single())
    }

    @Test fun cardsInTheOrderOfTheUser() {
        val ids = data().allCards.map { it.id }
        val names = data().allCards.map { it.name }
        val turned = WidgetSetup(order = ids.reversed())
        assertEquals(names.last().uppercase(), board(WidgetKind.CARDS, data(turned), wide).texts(R.id.widget_tag).single().substringBefore(" · "))
        assertEquals(names.reversed(), rows(WidgetKind.CARDS, turned.copy(off = setOf(Part.FIRST))).map { it.substringBefore(" · ") })
        assertEquals("Chưa chọn thẻ nào", board(WidgetKind.CARDS, data(WidgetSetup(order = ids, left = ids.toSet())), wide).texts(R.id.widget_empty).single())
    }

    @Test fun entriesOfOneDirection() {
        assertTrue(data(WidgetSetup(flow = Flow.OUT)).recent.none { it.effectiveKind.name == "INCOME" })
        assertTrue(data(WidgetSetup(flow = Flow.IN)).recent.let { list -> list.isNotEmpty() && list.all { it.effectiveKind.name in listOf("INCOME", "REFUND") } })
        assertTrue(rows(WidgetKind.RECENT, WidgetSetup()).all { " · " in it }); assertTrue(rows(WidgetKind.RECENT, WidgetSetup(off = setOf(Part.TIME))).none { " · " in it })
        assertEquals(emptyList<String>(), buttons(WidgetKind.RECENT, WidgetSetup(buttons = emptyList())))
    }

    @Test fun onlyTheDatesThatWereAskedFor() {
        fun dates(setup: WidgetSetup) = data(setup).ahead
        assertTrue(dates(WidgetSetup()).size > dates(WidgetSetup(ahead = Ahead.WEEK)).size)
        assertTrue(dates(WidgetSetup(ahead = Ahead.WEEK)).all { it.date <= today.plusDays(7) })
        assertTrue(dates(WidgetSetup(off = setOf(Part.DUE, Part.STATEMENT))).let { list -> list.isNotEmpty() && list.all { it.kind.name == "BILL" } })
        val none = data(WidgetSetup(ahead = Ahead.WEEK, off = setOf(Part.BILL, Part.DUE, Part.STATEMENT)))
        assertEquals("Chưa có gì đến hạn trong 7 ngày tới", board(WidgetKind.UPCOMING, none, wide).texts(R.id.widget_empty).single())
    }

    @Test fun goalsInTheirOrderAndForm() {
        fun names(setup: WidgetSetup) = rows(WidgetKind.SAVINGS, setup).filter { "%" in it || it in goals.map(Saving::name) }.map { it.substringBefore(" · ") }
        assertEquals(listOf("Du lịch hè", "Máy ảnh", "Quỹ dự phòng", "Xe đạp"), names(WidgetSetup()))
        assertEquals("Khoản đã đủ đứng cuối", listOf("Du lịch hè", "Quỹ dự phòng", "Máy ảnh", "Xe đạp"), names(WidgetSetup(goals = GoalOrder.NEAREST)))
        assertEquals("Không có hạn đứng sau khoản có hạn", listOf("Máy ảnh", "Du lịch hè", "Quỹ dự phòng", "Xe đạp"), names(WidgetSetup(goals = GoalOrder.DUE)))
        assertEquals(listOf("Quỹ dự phòng", "Máy ảnh"), names(WidgetSetup(order = listOf("quy", "anh", "he", "xe"), left = setOf("he", "xe"))))
        fun values(says: GoalValue, size: SizeF = high) = board(WidgetKind.SAVINGS, data(WidgetSetup(goal = says)), size).texts(R.id.widget_row_value, R.id.widget_row_gain)
        assertEquals(listOf("420,00 €", "585,00 €", "1.800,00 €", "0,00 €"), values(GoalValue.MISSING)); assertEquals(listOf("65%", "35%", "40%", "100%"), values(GoalValue.SHARE))

        val alone = WidgetSetup(order = goals.map(Saving::id), left = setOf("anh", "quy", "xe"))
        assertEquals("Chừa một khoản thì hiện chi tiết", listOf("Còn thiếu", "Mỗi tháng", "Hạn", "Đích"), rows(WidgetKind.SAVINGS, alone)); assertEquals("780,00 €", number(WidgetKind.SAVINGS, alone))
        assertEquals(listOf("Đã có", "Mỗi tháng", "Hạn", "Đích"), rows(WidgetKind.SAVINGS, alone.copy(goal = GoalValue.MISSING))); assertEquals("420,00 €", number(WidgetKind.SAVINGS, alone.copy(goal = GoalValue.MISSING)))
        assertEquals("65%", number(WidgetKind.SAVINGS, alone.copy(goal = GoalValue.SHARE)))
        board(WidgetKind.SAVINGS, data(alone.copy(goal = GoalValue.SHARE)), wide).texts(R.id.widget_tag).single().let { assertEquals("Không ghi phần trăm hai lần", "DU LỊCH HÈ · ĐÃ CÓ", it) }
        assertTrue(board(WidgetKind.SAVINGS, data(WidgetSetup(order = goals.map(Saving::id), left = setOf("quy", "xe"), off = setOf(Part.TOTAL))), wide).texts(R.id.widget_figure).isEmpty())
    }

    @Test fun quickEntryWithOnesOwnButtons() {
        fun tiles(setup: WidgetSetup, size: SizeF) = board(WidgetKind.QUICK, data(setup), size).texts(R.id.widget_button_name)
        val often = data().allShortcuts
        assertEquals(listOf("Tiền ra", "Tiền vào", "Chốt sổ") + often.take(2), tiles(WidgetSetup(), SizeF(329f, 83f)))
        val own = WidgetSetup(shortcuts = Shortcuts.OWN, order = listOf("Giải trí", "Ăn uống") + (often - setOf("Giải trí", "Ăn uống")), left = (often - setOf("Giải trí", "Ăn uống")).toSet(), buttons = listOf(WidgetAction.CLOSE_DAY))
        assertEquals(listOf("Chốt sổ", "Giải trí", "Ăn uống"), tiles(own, SizeF(329f, 83f)))
        assertEquals("Không lệnh nào thì danh mục lên đầu", listOf("Giải trí", "Ăn uống"), tiles(own.copy(buttons = emptyList()), wide))
        assertEquals("Bỏ hết thì vẫn còn một nút", listOf("Tiền ra"), tiles(WidgetSetup(shortcuts = Shortcuts.OWN, order = often, left = often.toSet(), buttons = emptyList()), wide))
        assertEquals("Lần đầu tự chọn vẫn như cũ", tiles(WidgetSetup(), wide), tiles(WidgetSetup(shortcuts = Shortcuts.OWN, order = often, left = often.drop(8).toSet()), wide))
    }

    @Test fun amountsOfOneWidgetAreItsOwnMatter() {
        fun digits(kind: WidgetKind, setup: WidgetSetup, app: Boolean) = number(kind, setup, data = data(setup, hidden = app)).any(Char::isDigit)
        for (kind in listOf(WidgetKind.DAY, WidgetKind.MONTH, WidgetKind.CATEGORIES, WidgetKind.CARDS)) {
            assertEquals("$kind", listOf(true, false), listOf(false, true).map { digits(kind, WidgetSetup(), it) })
            assertFalse("$kind", digits(kind, WidgetSetup(amounts = Amounts.HIDE), false)); assertTrue("$kind", digits(kind, WidgetSetup(amounts = Amounts.SHOW), true))
        }
        Skin.save(app, Skin.CLASSIC)
        fun classic(setup: WidgetSetup) = onScreen(app, WidgetKind.CARDS.draw(app, data(setup), wide), wide).all().filterIsInstance<TextView>().filter { it.seen() }.joinToString(" ") { it.text }
        assertEquals("Kiểu Cổ điển chưa có cài đặt", classic(WidgetSetup()), classic(WidgetSetup(order = data().allCards.map { it.id }.reversed(), left = setOf(data().allCards.first().id))))
        assertFalse("nhưng số đã ẩn thì không lộ ra khi đổi giao diện", classic(WidgetSetup(amounts = Amounts.HIDE)).any(Char::isDigit))
    }

    /** What the page of settings says about the room is what is really there. */
    @Test fun theDrawingKnowsWhatItHadRoomFor() {
        fun shown(kind: WidgetKind, size: SizeF, setup: WidgetSetup = WidgetSetup()) = data(setup).also { kind.draw(app, it, size) }.shown
        assertTrue(shown(WidgetKind.DAY, wide).containsAll(listOf(Part.BAR, Part.DETAIL, Part.STREAK, WidgetAction.ADD_EXPENSE, WidgetAction.ADD_INCOME)))
        assertEquals(setOf<Any>(WidgetAction.ADD_EXPENSE), shown(WidgetKind.DAY, narrow))
        assertTrue(Part.TOTAL !in shown(WidgetKind.SAVINGS, wide)); assertTrue(shown(WidgetKind.SAVINGS, high).containsAll(goals.map(Saving::id) + Part.TOTAL))
        assertTrue(Part.WEEK in shown(WidgetKind.STREAK, wide)); assertTrue(Part.WEEK !in shown(WidgetKind.STREAK, narrow))
        assertTrue(WidgetAction.CLOSE_DAY !in shown(WidgetKind.CARDS, narrow, WidgetSetup(buttons = COMMANDS)))
    }

    // ——— Fitting ———

    /** Answers that change how much there is to fit in. */
    private val setups = listOf(
        WidgetSetup(day = DayNumber.SPENT, month = MonthNumber.INCOME, range = DashboardRange.YEAR, category = CategoryValue.BOTH, goal = GoalValue.MISSING, flow = Flow.OUT, buttons = COMMANDS.reversed()),
        WidgetSetup(day = DayNumber.MONTH, month = MonthNumber.LEFT, line = MonthLine.AVERAGE, range = DashboardRange.WEEK, category = CategoryValue.SHARE, goal = GoalValue.SHARE, flow = Flow.IN, off = Part.entries.toSet(), buttons = emptyList()),
        WidgetSetup(order = goals.map(Saving::id), left = goals.drop(1).map(Saving::id).toSet(), goal = GoalValue.MISSING, off = setOf(Part.STREAK, Part.CHART, Part.DETAIL), buttons = listOf(WidgetAction.CLOSE_DAY)),
        WidgetSetup(order = goals.map(Saving::id), left = goals.drop(1).map(Saving::id).toSet(), goal = GoalValue.SHARE, off = setOf(Part.BAR), buttons = listOf(WidgetAction.ADD_INCOME, WidgetAction.CLOSE_DAY)),
    )
    private val cells = listOf(narrow, SizeF(243f, 182f), wide, SizeF(157f, 281f), high, SizeF(250f, 110f), SizeF(110f, 110f))

    private fun fits(scale: Float, lang: AppLang, times: Long, currency: String) {
        RuntimeEnvironment.setFontScale(scale)
        fun fits(root: View, where: String) {
            checkLayout(app, root, where)
            root.findViewById<View>(R.id.widget_feet)?.takeIf { it.seen() }?.let { assertEquals("$where nút không nằm sát đáy", root.height, it.bottom) }
        }
        val wrong = setups.flatMap { setup -> listOf(false, true).flatMap { hidden -> data(setup, times, currency, lang, hidden).let { data -> WidgetKind.entries.flatMap { kind -> cells.mapNotNull { size ->
            runCatching { fits(board(kind, data, size), "$kind $size ${setups.indexOf(setup)} $hidden") }.exceptionOrNull()?.message
        } } } } }
        assertTrue("${wrong.size} chỗ không vừa ở $scale $lang $currency:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun everyAnswerFits() = fits(1f, AppLang.VI, 1, "EUR")
    @Test fun everyAnswerFitsInLongAmountsAndLargeText() = fits(1.3f, AppLang.EN, 27_000, "VND")
    @Test fun everyAnswerFitsInTheLargestText() = fits(2f, AppLang.VI, 27_000, "VND")

    @Test fun oneCellFollowsTheSameAnswers() {
        ShadowBuild.setManufacturer("HONOR")
        val (one, flat, tall) = Triple(SizeF(70f, 83f), SizeF(157f, 83f), SizeF(70f, 182f))
        fun part(kind: WidgetKind, setup: WidgetSetup, size: SizeF, id: Int) = onScreen(app, kind.draw(app, data(setup), size), size).findViewById<View>(id)
        fun tap(kind: WidgetKind, setup: WidgetSetup, size: SizeF, id: Int): WidgetAction? { assertTrue(part(kind, setup, size, id).performClick()); return WidgetAction.of(shadowOf(app).nextStartedActivity) }
        for (size in listOf(flat, tall)) {
            assertEquals(WidgetAction.CLOSE_DAY, tap(WidgetKind.DAY, WidgetSetup(buttons = listOf(WidgetAction.CLOSE_DAY)), size, R.id.cell_end))
            assertEquals(View.GONE, part(WidgetKind.DAY, WidgetSetup(buttons = emptyList()), size, R.id.cell_end).visibility)
            val turned = WidgetSetup(buttons = listOf(WidgetAction.ADD_INCOME, WidgetAction.CLOSE_DAY))
            assertEquals(listOf(WidgetAction.ADD_INCOME, WidgetAction.CLOSE_DAY), listOf(R.id.cell_main, R.id.cell_second).map { tap(WidgetKind.QUICK, turned, size, it) })
            assertEquals("Chuỗi không nút thì chỉ mở app", null, tap(WidgetKind.STREAK, WidgetSetup(buttons = emptyList()), size, R.id.cell_main))
        }
        part(WidgetKind.QUICK, WidgetSetup(buttons = emptyList()), one, R.id.cell_main).performClick()
        assertEquals("Không lệnh nào thì ô đơn là danh mục hay dùng nhất", data().allShortcuts.first(), shadowOf(app).nextStartedActivity.data?.lastPathSegment)
        assertTrue("65%" in part(WidgetKind.SAVINGS, WidgetSetup(off = setOf(Part.TOTAL)), one, R.id.cell_main).contentDescription)
        val last = data().allCards.last()
        assertTrue(part(WidgetKind.CARDS, WidgetSetup(order = data().allCards.map { it.id }.reversed()), one, R.id.cell_main).contentDescription.startsWith(last.name))
        for (setup in setups) for (kind in WidgetKind.entries) for (size in listOf(one, flat, tall, SizeF(243f, 83f), SizeF(329f, 83f), SizeF(70f, 281f), SizeF(157f, 58f))) kind.draw(app, data(setup), size)
    }

    /** Every widget with other answers than the usual ones, as Honor's launcher shows it, for looking at. */
    @Test fun answersForLookingAt() {
        ShadowBuild.setManufacturer("HONOR")
        for (mode in listOf("night", "notnight")) {
            RuntimeEnvironment.setQualifiers("vi-$mode-xhdpi")
            val sizes = listOf(wide, narrow, SizeF(157f, 83f), SizeF(70f, 83f), SizeF(70f, 182f))
            val rows = WidgetKind.entries.flatMap { kind -> setups.chunked(2).map { two -> two.flatMap { setup -> sizes.map { size ->
                val root = board(kind, data(setup), size)
                Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { image ->
                    Canvas(image).run { clipPath(Path().apply { addRoundRect(0f, 0f, image.width.toFloat(), image.height.toFloat(), 8f, 8f, Path.Direction.CW) }); root.draw(this) }
                }
            } } } }
            val sheet = Bitmap.createBitmap(rows.maxOf { row -> row.sumOf { it.width + 20 } } + 20, rows.sumOf { row -> row.maxOf { it.height } + 20 } + 20, Bitmap.Config.ARGB_8888)
            Canvas(sheet).run {
                drawColor(if (mode == "night") 0xFF3B4245.toInt() else 0xFFAAB3B7.toInt())
                var y = 20f
                rows.forEach { row -> var x = 20f; row.forEach { drawBitmap(it, x, y, null); x += it.width + 20 }; y += row.maxOf { it.height } + 20 }
            }
            File(File(System.getenv("EF_SHOTS") ?: "build/ef-shots").apply { mkdirs() }, "cach-chinh-$mode.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
