package vn.qltc.sokysu.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.ConnectException
import java.time.LocalDate
import java.time.LocalTime

private const val DELETED_CARDS = "deleted_cards"

class Repository(private val database: LedgerDatabase, private val config: ConnectionStore? = null) {
    val dao = database.ledger()
    private val syncLock = Mutex()

    suspend fun connection(): Connection? = withContext(Dispatchers.IO) { config?.read() }

    suspend fun connect(url: String, token: String) = syncLock.withLock {
        withContext(Dispatchers.IO) {
            val value = if (url.isBlank() && token.isBlank()) null else {
                require(token.trim().length >= 16) { "Nhập API token có ít nhất 16 ký tự" }
                Connection(appsScriptUrl(url), token.trim())
            }
            config?.save(value)
        }
    }

    suspend fun save(entry: Entry, cardUpdated: Boolean = false) = database.withTransaction {
        require(entry.amount > 0) { "Số tiền phải lớn hơn 0" }
        currencyCode(entry.currency)
        LocalDate.parse(entry.date)
        LocalTime.parse(entry.time)
        val current = dao.entry(entry.id)
        require(current == null || current.active) { "Giao dịch đã bị hủy hoặc xóa" }
        val cardId = if (current != null && !cardUpdated) current.cardId else entry.cardId
        val card = dao.card(cardId)
        val refunds = dao.refunds(entry.id)
        val candidate = entry.copy(cardId = cardId)
        val cards = if (refunds.isEmpty()) emptyList() else dao.allCards()
        val effectiveCard = resolveCard(candidate, cards)?.id ?: cardId
        require(refunds.isEmpty() || (entry.effectiveKind == Kind.EXPENSE &&
            refunds.all { it.currency == entry.currency && (resolveCard(it, cards)?.id ?: it.cardId) == effectiveCard } &&
            refunds.sumOf(Entry::amount) <= entry.amount)) { "Giao dịch đã có hoàn tiền liên kết" }
        if (current?.refundOf?.isNotEmpty() == true) {
            val original = dao.entry(current.refundOf)
            require(original != null && original.active && entry.effectiveKind == Kind.REFUND &&
                entry.currency == original.currency && cardId == current.cardId &&
                entry.amount + dao.refunds(original.id).filter { it.id != entry.id }.sumOf(Entry::amount) <= original.amount) {
                "Giá trị hoàn tiền vượt quá giao dịch gốc hoặc phương thức thanh toán đã thay đổi"
            }
        }
        require(entry.effectiveKind != Kind.TOPUP || (card?.prepaid == true && card.currency == entry.currency)) { "Chọn thẻ trả trước để nạp tiền" }
        val retainSplit = current?.split == true && entry.effectiveKind == Kind.EXPENSE &&
            current.amount == entry.amount && current.currency == entry.currency &&
            current.date == entry.date && current.merchant == entry.merchant
        writeEntry(entry.copy(
            cardId = cardId,
            cardName = card?.name ?: PayMethod.of(cardId)?.storedName ?: entry.cardName,
            split = retainSplit, myShare = if (retainSplit) current?.myShare else null,
            splitNote = if (retainSplit) current?.splitNote.orEmpty() else "",
        ))
        refile(refunds, entry.category)
    }

    /** A refund belongs to whatever the purchase was filed under, or category totals drift apart. */
    private suspend fun refile(refunds: List<Entry>, category: String) =
        refunds.filter { it.category != category }.forEach { writeEntry(it.copy(category = category)) }

    suspend fun void(entryId: String, deleted: Boolean) = database.withTransaction {
        val entry = dao.entry(entryId) ?: return@withTransaction
        require(dao.refunds(entryId).isEmpty()) { "Hủy các giao dịch hoàn tiền liên kết trước" }
        writeEntry(entry.copy(kind = Kind.VOID.name, deleted = deleted || entry.deleted))
    }

    suspend fun refund(entryId: String, amount: Long, date: String, time: String) = database.withTransaction {
        val entry = dao.entry(entryId) ?: error("Không tìm thấy giao dịch")
        val available = entry.amount - dao.refunds(entryId).sumOf(Entry::amount)
        require(entry.active && entry.effectiveKind == Kind.EXPENSE && amount in 1..available) {
            "Số tiền hoàn vượt quá phần có thể hoàn"
        }
        val card = resolveCard(entry, dao.allCards())
        save(entry.copy(
            id = newId(), date = date, time = time, amount = amount, kind = Kind.REFUND.name,
            cardId = card?.id ?: entry.cardId, cardName = card?.name ?: entry.cardName,
            note = "", refundOf = entry.id,
        ))
    }

