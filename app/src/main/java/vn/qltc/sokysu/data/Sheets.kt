package vn.qltc.sokysu.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.math.BigDecimal
import java.net.URI
import java.net.URLEncoder
import java.security.KeyStore
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection

data class Connection(val url: String, val token: String)

/** Where the connection and the sync position are kept. */
interface SyncStore {
    val linked: Boolean
    fun read(): Connection?
    fun save(connection: Connection?)
    fun cursor(): String
    fun saveCursor(cursor: String)
}

class ConnectionStore(context: Context) : SyncStore {
    private val prefs = context.getSharedPreferences("sheets", Context.MODE_PRIVATE)
    private val keyName = "sokysu.sheets.token"

    private companion object {
        /** Renamed when a pull has to start over after an update: v2 collects rows hidden from older versions. */
        const val CURSOR = "cursor-v2"
    }

    override fun read(): Connection? {
        val url = prefs.getString("url", null) ?: return null
        val encoded = prefs.getString("token", null) ?: return null
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        return Connection(url, cipher.doFinal(bytes.copyOfRange(12, bytes.size)).decodeToString())
    }

    override fun save(connection: Connection?) {
        val previous = runCatching { read() }.getOrNull()
        if (previous == connection && (connection != null || !prefs.contains("url"))) return
        val editor = prefs.edit().remove(CURSOR)
        if (connection == null) {
            editor.remove("url").remove("token")
        } else {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val bytes = cipher.iv + cipher.doFinal(connection.token.encodeToByteArray())
            editor.putString("url", connection.url).putString("token", Base64.encodeToString(bytes, Base64.NO_WRAP))
        }
        check(editor.commit()) { "Không thể lưu kết nối" }
    }

    /** Answers without decrypting anything, so it is known before the first frame. */
    override val linked get() = prefs.contains("url")

    override fun cursor(): String = prefs.getString(CURSOR, "").orEmpty()
    override fun saveCursor(cursor: String) {
        check(prefs.edit().putString(CURSOR, cursor).commit()) { "Không thể lưu mốc đồng bộ" }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyName, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(keyName, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            generateKey()
        }
    }
}

fun appsScriptUrl(input: String): String {
    val url = input.trim()
    val uri = URI(url)
    require(uri.scheme == "https" && uri.host == "script.google.com" &&
        uri.userInfo == null && uri.port == -1 && uri.rawQuery == null && uri.rawFragment == null &&
        uri.rawPath.matches(Regex("/(?:a/[^/]+/)?macros/s/[A-Za-z0-9_-]+/exec"))) {
        "Dùng URL Web App HTTPS của Apps Script kết thúc bằng /exec"
    }
    return url
}

data class RemoteLedger(
    val entries: List<Entry>, val cards: List<WalletCard>, val topups: List<Topup>, val cursor: String,
    val skipped: List<String> = emptyList(), val purgedIds: List<String> = emptyList(),
)

/** One hand-edited row that cannot be read must not hold back every other row, on this pull or the next. */
fun decodeLedger(result: JSONObject): RemoteLedger {
    // A reply without this list is not a ledger at all, unlike a ledger with one bad row.
    result.getJSONArray("transactions")
    val skipped = mutableListOf<String>()
    fun <T> read(table: String, idKey: String, decode: (JSONObject) -> T): List<T> =
        result.optJSONArray(table)?.objects().orEmpty().mapNotNull { record ->
            try { decode(record) } catch (_: Exception) {
                skipped += record.optString(idKey).ifBlank { table }
                null
            }
        }
    val purged = result.optJSONArray("purged_ids")?.let { arr ->
        List(arr.length()) { arr.optString(it) }.filter(String::isNotBlank)
    }.orEmpty()
    return RemoteLedger(
        read("transactions", "id", ::decodeEntry), read("cards", "card_id", ::decodeCard),
        read("topups", "topup_id", ::decodeTopup),
        result.getString("server_time").also { Instant.parse(it) }, skipped, purged,
    )
}

class SheetsFailure(val code: Int, message: String) : IOException(message)

/** One record on its way to the sheet. */
data class Outgoing(val kind: String, val record: JSONObject)

