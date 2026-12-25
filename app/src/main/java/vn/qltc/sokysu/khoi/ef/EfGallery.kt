package vn.qltc.sokysu.khoi.ef

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Every component in every state, in the order of the web reference. Nothing in the app opens it; the release build drops it. */
@Composable
fun EfGallery(modifier: Modifier = Modifier) = Column(modifier.verticalScroll(rememberScrollState())) {
    efGalleryPages.forEach { (_, page) -> page() }
}

/** The same, one group at a time, for taking pictures. */
val efGalleryPages: List<Pair<String, @Composable () -> Unit>> = listOf(
    "nut" to { Page { Buttons() } }, "thanh" to { Page { Bars() } }, "so" to { Page { Figures() } }, "dieu-khien" to { Page { Controls() } },
    "phan-hoi" to { Page { Feedback() } }, "tam" to { Page { Sheets() } }, "them" to { Page { Extras() } },
)

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp), content = content)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Line(content: @Composable () -> Unit) =
    FlowRow(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { content() }

@Composable
private fun Buttons() {
    val wide = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    EfSection("Nút")
    EfButton("Lưu 46,50 €", {}, wide, EfIcons.Check, size = EfSize.Large)
    EfButton("Chốt sổ hôm nay", {}, wide, EfIcons.Check, EfTone.Secondary)
    EfButton("Để sau", {}, wide, EfIcons.SkipNext, EfTone.Tertiary)
    EfButton("Xóa khoản này", {}, wide, EfIcons.Trash, EfTone.Danger, EfSize.Large)
    Line {
        EfButton("Lưu", {}, icon = EfIcons.Check)
        EfButton("Đổi thẻ", {}, icon = EfIcons.CreditCard, tone = EfTone.Secondary)
    }
    Line {
        EfButton("Nhỏ", {}, size = EfSize.Small)
        EfButton("Sửa", {}, icon = EfIcons.Edit, tone = EfTone.Secondary, size = EfSize.Small)
        EfButton("Bỏ", {}, tone = EfTone.Tertiary, size = EfSize.Small)
        EfButton("Xóa", {}, tone = EfTone.Danger, size = EfSize.Small)
    }
    EfButton("Nhập số tiền", {}, wide, EfIcons.Check, size = EfSize.Large, enabled = false)
    EfButton("Đang lưu", {}, wide, EfIcons.Check, size = EfSize.Large, busy = true)
    EfButton("Không có thay đổi", {}, wide, tone = EfTone.Secondary)
    EfSection("Nút icon")
    Row(verticalAlignment = Alignment.CenterVertically) {
        EfIconTone.entries.forEach { EfIconButton(if (it == EfIconTone.Outline) EfIcons.Help else EfIcons.Close, it.name, {}, tone = it) }
        EfIconButton(EfIcons.Close, "Tắt", {}, tone = EfIconTone.Secondary, enabled = false)
        EfIconButton(EfIcons.Plus, "Nhỏ", {}, tone = EfIconTone.Secondary, size = EfSize.Small)
    }
    EfIconButton(EfIcons.Plus, "Lớn", {}, tone = EfIconTone.Secondary, size = EfSize.Large)
}

private enum class Money { EUR, VND, USD }

@Composable
private fun Bars() {
    Box(Modifier.efBleed()) {
        EfHeader("Nhật ký", leading = { EfHeaderButton(EfIcons.ArrowLeft, "Quay lại", {}) }) {
            EfHeaderButton(EfIcons.Search, "Tìm", {})
            EfHeaderButton(EfIcons.Settings, "Cài đặt", {})
        }
    }
    EfSection("Thanh một dòng", count = "4", action = "Xem hết", onAction = {})
    var remind by remember { mutableStateOf(true) }
    var money by remember { mutableStateOf(Money.EUR) }
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        EfBar("Trattoria Aurora", icon = EfIcons.Food, amount = "15,50 €", onClick = {})
        EfBar("Siêu thị, tên rất dài để thấy chỗ cắt đuôi", icon = EfIcons.Market, amount = "291,91 €", onClick = {})
        EfBar("Deutsche Bahn", lead = "24", note = "Visa", amount = "38,40 €", onClick = {})
        EfBar("Revolut", icon = EfIcons.CreditCard, note = "312,40 €", selected = true, progress = .4f, onClick = {})
        EfBar("Ăn uống ít hơn tháng trước 18%", icon = EfIcons.Chart, tail = EfIcons.ChevronRight, onClick = {})
        EfSwitchBar("Nhắc chốt sổ", remind, { remind = it })
        EfSelectBar("Tiền chính", Money.entries.map { EfOption(it, it.name) }, money, { money = it })
    }
    var tab by remember { mutableIntStateOf(0) }
    Spacer(Modifier.height(9.dp))
    EfTabs(listOf("Gần đây", "Khoản quen", "Đáng chú ý"), tab, { tab = it })
    Spacer(Modifier.height(13.dp))
    var rail by remember { mutableIntStateOf(0) }
    EfTabRail(
        listOf(EfTab("Chung", EfIcons.Settings), EfTab("Tiền", EfIcons.Coins), EfTab("Thẻ", EfIcons.CreditCard), EfTab("Sao lưu", EfIcons.Download)),
        rail, { rail = it }, Modifier.efBleed(),
    )
    Spacer(Modifier.height(40.dp))
    var place by remember { mutableIntStateOf(1) }
    EfNavBar(sampleTabs, place, { place = it }, sampleAdd, {}, Modifier.efBleed(), WindowInsets(0))
}

