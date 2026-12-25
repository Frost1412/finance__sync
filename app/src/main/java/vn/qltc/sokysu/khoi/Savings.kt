package vn.qltc.sokysu.khoi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.Saving
import vn.qltc.sokysu.data.SavingStatus
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.moveSaving
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.saveSaving
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfConfirm
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfFooter
import vn.qltc.sokysu.khoi.ef.EfGauge
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIconButton
import vn.qltc.sokysu.khoi.ef.EfIconTone
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTabs
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.rememberRolling
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.formWork

internal fun LazyListScope.savingsSection(savings: List<Saving>, today: LocalDate, s: AppStrings, edit: (Saving?) -> Unit, move: (Saving) -> Unit) {
    item("savings-title") {
        EfSection(s.pick("Để dành", "Savings"), count = savings.size.takeIf { it > 0 }?.toString())
        if (savings.isEmpty()) Quietly(s.pick("Để dành cho một chuyến đi, một món đồ hay quỹ dự phòng. Sổ tính giúp mỗi tháng cần bao nhiêu.",
            "Put money aside for a trip, a purchase or a rainy day. The ledger works out what it takes each month."))
    }
    items(savings, key = { "saving-" + it.id }) { saving ->
        val status = SavingStatus(saving, today)
        val percent = "${(status.progress * 100).toInt()}%"
        val rolling = rememberRolling("saving-${saving.id}", saving.saved)
        Column(Modifier.padding(vertical = 10.dp), Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(saving.name, Modifier.weight(1f), style = EfType.heading)
                Text(percent, style = EfType.heading)
            }
            EfGauge(status.progress, percent, rolling = rolling, whole = saving.target)
            Text("${moneyText(rolling.rounded(), saving.currency)} / ${moneyText(saving.target, saving.currency)}", style = EfType.uiStrong)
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
    val today by model.today.collectAsStateWithLifecycle()
    val work = formWork()
    var name by rememberSaveable { mutableStateOf(saving?.name.orEmpty()) }
    var unit by rememberSaveable { mutableStateOf(saving?.currency ?: currency) }
    var target by rememberSaveable { mutableStateOf(saving?.let { wholeAmount(it.target, it.currency) }.orEmpty()) }
    /** The amount already set is replaced by the next digit instead of growing by it. */
    var replace by rememberSaveable { mutableStateOf(saving != null) }
    var due by rememberSaveable { mutableStateOf(saving?.due.orEmpty()) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val leave = { if (!work.busy) close() }
    val priced = target.any { it in '1'..'9' }
    Overlay(leave) {
        EfHeader(s.pick("Mục tiêu để dành", "Savings goal"), leading = { EfHeaderButton(EfIcons.Close, s.close, leave) }, below = 0.dp)
        UnderHero(132.dp, Modifier.weight(1f), most = 300.dp, hero = {
            BoxWithConstraints(Modifier.padding(horizontal = EfSpace.gutter), propagateMinConstraints = true) {
                val above = if (maxHeight < 160.dp) 12.dp else 24.dp
                val digits = ((maxHeight - above - 63.dp) / .8f).coerceIn(48.dp, 92.dp)
                val picture = minOf(128.dp, maxHeight - 12.dp)
                SlabHero(
                    0.dp, .76f, .54f, at = DpOffset(24.dp, above), startWidth = .62f,
                    end = { Icon(EfIcons.Coins, null, Modifier.padding(end = 4.dp).size(picture), EfFill.ink) },
                    foot = {
                        // Changing the unit of money already put aside would change its worth.
                        if (saving != null) FootButton(s.pick("Xóa mục tiêu", "Delete goal")) { confirm = true }
                        else FootButton(s.pick("Loại tiền", "Currency"), unit, s.pick("Đổi loại tiền, đang là $unit", "Change currency, now $unit")) { choosing = true }
                    },
                ) {
                    EfNumber(
                        typedText(target, unit), s.pick("CẦN ĐỂ DÀNH", "TO PUT ASIDE"), size = digits,
                        ink = if (target.isEmpty()) Ef.colors.textMuted else Color.Unspecified,
                    )
                }
            }
        }) {
            Column(Modifier.padding(horizontal = EfSpace.gutter).padding(top = 14.dp), Arrangement.spacedBy(EfSpace.bars)) {
                MerchantField(name, s.pick("Để dành cho", "Saving for"), EfIcons.Star, needed = true) { name = it }
                EfBar(
                    s.pick("Đến ngày", "By"), icon = EfIcons.Calendar, note = s.pick("Không bắt buộc", "Optional").takeIf { due.isEmpty() },
                    amount = due.takeIf(String::isNotEmpty)?.let(::displayDate), tail = EfIcons.CaretDown.takeIf { due.isEmpty() }, role = Role.DropdownList, onClick = { picking = true },
                    control = if (due.isEmpty()) null else ({ EfIconButton(EfIcons.Close, s.pick("Bỏ ngày", "Clear the date"), { due = "" }, tone = EfIconTone.Ghost, size = EfSize.Small) }),
                )
                if (priced && due.isNotEmpty()) SavingStatus(Saving(name = name, currency = unit, target = parseMoney(target.trimEnd(','), unit), saved = saving?.saved ?: 0, due = due), today).monthly?.let {
                    val text = moneyText(it, unit)
                    Quietly(s.pick("Mỗi tháng để dành $text là kịp.", "$text a month makes it in time."), Modifier.padding(top = 8.dp))
                }
            }
        }
        FormError(work, Modifier.padding(horizontal = EfSpace.gutter).padding(top = 8.dp))
        Box(Modifier.behindKeyboard().padding(horizontal = EfSpace.gutter, vertical = 12.dp)) {
            Keypad(unit) { key ->
                target = typeAmount(if (replace && key != BACKSPACE) "" else target, key, unit)
                replace = false
            }
        }
        EfFooter {
            EfButton(if (priced) s.pick("Lưu mục tiêu", "Save goal") else s.pick("Nhập số tiền", "Enter an amount"), {
                work.submit {
                    val value = (saving ?: Saving(id = work.id, name = name, currency = unit, target = 0)).copy(name = name, target = parseMoney(target.trimEnd(','), unit), due = due)
                    model.edit { saveSaving(value) }
                    close()
                }
            }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, enabled = priced, busy = work.busy)
        }
    }
    if (choosing) CurrencySheet(unit, currencyChoices(listOf(currency)), { choosing = false }) {
        if (it != unit) { unit = it; target = "" }
        choosing = false
    }
    if (picking) {
        val from = if (due.isBlank()) today.plusMonths(6) else LocalDate.parse(due)
        PickDate(from, maxOf(today.plusYears(100), from), { picking = false }) { due = it.toString(); picking = false }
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
    EfSheet(saving.name, { if (!work.busy) close() }) {
        EfTabs(listOf(s.pick("Thêm vào", "Add"), s.pick("Rút ra", "Take out")), if (out) 1 else 0, { out = it == 1 }, Modifier.pullUp(18.dp))
        TypedAmount(s.pick("Đang có ", "There is ") + moneyText(saving.saved, saving.currency), amount, saving.currency, s.amountField)
        Quietly(s.pick("Đây là tiền của bạn chuyển chỗ, nên không tính vào chi tiêu hay tiền vào.",
            "This is your own money moving, so it counts as neither spending nor income."))
        FormError(work, Modifier.padding(top = 10.dp))
        Box(Modifier.padding(top = 12.dp)) { Keypad(saving.currency) { amount = typeAmount(amount, it, saving.currency) } }
        EfButton(s.saveEntry, {
            work.submit {
                val value = parseMoney(amount.trimEnd(','), saving.currency)
                require(value > 0) { "Số tiền phải lớn hơn 0" }
                model.edit { moveSaving(saving.id, if (out) -value else value) }
                close()
            }
        }, Modifier.fillMaxWidth().padding(top = 12.dp), EfIcons.Check, size = EfSize.Large, enabled = amount.any { it in '1'..'9' }, busy = work.busy)
    }
}

/** What is known, and below it the amount being typed: the head of every sheet that moves money. */
@Composable
internal fun TypedAmount(known: String, amount: String, currency: String, label: String) = Column(
    Modifier.fillMaxWidth().heightIn(min = 140.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    Text(known, color = Ef.colors.textMuted, style = EfType.ui.tabular(), textAlign = TextAlign.Center)
    TypedFigure(amount, currency, label.uppercase(), 72.dp)
}
