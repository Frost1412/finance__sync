package vn.qltc.sokysu.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.currenciesByUse
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.decimal
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.dualMoneyText
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.nowTime
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.suggestIncomeCategory
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.nudge

/** Amount, tap a category, save. Everything else is guessed from earlier entries and stays editable. */
@Composable
fun QuickAdd(
    model: LedgerModel, state: Snapshot, date: String, today: LocalDate, template: Entry?,
    addCard: () -> Unit, close: () -> Unit, details: (Entry) -> Unit, saved: (Entry) -> Unit,
    startKind: Kind = Kind.EXPENSE, guided: Boolean = false, startCategory: String = "",
) {
    val s = LocalStrings.current
    val currencies = remember(state.cards, state.activeEntries) {
        (currenciesByUse(state.activeEntries, today) + state.cards.map { it.currency }).ifEmpty { listOf(model.guide.currency ?: defaultCurrency) }.distinct()
    }
    fun latest(kind: Kind) = state.activeEntries.firstOrNull { it.effectiveKind == kind }
    fun methodOf(entry: Entry) = resolveCard(entry, state.cards)?.id ?: payMethod(entry)?.id
    val last = remember { template ?: latest(startKind) ?: latest(Kind.EXPENSE) }
    var kind by rememberSaveable { mutableStateOf(startKind) }
    val incoming = kind == Kind.INCOME
    var method by rememberSaveable { mutableStateOf(last?.let(::methodOf) ?: model.guide.method ?: CASH) }
    var currency by rememberSaveable { mutableStateOf(last?.currency ?: model.guide.currency ?: currencies.first()) }
    /** Empty means "now", read when saving rather than when the screen was opened. */
    var moment by rememberSaveable { mutableStateOf(if (date == today.toString()) "" else "${date}T${nowTime()}") }
    var amount by rememberSaveable { mutableStateOf(template?.let { typedAmount(it.amount, it.currency) }.orEmpty()) }
    var merchant by rememberSaveable { mutableStateOf(template?.merchant.orEmpty()) }
    var chosen by rememberSaveable { mutableStateOf(template?.category ?: startCategory) }
    val card = state.cards.firstOrNull { it.id == method }
    val category = chosen.ifEmpty {
        remember(merchant, state.activeEntries, kind) {
            if (incoming) suggestIncomeCategory(merchant, state.activeEntries) else suggestCategory(merchant, state.activeEntries)
        }
    }
    val work = formWork()
    val focus = LocalFocusManager.current
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    fun useCurrency(unit: String) {
        // Two decimals typed for euros mean nothing in đồng.
        if (fractionDigits(unit) < fractionDigits(currency)) amount = amount.substringBefore(',')
        currency = unit
    }
    fun draft(): Entry {
        val at = if (moment.isEmpty()) LocalDateTime.now() else LocalDateTime.parse(moment)
        val value = amount.trimEnd(',').ifEmpty { "0" }
        return Entry(
            id = work.id, date = at.toLocalDate().toString(), time = at.format(clock), amount = parseMoney(value, currency), currency = currency,
            merchant = merchant.trim().ifBlank {
                if (category != OTHER) s.categoryLabel(category) else if (incoming) s.kindTitle(kind) else s.pick("Khoản chi", "Expense")
            },
            cardId = method, cardName = card?.name ?: PayMethod.of(method)?.storedName.orEmpty(), category = category, kind = kind.name,
        )
    }

    Overlay({ if (!work.busy) close() }) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction("close", s.close) { if (!work.busy) close() }
            Segments(
                listOf(Kind.EXPENSE to s.pick("Tiền ra", "Money out"), Kind.INCOME to s.kindTitle(Kind.INCOME)), kind, Modifier.weight(1f),
            ) { next ->
                if (next != kind) {
                    kind = next
                    chosen = ""
                    // Salaries rarely arrive the way coffee is paid, so each direction remembers its own method.
                    latest(next)?.takeIf { it.currency == currency }?.let(::methodOf)?.let { method = it }
                }
            }
            Link(s.pick("Chi tiết", "Details"), { work.submit { details(draft()) } }, color = Antique)
        }
        AmountLine(amount, currency) {
            CurrencyMenu(currency, currencyChoices(currencies)) {
                useCurrency(it)
            }
        }
        val previewMinor = runCatching { parseMoney(amount.trimEnd(',').ifEmpty { "0" }, currency) }.getOrDefault(0L)
        if (previewMinor > 0L) {
            dualMoneyText(previewMinor, currency, state.exchange)?.let { alt ->
                Text(
                    alt,
                    Modifier.fillMaxWidth(),
                    color = AntiqueBright,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        MomentPicker(moment.ifEmpty { null }?.let(LocalDateTime::parse)) { moment = it?.toString().orEmpty() }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
        ) {
            if (guided || !state.demo) QuickHint(model.guide, guided, typed = amount.isNotEmpty())
            CategoryGrid(category, LocalCategories.current.options(incoming)) { chosen = it; focus.clearFocus() }
            Field(if (incoming) s.pick("Từ đâu? (không bắt buộc)", "From where? (optional)") else s.pick("Ở đâu? (không bắt buộc)", "Where? (optional)"), merchant, { merchant = it })
        }
        if (work.error.isNotBlank()) Text(work.error, color = Rose, fontWeight = FontWeight.SemiBold)
        if (!typing) Keypad(currency) { amount = typeAmount(amount, it, currency) }
        val options = state.cards.map { it.id } + PayMethod.entries.map { it.id }
        LazyRow(
            Modifier.selectableGroup().padding(top = 10.dp),
            // Opens with the usual one in view, however many cards come before it.
            state = rememberLazyListState(initialFirstVisibleItemIndex = options.indexOf(method).coerceAtLeast(0)),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.cards, key = { it.id }) { option ->
                val chipLabel = if (option.currency != currency) "${option.name} (${option.currency})" else option.name
                PaymentChip(chipLabel, "cards", cardColor(option), option.id == method) { method = option.id }
            }
            items(PayMethod.entries, key = { it.id }) { option ->
                PaymentChip(s.methodLabel(option), methodIcon(option), methodColor(option), option.id == method) { method = option.id }
            }
            item("new-card") { PaymentChip(s.addCard, "add", Muted, null, addCard) }
        }
        val ready = amount.any { it in '1'..'9' }
        BigAction(
            if (ready) s.pick("Lưu", "Save") + " " + typedText(amount.trimEnd(','), currency) else s.pick("Nhập số tiền", "Enter an amount"),
            Modifier.padding(vertical = 10.dp), enabled = ready && !work.busy,
        ) {
            work.submit {
                val entry = draft()
                model.edit { save(entry, cardUpdated = true) }
                saved(entry)
            }
        }
    }
}

