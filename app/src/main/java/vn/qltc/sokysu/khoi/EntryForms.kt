package vn.qltc.sokysu.khoi

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Debt
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.allocate
import vn.qltc.sokysu.data.currencyCode
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.entryInCardCurrency
import vn.qltc.sokysu.data.equalShares
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.nowTime
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.data.validDebts
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfCheckbox
import vn.qltc.sokysu.khoi.ef.EfChoices
import vn.qltc.sokysu.khoi.ef.EfConfirm
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFixedText
import vn.qltc.sokysu.khoi.ef.EfFooter
import vn.qltc.sokysu.khoi.ef.EfGauge
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIconButton
import vn.qltc.sokysu.khoi.ef.EfIconTone
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfMotion
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfOption
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSegmented
import vn.qltc.sokysu.khoi.ef.EfSelectBar
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfSurface
import vn.qltc.sokysu.khoi.ef.EfTabs
import vn.qltc.sokysu.khoi.ef.EfTextField
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.drawSlab
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efMethodIcon
import vn.qltc.sokysu.khoi.ef.efPage
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.khoi.ef.efShadow
import vn.qltc.sokysu.khoi.ef.efSlab
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.ui.FormWork
import vn.qltc.sokysu.ui.LocalCategories
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.formWork

// ---------- Write and edit ----------

