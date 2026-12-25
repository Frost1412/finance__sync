package vn.qltc.sokysu.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LedgerStorageTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    /** A database exactly as an installed app of that [version] left it, opened by the current one. */
    private fun upgraded(version: Int, fill: (SQLiteDatabase) -> Unit): LedgerDatabase {
        val name = "upgrade-$version.db"
        val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/vn.qltc.sokysu.data.LedgerDatabase/$version.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val tables = schema.getJSONArray("entities")
            repeat(tables.length()) {
                val table = tables.getJSONObject(it)
                old.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName")))
            }
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { old.execSQL(setup.getString(it)) }
            fill(old)
            old.version = version
        }
        // Opening validates the migrated tables against the entities, so a wrong column fails here.
        return Room.databaseBuilder(context, LedgerDatabase::class.java, name)
            .addMigrations(*LedgerDatabase.MIGRATIONS).allowMainThreadQueries().build().also { opened += it }
    }

    @Test
    fun upgradeFromVersionOneKeepsEveryRow() = runBlocking {
        val database = upgraded(1) { old ->
            old.execSQL("INSERT INTO Transactions VALUES ('a','2026-12-24','18:42',4650,'EUR','Trattoria','','cash','Tiền mặt'," +
                "'','Ăn uống','EXPENSE','ghi chú',1,'chia',1550,0,'','PENDING','r1')")
            old.execSQL("INSERT INTO Cards VALUES ('c','Revolut','Apple','PREPAID',34000,'EUR','#79B9A6','SYNCED','r2')")
        }
        val entry = database.ledger().allEntries().single()
        assertEquals(4650L to 1550L, entry.amount to entry.myShare)
        assertEquals("ghi chú", entry.note)
        assertEquals(PENDING, entry.sync)
        assertEquals("Revolut", database.ledger().allCards().single().name)
        val repository = Repository(database)
        repository.saveGoal(Goal("EUR", amount = 65_000))
        repository.saveGoal(Goal("EUR", amount = 70_000))
        assertEquals(listOf(70_000L), database.ledger().goals().first().map(Goal::amount))
        assertEquals(Exchange(), database.ledger().exchange().first())
        repository.saveRate(euro)
        assertEquals(listOf(euro), database.ledger().allRates())
    }

    @Test
    fun upgradeFromVersionTwoKeepsLimitsAndClosedDays() = runBlocking {
        val dao = upgraded(2) { old ->
            old.execSQL("INSERT INTO Transactions VALUES ('a','2026-12-24','18:42',4650,'EUR','Trattoria','','cash','Tiền mặt'," +
                "'','Ăn uống','EXPENSE','',0,'',NULL,0,'','SYNCED','r1')")
            old.execSQL("INSERT INTO Goals VALUES ('EUR','',80000)")
            old.execSQL("INSERT INTO DayChecks VALUES ('2026-12-23')")
        }.ledger()
        assertEquals("Trattoria", dao.allEntries().single().merchant)
        assertEquals(listOf(Goal("EUR", amount = 80_000)), dao.goals().first())
        assertEquals(listOf("2026-12-23"), dao.allDayChecks())
        assertEquals(Exchange(), dao.exchange().first())
    }

    @Test
    fun upgradeFromVersionThreeFixesWhatOldEntriesWereCharged() = runBlocking {
        val database = upgraded(3) { old ->
            old.execSQL("INSERT INTO Transactions VALUES ('a','2026-12-24','18:42',5000,'EUR','Lidl','','c','Thẻ VN'," +
                "'','Siêu thị','EXPENSE','',0,'',NULL,0,'','SYNCED','r1')")
            old.execSQL("INSERT INTO Cards VALUES ('c','Thẻ VN','','PREPAID',54000000,'VND','#79B9A6','SYNCED','r2')")
            old.execSQL("INSERT INTO Rates VALUES ('VND','27789','EUR','1','2026-12-24')")
        }
        val repository = Repository(database)
        assertEquals(false, repository.dao.allRates().single().manual)
        repository.settleCharges()
        val entry = repository.dao.allEntries().single()
        assertEquals(1_389_450L to "VND", entry.charged to entry.chargedCurrency)
        assertEquals("Các máy khác cũng cần con số này", PENDING, entry.sync)
        repository.settleCharges()
        assertEquals("Chốt rồi thì không gửi lại", entry, repository.dao.allEntries().single())
    }

    @Test
    fun upgradeFromVersionFourAddsEmptyTablesAndKeepsTheRest() = runBlocking {
        val database = upgraded(4) { old ->
            old.execSQL("INSERT INTO Transactions (id,date,time,amount,currency,merchant,cardRaw,cardId,cardName,location,category,kind,note,split,splitNote,myShare," +
                "deleted,refundOf,sync,revision,charged,chargedCurrency) VALUES ('a','2026-12-24','18:42',5000,'EUR','Lidl','','cash','Tiền mặt'," +
                "'','Siêu thị','EXPENSE','',1,'chia',2500,0,'','SYNCED','r1',NULL,'')")
            old.execSQL("INSERT INTO Preferences VALUES ('card_reset:c','25|auto|2026-12-25')")
        }
        val repository = Repository(database)
        assertEquals(2_500L, repository.dao.allEntries().single().myShare)
        assertEquals("25|auto|2026-12-25", repository.dao.preferenceValue("card_reset:c"))
        assertTrue(repository.dao.allDebts().isEmpty() && repository.dao.allSavings().isEmpty())
        repository.split(listOf("a"), listOf(2_500, 2_500), listOf("An"))
        assertEquals("An", repository.dao.allDebts().single().person)
    }

    private val euro = Rate("EUR", "1", "VND", "27500.25", "2026-12-24")

    @Test
    fun ratesKeepEveryDigitAndOneRowPerCurrency() = runBlocking {
        val repository = memory()
        repository.saveRate(euro.copy(worth = "26000"))
        repository.saveRate(euro)
        repository.reportIn("eur")
        assertEquals(Exchange(listOf(euro), "EUR"), repository.dao.exchange().first())
        repository.saveRate(Rate("VND", "28000", "EUR", "1", "2026-12-25"))
        assertEquals("Chiều mới thay chiều cũ", listOf("VND"), repository.dao.allRates().map(Rate::currency))
        for (wrong in listOf(euro.copy(worth = "0"), euro.copy(against = "EUR"), euro.copy(currency = "XX"))) {
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.saveRate(wrong) } }
        }
        assertEquals("Lần lưu lỗi không đụng tới tỷ giá đang có", 1, repository.dao.allRates().size)
        repository.removeRate("VND", "EUR")
        assertTrue(repository.dao.allRates().isEmpty())
    }

    @Test
    fun booksCloseOnlyForTodayAndYesterday() = runBlocking {
        val repository = memory()
        val today = LocalDate.of(2026, 3, 1)
        repository.closeDay(today, today)
        repository.closeDay(today, today)
        repository.closeDay(today.minusDays(1), today)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.closeDay(today.minusDays(2), today) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.closeDay(today.plusDays(1), today) } }
        assertEquals(listOf("2026-02-28", "2026-03-01"), repository.dao.allDayChecks().sorted())
    }

    @Test
    fun newCategoryFollowsLinkedRefundsAndQueuesBothForSync() = runBlocking {
        val repository = memory()
        repository.save(Entry(id = "buy", date = "2026-12-24", time = "10:00", amount = 1000, currency = "EUR",
            merchant = "Kiosk", cardId = CASH))
        repository.refund("buy", 300, "2026-12-24", "11:00")
        repository.dao.allEntries().forEach { repository.dao.upsert(it.copy(sync = SYNCED)) }
        repository.recategorize("buy", "Ăn uống")
        val rows = repository.dao.allEntries()
        assertEquals(setOf("Ăn uống"), rows.map(Entry::category).toSet())
        assertTrue(rows.all { it.sync == PENDING })
        repository.save(rows.single { it.id == "buy" }.copy(category = "Siêu thị"))
        assertEquals(setOf("Siêu thị"), repository.dao.allEntries().map(Entry::category).toSet())
        repository.void(rows.single { it.refundOf == "buy" }.id, deleted = true)
        repository.void("buy", deleted = true)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.recategorize("buy", "Mua sắm") } }
        Unit
    }

    @Test
    fun methodsWithoutACardKeepTheirStoredNameThroughEditsAndRefunds() = runBlocking {
        val repository = memory()
        repository.save(Entry(id = "qr", date = "2026-12-24", time = "10:00", amount = 1000, currency = "VND",
            merchant = "Quán", cardId = PayMethod.TRANSFER.id, cardName = "Bank transfer"), cardUpdated = true)
        repository.refund("qr", 400, "2026-12-24", "11:00")
        assertEquals(setOf("transfer" to "Chuyển khoản"), repository.dao.allEntries().map { it.cardId to it.cardName }.toSet())
    }

    @Test
    fun deletesUnusedCardsAndProtectsCardsWithHistory() = runBlocking {
        val repository = memory()
        val unused = WalletCard(id = "c-unused", name = "Mistake", currency = "EUR")
        val used = WalletCard(id = "c-used", name = "Main", currency = "EUR")
        repository.saveCard(unused)
        repository.saveCard(used)
        repository.save(Entry(id = "e1", date = "2026-12-25", time = "09:00", amount = 500, currency = "EUR",
            merchant = "Cafe", cardId = used.id), cardUpdated = true)
        repository.deleteCard(unused.id)
        assertEquals(listOf(used.id), repository.dao.allCards().map(WalletCard::id))
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.deleteCard(used.id) } }
        assertEquals(listOf(used.id), repository.dao.allCards().map(WalletCard::id))
        Unit
    }

    @Test
    fun allowsSavingAndAssigningEuroExpenseToVndCard() = runBlocking {
        val repository = memory()
        val vndCard = WalletCard(id = "c-vnd", name = "Thẻ VN", currency = "VND", initial = 54_000_000L)
        repository.saveCard(vndCard)
        val euroExpense = Entry(id = "e-eur", date = "2026-12-25", time = "12:00", amount = 5000, currency = "EUR", merchant = "LIDL", cardRaw = "Apple Visa")
        repository.save(euroExpense)
        repository.assign(euroExpense.id, vndCard.id)
        val saved = repository.dao.entry(euroExpense.id)!!
        assertEquals(vndCard.id, saved.cardId)
        assertTrue(repository.dao.card(vndCard.id)!!.aliasList.contains("Apple Visa"))
        Unit
    }

    @Test
    fun deleteVoidedEntryNeverRemovesActiveRows() = runBlocking {
        val repository = memory()
        val active = Entry(id = "keep", date = "2026-12-25", time = "09:00", amount = 500, currency = "EUR", merchant = "Cafe", cardId = CASH)
        val voided = Entry(id = "gone", date = "2026-12-19", time = "09:00", amount = 500, currency = "EUR", merchant = "Old", cardId = CASH, kind = Kind.VOID.name, deleted = true)
        repository.dao.upsert(active)
        repository.dao.upsert(voided)
        repository.dao.deleteVoidedEntry("keep")
        repository.dao.deleteVoidedEntry("gone")
        assertEquals(listOf("keep"), repository.dao.allEntries().map(Entry::id))
        val parsed = decodeLedger(JSONObject("""{"transactions":[],"cards":[],"topups":[],"purged_ids":["gone"],"server_time":"2026-12-25T00:00:00Z"}"""))
        assertEquals(listOf("gone"), parsed.purgedIds)
        Unit
    }

    private val opened = mutableListOf<LedgerDatabase>()
    private fun memory() = Repository(
        Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java).allowMainThreadQueries().build().also { opened += it },
    )

    @After
    fun close() = opened.forEach(LedgerDatabase::close)
}
