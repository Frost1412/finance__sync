package vn.qltc.sokysu.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.util.UUID

const val CASH = "cash"
const val UNKNOWN = "Unknown Card"
const val PENDING = "PENDING"
const val FAILED = "FAILED"
const val SYNCED = "SYNCED"
/** Came from a backup file. The sheet may hold a newer version, so a pull wins over it before it is ever sent. */
const val RESTORED = "RESTORED"
const val OTHER = "Khác"

/**
 * Ways to pay that need no card of their own. Ids and names are stored with every entry and synced,
 * so they never change; the label on screen comes from the language in use.
 */
enum class PayMethod(val id: String, val storedName: String) {
    MONEY(CASH, "Tiền mặt"), TRANSFER("transfer", "Chuyển khoản"),
    EWALLET("ewallet", "Ví điện tử"), BANK_CARD("bankcard", "Thẻ ngân hàng");

    companion object {
        fun of(id: String): PayMethod? = entries.firstOrNull { it.id == id }
    }
}

fun payMethod(entry: Entry): PayMethod? =
    PayMethod.of(entry.cardId) ?: PayMethod.MONEY.takeIf { entry.cardName == it.storedName }

fun newId(): String = UUID.randomUUID().toString()

enum class Kind(val title: String) {
    EXPENSE("Chi tiêu"), INCOME("Tiền vào"), REFUND("Hoàn tiền"), TOPUP("Nạp tiền"), VOID("Đã hủy")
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
    val category: String = OTHER,
    val kind: String = Kind.EXPENSE.name,
    val note: String = "",
    val split: Boolean = false,
    val splitNote: String = "",
    val myShare: Long? = null,
    val deleted: Boolean = false,
    val refundOf: String = "",
    val sync: String = PENDING,
    val revision: String = newId(),
    /** What a card in another currency was charged, fixed at the rate of the day it was booked. Null while no rate is known. */
    val charged: Long? = null,
    @ColumnInfo(defaultValue = "") val chargedCurrency: String = "",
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

/** A monthly spending limit in one currency; an empty category covers the whole month. Stays on this device. */
@Entity(tableName = "Goals", primaryKeys = ["currency", "category"])
data class Goal(val currency: String, val category: String = "", val amount: Long) {
    val overall get() = category.isEmpty()
}

/** A day whose books the user has closed. Stays on this device. */
@Entity(tableName = "DayChecks")
data class DayCheck(@PrimaryKey val date: String)

/**
 * "[units] [currency] = [worth] [against]" as typed, so one side is always 1. Text keeps every digit.
 * With one row per currency the rows form a tree: no second route between two currencies can contradict the first.
 * Stays on this device.
 */
@Entity(tableName = "Rates")
data class Rate(
    @PrimaryKey val currency: String, val units: String, val against: String, val worth: String, val date: String,
    /** Typed by the user, so the daily refresh leaves it alone. */
    @ColumnInfo(defaultValue = "0") val manual: Boolean = false,
)

/** A choice that belongs to one ledger, so the sample ledger never inherits it. Stays on this device. */
@Entity(tableName = "Preferences")
data class Preference(@PrimaryKey val name: String, val value: String)

/** What [person] owes for their part of one split bill the user paid. Being paid back is not income. Stays on this device. */
@Entity(tableName = "Debts")
data class Debt(
    @PrimaryKey val id: String = newId(), val entryId: String, val person: String, val amount: Long, val currency: String,
    val date: String, val paid: Long = 0, val paidOn: String = "",
) {
    val left get() = amount - paid
}

/** Money put aside for something, apart from the monthly limits in [Goal]. Stays on this device. */
@Entity(tableName = "Savings")
data class Saving(
    @PrimaryKey val id: String = newId(), val name: String, val currency: String, val target: Long, val saved: Long = 0,
    /** The day it should be complete, or empty. */
    val due: String = "",
)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM Transactions ORDER BY date DESC, time DESC, id") fun entries(): Flow<List<Entry>>
    @Query("SELECT * FROM Cards ORDER BY name COLLATE NOCASE") fun cards(): Flow<List<WalletCard>>
    @Query("SELECT * FROM CardTopups ORDER BY date DESC") fun topups(): Flow<List<Topup>>
    @Query("SELECT * FROM SyncLogs ORDER BY id DESC LIMIT 50") fun logs(): Flow<List<SyncLog>>
    @Query("DELETE FROM SyncLogs WHERE id NOT IN (SELECT id FROM SyncLogs ORDER BY id DESC LIMIT 50)")
    suspend fun pruneLogs()