/** [transport] sends a JSON body, or reads when there is none, and answers with the HTTP status and text. */
class Sheets(private val connection: Connection, private val transport: (URI, JSONObject?) -> Pair<Int, String> = ::exchange) {
    fun push(item: Outgoing) {
        request(connection.url, body(item.kind).put("record", item.record))
    }

    /** One error code per record, 0 when stored. Null from a script that predates batches and has to get them one by one. */
    fun pushAll(items: List<Outgoing>): List<Int>? {
        val records = JSONArray().apply { items.forEach { put(JSONObject().put("kind", it.kind).put("record", it.record)) } }
        val results = modern { request(connection.url, body("batch").put("records", records)) }?.getJSONArray("results") ?: return null
        if (results.length() != items.size) throw SheetsFailure(502, "Phản hồi không khớp số bản ghi đã gửi")
        return results.objects().map { if (it.optString("status") == "ok") 0 else it.optInt("code", 500) }
    }

    /** The token travels in the body. Only a script that cannot do that yet still gets it in the address. */
    fun pull(since: String): RemoteLedger = decodeLedger(
        modern { request(connection.url, body("pull").put("since", since).put("v", 2)) } ?: run {
            val token = URLEncoder.encode(connection.token, "UTF-8")
            request("${connection.url}?token=$token&since=${URLEncoder.encode(since, "UTF-8")}&v=2")
        },
    )

    private fun body(kind: String) = JSONObject().put("token", connection.token).put("kind", kind)

    /** An older script refuses a kind it does not know with 400. */
    private fun modern(call: () -> JSONObject): JSONObject? = try { call() } catch (error: SheetsFailure) {
        if (error.code == 400) null else throw error
    }

    private fun request(url: String, payload: JSONObject? = null): JSONObject {
        val (status, body) = transport(URI(url), payload)
        if (status !in 200..299) throw SheetsFailure(status, "Google Sheets trả lỗi HTTP $status")
        val result = try { JSONObject(body) } catch (_: Exception) {
            throw SheetsFailure(502, "Phản hồi không phải JSON. Kiểm tra URL và quyền truy cập Web App")
        }
        if (result.optString("status") != "ok") {
            val code = result.optInt("code")
            throw SheetsFailure(code, when (code) {
                401 -> "Google Sheets từ chối API token. Kiểm tra token và cấu hình Web App"
                400 -> "Google Sheets từ chối dữ liệu (400)"
                else -> "Google Sheets trả lỗi ($code)"
            })
        }
        return result
    }
}

private fun exchange(first: URI, payload: JSONObject?): Pair<Int, String> {
    var uri = first
    var body = payload
    repeat(5) {
        require(uri.scheme == "https" && uri.userInfo == null && uri.port == -1 &&
            uri.host in listOf("script.google.com", "script.googleusercontent.com")) {
            "Google Sheets chuyển hướng ngoài địa chỉ cho phép"
        }
        val http = uri.toURL().openConnection() as HttpsURLConnection
        try {
            http.instanceFollowRedirects = false
            http.connectTimeout = 12_000
            // A batch or a first pull keeps the script busy for longer than a single row.
            http.readTimeout = 60_000
            http.setRequestProperty("Accept", "application/json")
            if (body != null) {
                http.requestMethod = "POST"
                http.doOutput = true
                http.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                http.outputStream.use { it.write(body.toString().encodeToByteArray()) }
            }
            val code = http.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val target = http.getHeaderField("Location") ?: throw IOException("Thiếu địa chỉ chuyển hướng")
                val next = uri.resolve(target)
                if (code in 301..303) body = null
                if (body != null && next.host != uri.host) throw IOException("Không thể gửi qua địa chỉ chuyển hướng")
                uri = next
            } else {
                val response = if (code in 200..299) http.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else ""
                return code to response
            }
        } finally {
            http.disconnect()
        }
    }
    throw IOException("Google Sheets chuyển hướng quá nhiều lần")
}

private fun JSONArray.objects(): List<JSONObject> = List(length(), ::getJSONObject)
private fun JSONObject.string(key: String, fallback: String = "") = if (isNull(key)) fallback else optString(key, fallback)
private fun JSONObject.minor(key: String, currency: String): Long {
    val value = get(key)
    return if (value is Number) exactMinor(BigDecimal(value.toString()), currency)
    else parseMoney(value.toString(), currency)
}

