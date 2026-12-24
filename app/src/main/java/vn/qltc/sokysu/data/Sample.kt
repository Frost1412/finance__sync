package vn.qltc.sokysu.data

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

class SampleLedger(val cards: List<WalletCard>, val entries: List<Entry>, val goals: List<Goal>, val checks: List<DayCheck>)

/** Four months of plausible spending, identical for a given day, so every analysis has something to show. */
fun sampleLedger(today: LocalDate): SampleLedger {
    val revolut = WalletCard(id = "demo-revolut", name = "Revolut", currency = "EUR", initial = 34_000, sync = SYNCED)
    val visa = WalletCard(
        id = "demo-visa", name = "Visa Credit", currency = "EUR", type = "POSTPAID", color = "#E69A79", sync = SYNCED,
    )
    val entries = mutableListOf<Entry>()
    fun add(
        date: LocalDate, time: String, merchant: String, cents: Long, category: String, card: WalletCard?,
        share: Long? = null, kind: Kind = Kind.EXPENSE, method: PayMethod = PayMethod.MONEY,
    ) {
        val entry = Entry(
            id = "demo-${entries.size}", date = date.toString(), time = time, merchant = merchant, amount = cents,
            currency = "EUR", cardId = card?.id ?: method.id, cardName = card?.name ?: method.storedName, category = category,
            split = share != null, myShare = share, kind = kind.name, sync = SYNCED,
        )
        entries += if (share == null) entry else entry.copy(splitNote = splitSummary(listOf(entry), listOf(share, cents - share)))
    }
    fun ago(days: Int) = today.minusDays(days.toLong())

    add(ago(0), "18:42", "Trattoria Aurora", 4650, "Ăn uống", revolut, share = 1550)
    add(ago(0), "12:04", "REWE City", 2890, "Siêu thị", visa)
    add(ago(0), "08:15", "Café am Markt", 520, "Ăn uống", null)
    add(ago(1), "19:56", "Deutsche Bahn", 3840, "Di chuyển", visa)
    add(ago(2), "17:25", "Edeka", 6250, "Siêu thị", revolut)
    add(ago(4), "20:11", "Kino im Hof", 1500, "Giải trí", visa)
    add(ago(5), "12:00", "IKEA", 12495, "Mua sắm", visa)
    // Two loose ends, so closing the day has real questions to ask.
    entries += Entry(
        id = "demo-loose-category", date = today.toString(), time = "09:30", merchant = "Kiosk 24", amount = 340,
        currency = "EUR", cardId = CASH, cardName = "Tiền mặt", sync = SYNCED,
    )
    entries += Entry(
        id = "demo-loose-card", date = today.toString(), time = "13:10", merchant = "Rossmann", amount = 1185,
        currency = "EUR", cardRaw = "Visa •• 4021", category = "Mua sắm", sync = SYNCED,
    )

    repeat(4) { month ->
        val back = month.toLong()
        add(ago(10).minusMonths(back), "09:00", "Vodafone", 2999, "Hóa đơn", visa)
        add(ago(6).minusMonths(back), "07:30", "Netflix", if (month == 0) 1499 else 1299, "Giải trí", visa)
        add(today.plusDays(3).minusMonths(back + 1), "06:00", "FitX", 2490, "Sức khỏe", visa)
        add(ago(9).minusMonths(back), "09:00", "Studio Nord", 145_000, "Lương", null, kind = Kind.INCOME, method = PayMethod.TRANSFER)
        add(ago(8).minusMonths(back), "10:00", "Nạp tiền", 45_000, OTHER, revolut, kind = Kind.TOPUP)
    }
    val random = Random(1412)
    val shops = listOf("Lidl", "REWE City", "Edeka")
    val kitchens = listOf("Pizza Passo", "Trattoria Aurora", "Phở Hà Nội")
    val errands = listOf("Uniqlo", "Rossmann", "Amazon")
    for (day in 7..125) {
        val date = ago(day)
        if (day % 4 == 0) add(date, "18:05", shops[random.nextInt(3)], random.nextLong(1800, 5200), "Siêu thị", revolut)
        if (random.nextInt(10) < 4) add(date, "08:10", "Café am Markt", random.nextLong(320, 560), "Ăn uống", null)
        if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.FRIDAY && random.nextBoolean()) {
            add(date, "19:40", kitchens[random.nextInt(3)], random.nextLong(1300, 3200), "Ăn uống", revolut)
        }
        if (random.nextInt(9) == 0) add(date, "16:20", "Deutsche Bahn", random.nextLong(900, 4200), "Di chuyển", null, method = PayMethod.EWALLET)
        if (random.nextInt(16) == 0) {
            add(date, "15:00", errands[random.nextInt(3)], random.nextLong(1200, 4800), "Mua sắm", null, method = PayMethod.TRANSFER)
        }
    }
    return SampleLedger(
        listOf(revolut, visa), entries,
        goals = listOf(Goal("EUR", amount = 80_000), Goal("EUR", "Ăn uống", 18_000), Goal("EUR", "Mua sắm", 12_000)),
        checks = ((1..6) + (12..23)).map { DayCheck(ago(it).toString()) },
    )
}