    @Query("SELECT * FROM Goals ORDER BY currency, category") fun goals(): Flow<List<Goal>>
    @Query("SELECT * FROM Goals") suspend fun allGoals(): List<Goal>
    @Query("SELECT date FROM DayChecks ORDER BY date") fun dayChecks(): Flow<List<String>>
    @Query("SELECT EXISTS(SELECT 1 FROM DayChecks WHERE date = :date)") suspend fun closed(date: String): Boolean
    @Query("SELECT date FROM DayChecks") suspend fun allDayChecks(): List<String>
    @Query("DELETE FROM Goals WHERE currency = :currency AND category = :category")
    suspend fun deleteGoal(currency: String, category: String)

    @Query("SELECT * FROM Debts ORDER BY date, id") fun debts(): Flow<List<Debt>>
    @Query("SELECT * FROM Debts ORDER BY date, id") suspend fun allDebts(): List<Debt>
    @Query("SELECT * FROM Debts WHERE entryId IN (:entryIds)") suspend fun debtsOf(entryIds: List<String>): List<Debt>
    @Query("DELETE FROM Debts WHERE entryId IN (:entryIds)") suspend fun deleteDebts(entryIds: List<String>)
    @Query("DELETE FROM Debts WHERE entryId NOT IN (SELECT id FROM Transactions)") suspend fun dropOrphanedDebts()
    @Query("UPDATE Debts SET paid = 0, paidOn = '' WHERE id = :id") suspend fun reopenDebt(id: String)
    @Upsert suspend fun upsertDebts(debts: List<Debt>)

    @Query("SELECT * FROM Savings ORDER BY due = '', due, name COLLATE NOCASE") fun savings(): Flow<List<Saving>>
    @Query("SELECT * FROM Savings") suspend fun allSavings(): List<Saving>
    /** Answers 0 when it would take out more than there is. */
    @Query("UPDATE Savings SET saved = saved + :amount WHERE id = :id AND saved + :amount >= 0") suspend fun addToSaving(id: String, amount: Long): Int
    @Query("DELETE FROM Savings WHERE id = :id") suspend fun deleteSaving(id: String)
    @Upsert suspend fun upsert(saving: Saving)

    @Query("SELECT * FROM Rates ORDER BY currency") fun rates(): Flow<List<Rate>>
    @Query("SELECT * FROM Rates") suspend fun allRates(): List<Rate>
    @Query("DELETE FROM Rates") suspend fun clearRates()
    @Query("SELECT value FROM Preferences WHERE name = :name") fun preference(name: String): Flow<String?>
    @Query("SELECT value FROM Preferences WHERE name = :name") suspend fun preferenceValue(name: String): String?
    @Query("SELECT * FROM Preferences WHERE name LIKE :prefix || '%'") fun preferences(prefix: String): Flow<List<Preference>>
    @Query("SELECT * FROM Preferences WHERE name LIKE :prefix || '%'") suspend fun preferencesList(prefix: String): List<Preference>
    @Query("DELETE FROM Preferences WHERE name = :name") suspend fun deletePreference(name: String)
    @Query("DELETE FROM Cards WHERE id = :id") suspend fun deleteCard(id: String)
    @Query("DELETE FROM Transactions WHERE id = :id AND (deleted = 1 OR kind = 'VOID' OR sync = 'RESTORED')") suspend fun deleteVoidedEntry(id: String)
    @Query("DELETE FROM CardTopups WHERE id = :id AND (voided = 1 OR sync = 'RESTORED')") suspend fun deleteVoidedTopup(id: String)
    @Transaction suspend fun quote(rate: Rate) = replaceRates(requoted(allRates(), rate))
    @Transaction suspend fun unquote(currency: String, report: String) = replaceRates(unquoted(allRates(), currency, report))
    @Transaction suspend fun replaceRates(rates: List<Rate>) {
        clearRates()
        upsert(rates)
    }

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

