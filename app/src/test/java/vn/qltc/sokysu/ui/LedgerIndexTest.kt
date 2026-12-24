package vn.qltc.sokysu.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.qltc.sokysu.data.CardType
import vn.qltc.sokysu.data.Entry
import vn.qltc.sokysu.data.JournalLine
import vn.qltc.sokysu.data.Kind
import vn.qltc.sokysu.data.LedgerIndex
import vn.qltc.sokysu.data.OTHER
import vn.qltc.sokysu.data.PENDING
import vn.qltc.sokysu.data.PayMethod
import vn.qltc.sokysu.data.SYNCED
import vn.qltc.sokysu.data.Topup
import vn.qltc.sokysu.data.UNKNOWN
import vn.qltc.sokysu.data.WalletCard
import vn.qltc.sokysu.data.balance
import vn.qltc.sokysu.data.categories
import vn.qltc.sokysu.data.journalLines
import vn.qltc.sokysu.data.needsCard
import vn.qltc.sokysu.data.payMethod
import vn.qltc.sokysu.data.resolveCard
import vn.qltc.sokysu.data.searchText
import vn.qltc.sokysu.data.spending
import java.text.Normalizer
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.random.Random

/** The index must say exactly what the screens used to work out row by row, only sooner. */
class LedgerIndexTest {
    private val today = LocalDate.of(2026, 12, 25)

    private class Ledger(val entries: List<Entry>, val cards: List<WalletCard>, val topups: List<Topup>)

    private fun ledger(size: Int, seed: Int): Ledger {
        val random = Random(seed)
        val units = listOf("EUR", "VND")
        // Two cards share an alias on purpose: an ambiguous name must stay unassigned.
        val cards = List(random.nextInt(0, 9)) { i ->
            WalletCard(
                id = "card$i", name = "Thẻ $i", aliases = "Visa •• 40$i\n  Ví Đỏ  \n${if (i < 2) "Trùng" else "Wallet $i"}", currency = units.random(random),
                type = CardType.entries.random(random).name, initial = random.nextLong(0, 900_000), sync = listOf(SYNCED, PENDING).random(random),
            )
        }
        val places = List(150) { "Cửa hàng $it Nguyễn Huệ" } + listOf("Phở Hà Nội", "Café am Markt", "REWE City 0412", "ĐIỆN LỰC", "İstanbul ΣΊΣΥΦΟΣ", "")
        val raw = cards.flatMap { it.aliasList + it.name.uppercase() } + listOf("", " trùng ", "Lạ 7", "TIỀN MẶT")
        val entries = List(size) { i ->
            Entry(
                id = "e$i", date = today.minusDays(random.nextLong(0, if (size < 1_000) 45 else 1_100)).toString(), time = "%02d:%02d".format(random.nextInt(24), random.nextInt(60)),
                amount = random.nextLong(1, 90_000), currency = units.random(random), merchant = places.random(random),
                cardRaw = if (random.nextInt(3) == 0) raw.random(random) else "",
                cardId = (cards.map(WalletCard::id) + PayMethod.entries.map(PayMethod::id) + listOf("", "", "đã xóa")).random(random),
                cardName = (cards.map(WalletCard::name) + listOf(UNKNOWN, "Tiền mặt", "Ví điện tử", "")).random(random),
                category = (categories + "Tự đặt").random(random), kind = Kind.entries.random(random).name, note = if (random.nextInt(4) == 0) "ghi chú\nđặt trước $i" else "",
                deleted = random.nextInt(12) == 0, sync = listOf(SYNCED, SYNCED, PENDING).random(random),
            )
        }.sortedWith(compareByDescending(Entry::date).thenByDescending(Entry::time).thenBy(Entry::id))
        val topups = List(size / 10) { i ->
            Topup(
                id = if (random.nextBoolean() && entries.isNotEmpty()) entries.random(random).id + (if (random.nextBoolean()) "" else "x$i") else "t$i",
                cardId = "card${random.nextInt(9)}", date = today.toString(), amount = random.nextLong(-5_000, 50_000), currency = units.random(random),
                note = "", voided = random.nextInt(5) == 0, sync = listOf(SYNCED, PENDING).random(random),
            )
        }.distinctBy(Topup::id)
        return Ledger(entries, cards, topups)
    }

