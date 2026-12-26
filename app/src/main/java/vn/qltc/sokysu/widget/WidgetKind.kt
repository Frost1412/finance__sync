package vn.qltc.sokysu.widget

import android.content.ComponentName
import android.content.Context
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.khoi.widget.blockCards
import vn.qltc.sokysu.khoi.widget.blockCategories
import vn.qltc.sokysu.khoi.widget.blockCell
import vn.qltc.sokysu.khoi.widget.blockMonth
import vn.qltc.sokysu.khoi.widget.blockQuick
import vn.qltc.sokysu.khoi.widget.blockRecent
import vn.qltc.sokysu.khoi.widget.blockSavings
import vn.qltc.sokysu.khoi.widget.blockStreak
import vn.qltc.sokysu.khoi.widget.blockUpcoming
import vn.qltc.sokysu.khoi.widget.nearSquare
import vn.qltc.sokysu.khoi.widget.widgetFace as blockFace
import vn.qltc.sokysu.khoi.widget.widgetViews as blockViews
import vn.qltc.sokysu.ui.AppStrings

/** Every widget the launcher offers. A new one needs an entry here, a receiver in the manifest and its res/xml file. */
internal enum class WidgetKind(
    val provider: Class<out DeskWidget>, @DrawableRes val preview: Int, private val vi: String, private val en: String,
    private val classic: (Context, WidgetData, SizeF) -> RemoteViews, private val block: (Context, WidgetData, SizeF) -> RemoteViews, val sizes: List<SizeF> = usualSizes,
) {
    DAY(LedgerWidget::class.java, R.drawable.widget_preview, "Hôm nay còn chi được", "Left to spend today",
        { context, data, size -> widgetViews(context, widgetFace(data.view, data.hidden, data.s), size, data.s) },
        { context, data, size -> blockViews(context, blockFace(data.view, data.hidden, data.s, data.setup.day), size, data.s, data.setup, data.shown) }),
    QUICK(QuickWidget::class.java, R.drawable.widget_preview_quick, "Ghi nhanh", "Quick entry",
        { context, data, size -> quickViews(context, data.shortcuts, size, data.s) }, ::blockQuick, listOf(SizeF(110f, 50f), SizeF(250f, 50f), SizeF(250f, 110f))),
    MONTH(MonthWidget::class.java, R.drawable.widget_preview_month, "Tháng này", "This month",
        { context, data, size -> monthViews(context, monthFace(data), size) }, ::blockMonth),
    CATEGORIES(CategoriesWidget::class.java, R.drawable.widget_preview_categories, "Tiền đi đâu", "Where it goes",
        { context, data, size -> listViews(context, categoriesFace(data), size, data.s) }, ::blockCategories),
    CARDS(CardsWidget::class.java, R.drawable.widget_preview_cards, "Số dư thẻ", "Card balances",
        { context, data, size -> listViews(context, cardsFace(data), size, data.s) }, ::blockCards),
    STREAK(StreakWidget::class.java, R.drawable.widget_preview_streak, "Chuỗi chốt sổ", "Closing streak",
        { context, data, size -> streakViews(context, data.view.streak, size, data.s) }, ::blockStreak),
    RECENT(RecentWidget::class.java, R.drawable.widget_preview_recent, "Khoản gần đây", "Latest entries",
        { context, data, size -> listViews(context, recentFace(data), size, data.s) }, ::blockRecent),
    UPCOMING(UpcomingWidget::class.java, R.drawable.widget_preview_upcoming, "Sắp đến hạn", "Coming up",
        { context, data, size -> listViews(context, upcomingFace(data), size, data.s) }, ::blockUpcoming),
    SAVINGS(SavingsWidget::class.java, R.drawable.widget_preview_savings, "Để dành", "Savings",
        { context, data, size -> listViews(context, savingsFace(data), size, data.s) }, ::blockSavings);

    /** In the look the app has right now. The classic one has no settings yet, but an amount that was hidden stays hidden in it. */
    fun draw(context: Context, data: WidgetData, size: SizeF): RemoteViews = when {
        Skin.saved(context) != Skin.BLOCK -> classic(context, if (data.setup.amounts == Amounts.HIDE) data.with(WidgetSetup(amounts = Amounts.HIDE)) else data.with(WidgetSetup()), size)
        honorLauncher -> blockCell(context, this, data, size) ?: block(context, data, size).nearSquare()
        else -> block(context, data, size)
    }
    fun component(context: Context) = ComponentName(context, provider)
    fun title(s: AppStrings) = s.pick(vi, en)

    companion object {
        /** Null for the first widget: its broadcasts, such as a new day, concern all of them. */
        fun of(widget: DeskWidget): WidgetKind? = entries.firstOrNull { it != DAY && it.provider == widget.javaClass }
    }
}
