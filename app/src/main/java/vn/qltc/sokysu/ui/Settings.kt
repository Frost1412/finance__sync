package vn.qltc.sokysu.ui

import vn.qltc.sokysu.data.Overview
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

fun LazyListScope.settings(
    state: Snapshot, sync: SyncState, connection: Connection?, lang: AppLang, setLang: (AppLang) -> Unit, s: AppStrings,
    configure: () -> Unit, syncNow: () -> Unit, demo: () -> Unit, exitDemo: () -> Unit, guide: () -> Unit, currencies: LazyListScope.() -> Unit, cards: () -> Unit,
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
    currencies()
    item("reminder") { ReminderPanel(Modifier.metaphorEntrance("set-reminder", delayMs = 40)) }
    item("widget") { WidgetPanel(Modifier.metaphorEntrance("set-widget", delayMs = 50)) }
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
        item("guide") { GuidePanel(guide) }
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

@Composable
private fun ReminderPanel(modifier: Modifier) {
    val s = LocalStrings.current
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
    LedgerPanel(modifier, accent = Antique) {
        Headline(s.pick("Nhắc chốt sổ", "Evening reminder"), size = 22)
        Quiet(when {
            refused -> s.pick("Android đang chặn thông báo. Bật lại trong Cài đặt của máy → Ứng dụng → Sổ Ký Sự → Thông báo.",
                "Android is blocking notifications. Allow them in system Settings → Apps → Sổ Ký Sự → Notifications.")
            time == null -> s.pick("Một thông báo mỗi tối, bỏ qua nếu bạn đã chốt sổ. Không hiện số tiền trên màn hình khóa.",
                "One notification each evening, skipped once the day is closed. No amounts on the lock screen.")
            else -> s.pick("Nhắc khoảng $time mỗi ngày, bỏ qua nếu bạn đã chốt sổ.", "Around $time every day, skipped once the day is closed.")
        })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(if (time == null) s.pick("Bật nhắc", "Turn on") else s.pick("Đổi giờ", "Change time"), primary = time == null) {
                if (Reminder.allowed(context)) choose() else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (time != null) Link(s.pick("Tắt nhắc", "Turn off"), { save(null) }, color = Rose)
        }
    }
}

class SettingsActions(
    val language: (AppLang) -> Unit, val connect: () -> Unit, val syncNow: () -> Unit, val demo: () -> Unit, val exitDemo: () -> Unit,
    val guide: () -> Unit, val cards: () -> Unit,
    /** Sets the currency totals are reported in. */
    val report: (String) -> Unit,
    /** Opens the form for the rate of one currency. */
    val rate: (String) -> Unit,
)

@Composable
fun SettingsScreen(state: Snapshot, view: Overview, sync: SyncState, connection: Connection?, lang: AppLang, act: SettingsActions, back: () -> Unit) {
    val s = LocalStrings.current
    OldPage(s.tabSettings, back) {
        PageList {
            settings(state, sync, connection, lang, act.language, s, act.connect, act.syncNow, act.demo, act.exitDemo, act.guide, {
                currencySettings(view, s, act.report, act.rate)
            }, act.cards)
        }
    }
}
