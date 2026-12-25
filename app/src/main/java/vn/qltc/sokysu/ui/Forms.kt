package vn.qltc.sokysu.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.LocalTime
import java.util.Currency
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Place
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.CardResetRule
import vn.qltc.sokysu.data.CardType
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.currencyCode
import vn.qltc.sokysu.data.decimal
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.entryInCardCurrency
import vn.qltc.sokysu.data.equalShares
import vn.qltc.sokysu.data.fieldAmount
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.newId
import vn.qltc.sokysu.data.nowTime
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.savedSplit
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.data.splitNames
import vn.qltc.sokysu.data.splitShares
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.data.validDebts
import vn.qltc.sokysu.data.weekdayName
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.turning

private const val KEEP = "keep"

class FormWork(private val scope: CoroutineScope, private val s: AppStrings) {
    /** Fixed per form, so a second tap on save updates the same record. */
    val id = newId()
    var error by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set

    fun submit(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: java.time.DateTimeException) {
                error = s.dateError
            } catch (_: ArithmeticException) {
                error = s.amountError
            } catch (e: Exception) {
                error = s.saveError(e)
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun formWork(): FormWork {
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    return remember(scope, s) { FormWork(scope, s) }
}

@Composable
fun Form(title: String, work: FormWork, close: () -> Unit, foot: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Frame(title, { if (!work.busy) close() }, work, foot, content)

/** A sheet over the page: something to choose from, or to read. */
@Composable
fun Leaflet(title: String, close: () -> Unit, foot: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Frame(title, close, null, foot, content)

@Composable
private fun Frame(title: String, close: () -> Unit, work: FormWork?, foot: (@Composable ColumnScope.() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val s = LocalStrings.current
    val maxHeight = (LocalConfiguration.current.screenHeightDp * .89f).dp
    val shape = Cut(20f)
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 15.dp).imePadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .metaphorEntrance("modal-$title", offsetYDp = 18f)
                    .background(Brush.verticalGradient(listOf(PanelRaised, Panel, InkDeep)), shape)
                    .border(1.3.dp, Antique.copy(alpha = 0.78f), shape)
                    .hudFiligree(accent = CarmineBright, bracketLength = 14.dp, inset = 5.dp, cornerCut = 20.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Canvas(Modifier.size(12.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, CarmineBright) }
                    Headline(title, Modifier.weight(1f), 24)
                    Link(s.close, close, color = AntiqueBright)
                }
                Rule(Antique.copy(alpha = 0.5f))
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
                )
                if (work != null && (work.busy || work.error.isNotBlank())) {
                    Text(
                        if (work.busy) s.saving else work.error,
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        color = if (work.busy) JadeBright else Rose,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (foot != null) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp), content = foot)
            }
        }
    }
}

@Composable
fun Field(
    label: String, value: String, update: (String) -> Unit, modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text, multiline: Boolean = false, hidden: Boolean = false,
) {
    OutlinedTextField(
        value, update, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = !multiline,
        minLines = if (multiline) 2 else 1, maxLines = if (multiline) 4 else 1,
        shape = Cut(8f),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AntiqueBright,
            unfocusedBorderColor = OutlineInk,
            focusedLabelColor = AntiqueBright,
            unfocusedLabelColor = Muted,
            cursorColor = CarmineBright,
            focusedContainerColor = InkDeep.copy(alpha = 0.72f),
            unfocusedContainerColor = InkDeep.copy(alpha = 0.46f),
            focusedTextColor = Paper,
            unfocusedTextColor = Paper,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
fun Choice(label: String, value: String, options: List<Pair<String, String>>, select: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val shape = Cut(8f)
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .background(InkDeep.copy(alpha = 0.50f), shape)
                .border(1.dp, OutlineInk, shape)
                .clickable(role = Role.Button) { expanded = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Caption(label, Antique)
                Text(options.firstOrNull { it.first == value }?.second ?: value, color = Paper, fontWeight = FontWeight.Medium)
            }
            Sigil("chevron", Antique, Modifier.size(13.dp))
        }
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.background(PanelRaised)) {
            options.forEach { (key, text) ->
                DropdownMenuItem(text = { Text(text, color = if (key == value) AntiqueBright else Paper) }, onClick = { expanded = false; select(key) })
            }
        }
    }
}

