package vn.qltc.sokysu.ui

import android.Manifest
import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.balance
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.needsCard
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.data.spending

/** Narrows the journal; the analysis page opens it with the slice behind a number. */
data class JournalFilter(val query: String = "", val category: String = "", val open: Boolean = false, val from: String = "", val to: String = "") {
    val active get() = this != JournalFilter()

    fun matches(entry: Entry, words: List<String>, cards: List<WalletCard>): Boolean =
        (category.isEmpty() || entry.category == category) &&
            (from.isEmpty() || entry.date >= from) && (to.isEmpty() || entry.date <= to) &&
            (!open || isOpen(entry, cards)) &&
            (words.isEmpty() || searchText("${entry.merchant} ${entry.note} ${entry.category} ${entry.cardName}").let { text -> words.all { it in text } })

    companion object {
        val Saver = listSaver<JournalFilter, Any>(
            { listOf(it.query, it.category, it.open, it.from, it.to) },
            { JournalFilter(it[0] as String, it[1] as String, it[2] as Boolean, it[3] as String, it[4] as String) },
        )
    }
}

private fun isOpen(entry: Entry, cards: List<WalletCard>) =
    entry.active && (needsCard(entry, cards) || entry.effectiveKind == Kind.EXPENSE && entry.category == OTHER)

@Composable
fun JournalPage(
    state: Snapshot, today: LocalDate, date: String?, own: Boolean, filter: JournalFilter, setFilter: (JournalFilter) -> Unit,
    openDay: (String) -> Unit, openEntry: (String) -> Unit, split: (List<String>) -> Unit, add: () -> Unit,
) {
    val all = remember(state.entries, date) { state.entries.filter { !it.deleted && (date == null || it.date == date) } }
    val entries = remember(all, state.cards, filter, date) {
        val words = searchText(filter.query).split(' ').filter(String::isNotBlank)
        if (date != null || !filter.active) all else all.filter { filter.matches(it, words, state.cards) }
    }
    val days = remember(entries) { entries.groupBy(Entry::date) }
    PageList {
        item("title") { Headline(if (date == null) "Nhật ký" else dateHeading(date, today), size = 32) }
        if (date == null && all.isNotEmpty()) item("filter") { JournalFilters(all, state.cards, filter, setFilter) }
        if (entries.isNotEmpty() && (date != null || filter.active)) item("total") {
            LedgerPanel {
                Caption(if (own) "PHẦN MÌNH CHI" else "TỔNG CHI", Antique)
                val totals = spending(entries, own, state.activeEntries)
                if (totals.isEmpty()) Figure("0", size = 28)
                totals.toSortedMap().forEach { (currency, amount) -> Figure(moneyText(amount, currency), size = 28) }
                Quiet("${entries.size} giao dịch")
            }
        }
        if (entries.isEmpty()) item("journal-empty") {
            LedgerPanel {
                Quiet(when {
                    date != null -> "Chưa có giao dịch trong ngày này."
                    filter.active -> "Không có giao dịch nào khớp."
                    else -> "Chưa có giao dịch trong nhật ký."
                })
                if (filter.active && date == null) Action("Bỏ lọc", primary = false) { setFilter(JournalFilter()) }
                else BigAction("Ghi khoản chi", onClick = add)
            }
        } else if (date != null) item("add") { Action("Thêm khoản cho ngày này", primary = false, onClick = add) }
        days.forEach { (day, rows) ->
            val eligible = rows.filter { it.active && it.effectiveKind == Kind.EXPENSE }
            item("day-$day") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (date == null) Link(dateHeading(day, today) + "  ›", { openDay(day) }, Modifier.weight(1f), AntiqueBright)
                        else Caption("CÁC GIAO DỊCH", Antique, Modifier.weight(1f))
                        if (eligible.isNotEmpty() && (date != null || !filter.active)) Link("Chia cả ngày", { split(eligible.map(Entry::id)) })
                    }
                    Rule(Antique.copy(alpha = 0.45f))
                }
            }
            items(rows, key = Entry::id) { TransactionRow(it, state.cards) { openEntry(it.id) } }
        }
    }
}

