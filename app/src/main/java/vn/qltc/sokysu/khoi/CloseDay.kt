package vn.qltc.sokysu.khoi

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.view.WindowCompat
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.launch
import vn.qltc.sokysu.Ignition
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.StepHost
import vn.qltc.sokysu.StreakFlame
import vn.qltc.sokysu.TurningCount
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Question
import vn.qltc.sokysu.data.Review
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.received
import vn.qltc.sokysu.data.reviews
import vn.qltc.sokysu.data.spendingValues
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.totals
import vn.qltc.sokysu.khoi.ef.BASELINE_DROP
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfDay
import vn.qltc.sokysu.khoi.ef.EfDays
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFixedText
import vn.qltc.sokysu.khoi.ef.EfFont
import vn.qltc.sokysu.khoi.ef.EfFooter
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfSurface
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.contourImage
import vn.qltc.sokysu.khoi.ef.drawRim
import vn.qltc.sokysu.khoi.ef.drawSlab
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efContour
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efPage
import vn.qltc.sokysu.khoi.ef.efStyle
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.rememberIgnition
import vn.qltc.sokysu.sparks
import vn.qltc.sokysu.ui.Hint
import vn.qltc.sokysu.ui.LocalCategories
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.topupNote

/**
 * Full-screen task on top of the ledger; swallows touches so nothing underneath reacts. It keeps clear of the status bar and the
 * system keyboard. Side margins and the gesture bar are the content's: [EfHeader] and [EfFooter] bring their own, everything
 * between them stands [EfSpace.gutter] in. With [fullHeight] the content also runs under the status bar.
 */
@Composable
fun Overlay(close: () -> Unit, fullHeight: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = close)
    Box(Modifier.fillMaxSize().efPage().pointerInput(Unit) {}, Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxSize().then(if (fullHeight) Modifier else Modifier.statusBarsPadding().displayCutoutPadding()).imePadding(),
            content = content,
        )
    }
}

private sealed interface Step {
    data class Ask(val review: Review) : Step
    data object Confirm : Step
}

/** The daily minute: one question per screen, then a last look at the day, then the streak. */
@Composable
fun CloseDay(
    model: LedgerModel, state: Snapshot, view: Overview, day: LocalDate, today: LocalDate, add: () -> Unit, close: () -> Unit,
) {
    var handled by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var done by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Answers can settle later questions too (one alias covers many charges), so the queue is always derived.
    // Checks are frozen: closing the day must not reshuffle the steps behind the final screen.
    val checks = remember { state.checks }
    val before = remember { view.streak }
    val queue = remember(state.entries, state.cards, handled) {
        reviews(state.entries, state.cards, checks, day).filter { it.key !in handled }
    }
    fun answer(key: String, action: (suspend () -> Unit)? = null) {
        error = ""
        scope.launch {
            try {
                action?.invoke()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (key !in handled) handled = handled + key
            } catch (failure: IllegalArgumentException) {
                error = s.saveError(failure)
            }
        }
    }
    fun confirm() {
        error = ""
        scope.launch {
            try {
                model.edit { closeDay(day, today) }
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                done = true
            } catch (failure: IllegalArgumentException) {
                error = s.saveError(failure)
            }
        }
    }

    if (done) return Overlay(close, fullHeight = true) { Finished(before, view, close) }
    val step = queue.firstOrNull()?.let(Step::Ask) ?: Step.Confirm
    val rows = remember(state.activeEntries, day) { state.activeEntries.filter { it.date == day.toString() } }
    // Topping up a card spends nothing, so on its own it still makes a quiet day.
    val quiet = rows.all { it.effectiveKind == Kind.TOPUP }
    Overlay(close) {
        EfHeader(s.pick("Chốt sổ", "Close the day"), leading = { EfHeaderButton(EfIcons.Close, s.close, close) }, below = 0.dp) {
            Steps(handled.size + 1, handled.size + queue.size + 1)
        }
        if (!state.demo) OneTimeHint(
            model.guide, Hint.CLOSE_DAY,
            s.pick("Chốt sổ là xác nhận đã ghi đủ. Ngày không chi cũng tính.", "Closing confirms the day is complete. Days without spending count too."),
            Modifier.padding(horizontal = EfSpace.gutter).padding(top = 10.dp),
        )
        StepHost(step, if (step is Step.Ask) handled.size else 1000, Modifier.weight(1f), { if (it is Step.Ask) it.review.key else it.toString() }) { page ->
            when (page) {
                is Step.Ask -> {
                    val (entry, question) = page.review
                    if (question == Question.CATEGORY) AskCategory(entry, today, state.activeEntries, state.exchange) { category ->
                        answer(page.review.key) { model.edit { recategorize(entry.id, category) } }
                    } else AskCard(entry, today, state) { card ->
                        answer(page.review.key) { model.edit { assign(entry.id, card) } }
                    }
                }
                Step.Confirm -> ConfirmDay(rows, state.activeEntries, view.exchange, quiet, day == today, add)
            }
        }
        if (error.isNotBlank()) EfAlert(error, EfMood.Danger, Modifier.padding(horizontal = EfSpace.gutter).padding(bottom = 10.dp))
        EfFooter {
            if (step is Step.Ask) EfButton(s.pick("Để sau", "Later"), { answer(step.review.key) }, Modifier.weight(1f), EfIcons.SkipNext, EfTone.Tertiary, EfSize.Large)
            else EfButton(
                if (quiet) s.pick("Đúng, chốt sổ", "Right, close it") else s.pick("Đủ rồi, chốt sổ", "Complete, close it"),
                ::confirm, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large,
            )
        }
    }
}

