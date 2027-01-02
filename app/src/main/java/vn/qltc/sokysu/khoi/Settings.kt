package vn.qltc.sokysu.khoi

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.Reminder
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.SyncState
import vn.qltc.sokysu.data.Backup
import vn.qltc.sokysu.data.Connection
import vn.qltc.sokysu.data.FAILED
import vn.qltc.sokysu.data.NumberStyle
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.SyncLog
import vn.qltc.sokysu.data.currencyChoices
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfAlert
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfEmptyLine
import vn.qltc.sokysu.khoi.ef.EfFill
import vn.qltc.sokysu.khoi.ef.EfHeader
import vn.qltc.sokysu.khoi.ef.EfHeaderButton
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfMood
import vn.qltc.sokysu.khoi.ef.EfNumber
import vn.qltc.sokysu.khoi.ef.EfNumberTone
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfTab
import vn.qltc.sokysu.khoi.ef.EfTabRail
import vn.qltc.sokysu.khoi.ef.EfTag
import vn.qltc.sokysu.khoi.ef.EfTagTone
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.khoi.ef.EfWaiting
import vn.qltc.sokysu.khoi.ef.EfWatermark
import vn.qltc.sokysu.khoi.ef.efBleed
import vn.qltc.sokysu.khoi.ef.efRim
import vn.qltc.sokysu.khoi.ef.efSlab
import vn.qltc.sokysu.khoi.ef.tabular
import vn.qltc.sokysu.khoi.widget.WidgetPanel
import vn.qltc.sokysu.khoi.widget.addByHand
import vn.qltc.sokysu.rememberTurn
import vn.qltc.sokysu.appMotion
import vn.qltc.sokysu.turning
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.reduceMotionHint
import vn.qltc.sokysu.ui.reduceMotionTitle

class SettingsActions(
    val language: (AppLang) -> Unit, val skin: (Skin) -> Unit, val connect: () -> Unit, val syncNow: () -> Unit, val demo: () -> Unit, val exitDemo: () -> Unit,
    val guide: () -> Unit, val cards: () -> Unit,
    /** Sets the currency totals are reported in. */
    val report: (String) -> Unit,
    /** Opens the form for the rate of one currency. */
    val rate: (String) -> Unit,
    val numbers: NumberStyle = NumberStyle.DOTS, val setNumbers: (NumberStyle) -> Unit = {}, val categories: () -> Unit = {},
    /** Adds what the ledger is missing from a backup and says how many entries that were. */
    val restore: suspend (Backup) -> Int = { 0 },
    val appVersion: String = "",
    val checkUpdate: (() -> Unit)? = null,
)

private enum class Topic { GENERAL, MONEY, SYNC, LEDGER }

private fun Topic.tab(s: AppStrings) = when (this) {
    Topic.GENERAL -> EfTab(s.pick("Chung", "General"), EfIcons.Settings)
    Topic.MONEY -> EfTab(s.pick("Tiền tệ", "Currency"), EfIcons.Coins)
    Topic.SYNC -> EfTab(s.syncedStatus, EfIcons.Refresh)
    Topic.LEDGER -> EfTab(s.pick("Sổ", "Ledger"), EfIcons.Book)
}

