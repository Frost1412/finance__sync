package vn.qltc.sokysu.khoi.widget

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import vn.qltc.sokysu.khoi.CONTROL_BAR
import vn.qltc.sokysu.khoi.FLAME
import vn.qltc.sokysu.khoi.Group
import vn.qltc.sokysu.khoi.GroupBar
import vn.qltc.sokysu.khoi.GroupFit
import vn.qltc.sokysu.khoi.Pairs
import vn.qltc.sokysu.khoi.Tile
import vn.qltc.sokysu.khoi.ef.Ef
import vn.qltc.sokysu.khoi.ef.EfBar
import vn.qltc.sokysu.khoi.ef.EfIcons
import vn.qltc.sokysu.khoi.ef.EfSection
import vn.qltc.sokysu.khoi.ef.EfSheet
import vn.qltc.sokysu.khoi.ef.EfSpace
import vn.qltc.sokysu.khoi.ef.EfType
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.widget.LedgerWidget
import vn.qltc.sokysu.widget.WidgetKind

internal fun addByHand(s: AppStrings) = s.pick("Nhấn giữ một chỗ trống trên màn hình chính, chọn Widget (Tiện ích) rồi tìm Sổ Ký Sự.",
    "Touch and hold an empty spot on the home screen, choose Widgets and look for this app.")

internal fun widgetAmounts(s: AppStrings) = Group(s.pick("Số tiền trên widget", "Amounts on the widget"), listOf(s.pick("Hiện", "Show"), s.pick("Ẩn", "Hide")))

/** What stands for each widget in the list. */
private val WidgetKind.sign get() = when (this) {
    WidgetKind.DAY -> EfIcons.Target
    WidgetKind.QUICK -> EfIcons.Edit
    WidgetKind.MONTH -> EfIcons.Chart
    WidgetKind.CATEGORIES -> EfIcons.Grid
    WidgetKind.CARDS -> EfIcons.CreditCard
    WidgetKind.STREAK -> FLAME
    WidgetKind.RECENT -> EfIcons.Bill
    WidgetKind.UPCOMING -> EfIcons.Calendar
    WidgetKind.SAVINGS -> EfIcons.Coins
}

/** [amounts] comes from outside, because its buttons are as wide as the others on the page. */
@Composable
internal fun WidgetPanel(amounts: Group, fit: GroupFit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val manager = remember { context.getSystemService(AppWidgetManager::class.java) }
    var hidden by remember { mutableStateOf(LedgerWidget.hidden(context)) }
    /** Many launchers cannot be asked, and some say yes and then refuse. */
    var byHand by remember { mutableStateOf(manager?.isRequestPinAppWidgetSupported != true) }
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) EfSheet(s.pick("Thêm widget", "Add widget"), { adding = false }) {
        Pairs(WidgetKind.entries) { kind, cell ->
            Tile(kind.title(s), cell, kind.sign, tail = EfIcons.Plus.takeUnless { byHand }, onClick = if (byHand) null else ({ byHand = !manager.requestPinAppWidget(kind.component(context), null, null) }))
        }
        Text(
            (if (byHand) addByHand(s) + " " else "") + s.pick("Đặt bao nhiêu cái cũng được. Widget luôn dùng sổ thật, không dùng sổ mẫu.",
                "Place as many as you like. Widgets always use your real ledger, never the sample."),
            Modifier.padding(top = 12.dp), color = Ef.colors.textMuted, style = EfType.ui,
        )
    }
    Column(modifier) {
        EfSection(s.pick("Widget màn hình chính", "Home screen widget"))
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            GroupBar(amounts, if (hidden) 1 else 0, fit) { LedgerWidget.hide(context, it == 1); hidden = it == 1 }
            EfBar(s.pick("Thêm widget", "Add widget"), Modifier.heightIn(min = CONTROL_BAR), note = s.pick("${WidgetKind.entries.size} kiểu", "${WidgetKind.entries.size} kinds"),
                tail = EfIcons.ChevronRight, onClick = { adding = true })
        }
    }
}