@Composable
fun EntryForm(model: LedgerModel, state: Snapshot, entry: Entry?, close: () -> Unit) {
    val s = LocalStrings.current
    val editing = entry != null && state.entries.any { it.id == entry.id }
    val fallbackUnit = if (state.demo) "EUR" else defaultCurrency
    val originalCard = entry?.let { resolveCard(it, state.cards) }
    val originalChoice = when {
        originalCard != null -> originalCard.id
        entry == null -> CASH
        else -> payMethod(entry)?.id ?: KEEP
    }
    var amount by rememberSaveable { mutableStateOf(entry?.takeIf { it.amount > 0 }?.let { typedAmount(it.amount, it.currency) }.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(entry?.currency ?: fallbackUnit) }
    var merchant by rememberSaveable { mutableStateOf(entry?.merchant.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(entry?.date ?: LocalDate.now().toString()) }
    var time by rememberSaveable { mutableStateOf(entry?.time ?: nowTime()) }
    var method by rememberSaveable { mutableStateOf(originalChoice) }
    var category by rememberSaveable { mutableStateOf(entry?.category ?: OTHER) }
    var guessed by rememberSaveable { mutableStateOf(category) }
    var kind by rememberSaveable { mutableStateOf(entry?.kind ?: Kind.EXPENSE.name) }
    var note by rememberSaveable { mutableStateOf(entry?.note.orEmpty()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val book = LocalCategories.current
    val lockedKind = editing && (entry!!.effectiveKind == Kind.TOPUP || entry.refundOf.isNotEmpty())
    val work = formWork()
    fun save() = work.submit {
        val unit = currencyCode(currency)
        val selected = state.cards.find { it.id == method }
        val value = entry ?: Entry(date = date, time = time, amount = 0, currency = unit, merchant = "")
        val edited = value.copy(
            amount = parseMoney(amount.trimEnd(',').ifEmpty { "0" }, unit), currency = unit,
            merchant = merchant.trim().ifBlank { if (method == CASH) s.cashLabel else s.defaultMerchant },
            date = date, time = time, note = note.trim(), category = category,
            kind = kind, cardId = if (method == KEEP) value.cardId else method,
            cardName = selected?.name ?: PayMethod.of(method)?.storedName ?: value.cardName,
            cardRaw = if (method == originalChoice) value.cardRaw else "",
        )
        model.edit { save(edited, !editing || method != originalChoice) }
        close()
    }
    TaskPage(if (editing) s.editEntryTitle else s.newEntryTitle, work, close, foot = {
        EfButton(s.saveEntry, ::save, Modifier.weight(1f), EfIcons.Save, size = EfSize.Large, busy = work.busy)
    }) {
        AmountBand(amount, { amount = it }, currency, efCategoryIcon(category))
        Column(Modifier.padding(horizontal = EfSpace.gutter)) {
            EfTabs(listOf(s.pick("Nội dung", "Details"), s.pick("Trả bằng", "Paid with"), s.pick("Thời gian", "When")), tab, { tab = it })
            when (tab) {
                0 -> Column(verticalArrangement = Arrangement.spacedBy(EfSpace.x3)) {
                    val kinds = listOf(Kind.EXPENSE, Kind.INCOME, Kind.REFUND)
                    if (!lockedKind) EfSegmented(kinds.map(s::kindTitle), kinds.indexOfFirst { it.name == kind }, {
                        kind = kinds[it].name
                        val fitting = book.options(kind == Kind.INCOME.name)
                        if (category !in fitting) category = if (kind == Kind.INCOME.name) fitting.first() else OTHER
                    }, s.typeField, Modifier.fillMaxWidth())
                    EfTextField(merchant, {
                        merchant = it
                        // Follow the merchant only while the category is still the untouched guess.
                        if (!editing && kind != Kind.INCOME.name && category == guessed) { guessed = suggestCategory(it, state.activeEntries); category = guessed }
                    }, s.merchantField)
                    val names = (book.options(kind == Kind.INCOME.name) + category).distinct()
                    EfSelectBar(s.categoryField, names.map { EfOption(it, s.categoryLabel(it), efCategoryIcon(it)) }, category, { category = it })
                    EfTextField(note, { note = it }, s.noteField, singleLine = false, minLines = 2)
                }
                1 -> Column(verticalArrangement = Arrangement.spacedBy(EfSpace.x3)) {
                    EfChoices(buildList<EfOption<String>> {
                        addAll(state.cards.filter { kind != Kind.TOPUP.name || it.prepaid }.map { EfOption(it.id, it.name, EfIcons.CreditCard, note = it.currency.takeIf { _ -> it.id != method }) })
                        if (originalChoice == KEEP) add(EfOption(KEEP, entry?.cardRaw?.ifBlank { null } ?: s.unknownCardLabel, EfIcons.Help))
                        if (kind != Kind.TOPUP.name) addAll(PayMethod.entries.map { EfOption(it.id, s.methodLabel(it), efMethodIcon(it)) })
                    }, method, {
                        method = it
                        if (kind == Kind.TOPUP.name) state.cards.find { card -> card.id == it }?.let { card -> currency = card.currency }
                    })
                    if (kind != Kind.TOPUP.name) EfTextField(currency, { currency = it.take(3).uppercase() }, s.currencyCodeField)
                }
                else -> MomentBars(date, time, { date = it }, { time = it })
            }
        }
    }
}

/** The amount across the whole width, on yellow, and a field in itself. */
@Composable
private fun AmountBand(amount: String, change: (String) -> Unit, currency: String, icon: ImageVector) = Box(
    Modifier.fillMaxWidth().height(126.dp).clipToBounds().drawWithCache {
        val hatch = efHatch(Color.Black.copy(alpha = .12f))
        onDrawBehind { drawRect(EfFill.slab); drawRect(hatch) }
    },
) {
    Icon(
        icon, null, Modifier.align(Alignment.TopEnd).offset((-14).dp, (-40).dp).wrapContentHeight(Alignment.Top, unbounded = true).size(190.dp),
        EfFill.ink.copy(alpha = .12f),
    )
    Text(currency, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 14.dp).clearAndSetSemantics {}, color = EfFill.ink, style = EfType.barStrong)
    AmountInput(
        amount, change, currency, LocalStrings.current.amountField, 92.dp, Modifier.fillMaxSize().padding(start = 28.dp, end = 30.dp, bottom = 16.dp), tone = EfNumberTone.OnSlab,
    )
}

/**
 * The big number as a field of its own: typed on the phone's keyboard, shown grouped and with its currency, the caret always
 * behind the last digit.
 */
@Composable
internal fun AmountInput(
    amount: String, change: (String) -> Unit, currency: String, label: String, size: Dp, modifier: Modifier = Modifier,
    tone: EfNumberTone = EfNumberTone.Plain, ink: Color = Color.Unspecified, sign: String = "",
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    // A code still being typed says nothing about decimals yet.
    val unit = remember(currency) { runCatching { currencyCode(currency) }.getOrDefault("EUR") }
    val caret = ink.takeOrElse { if (tone == EfNumberTone.OnSlab) EfFill.ink else Ef.colors.text }
    // The field's own text, cursor and handles stay out of sight; the number stands for them.
    CompositionLocalProvider(LocalTextSelectionColors provides TextSelectionColors(Color.Transparent, Color.Transparent)) {
        BasicTextField(
            TextFieldValue(amount, TextRange(amount.length)), { change(typedInput(amount, it.text, unit)) },
            modifier.semantics { contentDescription = "$label ($currency)" }, singleLine = true, interactionSource = source, cursorBrush = SolidColor(Color.Transparent),
            textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.BottomStart) {
                    Box(Modifier.size(1.dp).alpha(0f)) { field() }
                    Box(Modifier.clearAndSetSemantics {}) {
                        EfNumber(sign + typedText(amount, currency), label.uppercase(), Modifier.drawWithContent {
                            drawContent()
                            if (focused) drawRect(caret, Offset(this.size.width + 3.dp.toPx(), 0f), Size(4.dp.toPx(), this.size.height - 24.dp.toPx()))
                        }, size, tone, ink = ink)
                    }
                }
            },
        )
    }
}

/**
 * What an amount becomes after the keyboard turned [old] into [raw]. A press that would break it changes nothing, and a point
 * stands for the comma; pasted text such as "1.250,50 €" keeps its value.
 */
internal fun typedInput(old: String, raw: String, currency: String): String {
    val added = raw.removePrefix(old)
    return when {
        old.startsWith(raw) -> raw
        raw.startsWith(old) && added.length <= 3 -> added.fold(old) { text, key ->
            if (key.isDigit()) typeAmount(text, "$key", currency) else if (key == ',' || key == '.') typeAmount(text, ",", currency) else text
        }
        else -> pastedAmount(if (raw.startsWith(old)) added else raw, currency)
            // One digit too many behind the comma is no reason to read the comma as a thousands mark.
            .takeUnless { raw.length == old.length + 1 && ',' in old && ',' !in it } ?: old
    }
}

private fun pastedAmount(text: String, currency: String): String {
    val plain = text.filter { it.isDigit() || it == ',' || it == '.' }
    val cents = plain.length - 1 - plain.indexOfLast { !it.isDigit() }
    val split = cents < plain.length && cents in 1..fractionDigits(currency)
    val whole = plain.dropLast(if (split) cents else 0).filter(Char::isDigit).trimStart('0').take(12)
    return if (split) whole.ifEmpty { "0" } + "," + plain.takeLast(cents) else whole
}

/** Date and time as two bars that open the calendar and the clock. Both pills are as wide as a date in large text needs. */
@Composable
internal fun MomentBars(date: String, time: String, setDate: (String) -> Unit, setTime: (String) -> Unit) {
    val s = LocalStrings.current
    val share = if (largeText()) .6f else .5f
    var picking by rememberSaveable { mutableStateOf("") }
    val done = { picking = "" }
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.x3)) {
        ControlBar(s.dateField, share = share) { ListPill(displayDate(date), s.dateField) { picking = "date" } }
        ControlBar(s.timeField, share = share) { ListPill(time, s.timeField) { picking = "time" } }
    }
    if (picking == "date") PickDate(LocalDate.parse(date), LAST_DAY, done) { setDate(it.toString()); done() }
    if (picking == "time") PickTime(LocalTime.parse(time), done) { setTime(String.format(Locale.ROOT, "%02d:%02d", it.hour, it.minute)); done() }
}