internal val sampleTabs = listOf(
    EfTab("Hôm nay", EfIcons.Home), EfTab("Nhật ký", EfIcons.Bill), EfTab("Phân tích", EfIcons.Chart), EfTab("Thẻ", EfIcons.CreditCard),
)
internal val sampleAdd = EfTab("Ghi", EfIcons.Plus)

@Composable
private fun Figures() {
    EfHero("42,15 €", "QUÁ NHỊP HÔM NAY", alarm = true, note = "Tháng này", figure = "705,89 €", foot = "trên 800 · còn 7 ngày")
    EfGauge(.88f, "Đã chi 705,89 € trên 800 €", today = .79f)
    Spacer(Modifier.height(32.dp))
    EfNumber("1.250.000 ₫", "CÒN CHI ĐƯỢC HÔM NAY", Modifier.padding(start = 8.dp), 68.dp)
    EfSection("Chuỗi 6 ngày", action = "Kỷ lục 12")
    EfDays(
        listOf("T7", "CN", "T2", "T3", "T4").mapIndexed { i, day -> EfDay(day, "${19 + i}", closed = true) } +
            EfDay("T5", "24", foot = "Chưa", current = true) + EfDay("T6", "25", ahead = true),
    )
    EfSection("Mốc")
    EfTrack(
        listOf(
            EfMilestone("7", "NGÀY", "Một tuần không sót khoản nào", "Đã đạt", reached = true), EfMilestone("14", "NGÀY", "Hai tuần liền", "Còn 8"),
        ),
    )
}

@Composable
private fun Controls() {
    var onOff by remember { mutableIntStateOf(0) }
    var span by remember { mutableIntStateOf(1) }
    EfSection("Segmented")
    Line {
        EfSegmented(listOf("ON", "OFF"), onOff, { onOff = it }, "Tắt tiếng")
        EfSegmented(listOf("ON", "OFF"), 1, {}, "Tắt tiếng", enabled = false)
    }
    EfSegmented(listOf("Tuần", "Tháng", "Năm"), span, { span = it }, "Khoảng thời gian", Modifier.fillMaxWidth().padding(bottom = 8.dp))
    EfSection("Switch, checkbox")
    var remind by remember { mutableStateOf(true) }
    var blur by remember { mutableStateOf(false) }
    var share by remember { mutableStateOf(true) }
    var count by remember { mutableStateOf(false) }
    EfSwitch(remind, { remind = it }, label = "Nhắc chốt sổ")
    EfSwitch(blur, { blur = it }, label = "Làm mờ số tiền", hint = "Chỉ trên màn khoá")
    EfSwitch(true, {}, label = "Đang tắt", enabled = false)
    EfCheckbox(share, { share = it }, label = "Chia đều cho mọi người")
    EfCheckbox(count, { count = it }, label = "Tính vào hạn mức")
    EfCheckbox(true, {}, label = "Không đổi được", enabled = false)
    EfSection("Ô nhập")
    var place by remember { mutableStateOf("Trattoria Aurora") }
    var limit by remember { mutableStateOf("") }
    val field = Modifier.padding(bottom = 8.dp)
    EfTextField(place, { place = it }, "Nơi chi", field, hint = "Như trên hóa đơn")
    EfTextField(limit, { limit = it }, "Hạn mức tháng", field, placeholder = "0", suffix = "€", error = "Nhập số lớn hơn 0")
    EfTextField("SKS-01", {}, "Mã sổ", field, enabled = false)
    EfSection("Ô chọn")
    val kinds = listOf("Ăn uống", "Siêu thị", "Di chuyển").map { EfOption(it, it, efCategoryIcon(it)) }
    var kind by remember { mutableStateOf<String?>("Ăn uống") }
    var card by remember { mutableStateOf<String?>(null) }
    EfSelect("Danh mục", kinds, kind, { kind = it }, field)
    EfSelect("Thẻ", listOf(EfOption("r", "Revolut")), card, { card = it }, field, placeholder = "Chưa chọn")
}

