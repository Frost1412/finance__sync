package vn.qltc.sokysu.khoi

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import vn.qltc.sokysu.RateSync
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.khoi.ef.EfSwitchBar
import vn.qltc.sokysu.khoi.ef.EfTone
import java.math.BigDecimal
import java.time.LocalDate
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.rateOf
import vn.qltc.sokysu.data.rateValue
import vn.qltc.sokysu.data.removeRate
import vn.qltc.sokysu.data.saveRate
import vn.qltc.sokysu.data.typeRate
import vn.qltc.sokysu.data.typedRate
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSize
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.efBleed
import vn.qltc.sokysu.khoi.ef.efCategoryIcon
import vn.qltc.sokysu.khoi.ef.efFocusRing
import vn.qltc.sokysu.khoi.ef.efSlab
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.formWork
import vn.qltc.sokysu.ui.rateAge

@Composable
internal fun AutoRates() {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var auto by remember { mutableStateOf(RateSync.enabled(context)) }
    EfSwitchBar(s.pick("Tự cập nhật tỷ giá", "Update rates automatically"), auto, {
        RateSync.enable(context, it)
        auto = it
        // Outlives a missing connection: the nightly run tries again.
        if (it) scope.launch { RateSync.refreshIfStale(context.applicationContext) }
    }, Modifier.padding(top = 12.dp))
    Text(if (auto) s.pick(
        "Mọi loại tiền đang dùng được lấy tỷ giá tham khảo mỗi ngày khoảng 03:30 và khi mở app nếu đã cũ. Tỷ giá bạn nhập tay luôn được giữ nguyên; muốn tự động lại thì bấm Lấy tỷ giá tham khảo rồi lưu.",
        "Every currency in use gets a reference rate daily around 03:30 and when the app opens with an old one. A rate entered by hand always stays; to go back to automatic, fetch the live rate and save it.",
    ) else s.pick("App không tự lấy tỷ giá nữa. Các tỷ giá đang có vẫn được dùng.", "The app no longer fetches rates by itself. The ones you have stay in use."), Modifier.padding(top = 8.dp), color = Ef.colors.textMuted, style = EfType.ui)
}

/** What one currency is worth in the report currency. A missing rate stands out, because totals leave that currency aside. */
@Composable
fun RateRow(currency: String, exchange: Exchange, edit: (String) -> Unit) {
    val s = LocalStrings.current
    val quote = exchange.quote(currency, exchange.report)
    EfBar(
        quote?.text ?: s.pick("Chưa có tỷ giá", "No rate yet"), lead = currency, selected = quote == null, tail = EfIcons.ChevronRight,
        note = when {
            quote == null -> s.pick("Nhập", "Enter")
            quote.via.isNotEmpty() -> quote.via.joinToString().let { s.pick("qua $it", "via $it") }
            else -> dayStamp(LocalDate.parse(quote.date), LocalDate.now())
        },
        onClick = { edit(currency) },
    )
}

