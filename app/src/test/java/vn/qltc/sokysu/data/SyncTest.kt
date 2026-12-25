package vn.qltc.sokysu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.URI
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SyncTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val opened = mutableListOf<LedgerDatabase>()

    @After
    fun close() = opened.forEach(LedgerDatabase::close)

    private class Store : SyncStore {
        var position = ""
        override val linked = true
        override fun read() = Connection("https://script.google.com/macros/s/test/exec", "secret-token-for-tests")
        override fun save(connection: Connection?) = Unit
        override fun cursor() = position
        override fun saveCursor(cursor: String) { position = cursor }
    }

    /** Stands in for the web app. [modern] false answers like Code.gs of version 1.4.0. */
    private class Script(val modern: Boolean = true) {
        val rows = linkedMapOf<String, JSONObject>()
        val requests = mutableListOf<String>()
        val refused = mutableSetOf<String>()
        var offline = false
        private val stamps = HashMap<String, Int>()
        private var clock = 0

        private fun time(at: Int) = "2026-12-25T00:%02d:%02d.000Z".format(at / 60, at % 60)
        fun put(record: JSONObject) { rows[record.getString("id")] = record; stamps[record.getString("id")] = ++clock }

        private fun store(kind: String, record: JSONObject): JSONObject {
            if (record.optString("id") in refused) return JSONObject().put("status", "error").put("code", 400)
            if (kind == "transaction") put(JSONObject(record.toString()).apply { if (!modern) { remove("charged_amount"); remove("charged_currency") } })
            return JSONObject().put("status", "ok")
        }

        private fun ledger(since: String): JSONObject {
            val changed = rows.filterKeys { time(stamps.getValue(it)) > since }.values
            return JSONObject().put("status", "ok").put("transactions", JSONArray(changed.toList())).put("server_time", time(++clock))
        }

        fun answer(uri: URI, body: JSONObject?): Pair<Int, String> {
            if (offline) throw UnknownHostException()
            val kind = body?.getString("kind") ?: "GET"
            requests += kind
            val reply = when {
                body == null -> ledger(Regex("since=([^&]*)").find(uri.toString())!!.groupValues[1].replace("%3A", ":"))
                kind == "pull" && modern -> ledger(body.getString("since"))
                kind == "batch" && modern -> body.getJSONArray("records").let { items ->
                    JSONObject().put("status", "ok").put("results", JSONArray(List(items.length()) { i ->
                        items.getJSONObject(i).let { store(it.getString("kind"), it.getJSONObject("record")) }
                    }))
                }
                kind == "pull" || kind == "batch" -> JSONObject().put("status", "error").put("code", 400)
                else -> store(kind, body.getJSONObject("record"))
            }
            if (modern) assertFalse("Token không được nằm trong URL", "token" in uri.toString())
            return 200 to reply.toString()
        }
    }

    private fun phone(script: Script, store: Store = Store()) = Repository(
        Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java).allowMainThreadQueries().build().also { opened += it }, store,
    ) { Sheets(it, script::answer) }

    private fun buy(id: String, amount: Long = 100, card: String = CASH) =
        Entry(id = id, date = "2026-12-24", time = "10:00", amount = amount, currency = "EUR", merchant = "Lidl", cardId = card)

    private suspend fun Repository.vndCard() {
        saveCard(WalletCard(id = "c", name = "V", currency = "VND", initial = 54_000_000L))
        saveRate(Rate("VND", "27789", "EUR", "1", "2026-12-25"))
    }

    @Test
    fun aHundredEntriesTakeAHandfulOfRequests() = runBlocking {
        val script = Script()
        val phone = phone(script)
        repeat(120) { phone.save(buy("e$it")) }
        script.refused += "e7"
        assertEquals("1 bản ghi chờ gửi lại", phone.sync())
        assertEquals(listOf("batch", "batch", "batch", "pull"), script.requests)
        assertEquals(119, script.rows.size)
        assertEquals(listOf("e7"), phone.dao.pendingEntries().map(Entry::id))
        script.refused.clear()
        assertEquals("Đã đồng bộ", phone.sync())
        assertTrue(phone.dao.pendingEntries().isEmpty())
    }

    @Test
    fun anOlderScriptStillSyncsAndKeepsTheChargeOnThisPhone() = runBlocking {
        val script = Script(modern = false)
        val phone = phone(script)
        phone.vndCard()
        repeat(3) { phone.save(buy("e$it", 5000, "c"), cardUpdated = true) }
        assertEquals("Đã đồng bộ", phone.sync())
        assertEquals(3, script.rows.size)
        assertEquals(1, script.requests.count { it == "batch" })
        phone.saveRate(Rate("VND", "30000", "EUR", "1", "2026-12-26"))
        assertEquals("Đã đồng bộ", phone.sync())
        assertEquals(listOf(1_389_450L), phone.dao.allEntries().map(Entry::charged).distinct())
        assertTrue(phone.dao.pendingEntries().isEmpty())
    }

    @Test
    fun entriesFromTheSheetGetTheirChargeOnArrivalAndShareIt() = runBlocking {
        val script = Script()
        val phone = phone(script)
        phone.vndCard()
        script.put(buy("tap", 5000, "c").json())
        phone.sync()
        assertEquals(1_389_450L, phone.dao.entry("tap")!!.charged)
        phone.sync()
        assertEquals("VND", script.rows.getValue("tap").getString("charged_currency"))
        // The amount corrected by hand on the sheet, which clears the charge there.
        phone.saveRate(Rate("VND", "30000", "EUR", "1", "2026-12-26"))
        script.put(buy("tap", 10_000, "c").json())
        phone.sync()
        assertEquals(10_000L to 2_778_900L, phone.dao.entry("tap")!!.let { it.amount to it.charged })
    }

    @Test
    fun offlineKeepsEverythingQueued() = runBlocking {
        val script = Script().apply { offline = true }
        val phone = phone(script)
        repeat(60) { phone.save(buy("e$it")) }
        assertEquals("Không có kết nối tới Google Sheets", phone.sync())
        assertEquals(60, phone.dao.pendingEntries().size)
        script.offline = false
        assertEquals("Đã đồng bộ", phone.sync())
        assertEquals(60, script.rows.size)
    }

    private suspend fun Repository.backup(): String = exportBackupJson(
        dao.allEntries(), dao.allCards(), dao.allTopups(), dao.allGoals(), dao.allDayChecks(), Exchange(dao.allRates(), "EUR"),
        resetRules = dao.preferencesList(CARD_RESET_PREFIX).associate { it.name.removePrefix(CARD_RESET_PREFIX) to decodeResetRule(it.value)!! },
    )

    @Test
    fun aBackupBringsBackTheWholeLedgerAfterReinstalling() = runBlocking {
        val old = phone(Script())
        old.vndCard()
        old.saveRate(Rate("VND", "28123", "EUR", "1", "2026-12-25", manual = true))
        old.save(buy("a", 5000, "c"), cardUpdated = true)
        old.refund("a", 1000, "2026-12-24", "11:00")
        old.save(buy("gone"))
        old.void("gone", deleted = true)
        old.reconcile("c", 50_000_000, "")
        old.saveGoal(Goal("EUR", amount = 80_000))
        old.dao.upsert(DayCheck("2026-12-24"))
        old.saveCardReset("c", 25, auto = true, today = java.time.LocalDate.of(2026, 12, 25))
        val file = old.backup()

        val fresh = phone(Script())
        fresh.saveRate(Rate("VND", "27000", "EUR", "1", "2026-12-26"))
        assertEquals(2, fresh.restore(decodeBackup(file)))
        suspend fun Repository.left() = balance(dao.card("c")!!, dao.allEntries(), dao.allTopups(), Exchange(dao.allRates()))
        assertEquals(old.left(), fresh.left())
        assertEquals(old.dao.allRates(), fresh.dao.allRates())
        assertEquals(old.dao.allGoals(), fresh.dao.allGoals())
        assertEquals(old.dao.allDayChecks(), fresh.dao.allDayChecks())
        assertEquals(old.dao.preferencesList(CARD_RESET_PREFIX), fresh.dao.preferencesList(CARD_RESET_PREFIX))
        assertEquals("Khôi phục lần nữa không nhân đôi", 0, fresh.restore(decodeBackup(file)))
        assertEquals(2, fresh.dao.allEntries().size)
    }

    @Test
    fun anOldBackupNeverOverwritesTheSheet() = runBlocking {
        val script = Script()
        val old = phone(script)
        listOf("same", "edited", "lost").forEach { old.save(buy(it)) }
        val file = old.backup()
        script.put(buy("edited", 999).json())
        script.put(buy("same").json())
        val store = Store().apply { position = "2026-12-25T23:00:00Z" }
        val fresh = phone(script, store)
        fresh.restore(decodeBackup(file))
        assertEquals("Đã đồng bộ", fresh.sync())
        assertEquals(999L, fresh.dao.entry("edited")!!.amount)
        assertEquals("9.99", script.rows.getValue("edited").get("amount").toString())
        assertEquals("Dòng chỉ có trong tệp được gửi lên", setOf("same", "edited", "lost"), script.rows.keys)
        assertTrue(fresh.dao.pendingEntries().isEmpty())
    }

    @Test
    fun restoredEntriesFollowACardThatWasAddedAgain() = runBlocking {
        val old = phone(Script())
        old.vndCard()
        old.save(buy("a", 5000, "c"), cardUpdated = true)
        val fresh = phone(Script())
        fresh.saveCard(WalletCard(id = "new", name = "v", currency = "VND"))
        fresh.restore(decodeBackup(old.backup()))
        assertEquals(listOf("new"), fresh.dao.allCards().map(WalletCard::id))
        assertEquals("new", fresh.dao.entry("a")!!.cardId)
    }

    @Test
    fun damagedBackupsAreRefusedAndOlderOnesAccepted() = runBlocking {
        for (wrong in listOf("", "{}", "không phải json", """{"format":"so-ky-su-backup-v1","entries":[{"id":"x"}]}""")) {
            assertThrows(IllegalArgumentException::class.java) { decodeBackup(wrong) }
        }
        val old = phone(Script()).apply { save(buy("a")) }
        val json = JSONObject(old.backup()).apply {
            remove("reset_rules")
            getJSONArray("entries").getJSONObject(0).apply { remove("charged_amount"); remove("charged_currency") }
        }
        assertEquals("a", decodeBackup(json.toString()).entries.single().id)
    }
}