@Composable
fun SettingsScreen(state: Snapshot, view: Overview, sync: SyncState, connection: Connection?, lang: AppLang, act: SettingsActions, back: () -> Unit) {
    val s = LocalStrings.current
    var topic by rememberSaveable { mutableStateOf(Topic.GENERAL) }
    var explaining by rememberSaveable { mutableStateOf(false) }
    val tabs = remember(s) { Topic.entries.map { it.tab(s) } }
    val choices = remember(s) { Choices(s) }
    val fit = rememberGroupFit(choices.all)
    Column(Modifier.fillMaxSize()) {
        EfHeader(s.settingsTitle, leading = { EfHeaderButton(EfIcons.ArrowLeft, s.back, back) }, below = 3.dp) {
            EfHeaderButton(EfIcons.Help, s.pick("Giải thích các mục", "What these settings do"), { explaining = true })
        }
        EfTabRail(tabs, topic.ordinal, { topic = Topic.entries[it] })
        Box(Modifier.weight(1f).fillMaxWidth()) {
            EfWatermark(tabs[topic.ordinal].icon, Modifier.align(Alignment.BottomEnd).offset(30.dp, (-4).dp))
            val turn = rememberTurn(topic.ordinal)
            key(topic) {
                LazyColumn(Modifier.fillMaxSize().turning(turn), contentPadding = PaddingValues(start = EfSpace.gutter, end = EfSpace.gutter, bottom = 30.dp)) {
                    when (topic) {
                        Topic.GENERAL -> item { General(lang, choices, fit, act) }
                        Topic.MONEY -> item { Money(view, choices.rates, fit, act.report, act.rate) }
                        Topic.SYNC -> syncing(state, sync, connection != null, act, s)
                        Topic.LEDGER -> item { Ledger(state, act) }
                    }
                }
            }
        }
    }
    if (explaining) EfSheet(s.pick("Giải thích", "What this does"), { explaining = false }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            topic.explained(s).forEach { (name, text) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(name, style = EfType.barStrong)
                    Text(text, color = Ef.colors.textMuted, style = EfType.ui)
                }
            }
        }
    }
}

/** Everything the bars themselves have no room for. */
private fun Topic.explained(s: AppStrings): List<Pair<String, String>> = when (this) {
    Topic.GENERAL -> listOf(
        s.pick("Ngôn ngữ", "Language") to s.languageHint,
        s.reduceMotionTitle to s.reduceMotionHint,
        s.pick("Nhắc chốt sổ", "Evening reminder") to s.pick("Một thông báo mỗi tối nếu bạn chưa chốt sổ hoặc có hóa đơn sắp đến hạn. Không hiện số tiền trên màn hình khóa.",
            "One notification each evening if today is open or a bill is due soon. No amounts on the lock screen."),
        s.pick("Widget", "Widget") to s.pick("Xem hôm nay còn chi được bao nhiêu và ghi một khoản chỉ bằng một chạm. Widget luôn dùng sổ thật, không dùng sổ mẫu.",
            "See what you can still spend today and log an entry with one tap. The widget always uses your real ledger, never the sample."),
        s.pick("Ẩn số tiền", "Hiding amounts") to s.pick("Số tiền được che lại, các nút vẫn dùng được.", "Amounts are masked; the buttons still work."),
        s.pick("Thêm widget bằng tay", "Adding the widget by hand") to addByHand(s),
        s.pick("Sửa widget", "Changing a widget") to s.pick("Chọn widget hiện gì, xếp danh sách và chọn nút. Mỗi widget có cài đặt riêng. Tùy máy, nhấn giữ widget trên màn hình chính cũng mở được.",
            "Choose what it shows, arrange its list and pick its buttons. Each widget has its own settings. On some phones, touching and holding the widget opens them too."),
    )
    Topic.MONEY -> listOf(
        s.pick("Tỷ giá", "Rates") to s.pick("Tỷ giá nhập tay hoặc tham khảo dùng cho mọi ngày và chỉ lưu trên máy này.",
            "Manual and reference rates apply to every day and stay on this device."),
    )
    Topic.SYNC -> listOf(s.sheetsTitle to s.sheetsConnectedHint)
    Topic.LEDGER -> listOf(
        s.paymentMethodsTitle to s.paymentMethodsHint, s.demoTitle to s.demoHint,
        s.pick("Hướng dẫn", "Guide") to s.pick("Đi lại các bước lúc mới cài. Sổ và thiết lập giữ nguyên, trừ thứ bạn đổi.",
            "Walk through the first steps again. Your ledger and settings stay as they are unless you change them."),
    )
}

/** Every choice on these pages, so that their buttons are equally wide on all of them. */
private class Choices(s: AppStrings) {
    val language = Group(s.pick("Ngôn ngữ", "Language"), LANGUAGES.map(AppLang::nativeName))
    val look = Group(s.pick("Kiểu giao diện", "Skin"), Skin.entries.map { it.title(s) })
    val numbers = Group(s.pick("Cách viết số", "Number format"), listOf("1.234,56", "1,234.56"))
    val motion = switchGroup(s.reduceMotionTitle, s)
    val reminder = switchGroup(s.pick("Nhắc chốt sổ", "Evening reminder"), s)
    val lock = switchGroup(s.pick("Khóa ứng dụng", "App lock"), s)
    val amounts = Group(s.pick("Số tiền trên widget", "Amounts on the widget"), listOf(s.pick("Hiện", "Show"), s.pick("Ẩn", "Hide")))
    val rates = switchGroup(s.pick("Tự cập nhật tỷ giá", "Automatic rates"), s)
    val all = listOf(language, look, numbers, motion, reminder, lock, amounts, rates)
}