private val clock = DateTimeFormatter.ofPattern("HH:mm")

/** "Now" unless changed. Yesterday is one tap because forgotten entries are mostly from then. */
@Composable
private fun MomentPicker(moment: LocalDateTime?, change: (LocalDateTime?) -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val yesterday = LocalDate.now().minusDays(1)
    fun choose() {
        val start = moment ?: LocalDateTime.now()
        DatePickerDialog(context, { _, year, month, day ->
            TimePickerDialog(context, { _, hour, minute ->
                change(LocalDateTime.of(year, month + 1, day, hour, minute))
            }, start.hour, start.minute, true).show()
        }, start.year, start.monthValue - 1, start.dayOfMonth).apply { datePicker.maxDate = System.currentTimeMillis() }.show()
    }
    val exact = moment?.let { displayDate(it.toLocalDate().toString()).take(5) + " · " + it.format(clock) }
    LazyRow(
        Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        item { Sigil("clock", Antique, Modifier.size(18.dp)) }
        item { Pill(s.pick("Bây giờ", "Now"), moment == null, outlined = true) { change(null) } }
        item {
            Pill(s.pick("Hôm qua", "Yesterday"), moment?.toLocalDate() == yesterday, outlined = true) {
                change(yesterday.atTime(LocalTime.now().withSecond(0).withNano(0)))
            }
        }
        item { Pill(exact ?: s.pick("Lúc khác", "Other time"), moment != null && moment.toLocalDate() != yesterday, outlined = true, select = ::choose) }
    }
}