@Composable
private fun TransactionDateTime(date: String, time: String, setDate: (String) -> Unit, setTime: (String) -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.weight(1f)) {
            ChoiceButton(s.dateField, displayDate(date)) {
                val value = LocalDate.parse(date)
                DatePickerDialog(context, { _, year, month, day ->
                    setDate(LocalDate.of(year, month + 1, day).toString())
                }, value.year, value.monthValue - 1, value.dayOfMonth).show()
            }
        }
        Box(Modifier.weight(1f)) {
            ChoiceButton(s.timeField, time) {
                val value = LocalTime.parse(time)
                TimePickerDialog(context, { _, hour, minute ->
                    setTime(String.format(Locale.ROOT, "%02d:%02d", hour, minute))
                }, value.hour, value.minute, true).show()
            }
        }
    }
}

@Composable
fun ChoiceButton(label: String, value: String, click: () -> Unit) {
    val shape = Cut(8f)
    Column(
        Modifier.fillMaxWidth().background(InkDeep.copy(alpha = 0.50f), shape)
            .border(1.dp, OutlineInk, shape).clickable(role = Role.Button, onClick = click).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Caption(label, Antique)
        Text(value, color = Paper, fontWeight = FontWeight.Medium)
    }
}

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
    var amount by rememberSaveable { mutableStateOf(entry?.takeIf { it.amount > 0 }?.let { fieldAmount(it.amount, it.currency) }.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(entry?.currency ?: fallbackUnit) }
    var merchant by rememberSaveable { mutableStateOf(entry?.merchant.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(entry?.date ?: LocalDate.now().toString()) }
    var time by rememberSaveable { mutableStateOf(entry?.time ?: nowTime()) }
    var method by rememberSaveable { mutableStateOf(originalChoice) }
    var category by rememberSaveable { mutableStateOf(entry?.category ?: OTHER) }
    var guessed by rememberSaveable { mutableStateOf(category) }
    var kind by rememberSaveable { mutableStateOf(entry?.kind ?: Kind.EXPENSE.name) }
    var note by rememberSaveable { mutableStateOf(entry?.note.orEmpty()) }
    val book = LocalCategories.current
    val lockedKind = editing && (entry!!.effectiveKind == Kind.TOPUP || entry.refundOf.isNotEmpty())
    val work = formWork()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    fun save() = work.submit {
        val unit = currencyCode(currency)
        val selected = state.cards.find { it.id == method }
        val value = entry ?: Entry(date = date, time = time, amount = 0, currency = unit, merchant = "")
        val edited = value.copy(
            amount = parseMoney(amount, unit), currency = unit,
            merchant = merchant.trim().ifBlank { if (method == CASH) s.cashLabel else s.defaultMerchant },
            date = date, time = time, note = note.trim(), category = category,
            kind = kind, cardId = if (method == KEEP) value.cardId else method,
            cardName = selected?.name ?: PayMethod.of(method)?.storedName ?: value.cardName,
            cardRaw = if (method == originalChoice) value.cardRaw else "",
        )
        model.edit { save(edited, !editing || method != originalChoice) }
        close()
    }
    TaskPage(if (editing) s.editEntryTitle else s.newEntryTitle, work, close, foot = { BigAction(s.saveEntry, enabled = !work.busy, onClick = ::save) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DiamondIconCrest(categoryIcon(category), AntiqueBright, Modifier.size(54.dp))
            Field("${s.amountField} ($currency)", amount, { amount = it }, Modifier.weight(1f), keyboard = KeyboardType.Decimal)
        }
        Folio(listOf(s.pick("Nội dung", "Details"), s.pick("Trả bằng", "Paid with"), s.pick("Thời gian", "When")), tab) { tab = it }
        Column(Modifier.turning(rememberTurn(tab)), Arrangement.spacedBy(12.dp)) {
            when (tab) {
                0 -> {
                    if (!lockedKind) Segments(listOf(Kind.EXPENSE, Kind.INCOME, Kind.REFUND).map { it.name to s.kindTitle(it) }, kind) {
                        kind = it
                        val fitting = book.options(it == Kind.INCOME.name)
                        if (category !in fitting) category = if (it == Kind.INCOME.name) fitting.first() else OTHER
                    }
                    Field(s.merchantField, merchant, {
                        merchant = it
                        // Follow the merchant only while the category is still the untouched guess.
                        if (!editing && kind != Kind.INCOME.name && category == guessed) { guessed = suggestCategory(it, state.activeEntries); category = guessed }
                    })
                    Choice(s.categoryField, category, (book.options(kind == Kind.INCOME.name) + category).distinct().map { it to s.categoryLabel(it) }) { category = it }
                    Field(s.noteField, note, { note = it }, multiline = true)
                }
                1 -> {
                    val ways = buildList {
                        addAll(state.cards.filter { kind != Kind.TOPUP.name || it.prepaid }.map { Triple(it.id, it.name, "cards") })
                        if (originalChoice == KEEP) add(Triple(KEEP, entry?.cardRaw?.ifBlank { null } ?: s.unknownCardLabel, "help"))
                        if (kind != Kind.TOPUP.name) addAll(PayMethod.entries.map { Triple(it.id, s.methodLabel(it), methodIcon(it)) })
                    }
                    Pairs(ways, Modifier.selectableGroup()) { (id, name, icon), cell ->
                        Cell(name, icon, id == method, cell) {
                            method = id
                            if (kind == Kind.TOPUP.name) state.cards.find { card -> card.id == id }?.let { card -> currency = card.currency }
                        }
                    }
                    if (kind != Kind.TOPUP.name) CurrencyChoice(currency) { currency = it }
                }
                else -> TransactionDateTime(date, time, { date = it }, { time = it })
            }
        }
    }
}

/** Everything about one entry. One whose card nobody knows opens on that question instead. */
@Composable
fun EntryDetail(
    model: LedgerModel, state: Snapshot, entry: Entry, close: () -> Unit, edit: () -> Unit,
    split: () -> Unit, refund: () -> Unit, notice: (String) -> Unit,
) {
    val s = LocalStrings.current
    val work = formWork()
    val context = LocalContext.current
    val card = resolveCard(entry, state.cards)
    val method = payMethod(entry)
    val asking = entry.active && card == null && method == null
    val expense = entry.active && entry.effectiveKind == Kind.EXPENSE
    // The card that shares a word with the name Wallet sent comes first and is already chosen.
    val cards = remember(state.cards, entry) {
        val words = searchText(entry.cardRaw).split(' ', '•').filter { it.length > 2 }
        state.cards.map { option -> option to words.any { it in searchText(option.name) } }.sortedByDescending { it.second }
    }
    var assign by rememberSaveable { mutableStateOf(cards.firstOrNull { it.second }?.first?.id.orEmpty()) }
    var menu by rememberSaveable { mutableStateOf(false) }
    /** The question on screen: "split", "void", "delete" or none. */
    var asked by rememberSaveable { mutableStateOf("") }
    TaskPage(entry.merchant, work, close, actions = {
        if (entry.active) IconAction("more", s.pick("Lệnh khác", "More")) { menu = true }
    }, foot = {
        if (!entry.active) DangerAction(s.deleteEntry, Modifier.fillMaxWidth()) { asked = "delete" }
        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (asking && cards.isNotEmpty()) {
                Action(s.edit, primary = false, onClick = edit)
                BigAction(s.saveCardAlias, Modifier.weight(1f), enabled = assign.isNotEmpty() && !work.busy) { work.submit { model.edit { assign(entry.id, assign) }; close() } }
            } else {
                if (expense && !asking) Action(s.refund, Modifier.weight(1f), primary = false, onClick = refund)
                Action(s.edit, Modifier.weight(1f), onClick = edit)
            }
        }
    }) {
        LedgerPanel(accent = AntiqueBright) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                DiamondIconCrest(categoryIcon(entry.category), AntiqueBright, Modifier.size(64.dp))
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    Caption(s.kindTitle(entry.effectiveKind).uppercase(), Antique)
                    Figure(moneyText(entry.amount, entry.currency), size = 36, color = if (entry.active) Paper else Muted)
                    dualMoneyText(entry.amount, entry.currency, state.exchange)?.let { Text(it, color = AntiqueBright, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        if (asking) {
            Section(s.assignCardField)
            if (entry.cardRaw.isNotBlank()) Quiet(s.walletRawPrefix + entry.cardRaw)
            if (cards.isEmpty()) Quiet(s.noMatchingCardHint(entry.currency))
            else Pairs(cards, Modifier.selectableGroup()) { (option), cell -> Cell(option.name, "cards", option.id == assign, cell) { assign = option.id } }
            if (cards.isNotEmpty() && entry.cardRaw.isNotBlank()) Quiet(entry.cardRaw.let { s.pick("Lần sau “$it” tự vào thẻ này.", "Next time “$it” goes to this card by itself.") })
        }
        if (entry.split) SplitShares(state, entry, split.takeIf { expense }) { copy(context, entry.splitNote); notice(s.summaryCopied) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bar(weekdayName(LocalDate.parse(entry.date).dayOfWeek, s) + ", " + displayDate(entry.date), icon = "clock", amount = entry.time)
            val unsorted = expense && entry.category == OTHER
            Bar(s.categoryLabel(entry.category), icon = categoryIcon(entry.category), note = s.categoryField, bright = unsorted, tail = "arrow".takeIf { unsorted }, onClick = edit.takeIf { unsorted })
            when {
                card != null -> Bar(card.name, icon = "cards", tint = cardColor(card), note = s.cardTypeTitle(card.prepaid))
                method != null -> Bar(s.methodLabel(method), icon = methodIcon(method), tint = methodColor(method), note = s.methodField)
                !asking -> Bar(entry.cardRaw.ifBlank { s.unknownCardLabel }, icon = "help", note = s.unknownCardLabel.takeIf { entry.cardRaw.isNotBlank() })
            }
            if (card != null && card.currency != entry.currency) {
                val deducted = entryInCardCurrency(entry, card, state.exchange)
                if (deducted != null) Bar(s.pick("Đã quy đổi sang", "Converted to"), icon = "transfer", amount = moneyText(deducted, card.currency))
                else Bar(s.pick("Chưa có tỷ giá ${entry.currency} → ${card.currency} để trừ vào thẻ", "Missing ${entry.currency} → ${card.currency} rate to deduct from this card"), icon = "alert", tint = Rose)
            }
            if (!state.demo) Bar(
                when (entry.sync) { SYNCED -> s.syncSynced; FAILED -> s.syncRetry; else -> s.syncPending }, note = "Google Sheets",
                icon = when (entry.sync) { SYNCED -> "check"; FAILED -> "alert"; else -> "refresh" }, tint = if (entry.sync == FAILED) Rose else JadeBright,
            )
            if (expense && !entry.split && !asking) Bar(s.splitBill, icon = "split", tail = "arrow", onClick = split)
        }
        for ((title, text) in listOf(s.noteField to entry.note, s.pick("Địa điểm", "Place") to entry.location)) if (text.isNotBlank()) {
            Section(title)
            Text(text, color = Paper.copy(alpha = .9f), fontSize = 15.sp, lineHeight = 22.sp)
        }
        if (!state.demo && !entry.deleted) ReceiptStrip(entry, work)
    }
    if (menu) Leaflet(s.pick("Lệnh khác", "More"), { menu = false }) {
        fun pick(then: () -> Unit) = { menu = false; then() }
        // Where the page is about the missing card, its usual commands move in here.
        if (expense && asking) {
            Bar(if (entry.split) s.resplit else s.splitBill, icon = "split", tail = "arrow", onClick = pick(split))
            Bar(s.refund, icon = "undo", tail = "arrow", onClick = pick(refund))
        }
        if (expense && entry.split) Bar(s.removeSplit, icon = "split", tail = "arrow", onClick = pick { asked = "split" })
        Bar(s.voidEntry, icon = "close", note = s.pick("Vẫn còn trong sổ", "Stays in the journal"), tail = "arrow", onClick = pick { asked = "void" })
        Bar(s.deleteEntry, icon = "alert", tint = Rose, tail = "arrow", onClick = pick { asked = "delete" })
    }
    if (asked.isNotEmpty()) Confirm(
        when (asked) { "delete" -> s.deleteEntry; "void" -> s.voidEntry; else -> s.removeSplit },
        when (asked) { "delete" -> s.confirmDelete; "void" -> s.confirmVoid; else -> s.confirmClearSplit }, s.confirm, { asked = "" }, danger = asked == "delete",
    ) {
        val answer = asked
        asked = ""
        work.submit {
            model.edit { if (answer == "split") clearSplit(entry.id) else void(entry.id, deleted = answer == "delete") }
            close()
        }
    }
}

/** A summary may cover several bills. In that case only our own share is shown for this one. */
@Composable
private fun SplitShares(state: Snapshot, entry: Entry, again: (() -> Unit)?, copy: () -> Unit) = LedgerPanel(accent = Jade) {
    val s = LocalStrings.current
    val mine = entry.myShare ?: entry.amount
    val noted = remember(entry) { splitShares(entry.splitNote, entry.currency) }
    val shares = if (noted.sum() == entry.amount && noted.firstOrNull() == mine) splitNames(entry.splitNote, noted.size).mapIndexed { i, person ->
        (if (i == 0) s.myPortionField else person.ifEmpty { s.personNField(i + 1) }) to noted[i]
    } else listOf(s.myPortionField to mine, s.pick("Người khác", "Others") to entry.amount - mine)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Headline(if (noted.size > 1) s.pick("Chia ${noted.size} người", "Split between ${noted.size}") else s.splitSuffix.replaceFirstChar(Char::uppercase), Modifier.weight(1f), size = 21)
        if (again != null) Link(s.resplit, again)
    }
    val debts = remember(state.debts, entry) { validDebts(state.debts, listOf(entry)) }
    shares.forEachIndexed { index, (name, share) ->
        val debt = debts.firstOrNull { it.person == name }?.takeIf { index > 0 }
        DataRow(name, debt?.let { if (it.left == 0L) s.pick("đã trả xong", "paid back") else moneyText(it.left, it.currency).let { left -> s.pick("còn nợ $left", "owes $left") } }, moneyText(share, entry.currency))
    }
    // Someone who owes for this bill but is not part of the note it came with.
    debts.filter { debt -> shares.drop(1).none { it.first == debt.person } }.forEach {
        DataRow(it.person, null, if (it.left == 0L) s.pick("đã trả xong", "paid back") else moneyText(it.left, it.currency))
    }
    if (entry.splitNote.isNotBlank()) Link(s.copySummary, copy)
}

@Composable
fun SplitForm(model: LedgerModel, state: Snapshot, entries: List<Entry>, close: () -> Unit, notice: (String) -> Unit) {
    if (entries.isEmpty()) return
    val s = LocalStrings.current
    val context = LocalContext.current
    val work = formWork()
    val currencies = entries.map(Entry::currency).distinct()
    var currency by rememberSaveable { mutableStateOf(currencies.first()) }
    var excluded by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    /** Whoever owes for these bills already is offered again, so splitting anew keeps what they paid back. */
    val known = remember { state.debts.filter { debt -> entries.any { it.id == debt.entryId } }.map { it.person }.distinct() }
    // Splitting again starts from what was saved: an even split in its place would overwrite it as soon as it is saved.
    val saved = remember { savedSplit(entries.filter { it.currency == currencies.first() }) }
    val uneven = remember { saved.isNotEmpty() && saved.maxOf { it.second } - saved.minOf { it.second } > 1 }
    var people by rememberSaveable { mutableIntStateOf(maxOf(saved.size, known.size + 1).coerceIn(2, 30)) }
    var names by rememberSaveable { mutableStateOf<List<String>>(saved.drop(1).map { it.first }.takeIf { list -> list.any(String::isNotEmpty) } ?: known) }
    var custom by rememberSaveable { mutableStateOf(uneven) }
    /** What was typed for each person; blank follows the even split. */
    var typed by rememberSaveable { mutableStateOf<List<String>>(if (uneven) saved.map { fieldAmount(it.second, currencies.first()) } else emptyList()) }
    var summary by rememberSaveable { mutableStateOf("") }
    val chosen = entries.filter { it.currency == currency && it.id !in excluded }
    val total = chosen.sumOf(Entry::amount)
    val even = equalShares(total, people)
    TaskPage(s.splitTitle, work, close, foot = {
        if (summary.isNotBlank()) BigAction(s.copySummary) { copy(context, summary); notice(s.summaryCopied); close() }
        else BigAction(s.saveSplit, enabled = !work.busy) {
            work.submit {
                require(chosen.isNotEmpty()) { s.pickOneBillError }
                val shares = if (custom) List(people) { i -> typed.getOrNull(i)?.ifEmpty { null }?.let { parseMoney(it, currency) } ?: even[i] } else even
                summary = model.edit { split(chosen.map(Entry::id), shares, names.take(people - 1)) }
            }
        }
    }) {
        if (summary.isNotBlank()) {
            Section(s.pick("Đã lưu kết quả chia", "Split saved"))
            Text(summary, color = Paper, fontSize = 15.sp, lineHeight = 22.sp)
            return@TaskPage
        }
        LedgerPanel(accent = AntiqueBright) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                    Caption(s.myShare.uppercase(), JadeBright)
                    Figure(typed.firstOrNull()?.takeIf { custom && it.isNotEmpty() }?.let { typedText(it, currency) } ?: moneyText(even.first(), currency), size = 34)
                }
                IconAction("minus", s.pick("Bớt một người", "One person less")) { if (people > 2) people-- }
                Column(Modifier.widthIn(min = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$people", color = Paper, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Quiet(s.pick("người", "people"))
                }
                IconAction("add", s.pick("Thêm một người", "One person more")) { if (people < 30) people++ }
            }
        }
        Folio(listOf(s.splitEven, s.splitCustom), if (custom) 1 else 0) { custom = it == 1 }
        repeat(people) { index ->
            val name = if (index == 0) s.myPortionField else names.getOrNull(index - 1)?.trim()?.ifEmpty { null } ?: s.personNField(index + 1)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!custom) Bar(name, lead = "${index + 1}", amount = moneyText(even[index], currency))
                else Field("$name ($currency)", typed.getOrNull(index)?.ifEmpty { null } ?: fieldAmount(even[index], currency),
                    { text -> typed = List(maxOf(people, typed.size)) { if (it == index) text else typed.getOrNull(it).orEmpty() } }, keyboard = KeyboardType.Decimal)
                if (index > 0) Field(s.pick("Tên người ${index + 1} (không bắt buộc)", "Name of person ${index + 1} (optional)"), names.getOrNull(index - 1).orEmpty(),
                    { value -> names = List(maxOf(names.size, index)) { if (it == index - 1) value.take(60) else names.getOrNull(it).orEmpty() } })
            }
        }
        Quiet(s.pick("Ai có tên sẽ được theo dõi ở mục Ai còn nợ mình. Tên cũng nằm trong ghi chú chia tiền trên Google Sheets.",
            "Anyone with a name is followed under Who owes me. Names are also part of the split note on Google Sheets."))
        Section(s.pick("Hóa đơn", "Bills") + if (chosen.size > 1) " · " + moneyText(total, currency) else "")
        if (currencies.size > 1) Choice(s.currencyField, currency, currencies.map { it to it }) { currency = it; typed = emptyList() }
        entries.filter { it.currency == currency }.forEach { entry ->
            CheckRow(entry.merchant, moneyText(entry.amount, currency), entry.id !in excluded) { excluded = if (it) excluded - entry.id else excluded + entry.id }
        }
    }
}

