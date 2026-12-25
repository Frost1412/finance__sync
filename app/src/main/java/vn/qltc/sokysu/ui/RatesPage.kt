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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.time.LocalDate
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.RateSync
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
    val others = (listOf("EUR", "VND") + view.currencies + (view.otherBudgets + view.categoryBudgets).map { it.goal.currency } +
        view.exchange.rates.flatMap { listOf(it.currency, it.against) }).distinct() - view.currency
    LedgerPanel(Modifier.metaphorEntrance("set-currencies", delayMs = 50), accent = Jade) {
        Headline(s.pick("Tiền tệ và tỷ giá", "Currencies and rates"), size = 22)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.pick("Báo cáo tính bằng", "Reports are written in"), Modifier.weight(1f), color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            CurrencyMenu(view.currency, currencyChoices(view.currencies), report)
        }
        others.forEach { RateRow(it, view.exchange, rate) }
        AutoRates()
    }
}

@Composable
private fun AutoRates() {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var auto by remember { mutableStateOf(RateSync.enabled(context)) }
    Caption(s.pick("TỰ CẬP NHẬT TỶ GIÁ", "UPDATE RATES AUTOMATICALLY"), Antique)
    Segments(listOf(false to s.pick("Tắt", "Off"), true to s.pick("Bật", "On")), auto) {
        RateSync.enable(context, it)
        auto = it
        // Outlives a missing connection: the nightly run tries again.
        if (it) scope.launch { RateSync.refreshIfStale(context.applicationContext) }
    }
    Quiet(if (auto) s.pick(
        "Mọi loại tiền đang dùng được lấy tỷ giá tham khảo mỗi ngày khoảng 03:30 và khi mở app nếu đã cũ. Tỷ giá bạn nhập tay luôn được giữ nguyên; muốn tự động lại thì bấm Lấy tỷ giá tham khảo rồi lưu.",
        "Every currency in use gets a reference rate daily around 03:30 and when the app opens with an old one. A rate entered by hand always stays; to go back to automatic, fetch the live rate and save it.",
    ) else s.pick("App không tự lấy tỷ giá nữa. Các tỷ giá đang có vẫn được dùng.", "The app no longer fetches rates by itself. The ones you have stay in use."))
}

@Composable
fun RateRow(currency: String, exchange: Exchange, edit: (String) -> Unit) {
    val s = LocalStrings.current
    val quote = exchange.quote(currency, exchange.report)
    DataRow(currency, quote?.let { "${it.text} · ${rateAge(it, s)}" } ?: s.pick("Chưa có tỷ giá", "No rate yet"),
        if (quote == null) s.pick("Nhập", "Enter") else s.pick("Sửa", "Edit")) { edit(currency) }
}

fun rateAge(quote: Quote, s: AppStrings): String = displayDate(quote.date).let {
    if (quote.manual) s.pick("nhập tay ngày $it", "entered by hand on $it") else s.pick("tham khảo, lấy ngày $it", "reference rate of $it")
} +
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
    /** The figure as it came from the internet. Typing anything else makes the rate the user's own. */
    var live by rememberSaveable { mutableStateOf(if (typed?.manual == false) text else "") }
    val draft = rateValue(text)?.let { rateOf(one, other, it, foreign, today).copy(manual = text != live) }

    fun fetchLiveRate() {
        if (fetching) return
        fetching = true
        fetchNote = ""
        scope.launch {
            runCatching {
                RateSync.fetchRate(one, other)
            }.onSuccess { fetched ->
                text = typedRate(fetched)
                live = text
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
                live = ""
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
            Quiet(s.pick("Tỷ giá này dùng cho mọi khoản $foreign, kể cả khoản cũ. Số tiền gốc và số đã trừ vào thẻ không đổi.",
                "This rate applies to every $foreign entry, old ones included. Original amounts and what your cards were charged stay as they are."))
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
