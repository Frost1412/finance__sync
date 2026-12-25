package vn.qltc.sokysu.ui

import android.Manifest
import android.content.Context
import android.os.LocaleList
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.LocalTime
import java.util.Currency
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.ConnectionStore
import vn.qltc.sokysu.data.Guide
import vn.qltc.sokysu.data.GuideStep
import vn.qltc.sokysu.data.NextMove
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.Wish
import vn.qltc.sokysu.data.budgetStatus
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.guideFor
import vn.qltc.sokysu.data.guideOf
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.ledgerStart
import vn.qltc.sokysu.data.perDay
import vn.qltc.sokysu.data.roughly
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount

/** A short tip where a feature is met for the first time after the guide. Each shows on one visit only. */
enum class Hint { QUICK, CLOSE_DAY, ANALYSIS }

/** Remembers the guide outside the database: it belongs to this installation, not to the ledger. */
class GuideStore(context: Context) {
    private val prefs = context.getSharedPreferences("onboarding", Context.MODE_PRIVATE)
    private val linked = ConnectionStore(context).linked
    private var saved by mutableStateOf(guideOf(prefs.getString("guide", null)))
    private var seen by mutableStateOf(prefs.getBoolean("seen", false))

    /** What the first entry starts with; later ones follow the entries before them. */
    val currency get() = saved?.run { currency.takeIf { passed(GuideStep.CURRENCY) } } ?: prefs.getString("currency", null)
    val method get() = saved?.run { method.takeIf { passed(GuideStep.METHOD) } } ?: prefs.getString("method", null)

    fun visible(state: Snapshot): Guide? = guideFor(
        saved, seen, loaded = state.loaded && !state.demo, logged = state.activeEntries.isNotEmpty(), linked = linked,
        used = state.run { entries.isNotEmpty() || cards.isNotEmpty() || topups.isNotEmpty() || goals.isNotEmpty() || checks.isNotEmpty() },
    )

    fun save(guide: Guide) {
        prefs.edit().putString("guide", guide.json()).apply()
        saved = guide
    }

    fun reopen(state: Snapshot, currency: String) =
        save(Guide(currency = currency, method = method.orEmpty(), asked = true, known = state.activeEntries.isNotEmpty()))

    fun finish(guide: Guide) {
        prefs.edit().remove("guide").putBoolean("seen", true).putBoolean("hints", true).apply {
            if (guide.passed(GuideStep.CURRENCY)) putString("currency", guide.currency)
            if (guide.passed(GuideStep.METHOD)) putString("method", guide.method)
        }.apply()
        seen = true
        saved = null
    }

    fun due(hint: Hint) = prefs.getBoolean("hints", false) && !prefs.getBoolean("hint-$hint", false)
    fun shown(hint: Hint) = prefs.edit().putBoolean("hint-$hint", true).apply()
}

/** The first of the phone's languages that the app speaks. */
fun suggestedLanguage(codes: List<String>): AppLang =
    codes.firstNotNullOfOrNull { code -> AppLang.entries.firstOrNull { it.code == code } } ?: AppLang.EN

