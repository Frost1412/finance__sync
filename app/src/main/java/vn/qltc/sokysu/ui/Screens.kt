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
import androidx.compose.ui.graphics.Path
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
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.spending
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.dashboard(
    state: Snapshot, today: LocalDate, own: Boolean, s: AppStrings, setOwn: (Boolean) -> Unit,
    openDay: (String) -> Unit, openMonth: () -> Unit, openCard: (String) -> Unit,
    openEntry: (String) -> Unit, add: () -> Unit, demo: () -> Unit,
    allCards: () -> Unit, journal: () -> Unit,
) {
    val active = state.activeEntries
    val hasSpending = active.any { it.effectiveKind == Kind.EXPENSE || it.effectiveKind == Kind.REFUND }
    item("cover") {
        Cover(today, s, Modifier.metaphorEntrance("dash-cover", delayMs = 0, offsetYDp = 16f))
    }
    item("totals") {
        val monthly = remember(active, today, own) {
            val prefix = YearMonth.from(today).toString()
            spending(active.filter { it.date.startsWith(prefix) }, own, active)
        }
        val daily = remember(active, today, own) {
            spending(active.filter { it.date == today.toString() }, own, active)
        }
        Column(
            Modifier.metaphorEntrance("dash-totals", delayMs = 70, offsetYDp = 18f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                TotalTile(s.todayLabel, "dashboard", daily, Jade, Modifier.weight(1f)) { openDay(today.toString()) }
                TotalTile(s.thisMonthLabel, "journal", monthly, Antique, Modifier.weight(1f), openMonth)
            }
            DashboardMetricSwitch(own, s, setOwn)
        }
    }
    if (state.loaded && !hasSpending) {
        item("empty") {
            LedgerPanel(Modifier.metaphorEntrance("dash-empty", delayMs = 140), accent = CarmineBright) {
                Headline(s.spendingRhythm, size = 22)
                Quiet(s.emptyChartHint)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Action(s.addTransaction, onClick = add)
                    Link(s.viewDemo, demo)
                }
            }
        }
    }
    if (hasSpending) {
        item("analytics") {
            Box(Modifier.metaphorEntrance("dash-analytics", delayMs = 130, offsetYDp = 22f)) {
                DashboardAnalytics(active, state.cards, today, own, s, openDay, openMonth, openCard)
            }
        }
    }
    if (state.cards.isNotEmpty()) {
        item("cards") {
            Column(
                Modifier.metaphorEntrance("dash-cards", delayMs = 170),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Column { Section(s.walletsAndCards, s.seeAll, allCards) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.cards, key = WalletCard::id) { card ->
                        CardTile(card, state, today, s, Modifier.fillParentMaxWidth(.77f)) { openCard(card.id) }
                    }
                }
            }
        }
    }
    item("recent") { Column { Section(s.recentEntries, s.tabJournal, journal) } }
    if (active.isEmpty()) item("no-entries") { Quiet(s.noEntriesYet) }
    items(active.take(5), key = { "recent-" + it.id }) { entry ->
        TransactionRow(entry, state.cards, s, modifier = Modifier.metaphorEntrance("rec-${entry.id}", delayMs = 40, offsetYDp = 12f)) {
            openEntry(entry.id)
        }
    }
}

