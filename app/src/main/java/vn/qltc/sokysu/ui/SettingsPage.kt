package vn.qltc.sokysu.ui

import android.Manifest
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.ReportPdf
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.appMotion
import vn.qltc.sokysu.data.Backup
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.Guide
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.SyncLog
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.decodeBackup
import vn.qltc.sokysu.data.exportBackupJson
import vn.qltc.sokysu.data.exportCsv
import vn.qltc.sokysu.data.monthReport
import vn.qltc.sokysu.data.totals
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.turning
import vn.qltc.sokysu.widget.WidgetPanel

class SettingsActions(
    val language: (AppLang) -> Unit, val skin: (Skin) -> Unit, val connect: () -> Unit, val syncNow: () -> Unit, val demo: () -> Unit, val exitDemo: () -> Unit,
    val guide: () -> Unit, val cards: () -> Unit,
    /** Sets the currency totals are reported in. */
    val report: (String) -> Unit,
    /** Opens the form for the rate of one currency. */
    val rate: (String) -> Unit,
    val numbers: NumberStyle, val setNumbers: (NumberStyle) -> Unit, val categories: () -> Unit,
    /** Adds what the ledger is missing from a backup and says how many entries that were. */
    val restore: suspend (Backup) -> Int,
    val appVersion: String = "",
    val checkUpdate: (() -> Unit)? = null,
)

private enum class Topic { GENERAL, MONEY, SYNC, LEDGER }

private fun Topic.title(s: AppStrings) = when (this) {
    Topic.GENERAL -> s.pick("Chung", "General")
    Topic.MONEY -> s.pick("Tiền tệ", "Currency")
    Topic.SYNC -> s.syncedStatus
    Topic.LEDGER -> s.pick("Sổ", "Ledger")
}

@Composable
fun SettingsScreen(state: Snapshot, view: Overview, sync: SyncState, connection: Connection?, lang: AppLang, act: SettingsActions, back: () -> Unit) {
    val s = LocalStrings.current
    var topic by rememberSaveable { mutableStateOf(Topic.GENERAL) }
    var explaining by rememberSaveable { mutableStateOf(false) }
    val turn = rememberTurn(topic.ordinal)
    Column(Modifier.fillMaxSize()) {
        PageHead(s.settingsTitle, back) { IconAction("help", s.pick("Giải thích các mục", "What these settings do")) { explaining = true } }
        Folio(Topic.entries.map { it.title(s) }, topic.ordinal, Modifier.padding(horizontal = PAGE_SIDE)) { topic = Topic.entries[it] }
        key(topic) {
            PageList(Modifier.turning(turn)) {
                when (topic) {
                    Topic.GENERAL -> general(lang, act, s)
                    Topic.MONEY -> currencySettings(view, s, act.report, act.rate)
                    Topic.SYNC -> syncing(state, sync, connection != null, act, s)
                    Topic.LEDGER -> ledger(state, act, s)
                }
            }
        }
    }
    if (explaining) Explained(s.pick("Giải thích", "What this does"), topic.explained(s), { explaining = false })
}

/** Everything the panels themselves have no room for. */
private fun Topic.explained(s: AppStrings): List<Pair<String?, String>> = when (this) {
    Topic.GENERAL -> listOf(
        s.languageTitle to s.languageHint,
        s.pick("Kiểu giao diện", "Skin") to s.pick("Đổi cách trình bày của app và widget. Sổ và thiết lập giữ nguyên.", "Changes how the app and its widget look. Your ledger and settings stay the same."),
        s.reduceMotionTitle to s.reduceMotionHint,
        s.pick("Nhắc chốt sổ", "Evening reminder") to s.pick("Một thông báo mỗi tối nếu bạn chưa chốt sổ hoặc có hóa đơn sắp đến hạn. Không hiện số tiền trên màn hình khóa.",
            "One notification each evening if today is open or a bill is due soon. No amounts on the lock screen."),
        s.pick("Widget", "Widget") to s.pick("Xem hôm nay còn chi được bao nhiêu và ghi một khoản chỉ bằng một chạm. Widget luôn dùng sổ thật, không dùng sổ mẫu.",
            "See what you can still spend today and log an entry with one tap. The widget always uses your real ledger, never the sample."),
    )
    Topic.MONEY -> listOf(
        s.pick("Tỷ giá", "Rates") to s.pick("Tỷ giá nhập tay hoặc tham khảo dùng cho mọi ngày và chỉ lưu trên máy này.", "Manual and reference rates apply to every day and stay on this device."),
    )
    Topic.SYNC -> listOf(s.sheetsTitle to s.sheetsConnectedHint)
    Topic.LEDGER -> listOf(
        s.paymentMethodsTitle to s.paymentMethodsHint,
        s.pick("Danh mục", "Categories") to s.pick("Thêm danh mục riêng, ẩn những cái không dùng.", "Add your own and hide the ones you never use."),
        s.demoTitle to s.demoHint,
        s.pick("Hướng dẫn", "Guide") to s.pick("Đi lại các bước lúc mới cài. Sổ và thiết lập giữ nguyên, trừ thứ bạn đổi.",
            "Walk through the first steps again. Your ledger and settings stay as they are unless you change them."),
    )
}

