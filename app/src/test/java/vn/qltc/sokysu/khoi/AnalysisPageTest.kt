package vn.qltc.sokysu.khoi

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.DashboardRange
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Goal
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.Rate
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.analyze
import vn.qltc.sokysu.data.insights
import vn.qltc.sokysu.data.lessThanUsual
import vn.qltc.sokysu.data.windowOf
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfNavBar
import vn.qltc.sokysu.khoi.ef.EfScreen
import vn.qltc.sokysu.khoi.ef.EfTab
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.GuideStore
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.stringsFor
import vn.qltc.sokysu.ui.viStrings

/** Analysis, monthly goals and the limit form: how they look on every kind of ledger, and that pressing things does what it says. */
class AnalysisPageTest : AppShots() {
    private val revolut = WalletCard(id = "revolut", name = "Revolut", currency = "EUR", initial = 34_000)
    private val visa = WalletCard(id = "visa", name = "Visa Credit", currency = "EUR", type = "POSTPAID")
    private var serial = 0

    private fun entry(
        date: String, merchant: String, amount: Long, category: String = OTHER, card: WalletCard? = null, currency: String = "EUR", kind: Kind = Kind.EXPENSE,
        method: PayMethod = PayMethod.MONEY, share: Long? = null,
    ) = Entry(
        id = "e${serial++}", date = date, time = "12:00", merchant = merchant, amount = amount, currency = currency, category = category, kind = kind.name,
        cardId = card?.id ?: method.id, cardName = card?.name ?: method.storedName, split = share != null, myShare = share,
    )

    private fun ledger(entries: List<Entry>, goals: List<Goal> = emptyList(), exchange: Exchange = Exchange()) =
        Snapshot(index = LedgerIndex(entries.sortedByDescending { it.date }, listOf(revolut, visa), emptyList(), today), goals = goals, exchange = exchange, loaded = true)

    private val limits = listOf(Goal("EUR", amount = 80_000), Goal("EUR", "Ăn uống", 18_000), Goal("EUR", "Mua sắm", 12_000))