/** Slanted marks for the steps behind, the one at hand and those ahead. Many steps share the width of five. */
@Composable
private fun Steps(step: Int, count: Int) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val spoken = s.pick("Bước $step trên $count", "Step $step of $count")
    Row(
        Modifier.padding(end = 6.dp).clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size((22 * count.coerceAtMost(5)).dp, 10.dp).drawWithCache {
            val each = size.width / count
            val gap = minOf(4.dp.toPx(), each * .3f)
            val lean = size.height * .445f / 2
            val mark = Path().apply { moveTo(lean, 0f); lineTo(each - gap + lean, 0f); lineTo(each - gap - lean, size.height); lineTo(-lean, size.height); close() }
            onDrawBehind {
                repeat(count) { i ->
                    drawContext.canvas.save()
                    drawContext.canvas.translate(i * each, 0f)
                    drawPath(mark, if (i < step - 1) EfFill.slab else if (i == step - 1) colors.text else colors.borderControl)
                    if (i < step - 1) drawPath(mark, colors.controlRim, style = Stroke(1.dp.toPx()))
                    drawContext.canvas.restore()
                }
            }
        })
        Text("$step/$count", style = STEP, maxLines = 1)
    }
}

private val STEP = efStyle(15, 20, FontWeight.Medium).tabular()

@Composable
private fun Ask(text: String, hint: String? = null) = Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 9.dp)) {
    Text(text, Modifier.semantics { heading() }, style = QUESTION)
    hint?.let { Text(it, Modifier.padding(top = 4.dp), color = Ef.colors.textMuted, style = EfType.ui) }
}

private val QUESTION = efStyle(24, 30, FontWeight.Bold)

/** Larger text needs more of the picture above the answers. */
@Composable
private fun atLeast(height: Int) = (height * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)).dp