private fun LazyListScope.general(lang: AppLang, act: SettingsActions, s: AppStrings) {
    item("language") { Setting(s.languageTitle) { SlantChoice(AppLang.entries.map { it to it.nativeName }, lang, act.language) } }
    item("skin") { Setting(s.pick("Kiểu giao diện", "Skin")) { SlantChoice(Skin.entries.map { it to it.title(s) }, Skin.CLASSIC, act.skin) } }
    item("numbers") { Setting(s.pick("Cách viết số", "Number format")) { SlantChoice(listOf(NumberStyle.DOTS to "1.234,56", NumberStyle.COMMAS to "1,234.56"), act.numbers, act.setNumbers) } }
    item("motion") {
        val motion = appMotion()
        Setting(s.reduceMotionTitle) {
            SlantChoice(listOf(false to s.pick("Tắt", "Off"), true to s.pick("Bật", "On")), motion.reduced, motion::setReducedMotion)
        }
    }
    item("reminder") { ReminderPanel() }
    item("lock") { LockPanel() }
    item("widget") { WidgetPanel() }
    act.checkUpdate?.let { check ->
        item("update") {
            Setting(s.pick("Cập nhật", "Updates")) {
                Bar(
                    s.pick("Kiểm tra cập nhật", "Check for updates"),
                    icon = "refresh",
                    amount = act.appVersion.takeIf { it.isNotBlank() }?.let { "v$it" }.orEmpty(),
                    tail = "arrow",
                    onClick = check,
                )
            }
        }
    }
}

@Composable
private fun Setting(title: String, content: @Composable ColumnScope.() -> Unit) = LedgerPanel { Headline(title, size = 20); content() }

