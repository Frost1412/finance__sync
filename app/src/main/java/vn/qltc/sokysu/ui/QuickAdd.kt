package vn.qltc.sokysu.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.currenciesByUse
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.nowTime
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.typedText

private data class Payment(val cardId: String, val name: String, val currency: String, val color: Color) {
    val key get() = "$cardId:$currency"
}

/** Amount, tap a category, save. Everything else is guessed from earlier entries and stays editable. */
@Composable
fun QuickAdd(
    model: LedgerModel, state: Snapshot, date: String, today: LocalDate, template: Entry?,
    close: () -> Unit, details: (Entry) -> Unit, saved: (Entry) -> Unit,
) {
    val s = LocalStrings.current
    val payments = remember(state.cards, state.activeEntries, s) {
        val currencies = (currenciesByUse(state.activeEntries, today) + state.cards.map { it.currency })
            .ifEmpty { listOf(defaultCurrency) }.distinct()
        state.cards.map { Payment(it.id, it.name, it.currency, cardColor(it)) } +
            currencies.map { Payment(CASH, if (currencies.size > 1) "${s.cashLabel} · $it" else s.cashLabel, it, Antique) }
    }
    val usual = remember {
        val last = template ?: state.activeEntries.firstOrNull { it.effectiveKind == Kind.EXPENSE }
        val card = last?.let { resolveCard(it, state.cards) }
        payments.firstOrNull { last != null && it.currency == last.currency && it.cardId == (card?.id ?: CASH) } ?: payments.last()
    }
    var amount by rememberSaveable { mutableStateOf(template?.let { typedAmount(it.amount, it.currency) }.orEmpty()) }
    var merchant by rememberSaveable { mutableStateOf(template?.merchant.orEmpty()) }
    var chosen by rememberSaveable { mutableStateOf(template?.category.orEmpty()) }
    var method by rememberSaveable { mutableStateOf(usual.key) }
    val payment = payments.firstOrNull { it.key == method } ?: usual
    val category = chosen.ifEmpty { remember(merchant, state.activeEntries) { suggestCategory(merchant, state.activeEntries) } }
    val work = formWork()
    val focus = LocalFocusManager.current
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    fun draft(): Entry {
        val value = amount.trimEnd(',').ifEmpty { "0" }
        return Entry(
            id = work.id, date = date, time = nowTime(), amount = parseMoney(value, payment.currency), currency = payment.currency,
            merchant = merchant.trim().ifBlank { if (category == OTHER) s.pick("Khoản chi", "Expense") else s.categoryLabel(category) },
            cardId = payment.cardId, cardName = if (payment.cardId == CASH) "Tiền mặt" else payment.name, category = category,
        )
    }

    Overlay({ if (!work.busy) close() }) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction("close", s.close) { if (!work.busy) close() }
            Text(
                s.pick("Khoản chi mới", "New expense") + if (date == today.toString()) "" else " · ${s.dateHeading(date, today)}",
                Modifier.weight(1f).padding(start = 6.dp), color = Paper, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Link(s.pick("Thêm chi tiết", "More details"), { work.submit { details(draft()) } }, color = Antique)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center) {
            Figure(typedText(amount, payment.currency), color = if (amount.isEmpty()) Muted else Paper, size = 46)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LazyRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(payments, key = Payment::key) { option ->
                    PaymentChip(option, option.key == payment.key) {
                        method = option.key
                        // Two decimals typed for euros mean nothing in đồng.
                        if (fractionDigits(option.currency) < fractionDigits(payment.currency)) amount = amount.substringBefore(',')
                    }
                }
            }
            // Fewer, wider tiles on small phones or with large text, so no name is ever cut off.
            val screen = LocalConfiguration.current
            val columns = (screen.screenWidthDp / screen.fontScale / 68).toInt().coerceIn(3, 5)
            categories.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { label ->
                        CategoryTile(label, label == category, Modifier.weight(1f)) { chosen = label; focus.clearFocus() }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Field(s.pick("Ở đâu? (không bắt buộc)", "Where? (optional)"), merchant, { merchant = it })
        }
        if (work.error.isNotBlank()) Text(work.error, color = Rose, fontWeight = FontWeight.SemiBold)
        if (!typing) Keypad(payment.currency) { amount = typeAmount(amount, it, payment.currency) }
        val ready = amount.any { it in '1'..'9' }
        BigAction(
            if (ready) s.pick("Lưu", "Save") + " " + typedText(amount.trimEnd(','), payment.currency) else s.pick("Nhập số tiền", "Enter an amount"),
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

@Composable
private fun PaymentChip(payment: Payment, selected: Boolean, click: () -> Unit) {
    val shape = Cut(8f)
    Row(
        Modifier.heightIn(min = 48.dp)
            .background(if (selected) payment.color.copy(alpha = .2f) else PanelRaised, shape)
            .border(if (selected) 1.6.dp else 1.dp, if (selected) payment.color else OutlineInk, shape)
            .selectable(selected, role = Role.RadioButton, onClick = click)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Sigil(if (payment.cardId == CASH) "diamond" else "cards", payment.color, Modifier.size(16.dp))
        Text(payment.name, color = if (selected) Paper else Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
        Text(LocalStrings.current.categoryLabel(label), color = if (selected) Paper else Muted, fontSize = 12.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Keypad(currency: String, press: (String) -> Unit) {
    val view = LocalView.current
    val erase = LocalStrings.current.pick("Xóa một số", "Delete a digit")
    val corner = if (fractionDigits(currency) == 0) "000" else ","
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", corner, "0", BACKSPACE).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier.weight(1f).height(48.dp)
                            .semantics { if (key == BACKSPACE) contentDescription = erase }
                            .tactileClickable(role = Role.Button, pressedScale = .93f) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                press(key)
                            }
                            .background(PanelRaised.copy(alpha = .8f), Cut(8f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == BACKSPACE) Sigil("erase", Antique, Modifier.size(22.dp))
                        else Text(key, color = Paper, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