    suspend fun saveCard(card: WalletCard) = database.withTransaction {
        currencyCode(card.currency)
        val previous = dao.card(card.id)
        require(card.name.isNotBlank() && card.name.length <= 60 &&
            !card.name.equals(UNKNOWN, true) && !card.name.equals("Tiền mặt", true)) { "Nhập tên thẻ hợp lệ" }
        val oldName = previous?.name?.takeIf { !it.equals(card.name, true) }
        val names = (card.aliasList + listOfNotNull(oldName)).distinctBy { it.lowercase() }
        val identities = (names + card.name).map { it.lowercase() }.toSet()
        val cards = dao.allCards()
        require(cards.none { other ->
            other.id != card.id && other.currency == card.currency &&
                (other.aliasList + other.name).any { it.lowercase() in identities }
        }) { "Tên hoặc bí danh đã được dùng cho một thẻ cùng tiền tệ" }
        if (previous != null) {
            require(previous.currency == card.currency || (
                dao.allEntries().none { resolveCard(it, cards)?.id == card.id } &&
                    dao.allTopups().none { it.cardId == card.id }
                )) { "Không thể đổi tiền tệ của thẻ đã có lịch sử" }
        }
        dao.upsert(card.copy(aliases = names.joinToString("\n"), sync = PENDING, revision = newId()))
    }

    suspend fun deleteCard(cardId: String) = database.withTransaction {
        val card = dao.card(cardId) ?: return@withTransaction
        val cards = dao.allCards()
        val hasEntries = dao.allEntries().any { it.active && resolveCard(it, cards)?.id == card.id }
        val hasTopups = dao.allTopups().any { !it.voided && it.cardId == card.id }
        require(!hasEntries && !hasTopups) { "Không thể xóa thẻ đã có giao dịch hoặc lịch sử nạp tiền" }
        dao.deleteCard(card.id)
        dao.deletePreference(resetPrefKey(card.id))
        if (config?.linked == true) {
            val queued = (dao.preferenceValue(DELETED_CARDS).orEmpty().lineSequence().filter(String::isNotBlank) + card.id).distinct()
            dao.upsert(Preference(DELETED_CARDS, queued.joinToString("\n")))
        }
    }

    suspend fun recategorize(entryId: String, category: String) = database.withTransaction {
        val entry = dao.entry(entryId) ?: error("Không tìm thấy giao dịch")
        require(entry.active && category.isNotBlank()) { "Giao dịch đã bị hủy hoặc xóa" }
        if (entry.category != category) writeEntry(entry.copy(category = category))
        refile(dao.refunds(entryId), category)
    }

    suspend fun saveGoal(goal: Goal) {
        currencyCode(goal.currency)
        require(goal.amount > 0) { "Hạn mức phải lớn hơn 0" }
        dao.upsert(goal)
    }

    suspend fun removeGoal(goal: Goal) = dao.deleteGoal(goal.currency, goal.category)

    suspend fun closeDay(day: LocalDate, today: LocalDate = LocalDate.now()) {
        require(day == today || day == today.minusDays(1)) { "Chỉ chốt được hôm nay hoặc hôm qua" }
        dao.upsert(DayCheck(day.toString()))
    }

    suspend fun assign(entryId: String, cardId: String) = database.withTransaction {
        val entry = dao.entry(entryId) ?: error("Không tìm thấy giao dịch")
        val card = dao.card(cardId) ?: error("Không tìm thấy thẻ")
        require(entry.active)
        if (entry.cardRaw.isNotBlank()) {
            saveCard(card.copy(aliases = (card.aliasList + entry.cardRaw).joinToString("\n")))
        }
        writeEntry(entry.copy(cardId = card.id, cardName = card.name))
    }

    suspend fun recordTopup(cardId: String, amount: Long, note: String) = database.withTransaction {
        val card = dao.card(cardId) ?: error("Không tìm thấy thẻ")
        require(amount > 0 && card.prepaid) { "Chọn thẻ trả trước và nhập số tiền dương" }
        writeEntry(Entry(
            date = LocalDate.now().toString(), time = nowTime(), amount = amount,
            currency = card.currency, merchant = "Nạp tiền", cardId = card.id,
            cardName = card.name, kind = Kind.TOPUP.name, note = note,
        ))
    }

    suspend fun saveCardReset(
        cardId: String,
        day: Int?,
        auto: Boolean,
        today: LocalDate = LocalDate.now(),
    ) = database.withTransaction {
        val key = resetPrefKey(cardId)
        if (day == null) {
            dao.deletePreference(key)
            return@withTransaction
        }
        require(day in 1..31) { "Ngày reset phải từ 1 đến 31" }
        val existing = decodeResetRule(dao.preferenceValue(key))
        val last = if (existing != null && existing.day == day && existing.lastReset.isNotBlank()) existing.lastReset else today.toString()
        dao.upsert(Preference(key, encodeResetRule(CardResetRule(day, auto, last))))
    }

