package vn.qltc.sokysu.widget

import android.appwidget.AppWidgetManager
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.os.LocaleList
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import vn.qltc.sokysu.ui.Action
import vn.qltc.sokysu.ui.Antique
import vn.qltc.sokysu.ui.Caption
import vn.qltc.sokysu.ui.Headline
import vn.qltc.sokysu.ui.Jade
import vn.qltc.sokysu.ui.LedgerPanel
import vn.qltc.sokysu.ui.LocalStrings
import vn.qltc.sokysu.ui.Paper
import vn.qltc.sokysu.ui.Quiet
import vn.qltc.sokysu.ui.Segments

@Composable
fun WidgetPanel(modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val previewRes = remember(context, s.lang) {
        val locale = Locale.forLanguageTag(s.lang.code)
        val config = Configuration(context.resources.configuration).apply { setLocales(LocaleList(locale)) }
        context.createConfigurationContext(config).resources
    }
    val manager = remember { context.getSystemService(AppWidgetManager::class.java) }
    var hidden by remember { mutableStateOf(LedgerWidget.hidden(context)) }
    /** Many launchers cannot be asked, and some say yes and then refuse. */
    var byHand by remember { mutableStateOf(manager?.isRequestPinAppWidgetSupported != true) }
    val placed = rememberPlacedNotice(s)
    LedgerPanel(modifier, accent = Jade) {
        Headline(s.pick("Widget màn hình chính", "Home screen widgets"), size = 22)
        Quiet(s.pick("Chín kiểu widget, đặt bao nhiêu cái cũng được. Widget luôn dùng sổ thật, không dùng sổ mẫu.",
            "Nine kinds, place as many as you like. Widgets always use your real ledger, never the sample."))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(WidgetKind.entries, key = { it.name }) { kind ->
                val preview = remember(previewRes, kind.preview) {
                    BitmapFactory.decodeResource(previewRes, kind.preview)?.asImageBitmap()
                }
                Column(Modifier.width(196.dp), Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.width(196.dp).height(118.dp), contentAlignment = Alignment.Center) {
                        if (preview != null) Image(preview, null, Modifier.fillMaxSize())
                        else Image(painterResource(kind.preview), null, Modifier.fillMaxSize())
                    }
                    Text(kind.title(s), color = Paper, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (!byHand) Action(s.pick("Thêm", "Add"), primary = false) { byHand = !manager.requestPinAppWidget(kind.component(context), null, placed) }
                }
            }
        }
        if (byHand) Quiet(s.pick("Để thêm: nhấn giữ một chỗ trống trên màn hình chính, chọn Widget (Tiện ích) rồi tìm Sổ Ký Sự.",
            "To add one: touch and hold an empty spot on the home screen, choose Widgets and look for this app."))
        Caption(s.pick("SỐ TIỀN TRÊN WIDGET", "AMOUNTS ON WIDGETS"), Antique)
        Segments(listOf(false to s.pick("Hiện", "Show"), true to s.pick("Ẩn", "Hide")), hidden) { LedgerWidget.hide(context, it); hidden = it }
        if (hidden) Quiet(s.pick("Số tiền được che lại, các nút vẫn dùng được.", "Amounts are masked; the buttons still work."))
    }
}
