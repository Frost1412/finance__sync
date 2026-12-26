package vn.qltc.sokysu.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import vn.qltc.sokysu.data.DashboardRange

/** The large number of Today. */
internal enum class DayNumber { LEFT, SPENT, MONTH }
internal enum class MonthNumber { SPENT, INCOME, LEFT }
/** The sentence under the number of the month. */
internal enum class MonthLine { FLOW, AVERAGE, NONE }
/** What a category says about itself. */
internal enum class CategoryValue { AMOUNT, SHARE, BOTH }
internal enum class GoalOrder { OWN, NEAREST, DUE }
internal enum class GoalValue { BOTH, MISSING, SHARE }
internal enum class Flow { ALL, OUT, IN }
internal enum class Ahead(val days: Long) { WEEK(7), FORTNIGHT(14), MONTH(31) }
/** The categories of quick entry. */
internal enum class Shortcuts { OFTEN, OWN }
/** Whether amounts can be read: as for all widgets, or as this one says. */
internal enum class Amounts { APP, SHOW, HIDE }

/** What can be switched off. */
internal enum class Part { BAR, DETAIL, STREAK, TOTAL, FIRST, WEEK, CHART, TIME, BILL, DUE, STATEMENT }

/**
 * What one placed widget shows. Where nothing was chosen it is drawn as every widget was before there were settings. A widget only
 * looks at what concerns its kind.
 */
internal data class WidgetSetup(
    val day: DayNumber = DayNumber.LEFT,
    val month: MonthNumber = MonthNumber.SPENT,
    val line: MonthLine = MonthLine.FLOW,
    val range: DashboardRange = DashboardRange.MONTH,
    val category: CategoryValue = CategoryValue.AMOUNT,
    val goals: GoalOrder = GoalOrder.OWN,
    val goal: GoalValue = GoalValue.BOTH,
    val flow: Flow = Flow.ALL,
    val ahead: Ahead = Ahead.MONTH,
    val shortcuts: Shortcuts = Shortcuts.OFTEN,
    val amounts: Amounts = Amounts.APP,
    val off: Set<Part> = emptySet(),
    /** The commands of the widget, the first one the brightest; null for the usual ones of its kind. */
    val buttons: List<WidgetAction>? = null,
    /** The cards, goals or categories as the user arranged them, and those of them that are left out. */
    val order: List<String> = emptyList(),
    val left: Set<String> = emptySet(),
) {
    operator fun contains(part: Part) = part !in off

    /** A widget made for one thing stays with it: what is added to the ledger later does not join it. Everywhere else it comes last. */
    private val single get() = left.isNotEmpty() && order.count { it !in left } == 1
    fun shows(id: String) = id !in left && !(single && id !in order)

    /** [all] in the order of the user, without what was left out. */
    fun <T> arrange(all: List<T>, id: (T) -> String): List<T> = sorted(all, id).filter { shows(id(it)) }

    fun <T> sorted(all: List<T>, id: (T) -> String): List<T> {
        val place = order.withIndex().associate { it.value to it.index }
        return all.sortedBy { place[id(it)] ?: Int.MAX_VALUE }
    }

    /** Only what was chosen is written, so a default may still change for everyone else. */
    fun encode(): String = JSONObject().apply {
        val usual = WidgetSetup()
        CHOICES.forEach { choice -> choice.get(this@WidgetSetup).let { if (it != choice.get(usual)) put(choice.key, it.name) } }
        if (off.isNotEmpty()) put("off", JSONArray(off.map(Part::name)))
        buttons?.let { put("buttons", JSONArray(it.map(WidgetAction::name))) }
        if (order.isNotEmpty()) put("order", JSONArray(order))
        if (left.isNotEmpty()) put("left", JSONArray(left.toList()))
    }.toString()

    companion object {
        /** Anything that cannot be read, such as a name from a later version, is as if it had not been chosen. */
        fun decode(text: String?): WidgetSetup {
            val json = text?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return WidgetSetup()
            fun words(key: String) = json.optJSONArray(key)?.let { list -> (0 until list.length()).map(list::optString).filter(String::isNotEmpty) }
            val chosen = CHOICES.fold(WidgetSetup()) { setup, choice -> choice.read(setup, json.optString(choice.key)) }
            return chosen.copy(
                off = words("off").orEmpty().mapNotNull { name -> Part.entries.firstOrNull { it.name == name } }.toSet(),
                buttons = words("buttons")?.mapNotNull { name -> COMMANDS.firstOrNull { it.name == name } }?.distinct(),
                order = words("order").orEmpty().distinct(), left = words("left").orEmpty().toSet(),
            )
        }

        private class Choice<T : Enum<T>>(val key: String, private val all: List<T>, val get: (WidgetSetup) -> T, private val set: WidgetSetup.(T) -> WidgetSetup) {
            fun read(setup: WidgetSetup, name: String) = all.firstOrNull { it.name == name }?.let { setup.set(it) } ?: setup
        }

        private val CHOICES: List<Choice<*>> = listOf(
            Choice("day", DayNumber.entries, WidgetSetup::day) { copy(day = it) },
            Choice("month", MonthNumber.entries, WidgetSetup::month) { copy(month = it) },
            Choice("line", MonthLine.entries, WidgetSetup::line) { copy(line = it) },
            Choice("range", DashboardRange.entries, WidgetSetup::range) { copy(range = it) },
            Choice("category", CategoryValue.entries, WidgetSetup::category) { copy(category = it) },
            Choice("goals", GoalOrder.entries, WidgetSetup::goals) { copy(goals = it) },
            Choice("goal", GoalValue.entries, WidgetSetup::goal) { copy(goal = it) },
            Choice("flow", Flow.entries, WidgetSetup::flow) { copy(flow = it) },
            Choice("ahead", Ahead.entries, WidgetSetup::ahead) { copy(ahead = it) },
            Choice("shortcuts", Shortcuts.entries, WidgetSetup::shortcuts) { copy(shortcuts = it) },
            Choice("amounts", Amounts.entries, WidgetSetup::amounts) { copy(amounts = it) },
        )
    }
}

