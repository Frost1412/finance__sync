package vn.qltc.sokysu.widget

import androidx.compose.ui.graphics.Color
import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.ui.AntiqueBright
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.ui.JadeBright
import vn.qltc.sokysu.ui.Rose

/** The same length for every amount, or the dots would still tell how large it is. */
internal const val MASK = "•••••"

/** What the widget says, before any layout is chosen. The big number is the one at the top of Today. */
data class WidgetFace(
    val title: String, val shortTitle: String, val color: Color, val figure: String, val detail: String,
    val budget: BudgetStatus?, val streak: Streak, val hidden: Boolean,
)

fun widgetFace(view: Overview, hidden: Boolean, s: AppStrings): WidgetFace {
    val budget = view.budget
    // Marked as an estimate exactly when Today marks it.
    fun money(amount: Long) = if (hidden) MASK else budget?.text(amount) ?: moneyText(amount, view.currency)
    fun face(title: String, shortTitle: String, color: Color, amount: Long, detail: String) =
        WidgetFace(title, shortTitle, color, money(amount), detail, budget, view.streak, hidden)
    if (budget == null) return face(
        s.pick("HÔM NAY ĐÃ CHI", "SPENT TODAY"), s.pick("ĐÃ CHI", "SPENT TODAY"), AntiqueBright, view.spentToday,
        if (hidden) s.pick("Đang ẩn số tiền", "Amounts are hidden")
        else s.pick("Tháng này ${money(view.spentMonth)}", "This month ${money(view.spentMonth)}"),
    )
    val left = s.pick("còn ${s.days(budget.daysLeft)}", "${s.days(budget.daysLeft)} left")
    val detail = (if (hidden) s.pick("Đang ẩn số tiền", "Amounts are hidden") else "${budget.text(budget.spent)} / ${moneyText(budget.goal.amount, view.currency)}") + " · $left"
    return when {
        budget.over -> face(s.pick("ĐÃ VƯỢT HẠN MỨC THÁNG", "OVER THE MONTHLY LIMIT"), s.pick("VƯỢT HẠN MỨC", "OVER LIMIT"), Rose, -budget.remaining, detail)
        budget.leftToday < 0 -> face(s.pick("HÔM NAY CHI QUÁ NHỊP", "OVER TODAY'S PACE"), s.pick("QUÁ NHỊP", "OVER PACE"), Rose, -budget.leftToday, detail)
        else -> face(s.pick("HÔM NAY CÒN CHI ĐƯỢC", "LEFT TO SPEND TODAY"), s.pick("CÒN HÔM NAY", "LEFT TODAY"), JadeBright, budget.leftToday, detail)
    }
}
