package vn.qltc.sokysu.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.CardDueRule
import vn.qltc.sokysu.data.CardResetRule
import vn.qltc.sokysu.data.CardType
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.DUE_NOTICE_DAYS
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.currencyCode
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.entryInCardCurrency
import vn.qltc.sokysu.data.equalShares
import vn.qltc.sokysu.data.fieldAmount
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.newId
import vn.qltc.sokysu.data.nowTime
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.validDebts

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
fun Form(title: String, work: FormWork, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val s = LocalStrings.current
    val maxHeight = (LocalConfiguration.current.screenHeightDp * .89f).dp
    val shape = Cut(20f)
    Dialog(onDismissRequest = { if (!work.busy) close() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    Link(s.close, { if (!work.busy) close() }, color = AntiqueBright)
                }
                Rule(Antique.copy(alpha = 0.5f))
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
                )
                if (work.busy || work.error.isNotBlank()) {
                    Text(
                        if (work.busy) s.saving else work.error,
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        color = if (work.busy) JadeBright else Rose,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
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
    Form(if (editing) s.editEntryTitle else s.newEntryTitle, work, close) {
        Field(s.amountField, amount, { amount = it }, keyboard = KeyboardType.Decimal)
        Field(s.merchantField, merchant, {
            merchant = it
            // Follow the merchant only while the category is still the untouched guess.
            if (!editing && kind != Kind.INCOME.name && category == guessed) { guessed = suggestCategory(it, state.activeEntries); category = guessed }
        })
        if (!lockedKind) Choice(s.typeField, kind, listOf(Kind.EXPENSE, Kind.INCOME, Kind.REFUND).map { it.name to s.kindTitle(it) }) {
            kind = it
            val fitting = book.options(it == Kind.INCOME.name)
            if (category !in fitting) category = if (it == Kind.INCOME.name) fitting.first() else OTHER
        }
        Choice(s.methodField, method, buildList {
            if (kind != Kind.TOPUP.name) addAll(PayMethod.entries.map { it.id to s.methodLabel(it) })
            if (originalChoice == KEEP) add(KEEP to (entry?.cardRaw?.ifBlank { s.unknownCardLabel } ?: s.unknownCardLabel))
            addAll(state.cards.filter { kind != Kind.TOPUP.name || it.prepaid }.map { it.id to "${it.name} · ${it.currency}" })
        }) {
            method = it
            if (kind == Kind.TOPUP.name) {
                state.cards.find { card -> card.id == it }?.let { card -> currency = card.currency }
            }
        }
        if (kind != Kind.TOPUP.name) Field(s.currencyCodeField, currency, { currency = it.take(3).uppercase() })
        Choice(s.categoryField, category, (book.options(kind == Kind.INCOME.name) + category).distinct().map { it to s.categoryLabel(it) }) { category = it }
        TransactionDateTime(date, time, { date = it }, { time = it })
        Field(s.noteField, note, { note = it }, multiline = true)
        Action(s.saveEntry, Modifier.fillMaxWidth()) {
            work.submit {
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
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    val plausible = state.cards
    var assign by rememberSaveable { mutableStateOf("") }
    var confirmation by rememberSaveable { mutableStateOf("") }
    Form(entry.merchant, work, close) {
        Caption(s.kindTitle(entry.effectiveKind).uppercase(), Antique)
        Headline(moneyText(entry.amount, entry.currency), size = 32)
        dualMoneyText(entry.amount, entry.currency, state.exchange)?.let { alt ->
            Text(alt, color = AntiqueBright, fontWeight = FontWeight.SemiBold)
        }
        Quiet("${displayDate(entry.date)} · ${entry.time} · ${s.categoryLabel(entry.category)}")
        Badge(card?.name ?: method?.let(s::methodLabel) ?: s.unknownCardLabel, card?.let(::cardColor) ?: method?.let(::methodColor) ?: Rose)
        if (card != null && card.currency != entry.currency) {
            val deducted = entryInCardCurrency(entry, card, state.exchange)
            Quiet(if (deducted != null) {
                s.pick(
                    "Đã quy đổi sang ${moneyText(deducted, card.currency)} trên thẻ ${card.name} (${card.currency}).",
                    "Converted to ${moneyText(deducted, card.currency)} on card ${card.name} (${card.currency}).",
                )
            } else {
                s.pick(
                    "Chưa có tỷ giá ${entry.currency} → ${card.currency} để trừ vào thẻ.",
                    "Missing ${entry.currency} → ${card.currency} rate to deduct from this card.",
                )
            })
        }
        if (entry.cardRaw.isNotBlank() && card == null && method == null) Quiet(s.walletRawPrefix + entry.cardRaw)
        if (entry.note.isNotBlank()) Quiet(entry.note)
        if (entry.location.isNotBlank()) Quiet(entry.location)
        if (!state.demo) {
            Badge(when (entry.sync) { SYNCED -> s.syncSynced; FAILED -> s.syncRetry; else -> s.syncPending }, if (entry.sync == FAILED) Rose else Jade)
        }
        if (entry.active && card == null && method == null) {
            if (plausible.isEmpty()) Quiet(s.noMatchingCardHint(entry.currency))
            if (plausible.isNotEmpty()) {
                Choice(s.assignCardField, assign.ifBlank { s.chooseCard }, plausible.map { it.id to it.name }) { assign = it }
                if (assign.isNotBlank()) Action(s.saveCardAlias) {
                    work.submit { model.edit { assign(entry.id, assign) }; close() }
                }
            }
        }
        if (entry.split) {
            Rule()
            Caption(s.myShare.uppercase(), Jade)
            Headline(moneyText(entry.myShare ?: entry.amount, entry.currency), size = 23)
            validDebts(state.debts, state.entries).filter { it.entryId == entry.id }.forEach { debt ->
                Quiet(debt.person + ": " + if (debt.left == 0L) s.pick("đã trả xong", "paid back")
                else moneyText(debt.left, debt.currency).let { s.pick("còn nợ $it", "owes $it") })
            }
            if (entry.splitNote.isNotBlank()) Link(s.copySummary, { copy(context, entry.splitNote); notice(s.summaryCopied) })
        }
        if (!state.demo && !entry.deleted) {
            Rule()
            ReceiptStrip(entry, work)
        }
        if (entry.active) {
            Rule()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Action(s.edit, primary = false, onClick = edit)
                if (entry.effectiveKind == Kind.EXPENSE) {
                    Action(if (entry.split) s.resplit else s.splitBill, onClick = split)
                    Action(s.refund, primary = false, onClick = refund)
                    if (entry.split) Link(s.removeSplit, { confirmation = "split" })
                }
                Link(s.voidEntry, { confirmation = "void" }, color = Rose)
            }
        }
        Link(s.deleteEntry, { confirmation = "delete" }, color = Rose)
        if (confirmation.isNotEmpty()) {
            Quiet(when (confirmation) { "delete" -> s.confirmDelete; "void" -> s.confirmVoid; else -> s.confirmClearSplit })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action(s.confirm) {
                    work.submit {
                        model.edit {
                            if (confirmation == "split") clearSplit(entry.id)
                            else void(entry.id, deleted = confirmation == "delete")
                        }
                        close()
                    }
                }
                Link(s.cancel, { confirmation = "" })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    var people by rememberSaveable { mutableStateOf("${maxOf(2, known.size + 1).coerceAtMost(30)}") }
    var names by rememberSaveable { mutableStateOf<List<String>>(known) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var amounts by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var summary by rememberSaveable { mutableStateOf("") }
    val chosen = entries.filter { it.currency == currency && it.id !in excluded }
    val total = chosen.sumOf(Entry::amount)
    val count = people.toIntOrNull()?.takeIf { it in 2..30 }
    Form(s.splitTitle, work, close) {
        if (summary.isNotBlank()) {
            Quiet(summary)
            Action(s.copySummary, Modifier.fillMaxWidth()) { copy(context, summary); notice(s.summaryCopied); close() }
        } else {
            if (currencies.size > 1) Choice(s.currencyField, currency, currencies.map { it to it }) { currency = it }
            entries.filter { it.currency == currency }.forEach { entry ->
                val included = entry.id !in excluded
                fun toggle() { excluded = if (included) excluded + entry.id else excluded - entry.id }
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Checkbox, onClick = ::toggle).heightIn(min = 45.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(included, onCheckedChange = { toggle() }, colors = CheckboxDefaults.colors(checkedColor = Jade, checkmarkColor = InkDeep, uncheckedColor = OutlineInk))
                    Quiet(entry.merchant, Modifier.weight(1f))
                    Text(moneyText(entry.amount, currency), color = Paper, fontWeight = FontWeight.SemiBold)
                }
            }
            Rule()
            Headline(moneyText(total, currency), size = 24)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Action(s.splitEven, primary = !custom) { custom = false }
                Action(s.splitCustom, primary = custom) { custom = true }
            }
            Field(s.peopleCountField, people, { people = it.take(2).filter(Char::isDigit) }, keyboard = KeyboardType.Number)
            fun List<String>.with(index: Int, value: String) = List(maxOf(index + 1, size)) { if (it == index) value else getOrNull(it).orEmpty() }
            if (count != null) repeat(count) { index ->
                if (index > 0) Field(s.pick("Tên người ${index + 1} (không bắt buộc)", "Name of person ${index + 1} (optional)"),
                    names.getOrNull(index - 1).orEmpty(), { names = names.with(index - 1, it.take(60)) })
                if (custom) Field(if (index == 0) s.myPortionField else names.getOrNull(index - 1)?.trim()?.ifEmpty { null } ?: s.personNField(index + 1),
                    amounts.getOrNull(index).orEmpty(), { amounts = amounts.with(index, it) }, keyboard = KeyboardType.Decimal)
            }
            Quiet(s.pick("Ai có tên sẽ được theo dõi ở mục Ai còn nợ mình. Tên cũng nằm trong ghi chú chia tiền trên Google Sheets.",
                "Anyone with a name is followed under Who owes me. Names are also part of the split note on Google Sheets."))
            if (count != null && !custom) Quiet(s.mySharePreview(moneyText(equalShares(total, count).first(), currency)))
            Action(s.saveSplit, Modifier.fillMaxWidth()) {
                work.submit {
                    require(chosen.isNotEmpty()) { s.pickOneBillError }
                    require(count != null) { s.invalidPeopleError }
                    val shares = if (custom) List(count) { parseMoney(amounts.getOrNull(it).orEmpty(), currency) } else equalShares(total, count)
                    summary = model.edit { split(chosen.map(Entry::id), shares, names.take(count - 1)) }
                }
            }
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
    val colors = listOf("#75C9B0" to s.colorJade, "#E69A79" to s.colorCopper, "#E8C576" to s.colorGold, "#AAA2D9" to s.colorViolet)
    var color by rememberSaveable { mutableStateOf(card?.color ?: colors.first().first) }
    val dayOptions = remember(s.lang) {
        listOf("" to s.pick("Không đặt", "Not set")) + (1..31).map { d -> "$d" to s.pick("Ngày $d hằng tháng", "Day $d each month") }
    }
    Form(if (card == null) s.addCardTitle else s.editCardTitle, work, close) {
        Field(s.cardNameField, name, { name = it })
        Choice(s.cardTypeField, type, CardType.entries.map { it.name to s.cardTypeTitle(it == CardType.PREPAID) }) { type = it }
        Field(s.currencyCodeField, currency, { currency = it.take(3).uppercase() })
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
        Choice(s.cardColorField, color, colors) { color = it }
        Action(s.saveCard, Modifier.fillMaxWidth()) {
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
        if (card != null) {
            Link(
                if (confirmDelete) s.pick("Xác nhận xóa thẻ", "Confirm delete card") else s.pick("Xóa thẻ", "Delete card"),
                {
                    if (!confirmDelete) {
                        confirmDelete = true
                    } else {
                        work.submit {
                            model.edit { deleteCard(card.id) }
                            deleted()
                        }
                    }
                },
                Modifier.padding(top = 6.dp),
                color = Rose,
            )
            if (confirmDelete) {
                Quiet(s.pick(
                    "Bấm lần nữa để xóa. Chỉ xóa được thẻ chưa có giao dịch hoặc lịch sử nạp tiền.",
                    "Tap again to delete. Only cards without entries or top-ups can be deleted.",
                ))
            }
        }
    }
}

@Composable
fun FundForm(model: LedgerModel, state: Snapshot, card: WalletCard, reconcile: Boolean, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    val current = state.index.book(card).figure
    var amount by rememberSaveable { mutableStateOf(if (reconcile) fieldAmount(current, card.currency) else "") }
    var note by rememberSaveable { mutableStateOf("") }
    Form(if (reconcile) s.reconcileTitle else s.topupTitle, work, close) {
        Caption(card.name, Antique)
        if (reconcile) Quiet(s.currentBalancePrefix + moneyText(current, card.currency))
        val label = if (reconcile) s.actualBalanceLabel else s.topupAmountLabel
        Field("$label (${card.currency})", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        Field(s.noteField, note, { note = it })
        Action(if (reconcile) s.saveReconcile else s.saveTopup, Modifier.fillMaxWidth()) {
            work.submit {
                val value = parseMoney(amount, card.currency)
                model.edit {
                    if (reconcile) reconcile(card.id, value, note.trim()) else recordTopup(card.id, value, note.trim())
                }
                close()
            }
        }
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
    Form(s.refundTitle, work, close) {
        Quiet(entry.merchant + s.refundablePrefix + moneyText(available, entry.currency))
        Field("${s.refundAmountField} (${entry.currency})", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        TransactionDateTime(date, time, { date = it }, { time = it })
        Action(s.saveRefund, Modifier.fillMaxWidth()) {
            work.submit {
                val value = parseMoney(amount, entry.currency)
                model.edit { refund(entry.id, value, date, time) }
                close()
            }
        }
    }
}

@Composable
fun ConnectionForm(model: LedgerModel, connection: Connection?, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var url by rememberSaveable { mutableStateOf(connection?.url.orEmpty()) }
    var token by remember { mutableStateOf(connection?.token.orEmpty()) }
    Form(s.connectionTitle, work, close) {
        Field(s.endpointField, url, { url = it }, keyboard = KeyboardType.Uri)
        Field(s.apiTokenField, token, { token = it }, keyboard = KeyboardType.Password, hidden = true)
        Action(s.saveConnection, Modifier.fillMaxWidth()) {
            work.submit { model.configure(url, token); close(); model.syncNow() }
        }
        if (connection != null) Link(s.disconnect, { work.submit { model.configure("", ""); close() } }, color = Rose)
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText("Split summary", text))
}
