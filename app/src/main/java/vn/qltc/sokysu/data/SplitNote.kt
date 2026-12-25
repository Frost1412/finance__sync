package vn.qltc.sokysu.data

/** The people's shares out of a stored summary, the user's own first; empty when it reads like nothing this app wrote. */
fun splitShares(note: String, currency: String): List<Long> = runCatching {
    note.lines().dropWhile { !it.startsWith("Phần mình — ") }.map { parseMoney(it.substringAfterLast(" — "), currency) }
}.getOrDefault(emptyList())

/** The names in front of those [count] shares; blank for the user and for whoever was not named. */
fun splitNames(note: String, count: Int): List<String> =
    note.lines().takeLast(count).mapIndexed { i, line -> line.substringBeforeLast(" — ").takeUnless { i == 0 || it == "Người ${i + 1}" }.orEmpty() }

/**
 * Names and shares [entries] were split into, the user first. A summary that covers more bills than these tells in what
 * proportion the others share the rest; without one the rest is a single share. Empty when they were not split together.
 */
fun savedSplit(entries: List<Entry>): List<Pair<String, Long>> {
    val note = entries.first().splitNote
    if (entries.any { !it.split || it.splitNote != note }) return emptyList()
    val mine = entries.sumOf { it.myShare ?: it.amount }
    val rest = entries.sumOf(Entry::amount) - mine
    val noted = splitShares(note, entries.first().currency)
    val others = noted.drop(1).takeIf { noted.firstOrNull() == mine && it.sum() == rest } ?: runCatching { allocate(rest, noted.drop(1)) }.getOrNull()
        ?: return listOf("" to mine, "" to rest)
    return splitNames(note, noted.size).zip(listOf(mine) + others)
}
