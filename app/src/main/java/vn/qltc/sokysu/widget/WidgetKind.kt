package vn.qltc.sokysu.widget

import android.content.ComponentName
import android.content.Context
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import vn.qltc.sokysu.R
import vn.qltc.sokysu.Skin
import vn.qltc.sokysu.khoi.widget.widgetFace as blockFace
import vn.qltc.sokysu.khoi.widget.widgetViews as blockViews
import vn.qltc.sokysu.ui.AppStrings

/** Every widget the launcher offers. A new one needs an entry here, a receiver in the manifest and its res/xml file. */
internal enum class WidgetKind(
    val provider: Class<out DeskWidget>, @DrawableRes val preview: Int, private val vi: String, private val en: String,
    val draw: (Context, WidgetData, SizeF) -> RemoteViews, val sizes: List<SizeF> = usualSizes,
) {
    DAY(LedgerWidget::class.java, R.drawable.widget_preview, "Hôm nay còn chi được", "Left to spend today",
        { context, data, size ->
            when (Skin.saved(context)) {
                Skin.CLASSIC -> widgetViews(context, widgetFace(data.view, data.hidden, data.s), size, data.s)
                Skin.BLOCK -> blockViews(context, blockFace(data.view, data.hidden, data.s), size, data.s)
            }
        }),
    QUICK(QuickWidget::class.java, R.drawable.widget_preview_quick, "Ghi nhanh", "Quick entry",
        { context, data, size -> Skin.saved(context).quickViews(context, data.shortcuts, size, data.s) }, listOf(SizeF(110f, 50f), SizeF(250f, 50f), SizeF(250f, 110f))),
    MONTH(MonthWidget::class.java, R.drawable.widget_preview_month, "Tháng này", "This month",
        { context, data, size -> Skin.saved(context).monthViews(context, monthFace(data), size) }),
    CATEGORIES(CategoriesWidget::class.java, R.drawable.widget_preview_categories, "Tiền đi đâu", "Where it goes",
        { context, data, size -> Skin.saved(context).listViews(context, categoriesFace(data), size, data.s) }),
    CARDS(CardsWidget::class.java, R.drawable.widget_preview_cards, "Số dư thẻ", "Card balances",
        { context, data, size -> Skin.saved(context).listViews(context, cardsFace(data), size, data.s) }),
    STREAK(StreakWidget::class.java, R.drawable.widget_preview_streak, "Chuỗi chốt sổ", "Closing streak",
        { context, data, size -> Skin.saved(context).streakViews(context, data.view.streak, size, data.s) }),
    RECENT(RecentWidget::class.java, R.drawable.widget_preview_recent, "Khoản gần đây", "Latest entries",
        { context, data, size -> Skin.saved(context).listViews(context, recentFace(data), size, data.s) }),
    UPCOMING(UpcomingWidget::class.java, R.drawable.widget_preview_upcoming, "Sắp đến hạn", "Coming up",
        { context, data, size -> Skin.saved(context).listViews(context, upcomingFace(data), size, data.s) }),
    SAVINGS(SavingsWidget::class.java, R.drawable.widget_preview_savings, "Để dành", "Savings",
        { context, data, size -> Skin.saved(context).listViews(context, savingsFace(data), size, data.s) });

    fun component(context: Context) = ComponentName(context, provider)
    fun title(s: AppStrings) = s.pick(vi, en)

    companion object {
        /** Null for the first widget: its broadcasts, such as a new day, concern all of them. */
        fun of(widget: DeskWidget): WidgetKind? = entries.firstOrNull { it != DAY && it.provider == widget.javaClass }
    }
}