    suspend fun resetCard(
        cardId: String,
        today: LocalDate = LocalDate.now(),
        note: String = "",
    ) = database.withTransaction {
        val card = dao.card(cardId) ?: error("Không tìm thấy thẻ")
        require(card.prepaid) { "Chỉ reset được thẻ trả trước" }
        val cards = dao.allCards()
        val entries = dao.allEntries().filter { resolveCard(it, cards)?.id == cardId }
        val current = balance(card, entries, dao.allTopups(), Exchange(dao.allRates()))
        val difference = card.initial - current
        if (difference != 0L) {
            dao.upsert(Topup(
                cardId = cardId,
                date = today.toString(),
                amount = difference,
                currency = card.currency,
                note = note.ifBlank { "Reset chu kỳ thẻ về số dư gốc" },
                adjustment = true,
                sync = PENDING,
            ))
        }
        val key = resetPrefKey(cardId)
        decodeResetRule(dao.preferenceValue(key))?.let { rule ->
            dao.upsert(Preference(key, encodeResetRule(rule.copy(lastReset = today.toString()))))
        }
    }

    suspend fun autoResetDueCards(today: LocalDate = LocalDate.now()) = database.withTransaction {
        val prefs = dao.preferencesList(CARD_RESET_PREFIX)
        prefs.forEach { pref ->
            val cardId = pref.name.removePrefix(CARD_RESET_PREFIX)
            val rule = decodeResetRule(pref.value) ?: return@forEach
            if (!rule.auto || !isResetDue(rule, today)) return@forEach
            val card = dao.card(cardId) ?: return@forEach
            if (card.prepaid) resetCard(cardId, today, "Tự động reset chu kỳ thẻ")
        }
    }

    suspend fun reconcile(cardId: String, actual: Long, note: String) = database.withTransaction {
        val card = dao.card(cardId) ?: error("Không tìm thấy thẻ")
        require(card.prepaid)
        val cards = dao.allCards()
        val entries = dao.allEntries().filter { resolveCard(it, cards)?.id == cardId }
        val difference = actual - balance(card, entries, dao.allTopups(), Exchange(dao.allRates()))
        if (difference != 0L) {
            dao.upsert(Topup(
                cardId = cardId, date = LocalDate.now().toString(), amount = difference,
                currency = card.currency, note = note.ifBlank { "Khớp số dư thực tế" },
                adjustment = true, sync = PENDING,
            ))
        }
    }

    suspend fun split(ids: List<String>, shares: List<Long>): String = database.withTransaction {
        val entries = ids.distinct().map { dao.entry(it) ?: error("Giao dịch đã biến mất") }
        require(entries.isNotEmpty() && entries.all { it.active && it.effectiveKind == Kind.EXPENSE } &&
            entries.map { it.date to it.currency }.distinct().size == 1) { "Chọn hóa đơn chi tiêu cùng ngày và tiền tệ" }
        val total = entries.sumOf(Entry::amount)
        require(shares.size in 2..30 && shares.all { it in 0..total } && shares.sum() == total) {
            "Tổng các phần phải bằng tổng hóa đơn"
        }
        val summary = splitSummary(entries, shares)
        val allocations = allocate(shares.first(), entries.map(Entry::amount))
        entries.zip(allocations).forEach { (entry, portion) ->
            writeEntry(entry.copy(split = true, splitNote = summary, myShare = portion))
        }
        summary
    }

    suspend fun clearSplit(id: String) = database.withTransaction {
        val entry = dao.entry(id) ?: return@withTransaction
        writeEntry(entry.copy(split = false, splitNote = "", myShare = null))
    }

    private suspend fun writeEntry(entry: Entry) {
        dao.upsert(entry.copy(sync = PENDING, revision = newId()))
        val history = dao.topup(entry.id)
        if (entry.effectiveKind == Kind.TOPUP || history != null) {
            dao.upsert(Topup(
                id = entry.id, cardId = entry.cardId, date = entry.date, amount = entry.amount,
                currency = entry.currency, note = entry.note,
                voided = !entry.active || entry.effectiveKind != Kind.TOPUP,
            ))
        }
    }