    // What the screens did before the index existed.
    private fun oldFigure(card: WalletCard, data: Ledger): Long {
        val rows = data.entries.filter { resolveCard(it, data.cards)?.id == card.id }
        if (card.prepaid) return balance(card, rows, data.topups)
        return spending(rows.filter { it.date.startsWith(YearMonth.from(today).toString()) }, false)[card.currency] ?: 0
    }

    private fun oldSearchText(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    private fun oldIsOpen(entry: Entry, cards: List<WalletCard>) =
        entry.active && (needsCard(entry, cards) || entry.effectiveKind == Kind.EXPENSE && entry.category == OTHER)

    private fun oldSelect(filter: JournalFilter, data: Ledger, s: AppStrings): List<Entry> {
        val words = oldSearchText(filter.query).split(' ').filter(String::isNotBlank)
        return data.entries.filter { !it.deleted }.filter { entry ->
            (filter.category.isEmpty() || entry.category == filter.category) &&
                (filter.from.isEmpty() || entry.date >= filter.from) && (filter.to.isEmpty() || entry.date <= filter.to) &&
                (!filter.open || oldIsOpen(entry, data.cards)) &&
                when (filter.flow) {
                    Kind.INCOME.name -> entry.effectiveKind == Kind.INCOME
                    Kind.EXPENSE.name -> entry.effectiveKind == Kind.EXPENSE || entry.effectiveKind == Kind.REFUND
                    else -> true
                } &&
                (words.isEmpty() || oldSearchText("${entry.merchant} ${entry.note} ${entry.category} ${s.categoryLabel(entry.category)} ${entry.cardName} ${payMethod(entry)?.let(s::methodLabel).orEmpty()}").let { text -> words.all { it in text } })
        }
    }

    @Test
    fun cardsMatchTheRowByRowAnswer() {
        for (seed in 0 until 60) {
            val data = ledger(size = seed * 7, seed)
            val index = LedgerIndex(data.entries, data.cards, data.topups, today)
            val ids = data.entries.mapTo(HashSet(), Entry::id)
            data.cards.forEach { card ->
                val book = index.book(card)
                assertEquals("Hạt giống $seed, ${card.name}", oldFigure(card, data), book.figure)
                assertEquals(data.entries.filter { !it.deleted && resolveCard(it, data.cards)?.id == card.id }, book.history)
                assertEquals(data.topups.filter { it.cardId == card.id && !it.voided && it.id !in ids }, book.topups)
            }
            assertEquals(data.entries.filter(Entry::active), index.active)
            assertEquals(index.active.count { needsCard(it, data.cards) }, index.unassigned)
            assertEquals(index.visible.count { oldIsOpen(it, data.cards) }, index.openCount)
            assertEquals(data.entries.count { it.sync != SYNCED } + data.cards.count { it.sync != SYNCED } + data.topups.count { it.sync != SYNCED }, index.pending)
        }
    }

    @Test
    fun filtersFindTheSameEntriesInBothLanguages() {
        val queries = listOf("", "pho ha", "PHỞ", "đỏ", "do", "dien luc", "tien mat", "cash", "wallet dining", "khác", "other", "chuyen khoan", "bank transfer",
            "ghi chu dat truoc", "nguyen  hue 14", "istanbul", "σίσυφος", "không có đâu", "tu dat")
        for (seed in 0 until 40) {
            val data = ledger(size = 40 + seed * 5, seed)
            val index = LedgerIndex(data.entries, data.cards, data.topups, today)
            val random = Random(seed)
            for (s in AppLang.entries.map(::stringsFor)) queries.forEach { query ->
                val filter = JournalFilter(
                    query, category = if (random.nextInt(3) == 0) (categories + "Tự đặt").random(random) else "", open = random.nextInt(4) == 0,
                    from = if (random.nextInt(4) == 0) today.minusDays(20).toString() else "", to = if (random.nextInt(4) == 0) today.minusDays(5).toString() else "",
                    flow = listOf("", "", Kind.INCOME.name, Kind.EXPENSE.name).random(random),
                )
                assertEquals("Hạt giống $seed, $filter", oldSelect(filter, data, s), filter.select(index, s))
            }
        }
    }

    @Test
    fun searchTextIsUnchanged() {
        val samples = listOf("", "REWE City 0412", "Phở Hà Nội", "ĐIỆN LỰC", "e\u0301", " \u0301x", "İstanbul", "ΣΊΣΥΦΟΣ", "\u212Aelvin", "ﬁn 🎉 Ünïcødé", "tab\tnbsp\u00a0")
        samples.forEach { assertEquals(it, oldSearchText(it), searchText(it)) }
        val random = Random(3)
        repeat(2_000) {
            val text = String(CharArray(random.nextInt(12)) { listOf('a'..'z', 'A'..'Z', ' '..'/', 'À'..'ỹ', '\u0300'..'\u036f').random(random).random(random) })
            assertEquals(text, oldSearchText(text), searchText(text))
        }
    }

    @Test
    fun journalLinesKeepOrderAndOfferOnlyRealExpensesToSplit() {
        val index = LedgerIndex(ledger(300, 5).entries, emptyList(), emptyList(), today)
        val lines = index.journal
        assertEquals(index.visible, lines.filterIsInstance<JournalLine.Row>().map { it.entry })
        val days = lines.filterIsInstance<JournalLine.Day>()
        assertEquals(index.visible.map(Entry::date).distinct(), days.map { it.date })
        days.forEach { day ->
            assertEquals(index.visible.filter { it.date == day.date && it.active && it.effectiveKind == Kind.EXPENSE }.map(Entry::id), day.splittable)
        }
        assertTrue(journalLines(emptyList()).isEmpty())
        val card = WalletCard(id = "gone", name = "Đã gỡ", currency = "EUR", initial = 500)
        assertEquals("Thẻ không có trong sổ", 0L, LedgerIndex.EMPTY.book(card).figure)
        assertEquals("Thẻ mới, chưa có giao dịch", 500L, LedgerIndex(emptyList(), listOf(card), emptyList(), today).book(card).figure)
    }

    /** Prints what one screen costs on a long ledger. The limits are generous: they catch a lost index, not a slow machine. */
    @Test
    fun twentyThousandEntries() {
        val data = generateSequence(11) { it + 1 }.map { ledger(20_000, it) }.first { it.cards.size == 8 }
        val s = stringsFor(AppLang.VI)
        val index = LedgerIndex(data.entries, data.cards, data.topups, today)
        fun <T> best(work: () -> T): Double = List(7) { val start = System.nanoTime(); work(); (System.nanoTime() - start) / 1e6 }.min()
        fun show(name: String, before: Double, after: Double) { println("20.000 dòng · %-28s trước %8.2f ms   sau %8.3f ms".format(name, before, after)) }

        val build = best { LedgerIndex(data.entries, data.cards, data.topups, today).also { it.texts } }
        println("20.000 dòng · dựng chỉ mục (chạy nền)      %.1f ms".format(build))
        val cardsBefore = best { data.cards.sumOf { oldFigure(it, data) } }
        val cardsAfter = best { data.cards.sumOf { index.book(it).figure } }
        show("số dư của 8 thẻ", cardsBefore, cardsAfter)
        val filter = JournalFilter("pho ha")
        val searchBefore = best { oldSelect(filter, data, s) }
        val searchAfter = best { filter.select(index, s) }
        show("một phím gõ tìm kiếm", searchBefore, searchAfter)
        show("đếm khoản cần xử lý", best { data.entries.count { oldIsOpen(it, data.cards) } }, best { index.openCount })
        val copy = data.entries.map { it.copy(id = String(it.id.toCharArray()), merchant = String(it.merchant.toCharArray())) }
        println("20.000 dòng · so sánh hai danh sách bằng nhau từng dòng %.2f ms".format(best { copy == data.entries }))
        assertTrue(cardsAfter < cardsBefore && searchAfter < searchBefore)
        assertTrue("Dựng chỉ mục mất $build ms", build < 5_000)
        assertTrue("Một phím gõ mất $searchAfter ms", searchAfter < 500)
    }
}