private val LANGUAGES = listOf(AppLang.VI, AppLang.EN)
private val NUMBERS = listOf(NumberStyle.DOTS, NumberStyle.COMMAS)

@Composable
private fun General(lang: AppLang, choices: Choices, fit: GroupFit, act: SettingsActions) = Column {
    val s = LocalStrings.current
    val motion = appMotion()
    EfSection(s.pick("Giao diện và nhắc nhở", "Look and reminder"))
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        GroupBar(choices.language, LANGUAGES.indexOf(lang), fit) { act.language(LANGUAGES[it]) }
        GroupBar(choices.look, Skin.BLOCK.ordinal, fit) { act.skin(Skin.entries[it]) }
        GroupBar(choices.numbers, NUMBERS.indexOf(act.numbers), fit) { act.setNumbers(NUMBERS[it]) }
        SwitchBar(choices.motion, motion.reduced, fit, change = motion::setReducedMotion)
        ReminderBars(choices.reminder, fit)
        LockSettings(choices.lock, fit)
    }
    WidgetPanel(choices.amounts, fit)
    act.checkUpdate?.let { check ->
        EfSection(s.pick("Cập nhật", "Updates"))
        EfBar(
            s.pick("Kiểm tra cập nhật", "Check for updates"),
            note = act.appVersion.takeIf { it.isNotBlank() }?.let { "v$it" }.orEmpty(),
            tail = EfIcons.Download,
            onClick = check,
        )
    }
}

@Composable
private fun ReminderBars(group: Group, fit: GroupFit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var time by remember { mutableStateOf(Reminder.time(context)) }
    /** Kept while the reminder is off, so switching it back on brings the same hour. */
    var usual by remember { mutableStateOf(time ?: LocalTime.of(21, 0)) }
    var allowed by remember { mutableStateOf(Reminder.allowed(context)) }
    var refused by remember { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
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
    SwitchBar(group, time != null, fit) { on ->
        if (!on) save(null) else if (Reminder.allowed(context)) save(usual) else ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val hour = s.pick("Giờ nhắc", "Reminder time")
    time?.let { ControlBar(hour, fit = fit) { ListPill(it.toString(), hour) { choosing = true } } }
    if (!allowed && (refused || time != null)) EfAlert(
        s.pick("Android đang chặn thông báo. Bật lại trong Cài đặt của máy → Ứng dụng → Sổ Ký Sự → Thông báo.",
            "Android is blocking notifications. Allow them in system Settings → Apps → Sổ Ký Sự → Notifications."),
        EfMood.Warning,
    )
    if (choosing) PickTime(usual, { choosing = false }) { save(it); choosing = false }
}

/** What reports are written in, and what every other currency is worth in it. */
@Composable
private fun Money(view: Overview, auto: Group, fit: GroupFit, report: (String) -> Unit, rate: (String) -> Unit) = Column {
    val s = LocalStrings.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    val others = remember(view) {
        (listOf("EUR", "VND") + view.currencies + (view.otherBudgets + view.categoryBudgets).map { it.goal.currency } +
            view.exchange.rates.flatMap { listOf(it.currency, it.against) }).distinct() - view.currency
    }
    val title = s.pick("Báo cáo tính bằng", "Reports are written in")
    Box(Modifier.padding(top = 12.dp).efBleed().fillMaxWidth().heightIn(min = 232.dp).efSlab(.7f, .46f)) {
        LabelScale(1f) { EfNumber(view.currency, title.uppercase(), Modifier.padding(start = 28.dp, top = 32.dp), 88.dp) }
        ListPill(
            s.pick("Đổi", "Change"), s.pick("Đổi loại tiền, đang là ${view.currency}", "Change currency, now ${view.currency}"),
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 12.dp).width(132.dp), muted = true,
        ) { choosing = true }
    }
    EfSection(s.pick("Tỷ giá", "Rates"))
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) { others.forEach { RateRow(it, view.exchange, rate) } }
    AutoRates(auto, fit)
    if (choosing) CurrencySheet(view.currency, currencyChoices(view.currencies), { choosing = false }) { choosing = false; report(it) }
}

