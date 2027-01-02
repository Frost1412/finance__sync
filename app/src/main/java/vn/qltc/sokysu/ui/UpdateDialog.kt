package vn.qltc.sokysu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.UpdateState

@Composable
internal fun UpdateDialog(model: LedgerModel, s: AppStrings) {
    val state = model.updater.state.collectAsStateWithLifecycle().value
    val scope = rememberCoroutineScope()
    when (state) {
        UpdateState.Idle -> Unit
        UpdateState.Checking -> Dialog({ model.updater.dismiss() }, DialogProperties(usePlatformDefaultWidth = false)) {
            LedgerPanel(Modifier.padding(20.dp), accent = Antique) {
                Headline(s.pick("Kiểm tra cập nhật", "Checking for updates"), size = 21)
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = AntiqueBright, trackColor = OutlineInk)
                Quiet(s.pick("Đang kiểm tra trên GitHub…", "Checking GitHub…"))
            }
        }
        is UpdateState.UpToDate -> Dialog({ model.updater.dismiss() }, DialogProperties(usePlatformDefaultWidth = false)) {
            LedgerPanel(Modifier.padding(20.dp), accent = Jade) {
                Headline(s.pick("Đang ở bản mới nhất", "Up to date"), size = 21)
                Quiet(s.pick("Sổ Ký Sự v${state.version} là phiên bản mới nhất.", "Chronicle v${state.version} is the latest version."))
                BigAction(s.pick("Đóng", "OK"), onClick = { model.updater.dismiss() })
            }
        }
        is UpdateState.Available -> {
            val info = state.info
            Dialog({ model.updater.dismiss() }, DialogProperties(usePlatformDefaultWidth = false)) {
                LedgerPanel(Modifier.padding(20.dp), accent = Antique) {
                    Headline(s.pick("Có bản mới · v${info.version}", "Update · v${info.version}"), size = 22)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Quiet("v${model.updater.currentVersion()} → v${info.version}")
                        if (info.sizeBytes > 0L) Quiet("%.1f MB".format(info.sizeBytes / (1024f * 1024f)))
                    }
                    Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                        Text(
                            info.notes.ifBlank { s.pick("Phiên bản cập nhật mới từ GitHub.", "New release available on GitHub.") },
                            color = Paper, fontSize = 14.sp, lineHeight = 20.sp,
                        )
                    }
                    if (model.updater.needsInstallPermission()) Quiet(
                        s.pick("Android sẽ hỏi quyền cài bản cập nhật từ Sổ Ký Sự (1 lần đầu).", "Android will ask permission to install updates from Chronicle (first time only)."),
                    )
                    BigAction(s.pick("Cập nhật ngay", "Update now"), onClick = { scope.launch { model.updater.downloadAndInstall(info) } })
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Link(s.pick("Bỏ qua bản này", "Skip version"), { model.updater.skip(info.version) }, color = Muted)
                        Link(s.pick("Để sau", "Later"), { model.updater.dismiss() }, color = Paper)
                    }
                }
            }
        }
        is UpdateState.Downloading -> {
            val ratio = if (state.total > 0L) (state.downloaded.toFloat() / state.total.toFloat()).coerceIn(0f, 1f) else null
            Dialog({}, DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
                LedgerPanel(Modifier.padding(20.dp), accent = Antique) {
                    Headline(s.pick("Đang tải · v${state.info.version}", "Downloading · v${state.info.version}"), size = 21)
                    if (ratio != null) LinearProgressIndicator({ ratio }, Modifier.fillMaxWidth(), color = AntiqueBright, trackColor = OutlineInk)
                    else LinearProgressIndicator(Modifier.fillMaxWidth(), color = AntiqueBright, trackColor = OutlineInk)
                    val label = if (state.total > 0L) "%.1f / %.1f MB".format(state.downloaded / (1024f * 1024f), state.total / (1024f * 1024f))
                    else "%.1f MB".format(state.downloaded / (1024f * 1024f))
                    Quiet(s.pick("Đang tải và kiểm tra SHA-256 · $label", "Downloading and verifying SHA-256 · $label"))
                }
            }
        }
        is UpdateState.Error -> {
            val msg = when (state.message) {
                "network" -> s.pick("Không kết nối được GitHub để kiểm tra cập nhật.", "Could not reach GitHub to check for updates.")
                "sha" -> s.pick("Mã kiểm tra SHA-256 không khớp. Đã huỷ cài đặt để đảm bảo an toàn.", "SHA-256 verification failed. Install cancelled for safety.")
                else -> s.pick("Không tải được bản cập nhật. Thử lại sau nhé.", "Could not download the update. Please try again.")
            }
            Dialog({ model.updater.dismiss() }, DialogProperties(usePlatformDefaultWidth = false)) {
                LedgerPanel(Modifier.padding(20.dp), accent = Rose) {
                    Headline(s.pick("Lỗi cập nhật", "Update error"), size = 21)
                    Quiet(msg)
                    val retry = state.info
                    if (retry != null) BigAction(s.pick("Thử lại", "Retry"), onClick = { scope.launch { model.updater.downloadAndInstall(retry) } })
                    Link(s.pick("Đóng", "Close"), { model.updater.dismiss() }, color = Paper)
                }
            }
        }
    }
}