@Composable
private fun AskCategory(entry: Entry, today: LocalDate, entries: List<Entry>, exchange: Exchange, pick: (String) -> Unit) {
    val s = LocalStrings.current
    val guess = remember(entry.id) { suggestCategory(entry.merchant, entries).takeIf { it != OTHER } }
    UnderHero(atLeast(180), Modifier.fillMaxSize(), 268.dp, hero = { Unsorted(entry, today) }) {
        Column(Modifier.padding(horizontal = EfSpace.gutter).padding(bottom = 16.dp), Arrangement.spacedBy(EfSpace.bars)) {
            dualMoneyText(entry.amount, entry.currency, exchange)?.let { Text(it, style = EfType.ui, color = Ef.colors.textMuted) }
            Ask(s.pick("Khoản này thuộc về đâu?", "Where does this belong?"))
            guess?.let { Tile(s.categoryLabel(it), icon = efCategoryIcon(it), note = s.pick("Gợi ý", "Suggested"), selected = true, height = 56.dp) { pick(it) } }
            Pairs(LocalCategories.current.options(false).filter { it != guess && it != OTHER }) { category, cell ->
                Tile(s.categoryLabel(category), cell, efCategoryIcon(category)) { pick(category) }
            }
            Tile(s.pick("Đúng là khoản khác", "Really is other"), icon = efCategoryIcon(OTHER)) { pick(OTHER) }
        }
    }
}

/** What was bought, next to a question mark that fills the slab. */
@Composable
private fun Unsorted(entry: Entry, today: LocalDate) {
    val s = LocalStrings.current
    val colors = Ef.colors
    val measurer = rememberTextMeasurer(cacheSize = 2)
    var foot by remember { mutableStateOf(0f) }
    val at = "${s.dateHeading(entry.date, today)} · ${entry.time}"
    val amount = moneyText(entry.amount, entry.currency)
    Layout(
        content = {
            Text(at, color = colors.textMuted, style = EfType.ui, maxLines = 1)
            Text(entry.merchant, Modifier.padding(top = 2.dp, bottom = 6.dp), style = if (entry.merchant.length > 18) EfType.title else MERCHANT, maxLines = 4, overflow = TextOverflow.Ellipsis)
            EfFixedText(amount, colors.text, 44.dp, 44.dp)
        },
        modifier = Modifier.clearAndSetSemantics { contentDescription = "${entry.merchant}, $amount, $at" }.drawWithCache {
            val shape = Path().apply { moveTo(size.width * .66f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(foot, size.height); close() }
            val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f))
            val px = size.height * .978f
            val mark = measurer.measure("?", TextStyle(fontFamily = EfFont, fontWeight = FontWeight.Black, fontSize = px.toSp()), softWrap = false, maxLines = 1)
            val place = Offset(size.width - 14.dp.toPx() - mark.size.width, size.height * .127f + px * (.4f + BASELINE_DROP) - mark.firstBaseline)
            onDrawBehind {
                drawSlab(shape, hatch)
                drawText(mark, EfFill.ink, place)
            }
        },
    ) { (moment, words, sum), constraints ->
        val left = EfSpace.gutter.roundToPx()
        val side = left + 14.dp.roundToPx()
        val low = constraints.maxHeight - 22.dp.roundToPx()
        // The edge leans to the left: the higher a line stands, the longer it may be.
        val time = moment.measure(Constraints(maxWidth = (constraints.maxWidth * .6f).toInt() - left))
        val number = sum.measure(Constraints(maxWidth = (constraints.maxWidth * .58f).toInt() - side))
        val name = words.measure(
            Constraints(maxWidth = (constraints.maxWidth * .5f).toInt() - side, maxHeight = (low - number.height - time.height - 8.dp.roundToPx()).coerceAtLeast(0)),
        )
        foot = maxOf(constraints.maxWidth * .43f, (side + number.width).toFloat())
        layout(constraints.maxWidth, constraints.maxHeight) {
            number.place(left, low - number.height)
            name.place(left, low - number.height - name.height)
            time.place(left, low - number.height - name.height - time.height)
        }
    }
}

private val MERCHANT = efStyle(26, 32, FontWeight.Bold)

