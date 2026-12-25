package vn.qltc.sokysu.khoi

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import vn.qltc.sokysu.AppLock
import vn.qltc.sokysu.khoi.ef.*
import vn.qltc.sokysu.khoi.ef.EfFooter
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.contourImage
import vn.qltc.sokysu.khoi.ef.drawSlab
import vn.qltc.sokysu.khoi.ef.efHatch
import vn.qltc.sokysu.khoi.ef.efPage
import vn.qltc.sokysu.ui.AppLang
import vn.qltc.sokysu.ui.LocalLock
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.stringsFor

@Composable
fun LockCover(unlock: () -> Unit) {
    val lang = AppLang.saved(LocalContext.current)
    val s = stringsFor(lang)
    EfTheme(isSystemInDarkTheme(), if (lang == AppLang.EN) EfStrings.English else EfStrings.Vietnamese) {
        Column(Modifier.fillMaxSize().efPage()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().lockSlab(), Alignment.Center) {
                Icon(EfIcons.Lock, null, Modifier.statusBarsPadding().offset(y = (-18).dp).size(minOf(maxWidth * .6f, maxHeight * .52f)), EfFill.ink)
            }
            Column(Modifier.padding(horizontal = EfSpace.gutter).padding(top = 6.dp, bottom = 26.dp), Arrangement.spacedBy(8.dp)) {
                Text(s.pick("Sổ đang khóa", "The ledger is locked"), style = EfType.display)
                Text(
                    s.pick("Dùng vân tay, khuôn mặt hoặc mã khóa màn hình của máy.", "Use the fingerprint, face or screen lock of this phone."),
                    color = Ef.colors.textMuted, style = EfType.body,
                )
            }
            EfFooter { EfButton(s.pick("Mở khóa", "Unlock"), unlock, Modifier.weight(1f), EfIcons.Lock, size = EfSize.Large) }
        }
    }
}

/** The slab of a whole stage: from edge to edge at the top, its foot cut at a slant. */
private fun Modifier.lockSlab(): Modifier = drawWithCache {
    val slab = Path().apply { lineTo(size.width, 0f); lineTo(size.width, size.height * .82f); lineTo(0f, size.height * .97f); close() }
    val hatch = (this as Density).efHatch(Color.Black.copy(alpha = .06f))
    val lines = contourImage(size, 420.dp.toPx(), 1f, 0f, null)
    val tint = ColorFilter.tint(EfFill.ink.copy(alpha = .2f))
    onDrawBehind {
        drawSlab(slab, hatch)
        clipPath(slab) { lines?.let { drawImage(it, colorFilter = tint) } }
    }
}

@Composable
internal fun LockSettings() {
    val s = LocalStrings.current
    val context = LocalContext.current
    val change = LocalLock.current ?: return
    var on by remember { mutableStateOf(AppLock.chosen(context)) }
    var possible by remember { mutableStateOf(AppLock.available(context)) }
    LifecycleResumeEffect(context) {
        possible = AppLock.available(context)
        on = AppLock.chosen(context)
        onPauseOrDispose {}
    }
    EfSwitchBar(s.pick("Khóa ứng dụng", "App lock"), on, { wanted ->
        change(wanted) { if (it) on = wanted }
    }, Modifier.heightIn(min = CONTROL_BAR), enabled = possible || on)
    Text(when {
        !possible && on -> s.pick("Máy đã bỏ khóa màn hình nên sổ tạm thời không khóa. Đặt lại khóa màn hình để sổ khóa trở lại.",
            "The phone no longer has a screen lock, so the ledger is open for now. Set one again and the ledger locks again.")
        !possible -> s.pick("Đặt mã PIN, hình vẽ hoặc vân tay cho máy trước, rồi quay lại đây để bật.",
            "Set a PIN, pattern or fingerprint for the phone first, then come back to turn this on.")
        on -> s.pick("Rời app quá một phút thì phải mở khóa lại. Nội dung không hiện trong màn hình đa nhiệm và không chụp được màn hình.",
            "Asks again after a minute away. Recents show nothing and screenshots are blocked.")
        else -> s.pick("Hỏi vân tay, khuôn mặt hoặc mã khóa của máy khi mở sổ. App không lưu mật khẩu riêng.",
            "Asks for the fingerprint, face or screen lock of the phone. The app keeps no password of its own.")
    }, color = Ef.colors.textMuted, style = EfType.ui)
    if (on) Text(s.pick("Widget nằm ngoài khóa này. Muốn kín hơn, chọn Ẩn số tiền ở mục Widget.",
        "Widgets are outside this lock. For more privacy, hide their amounts under Widgets."), color = Ef.colors.textMuted, style = EfType.ui)
}