@Composable
private fun Cover(today: LocalDate, s: AppStrings, modifier: Modifier = Modifier) {
    val shape = Cut(20f)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Panel)
            .border(1.3.dp, Antique.copy(alpha = 0.72f), shape)
            .foilShimmer(periodMs = 4800, shimmerColor = AntiqueBright, alpha = 0.22f)
            .hudFiligree(accent = AntiqueBright, bracketLength = 15.dp, inset = 5.dp, cornerCut = 20.dp),
    ) {
        Image(
            painterResource(R.drawable.astral_ledger), null, Modifier.matchParentSize(),
            contentScale = ContentScale.Crop, alignment = Alignment.Center,
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(
                    listOf(InkDeep.copy(alpha = 0.96f), Ink.copy(alpha = 0.80f), Ink.copy(alpha = 0.14f), Color.Transparent)
                )
            )
        )
        // Dramatic diagonal carmine dry-brush slash across lower edge
        Canvas(Modifier.matchParentSize()) {
            val slash = Path().apply {
                moveTo(0f, size.height * 0.86f)
                lineTo(size.width * 0.62f, size.height * 0.66f)
                lineTo(size.width * 0.56f, size.height * 0.74f)
                lineTo(0f, size.height * 0.94f)
                close()
            }
            drawPath(slash, Brush.horizontalGradient(listOf(CarmineBright.copy(alpha = 0.42f), Color.Transparent)))
        }
        Box(Modifier.matchParentSize().padding(8.dp).border(0.75.dp, Antique.copy(alpha = 0.36f), Cut(14f)))
        Column(Modifier.align(Alignment.CenterStart).padding(horizontal = 21.dp, vertical = 21.dp)) {
            Headline(s.appTitle, Modifier.padding(bottom = 8.dp), 38, Paper)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(Modifier.size(8.dp)) {
                    drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.48f, AntiqueBright)
                }
                Spacer(Modifier.size(52.dp, 2.8.dp).background(Brush.horizontalGradient(listOf(CarmineBright, Rose, AntiqueBright))))
            }
            Text(
                s.formatCoverDate(today),
                Modifier.padding(top = 8.dp),
                color = Paper.copy(alpha = 0.94f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp,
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
            .tactileClickable(role = Role.Button, pressedScale = 0.955f, onClick = onClick)
            .clip(shape)
            .background(Brush.linearGradient(listOf(PanelRaised, tint.copy(alpha = 0.17f), InkDeep.copy(alpha = 0.96f))))
            .border(1.1.dp, tint.copy(alpha = 0.56f), shape)
            .hudFiligree(accent = tint, bracketLength = 9.dp, inset = 4.dp, cornerCut = 13.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(tint.copy(alpha = 0.09f), size.height * 0.62f, Offset(size.width * 0.94f, size.height * 0.12f), style = Stroke(1.dp.toPx()))
            // Slanted corner accent flare
            val flare = Path().apply {
                moveTo(size.width * 0.72f, size.height)
                lineTo(size.width, size.height * 0.58f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(flare, tint.copy(alpha = 0.08f))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier.size(22.dp).background(tint.copy(alpha = 0.16f), DiamondShape()).border(0.8.dp, tint.copy(alpha = 0.58f), DiamondShape()),
                    contentAlignment = Alignment.Center,
                ) { Sigil(icon, tint, Modifier.size(11.dp)) }
                Caption(title, tint, Modifier.weight(1f))
                Sigil("arrow", tint.copy(alpha = 0.88f), Modifier.size(13.dp))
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
    state: Snapshot, today: LocalDate, date: String?, own: Boolean, s: AppStrings,
    openDay: (String) -> Unit, openEntry: (String) -> Unit, split: (List<String>) -> Unit, add: () -> Unit,
) {
    val entries = state.entries.filter { !it.deleted && (date == null || it.date == date) }
    pageTitle(
        if (date == null) s.journalTitle else s.dateHeading(date, today),
        if (date == null) s.journalSubtitle else displayDate(date),
    )
    if (date != null) item("day-total") {
        LedgerPanel(accent = Antique) {
            Caption(if (own) s.dayOwnTotal else s.dayTotal, Antique)
            Amounts(spending(entries, own, state.activeEntries))
        }
    }
    if (entries.isEmpty()) item("journal-empty") {
        LedgerPanel(accent = CarmineBright) {
            Quiet(if (date == null) s.journalEmpty else s.dayEmpty)
            Action(s.addTransaction, onClick = add)
        }
    }
    entries.groupBy(Entry::date).forEach { (day, rows) ->
        val eligible = rows.filter { it.active && it.effectiveKind == Kind.EXPENSE }
        item("day-$day") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (date == null) Link(s.dateHeading(day, today) + "  ›", { openDay(day) }, Modifier.weight(1f), AntiqueBright)
                    else Caption(s.transactionsCaps, Antique, Modifier.weight(1f))
                    if (eligible.isNotEmpty()) Link(s.splitDay, { split(eligible.map(Entry::id)) })
                }
                Rule(Antique.copy(alpha = 0.45f))
            }
        }
        items(rows, key = Entry::id) { TransactionRow(it, state.cards, s) { openEntry(it.id) } }
    }
}