@Composable
private fun Feedback() {
    EfSection("Nhãn")
    Line {
        EfTag("Đang dùng")
        EfTag("Trả sau", tone = EfTagTone.Quiet)
        EfTag("Mới", tone = EfTagTone.Accent, pill = true)
        EfTag("Đã đạt", tone = EfTagTone.Success)
        EfTag("Vượt", tone = EfTagTone.Danger)
        EfTag("Sắp hết", tone = EfTagTone.Warning)
        EfTag("Tồn", value = "5")
    }
    val space = Modifier.padding(bottom = 8.dp)
    EfSection("Cảnh báo")
    EfAlert("Đã chi 144,80 € trên 120 €.", EfMood.Warning, space, "Mua sắm vượt hạn mức")
    EfAlert("Tỷ giá lấy từ lần đổi gần nhất.", EfMood.Info, space)
    EfAlert("Đã đồng bộ 12 khoản.", EfMood.Success, space)
    EfAlert("Kiểm tra mạng rồi thử lại.", EfMood.Danger, space, "Chưa đồng bộ được") { EfButton("Thử lại", {}, tone = EfTone.Secondary, size = EfSize.Small) }
    EfSection("Toast")
    EfToastStrip("Đã lưu Trattoria Aurora", space)
    EfToastStrip("Đã lưu thay đổi", space, EfMood.Success)
    EfToastStrip("Chưa lưu được, hãy thử lại", space, EfMood.Danger)
    EfSection("Tiến độ")
    EfProgress("Mục tiêu tháng", .72f, space, "72%", tone = EfProgressTone.Accent)
    EfProgress("Bước thiết lập", .6f, space, "3/5")
    EfLoading("Đang đọc bảng tính", space, .4f)
    EfSection("Trạng thái trống")
    EfEmpty("Chưa có khoản nào", hint = "Ghi khoản đầu tiên, sổ sẽ tính nhịp chi từ hôm nay.", icon = EfIcons.Bill, action = "Ghi khoản đầu", actionIcon = EfIcons.Plus)
    EfEmptyLine("Không có khoản nào")
}

@Composable
private fun Sheets() {
    EfSection("Bàn phím")
    EfKeypad({}, Modifier.padding(vertical = 12.dp))
    val still = Modifier.heightIn(max = 600.dp)
    EfSheetPanel("Cách trả", {}, still.efBleed().padding(horizontal = 8.dp, vertical = 4.dp)) {
        EfChoices(
            listOf(EfOption(1, "Revolut", EfIcons.CreditCard), EfOption(2, "Visa Credit", EfIcons.CreditCard), EfOption(3, "Tiền mặt", EfIcons.Cash)), 1, {},
        )
    }
    Spacer(Modifier.height(27.dp))
    EfDialogPanel("Xóa khoản này?", {}, still, actions = {
        EfButton("Giữ lại", {}, Modifier.weight(1f), EfIcons.Close, EfTone.Tertiary)
        EfButton("Xóa", {}, Modifier.weight(1f), EfIcons.Trash, EfTone.Danger)
    }) { Text("Trattoria Aurora, 15,50 € sẽ rời khỏi sổ. Bạn có thể hoàn tác ngay sau đó.") }
    Spacer(Modifier.height(24.dp))
    EfDialogPanel("Đổi giờ nhắc", {}, still, dark = true, actions = {
        EfButton("Lưu", {}, Modifier.weight(1f), EfIcons.Check, EfTone.Secondary)
    }) { Text("Sổ nhắc bạn một lần mỗi ngày.") }
    Spacer(Modifier.height(24.dp))
    EfFooter(Modifier.efBleed(), WindowInsets(0)) { EfButton("Lưu 46,50 €", {}, Modifier.weight(1f), EfIcons.Check, size = EfSize.Large) }
}

/** States the web kit has no picture of. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Extras() {
    EfSection("Thanh, thêm trạng thái")
    Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
        EfBar("Mua sắm", icon = EfIcons.Shop, amount = "62,30 €", progress = .55f, onClick = {})
        EfBar("Ở đâu?", icon = EfIcons.Pin, note = "Không bắt buộc", muted = true, onClick = {})
        EfBar("Đồng bộ bảng tính", icon = EfIcons.Table, note = "Chưa có mạng", enabled = false, onClick = {})
        EfSwitchBar("Khóa bằng vân tay", false, {}, icon = EfIcons.Lock, enabled = false)
    }
    EfSection("Toast hoàn tác")
    EfToastStrip("Đã lưu Trattoria Aurora", Modifier.fillMaxWidth(), action = "Hoàn tác")
    EfSection("Hạn mức đã vượt, chưa rõ tiến độ")
    EfGauge(1.2f, "Vượt hạn mức", Modifier.padding(bottom = 12.dp))
    EfProgress("Đang gửi lên bảng tính", null)
    EfSection("Icon", count = "${EfIcons.all().size}")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EfIcons.all().forEach { Icon(it, it.name, Modifier.size(24.dp)) }
    }
}