@Composable
private fun AskCard(entry: Entry, today: LocalDate, state: Snapshot, pick: (String) -> Unit) {
    val s = LocalStrings.current
    val time = if (entry.date == today.toString()) entry.time else "${s.dateHeading(entry.date, today)} · ${entry.time}"
    UnderHero(
        atLeast(250), Modifier.fillMaxSize(), 342.dp,
        hero = {
            Column(Modifier.padding(start = EfSpace.gutter, top = 18.dp)) {
                WalletArt(entry.cardRaw, Modifier.weight(1f).padding(start = 24.dp))
                EfBar(entry.merchant, Modifier.padding(top = 16.dp, end = EfSpace.gutter), efCategoryIcon(entry.category), note = time, amount = moneyText(entry.amount, entry.currency))
            }
        },
    ) {
        Column(Modifier.padding(horizontal = EfSpace.gutter).padding(bottom = 16.dp), Arrangement.spacedBy(EfSpace.bars)) {
            dualMoneyText(entry.amount, entry.currency, state.exchange)?.let { Text(it, style = EfType.ui, color = Ef.colors.textMuted) }
            Ask(
                s.pick("Bạn trả bằng thẻ nào?", "Which card did you use?"),
                // The name Wallet sent is what the choice is remembered by; without one there is nothing to recognize.
                if (entry.cardRaw.isBlank()) null
                else s.pick("Chọn một lần, sổ sẽ tự nhận ra ở những lần sau.", "Pick once and the ledger will recognize it from now on."),
            )
            state.cards.forEach { card ->
                val hint = if (card.currency == entry.currency) null else
                    s.pick("Tự quy đổi ${entry.currency} → ${card.currency}", "Auto-converts ${entry.currency} → ${card.currency}")
                BigBar(card.name, hint) { pick(card.id) }
            }
        }
    }
}

private val LAST_DIGITS = Regex("(\\d{4})\\D*$")
private val MASK = Regex("[\\s•·*xX.…-]+$")

/** "Visa •• 4021" → "Visa" and "4021"; a name without digits stays whole. */
internal fun walletName(raw: String): Pair<String, String?> {
    val digits = LAST_DIGITS.find(raw) ?: return raw.trim() to null
    return raw.take(digits.range.first).replace(MASK, "").trim() to digits.groupValues[1]
}

/** The card as Wallet described it, its last digits largest: that is what is compared with the card in hand. */
@Composable
private fun WalletArt(raw: String, modifier: Modifier) {
    val s = LocalStrings.current
    val (name, digits) = walletName(raw)
    val label = s.pick("TÊN WALLET GỬI", "NAME FROM WALLET")
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)).background(EfFill.slab)
            .efHatch(Color.Black.copy(alpha = .12f)).efContour(EfFill.ink.copy(alpha = .3f), 420.dp, .6f, .4f)
            .padding(start = 24.dp, top = 18.dp, end = 20.dp, bottom = 22.dp),
    ) {
        Spacer(Modifier.size(42.dp, 32.dp).drawBehind {
            val line = 2.dp.toPx()
            drawRim(EfFill.ink, 5.dp.toPx(), 2.dp)
            drawRect(EfFill.ink, Offset((size.width - line) / 2, 0f), Size(line, size.height))
            drawRect(EfFill.ink, Offset(0f, (size.height - line) / 2), Size(size.width, line))
        })
        if (digits == null && name.isNotEmpty()) Column(Modifier.align(Alignment.BottomStart).semantics(mergeDescendants = true) {}) {
            Text(name, color = EfFill.ink, style = if (name.length > 20) CARD_LONG else CARD_NAME, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(label, Modifier.padding(top = 6.dp).background(EfFill.ink).padding(horizontal = 8.dp), color = EfFill.accent, style = CHIP, maxLines = 1)
        } else {
            if (name.isNotEmpty()) Text(
                name, Modifier.align(Alignment.TopEnd).padding(start = 62.dp), color = EfFill.ink, style = CARD_BRAND, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            // 44 dp for the line with the chip, 23 dp for the label; digits are .8 of their size tall.
            EfNumber(
                digits ?: "••••", if (digits == null) s.pick("CHƯA RÕ THẺ", "CARD UNKNOWN") else label, Modifier.align(Alignment.BottomStart),
                ((maxHeight - 67.dp) / .8f).coerceIn(40.dp, 128.dp), EfNumberTone.OnSlab,
            )
        }
    }
}

private val CARD_BRAND = efStyle(22, 32, FontWeight.Bold)
private val CARD_NAME = efStyle(36, 42, FontWeight.Black)
private val CARD_LONG = efStyle(26, 32, FontWeight.Black)
private val CHIP = efStyle(12, 19, FontWeight.Medium, .05.em)

/** A bar half as tall again, for a choice between a few things that matters. */
@Composable
private fun BigBar(title: String, hint: String?, onClick: () -> Unit) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 68.dp).clickable(source, null, role = Role.Button, onClick = onClick).drawBehind {
            if (pressed) drawRect(colors.barPress) else drawRect(colors.bar)
            drawRim(colors.barRim, 0f)
            drawRect(colors.barLead, size = Size(68.dp.toPx(), size.height))
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(68.dp), Alignment.Center) { Icon(EfIcons.CreditCard, null, Modifier.size(32.dp), colors.text) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = CARD_CHOICE)
            hint?.let { Text(it, style = EfType.ui, color = colors.textMuted) }
        }
        Icon(EfIcons.ChevronRight, null, Modifier.padding(end = 12.dp).size(14.dp), colors.textMuted)
    }
}