    /** The ledger behind the approved pictures, so that the two can be held side by side. */
    private val december = listOf(
        "1|Café am Markt|Ăn uống|520|R", "2|REWE City|Siêu thị|3420|R", "3|Café am Markt|Ăn uống|520|R", "4|Pho Viet|Ăn uống|2690|R", "4|Café am Markt|Ăn uống|520|R",
        "5|Edeka|Siêu thị|5830|R", "5|Thalia|Mua sắm|800|R", "8|Café am Markt|Ăn uống|520|R", "9|REWE City|Siêu thị|2275|R", "10|Café am Markt|Ăn uống|520|R",
        "11|Trattoria Aurora|Ăn uống|2730|R", "11|Café am Markt|Ăn uống|520|R", "12|Edeka|Siêu thị|3106|R", "13|Imbiss 36|Ăn uống|1250|V", "14|BVG|Di chuyển|2390|R",
        "15|Vodafone|Hóa đơn|2999|V", "17|dm-drogerie|Sức khỏe|2490|R", "18|Lidl|Siêu thị|5420|R", "19|Netflix|Giải trí|1499|V", "20|IKEA|Mua sắm|12495|V",
        "21|Kino im Hof|Giải trí|1500|V", "23|Edeka|Siêu thị|6250|R", "24|Deutsche Bahn|Di chuyển|3840|V", "25|Trattoria Aurora|Ăn uống|1550|R", "25|Rossmann|Mua sắm|1185|?",
        "25|REWE City|Siêu thị|2890|V", "25|Kiosk 24|Khác|340|C", "25|Café am Markt|Ăn uống|520|C",
    ).map { line ->
        val (day, place, category, amount, way) = line.split("|")
        val card = when (way) { "R" -> revolut; "V" -> visa; else -> null }
        entry("2026-12-%02d".format(day.toInt()), place, amount.toLong(), category, card).let { if (way == "?") it.copy(cardId = "", cardRaw = "Visa •• 4021", cardName = "Unknown Card") else it }
    }
    private val november = listOf(
        0, 520, 3140, 1140, 520, 3250, 5480, 0, 2240, 520, 0, 2672, 2890, 4690, 2999, 0, 520, 3040, 1499, 3520, 3970, 2200, 0, 520, 0, 1450, 0, 5259, 0, 1720,
    ).flatMapIndexed { i, amount ->
        val date = "2026-11-%02d".format(i + 1)
        when {
            amount == 0 || i in listOf(14, 18) -> emptyList()
            i == 27 -> listOf(entry(date, "Lidl", 4160, "Siêu thị", revolut))
            i == 8 -> listOf(entry(date, "Uniqlo", amount.toLong(), "Mua sắm", revolut))
            i == 17 || i == 3 -> listOf(entry(date, "BVG", amount.toLong(), "Di chuyển", revolut))
            i in listOf(5, 6, 13, 19, 21) -> listOf(entry(date, "Lidl", amount.toLong(), "Siêu thị", revolut))
            else -> listOf(entry(date, if (amount == 520) "Café am Markt" else "Pho Viet", amount.toLong(), "Ăn uống", revolut))
        }
    }
    private val bills = (9..11).flatMap { month ->
        listOf(entry("2026-%02d-15".format(month), "Vodafone", 2999, "Hóa đơn", visa), entry("2026-%02d-19".format(month), "Netflix", 1499, "Giải trí", visa), entry("2026-%02d-28".format(month), "Spotify", 1099, "Giải trí", visa))
    }
    private val pay = (10..12).map { entry("2026-$it-01", "Studio Nord", 145_000, "Lương", kind = Kind.INCOME) }
    private val whole = december + november + bills + pay + entry("2026-10-31", "Pho Viet", 4400, "Ăn uống", revolut) +
        entry("2026-12-10", "Nạp tiền", 20_000, OTHER, revolut, kind = Kind.TOPUP)
    private val approved = ledger(whole, limits)
    private val young = ledger(december.filter { it.date >= "2026-12-19" }, limits.take(1))

    /** Everything real ledgers have and pictures do not: millions, long names, three currencies, one of them without a rate, a refund, a gap in income. */
    private val crowded = ledger(
        whole.filter { it.effectiveKind == Kind.EXPENSE && it.date >= "2026-10-31" }.map { it.copy(id = "v" + it.id, amount = it.amount / 10 * 2500, currency = "VND", merchant = if (it.merchant == "IKEA") "Trung tâm nội thất và đồ gia dụng Phú Mỹ Hưng" else it.merchant) } +
            pay.map { it.copy(id = "v" + it.id, amount = 21_500_000, currency = "VND") } + december.take(6).map { it.copy(id = "x" + it.id, split = true, myShare = it.amount / 2) } +
            entry("2026-12-12", "Amazon", 1800, "Mua sắm", currency = "USD") + entry("2026-11-12", "Amazon", 900, "Mua sắm", currency = "USD") +
            entry("2026-12-22", "Uniqlo", 1_250_000, "Mua sắm", currency = "VND", kind = Kind.REFUND) + entry("2026-12-10", "Nạp tiền", 2_000_000, currency = "VND", kind = Kind.TOPUP),
        listOf(Goal("VND", amount = 15_000_000), Goal("VND", "Ăn uống", 2_500_000), Goal("VND", "Mua sắm", 3_000_000), Goal("EUR", amount = 20_000)),
        Exchange(listOf(Rate("EUR", "1", "VND", "27500", "2026-12-20")), "VND"),
    )

    private lateinit var screen: ComponentActivity

