package vn.qltc.sokysu.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.time.LocalDate
import vn.qltc.sokysu.LedgerModel
import vn.qltc.sokysu.data.APPROX
import vn.qltc.sokysu.data.BACKSPACE
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.Exchange
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Quote
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.fractionDigits
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.rateOf
import vn.qltc.sokysu.data.rateValue
import vn.qltc.sokysu.data.removeRate
import vn.qltc.sokysu.data.saveRate
import vn.qltc.sokysu.data.typeRate
import vn.qltc.sokysu.data.typedRate
import vn.qltc.sokysu.data.typedText
import vn.qltc.sokysu.ui.ef.Ef
import vn.qltc.sokysu.ui.ef.EfBar
import vn.qltc.sokysu.ui.ef.EfButton
import vn.qltc.sokysu.ui.ef.EfFill
import vn.qltc.sokysu.ui.ef.EfIcons
import vn.qltc.sokysu.ui.ef.EfKeypad
import vn.qltc.sokysu.ui.ef.EfNumber
import vn.qltc.sokysu.ui.ef.EfNumberTone
import vn.qltc.sokysu.ui.ef.EfSection
import vn.qltc.sokysu.ui.ef.EfSize
import vn.qltc.sokysu.ui.ef.EfSpace
import vn.qltc.sokysu.ui.ef.EfType
import vn.qltc.sokysu.ui.ef.efBleed
import vn.qltc.sokysu.ui.ef.efCategoryIcon
import vn.qltc.sokysu.ui.ef.efFocusRing
import vn.qltc.sokysu.ui.ef.efSlab

/** What one currency is worth in the report currency. A missing rate stands out, because totals leave that currency aside. */
@Composable
fun RateRow(currency: String, exchange: Exchange, edit: (String) -> Unit) {
    val s = LocalStrings.current
    val quote = exchange.quote(currency, exchange.report)
    EfBar(
        quote?.text ?: s.pick("Chưa có tỷ giá", "No rate yet"), lead = currency, selected = quote == null, tail = EfIcons.ChevronRight,
        note = when {
            quote == null -> s.pick("Nhập", "Enter")
            quote.via.isNotEmpty() -> quote.via.joinToString().let { s.pick("qua $it", "via $it") }
            else -> dayStamp(LocalDate.parse(quote.date), LocalDate.now())
        },
        onClick = { edit(currency) },
    )
}

fun rateAge(quote: Quote, s: AppStrings): String = displayDate(quote.date).let { s.pick("nhập ngày $it", "entered $it") } +
    if (quote.via.isEmpty()) "" else quote.via.joinToString().let { s.pick(", tính qua $it", ", worked out through $it") }

