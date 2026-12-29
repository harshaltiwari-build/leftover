package app.leftover.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A label for spending that cuts across categories: a trip, a wedding, "birthday". A budget is optional. */
@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: String = "lavender",
    val budget: Long? = null,
)

/** Which tags a transaction carries. A transaction can have several. */
@Entity(tableName = "transaction_tags", primaryKeys = ["transactionId", "tagId"], indices = [Index("tagId")])
data class TransactionTagEntity(val transactionId: Long, val tagId: Long)

/** One thing that was changed on an entry after it was added: what, and how it read before and after. Goes when the entry does. */
@Entity(
    tableName = "entry_changes", indices = [Index("transactionId")],
    foreignKeys = [ForeignKey(TransactionEntity::class, ["id"], ["transactionId"], onDelete = ForeignKey.CASCADE)],
)
data class EntryChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    /** Everything changed in one go shares the same moment. */
    val at: Long,
    val what: String,
    val was: String,
    val now: String,
)

/** A spend you repeat, so one tap fills in the amount, category and merchant. */
@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Long,
    val categoryId: Long?,
    val merchant: String = "",
    val accountId: Long? = null,
)

/**
 * Things worth knowing about a credit card, entered by hand: the credit limit, the annual fee and the spend that
 * waives it. [points] and [pointsExpiryEpochDay] are from the retired reward-points feature: kept so old data and
 * backups still load, no longer shown or edited.
 */
@Entity(tableName = "card_perks")
data class CardPerkEntity(
    @PrimaryKey val accountId: Long,
    val annualFee: Long? = null,
    val waiverSpend: Long? = null,
    /** Start of the year the waiver is measured over (usually the card anniversary). */
    val yearStartEpochDay: Long? = null,
    val points: Long = 0,
    val pointsExpiryEpochDay: Long? = null,
    val creditLimit: Long? = null,
    /** Cashback the card gives on purchases, in hundredths of a percent: 150 is 1.5%. */
    val cashbackBps: Int? = null,
)

/** A personal challenge the user set: spend nothing, or nothing in one category, between two dates. There are no streaks. */
@Entity(tableName = "challenges")
data class ChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Null means no spending at all; otherwise only this category counts. */
    val categoryId: Long? = null,
    val startEpochDay: Long,
    val endEpochDay: Long,
)

/**
 * A shared bill that repeats every month, such as rent. On each due day Leftover adds the split by itself.
 * [participants] are friend ids separated by commas; [includesMe] says whether you share the cost.
 */
@Entity(tableName = "recurring_splits")
data class RecurringSplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val total: Long,
    /** A friend id, or 0 when you pay. */
    val paidBy: Long,
    val participants: String,
    val includesMe: Boolean = true,
    val groupId: Long? = null,
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val dueDay: Int,
    /** The due date (epoch day) of the last split created, so each month happens once. */
    val lastCreatedEpochDay: Long? = null,
    val archived: Boolean = false,
) {
    val participantIds: List<Long> get() = participants.split(',').mapNotNull { it.trim().toLongOrNull() }
}

/**
 * One file brought in from a bank, Splitwise or another app. Its entries carry this id, so the whole import can be undone.
 * [people], [categories] and (with [madeGroup]) the group are what the import itself had to make; undo removes those that nothing else uses.
 */
@Entity(tableName = "imports")
data class ImportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val at: Long,
    /** True when opening balances were moved so today's balances stayed the same. Undo moves them back. */
    val keptBalances: Boolean = false,
    val groupId: Long? = null,
    val madeGroup: Boolean = false,
    val people: String = "",
    val categories: String = "",
) {
    val peopleIds: Set<Long> get() = ids(people)
    val categoryIds: Set<Long> get() = ids(categories)
    private fun ids(text: String) = text.split(',').mapNotNull { it.toLongOrNull() }.toSet()
}
