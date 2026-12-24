package vn.qltc.sokysu.widget

import android.appwidget.AppWidgetManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import vn.qltc.sokysu.ui.Action
import vn.qltc.sokysu.ui.Antique
import vn.qltc.sokysu.ui.Caption
import vn.qltc.sokysu.ui.Headline
import vn.qltc.sokysu.ui.Jade
import vn.qltc.sokysu.ui.LedgerPanel
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.Quiet
import vn.qltc.sokysu.ui.Segments

@Composable
fun WidgetPanel(modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val manager = remember { context.getSystemService(AppWidgetManager::class.java) }
    var hidden by remember { mutableStateOf(LedgerWidget.hidden(context)) }
    /** Many launchers cannot be asked, and some say yes and then refuse. */
    var byHand by remember { mutableStateOf(manager?.isRequestPinAppWidgetSupported != true) }
    LedgerPanel(modifier, accent = Jade) {
        Headline(s.pick("Widget màn hình chính", "Home screen widget"), size = 22)
        Quiet(s.pick("Xem hôm nay còn chi được bao nhiêu và ghi một khoản chỉ bằng một chạm. Widget luôn dùng sổ thật, không dùng sổ mẫu.",
            "See what you can still spend today and log an entry with one tap. The widget always uses your real ledger, never the sample."))
        Caption(s.pick("SỐ TIỀN TRÊN WIDGET", "AMOUNTS ON THE WIDGET"), Antique)
        Segments(listOf(false to s.pick("Hiện", "Show"), true to s.pick("Ẩn", "Hide")), hidden) { LedgerWidget.hide(context, it); hidden = it }
        if (hidden) Quiet(s.pick("Số tiền được che lại, các nút vẫn dùng được.", "Amounts are masked; the buttons still work."))
        if (byHand) Quiet(s.pick("Để thêm: nhấn giữ một chỗ trống trên màn hình chính, chọn Widget (Tiện ích) rồi tìm Sổ Ký Sự.",
            "To add it: touch and hold an empty spot on the home screen, choose Widgets and look for this app."))
        else Action(s.pick("Thêm widget", "Add widget")) { byHand = !manager.requestPinAppWidget(LedgerWidget.component(context), null, null) }
    }
}