/** Entries may be dated ahead. */
private val LAST_DAY = LocalDate.of(2100, 12, 31)

// ---------- One entry ----------

@Composable
fun EntryDetail(
    model: LedgerModel, state: Snapshot, entry: Entry, close: () -> Unit, edit: () -> Unit,
    split: () -> Unit, refund: () -> Unit, notice: (String) -> Unit,
) {
    val s = LocalStrings.current
    val work = formWork()
    val context = LocalContext.current
    val today by model.today.collectAsStateWithLifecycle()
    var menu by rememberSaveable { mutableStateOf(false) }
    /** The question on screen: "split", "void", "delete" or none. */
    var asked by rememberSaveable { mutableStateOf("") }
    val act = EntryActions(
        close, edit, split, refund, { menu = true }, { asked = "delete" },
        { copy(context, entry.splitNote); notice(s.summaryCopied) },
        { card -> work.submit { model.edit { assign(entry.id, card) }; close() } },
    )
    EntryPage(state, entry, today, work, act)
    if (menu) EfSheet(s.pick("Lệnh khác", "More"), { menu = false }) {
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            fun pick(then: () -> Unit) = { menu = false; then() }
            val expense = entry.effectiveKind == Kind.EXPENSE
            // Where the page is about the missing card, its usual commands move in here.
            if (expense && needsCard(state, entry)) {
                EfBar(if (entry.split) s.resplit else s.splitBill, icon = EfIcons.Split, tail = EfIcons.ChevronRight, onClick = pick(split))
                EfBar(s.refund, icon = EfIcons.Undo, tail = EfIcons.ChevronRight, onClick = pick(refund))
            }
            if (expense && entry.split) EfBar(s.removeSplit, icon = EfIcons.Split, tail = EfIcons.ChevronRight, onClick = pick { asked = "split" })
            EfBar(s.voidEntry, icon = EfIcons.Ban, note = s.pick("Vẫn còn trong sổ", "Stays in the journal"), tail = EfIcons.ChevronRight, onClick = pick { asked = "void" })
            DangerBar(s.deleteEntry, EfIcons.Trash, pick { asked = "delete" })
        }
    }
    if (asked.isNotEmpty()) EfConfirm(
        when (asked) { "delete" -> s.deleteEntry; "void" -> s.voidEntry; else -> s.removeSplit },
        when (asked) { "delete" -> s.confirmDelete; "void" -> s.confirmVoid; else -> s.confirmClearSplit },
        s.confirm, s.cancel, danger = asked == "delete", onDismiss = { asked = "" }, onConfirm = {
            val answer = asked
            asked = ""
            work.submit {
                model.edit { if (answer == "split") clearSplit(entry.id) else void(entry.id, deleted = answer == "delete") }
                close()
            }
        },
    )
}

private class EntryActions(
    val close: () -> Unit, val edit: () -> Unit, val split: () -> Unit, val refund: () -> Unit, val more: () -> Unit, val delete: () -> Unit,
    val copy: () -> Unit, val assign: (String) -> Unit,
)

private fun needsCard(state: Snapshot, entry: Entry) = entry.active && payMethod(entry) == null && resolveCard(entry, state.cards) == null