private val CARD_CHOICE = efStyle(18, 26, FontWeight.Medium)

@Composable
private fun ConfirmDay(rows: List<Entry>, entries: List<Entry>, exchange: Exchange, quiet: Boolean, today: Boolean, add: () -> Unit) {
    val s = LocalStrings.current
    val title = if (today) {
        if (quiet) s.pick("Hôm nay không chi gì?", "Nothing spent today?") else s.pick("Sổ hôm nay đủ chưa?", "Is today complete?")
    } else {
        if (quiet) s.pick("Hôm qua không chi gì?", "Nothing spent yesterday?") else s.pick("Sổ hôm qua đủ chưa?", "Is yesterday complete?")
    }
    Column(Modifier.fillMaxSize().padding(horizontal = EfSpace.gutter)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 8.dp), Arrangement.spacedBy(14.dp)) {
            Text(title, Modifier.semantics { heading() }, style = QUESTION)
            Bill(rows, entries, exchange, quiet)
        }
        EfBar(s.pick("Thêm khoản còn thiếu", "Add a missing entry"), Modifier.padding(top = 8.dp, bottom = 16.dp), EfIcons.Plus, tail = EfIcons.ChevronRight, onClick = add)
    }
}

/** The whole day as one receipt. Lines show the same share the total is made of, so they add up. */
@Composable
private fun Bill(rows: List<Entry>, entries: List<Entry>, exchange: Exchange, quiet: Boolean) {
    val s = LocalStrings.current
    val spent = remember(rows, entries) { spendingValues(rows, own = true, allEntries = entries) }
    val shares = remember(spent) { spent.associate { it.entry.id to it.amount } }
    val earned = totals(received(rows, Kind.INCOME)).toSortedMap()
    val refunds = spent.filter { it.entry.effectiveKind == Kind.REFUND }
    val topups = totals(received(rows, Kind.TOPUP))
    val count = " · " + s.txCount(rows.size)
    val onlyRefunds = refunds.isNotEmpty() && refunds.size == spent.size
    val out = totals(spent).toSortedMap()
    val (label, figures) = when {
        quiet -> s.pick("Không chi", "No spending") to listOf(moneyText(0, exchange.report))
        onlyRefunds -> s.kindTitle(Kind.REFUND) + count to out.map { (unit, amount) -> "+" + moneyText(-amount, unit) }
        spent.isEmpty() -> s.kindTitle(Kind.INCOME) + count to earned.map { (unit, amount) -> "+" + moneyText(amount, unit) }
        else -> s.pick("Phần của bạn", "Your share") + count to out.map { (unit, amount) -> moneyText(amount, unit) }
    }
    val notes = buildList {
        if (figures.size > 1 && spent.isNotEmpty()) exchange.total(spent, exchange.report)?.let {
            val total = APPROX + (if (onlyRefunds) "+" else "") + moneyText(if (onlyRefunds) -it else it, exchange.report)
            add(s.pick("Cộng lại $total theo tỷ giá bạn nhập", "$total in total at your rates"))
        }
        if (refunds.isNotEmpty() && !onlyRefunds) add(amountsText(totals(refunds.map { it.copy(amount = -it.amount) })).let { s.pick("Đã trừ $it hoàn tiền.", "After $it in refunds.") })
        if (topups.isNotEmpty()) add(topupNote(topups, s))
        if (quiet) add(s.pick(
            "Ngày không chi vẫn được tính vào chuỗi. Nếu còn khoản nào chưa ghi, thêm ngay bây giờ.",
            "A day without spending still counts. If something is missing, add it now.",
        ))
    }
    val outer = Ef.colors
    EfSurface(dark = !outer.dark) {
        val colors = Ef.colors
        Column(Modifier.fillMaxWidth().background(outer.selected, Receipt).padding(bottom = 26.dp)) {
            Spacer(Modifier.fillMaxWidth().height(8.dp).background(EfFill.slab).efHatch(Color.Black.copy(alpha = .12f)))
            Column(Modifier.padding(horizontal = 16.dp)) {
                Column(Modifier.padding(start = 8.dp, top = 24.dp, end = 8.dp, bottom = 16.dp), Arrangement.spacedBy(20.dp)) {
                    figures.forEachIndexed { i, figure ->
                        EfNumber(figure, label.uppercase().takeIf { i == figures.lastIndex }, size = if (figures.size == 1) 96.dp else 60.dp, chip = colors.text, onChip = outer.text)
                    }
                }
                notes.forEach { Text(it, Modifier.padding(bottom = 12.dp), color = colors.textMuted, style = EfType.ui) }
                if (spent.isNotEmpty() && !onlyRefunds) earned.forEach { (unit, amount) ->
                    BillLine(EfIcons.ArrowDown, s.kindTitle(Kind.INCOME), "+" + moneyText(amount, unit), incoming = true)
                }
                rows.forEach { entry ->
                    val incoming = entry.effectiveKind == Kind.INCOME || entry.effectiveKind == Kind.REFUND
                    val whole = moneyText(entry.amount, entry.currency)
                    BillLine(
                        if (entry.effectiveKind == Kind.TOPUP) EfIcons.CreditCard else efCategoryIcon(entry.category), entry.merchant, (if (incoming) "+" else "") + moneyText(abs(shares[entry.id] ?: entry.amount), entry.currency),
                        note = if (entry.split) whole else if (entry.effectiveKind != Kind.EXPENSE) s.kindTitle(entry.effectiveKind).takeIf { it != entry.merchant } else null,
                        spoken = if (entry.split) s.pick("Hóa đơn $whole, đã chia", "Bill of $whole, split") else null,
                        incoming = incoming, faint = entry.effectiveKind == Kind.TOPUP,
                    )
                }
            }
        }
    }
}

