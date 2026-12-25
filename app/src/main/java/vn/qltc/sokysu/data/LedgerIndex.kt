package vn.qltc.sokysu.data

import java.time.LocalDate
import java.time.YearMonth

/** One line of the journal: a day heading or an entry below it. */
sealed interface JournalLine {
    data class Day(val date: String, val splittable: List<String>) : JournalLine
    data class Row(val entry: Entry) : JournalLine
}

/** A card with everything booked on it. [figure] is the balance of a prepaid card, or this month's net spending. */
class CardBook(val history: List<Entry>, val topups: List<Topup>, val figure: Long)

/**
 * What the screens keep asking the ledger, answered once per change and away from the main thread. The figures
 * come from the same functions as everywhere else; only the repetition is gone. Never changes after it is built.
 */
class LedgerIndex(
    val entries: List<Entry>,
    val cards: List<WalletCard>,
    val topups: List<Topup>,
    today: LocalDate,
    val exchange: Exchange = Exchange(),
) {
    /** All that decides which card paid; a long ledger repeats a handful of these thousands of times. */
    private data class Payer(val cardId: String, val cardRaw: String, val cardName: String, val currency: String)

    val active = entries.filter(Entry::active)
    val visible = entries.filter { !it.deleted }
    val pending = entries.count { it.sync != SYNCED } + cards.count { it.sync != SYNCED } + topups.count { it.sync != SYNCED }

    private val books: Map<String, CardBook>
    private val open = HashSet<String>()
    /** Active entries whose card nobody has named yet. */
    val unassigned: Int

    init {
        val payers = HashMap<Payer, WalletCard?>()
        val booked = HashMap<String, MutableList<Entry>>()
        var unknown = 0
        entries.forEach { entry ->
            val payer = Payer(entry.cardId, entry.cardRaw, entry.cardName, entry.currency)
            // Not getOrPut: "no card" is an answer worth remembering too.
            if (payer !in payers) payers[payer] = resolveCard(entry, cards)
            val card = payers[payer]
            if (card != null) booked.getOrPut(card.id, ::ArrayList) += entry
            val cardless = card == null && payMethod(entry) == null
            if (entry.active && cardless) unknown++
            if (entry.active && (cardless || entry.effectiveKind == Kind.EXPENSE && entry.category == OTHER)) open += entry.id
        }
        unassigned = unknown
        val ids = entries.mapTo(HashSet(), Entry::id)
        val month = YearMonth.from(today).toString()
        books = cards.associate { card ->
            val rows = booked[card.id].orEmpty()
            card.id to CardBook(
                history = rows.filter { !it.deleted },
                topups = topups.filter { it.cardId == card.id && !it.voided && it.id !in ids },
                figure = if (card.prepaid) balance(card, rows, topups, exchange)
                else {
                    val inCard = rows.filter { it.date.startsWith(month) }.mapNotNull { row ->
                        entryInCardCurrency(row, card, exchange)?.let { row.copy(amount = it, currency = card.currency) }
                    }
                    spendingValues(inCard, own = false).sumOf(SpendingValue::amount)
                },
            )
        }
    }

    /** Entries that still need a card or a category. */
    val openCount get() = open.size
    val hasIncome = visible.any { it.effectiveKind == Kind.INCOME }
    /** In use, most frequent first. */
    val categories = visible.groupingBy(Entry::category).eachCount().entries.sortedByDescending { it.value }.map { it.key }
    val journal = journalLines(visible)

    /** Searchable text of each visible entry, without names that depend on the language. Waits for the first search. */
    val texts by lazy { visible.map { searchText("${it.merchant} ${it.note} ${it.category} ${it.cardName}") } }

    fun book(card: WalletCard): CardBook = books[card.id] ?: CardBook(emptyList(), emptyList(), 0)
    fun isOpen(entry: Entry) = entry.id in open

    companion object { val EMPTY = LedgerIndex(emptyList(), emptyList(), emptyList(), LocalDate.of(1970, 1, 1)) }
}

fun journalLines(entries: List<Entry>): List<JournalLine> = buildList(entries.size + entries.size / 8) {
    entries.groupBy(Entry::date).forEach { (day, rows) ->
        add(JournalLine.Day(day, rows.filter { it.active && it.effectiveKind == Kind.EXPENSE }.map(Entry::id)))
        rows.forEach { add(JournalLine.Row(it)) }
    }
}