/** One equation to complete, "1 EUR = 27.500 ₫", checked against a purchase the user remembers. */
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
        val from = one
        val to = other
        scope.launch {
            runCatching {
                RateSync.fetchRate(from, to)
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
    FullPage(
        s.pick("Tỷ giá $foreign", "$foreign rate"), work, close,
        actions = {
            if (typed != null) DropRate { work.submit { model.edit { removeRate(foreign, report) }; close() } }
        },
        keys = {
            Box(Modifier.padding(horizontal = EfSpace.gutter).padding(bottom = 12.dp)) {
                Keypad(other, corner = NumberStyle.current.decimal.toString()) { key ->
                    if (fetching) return@Keypad
                    fetchNote = ""
                    text = typeRate(if (replace && key != BACKSPACE) "" else text, if (key == ".") "," else key)
                    replace = false
                }
            }
        },
        footer = {
            EfButton(
                if (draft != null) s.pick("Lưu tỷ giá", "Save rate") else s.pick("Nhập tỷ giá", "Enter a rate"),
                { work.submit { draft?.let { model.edit { saveRate(it) } }; close() } },
                Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, enabled = draft != null && !fetching, busy = work.busy,
            )
        },
    ) {
        Equation(one, other, text) {
            if (fetching) return@Equation
            live = ""
            fetchNote = ""
            turned = !turned
            text = ""
            replace = false
        }
        EfButton(
            if (fetching) s.pick("Đang lấy...", "Fetching...") else s.pick("Lấy tỷ giá tham khảo", "Fetch live rate"),
            ::fetchLiveRate, Modifier.fillMaxWidth().padding(top = 8.dp), EfIcons.Refresh, EfTone.Secondary, busy = fetching,
        )
        if (fetchNote.isNotBlank()) Text(fetchNote, Modifier.padding(top = 8.dp), style = EfType.ui)
        val worth = if (recent == null || draft == null) null else Exchange(listOf(draft)).quote(foreign, report)?.convert(recent.amount)
        if (recent != null && worth != null) {
            EfSection(s.pick("Thử với khoản gần nhất", "Try it on your latest entry"))
            EfBar(recent.merchant, icon = efCategoryIcon(recent.category), note = moneyText(recent.amount, foreign), amount = APPROX + moneyText(worth, report))
        }
        val quiet = Ef.colors.textMuted
        if (known != null) Text("${known.text} · ${rateAge(known, s)}", Modifier.padding(top = 10.dp), color = quiet, style = EfType.ui)
        Text(
            s.pick("Tỷ giá này dùng cho mọi khoản $foreign, kể cả khoản cũ. Số tiền gốc và số đã trừ vào thẻ không đổi.",
                "This rate applies to every $foreign entry, old ones included. Original amounts and what your cards were charged stay as they are."),
            Modifier.padding(top = 10.dp), color = quiet, style = EfType.ui,
        )
    }
}

/** The fixed "1" stands on yellow, the side to type on the page. */
@Composable
private fun Equation(one: String, other: String, text: String, turn: () -> Unit) {
    val s = LocalStrings.current
    val height = if (LocalConfiguration.current.screenHeightDp < 780) 200.dp else 248.dp
    BoxWithConstraints(Modifier.efBleed().fillMaxWidth().heightIn(min = height).efSlab(.48f, .09f, mirrored = true)) {
        EfNumber("1", one, Modifier.padding(start = 30.dp, top = 14.dp), 88.dp, EfNumberTone.OnSlab)
        Spacer(Modifier.padding(start = 98.dp, top = 36.dp).size(24.dp, 22.dp).drawBehind {
            val bar = Size(size.width, 7.dp.toPx())
            drawRect(EfFill.ink, size = bar)
            drawRect(EfFill.ink, Offset(0f, size.height - bar.height), bar)
        })
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val label = s.pick("Đổi chiều: 1 $other bằng bao nhiêu $one", "Turn around: what 1 $other is in $one")
        Row(
            Modifier.align(Alignment.TopEnd).padding(end = 8.dp).heightIn(min = 48.dp).clickable(source, null, role = Role.Button, onClick = turn)
                .clearAndSetSemantics { contentDescription = label }.efFocusRing(source, inside = true).padding(horizontal = 8.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            val ink = if (pressed) Ef.colors.textMuted else Ef.colors.text
            Icon(EfIcons.Transfer, null, Modifier.size(20.dp), ink)
            Text(s.pick("Đổi chiều", "Turn around"), color = ink, style = EfType.ui, maxLines = 1)
        }
        // The digits start where the slab has already ended; its edge runs from 48% down to 9%.
        val top = (height - 108.dp) / height
        TypedFigure(
            text, other, other, 80.dp,
            Modifier.align(Alignment.BottomEnd).padding(top = 92.dp, end = 24.dp, bottom = 18.dp).widthIn(max = maxWidth * (1 - .48f + .39f * top) - 28.dp),
        )
    }
}

@Composable
private fun DropRate(onClick: () -> Unit) {
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier.heightIn(min = 48.dp).clickable(source, null, role = Role.Button, onClick = onClick).efFocusRing(source, inside = true).padding(horizontal = 6.dp),
        Alignment.Center,
    ) { Text(s.pick("Bỏ tỷ giá", "Remove"), color = if (pressed) Ef.colors.text else Ef.colors.dangerText, style = EfType.uiStrong, maxLines = 1) }
}