    /** Measures what changed since the last frame. Without a picture being taken nothing asks for that here, and new list items would stay unseen. */
    @OptIn(ExperimentalComposeUiApi::class)
    private fun fresh() {
        fun composed(view: View): List<RootForTest> =
            (if (view is RootForTest) listOf(view) else emptyList()) + if (view is ViewGroup) (0 until view.childCount).flatMap { composed(view.getChildAt(it)) } else emptyList()
        (listOf(screen.window.decorView) + ShadowDialog.getShownDialogs().filter { it.isShowing }.map { it.window!!.decorView }).flatMap(::composed).forEach { it.measureAndLayoutForTest() }
    }

    /** Amounts hold their sign with a space that does not break. */
    private fun kept(text: String) = text.replace(Regex("(?<=\\d) (?=[€$₫])"), "\u00a0")
    private fun look(text: String): Boolean { fresh(); return sees(kept(text)) }
    private fun tap(text: String) { fresh(); press(kept(text)); fresh() }
    /** Presses keys by their whole face, since "7" is also part of many amounts. */
    private fun type(vararg keys: String) = keys.forEach { key ->
        fresh()
        (nodes().firstOrNull { SemanticsActions.OnClick in it.config && it.words() == key }
            ?: error("Không có phím $key. Đang có: " + nodes().filter { SemanticsActions.OnClick in it.config }.joinToString(" | ") { it.words() })).config[SemanticsActions.OnClick].action!!()
        settle(100)
    }
    private fun wait(ready: () -> Boolean) = await { fresh(); ready() }

    private val heard = mutableListOf<String>()
    private val act = AnalysisActions(
        { heard += "add" }, { heard += "day $it" }, { heard += "card $it" }, { heard += "entry ${it.entryId}" },
        { heard += "journal ${it.query}|${it.category}|${it.flow}|${it.from}|${it.to}" }, { heard += "rate $it" },
    )

    private fun put(dark: Boolean, lang: AppLang, content: @Composable () -> Unit) = show(dark, lang, content).also { screen = it }

    private fun page(dark: Boolean, lang: AppLang, content: @Composable () -> Unit): ComponentActivity = put(dark, lang) {
        val s = LocalStrings.current
        val tabs = listOf(EfTab(s.tabDashboard, EfIcons.Home), EfTab(s.tabJournal, EfIcons.Bill), EfTab(s.pick("Phân tích", "Analysis"), EfIcons.Chart), EfTab(s.tabCards, EfIcons.CreditCard))
        EfScreen(bottomBar = { EfNavBar(tabs, 2, {}, EfTab(s.pick("Ghi", "Log"), EfIcons.Plus), {}) }) { Box(Modifier.fillMaxSize()) { content() } }
    }

    private fun analysis(state: Snapshot, dark: Boolean = true, lang: AppLang = AppLang.VI): ComponentActivity {
        val activity = page(dark, lang) {
            var own by remember { mutableStateOf(true) }
            AnalysisScreen(state, remember { overview(state, lang) }, today, own, { own = it }, remember { GuideStore(app) }, act)
        }
        if (state.activeEntries.isNotEmpty()) wait { nodes().any { node -> listOf("ĐÃ CHI", "SPENT").any { it in node.words() } } }
        return activity
    }

    /** Lets the figures of another period arrive, which are worked out on another thread. */
    private fun turn(text: String, until: String) { tap(text); wait { look(until) } }

    private fun form(state: Snapshot, goal: Goal, dark: Boolean = true, lang: AppLang = AppLang.VI) =
        put(dark, lang) { GoalForm(remember { LedgerModel(app) }, state, remember { overview(state, lang) }, goal, today) {} }

    private fun tabs(tag: String) {
        shot("$tag-1-tong-quan")
        tap("Tiền đi đâu"); shot("$tag-2-danh-muc")
        tap("Nơi chi"); shot("$tag-3-noi-chi")
        tap("Cách trả"); shot("$tag-4-cach-tra")
        tap("Nhịp chi"); shot("$tag-5-nhip-chi")
        tap("Vào và ra"); shot("$tag-6-vao-ra")
        tap("Tổng quan")
    }

