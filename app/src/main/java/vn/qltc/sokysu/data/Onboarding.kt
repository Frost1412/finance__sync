package vn.qltc.sokysu.data

import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONObject

/** Why someone installed the app. Each wish adds or removes a later screen and picks the closing suggestion. */
enum class Wish { TRACK, LIMIT, SPLIT, CARDS }

enum class GuideStep { LANGUAGE, WELCOME, WISHES, CURRENCY, LIMIT, METHOD, REMINDER, FIRST, DONE }

/** The one thing worth trying after the guide. */
enum class NextMove { LIMIT, CARD, SPLIT, CATEGORY_LIMIT, ANALYSIS, CLOSE_DAY }

/**
 * Where someone stands in the first-run guide and what they answered so far. An answer counts only once its
 * screen has been left by going forward, and the ledger is not touched before the guide ends.
 */
data class Guide(
    val step: GuideStep = GuideStep.LANGUAGE,
    val wishes: Set<Wish> = emptySet(),
    val currency: String = "",
    /** As typed on the keypad. Empty keeps whatever is set today, and so does an empty [reminder]. */
    val limit: String = "",
    val method: String = "",
    val reminder: String = "",
    /** Opened from Settings, so it may cover a ledger that is in use. */
    val asked: Boolean = false,
    /** That ledger has entries, and they tell the usual currency and payment better than a question. */
    val known: Boolean = false,
    /** The first entry has been offered, so whatever the ledger holds now came from the guide itself. */
    val offered: Boolean = false,
) {
    val steps: List<GuideStep> get() = GuideStep.entries.filter {
        when (it) {
            GuideStep.CURRENCY, GuideStep.METHOD, GuideStep.FIRST -> !known
            GuideStep.LIMIT -> wishes.isEmpty() || Wish.LIMIT in wishes
            GuideStep.REMINDER -> wishes.isEmpty() || Wish.LIMIT in wishes || Wish.TRACK in wishes
            else -> true
        }
    }

    /** Until the wishes are settled the longest route counts, so the bar can jump ahead but never back. */
    val progress: Float get() {
        val route = if (step > GuideStep.WISHES) steps else copy(wishes = emptySet()).steps
        return route.indexOf(step).coerceAtLeast(0) / route.lastIndex.toFloat()
    }

    fun next(): Guide = copy(step = steps.firstOrNull { it > step } ?: step)

    /** Null on the first screen. A first entry that is already saved is not asked for again. */
    fun back(logged: Boolean): Guide? =
        steps.lastOrNull { it < step && !(logged && it == GuideStep.FIRST) }
            ?.let { copy(step = it, offered = offered || step >= GuideStep.FIRST) }

    fun passed(screen: GuideStep): Boolean = screen in steps && screen < step

    /** An amount typed for one currency means nothing in another. */
    fun withCurrency(code: String): Guide = if (code == currency) this else copy(currency = code, limit = "")

    /** The limit to save, or null when there is nothing to change. */
    fun goal(): Goal? = if (passed(GuideStep.LIMIT)) typedGoal() else null

    /** The same while the amount is still being typed. */
    fun typedGoal(): Goal? = if (currency.isEmpty() || limit.none { it in '1'..'9' }) null
    else Goal(currency, amount = parseMoney(limit.trimEnd(','), currency))

    fun reminderTime(): LocalTime? = if (passed(GuideStep.REMINDER) && reminder.isNotEmpty()) LocalTime.parse(reminder) else null

    /** Unfinished business first, then whatever the guide itself could not set up. */
    fun nextMove(limited: Boolean): NextMove = when {
        Wish.LIMIT in wishes && !limited -> NextMove.LIMIT
        Wish.CARDS in wishes -> NextMove.CARD
        Wish.SPLIT in wishes -> NextMove.SPLIT
        Wish.LIMIT in wishes -> NextMove.CATEGORY_LIMIT
        Wish.TRACK in wishes -> NextMove.ANALYSIS
        else -> NextMove.CLOSE_DAY
    }

    fun json(): String = JSONObject().put("step", step.name).put("wishes", wishes.joinToString(",") { it.name })
        .put("currency", currency).put("limit", limit).put("method", method).put("reminder", reminder)
        .put("asked", asked).put("known", known).put("offered", offered).toString()
}

/** Null for anything unreadable: starting over beats being stuck on a broken screen. */
fun guideOf(json: String?): Guide? = runCatching {
    val saved = JSONObject(json!!)
    val guide = Guide(
        GuideStep.valueOf(saved.getString("step")),
        saved.getString("wishes").split(',').filter(String::isNotEmpty).mapTo(LinkedHashSet()) { Wish.valueOf(it) },
        saved.getString("currency").also { if (it.isNotEmpty()) currencyCode(it) }, saved.getString("limit"), saved.getString("method"),
        saved.getString("reminder").also { if (it.isNotEmpty()) LocalTime.parse(it) },
        saved.getBoolean("asked"), saved.getBoolean("known"), saved.getBoolean("offered"),
    )
    require(guide.currency.isNotEmpty() || guide.step <= GuideStep.CURRENCY)
    guide.typedGoal()
    if (guide.step in guide.steps) guide else guide.back(logged = false)
}.getOrNull()

/**
 * The guide to show right now, if any. [logged] means at least one entry, [used] any trace of earlier use.
 * Someone with a ledger must never see it, not even for a moment, so nothing is decided before it is [loaded].
 */
fun guideFor(saved: Guide?, seen: Boolean, loaded: Boolean, logged: Boolean, used: Boolean, linked: Boolean): Guide? {
    if (!loaded) return null
    // The first entry is made inside the guide, so from that screen on data is expected, also after stepping back.
    val resumed = saved?.takeIf { it.asked || it.offered || it.step >= GuideStep.FIRST }
    return when {
        resumed != null -> if (resumed.step == GuideStep.FIRST && logged) resumed.next() else resumed
        seen || used || linked -> null
        else -> saved ?: Guide()
    }
}

/** What a full month allows per day. Three digits are enough for a figure introduced by "about". */
fun perDay(limit: Long, today: LocalDate): Long = roughly(limit / today.lengthOfMonth())

fun roughly(amount: Long): Long {
    var step = 1L
    while (amount / step >= 1000) step *= 10
    return amount / step * step
}

/** Before there is anything to count, the ledger speaks the currency picked in the guide. */
fun Overview.startingIn(chosen: String?): Overview =
    if (chosen == null || currencies.isNotEmpty() || budget != null) this else copy(currency = chosen)
