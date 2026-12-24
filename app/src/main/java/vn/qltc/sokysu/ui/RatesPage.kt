package vn.qltc.sokysu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URI
import java.time.LocalDate
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Quote
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.rateOf
import vn.qltc.sokysu.data.rateValue
import vn.qltc.sokysu.data.removeRate
import vn.qltc.sokysu.data.saveRate
import vn.qltc.sokysu.data.typeRate
import vn.qltc.sokysu.data.typedRate

/** The settings block: what reports are written in, and what every other currency is worth in it. */
fun LazyListScope.currencySettings(view: Overview, s: AppStrings, report: (String) -> Unit, rate: (String) -> Unit) = item("currencies") {
    val others = (view.currencies + (view.otherBudgets + view.categoryBudgets).map { it.goal.currency } +
        view.exchange.rates.flatMap { listOf(it.currency, it.against) }).distinct() - view.currency
    LedgerPanel(Modifier.metaphorEntrance("set-currencies", delayMs = 50), accent = Jade) {
        Headline(s.pick("Tiền tệ và tỷ giá", "Currencies and rates"), size = 22)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.pick("Báo cáo tính bằng", "Reports are written in"), Modifier.weight(1f), color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            CurrencyMenu(view.currency, currencyChoices(view.currencies), report)
        }
        if (others.isEmpty()) Quiet(s.pick("Sổ đang chỉ có một loại tiền. Khi ghi thêm loại khác, tỷ giá của nó nằm ở đây.",
            "The ledger holds one currency. Once you log another, its rate goes here."))
        others.forEach { RateRow(it, view.exchange, rate) }
        if (others.isNotEmpty()) Quiet(s.pick("Mỗi loại tiền có một tỷ giá do bạn nhập, dùng cho mọi ngày và chỉ lưu trên máy này.",
            "Each currency has one rate, entered by you. It applies to every day and stays on this device."))
    }
}

@Composable
fun RateRow(currency: String, exchange: Exchange, edit: (String) -> Unit) {
    val s = LocalStrings.current
    val quote = exchange.quote(currency, exchange.report)
    DataRow(currency, quote?.let { "${it.text} · ${rateAge(it, s)}" } ?: s.pick("Chưa có tỷ giá", "No rate yet"),
        if (quote == null) s.pick("Nhập", "Enter") else s.pick("Sửa", "Edit")) { edit(currency) }
}

fun rateAge(quote: Quote, s: AppStrings): String = displayDate(quote.date).let { s.pick("nhập ngày $it", "entered $it") } +
    if (quote.via.isEmpty()) "" else quote.via.joinToString().let { s.pick(", tính qua $it", ", worked out through $it") }

/** One sentence to complete, "1 EUR = 27.500 ₫", checked against a purchase the user remembers. */
@Composable
fun RateForm(model: LedgerModel, view: Overview, foreign: String, recent: Entry?, today: LocalDate, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    val report = view.currency
    val known = remember { view.exchange.quote(foreign, report) }
    val typed = known?.takeIf { it.via.isEmpty() }
    // Currencies without small coins are the ones worth little, so the other side is the natural "1".
    var turned by rememberSaveable {
        mutableStateOf(typed?.let { it.per.compareTo(BigDecimal.ONE) != 0 } ?: (fractionDigits(foreign) < fractionDigits(report)))
    }
    var text by rememberSaveable { mutableStateOf(typed?.let { typedRate(if (turned) it.per else it.times) }.orEmpty()) }
    /** A saved rate is replaced by the next digit instead of growing by it. */
    var replace by rememberSaveable { mutableStateOf(typed != null) }
    var fetching by remember { mutableStateOf(false) }
    var fetchNote by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val one = if (turned) report else foreign
    val other = if (turned) foreign else report
    val draft = rateValue(text)?.let { rateOf(one, other, it, foreign, today) }

    fun fetchLiveRate() {
        if (fetching) return
        fetching = true
        fetchNote = ""
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val endpoint = URI("https://open.er-api.com/v6/latest/${one.uppercase()}").toURL()
                    val conn = (endpoint.openConnection() as HttpsURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                        instanceFollowRedirects = false
                    }
                    try {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        check(json.optString("result") == "success") { "bad-response" }
                        val value = json.getJSONObject("rates").getDouble(other.uppercase())
                        check(value > 0.0 && value.isFinite()) { "bad-rate" }
                        BigDecimal.valueOf(value).setScale(if (value >= 100) 2 else 4, RoundingMode.HALF_UP)
                    } finally {
                        conn.disconnect()
                    }
                }
            }.onSuccess { fetched ->
                text = typedRate(fetched)
                replace = false
                fetchNote = s.pick("Đã lấy tỷ giá tham khảo. Bấm Lưu để áp dụng.", "Fetched live reference rate. Tap Save to apply.")
            }.onFailure {
                fetchNote = s.pick("Không lấy được tỷ giá trực tuyến. Hãy nhập tay.", "Could not fetch live rate. Enter it manually.")
            }
            fetching = false
        }
    }
    Overlay({ if (!work.busy) close() }) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction("close", s.close) { if (!work.busy) close() }
            Text(s.pick("Tỷ giá $foreign", "$foreign rate"), Modifier.weight(1f).padding(start = 6.dp), color = Paper,
                fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (typed != null) Link(s.pick("Bỏ tỷ giá", "Remove"), { work.submit { model.edit { removeRate(foreign, report) }; close() } }, color = Rose)
        }
        Headline("1 $one =", Modifier.align(Alignment.CenterHorizontally), size = 26, color = AntiqueBright)
        AmountLine(text, other) {
            IconAction("transfer", s.pick("Đổi chiều: 1 $other bằng bao nhiêu $one", "Turn around: what 1 $other is in $one")) {
                turned = !turned
                text = ""
                replace = false
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action(
                    if (fetching) s.pick("Đang lấy...", "Fetching...") else s.pick("Lấy tỷ giá tham khảo", "Fetch live rate"),
                    primary = false,
                    onClick = ::fetchLiveRate,
                )
            }
            if (fetchNote.isNotBlank()) Quiet(fetchNote)
            val worth = if (recent == null || draft == null) null else Exchange(listOf(draft)).quote(foreign, report)?.convert(recent.amount)
            if (recent != null && worth != null) LedgerPanel(accent = Jade) {
                Quiet(s.pick("Thử với khoản gần nhất: ${recent.merchant}", "Try it on your latest entry: ${recent.merchant}"))
                Figure(moneyText(recent.amount, foreign) + " " + APPROX + moneyText(worth, report), size = 20)
            }
            if (known != null && typed == null) Quiet("${known.text} · ${rateAge(known, s)}")
            Quiet(s.pick("Tỷ giá này dùng cho mọi khoản $foreign, kể cả khoản cũ. Số tiền gốc trong sổ không đổi.",
                "This rate applies to every $foreign entry, old ones included. The amounts in the ledger stay as they are."))
        }
        if (work.error.isNotBlank()) Text(work.error, color = Rose, fontWeight = FontWeight.SemiBold)
        Keypad(other, corner = ",") { key ->
            text = typeRate(if (replace && key != BACKSPACE) "" else text, key)
            replace = false
        }
        BigAction(
            if (draft != null) s.pick("Lưu tỷ giá", "Save rate") else s.pick("Nhập tỷ giá", "Enter a rate"),
            Modifier.padding(vertical = 10.dp), enabled = draft != null && !work.busy,
        ) { work.submit { draft?.let { model.edit { saveRate(it) } }; close() } }
    }
}