/** First run: one question per screen, most of them one tap. Answers are applied together when it ends. */
@Composable
fun Onboarding(
    model: LedgerModel, state: Snapshot, guide: Guide, today: LocalDate, lang: AppLang, connected: Boolean, hidden: Boolean,
    demo: () -> Unit, connect: () -> Unit, log: () -> Unit, leave: (NextMove?) -> Unit,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val activity = LocalActivity.current
    val store = model.guide
    val back = guide.back(state.activeEntries.isNotEmpty())
    val next = { answered: Guide -> store.save(answered.next()) }

    fun end(move: NextMove? = null) {
        // Saving the limit makes the ledger count as used, which can close this screen before the rest is done.
        model.viewModelScope.launch {
            guide.goal()?.takeIf { it !in state.goals }?.let { model.edit { saveGoal(it) } }
            guide.reminderTime()?.let { Reminder.set(context, it) }
            store.finish(guide)
            leave(move)
        }
    }
    LaunchedEffect(Unit) {
        val chosen = context.getSharedPreferences(AppLang.PREFS, Context.MODE_PRIVATE).contains(AppLang.KEY)
        if (!chosen && !guide.asked) model.setLanguage(suggestedLanguage(LocaleList.getDefault().let { list -> List(list.size()) { list[it].language } }))
    }
    // Someone restoring a ledger has nothing left to set up.
    LaunchedEffect(connected) { if (connected && !guide.asked) end() }

    Box(if (hidden) Modifier.clearAndSetSemantics {} else Modifier) {
        Overlay({ if (back != null) store.save(back) else if (guide.asked) end() else activity?.moveTaskToBack(true) }) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    back != null -> IconAction("back", s.back) { store.save(back) }
                    guide.asked -> IconAction("close", s.close) { end() }
                }
                Steps(guide.progress, Modifier.weight(1f))
                if (guide.step != GuideStep.DONE) Link(s.pick("Bỏ qua", "Skip"), { end() }, color = Antique)
            }
            AnimatedContent(
                guide, Modifier.weight(1f),
                transitionSpec = {
                    val way = if (targetState.step >= initialState.step) 1 else -1
                    (slideInHorizontally(tween(240)) { way * it / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(200)) { -way * it / 3 } + fadeOut(tween(140)))
                },
                contentKey = { it.step }, label = "GuideStep",
            ) { page ->
                when (page.step) {
                    GuideStep.LANGUAGE -> AskLanguage(lang, model::setLanguage) { next(page) }
                    GuideStep.WELCOME -> Welcome({ next(page) }, demo, connect.takeIf { !connected })
                    GuideStep.WISHES -> AskWishes(page, store::save) { next(page) }
                    GuideStep.CURRENCY -> AskCurrency(page, store::save, next)
                    GuideStep.LIMIT -> AskLimit(page, state, today, store::save, next)
                    GuideStep.METHOD -> AskMethod(page, store::save, next)
                    GuideStep.REMINDER -> AskReminder(page, store::save, next)
                    GuideStep.FIRST -> AskFirst(log) { next(page) }
                    GuideStep.DONE -> Ready(page, state, today, ::end)
                }
            }
        }
    }
}

@Composable
private fun Steps(progress: Float, modifier: Modifier) {
    val filled by animateFloatAsState(.04f + .96f * progress, tween(300), label = "GuideProgress")
    Canvas(modifier.height(12.dp)) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(PanelRaised, cornerRadius = radius)
        drawRoundRect(Jade, size = Size((size.width * filled).coerceAtLeast(size.height), size.height), cornerRadius = radius)
    }
}

@Composable
private fun Page(title: String, lead: String = "", footer: @Composable ColumnScope.() -> Unit, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Headline(title, size = 26)
            if (lead.isNotEmpty()) Quiet(lead)
            body()
        }
        Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, content = footer)
    }
}

@Composable
private fun Option(
    label: String, icon: String, selected: Boolean, color: Color = Antique, note: String = "", many: Boolean = false, click: () -> Unit,
) {
    val shape = Cut(10f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .background(if (selected) Jade.copy(alpha = .18f) else PanelRaised, shape)
            .border(if (selected) 1.6.dp else 1.dp, if (selected) JadeBright else OutlineInk, shape)
            .then(if (many) Modifier.toggleable(selected, role = Role.Checkbox) { click() } else Modifier.selectable(selected, role = Role.RadioButton, onClick = click))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Sigil(icon, color, Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Paper, fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
            if (note.isNotEmpty()) Text(note, color = JadeBright, fontSize = 12.5.sp)
        }
        // Keeps the text from shifting when the mark appears.
        Box(Modifier.size(18.dp)) { if (selected) Sigil("check", JadeBright, Modifier.size(18.dp)) }
    }
}