/** Everything about one entry. One whose card nobody knows opens on that question instead. [still] draws it as a mere background. */
@Composable
private fun EntryPage(state: Snapshot, entry: Entry, today: LocalDate, work: FormWork, act: EntryActions, still: Boolean = false) {
    val s = LocalStrings.current
    val asking = needsCard(state, entry)
    // The card that shares a word with the name Wallet sent comes first and is already chosen.
    val cards = remember(state.cards, entry) {
        val words = searchText(entry.cardRaw).split(' ', '•').filter { it.length > 2 }
        state.cards.map { card -> card to words.any { it in searchText(card.name) } }.sortedByDescending { it.second }
    }
    var chosen by rememberSaveable { mutableStateOf(cards.firstOrNull { it.second }?.first?.id) }
    val foot: @Composable RowScope.() -> Unit = {
        if (!entry.active) EfButton(s.deleteEntry, act.delete, Modifier.weight(1f), EfIcons.Trash, EfTone.Tertiary, EfSize.Large, busy = work.busy)
        else if (asking && cards.isNotEmpty()) {
            EfButton(s.edit, act.edit, Modifier.weight(.5f).fillMaxHeight(), EfIcons.Edit, EfTone.Tertiary, EfSize.Large)
            EfButton(s.saveCardAlias, { chosen?.let(act.assign) }, Modifier.weight(1f).fillMaxHeight(), EfIcons.Check, size = EfSize.Large, enabled = chosen != null, busy = work.busy)
        } else {
            if (entry.effectiveKind == Kind.EXPENSE && !asking) EfButton(s.refund, act.refund, Modifier.weight(1f).fillMaxHeight(), EfIcons.Undo, EfTone.Tertiary, EfSize.Large)
            EfButton(s.edit, act.edit, Modifier.weight(1f).fillMaxHeight(), EfIcons.Edit, size = EfSize.Large, busy = work.busy)
        }
    }
    val top: @Composable ColumnScope.() -> Unit = {
        if (!asking) EntryCover(entry, act)
        else EfHeader(entry.merchant, leading = { EfHeaderButton(EfIcons.ArrowLeft, s.back, act.close) }) {
            EfHeaderButton(EfIcons.MoreVertical, s.pick("Lệnh khác", "More"), act.more)
        }
    }
    TaskPage(entry.merchant, work, act.close, foot, top, still) {
        if (asking) UnknownCard(entry)
        Column(Modifier.padding(horizontal = EfSpace.gutter)) {
            val moment = "${dayName(LocalDate.parse(entry.date), today, s)}, ${entry.time}"
            if (asking) {
                EfBar(moment, Modifier.padding(top = 14.dp).semantics { stateDescription = s.categoryLabel(entry.category) }, efCategoryIcon(entry.category), amount = moneyText(entry.amount, entry.currency))
                EfSection(s.assignCardField)
                if (cards.isEmpty()) EfAlert(s.noMatchingCardHint(entry.currency), EfMood.Info)
                else EfChoices(cards.map { (card) -> EfOption(card.id, card.name, EfIcons.CreditCard, note = s.cardTypeTitle(card.prepaid).takeIf { card.id != chosen }) }, chosen, { chosen = it })
                if (cards.isNotEmpty() && entry.cardRaw.isNotBlank()) Text(
                    tightDots(entry.cardRaw.let { s.pick("Lần sau “$it” tự vào thẻ này.", "Next time “$it” goes to this card by itself.") }),
                    Modifier.padding(top = 10.dp), color = Ef.colors.textMuted, style = EfType.ui,
                )
            }
            if (entry.split) {
                SplitShares(entry, act)
                remember(state.debts, entry) {
                    validDebts(state.debts, listOf(entry))
                }.takeIf(List<Debt>::isNotEmpty)?.let { debts ->
                    Column(Modifier.padding(top = EfSpace.bars), Arrangement.spacedBy(EfSpace.bars)) {
                        debts.forEach { debt ->
                            EfBar(debt.person, icon = EfIcons.User, note = if (debt.left == 0L) s.pick("đã trả xong", "paid back")
                                else moneyText(debt.left, debt.currency).let { s.pick("còn nợ $it", "owes $it") })
                        }
                    }
                }
            }
            Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(EfSpace.bars)) {
                if (!asking) EntryFacts(state, entry, moment, act.edit)
                if (!state.demo) EfBar(
                    when (entry.sync) { SYNCED -> s.syncSynced; FAILED -> s.syncRetry; else -> s.syncPending }, note = "Google Sheets",
                    icon = when (entry.sync) { SYNCED -> EfIcons.CheckCircle; FAILED -> EfIcons.Warning; else -> EfIcons.Refresh },
                )
                if (!asking && entry.active && entry.effectiveKind == Kind.EXPENSE && !entry.split)
                    EfBar(s.splitBill, Modifier.padding(top = 9.dp), EfIcons.Split, tail = EfIcons.ChevronRight, onClick = act.split)
            }
            // Free text, so it gets as many lines as it needs.
            for ((title, text) in listOf(s.noteField to entry.note, s.pick("Địa điểm", "Place") to entry.location)) if (text.isNotBlank()) {
                EfSection(title)
                Text(text, style = EfType.body)
            }
            if (!state.demo && !entry.deleted && !still) ReceiptStrip(entry, work)
        }
    }
}

@Composable
private fun EntryFacts(state: Snapshot, entry: Entry, moment: String, edit: () -> Unit) {
    val s = LocalStrings.current
    val card = resolveCard(entry, state.cards)
    val method = payMethod(entry)
    // Large text leaves no room for the weekday, which is the part the name often says already.
    val weekday = if (LocalDensity.current.fontScale > 1.15f) "" else s.shortWeekday(LocalDate.parse(entry.date).dayOfWeek) + " "
    EfBar(moment, icon = EfIcons.Clock, note = weekday + displayDate(entry.date))
    val unsorted = entry.active && entry.effectiveKind == Kind.EXPENSE && entry.category == OTHER
    EfBar(
        s.categoryLabel(entry.category), Modifier.looseMark(unsorted), efCategoryIcon(entry.category), note = s.categoryField,
        tail = EfIcons.ChevronRight.takeIf { unsorted }, onClick = edit.takeIf { unsorted },
    )
    when {
        card != null -> EfBar(card.name, icon = EfIcons.CreditCard, note = s.cardTypeTitle(card.prepaid))
        method != null -> EfBar(s.methodLabel(method), icon = efMethodIcon(method), note = s.methodField)
        else -> EfBar(entry.cardRaw.ifBlank { s.unknownCardLabel }, icon = EfIcons.Help, note = s.unknownCardLabel.takeIf { entry.cardRaw.isNotBlank() })
    }
    val deducted = card?.takeIf { it.currency != entry.currency }?.let { entryInCardCurrency(entry, it, state.exchange) }
    when {
        deducted != null -> EfBar(s.pick("Đã quy đổi sang", "Converted to"), icon = EfIcons.Transfer, amount = moneyText(deducted, card.currency))
        card != null && card.currency != entry.currency -> EfAlert(
            s.pick("Chưa có tỷ giá ${entry.currency} → ${card.currency} để trừ vào thẻ.", "Missing ${entry.currency} → ${card.currency} rate to deduct from this card."), EfMood.Warning,
        )
        else -> dualMoneyText(entry.amount, entry.currency, state.exchange)?.let { EfBar(s.pick("Quy đổi", "Converted"), icon = EfIcons.Transfer, amount = it) }
    }
}

