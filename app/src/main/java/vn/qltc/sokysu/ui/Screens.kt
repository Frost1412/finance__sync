package vn.qltc.sokysu.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.dashboard(
    state: Snapshot, today: LocalDate, own: Boolean, setOwn: (Boolean) -> Unit,
    openDay: (String) -> Unit, openMonth: () -> Unit, openCard: (String) -> Unit,
    openEntry: (String) -> Unit, add: () -> Unit, demo: () -> Unit,
    allCards: () -> Unit, journal: () -> Unit,
) {
    val active = state.activeEntries
    val hasSpending = active.any { it.effectiveKind == Kind.EXPENSE || it.effectiveKind == Kind.REFUND }
    item("cover") { Cover(today) }
    item("totals") {
        val monthly = remember(active, today, own) {
            val prefix = YearMonth.from(today).toString()
            spending(active.filter { it.date.startsWith(prefix) }, own, active)
        }
        val daily = remember(active, today, own) {
            spending(active.filter { it.date == today.toString() }, own, active)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                TotalTile("HÔM NAY", "dashboard", daily, Jade, Modifier.weight(1f)) { openDay(today.toString()) }
                TotalTile("THÁNG NÀY", "journal", monthly, Antique, Modifier.weight(1f), openMonth)
            }
            DashboardMetricSwitch(own, setOwn)
        }
    }
    if (state.loaded && !hasSpending) {
        item("empty") {
            LedgerPanel {
                Headline("Nhịp chi tiêu", size = 22)
                Quiet("Thêm khoản chi đầu tiên hoặc mở sổ mẫu để xem biểu đồ.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Action("Thêm giao dịch", onClick = add)
                    Link("Xem sổ mẫu", demo)
                }
            }
        }
    }
    if (hasSpending) {
        item("analytics") {
            DashboardAnalytics(active, state.cards, today, own, openDay, openMonth, openCard)
        }
    }
    if (state.cards.isNotEmpty()) {
        item("cards") {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Column { Section("Ví & thẻ", "Xem tất cả", allCards) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.cards, key = WalletCard::id) { card ->
                        CardTile(card, state, today, Modifier.fillParentMaxWidth(.77f)) { openCard(card.id) }
                    }
                }
            }
        }
    }
    item("recent") { Column { Section("Ghi chép gần đây", "Nhật ký", journal) } }
    if (active.isEmpty()) item("no-entries") { Quiet("Giao dịch mới sẽ xuất hiện ở đây.") }
    items(active.take(5), key = { "recent-" + it.id }) { TransactionRow(it, state.cards) { openEntry(it.id) } }
}

@Composable
private fun Cover(today: LocalDate) {
    val shape = Cut(20f)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Panel)
            .border(1.2.dp, Antique.copy(alpha = 0.62f), shape)
            .hudFiligree(accent = AntiqueBright, bracketLength = 15.dp, inset = 5.dp, cornerCut = 20.dp),
    ) {
        Image(
            painterResource(R.drawable.astral_ledger), null, Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.Center,
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(
                    listOf(
                        InkDeep.copy(alpha = 0.96f),
                        Ink.copy(alpha = 0.82f),
                        Ink.copy(alpha = 0.16f),
                        Color.Transparent,
                    )
                )
            )
        )
        // Subtle diagonal warm glow accent across artwork
        Box(
            Modifier.matchParentSize().background(
                Brush.linearGradient(
                    listOf(Color.Transparent, Antique.copy(alpha = 0.08f), Color.Transparent),
                    start = Offset(0f, 0f), end = Offset(900f, 380f),
                )
            )
        )
        // Inner grimoire hairline border
        Box(Modifier.matchParentSize().padding(8.dp).border(0.7.dp, Antique.copy(alpha = 0.34f), Cut(14f)))
        Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 21.dp, vertical = 20.dp)) {
            Headline("Sổ Ký Sự", Modifier.padding(bottom = 8.dp), 38, Paper)
            // Crimson-to-gold ribbon accent with leading diamond
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Canvas(Modifier.size(7.dp)) {
                    drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.48f, AntiqueBright)
                }
                Spacer(
                    Modifier.size(44.dp, 2.5.dp).background(
                        Brush.horizontalGradient(listOf(Carmine, Rose, AntiqueBright))
                    )
                )
            }
            val date = today.format(DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.forLanguageTag("vi-VN")))
            Text(
                date.replaceFirstChar(Char::titlecase),
                Modifier.padding(top = 8.dp),
                color = Paper.copy(alpha = 0.92f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp,
            )
        }
    }
}