/** One line of the receipt. [spoken] says what a [note] with the split sign means. */
@Composable
private fun BillLine(
    icon: ImageVector, title: String, amount: String, note: String? = null, spoken: String? = null, incoming: Boolean = false, faint: Boolean = false,
) {
    val colors = Ef.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.drawBehind {
            val dash = 3.dp.toPx()
            drawLine(colors.text.copy(alpha = .34f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
        },
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), colors.text)
        Text(title, Modifier.weight(1f), style = EfType.bar, maxLines = 1, overflow = TextOverflow.Ellipsis)
        note?.let {
            Row(if (spoken == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                if (spoken != null) Icon(EfIcons.Split, null, Modifier.size(14.dp), colors.textMuted)
                Text(it, color = colors.textMuted, style = EfType.ui.tabular(), maxLines = 1)
            }
        }
        Text(
            amount, Modifier.widthIn(min = 62.dp), color = if (incoming) colors.successText else if (faint) colors.textMuted else colors.text,
            style = EfType.barStrong.tabular(), textAlign = TextAlign.End, maxLines = 1,
        )
    }
}

/** Torn off at the foot: teeth of 16 by 8 dp. */
private object Receipt : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tooth = with(density) { 16.dp.toPx() }
        val edge = size.height - tooth / 2
        return Outline.Generic(Path().apply {
            moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, edge)
            val count = (size.width / tooth).toInt().coerceAtLeast(1)
            val step = size.width / count
            for (i in count downTo 1) { lineTo((i - .5f) * step, size.height); lineTo((i - 1) * step, edge) }
            close()
        })
    }
}

