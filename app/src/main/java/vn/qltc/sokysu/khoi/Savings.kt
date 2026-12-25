package vn.qltc.sokysu.khoi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfConfirm
import vn.qltc.sokysu.khoi.ef.EfGauge
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSegmented
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.formWork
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

internal fun LazyListScope.savingsSection(savings: List<Saving>, today: LocalDate, s: AppStrings, edit: (Saving?) -> Unit, move: (Saving) -> Unit) {
    item("savings-title") {
        EfSection(s.pick("Để dành", "Savings"), count = savings.size.takeIf { it > 0 }?.toString())
        if (savings.isEmpty()) Quietly(s.pick("Để dành cho một chuyến đi, một món đồ hay quỹ dự phòng. Sổ tính giúp mỗi tháng cần bao nhiêu.",
            "Put money aside for a trip, a purchase or a rainy day. The ledger works out what it takes each month."))
    }
    items(savings, key = { "saving-" + it.id }) { saving ->
        val status = SavingStatus(saving, today)
        val percent = "${(status.progress * 100).toInt()}%"
        Column(Modifier.padding(vertical = 10.dp), Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(saving.name, Modifier.weight(1f), style = EfType.heading)
                Text(percent, style = EfType.heading)
            }
            EfGauge(status.progress, percent)
            Text("${moneyText(saving.saved, saving.currency)} / ${moneyText(saving.target, saving.currency)}", style = EfType.uiStrong)
            Quietly(savingNote(status, s))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EfButton(s.pick("Thêm hoặc rút", "Add or take out"), { move(saving) }, Modifier.weight(1f), tone = EfTone.Secondary)
                EfButton(s.edit, { edit(saving) }, icon = EfIcons.Edit, tone = EfTone.Tertiary)
            }
        }
    }
    item("savings-new") {
        EfButton(s.pick("Thêm mục tiêu để dành", "Add a savings goal"), { edit(null) },
            Modifier.fillMaxWidth().padding(top = 12.dp), EfIcons.Plus, if (savings.isEmpty()) EfTone.Primary else EfTone.Tertiary)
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
    val work = formWork()
    var name by rememberSaveable { mutableStateOf(saving?.name.orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(saving?.currency ?: currency) }
    var target by rememberSaveable { mutableStateOf(saving?.let { fieldAmount(it.target, it.currency) }.orEmpty()) }
    var due by rememberSaveable { mutableStateOf(saving?.due.orEmpty()) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    FullPage(if (saving == null) s.pick("Mục tiêu để dành", "Savings goal") else saving.name, work, close, footer = {
        EfButton(s.pick("Lưu mục tiêu", "Save goal"), {
            work.submit {
                val code = currencyCode(unit)
                val value = (saving ?: Saving(id = work.id, name = name, currency = code, target = 0)).copy(name = name, target = parseMoney(target, code), due = due)
                model.edit { saveSaving(value) }
                close()
            }
        }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, busy = work.busy)
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val title = s.pick("Để dành cho", "Saving for")
            val amount = s.pick("Cần bao nhiêu", "How much")
            val date = s.pick("Đến ngày (không bắt buộc)", "By (optional)")
            Text(title, style = EfType.uiStrong)
            BoxField(title, name, { name = it })
            Text(amount, style = EfType.uiStrong)
            BoxField(amount, target, { target = it }, suffix = unit, keyboard = KeyboardType.Decimal)
            if (saving == null) ControlBar(s.currencyCodeField, share = .42f) {
                BoxField(s.currencyCodeField, unit, { unit = it.take(3).uppercase() }, slim = true)
            }
            ControlBar(date, share = .49f) {
                ListPill(if (due.isBlank()) s.pick("Không đặt", "Not set") else displayDate(due), date) { picking = true }
            }
            if (due.isNotEmpty()) EfButton(s.pick("Bỏ ngày", "Clear the date"), { due = "" }, tone = EfTone.Tertiary)
            if (saving != null) EfButton(s.pick("Xóa mục tiêu", "Delete goal"), { confirm = true }, Modifier.fillMaxWidth(), EfIcons.Trash, EfTone.Danger)
        }
    }
    if (picking) {
        val now = model.today.value
        val from = if (due.isBlank()) now.plusMonths(6) else LocalDate.parse(due)
        PickDate(from, maxOf(now.plusYears(100), from), { picking = false }) { due = it.toString(); picking = false }
    }
    if (confirm && saving != null) EfConfirm(
        s.pick("Xóa mục tiêu", "Delete goal"),
        s.pick("Chỉ xóa mục tiêu này khỏi sổ, không đụng tới giao dịch nào.", "Only this goal goes, no entry is touched."),
        s.pick("Xóa", "Delete"), s.cancel, { confirm = false; work.submit { model.edit { dao.deleteSaving(saving.id) }; close() } },
        { confirm = false }, danger = true,
    )
}

@Composable
fun SavingMoveForm(model: LedgerModel, saving: Saving, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var out by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    FullPage(saving.name, work, close, footer = {
        EfButton(s.saveEntry, {
            work.submit {
                val value = parseMoney(amount, saving.currency)
                require(value > 0) { "Số tiền phải lớn hơn 0" }
                model.edit { moveSaving(saving.id, if (out) -value else value) }
                close()
            }
        }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, busy = work.busy)
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(s.pick("Đang có ", "There is ") + moneyText(saving.saved, saving.currency), style = EfType.heading)
            EfSegmented(listOf(s.pick("Thêm vào", "Add"), s.pick("Rút ra", "Take out")), if (out) 1 else 0, { out = it == 1 },
                s.pick("Thêm hoặc rút", "Add or take out"), Modifier.fillMaxWidth(), EfSize.Large)
            Text(s.amountField, style = EfType.uiStrong)
            BoxField(s.amountField, amount, { amount = it }, suffix = saving.currency, keyboard = KeyboardType.Decimal)
            Quietly(s.pick("Đây là tiền của bạn chuyển chỗ, nên không tính vào chi tiêu hay tiền vào.",
                "This is your own money moving, so it counts as neither spending nor income."))
        }
    }
}
