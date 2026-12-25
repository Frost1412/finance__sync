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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.JournalLine
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.dateHeading
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.income
import vn.qltc.sokysu.data.journalLines
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.widget.WidgetPanel

fun LazyListScope.cardsScreen(state: Snapshot, s: AppStrings, add: () -> Unit, open: (String) -> Unit) {
    pageTitle(s.cardsTitle, s.cardsSubtitle)
    item {
        Action(s.addCard, onClick = add)
        if (state.cards.isEmpty()) Quiet(s.cardsEmptyHint, Modifier.padding(top = 10.dp))
    }
    val unknown = state.index.unassigned
    if (unknown > 0) item {
        LedgerPanel(accent = Rose) { Quiet(s.unassignedWarning(unknown)) }
    }
    items(state.cards, key = WalletCard::id) { card ->
        CardTile(card, state, s, Modifier.fillMaxWidth().metaphorEntrance("card-${card.id}")) { open(card.id) }
    }
}

fun cardColor(card: WalletCard): Color =
    runCatching { Color(android.graphics.Color.parseColor(card.color)) }.getOrDefault(Jade)

@Composable
private fun CardTile(card: WalletCard, state: Snapshot, s: AppStrings, modifier: Modifier, open: (() -> Unit)? = null) {
    val color = cardColor(card)
    val value = state.index.book(card).figure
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
    item { CardTile(card, state, s, Modifier.fillMaxWidth()) }
    item {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (card.prepaid) {
                Action(s.topUp, onClick = { fund(false) })
                Action(s.reconcile, primary = false, onClick = { fund(true) })
            }
            Action(s.editCard, primary = false, onClick = edit)
        }
    }
    val book = state.index.book(card)
    cardMonth(card, book.history, today, s)
    val topups = book.topups
    if (topups.isNotEmpty()) item { Column { Section(s.topupsSection) } }
    items(topups, key = { "topup-" + it.id }) {
        LedgerPanel(accent = Jade) {
            Caption(if (it.adjustment) s.reconciliationCaps else s.topupCaps, JadeBright)
            Headline(moneyText(it.amount, it.currency), size = 21)
            Quiet(displayDate(it.date) + if (it.note.isBlank()) "" else " · " + it.note)
        }
    }
    item { Column { Section(s.cardHistorySection) } }
    if (book.history.isEmpty()) item { Quiet(s.cardNoHistory) }
    items(book.history, key = Entry::id, contentType = { "entry" }) { TransactionRow(it, state.cards, s, showDate = true) { open(it.id) } }
}

class CardActions(
    val add: () -> Unit, val open: (String) -> Unit, val edit: (WalletCard) -> Unit,
    /** Top up, or reconcile the balance when true. */
    val fund: (WalletCard, Boolean) -> Unit,
    val entry: (String) -> Unit, val settings: () -> Unit,
    /** The journal showing only what still needs an answer. */
    val loose: () -> Unit,
)

@Composable
fun CardsScreen(state: Snapshot, today: LocalDate, act: CardActions) {
    val s = LocalStrings.current
    OldPage(s.tabCards) { PageList { cardsScreen(state, s, act.add, act.open) } }
}

@Composable
fun CardScreen(state: Snapshot, card: WalletCard, today: LocalDate, act: CardActions, back: () -> Unit) {
    val s = LocalStrings.current
    OldPage(card.name, back) { PageList { cardDetail(state, card, today, s, { act.edit(card) }, { act.fund(card, it) }, act.entry) } }
}