/** The brightest moment of the app, shown only once a day is closed. */
@Composable
private fun ColumnScope.Finished(before: Streak, view: Overview, close: () -> Unit) {
    val s = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    val streak = view.streak
    val grows = streak.current > before.current
    // The ledger answers a moment after the tap. A day that was closed already adds nothing and needs no waiting for.
    val ignition = rememberIgnition(grows || before.closedToday) { haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    val shown = if (ignition.caught) streak else before
    val reached = ignition.caught && grows && streak.current >= before.milestone
    DarkStatusIcons()
    val status = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
    UnderHero(300.dp + status, Modifier.weight(1f), 488.dp + status, hero = { StreakArt(shown.current, streak.current, ignition, reached, close) }) {
        Column(Modifier.padding(horizontal = EfSpace.gutter).padding(top = 14.dp, bottom = 14.dp), Arrangement.spacedBy(EfSpace.bars)) {
            EfDays(shown.week.mapIndexed { i, (day, closed) ->
                EfDay(s.shortWeekday(day.dayOfWeek), "${day.dayOfMonth}", closed, s.pick("Chưa", "Open"), current = i == streak.week.lastIndex)
            }, Modifier.padding(bottom = 9.dp))
            if (reached) Tile(s.pick("Cột mốc ${streak.current} ngày!", "${streak.current} days reached!"), icon = EfIcons.Flame, wide = true)
            if (streak.current <= 1) Tile(s.pick("Khởi đầu tốt. Mai quay lại một phút nữa nhé.", "A good start. Come back for a minute tomorrow."), icon = EfIcons.Flame, wide = true)
            else Tile(
                s.days(streak.milestone - streak.current).let { s.pick("Còn $it nữa tới mốc ${streak.milestone}", "$it to go until ${streak.milestone}") },
                lead = "${streak.milestone}", wide = true,
            )
            view.budget?.let { Tomorrow(it) }
        }
    }
    EfFooter { EfButton(s.pick("Xong", "Done"), close, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large) }
}

/** The clock and battery stand on yellow here, whatever the surface of the app. */
@Composable
internal fun DarkStatusIcons() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = true
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}