    suspend fun sync(): String = syncLock.withLock {
        withContext(Dispatchers.IO) {
            val connection = config?.read() ?: return@withContext ""
            val client = Sheets(connection)
            var pushed = 0
            var failed = 0
            var unavailable = false
            suspend fun upload(kind: String, record: org.json.JSONObject, status: suspend (String) -> Unit) {
                if (unavailable) return
                try {
                    client.push(kind, record)
                    status(SYNCED)
                    pushed++
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    status(FAILED)
                    failed++
                    log("PUSH", FAILED, syncError(error), kind)
                    unavailable = error is UnknownHostException || error is ConnectException ||
                        error is SocketTimeoutException || error is SheetsFailure && error.code != 400
                }
            }
            dao.pendingCards().forEach { card ->
                upload("card", card.json()) { dao.cardStatus(card.id, card.revision, it) }
            }
            dao.pendingEntries().forEach { entry ->
                upload("transaction", entry.json()) { dao.entryStatus(entry.id, entry.revision, it) }
            }
            dao.pendingTopups().forEach { topup ->
                upload("topup", topup.json()) { dao.topupStatus(topup.id, topup.revision, it) }
            }
            val queuedDeletes = dao.preferenceValue(DELETED_CARDS).orEmpty().lineSequence().filter(String::isNotBlank).toList()
            val remainingDeletes = mutableListOf<String>()
            queuedDeletes.forEach { cardId ->
                if (unavailable) {
                    remainingDeletes += cardId
                } else {
                    try {
                        client.push("delete_card", org.json.JSONObject().put("card_id", cardId))
                        pushed++
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        failed++
                        remainingDeletes += cardId
                        log("PUSH", FAILED, syncError(error), "delete_card")
                        unavailable = error is UnknownHostException || error is ConnectException ||
                            error is SocketTimeoutException || error is SheetsFailure && error.code != 400
                    }
                }
            }
            if (queuedDeletes.isNotEmpty()) {
                dao.upsert(Preference(DELETED_CARDS, remainingDeletes.joinToString("\n")))
            }
            val blockedCards = remainingDeletes.toSet()
            if (pushed > 0) log("PUSH", SYNCED, preview = "$pushed bản ghi")
            try {
                val received = client.pull(config.cursor())
                database.withTransaction {
                    received.cards.forEach { if (it.id !in blockedCards && dao.card(it.id)?.sync in listOf(null, SYNCED)) dao.upsert(it) }
                    received.entries.forEach { if (dao.entry(it.id)?.sync in listOf(null, SYNCED)) dao.upsert(it) }
                    received.topups.forEach { topup ->
                        if (dao.topup(topup.id)?.sync in listOf(null, SYNCED) &&
                            dao.entry(topup.id)?.sync in listOf(null, SYNCED)) dao.upsert(topup)
                    }
                    received.purgedIds.forEach { id ->
                        dao.deleteVoidedEntry(id)
                        dao.deleteVoidedTopup(id)
                    }
                }
                config.saveCursor(received.cursor)
                val unread = received.skipped
                log("PULL", if (unread.isEmpty()) SYNCED else FAILED, preview = "${received.entries.size} giao dịch",
                    message = if (unread.isEmpty()) "" else
                        "Không đọc được ${unread.size} dòng trên Sheets: ${unread.take(3).joinToString()}")
                when {
                    failed > 0 -> "$failed bản ghi chờ gửi lại"
                    unread.isNotEmpty() -> "Đã đồng bộ, bỏ qua ${unread.size} dòng lỗi"
                    else -> "Đã đồng bộ"
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                val message = syncError(error)
                log("PULL", FAILED, message)
                message
            }
        }
    }

    private suspend fun log(direction: String, status: String, message: String = "", preview: String = "") {
        database.withTransaction {
            dao.upsert(SyncLog(direction = direction, status = status, message = message, preview = preview))
            dao.pruneLogs()
        }
    }

    suspend fun seed(today: LocalDate = LocalDate.now()) = database.withTransaction {
        if (dao.allCards().isNotEmpty() || dao.allEntries().isNotEmpty()) return@withTransaction
        val sample = sampleLedger(today)
        sample.cards.forEach { dao.upsert(it) }
        sample.entries.forEach { dao.upsert(it) }
        sample.goals.forEach { dao.upsert(it) }
        sample.checks.forEach { dao.upsert(it) }
    }
}

fun splitSummary(entries: List<Entry>, shares: List<Long>): String {
    val unit = entries.first().currency
    return buildString {
        appendLine("Chia hóa đơn · ${displayDate(entries.first().date)}")
        entries.forEach { appendLine("• ${it.merchant} — ${moneyText(it.amount, unit)}") }
        appendLine("Tổng cộng ${moneyText(entries.sumOf(Entry::amount), unit)}")
        shares.forEachIndexed { index, amount ->
            val person = if (index == 0) "Phần mình" else "Người ${index + 1}"
            appendLine("$person — ${moneyText(amount, unit)}")
        }
    }.trimEnd()
}

private fun syncError(error: Exception): String = when (error) {
    is UnknownHostException -> "Không có kết nối tới Google Sheets"
    is SocketTimeoutException -> "Google Sheets phản hồi quá chậm"
    is IOException -> error.message?.takeIf { it.startsWith("Google Sheets") || it.startsWith("Phản hồi") }
        ?: "Lỗi kết nối Google Sheets"
    else -> "Kiểm tra cấu hình đồng bộ và định dạng dữ liệu trên Sheets"
}
