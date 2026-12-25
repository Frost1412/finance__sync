package vn.qltc.sokysu.khoi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.Debt
import vn.qltc.sokysu.data.Owed
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.fieldAmount
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.owed
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.validDebts
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfEmpty
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfIconButton
import vn.qltc.sokysu.khoi.ef.EfIconTone
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTextField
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
    Column(Modifier.fillMaxSize()) {
        EfHeader(s.pick("Ai còn nợ mình", "Who owes me"), leading = {
            EfIconButton(EfIcons.ArrowLeft, s.back, back, tone = EfIconTone.Secondary, size = EfSize.Small)
        })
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
                    Column(line.padding(top = EfSpace.x3)) {
                        Text(who.person, style = EfType.name)
                        EfSection(moneyText(who.left, who.currency), action = s.pick("Đã trả lại", "Paid back"),
                            onAction = { receive(who) }, above = 0.dp)
                    }
                }
                items(who.rows, key = Debt::id) { row ->
                    val partial = if (row.paid == 0L) "" else moneyText(row.paid, row.currency).let { s.pick(" · đã trả $it", " · $it paid") }
                    DebtLine(row, names[row.entryId].orEmpty(), displayDate(row.date) + partial, row.left, open)
                }
            }
            if (settled.isNotEmpty()) item("settled") { EfSection(s.pick("Đã trả xong", "Settled"), line) }
            items(settled, key = Debt::id) { row ->
                DebtLine(row, "${row.person} · ${names[row.entryId].orEmpty()}",
                    s.pick("trả ngày ", "paid on ") + displayDate(row.paidOn), row.amount, open)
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
private fun DebtLine(row: Debt, title: String, detail: String, amount: Long, open: (String) -> Unit) {
    Column(Modifier.padding(horizontal = EfSpace.gutter), Arrangement.spacedBy(EfSpace.x1)) {
        EfBar(title, icon = EfIcons.Bill, amount = moneyText(amount, row.currency), tail = EfIcons.ChevronRight, onClick = { open(row.entryId) })
        Text(detail, color = Ef.colors.textMuted, style = EfType.ui)
    }
}

@Composable
fun ReceiveForm(model: LedgerModel, who: Owed, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var amount by rememberSaveable { mutableStateOf(fieldAmount(who.left, who.currency)) }
    TaskSheet(who.person, { if (!work.busy) close() }, EfIcons.Coins, foot = {
        EfButton(s.pick("Ghi nhận", "Record"), {
            work.submit {
                val value = parseMoney(amount, who.currency)
                model.edit { receive(who.person, who.currency, value) }
                close()
            }
        }, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, busy = work.busy)
    }) {
        Text(moneyText(who.left, who.currency).let { s.pick("Còn nợ $it. Trả một phần thì sửa số bên dưới, khoản cũ nhất được trừ trước.",
            "Still owes $it. For a part of it change the amount below; the oldest bill is settled first.") }, style = EfType.body)
        EfTextField(amount, { amount = it }, s.pick("Số tiền đã nhận", "Amount received") + " (${who.currency})",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        if (work.error.isNotBlank()) EfAlert(work.error, EfMood.Danger)
    }
}
