package vn.qltc.sokysu.ui

import android.Manifest
import android.content.Context
import android.os.LocaleList
import android.view.HapticFeedbackConstants
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.LocalTime
import java.util.Currency
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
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
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.guideFor
import vn.qltc.sokysu.data.guideOf
import vn.qltc.sokysu.data.ledgerStart
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.perDay
import vn.qltc.sokysu.data.roughly
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.ui.ef.BASELINE_DROP
import vn.qltc.sokysu.ui.ef.Ef
import vn.qltc.sokysu.ui.ef.EfBar
import vn.qltc.sokysu.ui.ef.EfButton
import vn.qltc.sokysu.ui.ef.EfFill
import vn.qltc.sokysu.ui.ef.EfFixedText
import vn.qltc.sokysu.ui.ef.EfFont
import vn.qltc.sokysu.ui.ef.EfFooter
import vn.qltc.sokysu.ui.ef.EfHeaderButton
import vn.qltc.sokysu.ui.ef.EfIconButton
import vn.qltc.sokysu.ui.ef.EfIcons
import vn.qltc.sokysu.ui.ef.EfKeypad
import vn.qltc.sokysu.ui.ef.EfMotion
import vn.qltc.sokysu.ui.ef.EfNumber
import vn.qltc.sokysu.ui.ef.EfSection
import vn.qltc.sokysu.ui.ef.EfSegmented
import vn.qltc.sokysu.ui.ef.EfSize
import vn.qltc.sokysu.ui.ef.EfSlashTitle
import vn.qltc.sokysu.ui.ef.EfSpace
import vn.qltc.sokysu.ui.ef.EfTone
import vn.qltc.sokysu.ui.ef.EfType
import vn.qltc.sokysu.ui.ef.contourImage
import vn.qltc.sokysu.ui.ef.drawRim
import vn.qltc.sokysu.ui.ef.drawSlab
import vn.qltc.sokysu.ui.ef.efBleed
import vn.qltc.sokysu.ui.ef.efCategoryIcon
import vn.qltc.sokysu.ui.ef.efFocusRing
import vn.qltc.sokysu.ui.ef.efGrid
import vn.qltc.sokysu.ui.ef.efHatch
import vn.qltc.sokysu.ui.ef.efMethodIcon
import vn.qltc.sokysu.ui.ef.efStyle
import vn.qltc.sokysu.ui.ef.gridPoints
import vn.qltc.sokysu.ui.ef.tabular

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

/** The cover asks for the language and says hello, so it stands for the first two steps at once. */
internal val Guide.onCover get() = step <= GuideStep.WELCOME
internal fun Guide.begin(): Guide = copy(step = GuideStep.WELCOME).next()

/** Which question this is and out of how many, not counting the cover. Like the bar it may jump ahead but never back. */
internal fun Guide.place(): Pair<Int, Int> {
    val route = (if (step > GuideStep.WISHES) steps else copy(wishes = emptySet()).steps).filter { it > GuideStep.WELCOME }
    return route.indexOf(step) + 1 to route.size
}

/** First run: one question per screen, most of them one tap. Answers are applied together when it ends. */
@Composable
fun Onboarding(
    model: LedgerModel, state: Snapshot, guide: Guide, today: LocalDate, lang: AppLang, connected: Boolean, hidden: Boolean,
    demo: () -> Unit, connect: () -> Unit, log: () -> Unit, leave: (NextMove?) -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val store = model.guide
    val back = if (guide.onCover) null else guide.back(state.activeEntries.isNotEmpty())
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
        Overlay({ if (back != null) store.save(back) else if (guide.asked) end() else activity?.moveTaskToBack(true) }, fullHeight = true) {
            Column((if (guide.step == GuideStep.DONE) GLOW else Modifier).statusBarsPadding().displayCutoutPadding()) {
                if (back != null) GuideHeader(guide, { store.save(back) }, { end() }.takeIf { guide.step != GuideStep.DONE })
                AnimatedContent(
                    guide, Modifier.weight(1f),
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(1)) },
                    contentKey = { if (it.onCover) GuideStep.WELCOME else it.step }, label = "GuideStep",
                ) { page ->
                    when (page.step) {
                        GuideStep.LANGUAGE, GuideStep.WELCOME ->
                            Cover(lang, model::setLanguage, { store.save(page.begin()) }, { end() }, page.asked, demo, connect.takeIf { !connected })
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
}

/** Yellow light from the top edge, down through the header. */
private val GLOW = Modifier.drawWithCache {
    val across = size.width * .74f
    val top = Offset(size.width / 2, 0f)
    val light = Brush.radialGradient(listOf(EfFill.accent.copy(alpha = .5f), EfFill.accent.copy(alpha = 0f)), top, across)
    onDrawBehind { scale(1f, 361.dp.toPx() / across, top) { drawCircle(light, across, top) } }
}

/** Large type reads well as it is. Growing it with the text setting beyond this would only push the answers off the screen. */
@Composable
private fun LargeType(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f)), content = content)
}

/** Narrow phones and large text: two buttons side by side, or a name between two buttons, only just fit. */
private val tight: Boolean
    @Composable get() = LocalConfiguration.current.screenWidthDp < 380 || LocalDensity.current.fontScale > 1.1f

private val QUESTION = efStyle(26, 33, FontWeight.Bold, (-.01).em).copy(lineBreak = LineBreak.Heading)