fun LazyListScope.monthView(
    state: Snapshot, month: YearMonth, own: Boolean, s: AppStrings,
    change: (String) -> Unit, open: (String) -> Unit,
) {
    val rows = state.activeEntries.filter { it.date.startsWith(month.toString()) }
    pageTitle(s.monthSummaryTitle, s.monthSummarySubtitle)
    item {
        LedgerPanel(accent = Antique) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconAction("back", s.prevMonth) { change(month.minusMonths(1).toString()) }
                Headline(month.format(DateTimeFormatter.ofPattern("MM / yyyy")), size = 25, color = AntiqueBright)
                IconAction("arrow", s.nextMonth) { change(month.plusMonths(1).toString()) }
            }
            Rule(Antique.copy(alpha = 0.4f))
            Caption(if (own) s.dayOwnTotal else s.totalSpendCaps, Antique)
            Amounts(spending(rows, own, state.activeEntries))
        }
    }
    if (rows.isEmpty()) item { Quiet(s.monthEmpty) }
    rows.groupBy(Entry::date).forEach { (date, entries) ->
        item(date) {
            val shape = Cut(10f)
            Row(
                Modifier.fillMaxWidth()
                    .tactileClickable(role = Role.Button, pressedScale = 0.968f) { open(date) }
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(PanelRaised, Panel)))
                    .border(1.dp, OutlineInk, shape)
                    .hudFiligree(accent = Antique, bracketLength = 7.dp, inset = 3.dp, cornerCut = 10.dp)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Headline(displayDate(date), size = 19)
                    Quiet(s.txCount(entries.size))
                }
                Column(horizontalAlignment = Alignment.End) { Amounts(spending(entries, own, state.activeEntries), 18) }
                Sigil("arrow", JadeBright, Modifier.size(16.dp))
            }
        }
    }
}