/** What an entry is about, always on dark: the name, the whole amount, and the category's icon where a picture would be. */
@Composable
private fun EntryCover(entry: Entry, act: EntryActions) = EfSurface(dark = true) {
    val s = LocalStrings.current
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(COVER).clipToBounds().drawWithCache {
            val night = Brush.horizontalGradient(.4f to Color(0xFF0E1011), 1f to Color(0xFF24282A))
            val slab = Path().apply { moveTo(size.width * COVER_TOP, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width * COVER_FOOT, size.height); close() }
            val hatch = efHatch(Color.Black.copy(alpha = .12f))
            onDrawBehind { drawRect(night); drawSlab(slab, hatch) }
        },
    ) {
        // The largest square that stands on yellow below the button; its lower left corner is what meets the slanted edge first.
        val lean = maxWidth * (COVER_FOOT - COVER_TOP) / COVER
        val top = 62.dp
        val side = (maxWidth * (1f - COVER_TOP) - 26.dp - top * lean) / (1f + lean)
        // Icons leave a twelfth of their own box empty on every side.
        Icon(efCategoryIcon(entry.category), null, Modifier.align(Alignment.TopEnd).offset(side * .1f - 16.dp, top - side * .1f).size(side * 1.2f), EfFill.ink)
        // The slant leaves this much of the width dark behind the digits, and less behind the name above them.
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(.655f).padding(start = 16.dp, bottom = 16.dp), Arrangement.spacedBy(10.dp)) {
            CoverName(entry.merchant, Modifier.fillMaxWidth(.79f))
            val sign = if (entry.effectiveKind == Kind.INCOME || entry.effectiveKind == Kind.REFUND) "+" else ""
            EfNumber(
                sign + moneyText(entry.amount, entry.currency), (if (entry.split) s.totalBill else s.kindTitle(entry.effectiveKind)).uppercase(),
                Modifier.padding(start = 8.dp), 84.dp,
            )
        }
        EfIconButton(EfIcons.ArrowLeft, s.back, act.close, Modifier.padding(10.dp), EfIconTone.Secondary, EfSize.Small)
        if (entry.active) EfIconButton(EfIcons.MoreVertical, s.pick("Lệnh khác", "More"), act.more, Modifier.align(Alignment.TopEnd).padding(10.dp), EfIconTone.Secondary, EfSize.Small)
    }
}

private val COVER = 272.dp
/** Where the slanted edge starts and ends, as parts of the width. */
private const val COVER_TOP = .43f
private const val COVER_FOOT = .81f

/** The name in the largest type that lets all of it stand between the back button and the amount. Only a very long one is cut. */
@Composable
private fun CoverName(name: String, modifier: Modifier) = BoxWithConstraints(modifier) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val room = 88.dp
    val style = remember(name, maxWidth, density) {
        with(density) {
            val wide = maxWidth.roundToPx()
            val sizes = listOf(1f, .9f, .8f, .7f).map { part ->
                // In pixels: Android enlarges small text more than large text, so a share of the sp size would not shrink by that share.
                COVER_NAME.copy(fontSize = (COVER_NAME.fontSize.toPx() * part).toSp(), lineHeight = (COVER_NAME.lineHeight.toPx() * part).toSp())
            }
            sizes.firstOrNull { style ->
                val text = measurer.measure(name, style, constraints = Constraints(maxWidth = wide))
                text.size.height <= room.toPx() && text.multiParagraph.minIntrinsicWidth <= wide
            } ?: sizes.last()
        }
    }
    Text(name, Modifier.heightIn(max = room).semantics { heading() }, style = style, overflow = TextOverflow.Ellipsis)
}

private val COVER_NAME = EfType.heading.copy(fontSize = 23.sp, lineHeight = 29.sp, lineBreak = LineBreak.Heading)

/** The card as Wallet named it, and a question mark as big as the question. */
@Composable
private fun UnknownCard(entry: Entry) {
    val s = LocalStrings.current
    Box(Modifier.fillMaxWidth().height(248.dp).clipToBounds().efSlab(.586f, .34f, mirrored = true)) {
        Box(
            Modifier.padding(start = 20.dp, top = 20.dp).fillMaxWidth(.627f).height(146.dp).rotate(-7f).efShadow(.45f, 8.dp, 10.dp, 24.dp)
                .drawWithCache {
                    val round = CornerRadius(8.dp.toPx())
                    val face = Brush.linearGradient(listOf(Color(0xFF17191A), Color(0xFF33383B)))
                    val hatch = efHatch(Color.White.copy(alpha = .05f))
                    onDrawBehind { drawRoundRect(face, cornerRadius = round); drawRoundRect(hatch, cornerRadius = round) }
                }.efRim(Color.White.copy(alpha = .25f), 8.dp).padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Spacer(Modifier.size(34.dp, 25.dp).clip(RoundedCornerShape(3.dp)).drawBehind {
                drawRect(Color(0xFF8F8E8E))
                repeat(4) { drawRect(Color(0xFF6B6A6A), Offset((7 + it * 8).dp.toPx(), 0f), Size(1.dp.toPx(), size.height)) }
            })
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                Text(tightDots(entry.cardRaw.ifBlank { s.unknownCardLabel }), color = EfFill.white, style = EfType.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (entry.cardRaw.isNotBlank()) Text(s.walletRawPrefix.substringBefore(" ·"), color = Color(0xFFCFCDCD), style = EfType.ui, maxLines = 1)
            }
        }
        EfNumber("?", s.pick("Chưa xác định", "Unassigned").uppercase(), Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 26.dp), 150.dp)
    }
}

/** "Visa •• 4021" with the dots as close as on a card; the typeface sets them a full letter apart. */
private fun tightDots(text: String) = buildAnnotatedString {
    append(text)
    Regex("•+").findAll(text).forEach { addStyle(SpanStyle(letterSpacing = (-.45).em), it.range.first, it.range.last + 1) }
}