/** The step's name, where it stands among the others and the way out. The rule under a header is a row of steps here. */
@Composable
private fun GuideHeader(guide: Guide, back: () -> Unit, skip: (() -> Unit)?) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val (at, all) = guide.place()
    // The row of steps says the same as the count.
    val counted = !tight
    LargeType {
        Column(Modifier.padding(top = 12.dp, bottom = 14.dp)) {
            // The icon and the words line up with the margins, their targets reach past them.
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = if (skip == null) 16.dp else 6.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                EfHeaderButton(EfIcons.ArrowLeft, s.back, back)
                EfSlashTitle(guide.step.title(s), Modifier.weight(1f).padding(start = 2.dp), barcode = true)
                if (counted) Text("$at/$all", Modifier.padding(start = 8.dp, end = if (skip == null) 0.dp else 8.dp).clearAndSetSemantics {}, colors.textMuted, style = EfType.ui.tabular(), maxLines = 1)
                if (skip != null) TextAction(s.pick("Bỏ qua", "Skip"), onClick = skip)
            }
            Spacer(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(6.dp).semantics {
                    contentDescription = s.pick("Bước $at trên $all", "Step $at of $all")
                    progressBarRangeInfo = ProgressBarRangeInfo(at.toFloat(), 0f..all.toFloat())
                }.drawWithCache {
                    val gap = 3.dp.toPx()
                    val wide = (size.width - gap * (all - 1)) / all
                    val lean = size.height / 2
                    val cells = List(all) { i ->
                        val x = i * (wide + gap)
                        Path().apply { moveTo(x + lean, 0f); lineTo(x + wide + lean, 0f); lineTo(x + wide - lean, size.height); lineTo(x - lean, size.height); close() }
                    }
                    val hatch = efHatch(colors.borderControl, 3.dp)
                    val rim = Stroke(2.dp.toPx())
                    onDrawBehind {
                        cells.forEachIndexed { i, cell ->
                            if (i >= at) return@forEachIndexed drawPath(cell, hatch)
                            drawPath(cell, colors.controlRim, style = rim)
                            drawPath(cell, EfFill.accent)
                        }
                    }
                },
            )
        }
    }
}

private fun GuideStep.title(s: AppStrings) = when (this) {
    GuideStep.LANGUAGE, GuideStep.WELCOME -> ""
    GuideStep.WISHES -> s.pick("Điều bạn cần", "Your needs")
    GuideStep.CURRENCY -> s.pick("Loại tiền", "Currency")
    GuideStep.LIMIT -> s.pick("Hạn mức tháng", "Monthly limit")
    GuideStep.METHOD -> s.pick("Cách trả", "Payment")
    GuideStep.REMINDER -> s.pick("Giờ nhắc", "Reminder")
    GuideStep.FIRST -> s.pick("Khoản đầu tiên", "First entry")
    GuideStep.DONE -> s.pick("Sẵn sàng", "Ready")
}

/** A button that is only words, for what should not compete with the pills. */
@Composable
private fun TextAction(label: String, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = Ef.colors.text, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = if (pressed) color.copy(alpha = .6f) else color
    Row(
        modifier.clickable(source, null, role = Role.Button, onClick = onClick).efFocusRing(source, inside = true).heightIn(min = 48.dp).padding(horizontal = 10.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, Modifier.size(15.dp), ink) }
        Text(label, color = ink, style = EfType.barStrong, maxLines = 1)
    }
}

/** Scrolls when it must. [body] gets the height it has, so that pictures give way before the answers do. */
@Composable
private fun Page(footer: @Composable RowScope.() -> Unit, body: @Composable ColumnScope.(room: Dp) -> Unit) = Column(Modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.weight(1f)) {
        val room = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) { body(room) }
    }
    EfFooter(content = footer)
}

@Composable
private fun RowScope.Main(label: String, icon: ImageVector, enabled: Boolean = true, click: () -> Unit) =
    EfButton(label, click, Modifier.weight(1f).heightIn(min = 48.dp), icon, size = if (tight) EfSize.Medium else EfSize.Large, enabled = enabled)

@Composable
private fun Later(label: String, click: () -> Unit) = EfButton(
    label, click, Modifier.widthIn(min = 120.dp, max = 160.dp).heightIn(min = 48.dp), tone = EfTone.Tertiary, size = if (tight) EfSize.Medium else EfSize.Large, line = false,
)

@Composable
private fun RowScope.Continue(click: () -> Unit) = Main(LocalStrings.current.pick("Tiếp tục", "Continue"), EfIcons.ArrowRight, click = click)

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) = Text(text, modifier, Ef.colors.textMuted, style = EfType.bar)

/** Room for a note of so many lines at 390 dp; large text usually needs one more. */
@Composable
private fun noteHeight(lines: Int): Dp = LocalDensity.current.fontScale.let { 22.dp * it * (if (it > 1.1f) lines + 1 else lines) }

@Composable
private fun Question(text: String, modifier: Modifier = Modifier) = LargeType { Text(text, modifier.semantics { heading() }, Ef.colors.text, style = QUESTION) }

/** A question set like a poster: capitals, one size for all lines, as large as the longest of them allows. */
@Composable
private fun Poster(text: String, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val ink = Ef.colors.text
    val lines = text.uppercase().split('\n')
    var face by remember { mutableStateOf(emptyList<TextLayoutResult>()) }
    Layout(
        modifier = modifier.semantics { contentDescription = text.replace('\n', ' '); heading() }
            .drawBehind { face.forEachIndexed { i, line -> line(line, ink, 0f, size.height * (i + .5f) / face.size) } },
    ) { _, constraints ->
        fun set(px: Float) = lines.map { measurer.heavy(it, px.toSp(), -.045f) }
        val most = 47.dp.toPx()
        val natural = set(most)
        val share = (constraints.maxWidth.toFloat() / natural.maxOf { it.size.width }).coerceAtMost(1f)
        face = if (share == 1f) natural else set(most * share)
        layout(constraints.maxWidth, (56.dp.toPx() * share * lines.size).roundToInt()) {}
    }
}