@Composable
private fun Options(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun Continue(click: () -> Unit) = BigAction(LocalStrings.current.pick("Tiếp tục", "Continue"), onClick = click)

@Composable
private fun AskLanguage(lang: AppLang, choose: (AppLang) -> Unit, next: () -> Unit) {
    val s = LocalStrings.current
    Page(
        s.pick("Bạn muốn dùng ngôn ngữ nào?", "Which language do you prefer?"),
        s.pick("Đổi lại lúc nào cũng được trong Cài đặt.", "You can change it any time in Settings."),
        footer = { Continue(next) },
    ) {
        Options { AppLang.entries.reversed().forEach { Option(it.nativeName, "book", it == lang) { choose(it) } } }
    }
}

@Composable
private fun Welcome(next: () -> Unit, demo: () -> Unit, connect: (() -> Unit)?) {
    val s = LocalStrings.current
    Page(
        s.pick("Chào mừng tới Sổ\u00a0Ký\u00a0Sự", "Welcome to your ledger"),
        s.pick("Ghi một khoản trong năm giây, và luôn biết hôm nay còn chi được bao nhiêu.",
            "Log an entry in five seconds, and always know what is left to spend today."),
        footer = {
            BigAction(s.pick("Bắt đầu", "Get started"), onClick = next)
            Action(s.pick("Xem sổ mẫu trước", "See a sample first"), Modifier.fillMaxWidth().padding(top = 6.dp), primary = false, onClick = demo)
            if (connect != null) Link(s.pick("Khôi phục từ Google Sheets", "Restore from Google Sheets"), connect)
        },
    ) {
        val shape = Cut(20f)
        Box(
            Modifier.metaphorEntrance("guide-cover").fillMaxWidth()
                .height((LocalConfiguration.current.screenHeightDp * .3f).dp).clip(shape)
                .border(1.3.dp, Antique.copy(alpha = .72f), shape)
                .hudFiligree(accent = AntiqueBright, bracketLength = 15.dp, inset = 5.dp, cornerCut = 20.dp),
        ) {
            Image(painterResource(R.drawable.astral_ledger), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.CenterEnd)
        }
    }
}

@Composable
private fun AskWishes(guide: Guide, save: (Guide) -> Unit, next: () -> Unit) {
    val s = LocalStrings.current
    Page(
        s.pick("Bạn muốn sổ giúp gì?", "What should the ledger do for you?"),
        s.pick("Chọn một hoặc nhiều. Các bước sau đi theo lựa chọn này.", "Pick one or more. The next steps follow your choice."),
        footer = { Continue(next) },
    ) {
        Options {
            Wish.entries.forEach { wish ->
                val (label, icon) = when (wish) {
                    Wish.TRACK -> s.pick("Biết tiền đi đâu", "See where money goes") to "chart"
                    Wish.LIMIT -> s.pick("Giữ hạn mức tháng", "Keep to a monthly limit") to "trend"
                    Wish.SPLIT -> s.pick("Chia bill với bạn bè", "Split bills with friends") to "bill"
                    Wish.CARDS -> s.pick("Theo dõi nhiều thẻ, nhiều loại tiền", "Follow several cards or currencies") to "cards"
                }
                val on = wish in guide.wishes
                Option(label, icon, on, many = true) { save(guide.copy(wishes = if (on) guide.wishes - wish else guide.wishes + wish)) }
            }
        }
    }
}

@Composable
private fun AskCurrency(guide: Guide, save: (Guide) -> Unit, next: (Guide) -> Unit) {
    val s = LocalStrings.current
    val local = defaultCurrency
    val chosen = guide.currency.ifEmpty { local }
    // Frozen while the screen is open, so a tapped row stays under the finger.
    val options = remember { currencyChoices(listOf(chosen)) }
    Page(
        s.pick("Bạn hay tiêu bằng tiền gì?", "Which currency do you spend most?"),
        s.pick("Khoản nào dùng tiền khác thì đổi ngay lúc ghi.", "Any single entry can still use another one."),
        footer = { Continue { next(guide.withCurrency(chosen)) } },
    ) {
        Options {
            options.forEach { code ->
                Option(
                    "$code · " + Currency.getInstance(code).getDisplayName(s.dateLocale), "cash", code == chosen,
                    note = if (code == local) s.pick("Theo vùng của máy", "From your phone's region") else "",
                ) { save(guide.withCurrency(code)) }
            }
        }
    }
}

@Composable
private fun AskLimit(guide: Guide, state: Snapshot, today: LocalDate, save: (Guide) -> Unit, next: (Guide) -> Unit) {
    val s = LocalStrings.current
    val unit = guide.currency
    val current = state.goals.firstOrNull { it.overall && it.currency == unit }
    val amount = guide.limit.ifEmpty { current?.let { typedAmount(it.amount, unit) }.orEmpty() }
    val goal = guide.typedGoal()
    val values = remember(state.activeEntries) { spendingValues(state.activeEntries, own = true) }
    Page(
        s.pick("Mỗi tháng chi tối đa?", "Your monthly limit?"),
        footer = {
            Keypad(unit) { key -> save(guide.copy(limit = typeAmount(if (guide.limit.isEmpty() && key != BACKSPACE) "" else amount, key, unit))) }
            BigAction(s.pick("Đặt hạn mức", "Set the limit"), Modifier.padding(top = 10.dp), enabled = goal != null) { next(guide) }
            Link(if (current == null) s.pick("Để sau", "Later") else s.pick("Giữ nguyên", "Keep as it is"), { next(guide.copy(limit = "")) }, color = Muted)
        },
    ) {
        AmountLine(amount, unit)
        val plan = goal ?: current
        if (plan == null) Quiet(s.pick("Sổ sẽ chia ra số tiền còn chi được mỗi ngày.", "The ledger turns it into what is left for each day."))
        else {
            val daily = moneyText(perDay(plan.amount, today), unit)
            Text(s.pick("Mỗi ngày khoảng $daily", "About $daily a day"), color = JadeBright, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            // The same figure Today will open with.
            val status = budgetStatus(plan, values, today, start = ledgerStart(state.activeEntries, today))
            if (today.dayOfMonth > 1) {
                val left = moneyText(roughly(status.leftToday.coerceAtLeast(0)), unit)
                Quiet(if (status.since == null) s.pick("Tháng này còn ${s.days(status.daysLeft)}, nên hôm nay chi được khoảng $left.",
                    "With ${s.days(status.daysLeft)} left this month, today starts at about $left.")
                else moneyText(roughly(status.limit), unit).let {
                    s.pick("Tháng này chỉ tính ${s.days(status.daysLeft)} còn lại, khoảng $it. Từ tháng sau tính đủ.",
                        "This month only counts the ${s.days(status.daysLeft)} left, about $it. The full limit starts next month.")
                })
            }
        }
    }
}

@Composable
private fun AskMethod(guide: Guide, save: (Guide) -> Unit, next: (Guide) -> Unit) {
    val s = LocalStrings.current
    val chosen = guide.method.ifEmpty { CASH }
    Page(
        s.pick("Bạn hay trả bằng gì?", "How do you usually pay?"),
        s.pick("Khoản đầu tiên sẽ chọn sẵn cách này.", "Your first entry starts with it."),
        footer = { Continue { next(guide.copy(method = chosen)) } },
    ) {
        Options {
            PayMethod.entries.forEach { Option(s.methodLabel(it), methodIcon(it), it.id == chosen, methodColor(it)) { save(guide.copy(method = it.id)) } }
        }
    }
}

@Composable
private fun AskReminder(guide: Guide, save: (Guide) -> Unit, next: (Guide) -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val current = remember { Reminder.time(context) }
    val chosen = guide.reminder.ifEmpty { current?.toString().orEmpty() }
    // Refusing is a fine answer: nothing is scheduled and the guide moves on.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        next(guide.copy(reminder = if (granted) chosen else ""))
    }
    Page(
        s.pick("Nhắc bạn mỗi tối?", "A nudge each evening?"),
        s.pick("Một phút xem lại rồi chốt sổ. Thông báo không hiện số tiền.", "One minute to review and close the day. No amounts are shown."),
        footer = {
            BigAction(if (chosen.isEmpty()) s.pick("Chọn một giờ", "Pick a time") else s.pick("Nhắc lúc $chosen", "Remind me at $chosen"), enabled = chosen.isNotEmpty()) {
                if (Reminder.allowed(context)) next(guide.copy(reminder = chosen)) else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Link(if (current == null) s.pick("Không cần nhắc", "No reminder") else s.pick("Giữ nguyên", "Keep as it is"), { next(guide.copy(reminder = "")) }, color = Muted)
        },
    ) {
        Options {
            (listOf(20, 21, 22).map { LocalTime.of(it, 0) } + listOfNotNull(current)).distinct().sorted().map(LocalTime::toString).forEach {
                Option(it, "clock", it == chosen) { save(guide.copy(reminder = it)) }
            }
        }
    }
}

@Composable
private fun AskFirst(log: () -> Unit, skip: () -> Unit) {
    val s = LocalStrings.current
    Page(
        s.pick("Thử ghi một khoản", "Try logging one entry"),
        s.pick("Khoản gần nhất bạn chi là gì? Ly cà phê, bữa trưa hay vé xe đều được.", "What did you pay for last? A coffee, lunch or a bus ticket will do."),
        footer = {
            BigAction(s.pick("Ghi khoản đầu tiên", "Log the first one"), onClick = log)
            Link(s.pick("Để sau", "Later"), skip, color = Muted)
        },
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("food", "travel", "bag").forEachIndexed { i, icon ->
                DiamondIconCrest(icon, AntiqueBright, Modifier.metaphorEntrance(icon, delayMs = 80 * i).size(56.dp))
            }
        }
    }
}

@Composable
private fun Ready(guide: Guide, state: Snapshot, today: LocalDate, end: (NextMove?) -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val pop = remember { Animatable(.4f) }
    val flame = if (LocalConfiguration.current.screenHeightDp < 680) 72.dp else 104.dp
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        pop.animateTo(1f, spring(dampingRatio = .45f, stiffness = Spring.StiffnessLow))
    }
    val first = state.activeEntries.firstOrNull()?.takeIf { !guide.known }
    val limit = guide.goal() ?: state.goals.firstOrNull { it.overall && it.currency == guide.currency }
    val facts = buildList {
        if (first != null) add(Triple(categoryIcon(first.category), s.categoryLabel(first.category), moneyText(first.amount, first.currency)))
        // A limit already names the currency.
        if (guide.passed(GuideStep.CURRENCY) && limit == null) add(Triple("cash", s.pick("Loại tiền", "Currency"), guide.currency))
        if (guide.passed(GuideStep.LIMIT)) add(Triple("trend", s.pick("Hạn mức", "Monthly limit"),
            limit?.let { moneyText(it.amount, it.currency) } ?: s.pick("Để sau", "Later")))
        if (guide.passed(GuideStep.METHOD)) add(Triple("cards", s.pick("Hay trả bằng", "Usual payment"), PayMethod.of(guide.method)?.let(s::methodLabel).orEmpty()))
        if (guide.passed(GuideStep.REMINDER)) add(Triple("clock", s.pick("Nhắc buổi tối", "Evening reminder"),
            (guide.reminderTime() ?: Reminder.time(context))?.toString() ?: s.pick("Tắt", "Off")))
    }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Flame(true, Modifier.size(flame).graphicsLayer { scaleX = pop.value; scaleY = pop.value })
            Text(
                if (first != null) s.pick("Khoản đầu tiên đã vào sổ", "Your first entry is in") else s.pick("Sổ của bạn đã sẵn sàng", "Your ledger is ready"),
                color = AntiqueBright, fontFamily = headingFont, fontWeight = FontWeight.ExtraBold, fontSize = 27.sp, lineHeight = 32.sp, textAlign = TextAlign.Center,
            )
            if (facts.isNotEmpty()) LedgerPanel(accent = Jade) { facts.forEach { (icon, label, value) -> Fact(icon, label, value) } }
            Suggestion(guide.nextMove(limited = limit != null), end)
        }
        BigAction(s.pick("Vào sổ", "Open the ledger"), Modifier.padding(vertical = 8.dp)) { end(null) }
    }
}