    private fun everyScreen(tag: String, dark: Boolean) {
        analysis(approved, dark)
        tabs(tag)
        turn("Năm", "ĐÃ CHI NĂM NAY"); shot("$tag-7-nam")
        turn("7 ngày", "7 NGÀY QUA"); shot("$tag-7-tuan")
        analysis(young, dark); shot("$tag-8-so-moi")
        analysis(crowded, dark); tap("Cách tính"); shot("$tag-9-cach-tinh")
        page(dark, AppLang.VI) { GoalsScreen(remember { overview(approved) }, emptyList(), today, {}, {}, {}, {}, {}) }; shot("$tag-a-muc-tieu")
        form(approved, Goal("EUR", "Siêu thị", 0), dark); tap("Vừa sức"); shot("$tag-b-han-muc")
    }

    private fun stress(tag: String, lang: AppLang = AppLang.VI) {
        fun s(vi: String, en: String) = if (lang == AppLang.VI) vi else en
        analysis(crowded, lang = lang)
        shot("$tag-dong-1")
        tap(s("Tiền đi đâu", "Where to")); shot("$tag-dong-2")
        tap(s("Nơi chi", "Place")); shot("$tag-dong-3")
        tap(s("Nhịp chi", "Rhythm")); shot("$tag-dong-5")
        tap(s("Vào và ra", "In and out")); shot("$tag-dong-6")
        tap(s("Tổng quan", "Overview"))
        tap(s("Cách tính", "What is counted")); tap(s("Tất cả", "All")); shot("$tag-dong-9")
        tap(s("Đóng", "Close")); wait { look("≈") }
        turn(s("Năm", "Year"), s("ĐÃ CHI NĂM NAY", "SPENT THIS YEAR")); shot("$tag-dong-7")
        page(true, lang) { GoalsScreen(remember { overview(crowded, lang) }, emptyList(), today, {}, {}, {}, {}, {}) }; shot("$tag-dong-a")
        form(crowded, Goal("VND", "Ăn uống", 0), lang = lang); tap(s("Vừa sức", "Steady")); shot("$tag-dong-b")
        form(crowded, Goal("VND", amount = 15_000_000), lang = lang); shot("$tag-dong-c")
    }

