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

internal const val KEEP = "keep"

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
internal fun TransactionDateTime(date: String, time: String, setDate: (String) -> Unit, setTime: (String) -> Unit) {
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
internal fun ChoiceButton(label: String, value: String, click: () -> Unit) {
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

internal fun copy(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText("Split summary", text))
}