/** Number of days in a flame on a yellow field with a slanted foot. Every measure follows the height it is given. */
@Composable
private fun StreakArt(shown: Int, days: Int, ignition: Ignition, reached: Boolean, close: () -> Unit) {
    val s = LocalStrings.current
    val breath = rememberInfiniteTransition("Flame").animateFloat(0f, 1f, infiniteRepeatable(tween(12_000, easing = LinearEasing)), "Breath")
    // Everything on yellow is black, also on the dark surface.
    EfSurface(dark = false) {
        Column(
            Modifier.fillMaxSize().drawWithCache {
                // "this", because a bare close() would be the one that shuts this page.
                val field = Path().apply { lineTo(size.width, 0f); lineTo(size.width, size.height * .86f); lineTo(0f, size.height); this.close() }
                val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .12f))
                val center = Offset(size.width / 2, size.height * .54f)
                val light = Brush.radialGradient(listOf(GLOW, GLOW.copy(alpha = 0f)), center, center.getDistance() * .62f)
                val lines = contourImage(size, 480.dp.toPx(), .5f, 0f, null)
                val tint = ColorFilter.tint(Color.Black.copy(alpha = .3f))
                onDrawBehind {
                    clipPath(field) {
                        drawRect(EfFill.slab)
                        drawRect(hatch)
                        drawRect(light)
                        lines?.let { drawImage(it, colorFilter = tint) }
                    }
                }
            }.statusBarsPadding().displayCutoutPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EfHeader(s.pick("Đã chốt sổ", "Day closed"), leading = { EfHeaderButton(EfIcons.Close, s.close, close) }, below = 0.dp)
            val unit = s.pick("ngày liên tiếp", if (days == 1) "day in a row" else "days in a row")
            Layout(
                content = {
                    Box(Modifier.fillMaxSize()) {
                        Canvas(Modifier.fillMaxSize()) { sparks(ignition.burst, listOf(EfFill.ink, EfFill.danger, EfFill.white), if (reached) 46 else 28, square = true, reach = size.minDimension * if (reached) .72f else .6f) }
                        // Yesterday's flame is only a shadow on the yellow until it catches.
                        StreakFlame(INK, EfFill.ink, SHADOW, Modifier.fillMaxSize(), core = Color.Transparent, heat = { ignition.heat }, breath = { breath.value * 6 })
                    }
                    TurningCount(shown) { EfFixedText("$it", if (ignition.caught) EfFill.accent else EfFill.ink, 200.dp, 160.dp) }
                    Text(unit.uppercase(), Modifier.background(EfFill.ink).padding(horizontal = 20.dp), color = EfFill.white, style = RIBBON, maxLines = 1)
                    Spacer(Modifier.fillMaxSize().background(EfFill.ink))
                },
                modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = "$days $unit"; heading() },
            ) { (flame, number, ribbon, rule), constraints ->
                // In the design the field below the header is 424 dp tall, and the flame 330 of them.
                val part = constraints.maxHeight / 424f
                val shrink = part / density
                val picture = (330 * part).toInt()
                val art = flame.measure(Constraints.fixed(picture, picture))
                val figure = number.measure(Constraints(maxWidth = 198.dp.roundToPx()))
                val words = ribbon.measure(Constraints(maxWidth = constraints.maxWidth))
                val line = rule.measure(Constraints.fixed(constraints.maxWidth, 3.dp.roundToPx()))
                val top = (14 * part).toInt()
                val tie = (318 * part).toInt()
                layout(constraints.maxWidth, constraints.maxHeight) {
                    art.place((constraints.maxWidth - picture) / 2, top)
                    figure.placeWithLayer((constraints.maxWidth - figure.width) / 2, (222 * part).toInt() - figure.height / 2) {
                        scaleX = shrink * (.86f + .14f * ignition.heat); scaleY = scaleX
                    }
                    line.place(0, tie + (words.height - line.height) / 2)
                    words.place((constraints.maxWidth - words.width) / 2, tie)
                }
            }
        }
    }
}

private val INK = listOf(EfFill.ink, EfFill.ink)
private val SHADOW = Color(0x33222222)
private val GLOW = Color(0xFFFFFBC4)
private val RIBBON = efStyle(20, 40, FontWeight.Bold, .04.em)

/** The kit's flame without the hole in it, as a number stands there. */
internal val FLAME: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    ImageVector.Builder("streak", 24.dp, 24.dp, 24f, 24f).addPath(
        addPathNodes("M12.5 1.5c.8 4 6.5 6.3 6.5 12.7A7 7 0 0 1 12 21.5a7 7 0 0 1-7-7.3c0-3.5 2.3-4.9 3-8 1.500 1 2.200 2.500 2.200 4.300 1.700-2 2.600-5 2.300-9z"),
        fill = SolidColor(Color.Black),
    ).build()
}

@Composable
private fun Tomorrow(budget: BudgetStatus) {
    if (budget.daysLeft <= 1) return
    val s = LocalStrings.current
    if (budget.over) {
        val excess = budget.text(-budget.remaining)
        val left = s.days(budget.daysLeft - 1)
        Tile(s.pick("Tháng này đã vượt hạn mức $excess. Còn $left.", "This month is $excess over the limit, with $left left."), icon = EfIcons.Warning, wide = true, lines = 3)
    } else Tile(
        s.pick("Từ mai, mỗi ngày còn", "From tomorrow, per day"), icon = EfIcons.Coins, amount = budget.text(budget.remaining / (budget.daysLeft - 1)), wide = true,
    )
}