/** A summary may cover several bills. In that case only our own share is shown for this one. */
@Composable
private fun SplitShares(entry: Entry, act: EntryActions) {
    val s = LocalStrings.current
    val mine = entry.myShare ?: entry.amount
    val noted = remember(entry) { splitShares(entry.splitNote, entry.currency) }
    val shares = if (noted.sum() == entry.amount && noted.firstOrNull() == mine) splitNames(entry.splitNote, noted.size).mapIndexed { i, person ->
        (if (i == 0) s.myPortionField else person.ifEmpty { s.personNField(i + 1) }) to noted[i]
    } else listOf(s.myPortionField to mine, s.pick("Người khác", "Others") to entry.amount - mine)
    var copied by remember { mutableStateOf(false) }
    val open = entry.active && entry.effectiveKind == Kind.EXPENSE
    EfSection(
        if (noted.size > 1) s.pick("Chia ${noted.size} người", "Split between ${noted.size}") else s.splitSuffix,
        action = s.resplit.takeIf { open }, onAction = act.split.takeIf { open },
    )
    Row(Modifier.fillMaxWidth().height(56.dp), Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val columns = shares.size.coerceAtMost(3)
            val width = (maxWidth - 4.dp * (columns - 1)) / columns
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
                shares.forEachIndexed { index, (name, share) -> ShareTile(name, moneyText(share, entry.currency), index == 0, Modifier.width(width)) }
            }
        }
        if (entry.splitNote.isNotBlank()) Box(
            Modifier.size(48.dp, 56.dp).background(EfFill.paper).efRim(Ef.colors.controlRim).clickable(role = Role.Button) { act.copy(); copied = true }
                .semantics { contentDescription = if (copied) s.summaryCopied else s.copySummary },
            Alignment.Center,
        ) { Icon(if (copied) EfIcons.Check else EfIcons.Copy, null, Modifier.size(22.dp), EfFill.ink) }
    }
}

