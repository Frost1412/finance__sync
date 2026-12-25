package vn.qltc.sokysu.khoi.widget

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import vn.qltc.sokysu.khoi.ControlBar
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSegmented
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.widget.LedgerWidget
import vn.qltc.sokysu.widget.WidgetKind

internal fun addByHand(s: AppStrings) = s.pick("Nhấn giữ một chỗ trống trên màn hình chính, chọn Widget (Tiện ích) rồi tìm Sổ Ký Sự.",
    "Touch and hold an empty spot on the home screen, choose Widgets and look for this app.")

@Composable
fun WidgetPanel(modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val manager = remember { context.getSystemService(AppWidgetManager::class.java) }
    var hidden by remember { mutableStateOf(LedgerWidget.hidden(context)) }
    /** Many launchers cannot be asked, and some say yes and then refuse. */
    var byHand by remember { mutableStateOf(manager?.isRequestPinAppWidgetSupported != true) }
    Column(modifier) {
        EfSection(s.pick("Widget màn hình chính", "Home screen widget"))
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            val amounts = s.pick("Số tiền trên widget", "Amounts on the widget")
            ControlBar(amounts) {
                EfSegmented(listOf(s.pick("Hiện", "Show"), s.pick("Ẩn", "Hide")), if (hidden) 1 else 0, { LedgerWidget.hide(context, it == 1); hidden = it == 1 }, amounts)
            }
            Text(s.pick("Chín kiểu widget, đặt bao nhiêu cái cũng được. Widget luôn dùng sổ thật, không dùng sổ mẫu.",
                "Nine kinds, place as many as you like. Widgets always use your real ledger, never the sample."),
                color = Ef.colors.textMuted, style = EfType.ui)
            if (byHand) Text(addByHand(s), color = Ef.colors.textMuted, style = EfType.ui)
            WidgetKind.entries.forEach { kind ->
                EfBar(kind.title(s), tail = if (byHand) null else EfIcons.ChevronRight,
                    note = if (byHand) null else s.pick("Thêm widget", "Add widget"),
                    onClick = if (byHand) null else ({
                        byHand = !manager.requestPinAppWidget(kind.component(context), null, null)
                    }))
            }
        }
    }
}
