package vn.qltc.sokysu.data

import java.time.LocalDate

const val CARD_DUE_PREFIX = "card_due:"
/** How many days ahead a card is mentioned. */
const val DUE_NOTICE_DAYS = 3L

/** Monthly dates of a postpaid card. Stored in Preferences like [CardResetRule], so it stays on this device. */
data class CardDueRule(
    val statementDay: Int? = null, val dueDay: Int? = null,
    /** The due date the user has marked as paid. */
    val paid: String = "",
)

fun duePrefKey(cardId: String): String = CARD_DUE_PREFIX + cardId

fun encodeDueRule(rule: CardDueRule): String = "${rule.statementDay ?: ""}|${rule.dueDay ?: ""}|${rule.paid}"

fun decodeDueRule(raw: String?): CardDueRule? {
    val parts = raw?.split("|") ?: return null
    fun day(at: Int) = parts.getOrNull(at)?.toIntOrNull()?.takeIf { it in 1..31 }
    val paid = parts.getOrNull(2).orEmpty().takeIf { text -> runCatching { LocalDate.parse(text) }.isSuccess }.orEmpty()
    return CardDueRule(day(0), day(1), paid).takeIf { it.statementDay != null || it.dueDay != null }
}

/** The next [day] of a month, today included; days 29 to 31 move to the end of shorter months. */
fun onOrAfter(today: LocalDate, day: Int): LocalDate = nextResetDate(today.minusDays(1), day)

fun nextStatement(rule: CardDueRule, today: LocalDate): LocalDate? = rule.statementDay?.let { onOrAfter(today, it) }

/** Skips the due date that is already paid. */
fun nextDue(rule: CardDueRule, today: LocalDate): LocalDate? = rule.dueDay?.let { day ->
    val next = onOrAfter(today, day)
    if (rule.paid >= next.toString()) onOrAfter(next.plusDays(1), day) else next
}

/** The day of the statement still belongs to it, so a period runs from the day after one to the next. */
class StatementPeriods(val closed: SpendingPeriod, val running: SpendingPeriod)

fun statementPeriods(statementDay: Int, today: LocalDate): StatementPeriods {
    val last = cycleDateFor(today.minusDays(1), statementDay)
    return StatementPeriods(SpendingPeriod(cycleDateFor(last.minusDays(1), statementDay).plusDays(1), last), SpendingPeriod(last.plusDays(1), today))
}

/** Whole bills in the currency of the card, refunds taken off: what the bank will ask for. */
fun cardSpending(card: WalletCard, rows: List<Entry>, exchange: Exchange): Long =
    spendingValues(rows.mapNotNull { row ->
        entryInCardCurrency(row, card, exchange)?.let { row.copy(amount = it, currency = card.currency) }
    }, own = false).sumOf(SpendingValue::amount)

enum class UpcomingKind { BILL, DUE, STATEMENT }

/** Something with a date ahead. [amount] is null where the ledger does not know it. */
data class Upcoming(val kind: UpcomingKind, val name: String, val date: LocalDate, val amount: Long? = null, val currency: String = "", val cardId: String = "")

/** Card dates and recurring bills from [today] up to [days] ahead, nearest first. */
fun upcoming(entries: List<Entry>, cards: List<WalletCard>, rules: Map<String, CardDueRule>, today: LocalDate, days: Long): List<Upcoming> {
    val span = today..today.plusDays(days)
    // A price only repeats within one currency.
    val bills = spendingValues(entries, own = true).groupBy(SpendingValue::currency).flatMap { (currency, values) ->
        recurring(values, today).map { Upcoming(UpcomingKind.BILL, it.name, it.next, it.amount, currency) }
    }
    val dates = cards.filter { !it.prepaid }.flatMap { card ->
        val rule = rules[card.id] ?: return@flatMap emptyList()
        listOfNotNull(
            nextDue(rule, today)?.let { Upcoming(UpcomingKind.DUE, card.name, it, cardId = card.id) },
            nextStatement(rule, today)?.let { Upcoming(UpcomingKind.STATEMENT, card.name, it, cardId = card.id) },
        )
    }
    return (bills + dates).filter { it.date in span }.sortedWith(compareBy(Upcoming::date, Upcoming::kind, Upcoming::name))
}