@Composable
private fun ShareTile(name: String, share: String, mine: Boolean, modifier: Modifier) {
    val colors = Ef.colors
    Column(
        modifier.height(56.dp).then(if (mine) Modifier.background(EfFill.slab).efRim(colors.controlRim) else Modifier.background(colors.bar).efRim(colors.barRim))
            .clearAndSetSemantics { contentDescription = "$name: $share" }.padding(start = 12.dp, end = 4.dp),
        Arrangement.Center,
    ) {
        EfFixedText(share, if (mine) EfFill.ink else colors.text, 18.dp, 22.dp)
        Text(name, color = if (mine) EfFill.ink else colors.textMuted, style = EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The people's shares out of a stored summary, the user's own first; empty when it reads like nothing this app wrote. */
internal fun splitShares(note: String, currency: String): List<Long> = runCatching {
    note.lines().dropWhile { !it.startsWith("Phần mình — ") }.map { parseMoney(it.substringAfterLast(" — "), currency) }
}.getOrDefault(emptyList())

/** The names in front of those [count] shares; blank for the user and for whoever was not named. */
private fun splitNames(note: String, count: Int): List<String> =
    note.lines().takeLast(count).mapIndexed { i, line -> line.substringBeforeLast(" — ").takeUnless { i == 0 || it == "Người ${i + 1}" }.orEmpty() }

/**
 * Names and shares [entries] were split into, the user first. A summary that covers more bills than these tells in what
 * proportion the others share the rest; without one the rest is a single share. Empty when they were not split together.
 */
internal fun savedSplit(entries: List<Entry>): List<Pair<String, Long>> {
    val note = entries.first().splitNote
    if (entries.any { !it.split || it.splitNote != note }) return emptyList()
    val mine = entries.sumOf { it.myShare ?: it.amount }
    val rest = entries.sumOf(Entry::amount) - mine
    val noted = splitShares(note, entries.first().currency)
    val others = noted.drop(1).takeIf { noted.firstOrNull() == mine && it.sum() == rest } ?: runCatching { allocate(rest, noted.drop(1)) }.getOrNull()
        ?: return listOf("" to mine, "" to rest)
    return splitNames(note, noted.size).zip(listOf(mine) + others)
}

// ---------- Split and refund ----------

@Composable
fun SplitForm(model: LedgerModel, state: Snapshot, entries: List<Entry>, close: () -> Unit, notice: (String) -> Unit) {
    if (entries.isEmpty()) return
    val s = LocalStrings.current
    val context = LocalContext.current
    val work = formWork()
    val currencies = entries.map(Entry::currency).distinct()
    var currency by rememberSaveable { mutableStateOf(currencies.first()) }
    var excluded by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val known = remember { state.debts.filter { debt -> entries.any { it.id == debt.entryId } }.map { it.person }.distinct() }
    // Splitting again starts from what was saved: an even split in its place would overwrite it as soon as it is saved.
    val saved = remember { savedSplit(entries.filter { it.currency == currencies.first() }) }
    val uneven = remember { saved.isNotEmpty() && saved.maxOf { it.second } - saved.minOf { it.second } > 1 }
    var people by rememberSaveable { mutableIntStateOf(maxOf(saved.size, known.size + 1).coerceIn(2, 30)) }
    var names by rememberSaveable { mutableStateOf<List<String>>(saved.drop(1).map { it.first }.takeIf { list -> list.any(String::isNotEmpty) } ?: known) }
    var custom by rememberSaveable { mutableStateOf(uneven) }
    /** What was typed for each person; blank follows the even split. */
    var typed by rememberSaveable { mutableStateOf<List<String>>(if (uneven) saved.map { typedAmount(it.second, currencies.first()) } else emptyList()) }
    var summary by rememberSaveable { mutableStateOf("") }
    val chosen = entries.filter { it.currency == currency && it.id !in excluded }
    val total = chosen.sumOf(Entry::amount)
    val even = equalShares(total, people)
    val amounts = List(people) { typed.getOrNull(it)?.ifEmpty { null } ?: typedAmount(even[it], currency) }
    fun name(index: Int) = if (index == 0) s.myPortionField else names.getOrNull(index - 1)?.trim()?.ifEmpty { null } ?: s.personNField(index + 1)
    TaskPage(s.splitTitle, work, close, foot = {
        if (summary.isNotBlank()) EfButton(s.copySummary, { copy(context, summary); notice(s.summaryCopied); close() }, Modifier.weight(1f), EfIcons.Copy, size = EfSize.Large)
        else EfButton(s.saveSplit, {
            work.submit {
                require(chosen.isNotEmpty()) { s.pickOneBillError }
                val shares = if (custom) amounts.map { parseMoney(it.trimEnd(','), currency) } else even
                summary = model.edit { split(chosen.map(Entry::id), shares, names.take(people - 1)) }
            }
        }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, busy = work.busy)
    }) {
        SplitHead(people, if (custom) typedText(amounts.first(), currency) else moneyText(even.first(), currency), summary.isBlank()) { people = it }
        Column(Modifier.padding(horizontal = EfSpace.gutter)) {
            ShareLine(people)
            if (summary.isNotBlank()) {
                EfSection(s.pick("Đã lưu kết quả chia", "Split saved"))
                Text(summary, style = EfType.body)
                return@Column
            }
            EfTabs(listOf(s.splitEven, s.splitCustom), if (custom) 1 else 0, { custom = it == 1 })
            Column(verticalArrangement = Arrangement.spacedBy(EfSpace.x3)) {
                repeat(people) { index ->
                    // The name stands close under its own bar and well away from the next person's.
                    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                        if (!custom) EfBar(name(index), lead = "${index + 1}", amount = moneyText(even[index], currency))
                        else EfBar(name(index), lead = "${index + 1}") {
                            ShareInput(amounts[index], currency, name(index)) { text -> typed = List(maxOf(people, typed.size)) { if (it == index) text else typed.getOrNull(it).orEmpty() } }
                        }
                        if (index > 0) EfTextField(
                            names.getOrNull(index - 1).orEmpty(),
                            { value -> names = List(maxOf(names.size, index)) { if (it == index - 1) value.take(60) else names.getOrNull(it).orEmpty() } },
                            s.pick("Tên người ${index + 1} (không bắt buộc)", "Name of person ${index + 1} (optional)"),
                        )
                    }
                }
            }
            Text(s.pick(
                "Ai có tên sẽ được theo dõi ở mục Ai còn nợ mình. Tên cũng nằm trong ghi chú chia tiền trên Google Sheets.",
                "Anyone with a name is followed under Who owes me. Names are also part of the split note on Google Sheets.",
            ), Modifier.padding(top = EfSpace.x2), style = EfType.ui, color = Ef.colors.textMuted)
            EfSection(s.pick("Hóa đơn", "Bills"), count = "${chosen.size}", action = moneyText(total, currency).takeIf { chosen.size > 1 })
            Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                if (currencies.size > 1) EfSelectBar(s.currencyField, currencies.map { EfOption(it, it) }, currency, { currency = it; typed = emptyList() })
                entries.filter { it.currency == currency }.forEach { entry ->
                    CheckBar(entry.merchant, moneyText(entry.amount, currency), entry.id !in excluded) { excluded = if (it) excluded - entry.id else excluded + entry.id }
                }
            }
        }
    }
}

/** How many people, on the slab, with the two buttons that change it; what is left for the user stands on the other side. */
@Composable
private fun SplitHead(people: Int, mine: String, open: Boolean, change: (Int) -> Unit) {
    val s = LocalStrings.current
    Box(Modifier.fillMaxWidth().height(242.dp).efSlab(.687f, .46f, mirrored = true)) {
        Row(Modifier.padding(start = 36.dp, top = 20.dp)) {
            EfNumber("$people", s.pick("Người", "People").uppercase(), size = if (people > 9) 92.dp else 150.dp, tone = EfNumberTone.OnSlab)
            if (open) Column(Modifier.padding(start = if (people > 9) 12.dp else 20.dp, top = 10.dp), Arrangement.spacedBy(10.dp)) {
                InkDisc(EfIcons.Plus, s.pick("Thêm người", "One more person"), people < 30) { change(people + 1) }
                InkDisc(EfIcons.Minus, s.pick("Bớt người", "One person less"), people > 2) { change(people - 1) }
            }
        }
        Column(Modifier.align(Alignment.BottomEnd).fillMaxWidth(.46f).padding(end = 16.dp, bottom = 18.dp), Arrangement.spacedBy(4.dp), Alignment.End) {
            Text(s.myPortionField, style = EfType.ui, maxLines = 1)
            EfNumber(mine, null, size = 46.dp, grid = false)
        }
    }
}

/** Black disc for use on the slab. */
@Composable
private fun InkDisc(icon: ImageVector, label: String, enabled: Boolean, press: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier.size(EfSpace.touch).clickable(source, null, enabled, role = Role.Button, onClick = press).semantics { contentDescription = label }.alpha(if (enabled) 1f else .35f),
        Alignment.Center,
    ) {
        Box(Modifier.size(44.dp).background(if (pressed) EfFill.greyPress else EfFill.ink, CircleShape), Alignment.Center) { Icon(icon, null, Modifier.size(20.dp), EfFill.accent) }
    }
}

/** One piece for each person, the user's own in yellow. */
@Composable
private fun ShareLine(people: Int) {
    val colors = Ef.colors
    Spacer(Modifier.fillMaxWidth().padding(top = 12.dp).height(10.dp).drawBehind {
        val gap = (if (people > 12) 2.dp else 3.dp).toPx()
        val piece = (size.width - gap * (people - 1)) / people
        repeat(people) {
            val at = Offset(it * (piece + gap), 0f)
            if (it == 0) drawRect(colors.controlRim, at - Offset(1.dp.toPx(), 1.dp.toPx()), Size(piece + 2.dp.toPx(), size.height + 2.dp.toPx()))
            drawRect(if (it == 0) EfFill.slab else colors.textMuted, at, Size(piece, size.height))
        }
    })
}