@Composable
private fun TotalTile(
    title: String, icon: String, amounts: Map<String, Long>, tint: Color,
    modifier: Modifier, onClick: () -> Unit,
) {
    val shape = Cut(13f)
    Box(
        modifier
            .tactileClickable(role = Role.Button, pressedScale = 0.96f, onClick = onClick)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(PanelRaised, tint.copy(alpha = 0.16f), InkDeep.copy(alpha = 0.95f))
                )
            )
            .border(1.dp, tint.copy(alpha = 0.52f), shape)
            .hudFiligree(accent = tint, bracketLength = 9.dp, inset = 4.dp, cornerCut = 13.dp),
    ) {
        // Subtle corner emblem watermark
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = tint.copy(alpha = 0.08f),
                radius = size.height * 0.62f,
                center = Offset(size.width * 0.94f, size.height * 0.12f),
                style = Stroke(1.dp.toPx()),
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.size(22.dp).background(tint.copy(alpha = 0.16f), DiamondShape())
                        .border(0.8.dp, tint.copy(alpha = 0.55f), DiamondShape()),
                    contentAlignment = Alignment.Center,
                ) { Sigil(icon, tint, Modifier.size(11.dp)) }
                Caption(title, tint, Modifier.weight(1f))
                Sigil("arrow", tint.copy(alpha = 0.85f), Modifier.size(13.dp))
            }
            val longest = amounts.maxOfOrNull { (currency, amount) -> moneyText(amount, currency).length } ?: 0
            Amounts(amounts, if (longest > 12) 19 else 23)
        }
    }
}

@Composable
private fun Amounts(values: Map<String, Long>, size: Int = 25) {
    if (values.isEmpty()) Headline("0", size = size)
    values.toSortedMap().forEach { (currency, amount) ->
        Headline(moneyText(amount, currency), size = size, color = if (amount < 0) JadeBright else Paper)
    }
}

fun LazyListScope.journal(
    state: Snapshot, today: LocalDate, date: String?, own: Boolean, openDay: (String) -> Unit,
    openEntry: (String) -> Unit, split: (List<String>) -> Unit, add: () -> Unit,
) {
    val entries = state.entries.filter { !it.deleted && (date == null || it.date == date) }
    pageTitle(
        if (date == null) "Nhật ký giao dịch" else dateHeading(date, today),
        if (date == null) "GIAO DỊCH" else displayDate(date),
    )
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
                    if (date == null) Link(dateHeading(day, today) + "  ›", { openDay(day) }, Modifier.weight(1f), AntiqueBright)
                    else Caption("CÁC GIAO DỊCH", Antique, Modifier.weight(1f))
                    if (eligible.isNotEmpty()) Link("Chia cả ngày", { split(eligible.map(Entry::id)) })
                }
                Rule(Antique.copy(alpha = 0.45f))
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
            Row(
                Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconAction("back", "Tháng trước") { change(month.minusMonths(1).toString()) }
                Headline(month.format(DateTimeFormatter.ofPattern("MM / yyyy")), size = 25, color = AntiqueBright)
                IconAction("arrow", "Tháng sau") { change(month.plusMonths(1).toString()) }
            }
            Rule(Antique.copy(alpha = 0.4f))
            Caption(if (own) "PHẦN MÌNH CHI" else "TỔNG CHI", Antique)
            Amounts(spending(rows, own, state.activeEntries))
        }
    }
    if (rows.isEmpty()) item { Quiet("Tháng này chưa có giao dịch.") }
    rows.groupBy(Entry::date).forEach { (date, entries) ->
        item(date) {
            val shape = Cut(10f)
            Row(
                Modifier.fillMaxWidth()
                    .tactileClickable(role = Role.Button, pressedScale = 0.97f) { open(date) }
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(PanelRaised, Panel)))
                    .border(1.dp, OutlineInk, shape)
                    .hudFiligree(accent = Antique, bracketLength = 7.dp, inset = 3.dp, cornerCut = 10.dp)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Headline(displayDate(date), size = 19)
                    Quiet("${entries.size} giao dịch")
                }
                Column(horizontalAlignment = Alignment.End) { Amounts(spending(entries, own, state.activeEntries), 18) }
                Sigil("arrow", Jade, Modifier.size(16.dp))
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
    val icon = when (entry.category) {
        "Ăn uống" -> "food"
        "Siêu thị", "Mua sắm" -> "store"
        "Di chuyển" -> "travel"
        else -> "diamond"
    }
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
    if (!state.demo) item {
        LedgerPanel(accent = Jade) {
            Headline("Google Sheets", size = 23)
            Quiet(if (connection != null) "Đồng bộ khi mở hoặc quay lại app." else "Chưa kết nối. Giao dịch được lưu trên thiết bị.")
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
