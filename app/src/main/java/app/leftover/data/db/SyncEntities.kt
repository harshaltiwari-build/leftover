package app.leftover.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

/**
 * What sync remembers about one record. Empty until sync is turned on. It sits in the same encrypted database as the
 * records, so both always change together and "Delete all data" clears both.
 */
@Entity(tableName = "sync_rows")
data class SyncRowEntity(
    /** `table/sharedId`. The shared id means the same record on every device; [localId] is this phone's own number for it. */
    @PrimaryKey val key: String,
    val kind: String,
    val sharedId: String,
    val localId: Long?,
    /** The record as every device knows it, ids included. Null once it's deleted. */
    val shared: String?,
    /** The record as this phone last had it, for noticing changes. Null when it isn't in the tables. */
    val mine: String?,
    /** When it last changed, for choosing between two edits. */
    val at: Long,
    /** The server's number for the copy last agreed on, 0 if it has never been there. */
    val rev: Long,
    /** Changed here and not sent yet. */
    val dirty: Boolean,
    /** Arrived from another device and not in the tables yet. */
    val arrived: Boolean,
)

/** Small facts about sync: who is signed in, the keys, and how far this phone has read. */
@Entity(tableName = "sync_facts")
data class SyncFactEntity(@PrimaryKey val name: String, val value: String)

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_rows") suspend fun rows(): List<SyncRowEntity>
    @Query("SELECT * FROM sync_rows WHERE dirty = 1") suspend fun dirty(): List<SyncRowEntity>
    @Query("SELECT COUNT(*) FROM sync_rows WHERE dirty = 1") suspend fun waiting(): Int
    @Query("SELECT COUNT(*) FROM sync_rows WHERE arrived = 1") suspend fun arrivedCount(): Int
    @Query("SELECT * FROM sync_rows WHERE `key` = :key") suspend fun row(key: String): SyncRowEntity?
    @Upsert suspend fun save(rows: List<SyncRowEntity>)
    @Query("DELETE FROM sync_rows") suspend fun clearRows()
    @Query("SELECT * FROM sync_facts") suspend fun facts(): List<SyncFactEntity>
    @Query("SELECT value FROM sync_facts WHERE name = :name") suspend fun fact(name: String): String?
    @Upsert suspend fun saveFacts(facts: List<SyncFactEntity>)
    @Query("DELETE FROM sync_facts WHERE name = :name") suspend fun dropFact(name: String)
    @Query("DELETE FROM sync_facts") suspend fun clearFacts()

    // Records arriving from another device: put in or changed, never replaced, so what hangs off them stays.
    @Upsert suspend fun putAccount(x: AccountEntity)
    @Upsert suspend fun putCategory(x: CategoryEntity)
    @Upsert suspend fun putTransaction(x: TransactionEntity)
    @Upsert suspend fun putGoal(x: GoalEntity)
    @Upsert suspend fun putBill(x: BillEntity)
    @Upsert suspend fun putEmi(x: EmiEntity)
    @Upsert suspend fun putPerson(x: PersonEntity)
    @Upsert suspend fun putGroup(x: GroupEntity)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putMember(x: GroupMemberEntity)
    @Upsert suspend fun putExpense(x: SharedExpenseEntity)
    @Upsert suspend fun putShare(x: SplitShareEntity)
    @Upsert suspend fun putSettlement(x: SettlementEntity)
    @Upsert suspend fun putWish(x: WishEntity)
    @Upsert suspend fun putRule(x: CaptureRuleEntity)
    @Upsert suspend fun putTag(x: TagEntity)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putTxTag(x: TransactionTagEntity)
    @Upsert suspend fun putTemplate(x: TemplateEntity)
    @Upsert suspend fun putPerk(x: CardPerkEntity)
    @Upsert suspend fun putChallenge(x: ChallengeEntity)
    @Upsert suspend fun putRecurring(x: RecurringSplitEntity)
    @Upsert suspend fun putChange(x: EntryChangeEntity)
    @Upsert suspend fun putImport(x: ImportEntity)

    @Query("SELECT id FROM split_shares WHERE expenseId = :expense AND personId = :person ORDER BY id LIMIT 1") suspend fun shareId(expense: Long, person: Long): Long?
    @Query("DELETE FROM split_shares WHERE expenseId = :expense AND personId = :person") suspend fun dropShare(expense: Long, person: Long)
    @Query("DELETE FROM group_members WHERE groupId = :group AND personId = :person") suspend fun dropMember(group: Long, person: Long)
    @Query("DELETE FROM transaction_tags WHERE transactionId = :tx AND tagId = :tag") suspend fun dropTxTag(tx: Long, tag: Long)
}