fun decodeEntry(record: JSONObject): Entry = with(record) {
    val rawAmount = get("amount")
    val unit = currencyCode(string("currency").ifBlank { inferCurrency(rawAmount.toString()) ?: defaultCurrency })
    val kind = Kind.valueOf(string("tx_type", "EXPENSE").uppercase())
    val merchant = string("merchant").trim().replace(Regex("\\s+"), " ").ifBlank { "Apple Pay" }
    val amount = minor("amount", unit)
    require(amount > 0) { "Số tiền giao dịch phải dương" }
    val share = if (isNull("my_share") || string("my_share").isBlank()) null else minor("my_share", unit)
    require(share == null || share in 0..amount)
    // Worked out again when unreadable, so it is no reason to skip the row.
    val charge = runCatching {
        currencyCode(string("charged_currency")).let { minor("charged_amount", it) to it }
    }.getOrNull()?.takeIf { it.first >= 0 }
    Entry(
        id = getString("id").also { require(it.isNotBlank()) },
        date = LocalDate.parse(getString("date")).toString(),
        time = LocalTime.parse(getString("time")).toString().take(5),
        amount = amount, currency = unit, merchant = merchant,
        cardRaw = string("card_raw").trim(), cardId = string("card_id"), cardName = string("card_name", UNKNOWN),
        location = string("location"), category = string("category").ifBlank { if (kind == Kind.INCOME) OTHER else categorize(merchant) },
        kind = kind.name, note = string("note"),
        split = optBoolean("is_split"), splitNote = string("split_note"), myShare = share,
        deleted = optBoolean("deleted"), refundOf = string("refund_of"), sync = SYNCED,
        charged = charge?.first, chargedCurrency = charge?.second.orEmpty(),
    )
}

fun decodeCard(record: JSONObject): WalletCard = with(record) {
    val unit = currencyCode(getString("currency"))
    val names = when (val input = opt("aliases")) {
        is JSONArray -> input
        is String -> if (input.isBlank()) JSONArray() else JSONArray(input)
        else -> JSONArray()
    }
    WalletCard(
        id = getString("card_id").also { require(it.isNotBlank() && PayMethod.of(it) == null) },
        name = getString("card_name").trim().also { require(it.isNotBlank()) },
        aliases = List(names.length(), names::getString).joinToString("\n"),
        type = CardType.valueOf(getString("card_type")).name,
        initial = if (isNull("initial_balance")) 0 else minor("initial_balance", unit),
        currency = unit, color = string("color_hex", "#79B9A6"), sync = SYNCED,
    )
}

fun decodeTopup(record: JSONObject): Topup = with(record) {
    val unit = currencyCode(getString("currency"))
    Topup(
        id = getString("topup_id"), cardId = getString("card_id"),
        date = LocalDate.parse(getString("date")).toString(),
        amount = minor("amount", unit), currency = unit, note = string("note"),
        adjustment = optBoolean("adjustment"), voided = optBoolean("voided"),
    ).also { require(it.id.isNotBlank() && it.cardId.isNotBlank() && (it.adjustment || it.amount > 0)) }
}

fun Entry.json(): JSONObject = JSONObject()
    .put("id", id).put("date", date).put("time", time).put("amount", decimal(amount, currency))
    .put("currency", currency).put("merchant", merchant).put("card_raw", cardRaw)
    .put("card_id", cardId).put("card_name", cardName).put("location", location).put("category", category)
    .put("tx_type", kind).put("note", note).put("is_split", split).put("split_note", splitNote)
    .put("my_share", myShare?.let { decimal(it, currency) } ?: JSONObject.NULL)
    .put("deleted", deleted).put("refund_of", refundOf).put("sync_status", SYNCED)
    .put("charged_amount", charged?.let { decimal(it, chargedCurrency) } ?: JSONObject.NULL).put("charged_currency", chargedCurrency)

fun WalletCard.json(): JSONObject = JSONObject()
    .put("card_id", id).put("card_name", name).put("aliases", JSONArray(aliasList))
    .put("card_type", type).put("initial_balance", decimal(initial, currency))
    .put("currency", currency).put("color_hex", color)

fun Topup.json(): JSONObject = JSONObject()
    .put("topup_id", id).put("card_id", cardId).put("date", date).put("amount", decimal(amount, currency))
    .put("currency", currency).put("note", note).put("adjustment", adjustment).put("voided", voided)
