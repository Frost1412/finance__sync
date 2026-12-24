package vn.qltc.sokysu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.CASH
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.balance
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.spending
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val chartColors = listOf(Jade, Rose, Antique, Color(0xFFA8A8DD), Color(0xFF8DAABD), Color(0xFFDD9CB6), Muted)

fun LazyListScope.dashboard(
    state: Snapshot, today: LocalDate, own: Boolean, setOwn: (Boolean) -> Unit,
    openToday: () -> Unit, openMonth: () -> Unit, openCard: (String) -> Unit,
    openEntry: (String) -> Unit, add: () -> Unit, demo: () -> Unit,
    allCards: () -> Unit, journal: () -> Unit,
) {
    val active = state.activeEntries
    val monthly = active.filter { it.date.startsWith(YearMonth.from(today).toString()) }
    val daily = active.filter { it.date == today.toString() }
    item("cover") { Cover(today) }
    item("totals") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TotalTile("HÔM NAY", spending(daily, own, active), Modifier.weight(1f), openToday)
                TotalTile("THÁNG NÀY", spending(monthly, own, active), Modifier.weight(1f), openMonth)
            }
            MetricSwitch(own, setOwn)
        }
    }
    if (state.loaded && state.entries.isEmpty() && state.cards.isEmpty()) {
        item("empty") {
            LedgerPanel {
                Headline("Ghi dòng đầu tiên", size = 22)
                Quiet("Thêm một giao dịch để bắt đầu theo dõi chi tiêu.")
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Action("Thêm giao dịch", onClick = add)
                    Link("Xem sổ mẫu", demo)
                }
            }
        }
    }
    if (state.cards.isNotEmpty()) {
        item("cards") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column { Section("Ví & thẻ", "Xem tất cả", allCards) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.cards, key = WalletCard::id) { card ->
                        CardTile(card, state, today, Modifier.fillParentMaxWidth(.73f)) { openCard(card.id) }
                    }
                }
            }
        }
    }
    val chartEntries = monthly.filter { it.effectiveKind == Kind.EXPENSE }
    if (chartEntries.isNotEmpty()) item("chart") { CategoryChart(chartEntries, state.activeEntries, own) }
    item("recent") { Column { Section("Ghi chép gần đây", "Nhật ký", journal) } }
    if (active.isEmpty()) item("no-entries") { Quiet("Giao dịch mới sẽ xuất hiện ở đây.") }
    items(active.take(5), key = { "recent-" + it.id }) { TransactionRow(it, state.cards) { openEntry(it.id) } }
}

@Composable
private fun Cover(today: LocalDate) {
    val shape = Cut(24f)
    Box(
        Modifier.fillMaxWidth().height(222.dp).clip(shape).background(Panel).border(1.dp, OutlineInk, shape)
    ) {
        Image(painterResource(R.drawable.astral_ledger), null, Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.Center)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(
            Ink.copy(alpha = .94f), Ink.copy(alpha = .72f), Ink.copy(alpha = .2f), Color.Transparent,
        ))))
        Box(Modifier.fillMaxSize().padding(8.dp).border(.6.dp, Antique.copy(alpha = .42f), Cut(19f)))
        Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 22.dp)) {
            Caption("NHẬT KÝ TÀI CHÍNH", Antique)
            Headline("Sổ Ký Sự", Modifier.padding(top = 5.dp, bottom = 10.dp), 43)
            Spacer(Modifier.size(36.dp, 2.dp).background(Rose))
            val date = today.format(DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.forLanguageTag("vi-VN")))
            Text(date.replaceFirstChar(Char::titlecase), Modifier.padding(top = 11.dp),
                color = Paper, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun TotalTile(title: String, amounts: Map<String, Long>, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(Cut(13f)).background(Panel).border(1.dp, OutlineInk, Cut(13f))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caption(title, Antique, Modifier.weight(1f))
            Sigil("arrow", Jade, Modifier.size(15.dp))
        }
        Amounts(amounts)
    }
}

