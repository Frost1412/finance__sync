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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.CardType
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.balance
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.currencyCode
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.equalShares
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.nowTime
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.newId
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.typedAmount
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

private const val KEEP = "keep"

class FormWork(private val scope: CoroutineScope) {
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
            } catch (e: java.time.DateTimeException) {
                error = "Kiểm tra lại ngày hoặc giờ giao dịch."
            } catch (e: ArithmeticException) {
                error = "Số tiền hoặc số chữ số thập phân không hợp lệ."
            } catch (e: Exception) {
                error = e.message?.takeIf { it.any { char -> char in 'À'..'ỹ' } } ?: "Không thể lưu. Kiểm tra dữ liệu đã nhập."
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun formWork(): FormWork {
    val scope = rememberCoroutineScope()
    return remember(scope) { FormWork(scope) }
}

@Composable
fun Form(title: String, work: FormWork, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * .89f).dp
    val shape = Cut(20f)
    Dialog(
        onDismissRequest = { if (!work.busy) close() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 15.dp).imePadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .background(Brush.verticalGradient(listOf(PanelRaised, Panel, InkDeep)), shape)
                    .border(1.2.dp, Antique.copy(alpha = 0.72f), shape)
                    .hudFiligree(accent = AntiqueBright, bracketLength = 14.dp, inset = 5.dp, cornerCut = 20.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Canvas(Modifier.size(12.dp)) {
                        drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright)
                    }
                    Headline(title, Modifier.weight(1f), 24)
                    Link("Đóng", { if (!work.busy) close() }, color = Antique)
                }
                Rule(Antique.copy(alpha = 0.45f))
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
                )
                if (work.busy || work.error.isNotBlank()) {
                    Text(
                        if (work.busy) "Đang lưu…" else work.error,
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
            focusedBorderColor = Antique,
            unfocusedBorderColor = OutlineInk,
            focusedLabelColor = AntiqueBright,
            unfocusedLabelColor = Muted,
            cursorColor = JadeBright,
            focusedContainerColor = InkDeep.copy(alpha = 0.65f),
            unfocusedContainerColor = InkDeep.copy(alpha = 0.42f),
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
                .background(InkDeep.copy(alpha = 0.48f), shape)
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
                DropdownMenuItem(
                    text = { Text(text, color = if (key == value) JadeBright else Paper) },
                    onClick = { expanded = false; select(key) },
                )
            }
        }
    }
}

@Composable
private fun TransactionDateTime(date: String, time: String, setDate: (String) -> Unit, setTime: (String) -> Unit) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.weight(1f)) {
            ChoiceButton("Ngày", displayDate(date)) {
                val value = LocalDate.parse(date)
                DatePickerDialog(context, { _, year, month, day ->
                    setDate(LocalDate.of(year, month + 1, day).toString())
                }, value.year, value.monthValue - 1, value.dayOfMonth).show()
            }
        }
        Box(Modifier.weight(1f)) {
            ChoiceButton("Giờ", time) {
                val value = LocalTime.parse(time)
                TimePickerDialog(context, { _, hour, minute ->
                    setTime(String.format(Locale.ROOT, "%02d:%02d", hour, minute))
                }, value.hour, value.minute, true).show()
            }
        }
    }
}

