package vn.qltc.sokysu.khoi.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.util.SizeF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.qltc.sokysu.khoi.CONTROL_BAR
import vn.qltc.sokysu.khoi.FLAME
import vn.qltc.sokysu.khoi.Group
import vn.qltc.sokysu.khoi.GroupBar
import vn.qltc.sokysu.khoi.GroupFit
import vn.qltc.sokysu.khoi.Pairs
import vn.qltc.sokysu.khoi.Tile
import vn.qltc.sokysu.khoi.TileFrame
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
import vn.qltc.sokysu.widget.WidgetData
import vn.qltc.sokysu.widget.WidgetKind
import vn.qltc.sokysu.widget.WidgetSetup
import vn.qltc.sokysu.widget.WidgetSetupActivity
import vn.qltc.sokysu.widget.WidgetSetups
import vn.qltc.sokysu.widget.honorLauncher
import vn.qltc.sokysu.widget.rememberBlockPreview
import vn.qltc.sokysu.widget.rememberPlacedNotice
import vn.qltc.sokysu.widget.shownSize

internal fun addByHand(s: AppStrings) = s.pick("Nhấn giữ một chỗ trống trên màn hình chính, chọn Widget (Tiện ích) rồi tìm Sổ Ký Sự.",
    "Touch and hold an empty spot on the home screen, choose Widgets and look for this app.")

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

/** What the widget looks like, over its tile. The tile already says and does the same for a screen reader. */
@Composable
private fun Picture(image: ImageBitmap?, add: (() -> Unit)?) = Box(
    Modifier.fillMaxWidth().height(92.dp).background(Ef.colors.canvas).clearAndSetSemantics {}.clickable(enabled = add != null) { add?.invoke() }.padding(7.dp),
    Alignment.Center,
) { image?.let { Image(it, null) } }

/** One widget on the home screen: what it is, what was chosen for it and how large it stands there. */
private class Placed(val kind: WidgetKind, val id: Int, val setup: WidgetSetup, val size: SizeF) {
    /** Two of a kind are told apart by the one thing they show, or at least by whether anything was chosen. */
    fun note(data: WidgetData?, s: AppStrings): String {
        val names = when (kind) {
            WidgetKind.CARDS -> data?.allCards?.map { it.id to it.name }
            WidgetKind.SAVINGS -> data?.allSavings?.map { it.id to it.name }
            else -> null
        }.orEmpty()
        return names.filter { setup.shows(it.first) }.singleOrNull()?.second?.takeIf { names.size > 1 } ?: if (setup == WidgetSetup()) s.pick("Mặc định", "Default") else s.pick("Đã chỉnh", "Changed")
    }
}

private fun placedWidgets(context: Context): List<Placed> = context.getSystemService(AppWidgetManager::class.java)?.let { manager ->
    WidgetKind.entries.flatMap { kind -> manager.getAppWidgetIds(kind.component(context)).map { Placed(kind, it, WidgetSetups.load(context, it), shownSize(manager.getAppWidgetOptions(it), kind.sizes)) } }
}.orEmpty()

/** Every placed widget as it looks now; pressing one opens its settings. */
@Composable
private fun PlacedSheet(placed: List<Placed>, close: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    // Read again on coming back from the settings of one of them.
    val data by produceState<WidgetData?>(null, placed) { value = withContext(Dispatchers.IO) { LedgerWidget.widgetData(context.applicationContext) } }
    EfSheet(s.pick("Đang đặt", "On your home screen"), close, Modifier.statusBarsPadding()) {
        Pairs(placed) { widget, cell ->
            val open = { context.startActivity(WidgetSetupActivity.open(context, widget.id)) }
            Column(cell) {
                Box(Modifier.fillMaxWidth().height(104.dp).background(wallpaper()).clearAndSetSemantics {}.padding(8.dp), Alignment.Center) {
                    data?.let { WidgetPicture(widget.kind, remember(it, widget.setup) { it.with(widget.setup) }, widget.size, Modifier.fillMaxSize()) }
                    Box(Modifier.matchParentSize().clickable(onClick = open))
                }
                TileFrame(widget.kind.title(s), Modifier.weight(1f), widget.kind.sign, null, lines = 3, onClick = open) {}
                Text(widget.note(data, s), Modifier.fillMaxWidth().background(Ef.colors.barLead).padding(horizontal = 10.dp, vertical = 4.dp), color = Ef.colors.textMuted, style = EfType.ui, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(s.pick("Mỗi widget nhớ cài đặt riêng, kể cả khi đặt hai cái cùng loại.", "Each widget keeps its own settings, even two of the same kind."), Modifier.padding(top = 12.dp), color = Ef.colors.textMuted, style = EfType.ui)
    }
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
    val placed = rememberPlacedNotice(s)
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var there by remember { mutableStateOf(emptyList<Placed>()) }
    // Widgets come and go on the home screen, and their settings change on a page of their own.
    LifecycleResumeEffect(context) {
        there = placedWidgets(context)
        onPauseOrDispose {}
    }
    if (editing && there.isNotEmpty()) PlacedSheet(there) { editing = false }
    // With pictures the sheet is as tall as the screen, so its head has to stay clear of the clock.
    if (adding) EfSheet(s.pick("Thêm widget", "Add widget"), { adding = false }, if (honorLauncher) Modifier.statusBarsPadding() else Modifier) {
        Pairs(WidgetKind.entries) { kind, cell ->
            val add = if (byHand) null else ({ byHand = !manager.requestPinAppWidget(kind.component(context), null, placed) })
            if (!honorLauncher) Tile(kind.title(s), cell, kind.sign, tail = EfIcons.Plus.takeUnless { byHand }, onClick = add)
            else Column(cell) {
                Picture(rememberBlockPreview(kind, s), add)
                Tile(kind.title(s), Modifier.weight(1f), kind.sign, tail = EfIcons.Plus.takeUnless { byHand }, lines = 3, onClick = add)
            }
        }
        Text(
            (if (byHand) addByHand(s) + " " else "") + s.pick("Đặt bao nhiêu cái cũng được. Widget luôn dùng sổ thật, không dùng sổ mẫu.",
                "Place as many as you like. Widgets always use your real ledger, never the sample.") +
                if (honorLauncher) s.pick(" Thu nhỏ còn một ô thì widget chỉ giữ con số chính.", " Shrunk to a single cell, a widget keeps its main number.") else "",
            Modifier.padding(top = 12.dp), color = Ef.colors.textMuted, style = EfType.ui,
        )
    }
    Column(modifier) {
        EfSection(s.pick("Widget màn hình chính", "Home screen widget"))
        Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
            GroupBar(amounts, if (hidden) 1 else 0, fit) { LedgerWidget.hide(context, it == 1); hidden = it == 1 }
            EfBar(s.pick("Thêm widget", "Add widget"), Modifier.heightIn(min = CONTROL_BAR), note = s.pick("${WidgetKind.entries.size} kiểu", "${WidgetKind.entries.size} kinds"),
                tail = EfIcons.ChevronRight, onClick = { adding = true })
            if (there.isNotEmpty()) EfBar(s.pick("Sửa widget đang đặt", "Change placed widgets"), Modifier.heightIn(min = CONTROL_BAR), note = "${there.size}", tail = EfIcons.ChevronRight, onClick = { editing = true })
        }
    }
}