    @Test fun asApprovedOnDark() = everyScreen("toi", true)
    @Test fun asApprovedOnLight() = everyScreen("sang", false)
    @Test @Config(qualifiers = "w390dp-h1700dp-xhdpi") fun downToTheEnd() {
        analysis(approved); tap("Cuối tháng"); tabs("dai")
        analysis(ledger(whole.filter { it.date >= "2026-12-04" }, limits), dark = false); shot("dai-so-moi-22")
        stress("dai")
    }
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun onASmallPhone() {
        analysis(approved, dark = false); tabs("nho")
        form(approved, Goal("EUR", "Siêu thị", 0), dark = false); tap("Vừa sức"); shot("nho-b-han-muc")
        stress("nho")
    }
    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi") fun withLargeText() {
        RuntimeEnvironment.setFontScale(1.3f)
        analysis(approved); tabs("to")
        page(true, AppLang.VI) { GoalsScreen(remember { overview(approved) }, emptyList(), today, {}, {}, {}, {}, {}) }; shot("to-a-muc-tieu")
        stress("to", AppLang.EN)
    }

    @Test fun emptyAndUnusualLedgersStillSaySomething() {
        analysis(ledger(emptyList())); shot("la-trong")
        tap("Ghi khoản đầu tiên")
        assertEquals("add", heard.single())
        page(true, AppLang.VI) { GoalsScreen(remember { overview(ledger(emptyList())) }, emptyList(), today, {}, {}, {}, {}, {}) }; shot("la-trong-muc-tieu")
        assertTrue(look("Đặt hạn mức tháng"))
        // One entry only, no limit, nothing to compare with.
        analysis(ledger(listOf(entry("2026-12-25", "Kiosk 24", 500)))); tabs("la-mot")
        // Spent beyond income, and hardly anything spent of it.
        analysis(ledger(december + entry("2026-12-01", "Studio Nord", 50_000, "Lương", kind = Kind.INCOME))); tap("Vào và ra"); shot("la-vuot-thu")
        assertTrue(look("CHI NHIỀU HƠN THU: 205,89 €"))
        analysis(ledger(december.take(3) + entry("2026-12-01", "Studio Nord", 145_000, "Lương", kind = Kind.INCOME))); tap("Vào và ra"); shot("la-chi-it")
        analysis(ledger(december + entry("2026-12-01", "Studio Nord", 85_000, "Lương", kind = Kind.INCOME))); tap("Vào và ra"); shot("la-gan-het")
        // A month with nothing in it still lets one walk back to the others.
        analysis(ledger(november)); assertTrue(look("Chưa có giao dịch bằng EUR")); shot("la-thang-trong")
        turn("Kỳ trước", "ĐÃ CHI THÁNG 11"); shot("la-thang-truoc")
        turn("Kỳ sau", "ĐÃ CHI THÁNG NÀY")
        assertFalse(nodes().any { "Kỳ sau" in it.words() })
    }

    @Test fun barsOpenWhatIsBehindThem() {
        analysis(sample)
        tap("IKEA: lớn khác thường"); assertTrue(heard.last().startsWith("entry demo-"))
        analysis(approved)
        tap("Mua sắm tăng nhiều nhất"); assertEquals("journal |Mua sắm|EXPENSE|2026-12-01|2026-12-25", heard.last())
        tap("Sắp đến hạn: Spotify"); assertEquals("journal Spotify||||", heard.last())
        tap("Tiền đi đâu"); tap("Siêu thị"); assertEquals("journal |Siêu thị|EXPENSE|2026-12-01|2026-12-25", heard.last())
        tap("Nơi chi"); tap("Edeka"); assertEquals("journal Edeka|||2026-12-01|2026-12-25", heard.last())
        tap("Cách trả"); tap("Revolut"); assertEquals("card revolut", heard.last())
        tap("Nhịp chi"); tap("Ngày 5: "); tap("Thứ Bảy · 2 giao dịch"); assertEquals("day 2026-12-05", heard.last())
        tap("Vào và ra"); tap("Tiền vào"); assertEquals("journal ||INCOME|2026-12-01|2026-12-25", heard.last())
        tap("Vodafone"); assertEquals("journal Vodafone||||", heard.last())
        tap("Tổng quan")
        turn("7 ngày", "7 NGÀY QUA"); tap("Chủ nhật: "); tap("Chủ nhật · 1 giao dịch"); assertEquals("day 2026-12-20", heard.last())
        turn("Năm", "ĐÃ CHI NĂM NAY"); tap("Tháng 11: "); turn("Tháng 11 · ", "ĐÃ CHI THÁNG 11")
    }

    @Test fun draggingTheChartReadsAnyDay() {
        val activity = analysis(approved)
        fun chart() = nodes(merged = false).first { "Tổng dồn theo ngày" in it.words() }
        assertTrue(kept("Đến ngày 25: 705,89 €, tháng trước 453,30 €, hạn mức 800 €, cuối tháng khoảng 826,76 €") in chart().words())
        val box = chart().boundsInWindow
        val start = SystemClock.uptimeMillis()
        fun touch(action: Int, part: Float) {
            MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, box.left + box.width * part, box.center.y, 0).let { activity.window.decorView.dispatchTouchEvent(it); it.recycle() }
            settle(48)
        }
        touch(MotionEvent.ACTION_DOWN, .7f)
        for (part in listOf(.65f, .6f, .5f, .42f)) touch(MotionEvent.ACTION_MOVE, part)
        touch(MotionEvent.ACTION_UP, .42f)
        val read = Regex("Đến ngày (\\d+)").find(chart().words())!!.groupValues[1].toInt()
        assertTrue("Đang ở ngày $read", read in 9..13)
        shot("keo-bieu-do")
        // A screen reader moves the same mark without a finger on it.
        chart().config[SemanticsActions.SetProgress].action!!(5f); settle()
        assertTrue(kept("Đến ngày 5: 143,00 €") in chart().words())
    }

    @Test fun countingFollowsTheChoiceOfMoney() {
        analysis(crowded)
        assertTrue(look("Chỉ tính VND")); assertFalse(look("≈"))
        tap("Cách tính"); tap("Tất cả"); tap("Tổng hóa đơn"); tap("Đóng")
        wait { look("Gộp mọi loại tiền") && look("Thiếu tỷ giá USD") }
        tap("Chưa tính 18,00 $"); assertEquals("rate USD", heard.last())
        tap("Cách tính"); assertTrue(look("1 EUR = 27.500 ₫")); assertTrue(look("Cùng kỳ tháng trước: chi 9,00 $"))
        tap("1 EUR = 27.500 ₫"); assertEquals("rate EUR", heard.last())
        assertFalse("Tấm đóng lại trước khi mở màn nhập tỷ giá", look("Tỷ giá đang dùng"))
        tap("Tiền đi đâu"); assertTrue(look("hoàn tiền"))
        tap("Vào và ra"); assertTrue(look("Hoàn tiền, đã trừ ở tiền ra")); assertTrue(look("Nạp thẻ, không tính thu chi"))
    }

    /** The page words its notes itself; it must never miss one the rest of the app would show, or invent one. */
    @Test fun notesAreTheSameFindingsAsEverywhereElse() {
        for (state in listOf(sample, approved, young, crowded, ledger(december.map { it.copy(category = OTHER) }, limits.map { it.copy(amount = 20_000) })))
            for (range in DashboardRange.entries) for (offset in 0 downTo -1) {
                val currency = overview(state).currency
                val data = analyze(state.activeEntries, state.cards, windowOf(range, today, offset), currency, own = true)
                val budget = overview(state).budget?.takeIf { range == DashboardRange.MONTH && offset == 0 && it.spent == data.net }
                val told = insights(data, budget, viStrings)
                val shown = notes(data, budget, viStrings, Figures(currency, viStrings), act) {}
                val heading = if (budget != null && data.forecast?.early == false && !budget.over) 1 else 0
                assertEquals("$range $offset ${told.map { it.title }} / ${shown.map { it.title }}", told.size - heading, shown.size)
            }
    }

    /** Rounded further, 13.432.500 ₫ would give two levels of 12.000.000 ₫ and call one of them 5% less. */
    @Test fun suggestedLevelsDifferAndKeepTheirPercentage() {
        fun levels(usual: Long) = listOf(5, 10, 20).map { lessThanUsual(usual, it) }
        assertEquals(listOf(12_800_000L, 12_100_000L, 10_800_000L), levels(13_432_500))
        assertEquals(listOf(68_000L, 64_000L, 57_000L), levels(71_414))
        assertEquals(listOf(114L, 108L, 96L), levels(120))
    }

    @Test fun millionsAreNamedInTheLanguageOfThePage() {
        val english = Figures("VND", stringsFor(AppLang.EN))
        assertEquals("1,3\u00a0tr", Figures("VND", viStrings).brief(1_300_000))
        assertEquals("1,3M", english.brief(1_300_000))
        assertEquals("+2,5B", english.beside(2_500_000_000, "+"))
        assertEquals("30M", english.compact(30_000_000))
    }

    @Test fun theAppRemembersTheTab() {
        val model = LedgerModel(app).apply { setLanguage(AppLang.VI) }
        runBlocking { model.showDemo() }
        put(true, AppLang.VI) { LedgerApp(model) }
        wait { model.snapshot.value.demo && model.snapshot.value.loaded && model.overview.value != null && look("Phân tích") }
        tap("Phân tích"); wait { look("ĐÃ CHI") }
        tap("Tiền đi đâu"); tap("Nơi chi"); assertTrue(look("Nơi chi nhiều nhất"))
        // Bought today in the sample ledger, so it is there on the first of a month too.
        tap("REWE City"); wait { !look("Nơi chi nhiều nhất") }
        tap("Phân tích"); wait { look("Nơi chi nhiều nhất") }
    }

    /** The two screens as the app joins them, on a real ledger, without the page that leads there. */
    @Test fun limitsAreChangedAddedAndRemoved() {
        val model = LedgerModel(app)
        runBlocking { model.showDemo() }
        page(true, AppLang.VI) {
            val state by model.snapshot.collectAsStateWithLifecycle()
            val view by model.overview.collectAsStateWithLifecycle()
            val day by model.today.collectAsStateWithLifecycle()
            var open by remember { mutableStateOf<Goal?>(null) }
            view?.takeIf { state.demo }?.let { overview ->
                // Covered pages are silent in the app as well.
                Box(if (open == null) Modifier else Modifier.clearAndSetSemantics {}) { GoalsScreen(overview, state.savings, day, { heard += "rate $it" }, { open = it }, {}, {}, { heard += "back" }) }
                open?.let { goal -> key(goal) { GoalForm(model, state, overview, goal, day) { open = null } } }
            }
        }
        wait { look("Đổi hạn mức tháng") }
        val goals = { model.snapshot.value.goals.associate { it.category to it.amount } }
        tap("Đổi hạn mức tháng"); type("7", "5", "0")
        tap("Lưu hạn mức"); wait { goals()[""] == 75_000L && !look("Lưu hạn mức") }
        tap("Mua sắm"); tap("Bỏ hạn mức"); wait { "Mua sắm" !in goals() && !look("Lưu hạn mức") }
        tap("Thêm"); tap("Di chuyển")
        assertTrue(nodes().any { "Nhập số tiền" in it.words() && SemanticsProperties.Disabled in it.config })
        type("9", "0", ",", "5", "1", "Xóa một số"); tap("Lưu hạn mức"); wait { goals()["Di chuyển"] == 9_050L && !look("Lưu hạn mức") }
        // Another currency starts from an empty amount.
        tap("Thêm"); type("8"); tap("loại tiền"); shot("chon-loai-tien"); tap("VND"); assertTrue(look("0 ₫"))
        type("5", "000", "000"); tap("Lưu hạn mức")
        wait { model.snapshot.value.goals.any { it.currency == "VND" && it.amount == 5_000_000L } && !look("Lưu hạn mức") }
        tap("Thêm"); tap("Đóng"); tap("Quay lại"); assertEquals("back", heard.last())
    }

    @Test fun filterPayerAndCategories() {
        analysis(approved)
        tap("Lọc")
        tap("Trả bằng")
        tap("Revolut")
        tap("Ăn uống")
        shot("analysis-exclude")
        tap("Bỏ lọc")
        wait { !look("Bỏ lọc") }
    }

    @Test fun savingAndWithdrawal() {
        val model = LedgerModel(app)
        runBlocking { model.showDemo() }
        put(true, AppLang.VI) { SavingForm(model, null, "EUR") {} }
        wait { model.snapshot.value.demo && model.snapshot.value.loaded }
        super.type("Để dành cho", "Du lịch mùa thu")
        type("6", "0", "0")
        shot("saving-goal")
        tap("Lưu mục tiêu")
        fun saved() = model.snapshot.value.savings.firstOrNull { it.name == "Du lịch mùa thu" }
        wait { saved() != null }
        val empty = saved()!!
        put(false, AppLang.VI) { SavingMoveForm(model, empty) {} }
        type("2", "0", "0")
        tap("Lưu giao dịch")
        wait { saved()?.saved == 20_000L }
        val funded = saved()!!
        put(true, AppLang.EN) { SavingMoveForm(model, funded) {} }
        tap("Take out")
        type("5"); type("0")
        shot("saving-withdraw-en")
        tap("Save entry")
        wait { saved()?.saved == 15_000L }
    }
}
