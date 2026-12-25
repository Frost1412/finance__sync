package vn.qltc.sokysu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** Debts, savings, own categories, card dates and the monthly report. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class MoneyPlansTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val opened = mutableListOf<LedgerDatabase>()
    private val today = LocalDate.of(2026, 12, 25)

    private fun memory() = Repository(
        Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java).allowMainThreadQueries().build().also { opened += it },
    )

    @After
    fun close() { opened.forEach(LedgerDatabase::close); NumberStyle.current = NumberStyle.DOTS }

    private fun buy(id: String, amount: Long, date: String = "2026-12-24", category: String = OTHER, currency: String = "EUR") =
        Entry(id = id, date = date, time = "10:00", amount = amount, currency = currency, merchant = "Quán", cardId = CASH, category = category)

    private suspend fun Repository.people() = owed(dao.allDebts(), dao.allEntries()).map { Triple(it.person, it.currency, it.left) }

    @Test
    fun namedPeopleOweTheirSharesUntilTheyPayBack() = runBlocking {
        val repo = memory()
        repo.save(buy("a", 9_000)); repo.save(buy("b", 3_001)); repo.save(buy("old", 1_000, "2026-12-23"))
        val summary = repo.split(listOf("a", "b"), listOf(4_001, 4_000, 4_000), listOf("Nam", ""))
        assertTrue("Nam" in summary && "Người 3" in summary)
        assertEquals("Chỉ người có tên mới bị theo dõi", listOf(Triple("Nam", "EUR", 4_000L)), repo.people())
        assertEquals("Mỗi hóa đơn một phần", setOf("a", "b"), repo.dao.allDebts().map { it.entryId }.toSet())
        repo.split(listOf("old"), listOf(500, 500), listOf(" nam "))
        assertEquals("Viết hoa hay thường vẫn là một người", 4_500L, repo.people().single().third)

        repo.receive("nam", "EUR", 1_500, today)
        assertEquals(3_000L, repo.people().single().third)
        assertEquals("Trả khoản cũ trước", 0L, repo.dao.allDebts().single { it.entryId == "old" }.left)
        for (wrong in listOf(0L, 3_001L)) assertThrows(IllegalArgumentException::class.java) { runBlocking { repo.receive("Nam", "EUR", wrong, today) } }

        assertEquals("Được trả lại không phải tiền vào", 0L, income(repo.dao.allEntries())["EUR"] ?: 0L)
        repo.split(listOf("a", "b"), listOf(6_001, 6_000), listOf("NAM"))
        assertEquals("Chia lại vẫn nhớ phần đã trả", 5_000L, repo.people().single().third)
        repo.clearSplit("b")
        assertTrue(repo.dao.allDebts().none { it.entryId == "b" })
        repo.void("a", deleted = false)
        repo.void("old", deleted = true)
        assertTrue(repo.people().isEmpty() && repo.dao.allDebts().isEmpty())
    }

    @Test
    fun editingTheAmountOfASplitBillForgetsWhoOwes() = runBlocking {
        val repo = memory()
        repo.save(buy("a", 9_000))
        repo.split(listOf("a"), listOf(4_500, 4_500), listOf("An"))
        repo.save(repo.dao.entry("a")!!.copy(note = "ghi chú"))
        assertEquals("Sửa ghi chú không đụng tới nợ", 1, repo.people().size)
        repo.save(repo.dao.entry("a")!!.copy(amount = 8_000))
        assertFalse(repo.dao.entry("a")!!.split)
        assertTrue(repo.people().isEmpty())
    }

    @Test
    fun savingsNeverDropBelowZeroAndPlanTheMonths() = runBlocking {
        val repo = memory()
        val trip = Saving(name = " Đà Lạt ", currency = "EUR", target = 100_000, due = "2027-03-01")
        repo.saveSaving(trip)
        repo.moveSaving(trip.id, 20_000)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repo.moveSaving(trip.id, -20_001) } }
        val saved = repo.dao.allSavings().single()
        assertEquals("Đà Lạt" to 20_000L, saved.name to saved.saved)
        SavingStatus(saved, today).let {
            assertEquals("Tháng 12 đến tháng 3 là bốn tháng", 20_000L, it.monthly)
            assertEquals(.2f, it.progress)
        }
        assertTrue(SavingStatus(saved, LocalDate.of(2027, 3, 2)).late)
        assertNull(SavingStatus(saved.copy(due = ""), today).monthly)
        assertTrue(SavingStatus(saved.copy(saved = 120_000), today).done)
        for (wrong in listOf(trip.copy(name = " "), trip.copy(target = 0), trip.copy(due = "mai"))) assertThrows(Exception::class.java) { runBlocking { repo.saveSaving(wrong) } }
    }

    private suspend fun Repository.book() = decodeCategories(dao.preferenceValue(CATEGORY_PREF))

    @Test
    fun ownCategoriesJoinTheListAndRenamingMovesEntries() = runBlocking {
        val repo = memory()
        assertEquals("Chưa đổi gì thì y như cũ", categories, repo.book().options(income = false))
        repo.addCategory(CustomCategory("  Thú  cưng ", "heart"))
        repo.addCategory(CustomCategory("Cho thuê", income = true))
        for (taken in listOf("thu cung", "ăn uống", "KHAC", "Lương", " ")) assertThrows(IllegalArgumentException::class.java) { runBlocking { repo.addCategory(CustomCategory(taken)) } }
        assertEquals(listOf("Thú cưng", OTHER), repo.book().options(income = false).takeLast(2))
        assertEquals("heart", repo.book().icon("Thú cưng"))
        assertTrue("Cho thuê" in repo.book().options(income = true) && "Cho thuê" !in repo.book().options(income = false))

        repo.save(buy("a", 1_000, category = "Thú cưng"))
        repo.saveGoal(Goal("EUR", "Thú cưng", 5_000))
        repo.dao.allEntries().forEach { repo.dao.upsert(it.copy(sync = SYNCED)) }
        repo.editCategory("Thú cưng", "star", "Mèo")
        repo.dao.entry("a")!!.let { assertEquals("Đổi tên phải được gửi lên Sheets", "Mèo" to PENDING, it.category to it.sync) }
        assertEquals(listOf(Goal("EUR", "Mèo", 5_000)), repo.dao.allGoals())
        repo.removeCategory("Mèo")
        assertEquals("Khoản cũ giữ tên", "Mèo", repo.dao.entry("a")!!.category)
        repo.hideCategory("Giải trí", true)
        assertFalse("Giải trí" in repo.book().options(income = false))
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repo.hideCategory(OTHER, true) } }
        repo.hideCategory("Giải trí", false)
        assertEquals(categories, repo.book().options(income = false))
        assertEquals("Dữ liệu hỏng thì về mặc định", CategoryBook(), decodeCategories("{"))
    }

    @Test
    fun aTypedCategoryNameIsNotAMerchant() {
        val rows = (1L..3L).map { buy("m$it", 1_000, today.minusMonths(it).toString(), "Thú cưng").copy(merchant = "Thú cưng") }
        assertTrue(recurring(spendingValues(rows, own = true), today).isEmpty())
        assertEquals(1, recurring(spendingValues(rows.map { it.copy(merchant = "Bác sĩ thú y") }, own = true), today).size)
    }

    @Test
    fun cardDatesFollowShortMonthsAndSkipWhatIsPaid() = runBlocking {
        val rule = CardDueRule(statementDay = 31, dueDay = 15)
        assertEquals(LocalDate.of(2027, 2, 28), nextStatement(rule, LocalDate.of(2027, 2, 1)))
        assertEquals("Đúng ngày thì vẫn là hôm đó", LocalDate.of(2026, 12, 15), nextDue(rule, LocalDate.of(2026, 12, 15)))
        assertEquals(LocalDate.of(2027, 1, 15), nextDue(rule, today))
        assertEquals(LocalDate.of(2027, 2, 15), nextDue(rule.copy(paid = "2027-01-15"), today))
        assertEquals(rule.copy(paid = "2027-01-15"), decodeDueRule(encodeDueRule(rule.copy(paid = "2027-01-15"))))
        listOf(null, "", "||", "0|40|", "x|y|z").forEach { assertNull("$it", decodeDueRule(it)) }
        statementPeriods(20, LocalDate.of(2026, 12, 20)).let {
            assertEquals("Ngày chốt còn thuộc kỳ đang chạy", SpendingPeriod(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 12, 20)), it.running)
            assertEquals(SpendingPeriod(LocalDate.of(2026, 10, 21), LocalDate.of(2026, 11, 20)), it.closed)
        }
        val repo = memory()
        val visa = WalletCard(id = "v", name = "Visa", currency = "EUR", type = CardType.POSTPAID.name)
        repo.saveCard(visa)
        repo.saveCardDue("v", 20, 27)
        fun ahead(rule: CardDueRule?) = upcoming(emptyList(), listOf(visa), listOfNotNull(rule).associateBy { "v" }, today, DUE_NOTICE_DAYS).map { it.kind to it.date }
        suspend fun saved() = decodeDueRule(repo.dao.preferenceValue(duePrefKey("v")))
        assertEquals(listOf(UpcomingKind.DUE to LocalDate.of(2026, 12, 27)), ahead(saved()))
        repo.markCardPaid("v", today)
        assertTrue("Đã trả thì thôi nhắc", ahead(saved()).isEmpty())
        repo.saveCardDue("v", 21, 27)
        assertEquals("Đổi ngày sao kê vẫn nhớ đã trả", "2026-12-27", saved()!!.paid)
        repo.saveCardDue("v", 21, 28)
        assertEquals("Đổi hạn thì tính lại", "", saved()!!.paid)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repo.saveCardDue("v", 32, null) } }
        repo.saveCardDue("v", null, null)
        assertNull(saved())
    }

    @Test
    fun backupsCarryTheNewTablesAndOldFilesStillOpen() = runBlocking {
        val old = memory()
        old.save(buy("a", 9_000)); old.split(listOf("a"), listOf(4_500, 4_500), listOf("An")); old.receive("An", "EUR", 500, today)
        old.saveCard(WalletCard(id = "v", name = "Visa", currency = "EUR", type = CardType.POSTPAID.name)); old.saveCardDue("v", 20, 5)
        old.addCategory(CustomCategory("Mèo", "heart")); old.hideCategory("Nhà ở", true)
        old.saveSaving(Saving(id = "s", name = "Xe", currency = "VND", target = 30_000_000)); old.moveSaving("s", 1_000_000)
        val file = exportBackupJson(old.dao.allEntries(), old.dao.allCards(), emptyList(), emptyList(), emptyList(), Exchange(), today,
            dueRules = mapOf("v" to CardDueRule(20, 5)), categories = old.book(), debts = old.dao.allDebts(), savings = old.dao.allSavings())
        val fresh = memory()
        fresh.addCategory(CustomCategory("Chó"))
        fresh.restore(decodeBackup(file))
        assertEquals(old.dao.allDebts(), fresh.dao.allDebts())
        assertEquals(old.dao.allSavings(), fresh.dao.allSavings())
        assertEquals(listOf("Chó", "Mèo"), fresh.book().custom.map(CustomCategory::name))
        assertEquals(setOf("Nhà ở"), fresh.book().hidden)
        assertEquals(CardDueRule(20, 5), decodeDueRule(fresh.dao.preferenceValue(duePrefKey("v"))))
        fresh.receive("An", "EUR", 1_000, today)
        fresh.restore(decodeBackup(file))
        assertEquals("Khôi phục lần nữa không ghi đè phần vừa trả", 1_500L, fresh.dao.allDebts().single().paid)

        val before = JSONObject(file).apply { listOf("due_rules", "categories", "debts", "savings").forEach(::remove) }
        decodeBackup(before.toString()).let { assertTrue(it.debts.isEmpty() && it.savings.isEmpty() && it.categories == CategoryBook()) }
        val broken = JSONObject(file).apply { getJSONArray("debts").getJSONObject(0).put("paid", "999") }
        assertThrows(IllegalArgumentException::class.java) { decodeBackup(broken.toString()) }
        Unit
    }

    @Test
    fun monthlyReportKeepsCurrenciesApart() {
        val rows = listOf(
            buy("a", 9_000, category = "Ăn uống").copy(split = true, myShare = 3_000), buy("b", 2_000, category = "Siêu thị"),
            buy("r", 500, category = "Siêu thị").copy(kind = Kind.REFUND.name, refundOf = "b"), buy("s", 100_000, category = "Lương").copy(kind = Kind.INCOME.name),
            buy("v", 50_000, currency = "VND"), buy("old", 7_000, "2026-11-30"), buy("x", 1, "2026-12-01").copy(kind = Kind.VOID.name),
        )
        val report = monthReport(rows, YearMonth.of(2026, 12))
        assertEquals(listOf("EUR", "VND"), report.sections.map(ReportSection::currency))
        report.sections.first().let {
            assertEquals(4_500L, it.spent); assertEquals(500L, it.refunds); assertEquals(95_500L, it.left)
            assertEquals(listOf("Ăn uống" to 3_000L, "Siêu thị" to 2_000L), it.categories.map { row -> row.label to row.amount })
        }
        assertEquals(5, report.rows.size)
        assertTrue(monthReport(rows, YearMonth.of(2025, 1)).sections.isEmpty())
    }

    @Test
    fun numbersFollowTheChosenStyleAndStillParse() {
        assertEquals("1.234,50\u00a0€", moneyText(123_450, "EUR").replace(' ', '\u00a0'))
        NumberStyle.current = NumberStyle.COMMAS
        assertEquals("1,234.50\u00a0€", moneyText(123_450, "EUR").replace(' ', '\u00a0'))
        assertEquals("1,234.5\u00a0€", typedText("1234,5", "EUR").replace(' ', '\u00a0'))
        assertEquals("1234.50", fieldAmount(123_450, "EUR"))
        for (style in NumberStyle.entries) {
            NumberStyle.current = style
            for ((amount, unit) in listOf(123_450L to "EUR", 27_500L to "VND", 5L to "EUR")) {
                assertEquals(amount, parseMoney(moneyText(amount, unit), unit))
                assertEquals(amount, parseMoney(fieldAmount(amount, unit), unit))
            }
        }
    }
}