@Composable
private fun Fact(icon: String, label: String, value: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Sigil(icon, Antique, Modifier.size(17.dp))
        Text(label, Modifier.weight(1f), color = Muted, fontSize = 14.sp)
        Text(value, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Suggestion(move: NextMove, end: (NextMove?) -> Unit) {
    val s = LocalStrings.current
    val (text, link) = when (move) {
        NextMove.LIMIT -> s.pick("Đặt hạn mức tháng để biết mỗi ngày còn chi được bao nhiêu.", "Set a monthly limit to know what is left for each day.") to
            s.pick("Đặt hạn mức ›", "Set a limit ›")
        NextMove.CARD -> s.pick("Thêm từng thẻ để sổ theo dõi số dư và loại tiền riêng của nó.", "Add each card, and the ledger follows its balance and currency.") to
            s.pick("Mở mục Thẻ ›", "Go to Cards ›")
        NextMove.SPLIT -> s.pick("Có bill chung? Mở khoản đó trong Nhật ký rồi chọn Chia hóa đơn, sổ chỉ tính phần của bạn.",
            "Shared a bill? Open it in the Journal and choose Split bill. Only your share is counted.") to s.pick("Mở Nhật ký ›", "Go to Journal ›")
        NextMove.CATEGORY_LIMIT -> s.pick("Danh mục nào hay chi quá tay thì đặt thêm hạn mức riêng cho nó.", "Give a category that tends to run over its own limit.") to
            s.pick("Mở Mục tiêu ›", "Go to Goals ›")
        NextMove.ANALYSIS -> s.pick("Ghi thêm vài khoản, mục Phân tích sẽ cho thấy tiền đi đâu.", "Log a few more, and Analysis shows where the money goes.") to
            s.pick("Mở Phân tích ›", "Go to Analysis ›")
        NextMove.CLOSE_DAY -> s.pick("Tối nay dành một phút chốt sổ, để không sót khoản nào.", "Take a minute tonight to close the day, so nothing is missed.") to ""
    }
    LedgerPanel {
        Caption(s.pick("BƯỚC TIẾP THEO", "NEXT STEP"), Antique)
        Text(text, color = Paper, fontSize = 15.sp, lineHeight = 21.sp)
        if (link.isNotEmpty()) Link(link, { end(move) })
    }
}

@Composable
private fun HintLine(text: String, modifier: Modifier = Modifier, close: (() -> Unit)? = null) {
    val s = LocalStrings.current
    val shape = Cut(8f)
    Row(
        modifier.fillMaxWidth().background(Jade.copy(alpha = .14f), shape).border(1.dp, Jade.copy(alpha = .5f), shape)
            .padding(start = 12.dp, top = if (close == null) 7.dp else 3.dp, bottom = if (close == null) 7.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Sigil("star", JadeBright, Modifier.size(15.dp))
        Text(text, Modifier.weight(1f), color = Paper, fontSize = 13.5.sp, lineHeight = 18.sp)
        if (close != null) IconAction("close", s.pick("Tắt gợi ý", "Dismiss tip"), close)
    }
}

/** Gone for good after this visit, whether or not it was dismissed. */
@Composable
fun OneTimeHint(store: GuideStore, hint: Hint, text: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(store.due(hint)) }
    LaunchedEffect(Unit) { if (open) store.shown(hint) }
    if (open) HintLine(text, modifier) { open = false }
}

/** Inside the guide the line follows along; afterwards it is one more tip on the first visit. */
@Composable
fun QuickHint(store: GuideStore, guided: Boolean, typed: Boolean) {
    val s = LocalStrings.current
    when {
        !guided -> OneTimeHint(store, Hint.QUICK, s.pick("Chạm giờ hoặc cách trả để đổi.", "Tap the time or payment to change it."))
        typed -> HintLine(s.pick("Chạm một danh mục, rồi Lưu.", "Tap a category, then Save."))
        else -> HintLine(s.pick("Gõ số tiền bạn vừa chi.", "Type what you just spent."))
    }
}

@Composable
fun GuidePanel(open: () -> Unit) {
    val s = LocalStrings.current
    LedgerPanel(Modifier.metaphorEntrance("set-guide", delayMs = 160)) {
        Headline(s.pick("Hướng dẫn", "Guide"), size = 22)
        Quiet(s.pick("Đi lại các bước lúc mới cài. Sổ và thiết lập giữ nguyên, trừ thứ bạn đổi.",
            "Walk through the first steps again. Your ledger and settings stay as they are unless you change them."))
        Action(s.pick("Xem lại hướng dẫn", "Show the guide again"), primary = false, onClick = open)
    }
}
