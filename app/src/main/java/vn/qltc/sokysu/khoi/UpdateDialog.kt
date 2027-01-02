package vn.qltc.sokysu.khoi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.UpdateState
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfButton
import vn.qltc.sokysu.khoi.ef.EfDialog
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfProgress
import vn.qltc.sokysu.khoi.ef.EfTag
import vn.qltc.sokysu.khoi.ef.EfTagTone
import vn.qltc.sokysu.khoi.ef.EfTone
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.ui.AppStrings

@Composable
internal fun UpdateDialog(model: LedgerModel, s: AppStrings) {
    val state = model.updater.state.collectAsStateWithLifecycle().value
    val scope = rememberCoroutineScope()
    when (state) {
        UpdateState.Idle -> Unit
        UpdateState.Checking -> EfDialog(
            s.pick("Kiểm tra cập nhật", "Checking for updates"),
            { model.updater.dismiss() },
            closable = false,
            actions = { EfButton(s.pick("Đóng", "Close"), { model.updater.dismiss() }, Modifier.weight(1f), EfIcons.Close, EfTone.Tertiary) },
        ) {
            EfProgress(s.pick("Đang kiểm tra trên GitHub…", "Checking GitHub…"), null)
        }
        is UpdateState.UpToDate -> EfDialog(
            s.pick("Đang ở bản mới nhất", "Up to date"),
            { model.updater.dismiss() },
            actions = { EfButton(s.pick("Đóng", "OK"), { model.updater.dismiss() }, Modifier.weight(1f), EfIcons.Check) },
        ) {
            Text(s.pick("Sổ Ký Sự v${state.version} là phiên bản mới nhất.", "Chronicle v${state.version} is the latest version."), style = EfType.ui)
        }
        is UpdateState.Available -> {
            val info = state.info
            EfDialog(
                s.pick("Có bản mới · v${info.version}", "Update · v${info.version}"),
                { model.updater.dismiss() },
                actions = {
                    EfButton(s.pick("Để sau", "Later"), { model.updater.dismiss() }, Modifier.weight(1f), EfIcons.Close, EfTone.Tertiary)
                    EfButton(s.pick("Cập nhật", "Update"), { scope.launch { model.updater.downloadAndInstall(info) } }, Modifier.weight(1f), EfIcons.Download)
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        EfTag("v${model.updater.currentVersion()} → v${info.version}", tone = EfTagTone.Quiet)
                        if (info.sizeBytes > 0L) Text(formatMb(info.sizeBytes), color = Ef.colors.textMuted, style = EfType.ui)
                    }
                    Text(
                        info.notes.ifBlank { s.pick("Phiên bản cập nhật mới từ GitHub.", "New release available on GitHub.") },
                        style = EfType.ui,
                    )
                    if (model.updater.needsInstallPermission()) Text(
                        s.pick("Android sẽ hỏi quyền cho phép cài bản cập nhật từ Sổ Ký Sự (1 lần đầu).", "Android will ask permission to install updates from Chronicle (first time only)."),
                        color = Ef.colors.textMuted, style = EfType.ui,
                    )
                    EfButton(s.pick("Bỏ qua bản này", "Skip this version"), { model.updater.skip(info.version) }, Modifier.fillMaxWidth(), EfIcons.SkipNext, EfTone.Tertiary)
                }
            }
        }
        is UpdateState.Downloading -> {
            val ratio = if (state.total > 0L) (state.downloaded.toFloat() / state.total.toFloat()).coerceIn(0f, 1f) else null
            val value = if (ratio != null) "${(ratio * 100).toInt()}%" else null
            val hint = if (state.total > 0L) "${formatMb(state.downloaded)} / ${formatMb(state.total)}" else formatMb(state.downloaded)
            EfDialog(
                s.pick("Đang tải · v${state.info.version}", "Downloading · v${state.info.version}"),
                {},
                closable = false,
                actions = { EfButton(s.pick("Đang tải…", "Downloading…"), {}, Modifier.weight(1f), EfIcons.Download, enabled = false) },
            ) {
                EfProgress(s.pick("Đang tải và kiểm tra SHA-256", "Downloading and verifying SHA-256"), ratio, value = value, hint = hint)
            }
        }
        is UpdateState.Error -> {
            val msg = when (state.message) {
                "network" -> s.pick("Không kết nối được GitHub để kiểm tra cập nhật.", "Could not reach GitHub to check for updates.")
                "sha" -> s.pick("Mã kiểm tra SHA-256 không khớp. Đã huỷ cài đặt để đảm bảo an toàn.", "SHA-256 verification failed. Install cancelled for safety.")
                else -> s.pick("Không tải được bản cập nhật. Thử lại sau nhé.", "Could not download the update. Please try again.")
            }
            EfDialog(
                s.pick("Lỗi cập nhật", "Update error"),
                { model.updater.dismiss() },
                actions = {
                    EfButton(s.pick("Đóng", "Close"), { model.updater.dismiss() }, Modifier.weight(1f), EfIcons.Close, EfTone.Tertiary)
                    val retry = state.info
                    if (retry != null) EfButton(s.pick("Thử lại", "Retry"), { scope.launch { model.updater.downloadAndInstall(retry) } }, Modifier.weight(1f), EfIcons.Refresh)
                },
            ) {
                Text(msg, style = EfType.ui)
            }
        }
    }
}

internal fun formatMb(bytes: Long): String = "%.1f MB".format(bytes / (1024f * 1024f))
