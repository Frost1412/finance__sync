package vn.qltc.sokysu.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.util.UUID

const val CASH = "cash"
const val UNKNOWN = "Unknown Card"
const val PENDING = "PENDING"
const val FAILED = "FAILED"
const val SYNCED = "SYNCED"

fun newId(): String = UUID.randomUUID().toString()

enum class Kind(val title: String) {
    EXPENSE("Chi tiêu"), REFUND("Hoàn tiền"), TOPUP("Nạp tiền"), VOID("Đã hủy")
}

enum class CardType(val title: String) { PREPAID("Trả trước"), POSTPAID("Trả sau") }

@Entity(tableName = "Transactions")
data class Entry(
    @PrimaryKey val id: String = newId(),
    val date: String,
    val time: String,
    val amount: Long,
    val currency: String,
    val merchant: String,
    val cardRaw: String = "",
    val cardId: String = "",
    val cardName: String = UNKNOWN,
    val location: String = "",
    val category: String = "Khác",
    val kind: String = Kind.EXPENSE.name,
    val note: String = "",
    val split: Boolean = false,
    val splitNote: String = "",
    val myShare: Long? = null,
    val deleted: Boolean = false,
    val refundOf: String = "",
    val sync: String = PENDING,
    val revision: String = newId(),
) {
    val effectiveKind get() = Kind.valueOf(kind)
    val active get() = !deleted && effectiveKind != Kind.VOID
}

@Entity(tableName = "Cards")
data class WalletCard(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val aliases: String = "",
    val type: String = CardType.PREPAID.name,
    val initial: Long = 0,
    val currency: String,
    val color: String = "#79B9A6",
    val sync: String = PENDING,
    val revision: String = newId(),
) {
    val prepaid get() = type == CardType.PREPAID.name
    val aliasList get() = aliases.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
}

@Entity(tableName = "CardTopups")
data class Topup(
    @PrimaryKey val id: String = newId(),
    val cardId: String,
    val date: String,
    val amount: Long,
    val currency: String,
    val note: String,
    val adjustment: Boolean = false,
    val voided: Boolean = false,
    val sync: String = SYNCED,
    val revision: String = newId(),
)

@Entity(tableName = "SyncLogs")
data class SyncLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val direction: String,
    val status: String,
    val message: String = "",
    val preview: String = "",
)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM Transactions ORDER BY date DESC, time DESC, id") fun entries(): Flow<List<Entry>>
    @Query("SELECT * FROM Cards ORDER BY name COLLATE NOCASE") fun cards(): Flow<List<WalletCard>>
    @Query("SELECT * FROM CardTopups ORDER BY date DESC") fun topups(): Flow<List<Topup>>
    @Query("SELECT * FROM SyncLogs ORDER BY id DESC LIMIT 50") fun logs(): Flow<List<SyncLog>>
    @Query("DELETE FROM SyncLogs WHERE id NOT IN (SELECT id FROM SyncLogs ORDER BY id DESC LIMIT 50)")
    suspend fun pruneLogs()

    @Query("SELECT * FROM Transactions WHERE id = :id") suspend fun entry(id: String): Entry?
    @Query("SELECT * FROM Cards WHERE id = :id") suspend fun card(id: String): WalletCard?
    @Query("SELECT * FROM CardTopups WHERE id = :id") suspend fun topup(id: String): Topup?
    @Query("SELECT * FROM Cards") suspend fun allCards(): List<WalletCard>
    @Query("SELECT * FROM Transactions") suspend fun allEntries(): List<Entry>
    @Query("SELECT * FROM CardTopups") suspend fun allTopups(): List<Topup>
    @Query("SELECT * FROM Transactions WHERE refundOf = :id AND deleted = 0 AND kind = 'REFUND'")
    suspend fun refunds(id: String): List<Entry>
    @Query("SELECT * FROM Transactions WHERE sync != 'SYNCED' ORDER BY CASE WHEN refundOf = '' THEN 0 ELSE 1 END")
    suspend fun pendingEntries(): List<Entry>
    @Query("SELECT * FROM Cards WHERE sync != 'SYNCED'") suspend fun pendingCards(): List<WalletCard>
    @Query("SELECT * FROM CardTopups WHERE sync != 'SYNCED'") suspend fun pendingTopups(): List<Topup>

    @Upsert suspend fun upsert(entry: Entry)
    @Upsert suspend fun upsert(card: WalletCard)
    @Upsert suspend fun upsert(topup: Topup)
    @Upsert suspend fun upsert(log: SyncLog)

    @Query("UPDATE Transactions SET sync = :status WHERE id = :id AND revision = :revision")
    suspend fun entryStatus(id: String, revision: String, status: String)
    @Query("UPDATE Cards SET sync = :status WHERE id = :id AND revision = :revision")
    suspend fun cardStatus(id: String, revision: String, status: String)
    @Query("UPDATE CardTopups SET sync = :status WHERE id = :id AND revision = :revision")
    suspend fun topupStatus(id: String, revision: String, status: String)
}

@Database(entities = [Entry::class, WalletCard::class, Topup::class, SyncLog::class], version = 1)
abstract class LedgerDatabase : RoomDatabase() {
    abstract fun ledger(): LedgerDao
}