fun LazyListScope.cardsScreen(state: Snapshot, today: LocalDate, s: AppStrings, add: () -> Unit, open: (String) -> Unit) {
    pageTitle(s.cardsTitle, s.cardsSubtitle)
    item {
        Action(s.addCard, onClick = add)
        if (state.cards.isEmpty()) Quiet(s.cardsEmptyHint, Modifier.padding(top = 10.dp))
    }
    val unknown = state.activeEntries.count { it.cardId != CASH && resolveCard(it, state.cards) == null }
    if (unknown > 0) item {
        LedgerPanel(accent = Rose) { Quiet(s.unassignedWarning(unknown)) }
    }
    items(state.cards, key = WalletCard::id) { card ->
        CardTile(card, state, today, s, Modifier.fillMaxWidth().metaphorEntrance("card-${card.id}")) { open(card.id) }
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
private fun CardTile(card: WalletCard, state: Snapshot, today: LocalDate, s: AppStrings, modifier: Modifier, open: (() -> Unit)? = null) {
    val color = cardColor(card)
    val value = displayBalance(card, state, today)
    val shape = Cut(18f)
    val interactive = if (open == null) Modifier else Modifier.tactileClickable(role = Role.Button, pressedScale = 0.96f, onClick = open)
    Box(
        modifier
            .then(interactive)
            .clip(shape)
            .background(Brush.linearGradient(listOf(PanelRaised, color.copy(alpha = 0.28f), InkDeep.copy(alpha = 0.96f))))
            .border(1.2.dp, color.copy(alpha = 0.78f), shape)
            .foilShimmer(periodMs = 5600, shimmerColor = color, alpha = 0.16f)
            .hudFiligree(accent = color, bracketLength = 11.dp, inset = 4.dp, cornerCut = 18.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width * 0.89f, size.height * 0.44f)
            listOf(0.34f, 0.48f, 0.62f).forEachIndexed { i, factor ->
                drawCircle(color.copy(alpha = if (i == 1) 0.36f else 0.20f), size.height * factor, center, style = Stroke(if (i == 1) 1.2.dp.toPx() else 0.8.dp.toPx()))
            }
            drawLine(color.copy(alpha = 0.38f), Offset(size.width * 0.72f, 0f), Offset(size.width * 0.9f, size.height), 1.dp.toPx())
        }
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 19.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(26.dp).background(color.copy(alpha = 0.18f), DiamondShape()).border(0.9.dp, color.copy(alpha = 0.75f), DiamondShape()),
                    contentAlignment = Alignment.Center,
                ) { Sigil("cards", color, Modifier.size(13.dp)) }
                Caption(if (card.prepaid) s.prepaidCaps else s.postpaidCaps, color)
            }
            Headline(card.name, size = 23)
            Quiet(if (card.prepaid) s.availableBalance else s.netThisMonth)
            Headline(moneyText(value, card.currency), size = 25)
            if (card.prepaid && card.initial > 0) {
                val progress = (value.toDouble() / card.initial).coerceIn(0.0, 1.0).toFloat()
                SegmentedEnergyBar(progress, color, Modifier.padding(top = 6.dp), segments = 10, height = 8.dp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.cardDetail(
    state: Snapshot, card: WalletCard, today: LocalDate, s: AppStrings, edit: () -> Unit,
    fund: (Boolean) -> Unit, open: (String) -> Unit,
) {
    pageTitle(card.name, if (card.prepaid) s.prepaidCaps else s.postpaidCaps)
    item { CardTile(card, state, today, s, Modifier.fillMaxWidth()) }
    item {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (card.prepaid) {
                Action(s.topUp, onClick = { fund(false) })
                Action(s.reconcile, primary = false, onClick = { fund(true) })
            }
            Action(s.editCard, primary = false, onClick = edit)
        }
    }
    val rows = state.entries.filter { !it.deleted && resolveCard(it, state.cards)?.id == card.id }
    val transactionIds = state.entries.mapTo(HashSet(), Entry::id)
    val topups = state.topups.filter { it.cardId == card.id && !it.voided && it.id !in transactionIds }
    if (topups.isNotEmpty()) item { Column { Section(s.topupsSection) } }
    items(topups, key = { "topup-" + it.id }) {
        LedgerPanel(accent = Jade) {
            Caption(if (it.adjustment) s.reconciliationCaps else s.topupCaps, JadeBright)
            Headline(moneyText(it.amount, it.currency), size = 21)
            Quiet(displayDate(it.date) + if (it.note.isBlank()) "" else " · " + it.note)
        }
    }
    item { Column { Section(s.cardHistorySection) } }
    if (rows.isEmpty()) item { Quiet(s.cardNoHistory) }
    items(rows, key = Entry::id) { TransactionRow(it, state.cards, s, showDate = true) { open(it.id) } }
}

@Composable
fun TransactionRow(
    entry: Entry, cards: List<WalletCard>, s: AppStrings,
    showDate: Boolean = false, modifier: Modifier = Modifier, open: () -> Unit,
) {
    val card = resolveCard(entry, cards)
    val isCash = entry.cardId == CASH || entry.cardName == "Tiền mặt"
    val color = when {
        card != null -> cardColor(card)
        isCash -> Antique
        else -> Rose
    }
    val name = card?.name ?: if (isCash) s.cashLabel else s.assignCardShort
    val icon = when (entry.category) {
        "Ăn uống" -> "food"
        "Siêu thị", "Mua sắm" -> "store"
        "Di chuyển" -> "travel"
        else -> "diamond"
    }
    val shape = Cut(10f)
    Row(
        modifier
            .fillMaxWidth()
            .tactileClickable(role = Role.Button, pressedScale = 0.972f, onClick = open)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(PanelRaised.copy(alpha = 0.92f), Panel)))
            .border(0.9.dp, OutlineInk, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.5.dp).height(62.dp).background(Brush.verticalGradient(listOf(color, color.copy(alpha = 0.35f)))))
        Row(
            Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiamondIconCrest(icon, color, Modifier.size(38.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.merchant, color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    (if (showDate) displayDate(entry.date) + " · " else "") + entry.time + " · " + s.categoryLabel(entry.category),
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
                        entry.effectiveKind == Kind.VOID -> s.voidedLabel
                        entry.split -> "$name · ${s.splitSuffix}"
                        else -> name
                    },
                    color,
                )
            }
        }
    }
}

