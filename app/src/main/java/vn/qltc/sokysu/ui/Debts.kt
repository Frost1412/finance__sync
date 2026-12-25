package vn.qltc.sokysu.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.Debt
import vn.qltc.sokysu.data.Owed
import vn.qltc.sokysu.data.amountsText
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.owed
import vn.qltc.sokysu.data.parseMoney
import vn.qltc.sokysu.data.typeAmount
import vn.qltc.sokysu.data.typedAmount
import vn.qltc.sokysu.data.validDebts

fun owedText(people: List<Owed>): String = amountsText(people.groupBy(Owed::currency).mapValues { (_, rows) -> rows.sumOf(Owed::left) })

@Composable
fun DebtsScreen(state: Snapshot, receive: (Owed) -> Unit, open: (String) -> Unit, back: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val s = LocalStrings.current
    PageHead(s.pick("Ai còn nợ mình", "Who owes me"), back)
    PageList { debts(state, s, receive, open) }
}

private fun LazyListScope.debts(state: Snapshot, s: AppStrings, receive: (Owed) -> Unit, open: (String) -> Unit) {
    val people = owed(state.debts, state.entries)
    val names = state.entries.associate { it.id to it.merchant }
    if (people.isEmpty()) item("none") {
        LedgerPanel(accent = Jade) {
            Quiet(s.pick("Không ai đang nợ bạn. Khi chia hóa đơn, ghi tên từng người để theo dõi ở đây.",
                "Nobody owes you anything. Name the people when you split a bill to follow it here."))
        }
    } else item("total") {
        LedgerPanel(accent = Jade) {
            Caption(s.pick("CÒN PHẢI NHẬN", "STILL TO COME"), JadeBright)
            Figure(owedText(people), size = 30)
        }
    }
    items(people, key = { "owed-${it.person}-${it.currency}" }) { who ->
        LedgerPanel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Headline(who.person, Modifier.weight(1f), size = 21)
                Text(moneyText(who.left, who.currency), color = AntiqueBright, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            who.rows.forEach { row -> DataRow(names[row.entryId].orEmpty(), displayDate(row.date) + partly(row, s), moneyText(row.left, row.currency)) { open(row.entryId) } }
            Action(s.pick("Đã trả lại", "Paid back"), Modifier.fillMaxWidth(), primary = false) { receive(who) }
        }
    }
    val settled = validDebts(state.debts, state.entries).filter { it.left == 0L }.sortedByDescending(Debt::paidOn).take(20)
    if (settled.isNotEmpty()) item("settled") {
        LedgerPanel {
            Headline(s.pick("Đã trả xong", "Settled"), size = 20)
            settled.forEach { row ->
                DataRow("${row.person} · ${names[row.entryId].orEmpty()}", s.pick("trả ngày ", "paid on ") + displayDate(row.paidOn), moneyText(row.amount, row.currency)) { open(row.entryId) }
            }
        }
    }
    item("note") {
        Quiet(s.pick("Tiền được trả lại không tính là tiền vào, vì chi tiêu của bạn vốn chỉ tính phần mình. Danh sách này chỉ lưu trên máy.",
            "Money paid back is not income, because only your own share was ever counted. This list stays on this device."))
    }
}

private fun partly(row: Debt, s: AppStrings) =
    if (row.paid == 0L) "" else s.pick(" · đã trả ${moneyText(row.paid, row.currency)} trên ${moneyText(row.amount, row.currency)}", " · ${moneyText(row.paid, row.currency)} of ${moneyText(row.amount, row.currency)} paid")

@Composable
fun ReceiveForm(model: LedgerModel, who: Owed, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    var amount by rememberSaveable { mutableStateOf(typedAmount(who.left, who.currency)) }
    /** The whole debt is offered; the first digit replaces it instead of growing it. */
    var replace by rememberSaveable { mutableStateOf(true) }
    Form(who.person, work, close, foot = {
        Keypad(who.currency) { key ->
            amount = typeAmount(if (replace && key != BACKSPACE) "" else amount, key, who.currency)
            replace = false
        }
        BigAction(s.pick("Ghi nhận", "Record"), enabled = amount.any { it in '1'..'9' } && !work.busy) {
            work.submit {
                val value = parseMoney(amount.trimEnd(','), who.currency)
                model.edit { receive(who.person, who.currency, value) }
                close()
            }
        }
    }) {
        Quiet(moneyText(who.left, who.currency).let { s.pick("Còn nợ $it", "Still owes $it") }, Modifier.align(Alignment.CenterHorizontally))
        AmountLine(amount, who.currency)
        Quiet(s.pick("Trả một phần thì sửa số ở trên, khoản cũ nhất được trừ trước.", "For a part of it change the amount above; the oldest bill is settled first."))
    }
}
