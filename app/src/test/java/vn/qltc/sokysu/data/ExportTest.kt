package vn.qltc.sokysu.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExportTest {
    @Test
    fun csvIncludesBomVietnameseEscapingAndFormulaGuard() {
        val card = WalletCard(id = "c1", name = "Revolut", currency = "EUR")
        val entry = Entry(
            id = "e1", date = "2026-12-25", time = "09:15", amount = 1250, currency = "EUR",
            merchant = "Phúc Long, Quận 1", category = "Ăn uống", cardId = "c1",
            note = "=SUM(A1:A2)", split = true, myShare = 625,
        )
        val deleted = entry.copy(id = "e2", deleted = true)
        val csv = exportCsv(listOf(entry, deleted), listOf(card))
        assertTrue(csv.startsWith("\uFEFFid,date,time,type"))
        assertTrue(csv.contains("\"Phúc Long, Quận 1\""))
        assertTrue(csv.contains("'=SUM(A1:A2)"))
        assertTrue(csv.contains("12.50"))
        assertTrue(csv.contains("6.25"))
        assertTrue(!csv.contains("e2"))
    }

    @Test
    fun jsonBackupIncludesAllTables() {
        val card = WalletCard(id = "c1", name = "Visa", currency = "EUR")
        val entry = Entry(id = "e1", date = "2026-12-25", time = "10:00", amount = 500, currency = "EUR", merchant = "Lidl", cardId = "c1")
        val topup = Topup(id = "t1", cardId = "c1", date = "2026-12-20", amount = 2000, currency = "EUR", note = "Init")
        val goal = Goal(currency = "EUR", category = "", amount = 80000)
        val rate = Rate(currency = "VND", units = "27500", against = "EUR", worth = "1", date = "2026-12-25")
        val json = JSONObject(exportBackupJson(
            listOf(entry), listOf(card), listOf(topup), listOf(goal), listOf("2026-12-24"),
            Exchange(listOf(rate), "EUR"), LocalDate.of(2026, 12, 25),
        ))
        assertEquals("so-ky-su-backup-v1", json.getString("format"))
        assertEquals("EUR", json.getString("report_currency"))
        assertEquals(1, json.getJSONArray("entries").length())
        assertEquals(1, json.getJSONArray("cards").length())
        assertEquals(1, json.getJSONArray("topups").length())
        assertEquals(1, json.getJSONArray("goals").length())
        assertEquals(1, json.getJSONArray("day_checks").length())
        assertEquals(1, json.getJSONArray("rates").length())
    }
}
