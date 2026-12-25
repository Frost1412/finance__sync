package vn.qltc.sokysu.data

import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

const val CARD_RESET_PREFIX = "card_reset:"

/** Monthly reset configuration for a prepaid card, stored locally in Preferences (no DB migration needed). */
data class CardResetRule(
    val day: Int,
    val auto: Boolean = false,
    val lastReset: String = "",
)

private const val RESET_ID = "reset-"

/** The same card and day give the same id on every device, so two phones resetting one cycle leave a single row. */
fun resetId(cardId: String, date: String): String = RESET_ID + UUID.nameUUIDFromBytes("$cardId|$date".toByteArray())

/**
 * A reset is a line drawn under the days before its date. Its amount only undoes what that same day already
 * held when the user reset by hand; a reset on the day of the cycle counts the whole day and stays at zero.
 */
val Topup.isReset: Boolean get() = adjustment && id.startsWith(RESET_ID)

/** Date of the last reset of [card], or "" when it never had one. */
fun cycleStart(card: WalletCard, topups: List<Topup>): String =
    topups.filter { it.isReset && !it.voided && it.cardId == card.id && it.currency == card.currency }.maxOfOrNull(Topup::date).orEmpty()

fun resetPrefKey(cardId: String): String = CARD_RESET_PREFIX + cardId

fun encodeResetRule(rule: CardResetRule): String = "${rule.day.coerceIn(1, 31)}|${rule.auto}|${rule.lastReset}"

fun decodeResetRule(raw: String?): CardResetRule? {
    if (raw.isNullOrBlank()) return null
    val parts = raw.split("|")
    val day = parts.firstOrNull()?.toIntOrNull()?.takeIf { it in 1..31 } ?: return null
    val auto = parts.getOrNull(1)?.toBooleanStrictOrNull() ?: false
    val last = parts.getOrNull(2).orEmpty()
    return CardResetRule(day = day, auto = auto, lastReset = last)
}

/** Most recent monthly reset date on or before [today], clamping days 29–31 to the month length. */
fun cycleDateFor(today: LocalDate, day: Int): LocalDate {
    val safeDay = day.coerceIn(1, 31)
    val thisMonth = YearMonth.from(today)
    val candidate = thisMonth.atDay(minOf(safeDay, thisMonth.lengthOfMonth()))
    if (candidate <= today) return candidate
    val prevMonth = thisMonth.minusMonths(1)
    return prevMonth.atDay(minOf(safeDay, prevMonth.lengthOfMonth()))
}

fun nextResetDate(today: LocalDate, day: Int): LocalDate {
    val safeDay = day.coerceIn(1, 31)
    val thisMonth = YearMonth.from(today)
    val candidate = thisMonth.atDay(minOf(safeDay, thisMonth.lengthOfMonth()))
    if (candidate > today) return candidate
    val nextMonth = thisMonth.plusMonths(1)
    return nextMonth.atDay(minOf(safeDay, nextMonth.lengthOfMonth()))
}

fun isResetDue(rule: CardResetRule, today: LocalDate): Boolean {
    val latestCycle = cycleDateFor(today, rule.day).toString()
    return rule.lastReset.isBlank() || rule.lastReset < latestCycle
}