private fun LazyListScope.syncing(state: Snapshot, sync: SyncState, linked: Boolean, act: SettingsActions, s: AppStrings) {
    if (state.demo) return item("demo") {
        EfWaiting(
            s.pick("Đang mở sổ mẫu", "The sample ledger is open"), Modifier.padding(top = 40.dp),
            s.pick("Sổ mẫu chỉ nằm trên máy này và không gửi lên Google Sheets.", "It stays on this device and is never sent to Google Sheets."),
            action = s.exitDemo, actionIcon = EfIcons.ArrowRight, onAction = act.exitDemo,
        )
    }
    item("status") { SyncStatus(state.pending, sync, linked, act) }
    if (linked) item("connection") { EfBar(s.editConnection, Modifier.padding(top = 14.dp), EfIcons.Link, tail = EfIcons.ChevronRight, onClick = act.connect) }
    item("log") { EfSection(s.syncLogSection) }
    if (state.logs.isEmpty()) item("log-empty") { EfEmptyLine(s.syncLogEmpty) }
    // Only the latest failure stands out; a week without a network would otherwise turn the whole list over.
    val alarm = state.logs.firstOrNull { it.status == FAILED }?.id
    items(state.logs, key = { "log-" + it.id }) { LogBar(it, it.id == alarm) }
}