@Composable
private fun JournalFilters(all: List<Entry>, cards: List<WalletCard>, filter: JournalFilter, change: (JournalFilter) -> Unit) {
    val open = remember(all, cards) { all.count { isOpen(it, cards) } }
    val used = remember(all) { all.groupingBy(Entry::category).eachCount().entries.sortedByDescending { it.value }.map { it.key } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Field("Tìm nơi chi, ghi chú, thẻ", filter.query, { change(filter.copy(query = it)) })
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (filter.active) item("clear") { Pill("✕ Bỏ lọc", false, outlined = true) { change(JournalFilter()) } }
            if (filter.from.isNotEmpty()) item("period") {
                Pill("${displayDate(filter.from).take(5)} – ${displayDate(filter.to).take(5)}", true) { change(filter.copy(from = "", to = "")) }
            }
            if (open > 0 || filter.open) item("open") { Pill("Cần xử lý ($open)", filter.open, outlined = true) { change(filter.copy(open = !filter.open)) } }
            // The chosen one leads, so an active filter is never scrolled out of sight.
            items(used.sortedByDescending { it == filter.category }, key = { it }) { category ->
                Pill(category, filter.category == category, outlined = true) { change(filter.copy(category = if (filter.category == category) "" else category)) }
            }
        }
    }
}

fun LazyListScope.cardsScreen(state: Snapshot, today: LocalDate, add: () -> Unit, open: (String) -> Unit) {
    pageTitle("Ví & thẻ", "PHƯƠNG THỨC THANH TOÁN")
    item {
        Action("Thêm thẻ", onClick = add)
        if (state.cards.isEmpty()) Quiet(
            "Tạo thẻ để tự động nhận diện giao dịch Apple Pay và theo dõi số dư.",
            Modifier.padding(top = 10.dp),
        )
    }
    val unknown = state.activeEntries.count { it.cardId != CASH && resolveCard(it, state.cards) == null }
    if (unknown > 0) item {
        LedgerPanel(accent = Rose) { Quiet("$unknown giao dịch cần gán thẻ. Mở giao dịch trong Nhật ký để gán.") }
    }
    items(state.cards, key = WalletCard::id) { card ->
        CardTile(card, state, today, Modifier.fillMaxWidth()) { open(card.id) }
    }
}

private fun displayBalance(card: WalletCard, state: Snapshot, today: LocalDate): Long {
    val rows = state.entries.filter { resolveCard(it, state.cards)?.id == card.id }
    if (card.prepaid) return balance(card, rows, state.topups)
    val period = YearMonth.from(today).toString()
    return spending(rows.filter { it.date.startsWith(period) }, false)[card.currency] ?: 0
}

fun cardColor(card: WalletCard): Color =
    runCatching { Color(android.graphics.Color.parseColor(card.color)) }.getOrDefault(Jade)