@Composable
fun CurrencyMenu(currency: String, options: List<String>, select: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val s = LocalStrings.current
    val change = s.pick("Đổi loại tiền, đang là $currency", "Change currency, now $currency")
    Box {
        Pill("$currency ▾", false, Modifier.semantics { contentDescription = change }, outlined = true) { open = true }
        DropdownMenu(open, { open = false }, Modifier.background(PanelRaised)) {
            options.forEach { code ->
                val name = Currency.getInstance(code).getDisplayName(s.dateLocale)
                DropdownMenuItem({ Text("$code · $name", color = if (code == currency) AntiqueBright else Paper) }, { open = false; select(code) })
            }
        }
    }
}

/** [selected] is null for a chip that opens something instead of being chosen. */
@Composable
private fun PaymentChip(name: String, icon: String, color: Color, selected: Boolean?, click: () -> Unit) {
    val shape = Cut(8f)
    val active = selected == true
    Row(
        Modifier.heightIn(min = 48.dp)
            .background(if (active) color.copy(alpha = .2f) else PanelRaised, shape)
            .border(if (active) 1.6.dp else 1.dp, if (active) color else OutlineInk, shape)
            .then(if (selected == null) Modifier.clickable(role = Role.Button, onClick = click) else Modifier.selectable(selected, role = Role.RadioButton, onClick = click))
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Sigil(icon, color, Modifier.size(17.dp))
        Text(name, color = if (active) Paper else Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Long amounts shrink to fit, so the button beside them always keeps its full width. */
@Composable
fun AmountLine(amount: String, currency: String, button: @Composable () -> Unit = {}) {
    val text = typedText(amount, currency)
    Row(
        Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        BoxWithConstraints(Modifier.weight(1f, fill = false)) {
            // A bold digit is a little under 0.6 of the text size wide; separators are narrower.
            val width = text.sumOf { if (it.isDigit()) 0.6 else 0.45 } * LocalDensity.current.fontScale
            Figure(text, Modifier.nudge(amount), color = if (amount.isEmpty()) Muted else Paper, size = (maxWidth.value / width).toInt().coerceIn(16, 46))
        }
        button()
    }
}

/** Fewer, wider tiles on small phones or with large text, so no name is ever cut off. */
@Composable
fun CategoryGrid(selected: String, options: List<String> = LocalCategories.current.options(income = false), pick: (String) -> Unit) {
    val screen = LocalConfiguration.current
    val columns = (screen.screenWidthDp / screen.fontScale / 68).toInt().coerceIn(3, 5)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // A guess from an older entry may name a category that is no longer offered.
        (options + selected).distinct().filter(String::isNotEmpty).chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { label -> CategoryTile(label, label == selected, Modifier.weight(1f)) { pick(label) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CategoryTile(label: String, selected: Boolean, modifier: Modifier, click: () -> Unit) {
    val shape = Cut(8f)
    Column(
        modifier.heightIn(min = 66.dp)
            .background(if (selected) Jade.copy(alpha = .22f) else PanelRaised, shape)
            .border(if (selected) 1.8.dp else 1.dp, if (selected) JadeBright else OutlineInk, shape)
            .selectable(selected, role = Role.RadioButton, onClick = click)
            .padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Sigil(categoryIcon(label), if (selected) JadeBright else Antique, Modifier.size(21.dp))
        Text(LocalStrings.current.categoryLabel(label), color = if (selected) Paper else Muted, fontSize = 12.sp, letterSpacing = 0.sp, lineHeight = 15.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Keypad(currency: String, corner: String = if (fractionDigits(currency) == 0) "000" else ",", press: (String) -> Unit) {
    val keyHeight = if (LocalConfiguration.current.screenHeightDp < 680) 42.dp else 48.dp
    val view = LocalView.current
    val erase = LocalStrings.current.pick("Xóa một số", "Delete a digit")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", corner, "0", BACKSPACE).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier.weight(1f).height(keyHeight)
                            .semantics { if (key == BACKSPACE) contentDescription = erase }
                            .tactileClickable(role = Role.Button, pressedScale = .93f) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                press(key)
                            }
                            .background(PanelRaised.copy(alpha = .8f), Cut(8f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == BACKSPACE) Sigil("erase", Antique, Modifier.size(22.dp))
                        else Text(if (key == ",") NumberStyle.current.decimal.toString() else key, color = Paper, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

