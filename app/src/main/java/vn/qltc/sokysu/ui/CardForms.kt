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
import vn.qltc.sokysu.data.CardType
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.currencyCode
import vn.qltc.sokysu.data.defaultCurrency
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.equalShares
import vn.qltc.sokysu.data.incomeCategories
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.newId
import vn.qltc.sokysu.data.nowTime
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.suggestCategory
import vn.qltc.sokysu.data.typedAmount

@Composable
fun CardForm(model: LedgerModel, card: WalletCard?, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var name by rememberSaveable { mutableStateOf(card?.name.orEmpty()) }
    var aliases by rememberSaveable { mutableStateOf(card?.aliases.orEmpty()) }
    var currency by rememberSaveable { mutableStateOf(card?.currency ?: defaultCurrency) }
    var type by rememberSaveable { mutableStateOf(card?.type ?: CardType.PREPAID.name) }
    var initial by rememberSaveable { mutableStateOf(card?.let { typedAmount(it.initial, it.currency) } ?: "0") }
    val colors = listOf("#75C9B0" to s.colorJade, "#E69A79" to s.colorCopper, "#E8C576" to s.colorGold, "#AAA2D9" to s.colorViolet)
    var color by rememberSaveable { mutableStateOf(card?.color ?: colors.first().first) }
    Form(if (card == null) s.addCardTitle else s.editCardTitle, work, close) {
        Field(s.cardNameField, name, { name = it })
        Choice(s.cardTypeField, type, CardType.entries.map { it.name to s.cardTypeTitle(it == CardType.PREPAID) }) { type = it }
        Field(s.currencyCodeField, currency, { currency = it.take(3).uppercase() })
        if (type == CardType.PREPAID.name) Field(s.initialBalanceField, initial, { initial = it }, keyboard = KeyboardType.Decimal)
        Field(s.aliasesField, aliases, { aliases = it }, multiline = true)
        Choice(s.cardColorField, color, colors) { color = it }
        Action(s.saveCard, Modifier.fillMaxWidth()) {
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
    val s = LocalStrings.current
    val work = formWork()
    val current = state.index.book(card).figure
    var amount by rememberSaveable { mutableStateOf(if (reconcile) typedAmount(current, card.currency) else "") }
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
