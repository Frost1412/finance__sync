package vn.qltc.sokysu.khoi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.Debt
import vn.qltc.sokysu.data.Owed
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.owed
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.validDebts
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfEmpty
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.efSlab
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.formWork

@Composable
fun DebtsScreen(state: Snapshot, receive: (Owed) -> Unit, open: (String) -> Unit, back: () -> Unit) {
    val s = LocalStrings.current
    val people = remember(state.debts, state.entries) { owed(state.debts, state.entries) }
    val settled = remember(state.debts, state.entries) {
        validDebts(state.debts, state.entries).filter { it.left == 0L }.sortedByDescending(Debt::paidOn).take(20)
    }
    val names = remember(state.entries) { state.entries.associate { it.id to it.merchant } }
    val line = Modifier.padding(horizontal = EfSpace.gutter)
    val today = remember { LocalDate.now() }
    val room = rememberBarRoom()
    Column(Modifier.fillMaxSize()) {
        EfHeader(s.pick("Ai còn nợ mình", "Who owes me"), leading = { EfHeaderButton(EfIcons.ArrowLeft, s.back, back) })
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            item("summary") {
                if (people.isEmpty()) EfEmpty(
                    s.pick("Không ai đang nợ bạn. Khi chia hóa đơn, ghi tên từng người để theo dõi ở đây.",
                        "Nobody owes you anything. Name the people when you split a bill to follow it here."), line, icon = EfIcons.Split,
                ) else Column(Modifier.fillMaxWidth().efSlab(.95f, .8f, mirrored = true).padding(horizontal = 24.dp, vertical = 30.dp)) {
                    people.groupBy(Owed::currency).entries.forEachIndexed { index, (currency, rows) ->
                        EfNumber(
                            moneyText(rows.sumOf(Owed::left), currency),
                            s.pick("CÒN PHẢI NHẬN", "STILL TO COME").takeIf { index == 0 },
                            Modifier.fillMaxWidth(.82f), size = 72.dp, tone = EfNumberTone.OnSlab,
                        )
                    }
                }
            }
            people.forEach { who ->
                item("who-${who.person}-${who.currency}") {
                    EfSection(who.person, line, count = moneyText(who.left, who.currency).takeIf { people.size > 1 },
                        action = s.pick("Đã trả lại", "Paid back"), actionIcon = EfIcons.Check, onAction = { receive(who) })
                }
                items(who.rows, key = Debt::id) { row ->
                    Column(line) {
                        val name = names[row.entryId].orEmpty()
                        val left = moneyText(row.left, row.currency)
                        EfBar(name, icon = EfIcons.Bill, note = dayStamp(LocalDate.parse(row.date), today).takeIf { room.forNote(name, it, left, keep = 110.dp) }, amount = left,
                            tail = EfIcons.ChevronRight, progress = (row.paid.toFloat() / row.amount).takeIf { row.paid > 0 }, onClick = { open(row.entryId) })
                        if (row.paid > 0) Quietly(s.pick("Đã trả ${moneyText(row.paid, row.currency)} trên ${moneyText(row.amount, row.currency)}",
                            "${moneyText(row.paid, row.currency)} of ${moneyText(row.amount, row.currency)} paid"), Modifier.padding(top = EfSpace.x1, bottom = EfSpace.x1))
                    }
                }
            }
            if (settled.isNotEmpty()) item("settled") { EfSection(s.pick("Đã trả xong", "Settled"), line) }
            items(settled, key = Debt::id) { row ->
                val name = "${row.person} · ${names[row.entryId].orEmpty()}"
                val amount = moneyText(row.amount, row.currency)
                EfBar(name, line, EfIcons.CheckCircle, note = dayStamp(LocalDate.parse(row.paidOn), today).takeIf { room.forNote(name, it, amount, keep = 140.dp) },
                    amount = amount, muted = true, onClick = { open(row.entryId) })
            }
            item("note") {
                Text(s.pick("Tiền được trả lại không tính là tiền vào, vì chi tiêu của bạn vốn chỉ tính phần mình. Danh sách này chỉ lưu trên máy.",
                    "Money paid back is not income, because only your own share was ever counted. This list stays on this device."),
                    line.padding(top = EfSpace.x3), color = Ef.colors.textMuted, style = EfType.ui)
            }
        }
    }
}

@Composable
fun ReceiveForm(model: LedgerModel, who: Owed, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var amount by rememberSaveable { mutableStateOf(typedAmount(who.left, who.currency)) }
    /** The whole debt is offered; the first digit replaces it instead of growing it. */
    var replace by rememberSaveable { mutableStateOf(true) }
    EfSheet(who.person, { if (!work.busy) close() }) {
        TypedAmount(moneyText(who.left, who.currency).let { s.pick("Còn nợ $it", "Still owes $it") }, amount, who.currency, s.pick("Số tiền đã nhận", "Amount received"))
        Quietly(s.pick("Trả một phần thì sửa số ở trên, khoản cũ nhất được trừ trước.", "For a part of it change the amount above; the oldest bill is settled first."))
        FormError(work, Modifier.padding(top = 10.dp))
        Box(Modifier.padding(top = 12.dp)) {
            Keypad(who.currency) { key ->
                amount = typeAmount(if (replace && key != BACKSPACE) "" else amount, key, who.currency)
                replace = false
            }
        }
        EfButton(s.pick("Ghi nhận", "Record"), {
            work.submit {
                val value = parseMoney(amount.trimEnd(','), who.currency)
                model.edit { receive(who.person, who.currency, value) }
                close()
            }
        }, Modifier.fillMaxWidth().padding(top = 12.dp), EfIcons.Check, size = EfSize.Large, enabled = amount.any { it in '1'..'9' }, busy = work.busy)
    }
}
