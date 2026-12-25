package vn.qltc.sokysu.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.SavingStatus
import vn.qltc.sokysu.data.currencyCode
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.fieldAmount
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.moveSaving
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.saveSaving
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.savingsSection(savings: List<Saving>, today: LocalDate, s: AppStrings, edit: (Saving?) -> Unit, move: (Saving) -> Unit) {
    item("savings-title") { Column { Section(s.pick("Để dành", "Savings")) } }
    items(savings, key = { "saving-" + it.id }) { saving ->
        val status = SavingStatus(saving, today)
        LedgerPanel(accent = if (status.done) JadeBright else Antique) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Headline(saving.name, Modifier.weight(1f), size = 20)
                Text("${(status.progress * 100).toInt()}%", color = JadeBright, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            SegmentedEnergyBar(status.progress, if (status.done) JadeBright else Jade, segments = 10, height = 8.dp)
            Text("${moneyText(saving.saved, saving.currency)} / ${moneyText(saving.target, saving.currency)}", color = Paper, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Quiet(savingNote(status, s))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action(s.pick("Thêm hoặc rút", "Add or take out"), primary = false) { move(saving) }
                Link(s.edit, { edit(saving) })
            }
        }
    }
    item("savings-new") {
        LedgerPanel {
            if (savings.isEmpty()) Quiet(s.pick("Để dành cho một chuyến đi, một món đồ hay quỹ dự phòng. Sổ tính giúp mỗi tháng cần bao nhiêu.",
                "Put money aside for a trip, a purchase or a rainy day. The ledger works out what it takes each month."))
            Action(s.pick("Thêm mục tiêu để dành", "Add a savings goal"), primary = savings.isEmpty()) { edit(null) }
        }
    }
}

private fun savingNote(status: SavingStatus, s: AppStrings): String {
    val saving = status.saving
    val left = moneyText(status.left, saving.currency)
    val day = saving.due.takeIf(String::isNotEmpty)?.let(::displayDate)
    val monthly = status.monthly?.let { moneyText(it, saving.currency) }
    return when {
        status.done -> s.pick("Đã đủ!", "All there!")
        status.late -> s.pick("Đã qua ngày $day, còn thiếu $left.", "$day has passed, $left to go.")
        monthly != null -> s.pick("Còn thiếu $left. Mỗi tháng để dành $monthly là kịp ngày $day.", "$left to go. $monthly a month makes it by $day.")
        else -> s.pick("Còn thiếu $left.", "$left to go.")
    }
}

@Composable
fun SavingForm(model: LedgerModel, saving: Saving?, currency: String, close: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val work = formWork()
    var name by rememberSaveable { mutableStateOf(saving?.name.orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(saving?.currency ?: currency) }
    var target by rememberSaveable { mutableStateOf(saving?.let { fieldAmount(it.target, it.currency) }.orEmpty()) }
    var due by rememberSaveable { mutableStateOf(saving?.due.orEmpty()) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    Form(if (saving == null) s.pick("Mục tiêu để dành", "Savings goal") else saving.name, work, close) {
        Field(s.pick("Để dành cho", "Saving for"), name, { name = it })
        Field(s.pick("Cần bao nhiêu", "How much"), target, { target = it }, keyboard = KeyboardType.Decimal)
        // Changing the unit of money already put aside would change its worth.
        if (saving == null) Field(s.currencyCodeField, unit, { unit = it.take(3).uppercase() })
        ChoiceButton(s.pick("Đến ngày (không bắt buộc)", "By (optional)"), if (due.isEmpty()) s.pick("Không đặt", "Not set") else displayDate(due)) {
            val start = if (due.isEmpty()) LocalDate.now().plusMonths(6) else LocalDate.parse(due)
            DatePickerDialog(context, { _, year, month, day -> due = LocalDate.of(year, month + 1, day).toString() }, start.year, start.monthValue - 1, start.dayOfMonth).show()
        }
        if (due.isNotEmpty()) Link(s.pick("Bỏ ngày", "Clear the date"), { due = "" })
        Action(s.pick("Lưu mục tiêu", "Save goal"), Modifier.fillMaxWidth()) {
            work.submit {
                val code = currencyCode(unit)
                val value = (saving ?: Saving(id = work.id, name = name, currency = code, target = 0)).copy(name = name, target = parseMoney(target, code), due = due)
                model.edit { saveSaving(value) }
                close()
            }
        }
        if (saving != null) {
            Link(if (confirm) s.pick("Xác nhận xóa", "Confirm delete") else s.pick("Xóa mục tiêu", "Delete goal"),
                { if (!confirm) confirm = true else work.submit { model.edit { dao.deleteSaving(saving.id) }; close() } }, color = Rose)
            if (confirm) Quiet(s.pick("Chỉ xóa mục tiêu này khỏi sổ, không đụng tới giao dịch nào.", "Only this goal goes; no entry is touched."))
        }
    }
}

@Composable
fun SavingMoveForm(model: LedgerModel, saving: Saving, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var out by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    Form(saving.name, work, close) {
        Quiet(s.pick("Đang có ", "There is ") + moneyText(saving.saved, saving.currency))
        Segments(listOf(false to s.pick("Thêm vào", "Add"), true to s.pick("Rút ra", "Take out")), out) { out = it }
        Field(s.amountField + " (${saving.currency})", amount, { amount = it }, keyboard = KeyboardType.Decimal)
        Quiet(s.pick("Đây là tiền của bạn chuyển chỗ, nên không tính vào chi tiêu hay tiền vào.", "This is your own money moving, so it counts as neither spending nor income."))
        Action(s.saveEntry, Modifier.fillMaxWidth()) {
            work.submit {
                val value = parseMoney(amount, saving.currency)
                require(value > 0) { "Số tiền phải lớn hơn 0" }
                model.edit { moveSaving(saving.id, if (out) -value else value) }
                close()
            }
        }
    }
}