@Composable
fun CardForm(
    model: LedgerModel,
    card: WalletCard?,
    resetRule: CardResetRule? = null,
    dueRule: CardDueRule? = null,
    close: () -> Unit,
    deleted: () -> Unit = close,
) {
    val s = LocalStrings.current
    val work = formWork()
    var name by rememberSaveable { mutableStateOf(card?.name.orEmpty()) }
    var aliases by rememberSaveable { mutableStateOf(card?.aliases.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(card?.currency ?: defaultCurrency) }
    var type by rememberSaveable { mutableStateOf(card?.type ?: CardType.PREPAID.name) }
    var initial by rememberSaveable { mutableStateOf(card?.let { fieldAmount(it.initial, it.currency) } ?: "0") }
    var resetDay by rememberSaveable { mutableStateOf(resetRule?.day?.toString().orEmpty()) }
    var autoReset by rememberSaveable { mutableStateOf(if (resetRule?.auto == true) "auto" else "manual") }
    var statementDay by rememberSaveable { mutableStateOf(dueRule?.statementDay?.toString().orEmpty()) }
    var dueDay by rememberSaveable { mutableStateOf(dueRule?.dueDay?.toString().orEmpty()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val colors = remember(s, card) {
        val usual = listOf("#75C9B0" to s.colorJade, "#E69A79" to s.colorCopper, "#E8C576" to s.colorGold, "#AAA2D9" to s.colorViolet)
        // Cards from Sheets or older versions may carry another colour; it stays until the user picks a new one.
        if (card == null || usual.any { it.first.equals(card.color, true) }) usual else listOf(card.color to s.pick("Màu đang dùng", "Current color")) + usual
    }
    var color by rememberSaveable { mutableStateOf(card?.color ?: colors.first().first) }
    val dayOptions = remember(s.lang) {
        listOf("" to s.pick("Không đặt", "Not set")) + (1..31).map { d -> "$d" to s.pick("Ngày $d hằng tháng", "Day $d each month") }
    }
    TaskPage(if (card == null) s.addCardTitle else s.editCardTitle, work, close, actions = {
        if (card != null) Link(s.pick("Xóa", "Delete"), { confirmDelete = true }, color = Rose)
    }, foot = {
        BigAction(s.saveCard, enabled = !work.busy) {
            work.submit {
                val unit = currencyCode(currency)
                val opening = if (type == CardType.PREPAID.name) parseMoney(initial, unit) else 0
                val value = (card ?: WalletCard(name = name, currency = unit))
                    .copy(name = name.trim(), aliases = aliases, currency = unit, type = type, initial = opening, color = color)
                val day = if (type == CardType.PREPAID.name) resetDay.toIntOrNull() else null
                model.edit {
                    saveCard(value)
                    saveCardReset(value.id, day, autoReset == "auto")
                    val postpaid = type == CardType.POSTPAID.name
                    saveCardDue(value.id, statementDay.toIntOrNull()?.takeIf { postpaid }, dueDay.toIntOrNull()?.takeIf { postpaid })
                }
                close()
            }
        }
    }) {
        LedgerPanel(accent = runCatching { Color(android.graphics.Color.parseColor(color)) }.getOrDefault(Jade)) {
            Caption((if (type == CardType.PREPAID.name) s.prepaidCaps else s.postpaidCaps) + " · " + currency, Antique)
            Headline(name.ifBlank { s.cardNameField }, size = 23)
            Row(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
                colors.forEach { (code, label) ->
                    val shade = runCatching { Color(android.graphics.Color.parseColor(code)) }.getOrDefault(Jade)
                    val on = code.equals(color, true)
                    Box(Modifier.size(48.dp).semantics { contentDescription = label }.selectable(on, role = Role.RadioButton) { color = code }, Alignment.Center) {
                        Box(Modifier.size(34.dp).background(shade, DiamondShape()).border(if (on) 2.4.dp else 1.dp, if (on) Paper else InkDeep, DiamondShape()), Alignment.Center) {
                            if (on) Sigil("check", InkDeep, Modifier.size(13.dp))
                        }
                    }
                }
            }
        }
        Field(s.cardNameField, name, { name = it })
        Segments(CardType.entries.map { it.name to s.cardTypeTitle(it == CardType.PREPAID) }, type) { type = it }
        CurrencyChoice(currency) { unit ->
            // Two decimals typed for euros mean nothing in đồng.
            if (fractionDigits(unit) < fractionDigits(currency)) initial = initial.substringBefore(NumberStyle.current.decimal)
            currency = unit
        }
        if (type == CardType.PREPAID.name) {
            Field(s.initialBalanceField, initial, { initial = it }, keyboard = KeyboardType.Decimal)
            Choice(s.pick("Ngày reset số dư gốc", "Monthly reset day"), resetDay, dayOptions) { resetDay = it }
            if (resetDay.isNotBlank()) {
                Choice(
                    s.pick("Chế độ reset", "Reset mode"),
                    autoReset,
                    listOf(
                        "manual" to s.pick("Thủ công (bấm khi tiền đã về)", "Manual (tap when topped up)"),
                        "auto" to s.pick("Tự động đúng ngày", "Automatic on reset day"),
                    ),
                ) { autoReset = it }
            }
        }
        if (type == CardType.POSTPAID.name) {
            Choice(s.pick("Ngày chốt sao kê", "Statement day"), statementDay, dayOptions) { statementDay = it }
            Choice(s.pick("Hạn thanh toán", "Payment due day"), dueDay, dayOptions) { dueDay = it }
            if (statementDay.isNotEmpty() || dueDay.isNotEmpty()) Quiet(s.pick(
                "Được nhắc trước $DUE_NOTICE_DAYS ngày nếu đã bật Nhắc chốt sổ trong Cài đặt. Thông báo không hiện số tiền.",
                "You are reminded $DUE_NOTICE_DAYS days ahead if the evening reminder is on in Settings. Notifications show no amounts.",
            ))
        }
        Field(s.aliasesField, aliases, { aliases = it }, multiline = true)
    }
    if (confirmDelete && card != null) Confirm(
        s.pick("Xác nhận xóa thẻ", "Confirm delete card"), card.name + " · " + s.pick(
            "Chỉ xóa được thẻ chưa có giao dịch hoặc lịch sử nạp tiền.", "Only cards without entries or top-ups can be deleted.",
        ), s.pick("Xóa", "Delete"), { confirmDelete = false }, danger = true,
    ) { confirmDelete = false; work.submit { model.edit { deleteCard(card.id) }; deleted() } }
}

/** The usual currencies, and a field for any other code. */
@Composable
fun CurrencyChoice(current: String, pick: (String) -> Unit) {
    val s = LocalStrings.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    ChoiceButton(s.currencyCodeField, current) { choosing = true }
    if (!choosing) return
    var typing by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    val known = remember(code) { runCatching { currencyCode(code) }.getOrNull() }
    fun name(unit: String) = Currency.getInstance(unit).getDisplayName(s.dateLocale).replaceFirstChar { it.titlecase(s.dateLocale) }
    fun choose(unit: String) { choosing = false; pick(unit) }
    Leaflet(s.currencyCodeField, { choosing = false }, foot = if (!typing) null else ({
        BigAction(s.pick("Dùng loại tiền này", "Use this currency"), enabled = known != null) { known?.let(::choose) }
    })) {
        if (typing) {
            Field(s.currencyCodeField, code, { text -> code = text.filter(Char::isLetter).take(3).uppercase() })
            Quiet(known?.let(::name) ?: if (code.length == 3) s.pick("Không có loại tiền này", "There is no such currency") else s.pick("Ba chữ cái theo chuẩn ISO, ví dụ CHF", "Three letters, as in ISO 4217, such as CHF"))
        } else {
            currencyChoices(listOf(current)).forEach { unit -> Bar(name(unit), lead = unit, bright = unit == current, tail = "check".takeIf { unit == current }) { choose(unit) } }
            Bar(s.pick("Khác…", "Other…"), icon = "edit", tail = "arrow") { typing = true }
        }
    }
}

@Composable
fun FundForm(model: LedgerModel, state: Snapshot, card: WalletCard, reconcile: Boolean, close: () -> Unit) {
    val s = LocalStrings.current
    var checking by rememberSaveable { mutableStateOf(reconcile) }
    val work = formWork()
    val current = state.index.book(card).figure
    // The keys have no minus, so an overdrawn card starts empty.
    var topup by rememberSaveable { mutableStateOf("") }
    var actual by rememberSaveable { mutableStateOf(if (current >= 0) typedAmount(current, card.currency) else "") }
    /** The known balance is replaced by the first digit instead of growing by it. */
    var replace by rememberSaveable { mutableStateOf(true) }
    var note by rememberSaveable { mutableStateOf("") }
    val amount = if (checking) actual else topup
    // The two keyboards never share the screen: the amount is left alone while the note is written.
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Form(card.name, work, close, foot = {
        if (!typing) Keypad(card.currency) { key ->
            if (checking) { actual = typeAmount(if (replace && key != BACKSPACE) "" else actual, key, card.currency); replace = false }
            else topup = typeAmount(topup, key, card.currency)
        }
        BigAction(if (checking) s.saveReconcile else s.saveTopup, enabled = !work.busy && if (checking) actual.isNotEmpty() else topup.any { it in '1'..'9' }) {
            work.submit {
                val value = parseMoney(amount.trimEnd(','), card.currency)
                model.edit { if (checking) reconcile(card.id, value, note.trim()) else recordTopup(card.id, value, note.trim()) }
                close()
            }
        }
    }) {
        Segments(listOf(false to s.topupTitle, true to s.reconcileTitle), checking) { checking = it }
        Quiet(s.currentBalancePrefix + moneyText(current, card.currency), Modifier.align(Alignment.CenterHorizontally))
        AmountLine(amount, card.currency)
        Field(s.noteField, note, { note = it })
    }
}

@Composable
fun RefundForm(model: LedgerModel, state: Snapshot, entry: Entry, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    val available = entry.amount - state.activeEntries.filter { it.refundOf == entry.id }.sumOf(Entry::amount)
    var amount by rememberSaveable { mutableStateOf(fieldAmount(available.coerceAtLeast(0), entry.currency)) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var time by rememberSaveable { mutableStateOf(nowTime()) }
    Form(s.refundTitle, work, close, foot = {
        BigAction(s.saveRefund, enabled = !work.busy) {
            work.submit {
                val value = parseMoney(amount, entry.currency)
                model.edit { refund(entry.id, value, date, time) }
                close()
            }
        }
    }) {
        Quiet(entry.merchant + s.refundablePrefix + moneyText(available, entry.currency))
        val part = runCatching { parseMoney(amount, entry.currency) }.getOrDefault(0L)
        SegmentedEnergyBar(if (available > 0) part.toFloat() / available else 0f, Jade)
        Field("${s.refundAmountField} (${entry.currency})", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        TransactionDateTime(date, time, { date = it }, { time = it })
    }
}

@Composable
fun ConnectionForm(model: LedgerModel, connection: Connection?, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var url by rememberSaveable { mutableStateOf(connection?.url.orEmpty()) }
    var token by remember { mutableStateOf(connection?.token.orEmpty()) }
    TaskPage(s.sheetsTitle, work, close, foot = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (connection != null) Link(s.disconnect, { work.submit { model.configure("", ""); close() } }, color = Rose)
            BigAction(s.saveConnection, Modifier.weight(1f), enabled = !work.busy) { work.submit { model.configure(url, token); close(); model.syncNow() } }
        }
    }) {
        LedgerPanel(accent = if (connection == null) Antique else Jade) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                DiamondIconCrest(if (connection == null) "transfer" else "check", if (connection == null) Antique else JadeBright, Modifier.size(54.dp))
                Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                    Headline(if (connection == null) s.pick("Chưa kết nối", "Not connected") else s.pick("Đã kết nối", "Connected"), size = 21)
                    Quiet(if (connection == null) s.sheetsDisconnectedHint else s.sheetsConnectedHint)
                }
            }
        }
        Field(s.endpointField, url, { url = it }, keyboard = KeyboardType.Uri)
        Field(s.apiTokenField, token, { token = it }, keyboard = KeyboardType.Password, hidden = true)
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText("Split summary", text))
}
