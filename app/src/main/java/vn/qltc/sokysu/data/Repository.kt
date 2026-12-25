package vn.qltc.sokysu.data

import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.ConnectException
import java.time.LocalDate
import java.time.LocalTime

private const val DELETED_CARDS = "deleted_cards"

/** Enough to send a year of entries in a few requests and still finish well within the time Apps Script allows. */
private const val BATCH = 50

class Repository(
    private val database: LedgerDatabase,
    private val config: SyncStore? = null,
    private val sheets: (Connection) -> Sheets = { Sheets(it) },
) {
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
        if (current?.split == true && !retainSplit) dao.deleteDebts(listOf(entry.id))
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
        dao.deleteDebts(listOf(entryId))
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
                    dao.allTopups().none { it.cardId == card.id && !it.isReset }
                )) { "Không thể đổi tiền tệ của thẻ đã có lịch sử" }
        }
        dao.upsert(card.copy(aliases = names.joinToString("\n"), sync = PENDING, revision = newId()))
        // A new alias can give older entries their card.
        settleCharges()
    }

    suspend fun deleteCard(cardId: String) = database.withTransaction {
        val card = dao.card(cardId) ?: return@withTransaction
        val cards = dao.allCards()
        val hasEntries = dao.allEntries().any { it.active && resolveCard(it, cards)?.id == card.id }
        val (resets, topups) = dao.allTopups().filter { !it.voided && it.cardId == card.id }.partition { it.isReset }
        require(!hasEntries && topups.isEmpty()) { "Không thể xóa thẻ đã có giao dịch hoặc lịch sử nạp tiền" }
        resets.forEach { dao.upsert(it.copy(voided = true, sync = PENDING, revision = newId())) }
        dao.deleteCard(card.id)
        dao.deletePreference(resetPrefKey(card.id))
        dao.deletePreference(duePrefKey(card.id))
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

    /** Files everything under [to], limits included, after a category got a new name. */
    internal suspend fun moveCategory(from: String, to: String) = database.withTransaction {
        dao.allEntries().filter { it.category == from }.forEach { writeEntry(it.copy(category = to)) }
        dao.allGoals().filter { it.category == from }.forEach {
            dao.deleteGoal(it.currency, from)
            dao.upsert(it.copy(category = to))
        }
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

    /** Statement and payment days of a postpaid card; no day at all forgets the card's dates. */
    suspend fun saveCardDue(cardId: String, statementDay: Int?, dueDay: Int?) = database.withTransaction {
        require(listOfNotNull(statementDay, dueDay).all { it in 1..31 }) { "Ngày phải từ 1 đến 31" }
        val key = duePrefKey(cardId)
        if (statementDay == null && dueDay == null) return@withTransaction dao.deletePreference(key)
        val before = decodeDueRule(dao.preferenceValue(key))
        dao.upsert(Preference(key, encodeDueRule(CardDueRule(statementDay, dueDay, before?.paid?.takeIf { before.dueDay == dueDay }.orEmpty()))))
    }

    /** Marks the coming payment as done, so nothing mentions it before the next one. */
    suspend fun markCardPaid(cardId: String, today: LocalDate = LocalDate.now()) = database.withTransaction {
        val key = duePrefKey(cardId)
        val rule = decodeDueRule(dao.preferenceValue(key)) ?: return@withTransaction
        val due = nextDue(rule, today) ?: return@withTransaction
        dao.upsert(Preference(key, encodeDueRule(rule.copy(paid = due.toString()))))
    }

    /** Back to the opening balance right now. What today already holds is made up for; what comes later today counts. */
    suspend fun resetCard(
        cardId: String,
        today: LocalDate = LocalDate.now(),
        note: String = "",
    ) = database.withTransaction {
        val card = dao.card(cardId) ?: error("Không tìm thấy thẻ")
        require(card.prepaid) { "Chỉ reset được thẻ trả trước" }
        val cards = dao.allCards()
        val since = today.toString()
        val entries = dao.allEntries().filter { it.date >= since && resolveCard(it, cards)?.id == cardId }
        val topups = dao.allTopups().filter { it.date >= since && !it.isReset }
        val used = balance(card, entries, topups, Exchange(dao.allRates())) - card.initial
        drawReset(card, since, -used, note.ifBlank { "Reset chu kỳ thẻ về số dư gốc" }, lastReset = since)
    }

    /** Resets on the day the cycle began, however many days later the app is opened. */
    suspend fun autoResetDueCards(today: LocalDate = LocalDate.now()) = database.withTransaction {
        dao.preferencesList(CARD_RESET_PREFIX).forEach { pref ->
            val rule = decodeResetRule(pref.value) ?: return@forEach
            if (!rule.auto || !isResetDue(rule, today)) return@forEach
            val card = dao.card(pref.name.removePrefix(CARD_RESET_PREFIX)) ?: return@forEach
            val cycle = cycleDateFor(today, rule.day).toString()
            if (!card.prepaid) return@forEach
            // Another phone may have reset this cycle already.
            if (cycleStart(card, dao.allTopups()) >= cycle) dao.upsert(Preference(pref.name, encodeResetRule(rule.copy(lastReset = cycle))))
            else drawReset(card, cycle, 0, "Tự động reset chu kỳ thẻ", lastReset = cycle)
        }
    }

    private suspend fun drawReset(card: WalletCard, date: String, amount: Long, note: String, lastReset: String) {
        dao.upsert(Topup(
            id = resetId(card.id, date), cardId = card.id, date = date, amount = amount,
            currency = card.currency, note = note, adjustment = true, sync = PENDING,
        ))
        val key = resetPrefKey(card.id)
        decodeResetRule(dao.preferenceValue(key))?.let { dao.upsert(Preference(key, encodeResetRule(it.copy(lastReset = lastReset)))) }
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

    /** [names] belong to everyone but the user, in the order of [shares]. Whoever has a name owes their part. */
    suspend fun split(ids: List<String>, shares: List<Long>, names: List<String> = emptyList()): String = database.withTransaction {
        val entries = ids.distinct().map { dao.entry(it) ?: error("Giao dịch đã biến mất") }
        require(entries.isNotEmpty() && entries.all { it.active && it.effectiveKind == Kind.EXPENSE } &&
            entries.map { it.date to it.currency }.distinct().size == 1) { "Chọn hóa đơn chi tiêu cùng ngày và tiền tệ" }
        val total = entries.sumOf(Entry::amount)
        require(shares.size in 2..30 && shares.all { it in 0..total } && shares.sum() == total) {
            "Tổng các phần phải bằng tổng hóa đơn"
        }
        require(names.all { it.length <= 60 }) { "Tên người dài quá 60 ký tự" }
        val summary = splitSummary(entries, shares, names)
        val debts = splitDebts(entries, shares, names, dao.debtsOf(ids))
        dao.deleteDebts(ids)
        dao.upsertDebts(debts)
        val allocations = allocate(shares.first(), entries.map(Entry::amount))
        entries.zip(allocations).forEach { (entry, portion) ->
            writeEntry(entry.copy(split = true, splitNote = summary, myShare = portion))
        }
        summary
    }

    suspend fun clearSplit(id: String) = database.withTransaction {
        val entry = dao.entry(id) ?: return@withTransaction
        dao.deleteDebts(listOf(id))
        writeEntry(entry.copy(split = false, splitNote = "", myShare = null))
    }

    /** [amount] came back from [person]; the oldest bills are settled first. */
    suspend fun receive(person: String, currency: String, amount: Long, today: LocalDate = LocalDate.now()) = database.withTransaction {
        val rows = owed(dao.allDebts(), dao.allEntries()).firstOrNull { it.currency == currency && samePerson(it.person, person) }?.rows.orEmpty()
        require(amount in 1..rows.sumOf(Debt::left)) { "Số tiền trả phải lớn hơn 0 và không quá số còn nợ" }
        dao.upsertDebts(payBack(rows, amount, today.toString()))
    }

    private suspend fun writeEntry(entry: Entry) {
        dao.upsert(withCharge(entry, dao.entry(entry.id), dao.allCards()) { Exchange(dao.allRates()) }.copy(sync = PENDING, revision = newId()))
        val history = dao.topup(entry.id)
        if (entry.effectiveKind == Kind.TOPUP || history != null) {
            dao.upsert(Topup(
                id = entry.id, cardId = entry.cardId, date = entry.date, amount = entry.amount,
                currency = entry.currency, note = entry.note,
                voided = !entry.active || entry.effectiveKind != Kind.TOPUP,
            ))
        }
    }

    /**
     * Fixes what a card in another currency was charged, so that a new rate never moves a balance made of old entries.
     * A changed amount keeps the rate of [before], and a refund the rate of its purchase.
     */
    private suspend fun withCharge(entry: Entry, before: Entry?, cards: List<WalletCard>, exchange: suspend () -> Exchange): Entry {
        val unit = resolveCard(entry, cards)?.currency
        if (unit == null || unit == entry.currency) return entry.copy(charged = null, chargedCurrency = "")
        val known = listOfNotNull(before, entry.refundOf.takeIf(String::isNotEmpty)?.let { dao.entry(it) })
            .firstOrNull { it.charged != null && it.chargedCurrency == unit && it.currency == entry.currency }
        val charged = known?.let { chargedPart(it.charged!!, entry.amount, it.amount) }
            ?: exchange().quote(entry.currency, unit)?.convert(entry.amount)
        return entry.copy(charged = charged, chargedCurrency = if (charged == null) "" else unit)
    }

    /** Fixes the charge of every entry that had no card or no rate until now, or comes from before charges were kept. */
    suspend fun settleCharges() = database.withTransaction {
        val cards = dao.allCards()
        val exchange = Exchange(dao.allRates())
        // Purchases first, because a refund takes its rate from there.
        dao.allEntries().filter(Entry::active).sortedBy { it.refundOf.isNotEmpty() }.forEach { entry ->
            val unit = resolveCard(entry, cards)?.currency ?: return@forEach
            if (unit == entry.currency || entry.charged != null && entry.chargedCurrency == unit) return@forEach
            val settled = withCharge(entry, null, cards) { exchange }
            if (settled.charged == null) return@forEach
            // A restored entry keeps giving way to the sheet.
            dao.upsert(settled.copy(sync = if (entry.sync == RESTORED) RESTORED else PENDING, revision = newId()))
        }
    }

    /** Adds what the ledger does not have yet and never replaces what it has. Returns how many entries were added. */
    suspend fun restore(backup: Backup): Int = syncLock.withLock {
        // The next pull starts over and shows which of the restored rows the sheet knows better.
        withContext(Dispatchers.IO) { config?.saveCursor("") }
        database.withTransaction {
            val local = dao.allCards()
            // The same card added again after reinstalling has a new id, but still its name and currency.
            val sameCard = backup.cards.associate { card ->
                card.id to (local.find { it.id == card.id } ?: local.find { it.currency == card.currency && it.name.equals(card.name, true) })?.id
            }
            fun cardId(id: String) = sameCard[id] ?: id
            backup.cards.filter { sameCard[it.id] == null }.forEach { dao.upsert(it) }
            val restoredIds = backup.cards.mapTo(HashSet(), WalletCard::id)
            val queued = dao.preferenceValue(DELETED_CARDS).orEmpty().lines().filter { it.isNotBlank() && it !in restoredIds }
            dao.upsert(Preference(DELETED_CARDS, queued.joinToString("\n")))
            val entries = backup.entries.filter { !it.deleted && dao.entry(it.id) == null }
            entries.forEach { dao.upsert(it.copy(cardId = cardId(it.cardId))) }
            backup.topups.filter { !it.voided && dao.topup(it.id) == null }.forEach { dao.upsert(it.copy(cardId = cardId(it.cardId))) }
            val goals = dao.allGoals().map { it.currency to it.category }.toSet()
            backup.goals.filter { it.currency to it.category !in goals }.forEach { dao.upsert(it) }
            backup.checks.forEach { dao.upsert(it) }
            backup.rates.forEach { rate ->
                val current = Exchange(dao.allRates()).quote(rate.currency, rate.against)
                if (current == null || rate.manual && !current.manual) dao.quote(rate)
            }
            if (backup.report.isNotEmpty() && dao.preferenceValue(REPORT) == null) reportIn(backup.report)
            backup.resetRules.forEach { (id, rule) ->
                val key = resetPrefKey(cardId(id))
                if (dao.preferenceValue(key) == null) dao.upsert(Preference(key, encodeResetRule(rule)))
            }
            backup.dueRules.forEach { (id, rule) ->
                val key = duePrefKey(cardId(id))
                if (dao.preferenceValue(key) == null) dao.upsert(Preference(key, encodeDueRule(rule)))
            }
            if (backup.categories != CategoryBook()) {
                dao.upsert(Preference(CATEGORY_PREF, decodeCategories(dao.preferenceValue(CATEGORY_PREF)).merge(backup.categories).json()))
            }
            // A bill that was split again since the backup already knows who owes what.
            val known = dao.allDebts().mapTo(HashSet(), Debt::entryId)
            dao.upsertDebts(backup.debts.filter { it.entryId !in known && dao.entry(it.entryId)?.split == true })
            val saved = dao.allSavings().mapTo(HashSet(), Saving::id)
            backup.savings.filter { it.id !in saved }.forEach { dao.upsert(it) }
            settleCharges()
            entries.size
        }
    }

    suspend fun sync(): String = syncLock.withLock {
        withContext(Dispatchers.IO) {
            val connection = config?.read() ?: return@withContext ""
            val client = sheets(connection)
            try {
                // A backup can be older than the sheet, so what the sheet has comes first.
                if (dao.restoredCount() > 0) pull(client, config)
                val failed = push(client)
                val unread = pull(client, config)
                when {
                    failed > 0 -> "$failed bản ghi chờ gửi lại"
                    unread > 0 -> "Đã đồng bộ, bỏ qua $unread dòng lỗi"
                    else -> "Đã đồng bộ"
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                syncError(error).also { log("PULL", FAILED, it) }
            }
        }
    }

    private class Upload(val item: Outgoing, val done: suspend (String) -> Unit)

    private fun offline(error: Exception) = error is UnknownHostException || error is ConnectException ||
        error is SocketTimeoutException || error is SheetsFailure && error.code != 400

    /** Sends everything that waits and returns how many records could not be stored. */
    private suspend fun push(client: Sheets): Int {
        val deletes = dao.preferenceValue(DELETED_CARDS).orEmpty().lines().filter(String::isNotBlank)
        val gone = mutableSetOf<String>()
        val queue = dao.pendingCards().map { card -> Upload(Outgoing("card", card.json())) { dao.cardStatus(card.id, card.revision, it) } } +
            dao.pendingEntries().map { entry -> Upload(Outgoing("transaction", entry.json())) { dao.entryStatus(entry.id, entry.revision, it) } } +
            dao.pendingTopups().map { topup -> Upload(Outgoing("topup", topup.json())) { dao.topupStatus(topup.id, topup.revision, it) } } +
            deletes.map { id -> Upload(Outgoing("delete_card", JSONObject().put("card_id", id))) { if (it == SYNCED) gone += id } }
        var pushed = 0
        var failed = 0
        suspend fun settle(upload: Upload, error: Exception?) {
            upload.done(if (error == null) SYNCED else FAILED)
            if (error == null) pushed++ else failed++
        }
        suspend fun refused(error: Exception, preview: String) = log("PUSH", FAILED, syncError(error), preview)
        /** False once the sheet cannot be reached, so the rest stays queued without trying. */
        suspend fun one(upload: Upload): Boolean = try {
            client.push(upload.item)
            settle(upload, null)
            true
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            settle(upload, error)
            refused(error, upload.item.kind)
            !offline(error)
        }

        var batches = true
        for (part in queue.chunked(BATCH)) {
            val codes = if (!batches || part.size == 1) null else try {
                client.pushAll(part.map(Upload::item))
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                part.forEach { settle(it, error) }
                refused(error, "${part.size} bản ghi")
                if (offline(error)) break else continue
            }
            if (codes == null) {
                if (part.size > 1) batches = false
                if (!part.all { one(it) }) break
            } else part.zip(codes).forEach { (upload, code) ->
                val error = if (code == 0) null else SheetsFailure(code, "Google Sheets từ chối dữ liệu ($code)")
                settle(upload, error)
                if (error != null) refused(error, upload.item.kind)
            }
        }
        if (deletes.isNotEmpty()) database.withTransaction {
            // Read again: another card may have been deleted while this was on its way.
            val left = dao.preferenceValue(DELETED_CARDS).orEmpty().lines().filter { it.isNotBlank() && it !in gone }
            dao.upsert(Preference(DELETED_CARDS, left.joinToString("\n")))
        }
        if (pushed > 0) log("PUSH", SYNCED, preview = "$pushed bản ghi")
        return failed
    }

    /** Takes over what changed on the sheet and returns how many rows could not be read. */
    private suspend fun pull(client: Sheets, config: SyncStore): Int {
        val received = client.pull(config.cursor())
        val replaceable = listOf(null, SYNCED, RESTORED)
        database.withTransaction {
            val deleted = dao.preferenceValue(DELETED_CARDS).orEmpty().lines().toSet()
            received.cards.forEach { if (it.id !in deleted && dao.card(it.id)?.sync in replaceable) dao.upsert(it) }
            received.entries.forEach { entry ->
                val local = dao.entry(entry.id)
                if (local?.sync in replaceable) dao.upsert(keepCharge(entry, local))
            }
            received.topups.forEach { topup ->
                if (dao.topup(topup.id)?.sync in replaceable && dao.entry(topup.id)?.sync in replaceable) dao.upsert(topup)
            }
            received.purgedIds.forEach { id ->
                dao.deleteVoidedEntry(id)
                dao.deleteVoidedTopup(id)
            }
            dao.dropOrphanedDebts()
            settleCharges()
        }
        config.saveCursor(received.cursor)
        val unread = received.skipped
        log("PULL", if (unread.isEmpty()) SYNCED else FAILED, preview = "${received.entries.size} giao dịch",
            message = if (unread.isEmpty()) "" else
                "Không đọc được ${unread.size} dòng trên Sheets: ${unread.take(3).joinToString()}")
        return unread.size
    }

    /** An older script drops the charge, and an amount edited on the sheet clears it. Neither changes the rate of that day. */
    private fun keepCharge(entry: Entry, local: Entry?): Entry =
        if (entry.charged != null || local?.charged == null || local.currency != entry.currency) entry
        else entry.copy(charged = chargedPart(local.charged, entry.amount, local.amount), chargedCurrency = local.chargedCurrency)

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

fun splitSummary(entries: List<Entry>, shares: List<Long>, names: List<String> = emptyList()): String {
    val unit = entries.first().currency
    return buildString {
        appendLine("Chia hóa đơn · ${displayDate(entries.first().date)}")
        entries.forEach { appendLine("• ${it.merchant} — ${moneyText(it.amount, unit)}") }
        appendLine("Tổng cộng ${moneyText(entries.sumOf(Entry::amount), unit)}")
        shares.forEachIndexed { index, amount ->
            val person = if (index == 0) "Phần mình" else names.getOrNull(index - 1)?.trim()?.ifEmpty { null } ?: "Người ${index + 1}"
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