/** One equation to complete, "1 EUR = 27.500 ₫", checked against a purchase the user remembers. */
@Composable
fun RateForm(model: LedgerModel, view: Overview, foreign: String, recent: Entry?, today: LocalDate, close: () -> Unit) {
    val s = LocalStrings.current
    val work = formWork()
    val report = view.currency
    val known = remember { view.exchange.quote(foreign, report) }
    val typed = known?.takeIf { it.via.isEmpty() }
    // Currencies without small coins are the ones worth little, so the other side is the natural "1".
    var turned by rememberSaveable {
        mutableStateOf(typed?.let { it.per.compareTo(BigDecimal.ONE) != 0 } ?: (fractionDigits(foreign) < fractionDigits(report)))
    }
    var text by rememberSaveable { mutableStateOf(typed?.let { typedRate(if (turned) it.per else it.times) }.orEmpty()) }
    /** A saved rate is replaced by the next digit instead of growing by it. */
    var replace by rememberSaveable { mutableStateOf(typed != null) }
    val one = if (turned) report else foreign
    val other = if (turned) foreign else report
    val draft = rateValue(text)?.let { rateOf(one, other, it, foreign, today) }
    FullPage(
        s.pick("Tỷ giá $foreign", "$foreign rate"), work, close,
        actions = {
            if (typed != null) DropRate { work.submit { model.edit { removeRate(foreign, report) }; close() } }
        },
        keys = {
            EfKeypad(
                { key ->
                    text = typeRate(if (replace && key != BACKSPACE) "" else text, key)
                    replace = false
                }, Modifier.padding(horizontal = EfSpace.gutter).padding(bottom = 12.dp),
            )
        },
        footer = {
            EfButton(
                if (draft != null) s.pick("Lưu tỷ giá", "Save rate") else s.pick("Nhập tỷ giá", "Enter a rate"),
                { work.submit { draft?.let { model.edit { saveRate(it) } }; close() } },
                Modifier.weight(1f), EfIcons.Check, size = EfSize.Large, enabled = draft != null, busy = work.busy,
            )
        },
    ) {
        Equation(one, other, text) {
            turned = !turned
            text = ""
            replace = false
        }
        val worth = if (recent == null || draft == null) null else Exchange(listOf(draft)).quote(foreign, report)?.convert(recent.amount)
        if (recent != null && worth != null) {
            EfSection(s.pick("Thử với khoản gần nhất", "Try it on your latest entry"))
            EfBar(recent.merchant, icon = efCategoryIcon(recent.category), note = moneyText(recent.amount, foreign), amount = APPROX + moneyText(worth, report))
        }
        val quiet = Ef.colors.textMuted
        if (known != null && typed == null) Text("${known.text} · ${rateAge(known, s)}", Modifier.padding(top = 10.dp), color = quiet, style = EfType.ui)
        Text(
            s.pick("Tỷ giá này dùng cho mọi khoản $foreign, kể cả khoản cũ. Số tiền gốc trong sổ không đổi.",
                "This rate applies to every $foreign entry, old ones included. The amounts in the ledger stay as they are."),
            Modifier.padding(top = 10.dp), color = quiet, style = EfType.ui,
        )
    }
}

/** The fixed "1" stands on yellow, the side to type on the page. */
@Composable
private fun Equation(one: String, other: String, text: String, turn: () -> Unit) {
    val s = LocalStrings.current
    val height = if (LocalConfiguration.current.screenHeightDp < 780) 200.dp else 248.dp
    BoxWithConstraints(Modifier.efBleed().fillMaxWidth().heightIn(min = height).efSlab(.48f, .09f, mirrored = true)) {
        EfNumber("1", one, Modifier.padding(start = 30.dp, top = 14.dp), 88.dp, EfNumberTone.OnSlab)
        Spacer(Modifier.padding(start = 98.dp, top = 36.dp).size(24.dp, 22.dp).drawBehind {
            val bar = Size(size.width, 7.dp.toPx())
            drawRect(EfFill.ink, size = bar)
            drawRect(EfFill.ink, Offset(0f, size.height - bar.height), bar)
        })
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val label = s.pick("Đổi chiều: 1 $other bằng bao nhiêu $one", "Turn around: what 1 $other is in $one")
        Row(
            Modifier.align(Alignment.TopEnd).padding(end = 8.dp).heightIn(min = 48.dp).clickable(source, null, role = Role.Button, onClick = turn)
                .clearAndSetSemantics { contentDescription = label }.efFocusRing(source, inside = true).padding(horizontal = 8.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            val ink = if (pressed) Ef.colors.textMuted else Ef.colors.text
            Icon(EfIcons.Transfer, null, Modifier.size(20.dp), ink)
            Text(s.pick("Đổi chiều", "Turn around"), color = ink, style = EfType.ui, maxLines = 1)
        }
        // The digits start where the slab has already ended; its edge runs from 48% down to 9%.
        val top = (height - 108.dp) / height
        EfNumber(
            typedText(text, other), other,
            Modifier.align(Alignment.BottomEnd).padding(top = 92.dp, end = 24.dp, bottom = 18.dp).widthIn(max = maxWidth * (1 - .48f + .39f * top) - 28.dp), 80.dp,
        )
    }
}

@Composable
private fun DropRate(onClick: () -> Unit) {
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier.heightIn(min = 48.dp).clickable(source, null, role = Role.Button, onClick = onClick).efFocusRing(source, inside = true).padding(horizontal = 6.dp),
        Alignment.Center,
    ) { Text(s.pick("Bỏ tỷ giá", "Remove"), color = if (pressed) Ef.colors.text else Ef.colors.dangerText, style = EfType.uiStrong, maxLines = 1) }
}