@Composable
private fun CardTile(card: WalletCard, state: Snapshot, today: LocalDate, modifier: Modifier, open: (() -> Unit)? = null) {
    val color = cardColor(card)
    val value = displayBalance(card, state, today)
    val shape = Cut(18f)
    val interactive = if (open == null) Modifier else Modifier.tactileClickable(role = Role.Button, pressedScale = 0.965f, onClick = open)
    Box(
        modifier
            .then(interactive)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(PanelRaised, color.copy(alpha = 0.25f), InkDeep.copy(alpha = 0.96f))
                )
            )
            .border(1.2.dp, color.copy(alpha = 0.72f), shape)
            .hudFiligree(accent = color, bracketLength = 11.dp, inset = 4.dp, cornerCut = 18.dp),
    ) {
        // Collectible Guild/Tarot Card astrolabe rings & diagonal foil sheen
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * 0.89f, size.height * 0.44f)
            listOf(0.34f, 0.48f, 0.62f).forEachIndexed { i, factor ->
                drawCircle(
                    color.copy(alpha = if (i == 1) 0.34f else 0.2f),
                    size.height * factor, center,
                    style = Stroke(if (i == 1) 1.2.dp.toPx() else 0.8.dp.toPx()),
                )
            }
            drawLine(
                color.copy(alpha = 0.36f),
                Offset(size.width * 0.72f, 0f),
                Offset(size.width * 0.9f, size.height),
                1.dp.toPx(),
            )
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Paper.copy(alpha = 0.06f), Color.Transparent),
                    start = Offset(size.width * 0.2f, 0f), end = Offset(size.width * 0.8f, size.height),
                )
            )
        }
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 19.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(26.dp).background(color.copy(alpha = 0.16f), DiamondShape())
                        .border(0.9.dp, color.copy(alpha = 0.7f), DiamondShape()),
                    contentAlignment = Alignment.Center,
                ) { Sigil("cards", color, Modifier.size(13.dp)) }
                Caption(if (card.prepaid) "TRẢ TRƯỚC" else "TRẢ SAU", color)
            }
            Headline(card.name, size = 23)
            Quiet(if (card.prepaid) "Số dư khả dụng" else "Chi ròng tháng này")
            Headline(moneyText(value, card.currency), size = 25)
            if (card.prepaid && card.initial > 0) {
                val progress = (value.toDouble() / card.initial).coerceIn(0.0, 1.0).toFloat()
                SegmentedEnergyBar(
                    progress = progress,
                    color = color,
                    segments = 10,
                    height = 8.dp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.cardDetail(
    state: Snapshot, card: WalletCard, today: LocalDate, edit: () -> Unit,
    fund: (Boolean) -> Unit, open: (String) -> Unit,
) {
    pageTitle(card.name, if (card.prepaid) "THẺ TRẢ TRƯỚC" else "THẺ TRẢ SAU")
    item { CardTile(card, state, today, Modifier.fillMaxWidth()) }
    item {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (card.prepaid) {
                Action("Nạp tiền", onClick = { fund(false) })
                Action("Khớp số dư", primary = false, onClick = { fund(true) })
            }
            Action("Sửa thẻ", primary = false, onClick = edit)
        }
    }
    val rows = state.entries.filter { !it.deleted && resolveCard(it, state.cards)?.id == card.id }
    val transactionIds = state.entries.mapTo(HashSet(), Entry::id)
    val topups = state.topups.filter { it.cardId == card.id && !it.voided && it.id !in transactionIds }
    if (topups.isNotEmpty()) item { Column { Section("Nạp tiền & đối soát") } }
    items(topups, key = { "topup-" + it.id }) {
        LedgerPanel(accent = Jade) {
            Caption(if (it.adjustment) "ĐỐI SOÁT" else "NẠP TIỀN", JadeBright)
            Headline(moneyText(it.amount, it.currency), size = 21)
            Quiet(displayDate(it.date) + if (it.note.isBlank()) "" else " · " + it.note)
        }
    }
    item { Column { Section("Lịch sử thẻ") } }
    if (rows.isEmpty()) item { Quiet("Thẻ này chưa có giao dịch.") }
    items(rows, key = Entry::id) { TransactionRow(it, state.cards, showDate = true) { open(it.id) } }
}

@Composable
fun TransactionRow(entry: Entry, cards: List<WalletCard>, showDate: Boolean = false, open: () -> Unit) {
    val card = resolveCard(entry, cards)
    val color = when {
        card != null -> cardColor(card)
        entry.cardId == CASH || entry.cardName == "Tiền mặt" -> Antique
        else -> Rose
    }
    val name = card?.name ?: if (entry.cardId == CASH || entry.cardName == "Tiền mặt") "Tiền mặt" else "Gán thẻ"
    val icon = if (entry.effectiveKind == Kind.TOPUP) "cards" else categoryIcon(entry.category)
    val shape = Cut(10f)
    // Quest Log / Ledger Entry plate with luminous left accent bar & diamond icon crest
    Row(
        Modifier
            .fillMaxWidth()
            .tactileClickable(role = Role.Button, pressedScale = 0.975f, onClick = open)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(PanelRaised.copy(alpha = 0.9f), Panel)))
            .border(0.9.dp, OutlineInk, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(3.5.dp).height(62.dp).background(
                Brush.verticalGradient(listOf(color, color.copy(alpha = 0.35f)))
            )
        )
        Row(
            Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiamondIconCrest(icon, color, Modifier.size(38.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    entry.merchant, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    (if (showDate) displayDate(entry.date) + " · " else "") + entry.time + " · " + if (entry.effectiveKind == Kind.EXPENSE) entry.category else entry.effectiveKind.title,
                    color = Muted, fontSize = 12.5.sp,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val prefix = when (entry.effectiveKind) {
                    Kind.EXPENSE -> "−"
                    Kind.REFUND, Kind.TOPUP -> "+"
                    Kind.VOID -> ""
                }
                Text(
                    prefix + moneyText(entry.amount, entry.currency),
                    color = when (entry.effectiveKind) {
                        Kind.REFUND, Kind.TOPUP -> JadeBright
                        Kind.VOID -> Muted
                        else -> Paper
                    },
                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                )
                Badge(
                    when {
                        entry.effectiveKind == Kind.VOID -> "Đã hủy"
                        entry.split -> "$name · Đã chia"
                        else -> name
                    },
                    color,
                )
            }
        }
    }
}