private fun TextMeasurer.heavy(text: String, size: TextUnit, spacing: Float) =
    measure(text, TextStyle(fontFamily = EfFont, fontWeight = FontWeight.Black, fontSize = size, letterSpacing = spacing.em), softWrap = false, maxLines = 1)

/** Draws one line of heavy type at [x] with its middle at [y], where a browser would put it. */
private fun DrawScope.line(text: TextLayoutResult, ink: Color, x: Float, y: Float) {
    val style = text.layoutInput.style
    val px = style.fontSize.toPx()
    drawText(text, ink, Offset(x - px * style.letterSpacing.value / 2, y + px * BASELINE_DROP - text.firstBaseline))
}

/** The yellow slab with contour lines on it, cut to [shape]. */
private fun Modifier.mapSlab(shape: (Size) -> Path): Modifier = drawWithCache {
    val slab = shape(size)
    val hatch = efHatch(Color.Black.copy(alpha = .12f))
    val lines = contourImage(size, 300.dp.toPx(), .3f, .1f, null)
    val ink = ColorFilter.tint(EfFill.ink.copy(alpha = .26f))
    onDrawBehind {
        drawSlab(slab, hatch)
        lines?.let { clipPath(slab) { drawImage(it, colorFilter = ink) } }
    }
}

/** A slanted strip: where it starts and ends across the top, which is at [from], and across the foot. All are fractions. */
private fun slanted(size: Size, above: Pair<Float, Float>, below: Pair<Float, Float>, from: Float = 0f) = Path().apply {
    moveTo(above.first * size.width, from * size.height)
    lineTo(above.second * size.width, from * size.height)
    lineTo(below.second * size.width, size.height)
    lineTo(below.first * size.width, size.height)
    close()
}

/** The name is the picture: white on the page, black where the slab passes under it. It stays Vietnamese in every language. */
@Composable
private fun Cover(
    lang: AppLang, choose: (AppLang) -> Unit, next: () -> Unit, skip: () -> Unit, asked: Boolean, demo: () -> Unit, connect: (() -> Unit)?,
) {
    val s = LocalStrings.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = maxHeight
        Layout(
            content = {
                Box(Modifier.nameOnSlab(Ef.colors.text, rememberTextMeasurer()).semantics { contentDescription = "Sổ Ký Sự"; heading() }) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        val names = AppLang.entries.reversed()
                        EfSegmented(names.map { it.nativeName }, names.indexOf(lang), { choose(names[it]) }, s.pick("Ngôn ngữ", "Language"), Modifier.weight(1f, fill = false), EfSize.Large)
                        // Stands on the slab on both surfaces.
                        TextAction(if (asked) s.close else s.pick("Bỏ qua", "Skip"), color = EfFill.ink, onClick = skip)
                    }
                }
                Column(Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 30.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
                    Text(s.pick("Ghi một khoản trong năm giây, và luôn biết hôm nay còn chi được bao nhiêu.",
                        "Log an entry in five seconds, and always know what is left to spend today."), Modifier.padding(bottom = 8.dp), Ef.colors.text, style = LEAD)
                    EfButton(s.pick("Bắt đầu", "Get started"), next, Modifier.fillMaxWidth(), EfIcons.ArrowRight, size = EfSize.Large)
                    EfButton(s.pick("Xem sổ mẫu trước", "See a sample first"), demo, Modifier.fillMaxWidth(), EfIcons.Eye, EfTone.Secondary, EfSize.Large)
                    if (connect != null) TextAction(s.pick("Khôi phục từ Google Sheets", "Restore from Google Sheets"), Modifier.fillMaxWidth(), EfIcons.Refresh, onClick = connect)
                }
            },
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) { (cover, foot), constraints ->
            val below = foot.measure(Constraints.fixedWidth(constraints.maxWidth))
            val above = cover.measure(Constraints.fixed(constraints.maxWidth, (room.roundToPx() - below.height).coerceAtLeast(240.dp.roundToPx())))
            layout(constraints.maxWidth, above.height + below.height) { above.place(0, 0); below.place(0, above.height) }
        }
    }
}

private val LEAD = efStyle(17, 25, FontWeight.Medium)
private val CHOICE = efStyle(17, 23, FontWeight.Medium).copy(lineBreak = LineBreak.Heading)

