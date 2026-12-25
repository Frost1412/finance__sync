package vn.qltc.sokysu.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import vn.qltc.sokysu.AppLock
import vn.qltc.sokysu.Gate

/** Changes the lock after the owner of the phone confirmed it. Null in previews and tests. */
internal val LocalLock = staticCompositionLocalOf<((Boolean, (Boolean) -> Unit) -> Unit)?> { null }

/** Keeps the app running underneath, so an entry that was half typed is still there after unlocking. */
@Composable
fun LockedApp(gate: Gate, secure: () -> Unit, cover: @Composable (unlock: () -> Unit) -> Unit = { LedgerTheme { Cover(it) } }, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val change = { on: Boolean, done: (Boolean) -> Unit ->
        gate.confirm { sure ->
            if (sure) { AppLock.choose(context, on); secure() }
            done(sure)
        }
    }
    // Not drawn at all while locked: the window below may show up a moment later than this one.
    Box(Modifier.fillMaxSize().drawWithContent { if (!gate.locked) drawContent() }) {
        CompositionLocalProvider(LocalLock provides change, content = content)
    }
    // Its own window, so it also covers forms that are open.
    if (gate.locked) Dialog(
        { (context as? Activity)?.moveTaskToBack(true) },
        DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) { cover(gate::unlock) }
}

@Composable
private fun Cover(unlock: () -> Unit) {
    val s = stringsFor(AppLang.saved(LocalContext.current))
    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 420.dp).padding(28.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            DiamondIconCrest("lock", AntiqueBright, Modifier.size(92.dp))
            Headline(s.pick("Sổ đang khóa", "The ledger is locked"), size = 27)
            Quiet(s.pick("Dùng vân tay, khuôn mặt hoặc mã khóa màn hình của máy.", "Use the fingerprint, face or screen lock of this phone."))
            BigAction(s.pick("Mở khóa", "Unlock"), onClick = unlock)
        }
    }
}

@Composable
fun LockPanel(modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val change = LocalLock.current ?: return
    var on by remember { mutableStateOf(AppLock.chosen(context)) }
    val possible = AppLock.available(context)
    LedgerPanel(modifier, accent = Antique) {
        Headline(s.pick("Khóa ứng dụng", "App lock"), size = 22)
        Quiet(when {
            !possible && on -> s.pick("Máy đã bỏ khóa màn hình nên sổ tạm thời không khóa. Đặt lại khóa màn hình để sổ khóa trở lại.",
                "The phone no longer has a screen lock, so the ledger is open for now. Set one again and the ledger locks again.")
            !possible -> s.pick("Đặt mã PIN, hình vẽ hoặc vân tay cho máy trước, rồi quay lại đây để bật.",
                "Set a PIN, pattern or fingerprint for the phone first, then come back to turn this on.")
            on -> s.pick("Rời app quá một phút thì phải mở khóa lại. Nội dung không hiện trong màn hình đa nhiệm và không chụp được màn hình.",
                "Asks again after a minute away. Recents show nothing and screenshots are blocked.")
            else -> s.pick("Hỏi vân tay, khuôn mặt hoặc mã khóa của máy khi mở sổ. App không lưu mật khẩu riêng.",
                "Asks for the fingerprint, face or screen lock of the phone. The app keeps no password of its own.")
        })
        if (on) Quiet(s.pick("Widget nằm ngoài khóa này. Muốn kín hơn, chọn Ẩn số tiền ở mục Widget.",
            "Widgets are outside this lock. For more privacy, hide their amounts under Widgets."))
        if (possible || on) Segments(listOf(false to s.pick("Tắt", "Off"), true to s.pick("Bật", "On")), on) { wanted ->
            if (wanted != on) change(wanted) { if (it) on = wanted }
        }
    }
}