    @Query("SELECT (SELECT COUNT(*) FROM Transactions WHERE sync = 'RESTORED') + (SELECT COUNT(*) FROM Cards WHERE sync = 'RESTORED') + " +
        "(SELECT COUNT(*) FROM CardTopups WHERE sync = 'RESTORED')")
    suspend fun restoredCount(): Int

    @Upsert suspend fun upsert(entry: Entry)
    @Upsert suspend fun upsert(card: WalletCard)
    @Upsert suspend fun upsert(topup: Topup)
    @Upsert suspend fun upsert(log: SyncLog)
    @Upsert suspend fun upsert(goal: Goal)
    @Upsert suspend fun upsert(check: DayCheck)
    @Upsert suspend fun upsert(rates: List<Rate>)
    @Upsert suspend fun upsert(preference: Preference)

    @Query("UPDATE Transactions SET sync = :status WHERE id = :id AND revision = :revision")
    suspend fun entryStatus(id: String, revision: String, status: String)
    @Query("UPDATE Cards SET sync = :status WHERE id = :id AND revision = :revision")
    suspend fun cardStatus(id: String, revision: String, status: String)
    @Query("UPDATE CardTopups SET sync = :status WHERE id = :id AND revision = :revision")
    suspend fun topupStatus(id: String, revision: String, status: String)
}

@Database(
    entities = [Entry::class, WalletCard::class, Topup::class, SyncLog::class, Goal::class, DayCheck::class, Rate::class, Preference::class,
        Debt::class, Saving::class],
    version = 5,
)
abstract class LedgerDatabase : RoomDatabase() {
    abstract fun ledger(): LedgerDao

    companion object {
        /** Only adds tables, so every existing transaction stays untouched. */
        val GOALS_AND_CHECKS = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `Goals` (`currency` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                    "`amount` INTEGER NOT NULL, PRIMARY KEY(`currency`, `category`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `DayChecks` (`date` TEXT NOT NULL, PRIMARY KEY(`date`))")
            }
        }

        /** Only adds tables as well. */
        val RATES = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `Rates` (`currency` TEXT NOT NULL, `units` TEXT NOT NULL, " +
                    "`against` TEXT NOT NULL, `worth` TEXT NOT NULL, `date` TEXT NOT NULL, PRIMARY KEY(`currency`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Preferences` (`name` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`name`))")
            }
        }

        /** Only adds columns. What older entries were charged is filled in by [Repository.settleCharges]. */
        val CHARGES = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `Transactions` ADD COLUMN `charged` INTEGER")
                db.execSQL("ALTER TABLE `Transactions` ADD COLUMN `chargedCurrency` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `Rates` ADD COLUMN `manual` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Only adds tables. */
        val DEBTS_AND_SAVINGS = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `Debts` (`id` TEXT NOT NULL, `entryId` TEXT NOT NULL, `person` TEXT NOT NULL, " +
                    "`amount` INTEGER NOT NULL, `currency` TEXT NOT NULL, `date` TEXT NOT NULL, `paid` INTEGER NOT NULL, `paidOn` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Savings` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `currency` TEXT NOT NULL, " +
                    "`target` INTEGER NOT NULL, `saved` INTEGER NOT NULL, `due` TEXT NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        val MIGRATIONS = arrayOf(GOALS_AND_CHECKS, RATES, CHARGES, DEBTS_AND_SAVINGS)

        @Volatile private var shared: LedgerDatabase? = null

        /** One instance per process: the reminder and the screens must see the same writes. */
        fun open(context: Context): LedgerDatabase = shared ?: synchronized(this) {
            shared ?: Room.databaseBuilder(context.applicationContext, LedgerDatabase::class.java, "ledger.db")
                .addMigrations(*MIGRATIONS).build().also { shared = it }
        }
    }
}
