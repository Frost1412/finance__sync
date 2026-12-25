package vn.qltc.sokysu.widget

import android.app.AlarmManager
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
import vn.qltc.sokysu.R
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.CardType
import vn.qltc.sokysu.data.CategoryBook
import vn.qltc.sokysu.data.CATEGORY_PREF
import vn.qltc.sokysu.data.CustomCategory
import vn.qltc.sokysu.data.DayCheck
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerDatabase
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.Preference
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.duePrefKey
import vn.qltc.sokysu.data.encodeDueRule
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.stringsFor
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "xhdpi")
class MoreWidgetsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val today = LocalDate.of(2026, 12, 10)
    private val visa = WalletCard(id = "visa", name = "Visa", currency = "EUR", type = CardType.POSTPAID.name)
    private val vnd = WalletCard(id = "vnd", name = "Thẻ lương trả trước tên rất dài", currency = "VND", initial = 1_234_567_890)

    @Before @After
    fun forgetTheLedger() = runBlocking {
        fun field(type: Class<*>, name: String) = type.getDeclaredField(name).apply { isAccessible = true }
        (field(LedgerWidget::class.java, "watching").get(null) as Job?)?.cancelAndJoin()
        field(LedgerWidget::class.java, "watched").set(null, null)
        field(LedgerDatabase::class.java, "shared").set(null, null)
        NumberStyle.current = NumberStyle.DOTS
    }

    private fun spent(amount: Long, date: LocalDate = today, category: String = "Ăn uống", currency: String = "EUR", kind: Kind = Kind.EXPENSE, name: String = "Quán", card: String = "") =
        Entry(date = date.toString(), time = "12:00", amount = amount, currency = currency, merchant = name, category = category, kind = kind.name, cardId = card)

    private val ledger = listOf(
        spent(1_250, name = "Phúc Long"), spent(8_000, today.minusDays(1), "Siêu thị", card = "visa"), spent(2_000, today.minusDays(3), "Di chuyển"),
        spent(500, today.minusDays(3), "Siêu thị", kind = Kind.REFUND), spent(200_000, today.minusDays(5), "Lương", kind = Kind.INCOME),
    ) + (1L..3L).map { spent(999, today.plusDays(4).minusMonths(it), "Giải trí", name = "Netflix") }

    private fun data(
        entries: List<Entry> = ledger, hidden: Boolean = false, lang: AppLang = AppLang.VI, checks: List<String> = emptyList(), exchange: Exchange = Exchange(),
        savings: List<Saving> = listOf(Saving(name = "Về quê", currency = "EUR", target = 100_000, saved = 25_000)),
        cards: List<WalletCard> = listOf(vnd, visa),
        prefs: List<Preference> = listOf(Preference(duePrefKey("visa"), encodeDueRule(CardDueRule(28, 12)))),
    ) = WidgetData(entries, cards, emptyList(), emptyList(), checks, exchange, savings, prefs, today, stringsFor(lang), hidden)

    private fun show(kind: WidgetKind, data: WidgetData, size: SizeF) = onScreen(app, kind.draw(app, data, size), size)
    private fun View.said() = all().filter { it.seen() }.flatMap { listOfNotNull((it as? TextView)?.text?.toString(), it.contentDescription?.toString()) }

    @Test
    fun everyListSaysWhatItsScreenSays() {
        val data = data()
        categoriesFace(data).let { face ->
            assertEquals(listOf("Siêu thị", "Di chuyển", "Ăn uống"), face.rows.map(RowFace::label))
            assertEquals("Hoàn tiền được trừ khỏi tổng", moneyText(10_750, "EUR"), face.total!!.full)
        }
        cardsFace(data).let { face ->
            assertEquals(moneyText(1_234_567_890, "VND"), face.rows[0].value.full)
            assertEquals("Visa · đã chi" to moneyText(8_000, "EUR"), face.rows[1].label to face.rows[1].value.full)
        }
        recentFace(data).rows.let { rows ->
            assertEquals(listOf("12:00", "09.12", "07.12"), rows.take(3).map(RowFace::lead))
            assertEquals("−" + moneyText(1_250, "EUR"), rows[0].value.full)
            assertEquals("+" + moneyText(200_000, "EUR"), rows[4].value.full)
        }
        assertEquals(listOf("12.12" to "Trả thẻ Visa", "14.12" to "Netflix", "28.12" to "Visa chốt sao kê"), upcomingFace(data).rows.map { it.lead to it.label })
        assertEquals(.25f, savingsFace(data).rows.single().progress)
        monthFace(data).let {
            assertEquals(moneyText(10_750, "EUR"), it.figure.full)
            assertEquals("Tiền vào " + moneyText(200_000, "EUR"), it.detail)
            assertEquals(31, it.days.size)
        }
    }

    @Test
    fun otherCurrenciesAreConvertedOrNamed() {
        val mixed = listOf(spent(1_000), spent(2_000, today.minusDays(1)), spent(27_500_000, currency = "VND"))
        assertEquals("Chưa tính VND", monthFace(data(mixed)).detail)
        assertEquals(moneyText(3_000, "EUR"), monthFace(data(mixed)).figure.full)
        val priced = Exchange(listOf(Rate("VND", "27500", "EUR", "1", today.toString())), "EUR")
        assertEquals("≈\u00a0" + moneyText(103_000, "EUR"), monthFace(data(mixed, exchange = priced)).figure.full)
    }

    @Test
    fun hiddenAmountsAppearNowhere() {
        val secret = listOf("12,50", "80,00", "20,00", "107,50", "2.000,00", "1.234.567.890", "1,2 tỷ", "9,99", "250,00", "2K")
        for (kind in WidgetKind.entries) for (size in listOf(SizeF(180f, 110f), SizeF(330f, 260f))) for (lang in AppLang.entries) {
            val said = show(kind, data(hidden = true, lang = lang), size).said()
            secret.forEach { amount -> assertTrue("$kind lộ $amount: $said", said.none { amount in it }) }
        }
        assertTrue(show(WidgetKind.RECENT, data(hidden = true), SizeF(330f, 260f)).said().contains(MASK))
    }

    @Test
    fun nothingIsCutOffAtAnySizeOrTextScale() {
        val long = (0L..12L).map { spent(1_234_567_890, today.minusDays(it), listOf("Ăn uống", "Hóa đơn", "Một danh mục tự đặt rất là dài")[it.toInt() % 3], "VND", name = "Nhà hàng Hoàng Yến Phú Mỹ Hưng Quận 7", card = "vnd") }
        val book = Preference(CATEGORY_PREF, CategoryBook(listOf(CustomCategory("Một danh mục tự đặt rất là dài"))).json())
        val savings = (1..9).map { Saving(name = "Mục tiêu dài thật dài số $it", currency = "VND", target = 9_876_543_210, saved = 1_234_567_890) }
        for (scale in listOf(1f, 1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            for (lang in AppLang.entries) {
                val states = listOf(data(long, lang = lang, savings = savings, prefs = listOf(book), checks = (0L..6L).map { today.minusDays(it).toString() }),
                    data(emptyList(), lang = lang, savings = emptyList(), cards = emptyList(), prefs = emptyList()), data(hidden = true, lang = lang))
                for (kind in WidgetKind.entries - WidgetKind.DAY) for (size in sizes(kind)) states.forEachIndexed { i, state ->
                    checkLayout(app, show(kind, state, size), "$kind $scale $lang $size #$i")
                }
            }
        }
    }

    private fun sizes(kind: WidgetKind) = when (kind) {
        WidgetKind.QUICK -> listOf(SizeF(110f, 50f), SizeF(180f, 56f), SizeF(250f, 72f), SizeF(330f, 110f), SizeF(400f, 200f))
        WidgetKind.MONTH, WidgetKind.STREAK -> listOf(SizeF(110f, 110f), SizeF(165f, 180f), SizeF(250f, 110f), SizeF(330f, 180f), SizeF(400f, 320f))
        else -> listOf(SizeF(180f, 110f), SizeF(250f, 110f), SizeF(300f, 150f), SizeF(330f, 180f), SizeF(400f, 320f))
    }

    @Test
    fun buttonsOpenTheRightScreenAndCategory() {
        val root = show(WidgetKind.QUICK, data(), SizeF(330f, 110f))
        fun tapped(view: View): WidgetRequest? { assertTrue(view.performClick()); return WidgetRequest.of(shadowOf(app).nextStartedActivity) }
        fun row(id: Int) = root.findViewById<ViewGroup>(id).let { group -> (0 until group.childCount).map { tapped(group.getChildAt(it)) } }
        assertEquals(listOf(WidgetAction.ADD_EXPENSE, WidgetAction.ADD_INCOME, WidgetAction.CLOSE_DAY), row(R.id.widget_quick_main).map { it!!.action })
        val shortcuts = row(R.id.widget_quick_first)
        assertEquals("Danh mục hay dùng đứng trước", "Giải trí", shortcuts.first()!!.category)
        assertEquals(4, shortcuts.distinct().size)
        assertTrue(shortcuts.all { it!!.action == WidgetAction.ADD_EXPENSE })
        val opens = mapOf(WidgetKind.MONTH to WidgetAction.ANALYSIS, WidgetKind.CATEGORIES to WidgetAction.ANALYSIS, WidgetKind.CARDS to WidgetAction.CARDS,
            WidgetKind.RECENT to WidgetAction.JOURNAL, WidgetKind.UPCOMING to WidgetAction.CARDS, WidgetKind.SAVINGS to WidgetAction.GOALS, WidgetKind.STREAK to null)
        opens.forEach { (kind, action) -> assertEquals("$kind", action, tapped(show(kind, data(), SizeF(330f, 180f)).findViewById(android.R.id.background))?.action) }
        val streak = show(WidgetKind.STREAK, data(), SizeF(165f, 180f))
        assertEquals(WidgetAction.CLOSE_DAY, tapped(streak.findViewById(R.id.widget_close))?.action)
        val closed = show(WidgetKind.STREAK, data(checks = listOf(today.toString())), SizeF(165f, 180f))
        assertNull(tapped(closed.findViewById(R.id.widget_close)))
    }

    @Test
    fun aCategoryOnlyComesFromOurOwnAddress() {
        fun of(data: String, action: WidgetAction = WidgetAction.ADD_EXPENSE) = WidgetRequest.of(Intent(action.id, Uri.parse(data)))
        assertEquals(WidgetRequest(WidgetAction.ADD_EXPENSE, "Ăn uống"), WidgetRequest.of(Intent(WidgetAction.ADD_EXPENSE.id, WidgetRequest.data("Ăn uống"))))
        assertEquals("", of("https://example.com/x")!!.category)
        assertEquals("", of("sokysu://category/x", WidgetAction.JOURNAL)!!.category)
        assertNull(WidgetRequest.of(Intent(Intent.ACTION_VIEW, Uri.parse("sokysu://category/x"))))
    }

    /** Eight kinds share one alarm and one reading of the ledger. */
    @Test
    @Suppress("DEPRECATION")
    fun everyKindIsDrawnFromTheRealLedger() = runBlocking {
        app.getSharedPreferences(AppLang.PREFS, 0).edit().putString(AppLang.KEY, AppLang.VI.code).commit()
        val dao = LedgerDatabase.open(app).ledger()
        val now = LocalDate.now()
        dao.upsert(spent(1_250, now, name = "Phúc Long"))
        dao.upsert(DayCheck(now.toString()))
        dao.upsert(Saving(name = "Về quê", currency = "EUR", target = 100_000, saved = 25_000))
        dao.upsert(visa)
        val manager = AppWidgetManager.getInstance(app)
        val ids = WidgetKind.entries.associateWith { kind ->
            shadowOf(manager).createWidget(kind.provider, R.layout.widget_loading).also { id ->
                manager.updateAppWidgetOptions(id, Bundle().apply { putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(330f, 180f))) })
            }
        }
        LedgerWidget.refresh(app)
        fun texts(kind: WidgetKind) = shadowOf(manager).getViewFor(ids.getValue(kind)).said()
        assertTrue("Phúc Long" in texts(WidgetKind.RECENT))
        assertTrue("Ăn uống" in texts(WidgetKind.CATEGORIES))
        assertTrue("Về quê" in texts(WidgetKind.SAVINGS))
        assertTrue("Đã chốt hôm nay" in texts(WidgetKind.STREAK))
        assertTrue(moneyText(1_250, "EUR") in texts(WidgetKind.MONTH))
        assertTrue("Visa · đã chi" in texts(WidgetKind.CARDS))
        assertEquals(1, shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
        app.getSharedPreferences(AppLang.PREFS, 0).edit().putString(NumberStyle.KEY, NumberStyle.COMMAS.name).commit()
        LedgerWidget.refresh(app, WidgetKind.MONTH)
        assertTrue("Widget theo cách viết số đã chọn", texts(WidgetKind.MONTH).any { "12.50" in it })
    }

    @Test
    fun everyKindHasItsReceiverAndPicture() {
        val receivers = app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_RECEIVERS).receivers!!.map { it.name }
        WidgetKind.entries.forEach { kind ->
            assertTrue("$kind", kind.provider.name in receivers)
            assertEquals(kind.takeIf { it != WidgetKind.DAY }, WidgetKind.of(kind.provider.getDeclaredConstructor().newInstance()))
        }
        assertEquals(WidgetKind.entries.size, WidgetKind.entries.map { it.preview }.distinct().size)
    }
}