@Composable
private fun ChoiceButton(label: String, value: String, click: () -> Unit) {
    val shape = Cut(8f)
    Column(
        Modifier.fillMaxWidth().background(InkDeep.copy(alpha = 0.48f), shape)
            .border(1.dp, OutlineInk, shape).clickable(role = Role.Button, onClick = click)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Caption(label, Antique)
        Text(value, color = Paper, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun EntryForm(model: LedgerModel, state: Snapshot, entry: Entry?, close: () -> Unit) {
    val editing = entry != null && state.entries.any { it.id == entry.id }
    val work = formWork()
    val fallbackUnit = if (state.demo) "EUR" else defaultCurrency
    val originalCard = entry?.let { resolveCard(it, state.cards) }
    val originalChoice = when {
        originalCard != null -> originalCard.id
        !editing || entry?.cardId == CASH || entry?.cardName == "Tiền mặt" -> CASH
        else -> KEEP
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
    val lockedKind = editing && (entry!!.effectiveKind == Kind.TOPUP || entry.refundOf.isNotEmpty())
    Form(if (editing) "Sửa giao dịch" else "Ghi giao dịch", work, close) {
        Field("Số tiền", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        Field("Nơi giao dịch", merchant, {
            merchant = it
            // Follow the merchant only while the category is still the untouched guess.
            if (!editing && category == guessed) { guessed = suggestCategory(it, state.activeEntries); category = guessed }
        })
        if (!lockedKind) Choice("Loại giao dịch", kind,
            listOf(Kind.EXPENSE, Kind.REFUND).map { it.name to it.title }) { kind = it }
        Choice("Phương thức", method, buildList {
            if (kind != Kind.TOPUP.name) add(CASH to "Tiền mặt")
            if (originalChoice == KEEP) add(KEEP to (entry?.cardRaw?.ifBlank { "Thẻ chưa xác định" } ?: "Thẻ chưa xác định"))
            addAll(state.cards.filter { kind != Kind.TOPUP.name || it.prepaid }.map { it.id to "${it.name} · ${it.currency}" })
        }) {
            method = it
            state.cards.find { card -> card.id == it }?.let { card -> currency = card.currency }
        }
        if (method == CASH || method == KEEP) Field("Mã tiền tệ", currency, { currency = it.take(3).uppercase() })
        Choice("Danh mục", category, (categories + category).distinct().map { it to it }) { category = it }
        TransactionDateTime(date, time, { date = it }, { time = it })
        Field("Ghi chú", note, { note = it }, multiline = true)
        Action("Lưu giao dịch", Modifier.fillMaxWidth()) {
            work.submit {
                val unit = currencyCode(currency)
                val selected = state.cards.find { it.id == method }
                val value = entry ?: Entry(
                    date = date, time = time, amount = 0, currency = unit, merchant = "",
                )
                val edited = value.copy(
                    amount = parseMoney(amount, unit), currency = unit,
                    merchant = merchant.trim().ifBlank { if (method == CASH) "Tiền mặt" else "Giao dịch" },
                    date = date, time = time, note = note.trim(), category = category,
                    kind = kind, cardId = if (method == KEEP) value.cardId else method,
                    cardName = selected?.name ?: if (method == CASH) "Tiền mặt" else value.cardName,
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
fun EntryDetail(model: LedgerModel, state: Snapshot, entry: Entry, close: () -> Unit, edit: () -> Unit,
    split: () -> Unit, refund: () -> Unit, notice: (String) -> Unit) {
    val work = formWork()
    val context = LocalContext.current
    val card = resolveCard(entry, state.cards)
    val isCash = entry.cardId == CASH || entry.cardName == "Tiền mặt"
    val plausible = state.cards.filter { it.currency == entry.currency }
    var assign by rememberSaveable { mutableStateOf("") }
    var confirmation by rememberSaveable { mutableStateOf("") }
    Form(entry.merchant, work, close) {
        Caption(entry.effectiveKind.title.uppercase(), Antique)
        Headline(moneyText(entry.amount, entry.currency), size = 32)
        Quiet("${displayDate(entry.date)} · ${entry.time} · ${entry.category}")
        Badge(card?.name ?: if (isCash) "Tiền mặt" else "Thẻ chưa xác định", card?.let(::cardColor) ?: Antique)
        if (entry.cardRaw.isNotBlank() && card == null && !isCash) Quiet("Tên từ Wallet · ${entry.cardRaw}")
        if (entry.note.isNotBlank()) Quiet(entry.note)
        if (entry.location.isNotBlank()) Quiet(entry.location)
        if (!state.demo) {
            Badge(when (entry.sync) {
                SYNCED -> "Đã đồng bộ"
                FAILED -> "Chờ thử lại"
                else -> "Chờ đồng bộ"
            }, if (entry.sync == FAILED) Rose else Jade)
        }
        if (entry.active && card == null && !isCash) {
            if (plausible.isEmpty()) Quiet("Tạo thẻ có tiền tệ ${entry.currency} trong mục Thẻ để gán giao dịch.")
            if (plausible.isNotEmpty()) {
                Choice("Gán vào thẻ", assign.ifBlank { "Chọn thẻ" }, plausible.map { it.id to it.name }) { assign = it }
                if (assign.isNotBlank()) Action("Lưu thẻ và bí danh") {
                    work.submit { model.edit { assign(entry.id, assign) }; close() }
                }
            }
        }
        if (entry.split) {
            Rule()
            Caption("PHẦN MÌNH CHI", Jade)
            Headline(moneyText(entry.myShare ?: entry.amount, entry.currency), size = 23)
            if (entry.splitNote.isNotBlank()) Link("Copy tóm tắt", {
                copy(context, entry.splitNote)
                notice("Đã copy tóm tắt")
            })
        }
        if (entry.active) {
            Rule()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Action("Sửa", primary = false, onClick = edit)
                if (entry.effectiveKind == Kind.EXPENSE) {
                    Action(if (entry.split) "Chia lại" else "Chia hóa đơn", onClick = split)
                    Action("Hoàn tiền", primary = false, onClick = refund)
                    if (entry.split) Link("Bỏ chia", { confirmation = "split" })
                }
                Link("Hủy giao dịch", { confirmation = "void" }, color = Rose)
            }
        }
        Link("Xóa khỏi sổ", { confirmation = "delete" }, color = Rose)
        if (confirmation.isNotEmpty()) {
            Quiet(when (confirmation) {
                "delete" -> "Xóa giao dịch khỏi nhật ký và ngừng tính vào số dư?"
                "void" -> "Đánh dấu giao dịch đã hủy và ngừng tính vào số dư?"
                else -> "Bỏ kết quả chia của hóa đơn này?"
            })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("Xác nhận") {
                    work.submit {
                        model.edit {
                            if (confirmation == "split") clearSplit(entry.id)
                            else void(entry.id, deleted = confirmation == "delete")
                        }
                        close()
                    }
                }
                Link("Quay lại", { confirmation = "" })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitForm(model: LedgerModel, entries: List<Entry>, close: () -> Unit, notice: (String) -> Unit) {
    if (entries.isEmpty()) return
    val context = LocalContext.current
    val work = formWork()
    val currencies = entries.map(Entry::currency).distinct()
    var currency by rememberSaveable { mutableStateOf(currencies.first()) }
    var excluded by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var people by rememberSaveable { mutableStateOf("2") }
    var custom by rememberSaveable { mutableStateOf(false) }
    var amounts by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var summary by rememberSaveable { mutableStateOf("") }
    val chosen = entries.filter { it.currency == currency && it.id !in excluded }
    val total = chosen.sumOf(Entry::amount)
    val count = people.toIntOrNull()?.takeIf { it in 2..30 }
    Form("Chia hóa đơn", work, close) {
        if (summary.isNotBlank()) {
            Quiet(summary)
            Action("Copy tóm tắt", Modifier.fillMaxWidth()) {
                copy(context, summary)
                notice("Đã copy tóm tắt")
                close()
            }
        } else {
            if (currencies.size > 1) Choice("Tiền tệ", currency, currencies.map { it to it }) { currency = it }
            entries.filter { it.currency == currency }.forEach { entry ->
                val included = entry.id !in excluded
                fun toggle() {
                    excluded = if (included) excluded + entry.id else excluded - entry.id
                }
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Checkbox, onClick = ::toggle).heightIn(min = 45.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        included, onCheckedChange = { toggle() },
                        colors = CheckboxDefaults.colors(checkedColor = Jade, checkmarkColor = InkDeep, uncheckedColor = OutlineInk),
                    )
                    Quiet(entry.merchant, Modifier.weight(1f))
                    Text(moneyText(entry.amount, currency), color = Paper, fontWeight = FontWeight.SemiBold)
                }
            }
            Rule()
            Headline(moneyText(total, currency), size = 24)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Action("Chia đều", primary = !custom) { custom = false }
                Action("Tùy chỉnh", primary = custom) { custom = true }
            }
            Field("Số người (2–30)", people, { people = it.take(2).filter(Char::isDigit) }, keyboard = KeyboardType.Number)
            if (count != null && custom) repeat(count) { index ->
                Field(if (index == 0) "Phần mình" else "Người ${index + 1}", amounts.getOrNull(index).orEmpty(), {
                    amounts = List(maxOf(count, amounts.size)) { i -> if (i == index) it else amounts.getOrNull(i).orEmpty() }
                }, keyboard = KeyboardType.Decimal)
            }
            if (count != null && !custom) Quiet("Phần mình · ${moneyText(equalShares(total, count).first(), currency)}")
            Action("Lưu kết quả chia", Modifier.fillMaxWidth()) {
                work.submit {
                    require(chosen.isNotEmpty()) { "Chọn ít nhất một hóa đơn" }
                    require(count != null) { "Nhập từ 2 đến 30 người" }
                    val shares = if (custom) List(count) { parseMoney(amounts.getOrNull(it).orEmpty(), currency) }
                    else equalShares(total, count)
                    summary = model.edit { split(chosen.map(Entry::id), shares) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardForm(model: LedgerModel, card: WalletCard?, close: () -> Unit) {
    val work = formWork()
    var name by rememberSaveable { mutableStateOf(card?.name.orEmpty()) }
    var aliases by rememberSaveable { mutableStateOf(card?.aliases.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(card?.currency ?: defaultCurrency) }
    var type by rememberSaveable { mutableStateOf(card?.type ?: CardType.PREPAID.name) }
    var initial by rememberSaveable { mutableStateOf(card?.let { typedAmount(it.initial, it.currency) } ?: "0") }
    val colors = listOf("#79B9A6" to "Lục ngọc", "#E69A79" to "Đỏ đồng", "#E0BF83" to "Vàng cổ", "#AAA2D9" to "Tím")
    var color by rememberSaveable { mutableStateOf(card?.color ?: colors.first().first) }
    Form(if (card == null) "Thêm thẻ" else "Sửa thẻ", work, close) {
        Field("Tên thẻ", name, { name = it })
        Choice("Loại thẻ", type, CardType.entries.map { it.name to it.title }) { type = it }
        Field("Mã tiền tệ", currency, { currency = it.take(3).uppercase() })
        if (type == CardType.PREPAID.name) Field("Số dư ban đầu", initial, { initial = it }, keyboard = KeyboardType.Decimal)
        Field("Bí danh Wallet (mỗi dòng một tên)", aliases, { aliases = it }, multiline = true)
        Choice("Màu nhận diện", color, colors) { color = it }
        Action("Lưu thẻ", Modifier.fillMaxWidth()) {
            work.submit {
                val unit = currencyCode(currency)
                val opening = if (type == CardType.PREPAID.name) parseMoney(initial, unit) else 0
                val value = (card ?: WalletCard(name = name, currency = unit))
                    .copy(name = name.trim(), aliases = aliases, currency = unit, type = type, initial = opening, color = color)
                model.edit { saveCard(value) }
                close()
            }
        }
    }
}

@Composable
fun FundForm(model: LedgerModel, state: Snapshot, card: WalletCard, reconcile: Boolean, close: () -> Unit) {
    val work = formWork()
    val current = balance(card, state.entries.filter { resolveCard(it, state.cards)?.id == card.id }, state.topups)
    var amount by rememberSaveable { mutableStateOf(if (reconcile) typedAmount(current, card.currency) else "") }
    var note by rememberSaveable { mutableStateOf("") }
    Form(if (reconcile) "Khớp số dư" else "Nạp tiền", work, close) {
        Caption(card.name, Antique)
        if (reconcile) Quiet("Số dư hiện tại · ${moneyText(current, card.currency)}")
        val label = if (reconcile) "Số dư thực tế" else "Số tiền nạp"
        Field("$label (${card.currency})", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        Field("Ghi chú", note, { note = it })
        Action(if (reconcile) "Lưu kết quả đối soát" else "Ghi nhận tiền nạp", Modifier.fillMaxWidth()) {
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
    val work = formWork()
    val available = entry.amount - state.activeEntries.filter { it.refundOf == entry.id }.sumOf(Entry::amount)
    var amount by rememberSaveable { mutableStateOf(typedAmount(available.coerceAtLeast(0), entry.currency)) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var time by rememberSaveable { mutableStateOf(nowTime()) }
    Form("Ghi nhận hoàn tiền", work, close) {
        Quiet(entry.merchant + " · Còn có thể hoàn " + moneyText(available, entry.currency))
        Field("Số tiền hoàn (${entry.currency})", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        TransactionDateTime(date, time, { date = it }, { time = it })
        Action("Lưu khoản hoàn", Modifier.fillMaxWidth()) {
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
    val work = formWork()
    var url by rememberSaveable { mutableStateOf(connection?.url.orEmpty()) }
    var token by remember { mutableStateOf(connection?.token.orEmpty()) }
    Form("Kết nối Google Sheets", work, close) {
        Field("URL Apps Script /exec", url, { url = it }, keyboard = KeyboardType.Uri)
        Field("API token", token, { token = it }, keyboard = KeyboardType.Password, hidden = true)
        Action("Lưu kết nối", Modifier.fillMaxWidth()) {
            work.submit { model.configure(url, token); close(); model.syncNow() }
        }
        if (connection != null) Link("Ngắt kết nối", {
            work.submit { model.configure("", ""); close() }
        }, color = Rose)
    }
}

private fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText("Chia hóa đơn", text))
}
