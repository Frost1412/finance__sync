package vn.qltc.sokysu.data

/** Everything one person still owes in one currency, oldest bill first. */
data class Owed(val person: String, val currency: String, val rows: List<Debt>) {
    val left get() = rows.sumOf(Debt::left)
    val since get() = rows.minOf(Debt::date)
}

fun samePerson(a: String, b: String): Boolean = searchText(a.trim()) == searchText(b.trim())

/** A debt lives only as long as its bill: voided, deleted or no longer split means nobody owes anything for it. */
fun validDebts(debts: List<Debt>, entries: List<Entry>): List<Debt> {
    if (debts.isEmpty()) return emptyList()
    val bills = entries.filter { it.active && it.split }.mapTo(HashSet(), Entry::id)
    return debts.filter { it.entryId in bills }
}

fun owed(debts: List<Debt>, entries: List<Entry>): List<Owed> =
    validDebts(debts, entries).filter { it.left > 0 }.groupBy { searchText(it.person.trim()) to it.currency }.values
        .map { rows -> rows.sortedWith(compareBy(Debt::date, Debt::id)).let { Owed(it.last().person, it.first().currency, it) } }
        .sortedWith(compareBy<Owed> { it.since }.thenBy { it.person })

/**
 * One row per person and bill, so undoing one bill of a whole split day leaves the others right.
 * What was already paid back on [before] follows the same person into the new split, up to what they owe now.
 */
fun splitDebts(entries: List<Entry>, shares: List<Long>, names: List<String>, before: List<Debt>): List<Debt> {
    val weights = entries.map(Entry::amount)
    val people = LinkedHashMap<String, Pair<String, Long>>()
    shares.drop(1).forEachIndexed { index, share ->
        val name = names.getOrNull(index).orEmpty().trim()
        if (name.isNotEmpty() && share > 0) people.merge(searchText(name), name to share) { a, b -> a.first to a.second + b.second }
    }
    return people.flatMap { (key, person) ->
        val old = before.filter { searchText(it.person.trim()) == key }
        val rows = entries.zip(allocate(person.second, weights)).filter { it.second > 0 }.map { (entry, amount) ->
            Debt(entryId = entry.id, person = person.first, amount = amount, currency = entry.currency, date = entry.date)
        }
        payBack(rows, minOf(old.sumOf(Debt::paid), rows.sumOf(Debt::amount)), old.maxOfOrNull(Debt::paidOn).orEmpty())
    }
}

/** Fills [rows] from the first on until [amount] is used up. */
fun payBack(rows: List<Debt>, amount: Long, date: String): List<Debt> {
    var rest = amount
    return rows.map { row ->
        val part = minOf(rest, row.left)
        rest -= part
        if (part == 0L) row else row.copy(paid = row.paid + part, paidOn = date)
    }
}