fun LazyListScope.settings(
    state: Snapshot, sync: SyncState, connection: Connection?, configure: () -> Unit,
    syncNow: () -> Unit, demo: () -> Unit, exitDemo: () -> Unit, cards: () -> Unit,
) {
    pageTitle("Cài đặt", "TÙY CHỈNH SỔ")
    item("reminder") { ReminderPanel() }
    if (!state.demo) item {
        LedgerPanel(accent = Jade) {
            Headline("Google Sheets", size = 23)
            Quiet(if (connection != null) "Tự gửi sau mỗi lần ghi và tải khoản mới khi mở app." else "Chưa kết nối. Giao dịch được lưu trên thiết bị.")
            if (state.pending > 0) Badge("${state.pending} thay đổi chờ gửi", Antique)
            if (sync.message.isNotBlank()) Quiet(sync.message)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Action(if (connection == null) "Kết nối" else "Sửa kết nối", onClick = configure)
                if (connection != null && !sync.running) Link("Đồng bộ ngay", syncNow)
                if (sync.running) Quiet("Đang đồng bộ…", Modifier.padding(8.dp))
            }
        }
    }
    item {
        LedgerPanel {
            Headline("Phương thức thanh toán", size = 23)
            Quiet("Thẻ trả trước, thẻ trả sau và bí danh Apple Pay.")
            Link("Quản lý thẻ", cards)
        }
    }
    item {
        LedgerPanel(accent = Antique) {
            Headline("Sổ mẫu", size = 23)
            Quiet("Thử ghi giao dịch và chia hóa đơn trong một sổ riêng.")
            Action(if (state.demo) "Thoát sổ mẫu" else "Mở sổ mẫu", onClick = if (state.demo) exitDemo else demo)
        }
    }
    if (!state.demo) {
        item { Column { Section("Nhật ký đồng bộ") } }
        if (state.logs.isEmpty()) item { Quiet("Chưa có lần đồng bộ nào.") }
        items(state.logs, key = { "log-" + it.id }) { log ->
            LedgerPanel(accent = if (log.status == FAILED) Rose else Jade) {
                val time = Instant.ofEpochMilli(log.timestamp).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm"))
                Caption(if (log.direction == "PUSH") "GỬI LÊN SHEETS" else "TẢI TỪ SHEETS", Antique)
                Badge(if (log.status == SYNCED) "Thành công" else "Thất bại", if (log.status == FAILED) Rose else Jade)
                Quiet(listOf(time, log.preview, log.message).filter(String::isNotBlank).joinToString(" · "))
            }
        }
    }
}

@Composable
private fun ReminderPanel() {
    val context = LocalContext.current
    var time by remember { mutableStateOf(Reminder.time(context)) }
    var refused by remember { mutableStateOf(false) }
    fun save(value: LocalTime?) { Reminder.set(context, value); time = value }
    fun choose() {
        val start = time ?: LocalTime.of(21, 0)
        TimePickerDialog(context, { _, hour, minute -> save(LocalTime.of(hour, minute)) }, start.hour, start.minute, true).show()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refused = !granted
        if (granted) choose()
    }
    LedgerPanel(accent = Antique) {
        Headline("Nhắc chốt sổ", size = 23)
        Quiet(when {
            refused -> "Android đang chặn thông báo. Bật lại trong Cài đặt của máy → Ứng dụng → Sổ Ký Sự → Thông báo."
            time == null -> "Một thông báo mỗi tối, bỏ qua nếu bạn đã chốt sổ. Không hiện số tiền trên màn hình khóa."
            else -> "Nhắc khoảng $time mỗi ngày, bỏ qua nếu bạn đã chốt sổ."
        })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(if (time == null) "Bật nhắc" else "Đổi giờ", primary = time == null) {
                if (Reminder.allowed(context)) choose() else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (time != null) Link("Tắt nhắc", { save(null) }, color = Rose)
        }
    }
}
