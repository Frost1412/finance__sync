package vn.qltc.sokysu.khoi.widget

import vn.qltc.sokysu.data.BudgetStatus
import vn.qltc.sokysu.data.Overview
import vn.qltc.sokysu.data.Streak
import vn.qltc.sokysu.data.moneyText
import vn.qltc.sokysu.ui.AppStrings
import vn.qltc.sokysu.widget.DayNumber

/** The same length for every amount, or the dots would still tell how large it is. */
internal const val MASK = "•••••"

/** What the widget says, before any layout is chosen. The big number is the one at the top of Today; [alarm] turns its label red. */
data class WidgetFace(
    val title: String, val shortTitle: String, val alarm: Boolean, val figure: String, val detail: String,
    val budget: BudgetStatus?, val streak: Streak, val hidden: Boolean,
    /** What [figure] says, for a block of one cell, which may have to write it shorter. */
    val amount: Long = 0,
)

/** Without a limit there is nothing left to count, so [number] only matters with one. A month that is over its limit says so in either way of counting. */
internal fun widgetFace(view: Overview, hidden: Boolean, s: AppStrings, number: DayNumber = DayNumber.LEFT): WidgetFace {
    val budget = view.budget
    // Marked as an estimate exactly when Today marks it.
    fun money(amount: Long) = if (hidden) MASK else budget?.text(amount) ?: moneyText(amount, view.currency)
    fun face(title: String, shortTitle: String, alarm: Boolean, amount: Long, detail: String) =
        WidgetFace(title, shortTitle, alarm, money(amount), detail, budget, view.streak, hidden, amount)
    if (budget == null) return face(
        s.pick("HÔM NAY ĐÃ CHI", "SPENT TODAY"), s.pick("ĐÃ CHI", "SPENT TODAY"), false, view.spentToday,
        if (hidden) s.pick("Đang ẩn số tiền", "Amounts are hidden")
        else s.pick("Tháng này ${money(view.spentMonth)}", "This month ${money(view.spentMonth)}"),
    )
    val left = s.pick("còn ${s.days(budget.daysLeft)}", "${s.days(budget.daysLeft)} left")
    val detail = (if (hidden) s.pick("Đang ẩn số tiền", "Amounts are hidden") else "${budget.text(budget.spent)} / ${moneyText(budget.limit, view.currency)}") + " · $left"
    return when {
        number == DayNumber.SPENT -> face(s.pick("HÔM NAY ĐÃ CHI", "SPENT TODAY"), s.pick("ĐÃ CHI", "SPENT TODAY"), false, budget.spentToday, detail)
        budget.over -> face(s.pick("ĐÃ VƯỢT HẠN MỨC THÁNG", "OVER THE MONTHLY LIMIT"), s.pick("VƯỢT HẠN MỨC", "OVER LIMIT"), true, -budget.remaining, detail)
        number == DayNumber.MONTH -> face(s.pick("THÁNG NÀY CÒN", "LEFT THIS MONTH"), s.pick("THÁNG CÒN", "LEFT OF MONTH"), false, budget.remaining, detail)
        budget.leftToday < 0 -> face(s.pick("HÔM NAY CHI QUÁ NHỊP", "OVER TODAY'S PACE"), s.pick("QUÁ NHỊP", "OVER PACE"), true, -budget.leftToday, detail)
        else -> face(s.pick("HÔM NAY CÒN CHI ĐƯỢC", "LEFT TO SPEND TODAY"), s.pick("CÒN HÔM NAY", "LEFT TODAY"), false, budget.leftToday, detail)
    }
}
