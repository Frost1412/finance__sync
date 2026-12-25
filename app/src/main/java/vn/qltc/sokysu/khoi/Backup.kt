package vn.qltc.sokysu.khoi

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.OutputStream
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.ReportPdf
import vn.qltc.sokysu.Snapshot
import vn.qltc.sokysu.data.Backup
import vn.qltc.sokysu.data.decodeBackup
import vn.qltc.sokysu.data.exportBackupJson
import vn.qltc.sokysu.data.exportCsv
import vn.qltc.sokysu.data.monthReport
import vn.qltc.sokysu.khoi.ef.*
import vn.qltc.sokysu.ui.LocalStrings

@Composable
internal fun ExportPanel(state: Snapshot, restore: suspend (Backup) -> Int) {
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

    EfSection(s.pick("Sao lưu & xuất dữ liệu", "Backup & export"))
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        Text(s.pick(
            "Lưu bảng CSV (mở được bằng Excel) hoặc bản sao lưu JSON ngay trên máy. Khôi phục chỉ thêm những gì sổ còn thiếu, không ghi đè.",
            "Save a CSV spreadsheet or a full JSON backup on this device. Restoring only adds what the ledger is missing and overwrites nothing.",
        ), Modifier.padding(bottom = 8.dp), color = Ef.colors.textMuted, style = EfType.ui)
        EfBar(s.pick("Xuất CSV", "Export CSV"), icon = EfIcons.Table, tail = EfIcons.ChevronRight, onClick = {
            csvLauncher.launch("so-ky-su-${LocalDate.now()}.csv")
        })
        EfBar(s.pick("Sao lưu JSON", "Backup JSON"), icon = EfIcons.Save, tail = EfIcons.ChevronRight, onClick = {
            jsonLauncher.launch("so-ky-su-backup-${LocalDate.now()}.json")
        })
        EfBar(
            if (restoring) s.pick("Đang khôi phục...", "Restoring...") else s.pick("Khôi phục từ tệp JSON", "Restore from a JSON file"),
            icon = EfIcons.Download, tail = EfIcons.ChevronRight, enabled = !restoring,
            onClick = { restoreLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
        )
        if (months.isNotEmpty()) {
            var choosing by rememberSaveable { mutableStateOf(false) }
            val label = s.pick("Báo cáo PDF của tháng", "PDF report for")
            ControlBar(label) {
                EfPill("${chosenMonth.takeLast(2)}/${chosenMonth.take(4)}", label, { choosing = true }, Modifier.padding(vertical = 7.dp))
            }
            if (choosing) EfChoiceSheet(
                label, months.map { EfOption(it, "${it.takeLast(2)}/${it.take(4)}") }, chosenMonth,
                { month = it; choosing = false }, { choosing = false },
            )
            EfBar(s.pick("Xuất báo cáo PDF", "Export PDF report"), icon = EfIcons.File, tail = EfIcons.ChevronRight, onClick = {
                pdfLauncher.launch("so-ky-su-$chosenMonth.pdf")
            })
        }
        if (status.isNotBlank()) Text(status, color = if (failed) Ef.colors.dangerText else Ef.colors.successText, style = EfType.uiStrong)
    }
}