@Composable
private fun Amounts(values: Map<String, Long>, size: Int = 25) {
    if (values.isEmpty()) Headline("0", size = size)
    values.toSortedMap().forEach { (currency, amount) ->
        Headline(moneyText(amount, currency), size = size, color = if (amount < 0) Jade else Paper)
    }
}

@Composable
private fun MetricSwitch(own: Boolean, setOwn: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Ink).border(1.dp, OutlineInk, Cut(8f)).padding(4.dp)) {
        listOf(false to "Tổng hóa đơn", true to "Phần mình chi").forEach { (choice, label) ->
            val selected = choice == own
            Box(Modifier.weight(1f).clip(Cut(6f)).background(if (selected) Panel else Ink)
                .heightIn(min = 45.dp).clickable(role = Role.Tab) { setOwn(choice) },
                contentAlignment = Alignment.Center) {
                Text(label, color = if (selected) Paper else Muted, fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChart(entries: List<Entry>, all: List<Entry>, own: Boolean) {
    val currencies = entries.map(Entry::currency).distinct().sorted()
    var selected by rememberSaveable { mutableStateOf(currencies.first()) }
    val unit = selected.takeIf { it in currencies } ?: currencies.first()
    val rows = entries.filter { it.currency == unit }
    val refunds = all.filter { it.active && it.effectiveKind == Kind.REFUND && it.currency == unit &&
        it.date.startsWith(rows.first().date.take(7)) }
    val slices = rows.groupBy(Entry::category).mapValues { (category, group) ->
        val ids = group.mapTo(HashSet(), Entry::id)
        val matchingRefunds = refunds.filter { it.refundOf in ids || (it.refundOf.isBlank() && it.category == category) }
        (spending(group + matchingRefunds, own, all)[unit] ?: 0L).coerceAtLeast(0)
    }.filterValues { it > 0 }.toList().sortedByDescending { it.second }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column { Section("Chi theo danh mục") }
        LedgerPanel {
            if (currencies.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    currencies.forEach { Action(it, primary = unit == it) { selected = it } }
                }
            }
            if (slices.isEmpty()) Quiet("Không có chi ròng dương trong kỳ.")
            if (slices.isNotEmpty()) {
                val sum = slices.sumOf { it.second }
                Row(horizontalArrangement = Arrangement.spacedBy(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(93.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                            val width = 8.dp.toPx()
                            var start = -90f
                            slices.forEachIndexed { index, (_, amount) ->
                                val angle = 360f * (amount.toDouble() / sum).toFloat()
                                val gap = if (slices.size == 1) 0f else minOf(3f, angle / 3)
                                drawArc(chartColors[index % chartColors.size], start, angle - gap, false,
                                    Offset(width / 2, width / 2), Size(size.width - width, size.height - width),
                                    style = Stroke(width))
                                start += angle
                            }
                        }
                        Sigil("dashboard", Antique, Modifier.size(27.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        slices.forEachIndexed { index, (category, amount) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).background(chartColors[index % chartColors.size], CircleShape))
                                Text(category, Modifier.weight(1f).padding(horizontal = 6.dp), color = Paper, fontSize = 12.sp)
                                Text(moneyText(amount, unit), color = Antique, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun LazyListScope.journal(
    state: Snapshot, today: LocalDate, date: String?, own: Boolean, openDay: (String) -> Unit,
    openEntry: (String) -> Unit, split: (List<String>) -> Unit, add: () -> Unit,
) {
    val entries = state.entries.filter { !it.deleted && (date == null || it.date == date) }
    pageTitle(if (date == null) "Nhật ký giao dịch" else dateHeading(date, today),
        if (date == null) "GIAO DỊCH" else displayDate(date))
    if (date != null) item("day-total") {
        LedgerPanel {
            Caption(if (own) "PHẦN MÌNH CHI" else "TỔNG CHI TRONG NGÀY", Antique)
            Amounts(spending(entries, own, state.activeEntries))
        }
    }
    if (entries.isEmpty()) item("journal-empty") {
        LedgerPanel {
            Quiet(if (date == null) "Chưa có giao dịch trong nhật ký." else "Chưa có giao dịch trong ngày này.")
            Action("Thêm giao dịch", onClick = add)
        }
    }
    entries.groupBy(Entry::date).forEach { (day, rows) ->
        val eligible = rows.filter { it.active && it.effectiveKind == Kind.EXPENSE }
        item("day-$day") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (date == null) Link(dateHeading(day, today) + "  ›", { openDay(day) }, Modifier.weight(1f), Antique)
                    else Caption("CÁC GIAO DỊCH", Antique, Modifier.weight(1f))
                    if (eligible.isNotEmpty()) Link("Chia cả ngày", { split(eligible.map(Entry::id)) })
                }
                Rule()
            }
        }
        items(rows, key = Entry::id) { TransactionRow(it, state.cards) { openEntry(it.id) } }
    }
}

fun LazyListScope.monthView(state: Snapshot, month: YearMonth, own: Boolean, change: (String) -> Unit, open: (String) -> Unit) {
    val rows = state.activeEntries.filter { it.date.startsWith(month.toString()) }
    pageTitle("Tổng kết tháng", "CHI TIÊU THEO NGÀY")
    item {
        LedgerPanel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                IconAction("back", "Tháng trước") { change(month.minusMonths(1).toString()) }
                Headline(month.format(DateTimeFormatter.ofPattern("MM / yyyy")), size = 24)
                IconAction("arrow", "Tháng sau") { change(month.plusMonths(1).toString()) }
            }
            Rule()
            Caption(if (own) "PHẦN MÌNH CHI" else "TỔNG CHI", Antique)
            Amounts(spending(rows, own, state.activeEntries))
        }
    }
    if (rows.isEmpty()) item { Quiet("Tháng này chưa có giao dịch.") }
    rows.groupBy(Entry::date).forEach { (date, entries) ->
        item(date) {
            Row(Modifier.fillMaxWidth().clip(Cut()).background(Panel).clickable { open(date) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Headline(displayDate(date), size = 19)
                    Quiet("${entries.size} giao dịch")
                }
                Column { Amounts(spending(entries, own, state.activeEntries), 17) }
                Sigil("arrow", Jade, Modifier.size(17.dp))
            }
        }
    }
}

fun LazyListScope.cardsScreen(state: Snapshot, today: LocalDate, add: () -> Unit, open: (String) -> Unit) {
    pageTitle("Ví & thẻ", "PHƯƠNG THỨC THANH TOÁN")
    item {
        Action("Thêm thẻ", onClick = add)
        if (state.cards.isEmpty()) Quiet("Tạo thẻ để tự động nhận diện giao dịch Apple Pay và theo dõi số dư.",
            Modifier.padding(top = 10.dp))
    }
    val unknown = state.activeEntries.count { it.cardId != CASH && resolveCard(it, state.cards) == null }
    if (unknown > 0) item {
        LedgerPanel { Quiet("$unknown giao dịch cần gán thẻ. Mở giao dịch trong Nhật ký để gán.") }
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
    val shape = Cut(17f)
    val click = if (open == null) Modifier else Modifier.clickable(role = Role.Button, onClick = open)
    Box(modifier.clip(shape).background(Brush.linearGradient(listOf(Panel, color.copy(alpha = .24f), Panel)))
        .border(1.dp, color.copy(alpha = .65f), shape).then(click)) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * .91f, size.height * .45f)
            listOf(.40f, .52f, .65f).forEach {
                drawCircle(color.copy(alpha = .28f), size.height * it, center, style = Stroke(1.dp.toPx()))
            }
            drawLine(color.copy(alpha = .35f), Offset(size.width * .74f, 0f),
                Offset(size.width * .91f, size.height), 1.dp.toPx())
        }
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sigil("cards", color, Modifier.size(20.dp))
                Caption(if (card.prepaid) "TRẢ TRƯỚC" else "TRẢ SAU", color)
            }
            Headline(card.name, size = 23)
            Quiet(if (card.prepaid) "Số dư khả dụng" else "Chi ròng tháng này")
            Headline(moneyText(value, card.currency), size = 24)
            if (card.prepaid && card.initial > 0) {
                val progress = (value.toDouble() / card.initial).coerceIn(0.0, 1.0).toFloat()
                LinearProgressIndicator(
                    progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp),
                    color = color, trackColor = Ink, drawStopIndicator = {},
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.cardDetail(state: Snapshot, card: WalletCard, today: LocalDate, edit: () -> Unit,
    fund: (Boolean) -> Unit, open: (String) -> Unit) {
    pageTitle(card.name, if (card.prepaid) "THẺ TRẢ TRƯỚC" else "THẺ TRẢ SAU")
    item { CardTile(card, state, today, Modifier.fillMaxWidth()) }
    item {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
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
        LedgerPanel {
            Caption(if (it.adjustment) "ĐỐI SOÁT" else "NẠP TIỀN", Jade)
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
    val icon = when (entry.category) {
        "Ăn uống" -> "food"
        "Siêu thị", "Mua sắm" -> "store"
        "Di chuyển" -> "travel"
        else -> "diamond"
    }
    Row(
        Modifier.fillMaxWidth().clip(Cut(9f)).background(Panel).border(1.dp, OutlineInk, Cut(9f))
            .clickable(role = Role.Button, onClick = open).padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(33.dp).background(color.copy(alpha = .13f), Cut(7f)), contentAlignment = Alignment.Center) {
            Sigil(icon, color, Modifier.size(17.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(entry.merchant, color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (showDate) displayDate(entry.date) + " · " else "") + entry.time + " · " + entry.category,
                color = Muted, fontSize = 11.sp,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val prefix = when (entry.effectiveKind) {
                Kind.EXPENSE -> "−"
                Kind.REFUND, Kind.TOPUP -> "+"
                Kind.VOID -> ""
            }
            Text(prefix + moneyText(entry.amount, entry.currency),
                color = when (entry.effectiveKind) {
                    Kind.REFUND, Kind.TOPUP -> Jade
                    Kind.VOID -> Muted
                    else -> Paper
                }, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Badge(when {
                entry.effectiveKind == Kind.VOID -> "Đã hủy"
                entry.split -> "$name · Đã chia"
                else -> name
            }, color)
        }
    }
}

fun LazyListScope.settings(
    state: Snapshot, sync: SyncState, connection: Connection?, configure: () -> Unit,
    syncNow: () -> Unit, demo: () -> Unit, exitDemo: () -> Unit, cards: () -> Unit,
) {
    pageTitle("Cài đặt", "TÙY CHỈNH SỔ")
    if (!state.demo) item {
        LedgerPanel {
            Headline("Google Sheets", size = 23)
            Quiet(if (connection != null) "Đồng bộ khi mở hoặc quay lại app." else "Chưa kết nối. Giao dịch được lưu trên thiết bị.")
            if (state.pending > 0) Badge("${state.pending} thay đổi chờ gửi", Antique)
            if (sync.message.isNotBlank()) Quiet(sync.message)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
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
        LedgerPanel {
            Headline("Sổ mẫu", size = 23)
            Quiet("Thử ghi giao dịch và chia hóa đơn trong một sổ riêng.")
            Action(if (state.demo) "Thoát sổ mẫu" else "Mở sổ mẫu", onClick = if (state.demo) exitDemo else demo)
        }
    }
    if (!state.demo) {
        item { Column { Section("Nhật ký đồng bộ") } }
        if (state.logs.isEmpty()) item { Quiet("Chưa có lần đồng bộ nào.") }
        items(state.logs, key = { "log-" + it.id }) { log ->
            LedgerPanel {
                val time = Instant.ofEpochMilli(log.timestamp).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm"))
                Caption(if (log.direction == "PUSH") "GỬI LÊN SHEETS" else "TẢI TỪ SHEETS", Antique)
                Badge(if (log.status == SYNCED) "Thành công" else "Thất bại", if (log.status == FAILED) Rose else Jade)
                Quiet(listOf(time, log.preview, log.message).filter(String::isNotBlank).joinToString(" · "))
            }
        }
    }
}
