package vn.qltc.sokysu

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import vn.qltc.sokysu.data.CategorySpending
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.MonthReport
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.displayDate
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.shareText
import java.io.OutputStream
import java.time.format.DateTimeFormatter

private const val WIDTH = 595
private const val HEIGHT = 842
private const val EDGE = 40f
private const val BOTTOM = HEIGHT - 50f

/** A4 in points, dark ink on white so it also prints well. Blocking; call it away from the main thread. */
class ReportPdf(private val report: MonthReport, private val cards: List<WalletCard>, private val s: AppStrings) {
    private val document = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var number = 0
    private var y = 0f
    private val canvas: Canvas get() = page!!.canvas
    private val title = s.pick("Tháng ${report.month.monthValue}, ${report.month.year}", report.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", s.dateLocale)))

    private fun ink(size: Float, color: Int = Color.rgb(24, 32, 34), bold: Boolean = false, right: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
    }

    private val body = ink(9.5f)
    private val strong = ink(9.5f, bold = true)
    private val amount = ink(9.5f, bold = true, right = true)
    private val quiet = ink(8.5f, Color.rgb(98, 104, 100))
    private val quietRight = ink(8.5f, Color.rgb(98, 104, 100), right = true)
    private val heading = ink(13f, Color.rgb(140, 32, 28), bold = true)
    private val line = Paint().apply { color = Color.rgb(205, 198, 180); strokeWidth = .7f }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(53, 117, 101) }

    fun write(out: OutputStream) {
        try {
            open()
            canvas.drawText(s.pick("Sổ Ký Sự", "Chronicle"), EDGE, y + 8, ink(10f, Color.rgb(140, 32, 28), bold = true))
            canvas.drawText(title, EDGE, y + 34, ink(23f, bold = true))
            y += 48
            canvas.drawText(s.pick("Chi tiêu tính theo phần mình, đã trừ hoàn tiền. Mỗi loại tiền tính riêng.",
                "Spending is your own share after refunds. Each currency is counted on its own."), EDGE, y, quiet)
            y += 22
            if (report.rows.isEmpty()) canvas.drawText(s.pick("Không có giao dịch nào trong tháng này.", "There are no entries in this month."), EDGE, y, body)
            report.sections.forEach { section ->
                room(96f)
                canvas.drawText(section.currency, EDGE, y + 10, heading)
                y += 26
                fun fact(label: String, value: Long) { canvas.drawText(label, EDGE, y, body); canvas.drawText(moneyText(value, section.currency), WIDTH - EDGE, y, amount); y += 15 }
                if (section.income > 0) fact(s.kindTitle(Kind.INCOME), section.income)
                fact(s.pick("Tiền ra (phần mình)", "Money out (my share)"), section.spent)
                if (section.refunds > 0) fact(s.pick("Trong đó đã trừ hoàn tiền", "Refunds already taken off"), section.refunds)
                if (section.income > 0) fact(if (section.left >= 0) s.pick("Còn lại", "Left over") else s.pick("Chi nhiều hơn thu", "Spent beyond income"), kotlin.math.abs(section.left))
                if (section.topups > 0) fact(s.pick("Nạp thẻ (không phải chi tiêu)", "Card top-ups (not spending)"), section.topups)
                y += 6
                val total = section.categories.sumOf(CategorySpending::amount)
                section.categories.forEach { row ->
                    room(20f)
                    text(s.categoryLabel(row.label), EDGE, 130f, body)
                    val width = 210f * (row.amount.toDouble() / section.categories.first().amount).toFloat()
                    canvas.drawRoundRect(EDGE + 140, y - 7, EDGE + 140 + width.coerceAtLeast(2f), y, 2f, 2f, bar)
                    canvas.drawText(shareText(row.amount, total, s), EDGE + 400, y, quietRight)
                    canvas.drawText(moneyText(row.amount, section.currency), WIDTH - EDGE, y, amount)
                    y += 16
                }
                y += 14
            }
            if (report.rows.isNotEmpty()) {
                room(70f)
                canvas.drawText(s.pick("Các giao dịch", "Entries") + " (${report.rows.size})", EDGE, y + 10, heading)
                y += 28
                report.rows.forEach { entry ->
                    if (room(30f)) y += 6
                    val card = resolveCard(entry, cards)?.name ?: payMethod(entry)?.let(s::methodLabel) ?: s.unknownCardLabel
                    canvas.drawText(displayDate(entry.date).take(5), EDGE, y, body)
                    canvas.drawText(entry.time, EDGE, y + 11, quiet)
                    text(entry.merchant, EDGE + 48, 300f, strong)
                    val kind = if (entry.effectiveKind == Kind.EXPENSE) "" else s.kindTitle(entry.effectiveKind) + " · "
                    y += 11
                    text(listOf(kind + s.categoryLabel(entry.category), card, entry.note.replace('\n', ' ')).filter(String::isNotBlank).joinToString(" · "), EDGE + 48, 340f, quiet)
                    y -= 11
                    val sign = when (entry.effectiveKind) { Kind.EXPENSE -> "−"; Kind.INCOME, Kind.REFUND -> "+"; else -> "" }
                    canvas.drawText(sign + moneyText(entry.amount, entry.currency), WIDTH - EDGE, y, amount)
                    entry.myShare?.let { canvas.drawText(s.myShare + " " + moneyText(it, entry.currency), WIDTH - EDGE, y + 11, quietRight) }
                    canvas.drawLine(EDGE, y + 17, WIDTH - EDGE, y + 17, line)
                    y += 29
                }
            }
            shut()
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private fun text(value: String, x: Float, width: Float, paint: TextPaint) =
        canvas.drawText(TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString(), x, y, paint)

    /** Starts a new page when less than [height] is left, and says so. */
    private fun room(height: Float): Boolean {
        if (y + height <= BOTTOM) return false
        shut()
        open()
        return true
    }

    private fun open() {
        page = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, ++number).create())
        y = EDGE + 6
    }

    private fun shut() {
        canvas.drawText(title, EDGE, HEIGHT - 26f, quiet)
        canvas.drawText("$number", WIDTH - EDGE, HEIGHT - 26f, quietRight)
        document.finishPage(page)
        page = null
    }
}