/** An amount typed at the end of a bar. */
@Composable
private fun ShareInput(amount: String, currency: String, name: String, change: (String) -> Unit) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    BasicTextField(
        amount.replace(',', NumberStyle.current.decimal), { change(typedInput(amount, it.replace('.', ','), currency)) }, Modifier.width(118.dp).heightIn(min = EfSpace.touch).semantics { contentDescription = name }, singleLine = true,
        textStyle = EfType.uiStrong.tabular().copy(color = colors.text, textAlign = TextAlign.End), interactionSource = source, cursorBrush = SolidColor(if (colors.dark) EfFill.accent else EfFill.ink),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        decorationBox = { field ->
            Box(Modifier.heightIn(min = EfSpace.touch), Alignment.Center) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 36.dp).background(colors.surfaceInset, RoundedCornerShape(4.dp))
                        .efRim(if (focused) colors.focus else colors.borderControl, 4.dp, if (focused) 2.dp else 1.dp).padding(horizontal = 10.dp),
                    Arrangement.spacedBy(4.dp), Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) { field() }
                    Text(moneyText(0, currency).substringAfterLast('\u00a0'), Modifier.clearAndSetSemantics {}, color = colors.textMuted, style = EfType.ui, maxLines = 1)
                }
            }
        },
    )
}

/** A bar with a tick at its head; pressing it anywhere flips that. */
@Composable
internal fun CheckBar(title: String, amount: String, checked: Boolean, change: (Boolean) -> Unit) = Box {
    EfBar(title, Modifier.toggleable(checked, null, null, role = Role.Checkbox, onValueChange = change), lead = "", amount = amount)
    EfCheckbox(checked, change, Modifier.padding(start = 11.dp).clearAndSetSemantics {})
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RefundForm(model: LedgerModel, state: Snapshot, entry: Entry, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    val today by model.today.collectAsStateWithLifecycle()
    val available = entry.amount - state.activeEntries.filter { it.refundOf == entry.id }.sumOf(Entry::amount)
    var amount by rememberSaveable { mutableStateOf(typedAmount(available.coerceAtLeast(0), entry.currency)) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var time by rememberSaveable { mutableStateOf(nowTime()) }
    val nothing = {}
    EntryPage(state, entry, today, formWork(), EntryActions(close, nothing, nothing, nothing, nothing, nothing, nothing, {}), still = true)
    EfSheet(s.refundTitle, { if (!work.busy) close() }, foot = {
        EfButton(s.saveRefund, {
            work.submit {
                val value = parseMoney(amount.trimEnd(',').ifEmpty { "0" }, entry.currency)
                model.edit { refund(entry.id, value, date, time) }
                close()
            }
        }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, busy = work.busy)
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.x3)) {
            AmountInput(
                amount, { amount = it }, entry.currency, s.refundAmountField, 96.dp, Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 12.dp),
                ink = Ef.colors.successText, sign = "+",
            )
            val left = s.refundablePrefix.removePrefix(" · ") + moneyText(available, entry.currency)
            val value = runCatching { parseMoney(amount.trimEnd(','), entry.currency) }.getOrDefault(0L)
            Column(Modifier.padding(top = 4.dp), Arrangement.spacedBy(10.dp)) {
                EfGauge(if (available > 0) value.toFloat() / available else 0f, left)
                FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(entry.merchant, Modifier.padding(end = 12.dp), color = Ef.colors.textMuted, style = EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(left, color = Ef.colors.textMuted, style = EfType.ui.tabular(), maxLines = 1)
                }
            }
            MomentBars(date, time, { date = it }, { time = it })
            if (work.error.isNotBlank()) EfAlert(work.error, EfMood.Danger)
        }
    }
}

// ---------- Pages and sheets for one task ----------

/**
 * A task that covers the whole app until it is done or left. The page itself is there at once and swallows every touch; what
 * stands on it moves in like any other page. [top] and [foot] stay while the rest scrolls, and the foot rises with the keyboard.
 */
@Composable
internal fun TaskPage(
    title: String, work: FormWork, close: () -> Unit, foot: @Composable RowScope.() -> Unit,
    top: @Composable ColumnScope.() -> Unit = {
        val s = LocalStrings.current
        EfHeader(title, leading = { EfHeaderButton(EfIcons.Close, s.close, { if (!work.busy) close() }) })
    },
    still: Boolean = false, content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler { if (!work.busy) close() }
    val shown = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(240, easing = EfMotion.EaseOut)) }
    Column(
        Modifier.fillMaxSize().efPage().pointerInput(Unit) {}.semantics { paneTitle = title }
            .graphicsLayer { alpha = shown.value; translationX = size.width / 14 * (1 - shown.value) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.weight(1f).widthIn(max = 680.dp).fillMaxWidth().statusBarsPadding().displayCutoutPadding()) {
            top()
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), content = content)
            if (work.error.isNotBlank()) EfAlert(work.error, EfMood.Danger, Modifier.padding(horizontal = EfSpace.gutter, vertical = EfSpace.x2))
        }
        // Two buttons side by side are as tall as the taller one when they ask for the full height.
        EfFooter(Modifier.height(IntrinsicSize.Min), WindowInsets.navigationBars.union(WindowInsets.ime), foot)
    }
}

/** A bar for what cannot be undone. */
@Composable
private fun DangerBar(title: String, icon: ImageVector, press: () -> Unit) {
    val colors = Ef.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        Modifier.fillMaxWidth().heightIn(min = EfSpace.touch).clickable(source, null, role = Role.Button, onClick = press).drawBehind {
            if (pressed) drawRect(colors.barPress) else drawRect(colors.bar)
            drawRect(colors.barLead, size = Size(46.dp.toPx(), size.height))
        }.efRim(colors.barRim),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(46.dp), Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), colors.dangerText) }
        Text(title, Modifier.weight(1f).padding(start = 14.dp, end = 12.dp), color = colors.dangerText, style = EfType.bar, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(EfIcons.ChevronRight, null, Modifier.padding(end = 12.dp).size(14.dp), colors.dangerText)
    }
}