private fun Modifier.nameOnSlab(ink: Color, measurer: TextMeasurer) = clipToBounds().drawWithCache {
    val slab = slanted(size, .77f to 1f, .067f to 1f)
    val hatch = efHatch(Color.Black.copy(alpha = .12f))
    val lines = contourImage(size, 300.dp.toPx(), .3f, .1f, null)
    val tint = ColorFilter.tint(EfFill.ink.copy(alpha = .26f))
    // The language switch keeps its height; the letters take what is left under it.
    val top = 56.dp.toPx()
    val px = minOf(164.dp.toPx() * size.width / 390.dp.toPx(), (size.height - top) / 516 * 164)
    val name = listOf("SỔ", "KÝ", "SỰ").map { measurer.heavy(it, px.toSp(), -.055f) }
    fun DrawScope.letters(color: Color) = name.forEachIndexed { i, word -> line(word, color, 14.dp.toPx(), top + px * (.134f + .9085f * (i + .5f))) }
    // Black on a light page either way; drawn in two halves the letters would show a seam.
    val whole = ink == EfFill.ink
    onDrawBehind {
        if (!whole) letters(ink)
        drawSlab(slab, hatch)
        clipPath(slab) {
            lines?.let { drawImage(it, colorFilter = tint) }
            if (!whole) letters(EfFill.ink)
        }
        if (whole) letters(ink)
        val arm = 8.5.dp.toPx()
        for (y in listOf(92.dp.toPx(), size.height * .54f, size.height - 30.dp.toPx())) {
            val mark = Offset(size.width - 30.dp.toPx(), y)
            drawLine(EfFill.ink, mark - Offset(arm, 0f), mark + Offset(arm, 0f), 1.dp.toPx())
            drawLine(EfFill.ink, mark - Offset(0f, arm), mark + Offset(0f, arm), 1.dp.toPx())
        }
    }
}