/** How much has not been sent yet, and the one button that does something about it. */
@Composable
private fun SyncStatus(pending: Int, sync: SyncState, linked: Boolean, act: SettingsActions) {
    val s = LocalStrings.current
    BoxWithConstraints(Modifier.padding(top = 12.dp).efBleed().fillMaxWidth().heightIn(min = 232.dp).efSlab(.53f, .44f, mirrored = true)) {
        val number = "$pending"
        // The label has to stay on the yellow as well, whatever the text setting.
        LabelScale(1f) { EfNumber(
            number, s.pick("THAY ĐỔI CHỜ GỬI", "PENDING CHANGES"),
            Modifier.padding(start = 26.dp, top = 30.dp).widthIn(max = maxOf(maxWidth * .49f - 32.dp, 142.dp * LocalDensity.current.fontScale)),
            // Dark digits must stay on the yellow, whatever their number.
            when (number.length) { 1, 2 -> 124.dp; 3 -> 84.dp; else -> 60.dp }, EfNumberTone.OnSlab,
        ) }
        Column(
            Modifier.align(Alignment.BottomEnd).padding(start = 8.dp, end = 16.dp, top = 16.dp, bottom = 16.dp).widthIn(max = maxWidth * .52f - 16.dp), horizontalAlignment = Alignment.End,
        ) {
            Text(s.sheetsTitle, style = EfType.ui)
            Text(connectionState(linked, s), style = EfType.title, textAlign = TextAlign.End)
            val word = if (sync.running || sync.message.isBlank()) s.sheetsDisconnectedHint.substringAfter(". ").takeUnless { linked } else s.syncMessage(sync.message)
            word?.let { Text(it, color = Ef.colors.textMuted, style = EfType.ui, textAlign = TextAlign.End) }
            EfButton(
                if (!linked) s.connect else if (sync.running) s.syncingDots else s.syncNow, if (linked) act.syncNow else act.connect,
                Modifier.padding(top = 12.dp), if (linked) EfIcons.Refresh else EfIcons.Link, EfTone.Secondary, busy = linked && sync.running,
            )
        }
    }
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

/** One sync run on one line; pressing it shows the full time and message. */
@Composable
private fun LogBar(log: SyncLog, alarm: Boolean) {
    val s = LocalStrings.current
    val colors = Ef.colors
    var open by remember { mutableStateOf(false) }
    val failed = log.status == FAILED
    val icon = if (log.direction == "PUSH") EfIcons.ArrowUp else EfIcons.ArrowDown
    val at = log.at()
    val today = LocalDate.now()
    val time = if (at.toLocalDate() == today) at.format(CLOCK) else dayStamp(at.toLocalDate(), today)
    val line = Modifier.padding(bottom = EfSpace.bars)
    if (!failed) EfBar(log.summary(s), line, icon, onClick = { open = true }) {
        Row(Modifier.padding(end = 4.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Text(time, color = colors.textMuted, style = EfType.ui.tabular(), maxLines = 1)
            Icon(EfIcons.Check, s.successBadge, Modifier.size(14.dp), colors.successText)
        }
    } else Row(
        line.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 48.dp).clickable(role = Role.Button) { open = true }
            .background(if (alarm) colors.selected else colors.bar).efRim(if (alarm) colors.controlRim else colors.barRim),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (alarm) colors.selectedText else colors.text
        Box(Modifier.width(46.dp).fillMaxHeight().background(EfFill.dangerDeep), Alignment.Center) { Icon(icon, s.failedBadge, Modifier.size(22.dp), EfFill.white) }
        Text(
            s.syncMessage(log.message).ifBlank { log.summary(s) }, Modifier.weight(1f).padding(start = 14.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            color = ink, style = EfType.bar, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(time, Modifier.padding(end = 12.dp), color = if (alarm) ink else colors.textMuted, style = EfType.uiStrong.tabular(), maxLines = 1)
        Icon(EfIcons.ChevronRight, null, Modifier.padding(end = 12.dp).size(14.dp), if (alarm) ink else colors.textMuted)
    }
    if (open) EfSheet(if (log.direction == "PUSH") s.pushDirection else s.pullDirection, { open = false }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EfTag(if (failed) s.failedBadge else s.successBadge, tone = if (failed) EfTagTone.Danger else EfTagTone.Success)
            Text(at.format(MOMENT), style = EfType.bar.tabular())
            if (log.preview.any(Char::isDigit)) Text(log.summary(s), style = EfType.bar)
            if (log.message.isNotBlank()) Text(s.syncMessage(log.message), style = EfType.bar)
        }
    }
}

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")
private val MOMENT = DateTimeFormatter.ofPattern("dd.MM.yyyy · HH:mm")

@Composable
private fun Ledger(state: Snapshot, act: SettingsActions) = Column {
    val s = LocalStrings.current
    var licence by rememberSaveable { mutableStateOf(false) }
    EfSection(s.pick("Sổ và thẻ", "Ledger and cards"))
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        EfBar(s.manageCards, icon = EfIcons.CreditCard, note = "${state.cards.size}", tail = EfIcons.ChevronRight, onClick = act.cards)
        EfBar(s.pick("Danh mục", "Categories"), icon = EfIcons.Grid, tail = EfIcons.ChevronRight, onClick = act.categories)
        EfBar(if (state.demo) s.exitDemo else s.openDemo, icon = EfIcons.Book, tail = EfIcons.ChevronRight, onClick = if (state.demo) act.exitDemo else act.demo)
        if (!state.demo) EfBar(s.pick("Xem lại hướng dẫn", "Show the guide again"), icon = EfIcons.Help, tail = EfIcons.ChevronRight, onClick = act.guide)
        EfBar(s.pick("Phông chữ HarmonyOS Sans", "HarmonyOS Sans font"), icon = EfIcons.TextSize, tail = EfIcons.ChevronRight, onClick = { licence = true })
    }
    if (!state.demo) ExportPanel(state, act.restore)
    if (licence) FontLicence { licence = false }
}

/** The typeface may only be shipped together with its licence, readable in the app. */
@Composable
private fun FontLicence(close: () -> Unit) {
    val assets = LocalContext.current.assets
    val text by produceState("") {
        value = withContext(Dispatchers.IO) { assets.open("licenses/HarmonyOS_Sans-LICENSE.txt").bufferedReader().use { it.readText() } }.trimEnd('\u0000', ' ', '\n', '\r')
    }
    EfSheet("HarmonyOS Sans", close) { Text(text, color = Ef.colors.textMuted, style = EfType.ui) }
}
