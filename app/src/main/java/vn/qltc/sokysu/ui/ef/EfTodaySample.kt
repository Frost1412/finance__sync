package vn.qltc.sokysu.ui.ef

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The demo's first screen built from this kit alone, with its sample data: proof that the parts fit, not the app's screen. */
@Composable
fun EfTodaySample(modifier: Modifier = Modifier, dong: Boolean = false, insets: WindowInsets = WindowInsets.navigationBars) {
    var place by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    EfScreen(modifier, bottomBar = { EfNavBar(sampleTabs, place, { place = it }, sampleAdd, {}, insets = insets) }) {
        EfHeader("Hôm nay") {
            EfHeaderButton(EfIcons.Refresh, "Đồng bộ", {})
            EfHeaderButton(EfIcons.Settings, "Cài đặt", {})
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = EfSpace.gutter).padding(bottom = 24.dp)) {
            if (dong) EfHero("1.250.000 ₫", "CÒN CHI ĐƯỢC HÔM NAY", size = 68.dp, note = "Tháng này", figure = "8,4 tr", foot = "trên 15 tr")
            else EfHero("42,15 €", "QUÁ NHỊP HÔM NAY", alarm = true, note = "Tháng này", figure = "705,89 €", foot = "trên 800 · còn 7 ngày")
            EfGauge(if (dong) .56f else .88f, "Đã dùng ${if (dong) 56 else 88}% hạn mức tháng", today = if (dong) .79f else .81f)
            EfSection("Chuỗi ${if (dong) 7 else 6} ngày", action = "Kỷ lục 12")
            EfDays(listOf("T7", "CN", "T2", "T3", "T4", "T5", "T6").mapIndexed { i, day ->
                EfDay(day, "${19 + i}", closed = i < 6 || dong, foot = "Chưa", current = i == 6)
            })
            if (!dong) EfButton("Chốt sổ hôm nay", {}, Modifier.fillMaxWidth().padding(top = 12.dp), EfIcons.Check, EfTone.Secondary)
            EfTabs(listOf("Gần đây", "Khoản quen", "Đáng chú ý"), tab, { tab = it })
            Column(verticalArrangement = Arrangement.spacedBy(EfSpace.bars)) {
                when {
                    tab == 2 -> {
                        EfBar("Mua sắm vượt hạn mức 24,80 €", icon = EfIcons.Warning, tail = EfIcons.ChevronRight, onClick = {})
                        EfBar("Ăn uống ít hơn tháng trước 18%", icon = EfIcons.Chart, tail = EfIcons.ChevronRight, onClick = {})
                    }
                    tab == 1 -> {
                        EfBar("Café am Markt", icon = EfIcons.Food, amount = "5,20 €", tail = EfIcons.Plus, onClick = {})
                        EfBar("Deutsche Bahn", icon = EfIcons.Train, amount = "38,40 €", tail = EfIcons.Plus, onClick = {})
                        EfBar("Edeka", icon = EfIcons.Market, amount = "62,50 €", tail = EfIcons.Plus, onClick = {})
                    }
                    dong -> {
                        EfBar("Phở Hà Nội", icon = EfIcons.Food, amount = "65.000 ₫", onClick = {})
                        EfBar("Grab", icon = EfIcons.Train, amount = "42.000 ₫", onClick = {})
                        EfBar("Tiền điện tháng 12", icon = EfIcons.Bill, amount = "1.284.000 ₫", onClick = {})
                        EfBar("WinMart", icon = EfIcons.Market, amount = "318.500 ₫", onClick = {})
                    }
                    else -> {
                        EfBar("Trattoria Aurora", icon = EfIcons.Food, amount = "15,50 €", onClick = {})
                        EfBar("REWE City", icon = EfIcons.Market, amount = "28,90 €", onClick = {})
                        EfBar("Rossmann", icon = EfIcons.Shop, amount = "11,85 €", onClick = {})
                        EfBar("Kiosk 24", icon = EfIcons.Empty, amount = "3,40 €", onClick = {})
                    }
                }
            }
        }
    }
}