fun LazyListScope.settings(
    state: Snapshot, sync: SyncState, connection: Connection?, lang: AppLang, setLang: (AppLang) -> Unit, s: AppStrings,
    configure: () -> Unit, syncNow: () -> Unit, demo: () -> Unit, exitDemo: () -> Unit, cards: () -> Unit,
) {
    pageTitle(s.settingsTitle, s.settingsSubtitle)
    // Prominent 1-tap Language switcher at top of Settings
    item("language") {
        LedgerPanel(Modifier.metaphorEntrance("set-lang", delayMs = 20), accent = AntiqueBright) {
            Headline(s.languageTitle, size = 22)
            Quiet(s.languageHint)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLang.entries.forEach { option ->
                    val selected = option == lang
                    val shape = SlantShape(8f)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .tactileClickable(role = Role.RadioButton, pressedScale = 0.95f) { setLang(option) }
                            .clip(shape)
                            .background(
                                if (selected) Brush.horizontalGradient(listOf(CarmineBright, Carmine, CarmineDeep))
                                else Brush.horizontalGradient(listOf(PanelRaised, InkDeep))
                            )
                            .border(1.dp, if (selected) AntiqueBright else OutlineInk, shape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (selected) {
                                Canvas(Modifier.size(7.dp)) { drawDiamond(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.45f, AntiqueBright) }
                            }
                            Text(option.nativeName, color = if (selected) Paper else Muted, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                    }
                }
            }
        }
    }
    if (!state.demo) item("sheets") {
        LedgerPanel(Modifier.metaphorEntrance("set-sheets", delayMs = 60), accent = Jade) {
            Headline(s.sheetsTitle, size = 22)
            Quiet(if (connection != null) s.sheetsConnectedHint else s.sheetsDisconnectedHint)
            if (state.pending > 0) Badge(s.pendingChanges(state.pending), Antique)
            if (sync.message.isNotBlank()) Quiet(s.syncMessage(sync.message))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Action(if (connection == null) s.connect else s.editConnection, onClick = configure)
                if (connection != null && !sync.running) Link(s.syncNow, syncNow)
                if (sync.running) Quiet(s.syncingDots, Modifier.padding(8.dp))
            }
        }
    }
    item("methods") {
        LedgerPanel(Modifier.metaphorEntrance("set-cards", delayMs = 100)) {
            Headline(s.paymentMethodsTitle, size = 22)
            Quiet(s.paymentMethodsHint)
            Link(s.manageCards, cards)
        }
    }
    item("demo") {
        LedgerPanel(Modifier.metaphorEntrance("set-demo", delayMs = 140), accent = Antique) {
            Headline(s.demoTitle, size = 22)
            Quiet(s.demoHint)
            Action(if (state.demo) s.exitDemo else s.openDemo, onClick = if (state.demo) exitDemo else demo)
        }
    }
    if (!state.demo) {
        item("log-hdr") { Column { Section(s.syncLogSection) } }
        if (state.logs.isEmpty()) item("log-empty") { Quiet(s.syncLogEmpty) }
        items(state.logs, key = { "log-" + it.id }) { log ->
            LedgerPanel(accent = if (log.status == FAILED) Rose else Jade) {
                val time = Instant.ofEpochMilli(log.timestamp).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm"))
                Caption(if (log.direction == "PUSH") s.pushDirection else s.pullDirection, Antique)
                Badge(if (log.status == SYNCED) s.successBadge else s.failedBadge, if (log.status == FAILED) Rose else Jade)
                Quiet(listOf(time, log.preview, s.syncMessage(log.message)).filter(String::isNotBlank).joinToString(" · "))
            }
        }
    }
}