@Composable
private fun AskWishes(guide: Guide, save: (Guide) -> Unit, next: () -> Unit) {
    val s = LocalStrings.current
    Page({ Continue(next) }) { room ->
        Poster(s.pick("Bạn muốn\nsổ giúp gì?", "What should the\nledger do for you?"), Modifier.padding(top = 4.dp, bottom = 8.dp))
        Note(s.pick("Chọn một hoặc nhiều. Các bước sau đi theo lựa chọn này.", "Pick one or more. The next steps follow your choice."), Modifier.padding(bottom = 18.dp))
        val tall = ((room - 172.dp - noteHeight(2)) / 2).coerceIn(150.dp, 226.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Wish.entries.chunked(2).forEach { pair ->
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(6.dp)) {
                    pair.forEach { wish ->
                        val (label, icon) = when (wish) {
                            Wish.TRACK -> s.pick("Biết tiền đi đâu", "See where money goes") to EfIcons.Chart
                            Wish.LIMIT -> s.pick("Giữ hạn mức tháng", "Keep to a monthly limit") to EfIcons.Target
                            Wish.SPLIT -> s.pick("Chia bill với bạn bè", "Split bills with friends") to EfIcons.Split
                            Wish.CARDS -> s.pick("Theo dõi nhiều thẻ, nhiều loại tiền", "Follow several cards or currencies") to EfIcons.CreditCard
                        }
                        val on = wish in guide.wishes
                        // A card is wide and low: pushed out as far as the others it would no longer be one.
                        val shift = if (wish == Wish.CARDS) DpOffset(12.dp, 14.dp) else DpOffset(34.dp, 22.dp)
                        WishTile(label, icon, on, tall, shift, Modifier.weight(1f).fillMaxHeight()) {
                            save(guide.copy(wishes = if (on) guide.wishes - wish else guide.wishes + wish))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WishTile(label: String, icon: ImageVector, on: Boolean, tall: Dp, shift: DpOffset, modifier: Modifier, click: () -> Unit) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // The slab starts below the words, however many lines they take: they would be lost on it.
    var words by remember { mutableIntStateOf(0) }
    fun Density.slab(size: Size) = maxOf(.34f, (words + 22.dp.toPx()) / size.height).let { slanted(size, .5f to 1f, .28f to 1f, from = it) }
    Box(
        modifier.toggleable(on, source, null, role = Role.Checkbox) { click() }.efFocusRing(source, inside = true).heightIn(min = tall).clipToBounds().drawWithCache {
            val slab = slab(size)
            val hatch = efHatch(Color.Black.copy(alpha = .12f))
            onDrawBehind {
                if (on) { drawRect(colors.selected); drawSlab(slab, hatch) } else {
                    if (pressed) drawRect(colors.barPress) else drawRect(colors.bar)
                    drawRim(colors.barRim, 0f)
                }
            }
        },
    ) {
        val size = (if (shift.x > 20.dp) 158.dp else 138.dp) * (tall / 226.dp)
        Box(Modifier.matchParentSize().then(if (!on) Modifier else Modifier.drawWithCache { slab(this.size).let { onDrawWithContent { clipPath(it) { this@onDrawWithContent.drawContent() } } } })) {
            Icon(icon, null, Modifier.align(Alignment.BottomEnd).offset(shift.x, shift.y).requiredSize(size), if (on) EfFill.ink else colors.text.copy(alpha = .2f))
        }
        Column(Modifier.fillMaxSize().padding(14.dp), Arrangement.SpaceBetween) {
            Text(label, Modifier.padding(bottom = 8.dp), color = if (on) colors.selectedText else colors.text, style = CHOICE, onTextLayout = { words = it.size.height })
            Box(
                Modifier.size(26.dp).drawBehind {
                    if (on) drawRect(EfFill.accent)
                    drawRim(if (on) colors.controlRim else colors.borderControl, 0f, if (on) 1.dp else 1.5.dp)
                },
                Alignment.Center,
            ) { if (on) Icon(EfIcons.Check, null, Modifier.size(16.dp), EfFill.ink) }
        }
    }
}

/**
 * The question of a step above the answer so far, beside a slab that runs from [top] to [bottom], both fractions of the width.
 * The slab makes room for [corner], a label with its amount, and the words wrap before they reach it. [sign] stands giant on the slab.
 */
@Composable
private fun AnswerHero(
    question: String, top: Float, bottom: Float, height: Dp, sign: String? = null, corner: Pair<String, String>? = null, answer: @Composable () -> Unit,
) = LargeType {
    var edge by remember { mutableStateOf(Offset.Zero) }
    val measurer = rememberTextMeasurer()
    Layout(
        content = {
            Question(question)
            answer()
            if (corner != null) Column(Modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.End) {
                Text(corner.first, color = EfFill.ink, style = EfType.ui, maxLines = 1)
                Text(corner.second, color = EfFill.ink, style = EfType.figure.tabular(), maxLines = 1)
            }
        },
        modifier = Modifier.efBleed().fillMaxWidth().clipToBounds()
            .mapSlab { size -> Path().apply { moveTo(edge.x, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(edge.y, size.height); close() } }
            .then(if (sign == null) Modifier else Modifier.giantSign(sign, measurer)),
    ) { parts, constraints ->
        val width = constraints.maxWidth
        val side = 16.dp.roundToPx()
        val gap = 10.dp.roundToPx()
        val foot = 26.dp.roundToPx()
        val least = height.roundToPx()
        var from = width * top
        var to = width * bottom
        fun at(y: Int) = from + (to - from) * y / least
        val note = parts.getOrNull(2)?.measure(Constraints(maxWidth = width * 6 / 10))
        if (note != null) (at(6.dp.roundToPx() + note.height) - (width - side - note.width - gap)).takeIf { it > 0 }?.let { from -= it; to -= it }
        // A name longer than its number pushes the slab aside; an amount shrinks instead.
        if (sign != null) (28.dp.roundToPx() + parts[1].maxIntrinsicWidth(Constraints.Infinity) + gap - at(least - foot))
            .takeIf { it > 0 }?.coerceAtMost(width * .12f)?.let { from += it; to += it }
        var words = width
        repeat(3) {
            val end = if (words == width) 90.dp.roundToPx() else parts[0].maxIntrinsicHeight(words) + 4.dp.roundToPx()
            words = minOf(words, (minOf(from, at(end)) - side - gap).roundToInt())
        }
        val asked = parts[0].measure(Constraints(maxWidth = words))
        val low = least - foot
        val answered = parts[1].measure(Constraints(maxWidth = (minOf(at(low - 100.dp.roundToPx()), at(low)) - 28.dp.roundToPx() - gap).roundToInt()))
        val tall = maxOf(least, 4.dp.roundToPx() + asked.height + 14.dp.roundToPx() + answered.height + foot)
        edge = Offset(from, to)
        layout(width, tall) {
            asked.place(side, 4.dp.roundToPx())
            answered.place(28.dp.roundToPx(), tall - foot - answered.height)
            note?.place(width - side - note.width, 6.dp.roundToPx())
        }
    }
}

private fun Modifier.giantSign(sign: String, measurer: TextMeasurer) = drawWithCache {
    val single = sign.length == 1
    val want = (if (single) 268.dp else if (sign.length == 2) 150.dp else 96.dp).toPx()
    val natural = measurer.heavy(sign, want.toSp(), -.06f).size.width
    val px = want * (size.width * .46f / natural).coerceAtMost(1f)
    val text = measurer.heavy(sign, px.toSp(), -.06f)
    val right = size.width + (if (single) 14.dp else (-4).dp).toPx()
    val foot = size.height - (if (single) 3.dp else 16.dp).toPx()
    onDrawBehind { drawText(text, EfFill.ink, Offset(right - text.size.width, foot - text.firstBaseline)) }
}

private fun currencySign(code: String, s: AppStrings) = when (code) {
    "EUR" -> "€"; "VND" -> "₫"; "USD" -> "$"; "GBP" -> "£"; "JPY", "CNY" -> "¥"; "KRW" -> "₩"; "THB" -> "฿"; "SGD" -> "S$"; "AUD" -> "A$"
    else -> Currency.getInstance(code).getSymbol(s.dateLocale)
}

@Composable
private fun AskCurrency(guide: Guide, save: (Guide) -> Unit, next: (Guide) -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val local = defaultCurrency
    val chosen = guide.currency.ifEmpty { local }
    // Frozen while the screen is open, so a tapped tile stays under the finger.
    val options = remember { currencyChoices(listOf(chosen)) }
    val preset = remember { chosen == local }
    fun name(code: String) = Currency.getInstance(code).getDisplayName(s.dateLocale)
    Page({ Continue { next(guide.withCurrency(chosen)) } }) { room ->
        val rows = options.chunked(5)
        AnswerHero(
            s.pick("Bạn hay tiêu bằng tiền gì?", "Which currency do you spend most?"), .723f, .4f,
            (room - 105.dp * rows.size - 51.dp - noteHeight(2)).coerceIn(200.dp, 298.dp), currencySign(chosen, s),
        ) { EfNumber(chosen, name(chosen).uppercase(s.dateLocale), size = 62.dp) }
        Column(Modifier.padding(top = 18.dp, bottom = 14.dp).selectableGroup(), Arrangement.spacedBy(5.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { code ->
                        val on = code == chosen
                        Column(
                            Modifier.weight(1f).height(100.dp).selectable(on, null, null, role = Role.RadioButton) { save(guide.withCurrency(code)) }
                                .semantics { contentDescription = "$code, ${name(code)}" }
                                .drawBehind {
                                    drawRect(if (on) colors.selected else colors.bar)
                                    if (!on) drawRim(colors.barRim, 0f)
                                },
                        ) {
                            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 4.dp), Alignment.Center) {
                                EfFixedText(currencySign(code, s), if (on) colors.selectedText else colors.text, 30.dp, 30.dp)
                            }
                            Box(Modifier.fillMaxWidth().heightIn(min = 24.dp).background(if (on) EfFill.accent else colors.barLead), Alignment.Center) {
                                Text(code, Modifier.clearAndSetSemantics {}, if (on) EfFill.ink else colors.text, style = EfType.captionStrong, maxLines = 1)
                            }
                        }
                    }
                    repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Note((if (preset) s.pick("$local chọn sẵn theo vùng của máy. ", "$local comes from your phone's region. ") else "") +
            s.pick("Khoản nào dùng tiền khác thì đổi ngay lúc ghi.", "Any single entry can still use another one."))
    }
}

@Composable
private fun AskLimit(guide: Guide, state: Snapshot, today: LocalDate, save: (Guide) -> Unit, next: (Guide) -> Unit) {
    val s = LocalStrings.current
    val view = LocalView.current
    val unit = guide.currency
    val current = state.goals.firstOrNull { it.overall && it.currency == unit }
    val amount = guide.limit.ifEmpty { current?.let { typedAmount(it.amount, unit) }.orEmpty() }
    val goal = guide.typedGoal()
    val plan = goal ?: current
    val values = remember(state.activeEntries) { spendingValues(state.activeEntries, own = true) }
    Page({
        Later(if (current == null) s.pick("Để sau", "Later") else s.pick("Giữ nguyên", "Keep as it is")) { next(guide.copy(limit = "")) }
        Main(s.pick("Đặt hạn mức", "Set the limit"), EfIcons.Check, enabled = goal != null) { next(guide) }
    }) { room ->
        val tall = (room - 267.dp - noteHeight(2)).coerceIn(190.dp, 284.dp)
        AnswerHero(
            s.pick("Mỗi tháng chi tối đa?", "Your monthly limit?"), .557f, .86f, tall,
            corner = plan?.let { s.pick("Mỗi ngày khoảng", "Per day, about") to moneyText(perDay(it.amount, today), unit) },
        ) {
            EfNumber(typedText(amount, unit), s.pick("HẠN MỨC MỖI THÁNG", "MONTHLY LIMIT"), size = 104.dp * (tall / 284.dp), ink = if (amount.isEmpty()) Ef.colors.textMuted else Color.Unspecified)
        }
        // Two lines always, or the keys would jump while typing.
        Note(if (plan == null) s.pick("Sổ sẽ chia ra số tiền còn chi được mỗi ngày.", "The ledger turns it into what is left for each day.")
        else if (today.dayOfMonth == 1) "" else {
            // The same figure Today will open with.
            val status = budgetStatus(plan, values, today, start = ledgerStart(state.activeEntries, today))
            if (status.since == null) moneyText(roughly(status.leftToday.coerceAtLeast(0)), unit).let {
                s.pick("Tháng này còn ${s.days(status.daysLeft)}, nên hôm nay chi được khoảng $it.", "With ${s.days(status.daysLeft)} left this month, today starts at about $it.")
            } else moneyText(roughly(status.limit), unit).let {
                s.pick("Tháng này chỉ tính ${s.days(status.daysLeft)} còn lại, khoảng $it. Từ tháng sau tính đủ.",
                    "This month only counts the ${s.days(status.daysLeft)} left, about $it. The full limit starts next month.")
            }
        }, Modifier.padding(top = 14.dp).heightIn(min = 44.dp * LocalDensity.current.fontScale))
        EfKeypad({ key ->
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            save(guide.copy(limit = typeAmount(if (guide.limit.isEmpty() && key != BACKSPACE) "" else amount, key, unit)))
        }, Modifier.padding(top = 14.dp), if (fractionDigits(unit) == 0) "000" else ",")
    }
}

@Composable
private fun AskMethod(guide: Guide, save: (Guide) -> Unit, next: (Guide) -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val chosen = guide.method.ifEmpty { CASH }
    Page({ Continue { next(guide.copy(method = chosen)) } }) { room ->
        val tall = (room - 253.dp - noteHeight(1)).coerceIn(190.dp, 360.dp)
        Box(Modifier.efBleed().fillMaxWidth().height(tall).clipToBounds().drawWithCache {
            val top = 82.dp.toPx()
            val dots = gridPoints(Size(size.width, size.height - top))
            val fade = Brush.horizontalGradient(listOf(colors.text.copy(alpha = 0f), colors.text.copy(alpha = .12f)))
            onDrawBehind { translate(top = top) { drawPoints(dots, PointMode.Points, fade, 5.dp.toPx(), StrokeCap.Square) } }
        }) {
            val size = 348.dp * (tall / 360.dp)
            PayMethod.of(chosen)?.let {
                Icon(efMethodIcon(it), null, Modifier.align(Alignment.TopEnd).offset(74.dp * (tall / 360.dp), 12.dp).requiredSize(size).rotate(-14f), colors.text)
            }
            Question(s.pick("Bạn hay trả bằng gì?", "How do you usually pay?"), Modifier.padding(start = 16.dp, top = 6.dp).width(200.dp))
        }
        Column(Modifier.selectableGroup(), Arrangement.spacedBy(EfSpace.bars)) {
            PayMethod.entries.forEach {
                EfBar(s.methodLabel(it), icon = efMethodIcon(it), selected = it.id == chosen, role = Role.RadioButton, onClick = { save(guide.copy(method = it.id)) })
            }
        }
        Note(s.pick("Khoản đầu tiên sẽ chọn sẵn cách này.", "Your first entry starts with it."), Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun AskReminder(guide: Guide, save: (Guide) -> Unit, next: (Guide) -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val current = remember { Reminder.time(context) }
    val chosen = guide.reminder.ifEmpty { current?.toString() ?: "21:00" }
    // Refusing is a fine answer: nothing is scheduled and the guide moves on.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        next(guide.copy(reminder = if (granted) chosen else ""))
    }
    Page({
        Later(if (current == null) s.pick("Không cần nhắc", "No reminder") else s.pick("Giữ nguyên", "Keep as it is")) { next(guide.copy(reminder = "")) }
        Main(s.pick("Nhắc lúc $chosen", "Remind me at $chosen"), EfIcons.Bell) {
            if (Reminder.allowed(context)) next(guide.copy(reminder = chosen)) else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }) { room ->
        val hours = (listOf(20, 21, 22).map { LocalTime.of(it, 0) } + listOfNotNull(current)).distinct().sorted().map(LocalTime::toString)
        Question(s.pick("Nhắc bạn mỗi tối?", "A nudge each evening?"), Modifier.padding(top = 8.dp, bottom = 26.dp))
        val share = ((room - 160.dp) / (36.dp + 114.dp * hours.size)).coerceIn(.66f, 1f)
        Column(Modifier.efBleed().selectableGroup(), Arrangement.spacedBy(10.dp)) {
            hours.forEach { hour -> Hour(hour, hour == chosen, share) { save(guide.copy(reminder = hour)) } }
        }
        Note(s.pick("Một phút xem lại rồi chốt sổ. Thông báo không hiện số tiền.", "One minute to review and close the day. No amounts are shown."), Modifier.padding(top = 24.dp))
    }
}

@Composable
private fun Hour(hour: String, on: Boolean, share: Float, click: () -> Unit) {
    val colors = Ef.colors
    Row(
        Modifier.fillMaxWidth().padding(end = if (on) 16.dp else 0.dp).height((if (on) 150.dp else 104.dp) * share)
            .selectable(on, null, null, role = Role.RadioButton, onClick = click).semantics { contentDescription = hour }
            .drawBehind { if (on) drawRect(colors.selected) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(64.dp).fillMaxHeight().then(if (on) Modifier.background(EfFill.accent).efHatch(Color.Black.copy(alpha = .12f)) else Modifier),
            Alignment.Center,
        ) { if (on) Icon(EfIcons.Bell, null, Modifier.size(34.dp), EfFill.ink) }
        val size = (if (on) 106.dp else 74.dp) * share
        EfFixedText(hour, if (on) colors.selectedText else colors.textMuted, size, size, Modifier.padding(start = 18.dp, end = 8.dp))
    }
}

@Composable
private fun AskFirst(log: () -> Unit, skip: () -> Unit) {
    val s = LocalStrings.current
    val colors = Ef.colors
    Page({
        Later(s.pick("Để sau", "Later"), skip)
        Main(s.pick("Ghi khoản đầu tiên", "Log the first one"), EfIcons.Plus, click = log)
    }) { room ->
        val tall = (room - 166.dp - noteHeight(2)).coerceIn(190.dp, 378.dp)
        Box(
            Modifier.efBleed().fillMaxWidth().height(tall).drawWithCache {
                val left = slanted(size, 0f to .46f, 0f to .22f)
                val right = slanted(size, .795f to 1f, .555f to 1f)
                onDrawBehind { drawPath(left, colors.bar); drawPath(right, colors.bar) }
            }.mapSlab { slanted(it, .475f to .78f, .235f to .54f) },
        ) {
            val share = tall / 378.dp
            listOf(EfIcons.Food, EfIcons.Train, EfIcons.Shop).forEachIndexed { i, icon ->
                // One above the middle, one on it, one below: they follow the slant.
                Icon(icon, null, Modifier.align(BiasAlignment(-1f + i, 0f)).offset(if (i == 0) 5.dp else if (i == 2) (-5).dp else 0.dp, (84.dp * (i - 1) - 7.dp) * share)
                    .size((if (i == 1) 132.dp else 126.dp) * share), if (i == 1) EfFill.ink else colors.text)
            }
        }
        Poster(s.pick("Thử ghi\nmột khoản", "Try logging\none entry"), Modifier.padding(top = 22.dp, bottom = 8.dp))
        Note(s.pick("Khoản gần nhất bạn chi là gì? Ly cà phê, bữa trưa hay vé xe đều được.", "What did you pay for last? A coffee, lunch or a bus ticket will do."))
    }
}

@Composable
private fun Ready(guide: Guide, state: Snapshot, today: LocalDate, end: (NextMove?) -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val motion = Ef.motion
    val pop = remember { Animatable(.6f) }
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        pop.animateTo(1f, tween(motion.frame, easing = EfMotion.EaseOut))
    }
    val first = state.activeEntries.firstOrNull()?.takeIf { !guide.known }
    val limit = guide.goal() ?: state.goals.firstOrNull { it.overall && it.currency == guide.currency }
    val facts = buildList {
        if (first != null) add(Triple(efCategoryIcon(first.category), s.categoryLabel(first.category), moneyText(first.amount, first.currency)))
        // A limit already names the currency.
        if (guide.passed(GuideStep.CURRENCY) && limit == null) add(Triple(EfIcons.Coins, s.pick("Loại tiền", "Currency"), guide.currency))
        if (guide.passed(GuideStep.LIMIT)) add(Triple(EfIcons.Target, s.pick("Hạn mức", "Monthly limit"),
            limit?.let { moneyText(it.amount, it.currency) } ?: s.pick("Để sau", "Later")))
        if (guide.passed(GuideStep.METHOD)) PayMethod.of(guide.method)?.let { add(Triple(efMethodIcon(it), s.pick("Hay trả bằng", "Usual payment"), s.methodLabel(it))) }
        if (guide.passed(GuideStep.REMINDER)) add(Triple(EfIcons.Clock, s.pick("Nhắc buổi tối", "Evening reminder"),
            (guide.reminderTime() ?: Reminder.time(context))?.toString() ?: s.pick("Tắt", "Off")))
    }
    Page({ Main(s.pick("Vào sổ", "Open the ledger"), EfIcons.ArrowRight) { end(null) } }) { room ->
        val tall = (room - 53.dp * facts.size - 150.dp).coerceIn(180.dp, 276.dp)
        val share = tall / 276.dp
        Box(Modifier.efBleed().fillMaxWidth().height(tall).clipToBounds().doneLine(), Alignment.TopCenter) {
            Spacer(Modifier.padding(horizontal = 20.dp).padding(top = 14.dp).fillMaxWidth().height(197.dp * share).efGrid(Ef.colors.text.copy(alpha = .13f)))
            Box(Modifier.padding(top = 20.dp * share).graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
                LargeType {
                    if (first != null) EfNumber("1", s.pick("KHOẢN ĐẦU TIÊN ĐÃ VÀO SỔ", "YOUR FIRST ENTRY IS IN"), size = 228.dp * share, grid = false)
                    else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(EfIcons.Check, null, Modifier.size(178.dp * share), Ef.colors.text)
                        Text(s.pick("SỔ CỦA BẠN ĐÃ SẴN SÀNG", "YOUR LEDGER IS READY"),
                            Modifier.padding(top = 4.dp).background(Ef.colors.text).padding(horizontal = 8.dp), Ef.colors.canvas, style = CHIP, maxLines = 1)
                    }
                }
            }
        }
        Column(Modifier.padding(top = 18.dp), Arrangement.spacedBy(EfSpace.bars)) { facts.forEach { (icon, label, value) -> EfBar(label, icon = icon, amount = value) } }
        Suggestion(guide.nextMove(limited = limit != null), end)
    }
}

private val CHIP = efStyle(12, 19, FontWeight.Medium, .05.em)

/** A lit line along the foot. */
private fun Modifier.doneLine() = drawWithCache {
    val clear = EfFill.accent.copy(alpha = 0f)
    val line = Brush.horizontalGradient(0f to clear, .24f to EfFill.accent, .76f to EfFill.accent, 1f to clear)
    val foot = Offset(size.width / 2, size.height)
    val light = Brush.radialGradient(listOf(EfFill.accent.copy(alpha = .4f), clear), foot, foot.x)
    onDrawBehind {
        scale(1f, 24.dp.toPx() / foot.x, foot) { drawCircle(light, foot.x, foot) }
        drawRect(line, Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()))
    }
}

@Composable
private fun Suggestion(move: NextMove, end: (NextMove?) -> Unit) {
    val s = LocalStrings.current
    val (text, icon) = when (move) {
        NextMove.LIMIT -> s.pick("Đặt hạn mức tháng", "Set a monthly limit") to EfIcons.Target
        NextMove.CARD -> s.pick("Thêm từng thẻ vào sổ", "Add each of your cards") to EfIcons.CreditCard
        NextMove.SPLIT -> s.pick("Chia hóa đơn trong Nhật ký", "Split a bill in the Journal") to EfIcons.Split
        NextMove.CATEGORY_LIMIT -> s.pick("Đặt hạn mức riêng cho danh mục", "Set limits for categories") to EfIcons.Shop
        NextMove.ANALYSIS -> s.pick("Xem tiền đi đâu ở Phân tích", "See where money goes") to EfIcons.Chart
        NextMove.CLOSE_DAY -> s.pick("Tối nay dành một phút chốt sổ", "Close the day tonight") to EfIcons.Flame
    }
    val goes = move != NextMove.CLOSE_DAY
    EfSection(s.pick("Bước tiếp theo", "Next step"))
    EfBar(text, icon = icon, selected = true, tail = EfIcons.ChevronRight.takeIf { goes }, onClick = { end(move) }.takeIf { goes })
    // The one move whose way is not visible from where it leads.
    if (move == NextMove.SPLIT) Note(s.pick("Mở khoản đó trong Nhật ký rồi chọn Chia hóa đơn, sổ chỉ tính phần của bạn.",
        "Open it in the Journal and choose Split bill. Only your share is counted."), Modifier.padding(top = 10.dp))
}

@Composable
private fun HintLine(text: String, modifier: Modifier = Modifier, close: (() -> Unit)? = null) {
    val colors = Ef.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 40.dp).drawBehind {
            drawRect(colors.bar)
            drawRim(colors.barRim, 0f)
            drawRect(colors.controlRim, size = Size(5.dp.toPx(), size.height))
            drawRect(EfFill.accent, size = Size(4.dp.toPx(), size.height))
        }.padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f).padding(end = if (close == null) 12.dp else 0.dp).padding(vertical = 8.dp), colors.text, style = EfType.ui)
        if (close != null) CompositionLocalProvider(LocalContentColor provides colors.textMuted) {
            EfIconButton(EfIcons.Close, LocalStrings.current.pick("Tắt gợi ý", "Dismiss tip"), close, size = EfSize.Small)
        }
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

/** The line in Settings that opens the guide again. */
@Composable
fun GuidePanel(open: () -> Unit) =
    EfBar(LocalStrings.current.pick("Xem lại hướng dẫn", "Show the guide again"), icon = EfIcons.Help, tail = EfIcons.ChevronRight, onClick = open)