@Composable
private fun ReminderPanel() {
    val s = LocalStrings.current
    val context = LocalContext.current
    var time by remember { mutableStateOf(Reminder.time(context)) }
    /** Kept while the reminder is off, so switching it back on brings the same hour. */
    var usual by remember { mutableStateOf(time ?: LocalTime.of(21, 0)) }
    var allowed by remember { mutableStateOf(Reminder.allowed(context)) }
    var refused by remember { mutableStateOf(false) }
    // The way out of a block leads through the system settings, and back here.
    LifecycleResumeEffect(context) {
        allowed = Reminder.allowed(context)
        onPauseOrDispose {}
    }
    fun save(value: LocalTime?) { Reminder.set(context, value); time = value; if (value != null) usual = value }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        refused = !granted
        if (granted) save(usual)
    }
    Setting(s.pick("Nhắc chốt sổ", "Evening reminder")) {
        SlantChoice(listOf(false to s.pick("Tắt", "Off"), true to s.pick("Bật", "On")), time != null) { on ->
            if (!on) save(null) else if (Reminder.allowed(context)) save(usual) else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        time?.let { Bar(s.pick("Giờ nhắc", "Reminder time"), icon = "clock", amount = it.toString(), tail = "arrow") {
            TimePickerDialog(context, { _, hour, minute -> save(LocalTime.of(hour, minute)) }, it.hour, it.minute, true).show()
        } }
        if (!allowed && (refused || time != null)) Text(
            s.pick("Android đang chặn thông báo. Bật lại trong Cài đặt của máy → Ứng dụng → Sổ Ký Sự → Thông báo.",
                "Android is blocking notifications. Allow them in system Settings → Apps → Sổ Ký Sự → Notifications."),
            color = Rose, fontSize = 13.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun LazyListScope.syncing(state: Snapshot, sync: SyncState, linked: Boolean, act: SettingsActions, s: AppStrings) {
    if (state.demo) return item("demo") {
        LedgerPanel {
            Headline(s.pick("Đang mở sổ mẫu", "The sample ledger is open"), size = 22)
            Quiet(s.pick("Sổ mẫu chỉ nằm trên máy này và không gửi lên Google Sheets.", "It stays on this device and is never sent to Google Sheets."))
            BigAction(s.exitDemo, onClick = act.exitDemo)
        }
    }
    item("status") { SyncStatus(state.pending, sync, linked, act) }
    if (linked) item("connection") { Bar(s.editConnection, icon = "transfer", tail = "arrow", onClick = act.connect) }
    item("log") { Section(s.syncLogSection) }
    if (state.logs.isEmpty()) item("log-empty") { Quiet(s.syncLogEmpty) }
    // Only the latest failure stands out; a week without a network would otherwise light up the whole list.
    val alarm = state.logs.firstOrNull { it.status == FAILED }?.id
    items(state.logs, key = { "log-" + it.id }) { LogBar(it, it.id == alarm) }
}

/** How much has not been sent yet, and the one button that does something about it. */
@Composable
private fun SyncStatus(pending: Int, sync: SyncState, linked: Boolean, act: SettingsActions) = LedgerPanel(accent = Jade) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Column(Modifier.widthIn(max = 150.dp)) {
            Figure("$pending", size = 54, color = if (pending == 0) JadeBright else AntiqueBright)
            Caption(s.pick("THAY ĐỔI CHỜ GỬI", "PENDING CHANGES"), Muted)
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp), Alignment.End) {
            Quiet(s.sheetsTitle)
            Text(if (linked) s.pick("Đã kết nối", "Connected") else s.pick("Chưa kết nối", "Not connected"), color = if (linked) JadeBright else Paper, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
    val word = if (!linked) s.sheetsDisconnectedHint else sync.message.takeUnless { sync.running || it.isBlank() }?.let(s::syncMessage)
    word?.let { Quiet(it) }
    BigAction(if (!linked) s.connect else if (sync.running) s.syncingDots else s.syncNow, enabled = !(linked && sync.running), onClick = if (linked) act.syncNow else act.connect)
}

private fun SyncLog.at(): ZonedDateTime = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())

/** "Gửi 5 bản ghi". The ledger writes its counts in Vietnamese, so English only keeps the number. */
private fun SyncLog.summary(s: AppStrings): String {
    val push = direction == "PUSH"
    val count = preview.takeWhile(Char::isDigit)
    if (count.isEmpty()) return if (push) s.pushDirection else s.pullDirection
    return if (push) s.pick("Gửi $preview", if (count == "1") "Sent 1 record" else "Sent $count records")
    else s.pick("Tải $preview", if (count == "1") "Received 1 entry" else "Received $count entries")
}

private val MOMENT = DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm")

/** One sync run on one line; pressing it shows the full time and message. */
@Composable
private fun LogBar(log: SyncLog, alarm: Boolean) {
    val s = LocalStrings.current
    var open by remember { mutableStateOf(false) }
    val failed = log.status == FAILED
    Bar(
        if (failed) s.syncMessage(log.message).ifBlank { log.summary(s) } else log.summary(s), icon = if (log.direction == "PUSH") "up" else "down", note = log.at().format(MOMENT),
        tint = if (failed) Rose else JadeBright, bright = alarm, tail = if (failed) "alert" else "check",
    ) { open = true }
    if (open) Leaflet(if (log.direction == "PUSH") s.pushDirection else s.pullDirection, { open = false }) {
        Badge(if (failed) s.failedBadge else s.successBadge, if (failed) Rose else Jade)
        Text(log.at().format(MOMENT), color = Paper, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (log.preview.any(Char::isDigit)) Quiet(log.summary(s))
        if (log.message.isNotBlank()) Quiet(s.syncMessage(log.message))
    }
}

private fun LazyListScope.ledger(state: Snapshot, act: SettingsActions, s: AppStrings) {
    item("ledger") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bar(s.manageCards, icon = "cards", amount = "${state.cards.size}", tail = "arrow", onClick = act.cards)
            Bar(s.pick("Danh mục", "Categories"), icon = "store", tail = "arrow", onClick = act.categories)
            Bar(if (state.demo) s.exitDemo else s.openDemo, icon = "book", tail = "arrow", onClick = if (state.demo) act.exitDemo else act.demo)
            if (!state.demo) Bar(s.pick("Xem lại hướng dẫn", "Show the guide again"), icon = "help", tail = "arrow", onClick = act.guide)
        }
    }
    if (!state.demo) item("export") { ExportPanel(state, act.restore) }
}

@Composable
private fun <T> SlantChoice(options: List<Pair<T, String>>, chosen: T, choose: (T) -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (option, name) ->
            val selected = option == chosen
            val shape = SlantShape(8f)
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .tactileClickable(role = Role.RadioButton, pressedScale = 0.95f) { choose(option) }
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
                    Text(name, color = if (selected) Paper else Muted, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }
    }

@Composable
private fun ExportPanel(state: Snapshot, restore: suspend (Backup) -> Int) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }

    fun write(uri: android.net.Uri?, okLabel: String, build: (OutputStream) -> Unit) {
        if (uri == null) return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use(build) ?: error("Cannot open file") }
            }.onSuccess {
                failed = false
                status = okLabel
            }.onFailure {
                failed = true
                status = s.pick("Không thể xuất tệp. Hãy thử chọn thư mục khác.", "Could not export the file. Try another location.")
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        write(uri, s.pick("Đã xuất tệp CSV (${state.activeEntries.size} giao dịch).", "CSV exported (${state.activeEntries.size} entries).")) {
            it.write(exportCsv(state.entries, state.cards).toByteArray())
        }
    }
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        write(uri, s.pick("Đã lưu bản sao lưu JSON đầy đủ.", "Full JSON backup saved.")) {
            it.write(exportBackupJson(state.entries, state.cards, state.topups, state.goals, state.checks, state.exchange, resetRules = state.resetRules,
                dueRules = state.dueRules, categories = state.categories, debts = state.debts, savings = state.savings).toByteArray())
        }
    }
    val months = remember(state.index) { state.activeEntries.map { it.date.take(7) }.distinct().sortedDescending() }
    var month by rememberSaveable { mutableStateOf("") }
    val chosenMonth = month.ifEmpty { months.firstOrNull() ?: YearMonth.now().toString() }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        write(uri, s.pick("Đã lưu báo cáo PDF.", "PDF report saved.")) {
            ReportPdf(monthReport(state.activeEntries, YearMonth.parse(chosenMonth)), state.cards, s).write(it)
        }
    }

    var restoring by remember { mutableStateOf(false) }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || restoring) return@rememberLauncherForActivityResult
        restoring = true
        scope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Cannot open file")
                }
                restore(withContext(Dispatchers.Default) { decodeBackup(text) })
            }.onSuccess { count ->
                failed = false
                status = if (count > 0) s.pick("Đã khôi phục $count giao dịch.", "Restored $count entries.")
                else s.pick("Sổ đã có đủ giao dịch trong tệp này.", "The ledger already has every entry in this file.")
            }.onFailure {
                failed = true
                status = if (it is Exception) s.saveError(it) else s.genericSaveError
            }
            restoring = false
        }
    }

    LedgerPanel(accent = Jade) {
        Headline(s.pick("Sao lưu & xuất dữ liệu", "Backup & export"), size = 22)
        Quiet(s.pick(
            "Lưu bảng CSV (mở được bằng Excel) hoặc bản sao lưu JSON ngay trên máy. Khôi phục chỉ thêm những gì sổ còn thiếu, không ghi đè.",
            "Save a CSV spreadsheet or a full JSON backup on this device. Restoring only adds what the ledger is missing and overwrites nothing.",
        ))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Action(s.pick("Xuất CSV", "Export CSV"), primary = false) {
                csvLauncher.launch("so-ky-su-${LocalDate.now()}.csv")
            }
            Action(s.pick("Sao lưu JSON", "Backup JSON"), primary = false) {
                jsonLauncher.launch("so-ky-su-backup-${LocalDate.now()}.json")
            }
        }
        if (months.isNotEmpty()) {
            Choice(s.pick("Báo cáo PDF của tháng", "PDF report for"), chosenMonth, months.map { it to "${it.takeLast(2)}/${it.take(4)}" }) { month = it }
            Action(s.pick("Xuất báo cáo PDF", "Export PDF report"), primary = false) { pdfLauncher.launch("so-ky-su-$chosenMonth.pdf") }
        }
        if (restoring) Quiet(s.pick("Đang khôi phục...", "Restoring..."))
        else Link(s.pick("Khôi phục từ tệp JSON", "Restore from a JSON file"), { restoreLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) })
        if (status.isNotBlank()) {
            Text(status, color = if (failed) Rose else JadeBright, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