/** What a button on a widget can do, in the order in which they are offered. */
internal val COMMANDS = listOf(WidgetAction.ADD_EXPENSE, WidgetAction.ADD_INCOME, WidgetAction.CLOSE_DAY)

/** The settings of all placed widgets, by the number the launcher gave them. They stay on this device. */
internal object WidgetSetups {
    private fun prefs(context: Context) = context.getSharedPreferences("widget_setups", Context.MODE_PRIVATE)

    fun load(context: Context, id: Int): WidgetSetup = WidgetSetup.decode(prefs(context).getString("$id", null))

    fun save(context: Context, id: Int, setup: WidgetSetup) = prefs(context).edit().run { if (setup == WidgetSetup()) remove("$id") else putString("$id", setup.encode()) }.apply()

    /** A widget that is taken off the home screen takes its settings with it, and one that is restored gets a new number. */
    fun follow(context: Context, intent: Intent) {
        fun ids(key: String) = intent.getIntArrayExtra(key) ?: IntArray(0)
        when (intent.action) {
            AppWidgetManager.ACTION_APPWIDGET_DELETED -> intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                .takeIf { it != AppWidgetManager.INVALID_APPWIDGET_ID }?.let { prefs(context).edit().remove("$it").apply() }
            AppWidgetManager.ACTION_APPWIDGET_RESTORED -> {
                val pairs = ids(AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS).toList().zip(ids(AppWidgetManager.EXTRA_APPWIDGET_IDS).toList())
                val kept = pairs.map { (old, _) -> prefs(context).getString("$old", null) }
                prefs(context).edit().run {
                    pairs.forEach { (old, _) -> remove("$old") }
                    pairs.zip(kept).forEach { (pair, text) -> if (text != null) putString("${pair.second}", text) }
                    this
                }.apply()
            }
        }
    }
}
