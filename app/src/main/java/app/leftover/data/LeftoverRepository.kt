package app.leftover.data

import app.leftover.data.db.AccountEntity
import app.leftover.data.db.AccountType
import app.leftover.data.db.BillEntity
import app.leftover.data.db.CategoryEntity
import app.leftover.data.db.CategoryKind
import app.leftover.data.db.GroupKind
import app.leftover.data.db.CaptureRuleEntity
import app.leftover.data.db.CardPerkEntity
import app.leftover.data.db.ChallengeEntity
import app.leftover.data.db.RecurringSplitEntity
import app.leftover.data.db.TagEntity
import app.leftover.data.db.TemplateEntity
import app.leftover.data.db.EntryChangeEntity
import app.leftover.data.db.TransactionTagEntity
import app.leftover.data.db.DefaultCategories
import app.leftover.data.db.MandateEntity
import app.leftover.data.db.MandateStatus
import app.leftover.data.db.EmiEntity
import androidx.room.withTransaction
import app.leftover.data.db.GoalEntity
import app.leftover.data.db.GroupEntity
import app.leftover.data.db.GroupMemberEntity
import app.leftover.data.db.ImportEntity
import app.leftover.data.db.LeftoverDatabase
import app.leftover.data.db.PersonEntity
import app.leftover.data.db.SettleDirection
import app.leftover.data.db.SettleMethod
import app.leftover.data.db.PendingSmsEntity
import app.leftover.data.db.SettlementEntity
import app.leftover.data.db.SmsAccountLinkEntity
import app.leftover.data.db.SmsKeyEntity
import app.leftover.data.db.SmsSenderEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.SharedExpenseEntity
import app.leftover.data.db.SplitShareEntity
import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxType
import app.leftover.data.db.WishEntity
import app.leftover.data.db.WishStatus
import app.leftover.domain.Ledger
import app.leftover.domain.ME
import app.leftover.domain.PayCycle
import app.leftover.domain.SharedBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Everything the UI needs, recomputed whenever any table or setting changes. */
data class Snapshot(
    val settings: Settings,
    val ledger: Ledger,
    val wishes: List<WishEntity>,
    val smsSenders: List<SmsSenderEntity> = emptyList(),
    val emis: List<EmiEntity> = emptyList(),
    val rules: List<CaptureRuleEntity> = emptyList(),
    val mandates: List<MandateEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val txTags: List<TransactionTagEntity> = emptyList(),
    val templates: List<TemplateEntity> = emptyList(),
    val perks: List<CardPerkEntity> = emptyList(),
    val challenges: List<ChallengeEntity> = emptyList(),
    val recurring: List<RecurringSplitEntity> = emptyList(),
    val pendingSms: List<PendingSmsEntity> = emptyList(),
    /** Accounts you've hidden. They're left out of [accounts], the ledger and every picker. */
    val hiddenAccounts: List<AccountEntity> = emptyList(),
) {
    val accounts get() = ledger.accounts
    val categories get() = ledger.categories
    val transactions get() = ledger.transactions
    val goals get() = ledger.goals
    val bills get() = ledger.bills
    val cycle get() = ledger.cycle
    val today get() = ledger.today
    val shared get() = ledger.shared
}

/** A bill to split. [shares] holds what each participant owes, including your own share under [ME]. */
data class NewSharedExpense(
    val title: String,
    val total: Long,
    val paidBy: Long,
    val shares: Map<Long, Long>,
    val groupId: Long? = null,
    val categoryId: Long? = null,
    /** The account the money left, when you paid. Ignored when a friend paid. */
    val accountId: Long? = null,
    val occurredAt: Long = System.currentTimeMillis(),
    val note: String = "",
    /** The import this bill came in with, if any. Changing a bill later leaves it as it was. */
    val importId: Long? = null,
)

/** First-run answers, committed in one go when onboarding finishes. */
data class OnboardingAnswers(
    val firstExpenseAmount: Long?,
    val firstExpenseCategory: String?,
    val incomeType: String,
    val usualIncome: Long,
    val paydayDay: Int,
    val balanceNow: Long,
    val bills: List<app.leftover.domain.BillAnswer>,
)

class LeftoverRepository(private val db: LeftoverDatabase, private val settingsRepository: SettingsRepository) {

    private data class Tables(
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val transactions: List<TransactionEntity>,
        val goals: List<GoalEntity>,
        val bills: List<BillEntity>,
        val hiddenAccounts: List<AccountEntity>,
    )

    private data class SharedTables(
        val people: List<PersonEntity>,
        val groups: List<GroupEntity>,
        val members: List<GroupMemberEntity>,
        val expenses: List<SharedExpenseEntity>,
        val shares: List<SplitShareEntity>,
    )

    private val sharedTables: Flow<SharedTables> = combine(
        db.shared().observePeople(),
        db.shared().observeGroups(),
        db.shared().observeMembers(),
        db.shared().observeExpenses(),
        db.shared().observeShares(),
    ) { people, groups, members, expenses, shares -> SharedTables(people, groups, members, expenses, shares) }

    private data class Extras(val wishes: List<WishEntity>, val senders: List<SmsSenderEntity>, val pending: List<PendingSmsEntity>, val emis: List<EmiEntity>, val rules: List<CaptureRuleEntity>, val mandates: List<MandateEntity>, val more: MoreTables)

    private data class MoreTables(
        val tags: List<TagEntity>, val txTags: List<TransactionTagEntity>, val templates: List<TemplateEntity>,
        val perks: List<CardPerkEntity>, val challenges: List<ChallengeEntity>, val recurring: List<RecurringSplitEntity>,
    )

    private val moreTables: Flow<MoreTables> = combine(
        db.more().observeTags(), db.more().observeTxTags(), db.more().observeTemplates(), db.more().observePerks(),
        combine(db.more().observeChallenges(), db.more().observeRecurring()) { c, r -> c to r },
    ) { tags, txTags, templates, perks, cr -> MoreTables(tags, txTags, templates, perks, cr.first, cr.second) }

    private val extras: Flow<Extras> = combine(db.wishlist().observeAll(), db.sms().observeSenders(), db.sms().observePending(), db.emis().observeAll(), combine(db.sms().observeRules(), db.sms().observeMandates(), moreTables) { r, m, more -> Triple(r, m, more) }) { wishes, senders, pending, emis, rmm ->
        Extras(wishes, senders, pending, emis, rmm.first, rmm.second, rmm.third)
    }

    val snapshot: Flow<Snapshot> = combine(
        combine(
            combine(db.accounts().observeAll(), db.accounts().observeHidden()) { shown, hidden -> shown to hidden },
            db.categories().observeAll(),
            db.transactions().observeAll(),
            db.goals().observeAll(),
            db.bills().observeAll(),
        ) { accounts, categories, transactions, goals, bills -> Tables(accounts.first, categories, transactions, goals, bills, accounts.second) },
        extras,
        sharedTables,
        db.shared().observeSettlements(),
        settingsRepository.settings,
    ) { tables, extras, sharedTables, settlements, settings ->
        val today = LocalDate.now()
        val cycle = PayCycle.forPayday(settings.paydayDay, today)
        Snapshot(
            settings = settings,
            ledger = Ledger(
                tables.accounts, tables.categories, tables.transactions, tables.goals, tables.bills, cycle, today,
                shared = SharedBook(sharedTables.people, sharedTables.groups, sharedTables.members, sharedTables.expenses, sharedTables.shares, settlements),
                emis = extras.emis, hiddenAccounts = tables.hiddenAccounts,
            ),
            wishes = extras.wishes,
            smsSenders = extras.senders,
            pendingSms = extras.pending,
            hiddenAccounts = tables.hiddenAccounts,
            emis = extras.emis,
            rules = extras.rules,
            mandates = extras.mandates,
            tags = extras.more.tags, txTags = extras.more.txTags, templates = extras.more.templates,
            perks = extras.more.perks, challenges = extras.more.challenges, recurring = extras.more.recurring,
        )
    }

    suspend fun currentSnapshot(): Snapshot = snapshot.first()

    suspend fun ensureCategories() {
        if (db.categories().count() == 0) db.categories().insertAll(DefaultCategories.all)
    }

    suspend fun completeOnboarding(answers: OnboardingAnswers) {
        ensureCategories()
        val expense = answers.firstExpenseAmount ?: 0
        // The balance is what the user has now, after their first expense, so the opening balance adds it back.
        val accountId = db.accounts().insert(
            AccountEntity(name = "Main account", type = AccountType.BANK, openingBalance = answers.balanceNow + expense, includeInLeft = true),
        )
        if (expense > 0) {
            val categoryId = db.categories().idByName(answers.firstExpenseCategory ?: "Other")
            addTransaction(
                TransactionEntity(type = TxType.EXPENSE, amount = expense, accountId = accountId, categoryId = categoryId, occurredAt = System.currentTimeMillis()),
            )
        }
        // A bill with no day of its own is due the day before payday.
        val beforePayday = app.leftover.domain.BillDrafts.dayBeforePayday(answers.paydayDay)
        db.bills().insertAll(answers.bills.map { bill ->
            BillEntity(
                name = bill.name, amount = bill.amount, dueDay = (bill.dueDay ?: beforePayday).coerceIn(1, 31), icon = billIcon(bill.name),
                accountId = accountId, isSubscription = bill.name.equals("Spotify", ignoreCase = true),
            )
        })
        settingsRepository.completeOnboarding(answers.paydayDay, answers.incomeType, answers.usualIncome)
    }

    /** Wipes every table and the settings, returning the app to first-run state. */
    suspend fun deleteEverything() {
        withContext(Dispatchers.IO) { db.clearAllTables() }
        settingsRepository.clear()
        ensureCategories()
    }

    suspend fun addTransaction(tx: TransactionEntity): Long = db.transactions().insert(tx)
    /** Several entries as one step: all of them are saved, or none. */
    suspend fun addTransactions(txs: List<TransactionEntity>): List<Long> = db.withTransaction { txs.map { db.transactions().insert(it) } }
    suspend fun deleteTransactions(ids: List<Long>) = db.withTransaction { ids.forEach { deleteTransaction(it) } }

    /** Saves an edited entry, and notes what changed for its history. */
    suspend fun updateTransaction(tx: TransactionEntity) = db.withTransaction {
        db.transactions().get(tx.id)?.let { noteChanges(it, tx) }
        db.transactions().update(tx)
    }

    /** Puts an entry back as it was before its last change, which then never happened. */
    suspend fun revertTransaction(before: TransactionEntity) = db.withTransaction {
        val current = db.transactions().get(before.id) ?: return@withTransaction
        // Only what its history shows: a change of trip or a photo isn't in there.
        if (app.leftover.domain.EntryHistory.changes(current, before, { null }, { null }, 0L).isNotEmpty()) db.more().dropLastChange(before.id)
        db.transactions().update(before)
    }

    suspend fun historyOf(transactionId: Long): List<EntryChangeEntity> = db.more().changesOf(transactionId)

    /** Brings a deleted entry back whole: itself, its trips and its history. */
    suspend fun restoreTransaction(tx: TransactionEntity, tags: Set<Long>, history: List<EntryChangeEntity>) = db.withTransaction {
        db.transactions().insert(tx)
        if (tags.isNotEmpty()) setTransactionTags(tx.id, tags)
        if (history.isNotEmpty()) db.more().insertChanges(history)
    }

    fun changesOf(transactionId: Long): Flow<List<EntryChangeEntity>> = db.more().observeChanges(transactionId)

    private suspend fun noteChanges(before: TransactionEntity, after: TransactionEntity) {
        val accounts = db.accounts().all().associate { it.id to it.name }
        val categories = db.categories().all().associate { it.id to it.name }
        val changes = app.leftover.domain.EntryHistory.changes(before, after, account = { accounts[it] }, category = { categories[it] }, at = System.currentTimeMillis())
        if (changes.isNotEmpty()) db.more().insertChanges(changes)
    }

    /**
     * Divides one payment across categories. The entry keeps its id as the first part; the other parts are new entries
     * with the same date, account, merchant, note and tags. Nothing is saved unless the parts add up to what was paid.
     */
    suspend fun divideTransaction(id: Long, parts: List<app.leftover.domain.CategoryPart>) = db.withTransaction {
        val tx = db.transactions().get(id) ?: return@withTransaction
        require(tx.partOf == null) { "Already divided" }
        require(app.leftover.domain.CategoryParts.problem(tx.amount, parts) == null) { "Parts don't add up" }
        val tags = db.more().tagIdsOf(id)
        val head = tx.copy(amount = parts[0].amount, categoryId = parts[0].categoryId, partOf = id)
        noteChanges(tx, head)
        db.transactions().update(head)
        parts.drop(1).forEach { part ->
            val newId = db.transactions().insert(tx.copy(id = 0, amount = part.amount, categoryId = part.categoryId, partOf = id, receiptFile = null, createdAt = System.currentTimeMillis()))
            if (tags.isNotEmpty()) db.more().insertTxTags(tags.map { app.leftover.data.db.TransactionTagEntity(newId, it) })
        }
    }

    /** Puts a divided payment back together as one entry, in the first part's category. */
    suspend fun joinParts(anyPartId: Long) = db.withTransaction {
        val first = db.transactions().get(anyPartId)?.partOf ?: return@withTransaction
        val parts = db.transactions().parts(first)
        val head = parts.firstOrNull { it.id == first } ?: parts.first()
        val whole = head.copy(amount = parts.sumOf { it.amount }, partOf = null)
        noteChanges(head, whole)
        db.transactions().update(whole)
        parts.filter { it.id != head.id }.forEach {
            db.more().clearTagsOf(it.id)
            db.transactions().deleteById(it.id)
        }
    }

    /** Deleting a transaction also removes the split or settlement it belongs to, so balances never drift from the ledger. */
    suspend fun deleteTransaction(id: Long) = db.withTransaction {
        // A part of a divided payment goes with the rest of that payment: one payment, one delete.
        val first = db.transactions().get(id)?.partOf
        if (first != null) {
            db.transactions().parts(first).filter { it.id != id }.forEach {
                db.more().clearTagsOf(it.id)
                db.transactions().deleteById(it.id)
            }
        }
        val shared = db.shared()
        shared.expenseIdsForTransaction(id).forEach { expenseId ->
            shared.deleteSharesOf(expenseId)
            shared.deleteExpense(expenseId)
        }
        shared.deleteSettlementsForTransaction(id)
        db.more().clearTagsOf(id)
        db.transactions().deleteById(id)
    }
    fun observeTransaction(id: Long) = db.transactions().observe(id)

    suspend fun addAccount(account: AccountEntity): Long = db.accounts().insert(account)
    suspend fun updateAccount(account: AccountEntity) = db.accounts().update(account)

    /**
     * Hides or shows an account. Hiding also unhooks bills and repeating splits from it, so nothing can put money into
     * an account you can't see; they fall back to your main account.
     */
    suspend fun setAccountHidden(account: AccountEntity, hidden: Boolean) = db.withTransaction {
        db.accounts().update(account.copy(archived = hidden))
        if (hidden) {
            db.bills().all().filter { it.accountId == account.id }.forEach { db.bills().upsert(it.copy(accountId = null)) }
            db.more().allRecurring().filter { it.accountId == account.id }.forEach { db.more().updateRecurring(it.copy(accountId = null)) }
        }
    }

    suspend fun updateCategory(category: CategoryEntity) = db.categories().update(category)
    suspend fun updateCategories(categories: List<CategoryEntity>) = db.categories().updateAll(categories)
    suspend fun addCategory(category: CategoryEntity) = db.categories().insert(category)

    /** Folds [from] into [to]: its entries, bills and rules move across, budgets add together, and [from] is removed. */
    suspend fun mergeCategory(from: Long, to: Long) {
        if (from == to) return
        db.withTransaction {
            val dao = db.categories()
            val all = dao.all()
            val source = all.firstOrNull { it.id == from } ?: return@withTransaction
            val target = all.firstOrNull { it.id == to } ?: return@withTransaction
            dao.moveTransactions(from, to); dao.moveBills(from, to); dao.moveWishes(from, to); dao.moveSharedExpenses(from, to)
            dao.moveTemplates(from, to); dao.moveChallenges(from, to); dao.moveRecurring(from, to); dao.moveRules(from, to); dao.movePending(from, to)
            val limit = listOfNotNull(source.budgetLimit, target.budgetLimit).takeIf { it.isNotEmpty() }?.sum()
            dao.update(target.copy(budgetLimit = limit, rollover = target.rollover || source.rollover))
            dao.delete(from)
        }
    }

    /** The account that holds money set aside for goals; created on first use and never counted in Left to spend. */
    suspend fun goalSavingsAccountId(): Long =
        db.accounts().firstOfType(AccountType.SAVINGS)?.id
            ?: db.accounts().insert(AccountEntity(name = "Goal savings", type = AccountType.SAVINGS, openingBalance = 0, includeInLeft = false))

    suspend fun moveGoalMoney(goal: GoalEntity, amount: Long, otherAccountId: Long, deposit: Boolean) {
        val savings = goalSavingsAccountId()
        addTransaction(
            TransactionEntity(
                type = if (deposit) TxType.GOAL_SAVE else TxType.GOAL_WITHDRAW,
                amount = amount,
                accountId = if (deposit) otherAccountId else savings,
                toAccountId = if (deposit) savings else otherAccountId,
                goalId = goal.id,
                merchant = goal.name,
                occurredAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun addGoal(goal: GoalEntity): Long = db.goals().insert(goal)
    suspend fun updateGoal(goal: GoalEntity) = db.goals().update(goal)

    suspend fun saveBill(bill: BillEntity) = db.bills().upsert(bill)

    suspend fun markBillPaid(bill: BillEntity, dueDate: LocalDate, fromAccountId: Long): Long {
        db.bills().upsert(bill.copy(paidThroughEpochDay = dueDate.toEpochDay()))
        return addTransaction(
            TransactionEntity(type = TxType.EXPENSE, amount = bill.amount, accountId = fromAccountId, categoryId = bill.categoryId, merchant = bill.name, occurredAt = System.currentTimeMillis()),
        )
    }

    suspend fun addPerson(name: String, upiId: String?, color: String): Long =
        db.shared().insertPerson(PersonEntity(name = name.trim(), upiId = upiId?.trim()?.ifBlank { null }, color = color))

    suspend fun updatePerson(person: PersonEntity) = db.shared().updatePerson(person)

    suspend fun addGroup(group: GroupEntity, memberIds: Set<Long>): Long = db.withTransaction {
        val id = db.shared().insertGroup(group)
        db.shared().insertMembers(memberIds.map { GroupMemberEntity(id, it) })
        id
    }

    /**
     * Deletes a group but never money: its bills, settlements and repeating bills stay, just without a group,
     * so every balance with a friend is the same before and after.
     */
    suspend fun deleteGroup(groupId: Long) = db.withTransaction {
        val shared = db.shared()
        shared.ungroupExpenses(groupId)
        shared.ungroupSettlements(groupId)
        shared.ungroupRecurring(groupId)
        shared.clearMembers(groupId)
        shared.deleteGroup(groupId)
    }

    suspend fun updateGroup(group: GroupEntity, memberIds: Set<Long>) = db.withTransaction {
        db.shared().updateGroup(group)
        db.shared().clearMembers(group.id)
        db.shared().insertMembers(memberIds.map { GroupMemberEntity(group.id, it) })
    }

    /**
     * Saves a split bill. When you paid, your account moves by the full total but budgets only count your share
     * (the rest is recorded as [TransactionEntity.splitOthers]). When a friend paid, nothing leaves your accounts
     * and only your own share counts as spending.
     */
    suspend fun addRecurringSplit(rule: RecurringSplitEntity) { db.more().insertRecurring(rule) }
    suspend fun stopRecurringSplit(id: Long) {
        db.more().allRecurring().firstOrNull { it.id == id }?.let { db.more().updateRecurring(it.copy(archived = true)) }
    }

    /** Creates this month's split for each repeating shared bill that has come due. Safe to run any number of times. */
    suspend fun materialiseRecurring(today: java.time.LocalDate = java.time.LocalDate.now()): Int {
        var created = 0
        db.more().allRecurring().filter { !it.archived }.forEach { rule ->
            val dates = app.leftover.domain.RecurringSplits.due(rule, today)
            dates.forEach { date ->
                addSharedExpense(
                    NewSharedExpense(
                        title = rule.title, total = rule.total, paidBy = rule.paidBy, shares = app.leftover.domain.RecurringSplits.shares(rule),
                        groupId = rule.groupId, categoryId = rule.categoryId, accountId = rule.accountId.takeIf { rule.paidBy == app.leftover.domain.ME },
                        occurredAt = date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    ),
                )
                created++
            }
            // Mark the month as done even if the cap skipped older ones.
            val newest = app.leftover.domain.RecurringSplits.due(rule, today, maxCatchUp = Int.MAX_VALUE).lastOrNull()
            if (newest != null) db.more().updateRecurring(rule.copy(lastCreatedEpochDay = newest.toEpochDay()))
        }
        return created
    }

    suspend fun addSharedExpense(expense: NewSharedExpense): Long = db.withTransaction {
        val myShare = expense.shares[ME] ?: 0
        val transactionId = if (expense.paidBy == ME && expense.accountId != null) {
            addTransaction(
                TransactionEntity(
                    type = TxType.EXPENSE,
                    amount = expense.total,
                    accountId = expense.accountId,
                    categoryId = expense.categoryId,
                    merchant = expense.title,
                    note = expense.note,
                    occurredAt = expense.occurredAt,
                    splitOthers = expense.total - myShare,
                ),
            )
        } else null
        val id = db.shared().insertExpense(
            SharedExpenseEntity(
                title = expense.title, total = expense.total, paidBy = expense.paidBy, groupId = expense.groupId,
                categoryId = expense.categoryId, occurredAt = expense.occurredAt, transactionId = transactionId, note = expense.note, importId = expense.importId,
            ),
        )
        db.shared().insertShares(expense.shares.filter { it.value > 0 }.map { (person, amount) -> SplitShareEntity(expenseId = id, personId = person, amount = amount) })
        id
    }

    /**
     * Changes a split bill in place. The bill keeps its id, and when you paid, the money keeps its transaction, so a
     * receipt, tags and Needed / Worth it / Regret on it survive the edit. Switching who paid adds or removes that
     * transaction, so the ledger always matches the bill.
     */
    suspend fun updateSharedExpense(id: Long, expense: NewSharedExpense) = db.withTransaction {
        val old = db.shared().expense(id) ?: return@withTransaction
        val myShare = expense.shares[ME] ?: 0
        val youPay = expense.paidBy == ME && expense.accountId != null
        val existing = old.transactionId?.let { db.transactions().get(it) }
        val transactionId = when {
            youPay && existing != null -> {
                db.transactions().update(
                    existing.copy(
                        amount = expense.total, accountId = expense.accountId!!, categoryId = expense.categoryId,
                        merchant = expense.title, note = expense.note, occurredAt = expense.occurredAt, splitOthers = expense.total - myShare,
                    ),
                )
                existing.id
            }
            youPay -> addTransaction(
                TransactionEntity(
                    type = TxType.EXPENSE, amount = expense.total, accountId = expense.accountId!!, categoryId = expense.categoryId,
                    merchant = expense.title, note = expense.note, occurredAt = expense.occurredAt, splitOthers = expense.total - myShare,
                ),
            )
            else -> {
                existing?.let { db.more().clearTagsOf(it.id); db.transactions().deleteById(it.id) }
                null
            }
        }
        db.shared().updateExpense(
            old.copy(
                title = expense.title, total = expense.total, paidBy = expense.paidBy, groupId = expense.groupId,
                categoryId = expense.categoryId, occurredAt = expense.occurredAt, transactionId = transactionId, note = expense.note,
            ),
        )
        db.shared().deleteSharesOf(id)
        db.shared().insertShares(expense.shares.filter { it.value > 0 }.map { (person, amount) -> SplitShareEntity(expenseId = id, personId = person, amount = amount) })
    }

    suspend fun deleteSharedExpense(id: Long) = db.withTransaction {
        val expense = db.shared().expense(id) ?: return@withTransaction
        db.shared().deleteSharesOf(id)
        db.shared().deleteExpense(id)
        expense.transactionId?.let { db.transactions().deleteById(it) }
    }

    suspend fun deleteSettlement(id: Long) = db.withTransaction {
        val settlement = db.shared().settlement(id) ?: return@withTransaction
        db.shared().deleteSettlement(id)
        settlement.transactionId?.let { db.transactions().deleteById(it) }
    }

    /** Records money changing hands with a friend. Either way it moves your account but is never income or spending. */
    suspend fun addSettlement(
        personId: Long,
        amount: Long,
        direction: SettleDirection,
        method: SettleMethod,
        accountId: Long,
        groupId: Long? = null,
        note: String = "",
        covers: Set<Long> = emptySet(),
    ): Long = db.withTransaction {
        val person = db.shared().observePeople().first().firstOrNull { it.id == personId }
        val now = System.currentTimeMillis()
        val transactionId = addTransaction(
            TransactionEntity(
                type = if (direction == SettleDirection.THEY_PAID) TxType.REPAYMENT else TxType.SETTLE_OUT,
                amount = amount,
                accountId = accountId,
                merchant = person?.name.orEmpty(),
                note = note,
                occurredAt = now,
            ),
        )
        db.shared().insertSettlement(
            SettlementEntity(personId = personId, amount = amount, direction = direction, method = method, occurredAt = now, groupId = groupId, transactionId = transactionId, note = note, covers = covers.sorted().joinToString(",")),
        )
    }

    // ---- backup and restore ----

    /** Everything the user entered, as the text of a backup file. */
    suspend fun exportBackup(): String = BackupCodec.encode(everything(), System.currentTimeMillis())

    /** Every record, in the shape a backup and sync both use. */
    suspend fun everything(): BackupData {
        val settings = settingsRepository.settings.first()
        return BackupData(
            settings = BackupSettings(settings.name, settings.paydayDay, settings.incomeType, settings.usualIncome, settings.hideBalances, settings.themeMode, settings.billReminders, settings.irregularIncome, settings.voiceLanguage, settings.upiId, yearTarget = settings.yearTarget, yearTargetYear = settings.yearTargetYear),
            accounts = db.accounts().all(), categories = db.categories().all(), transactions = db.transactions().all(), goals = db.goals().all(),
            bills = db.bills().all(), wishes = db.wishlist().all(), people = db.shared().allPeople(), groups = db.shared().allGroups(),
            members = db.shared().allMembers(), expenses = db.shared().allExpenses(), shares = db.shared().allShares(), settlements = db.shared().allSettlements(),
            emis = db.emis().all(), rules = db.more().allRules(), tags = db.more().allTags(), txTags = db.more().allTxTags(),
            templates = db.more().allTemplates(), perks = db.more().allPerks(), challenges = db.more().allChallenges(), recurring = db.more().allRecurring(), imports = db.imports().all(), changes = db.more().allChanges(),
        )
    }

    /** A backup ready to save: sealed with the user's passphrase key when protection is on. */
    data class MadeBackup(val text: String, val encrypted: Boolean)

    suspend fun createBackupText(): MadeBackup {
        val plain = exportBackup()
        val settings = settingsRepository.settings.first()
        if (!settings.backupProtected) return MadeBackup(plain, false)
        val key = app.leftover.backup.BackupVault.unwrap(settings.backupWrappedKey!!)
            ?: throw BackupException("Backup protection needs to be set up again on this phone. Open Storage and backup and set a passphrase.")
        val salt = java.util.Base64.getDecoder().decode(settings.backupSalt!!)
        return MadeBackup(withContext(Dispatchers.Default) { BackupCrypto.encrypt(plain, key, salt) }, true)
    }

    /** Turns on passphrase protection: the key is made from [passphrase] and kept wrapped by Android Keystore. */
    suspend fun setBackupPassphrase(passphrase: CharArray) {
        val salt = BackupCrypto.newSalt()
        val key = withContext(Dispatchers.Default) { BackupCrypto.deriveKey(passphrase, salt) }
        settingsRepository.setBackupKey(java.util.Base64.getEncoder().encodeToString(salt), app.leftover.backup.BackupVault.wrap(key))
    }

    suspend fun clearBackupPassphrase() = settingsRepository.setBackupKey(null, null)

    /** Replaces everything on this phone with the backup. The old data is only removed if the whole backup goes in. */
    suspend fun restoreBackup(data: BackupData) {
        withContext(Dispatchers.IO) {
            db.withTransaction {
                // Sync's own notes stay, so a restored backup reaches the other devices as changes instead of cutting them off.
                val synced = db.sync().rows(); val facts = db.sync().facts()
                db.clearAllTables()
                db.sync().save(synced); db.sync().saveFacts(facts)
                db.categories().insertAll(data.categories)
                db.accounts().insertAll(data.accounts)
                db.transactions().insertAll(data.transactions)
                db.goals().insertAll(data.goals)
                db.bills().insertAll(data.bills)
                db.wishlist().insertAll(data.wishes)
                db.shared().insertPeople(data.people)
                db.shared().insertGroups(data.groups)
                db.shared().insertMembers(data.members)
                db.shared().insertExpenses(data.expenses)
                db.shared().insertShares(data.shares)
                db.shared().insertSettlements(data.settlements)
                db.emis().insertAll(data.emis)
                db.more().insertRules(data.rules)
                db.more().insertTags(data.tags)
                db.more().insertTxTags(data.txTags)
                db.more().insertChanges(data.changes)
                db.more().insertTemplates(data.templates)
                db.more().insertPerks(data.perks)
                db.more().insertChallenges(data.challenges)
                db.more().insertRecurringAll(data.recurring)
                db.imports().insertAll(data.imports)
            }
        }
        settingsRepository.restore(data.settings)
        settingsRepository.setSmsCatchUpSince(app.leftover.domain.SmsCatchUp.since(data, System.currentTimeMillis()) ?: 0L)
    }

    // ---- automatic tracking from bank texts ----

    suspend fun setSmsTracking(on: Boolean) = settingsRepository.setSmsTracking(on)
    suspend fun setSmsAutoSave(on: Boolean) = settingsRepository.setSmsAutoSave(on)
    suspend fun setSmsNotify(on: Boolean) = settingsRepository.setSmsNotify(on)
    suspend fun noteSkipped(kind: app.leftover.domain.SmsParser.Skipped) =
        if (kind == app.leftover.domain.SmsParser.Skipped.OTP) settingsRepository.addSmsSkipped(1, 0) else settingsRepository.addSmsSkipped(0, 1)
    suspend fun setCaptureNotifications(on: Boolean) = settingsRepository.setCaptureNotifications(on)
    suspend fun setNotificationApp(packageName: String, allowed: Boolean) = settingsRepository.setNotificationApp(packageName, allowed)

    /** True when this text was already handled. Texts with a reference number match at any time; others only close together. */
    suspend fun smsSeen(fingerprint: String, at: Long, anyTime: Boolean): Boolean {
        val (from, to) = if (anyTime) Long.MIN_VALUE to Long.MAX_VALUE else (at - app.leftover.domain.SmsParser.windowMillis) to (at + app.leftover.domain.SmsParser.windowMillis)
        return db.sms().countKey(fingerprint, from, to) > 0
    }

    suspend fun rememberSms(fingerprint: String, at: Long) = db.sms().insertKey(SmsKeyEntity(fingerprint = fingerprint, at = at))

    /** Records that this sender sent a transaction text and returns its settings. */
    suspend fun touchSender(sender: String, at: Long): SmsSenderEntity {
        val existing = db.sms().sender(sender)
        val updated = existing?.copy(lastSeen = maxOf(existing.lastSeen, at), seen = existing.seen + 1) ?: SmsSenderEntity(sender = sender, lastSeen = at)
        db.sms().upsertSender(updated)
        return updated
    }

    suspend fun setSenderTrusted(sender: String, trusted: Boolean) {
        db.sms().sender(sender)?.let { db.sms().upsertSender(it.copy(trusted = trusted)) }
    }

    suspend fun addRule(pattern: String, categoryId: Long) { db.sms().insertRule(CaptureRuleEntity(pattern = pattern.trim(), categoryId = categoryId)) }
    suspend fun deleteRule(id: Long) = db.sms().deleteRule(id)

    suspend fun setSenderIgnored(sender: String, ignored: Boolean) {
        db.sms().sender(sender)?.let { db.sms().upsertSender(it.copy(ignored = ignored)) }
    }

    suspend fun senderIgnored(sender: String): Boolean = db.sms().sender(sender)?.ignored == true

    /** Records a recurring debit. Returns true when it is one the user hasn't seen before. */
    suspend fun noteMandate(merchant: String, amount: Long, frequency: String, nextDebit: java.time.LocalDate?, at: Long): Boolean {
        val existing = db.sms().mandate(merchant, amount)
        if (existing == null) {
            db.sms().upsertMandate(MandateEntity(merchant = merchant, amount = amount, frequency = frequency, nextDueEpochDay = nextDebit?.toEpochDay(), firstSeen = at, lastSeen = at))
            return true
        }
        db.sms().upsertMandate(existing.copy(lastSeen = at, frequency = frequency.ifBlank { existing.frequency }, nextDueEpochDay = nextDebit?.toEpochDay() ?: existing.nextDueEpochDay))
        return false
    }

    suspend fun setMandateStatus(mandate: MandateEntity, status: MandateStatus) { db.sms().upsertMandate(mandate.copy(status = status)) }

    /** Adds the mandate to Bills as a subscription so it shows up with the rest of what is due. */
    suspend fun trackMandate(mandate: MandateEntity, fallbackDay: Int, accountId: Long?) = db.withTransaction {
        val day = mandate.nextDueEpochDay?.let { java.time.LocalDate.ofEpochDay(it).dayOfMonth } ?: fallbackDay
        db.bills().upsert(BillEntity(name = mandate.merchant, amount = mandate.amount, dueDay = day, icon = billIcon(mandate.merchant), accountId = accountId, isSubscription = true))
        db.sms().upsertMandate(mandate.copy(status = MandateStatus.TRACKED))
    }

    /** An entry handed over by another app. It waits in the review queue; nothing is saved without the user. */
    suspend fun queueFromApp(entry: app.leftover.domain.LinkEntry): Long = db.sms().insertPending(
        PendingSmsEntity(
            sender = "OTHER APP", kind = entry.kind, amount = entry.amount, merchant = entry.merchant, last4 = null, isCard = false,
            occurredAt = System.currentTimeMillis(), reason = app.leftover.domain.PendingReason.FROM_APP,
            suggestedCategoryId = if (entry.kind == app.leftover.domain.SmsKind.DEBIT) app.leftover.domain.SmsPolicy.categoryFor(entry.merchant, db.transactions().all()) else null,
        ),
    )

    suspend fun setAcceptLinks(on: Boolean) = settingsRepository.setAcceptLinks(on)

    suspend fun linkedAccount(accountKey: String): Long? = db.sms().linkedAccount(accountKey)

    /** The digits bank texts use for this account ("acct:1234" or "card:1234" with the prefix removed), if linked. */
    suspend fun accountDigits(accountId: Long, isCard: Boolean): String? {
        val prefix = if (isCard) "card:" else "acct:"
        return db.sms().linksFor(accountId).firstOrNull { it.startsWith(prefix) }?.removePrefix(prefix)
    }

    /**
     * Links bank texts that mention [digits] to this account, replacing its old digits. Digits already linked to
     * another account move here. Null or blank removes the link.
     */
    suspend fun setAccountDigits(accountId: Long, isCard: Boolean, digits: String?) = db.withTransaction {
        val prefix = if (isCard) "card:" else "acct:"
        db.sms().clearLinksFor(accountId, prefix)
        digits?.takeIf { it.isNotBlank() }?.let { db.sms().upsertLink(SmsAccountLinkEntity(prefix + it, accountId)) }
    }
    suspend fun addPending(pending: PendingSmsEntity): Long = db.sms().insertPending(pending)
    suspend fun pendingSms(id: Long): PendingSmsEntity? = db.sms().pending(id)
    suspend fun dismissPending(id: Long) = db.sms().deletePending(id)

    /** Saves a waiting text as a real transaction and remembers which account its digits belong to. */
    suspend fun approvePending(pending: PendingSmsEntity, type: TxType, categoryId: Long?, accountId: Long): Long = db.withTransaction {
        pending.last4?.let { digits ->
            db.sms().upsertLink(SmsAccountLinkEntity((if (pending.isCard) "card:" else "acct:") + digits, accountId))
        }
        db.sms().deletePending(pending.id)
        addTransaction(
            TransactionEntity(
                type = type, amount = pending.amount, accountId = accountId, categoryId = categoryId,
                merchant = pending.merchant, occurredAt = pending.occurredAt, source = if (pending.sender.startsWith("APP:")) TxSource.NOTIFICATION else TxSource.SMS,
            ),
        )
    }

    suspend fun saveFromSms(type: TxType, amount: Long, accountId: Long, categoryId: Long?, merchant: String, at: Long, source: TxSource = TxSource.SMS): Long =
        addTransaction(TransactionEntity(type = type, amount = amount, accountId = accountId, categoryId = categoryId, merchant = merchant, occurredAt = at, source = source))

    suspend fun smsTransactionCount(): Int = db.transactions().countFromSms()

    /** Turns tracking off and removes everything that came from texts. Entries the user added themselves stay. */
    suspend fun deleteSmsData() {
        db.withTransaction {
            db.transactions().deleteFromSms()
            db.sms().clearPending()
            db.sms().clearSenders()
            db.sms().clearKeys()
            db.sms().clearLinks()
            db.sms().clearMandates()
        }
        settingsRepository.setSmsTracking(false)
        settingsRepository.setCaptureNotifications(false)
    }

    // ---- tags, templates, card perks, challenges ----

    suspend fun addTag(name: String, color: String, budget: Long?): Long = db.more().insertTag(TagEntity(name = name.trim(), color = color, budget = budget))
    suspend fun updateTag(tag: TagEntity) = db.more().updateTag(tag)
    suspend fun deleteTag(id: Long) = db.withTransaction { db.more().clearTag(id); db.more().deleteTag(id) }

    /** Replaces the tags on one transaction. */
    suspend fun setTransactionTags(transactionId: Long, tagIds: Set<Long>) = db.withTransaction {
        db.more().clearTagsOf(transactionId)
        if (tagIds.isNotEmpty()) db.more().insertTxTags(tagIds.map { TransactionTagEntity(transactionId, it) })
    }

    suspend fun addTemplate(template: TemplateEntity): Long = db.more().insertTemplate(template)
    suspend fun deleteTemplate(id: Long) = db.more().deleteTemplate(id)
    suspend fun saveCardPerk(perk: CardPerkEntity) = db.more().upsertPerk(perk)

    /** Every file brought in, newest first. */
    val imports: Flow<List<ImportEntity>> = db.imports().observeAll()

    /** Adds rows from a statement and remembers them as one import. Returns its id, for [undoImport]. */
    suspend fun importTransactions(transactions: List<TransactionEntity>, name: String = "Statement"): Long = db.withTransaction {
        val import = db.imports().insert(ImportEntity(name = name, at = System.currentTimeMillis()))
        db.transactions().insertAll(transactions.map { it.copy(importId = import) })
        import
    }

    /**
     * Takes a whole import back out: every entry, shared bill and payment that still belongs to it, then any category, group or
     * friend it had to make that nothing else uses. When it left balances alone, opening balances move back by the same amount,
     * so today's balances don't change on the way out either.
     */
    suspend fun undoImport(id: Long) = db.withTransaction {
        val dao = db.imports()
        val import = dao.get(id) ?: return@withTransaction
        val entries = dao.transactionsOf(id)
        if (import.keptBalances) db.accounts().all().forEach { account ->
            val change = entries.sumOf { app.leftover.domain.Ledger.effect(it, account.id) }
            if (change != 0L) db.accounts().update(account.copy(openingBalance = account.openingBalance + change))
        }
        entries.forEach { deleteTransaction(it.id) }
        dao.expensesOf(id).forEach { deleteSharedExpense(it) }
        dao.settlementsOf(id).forEach { deleteSettlement(it) }

        import.categoryIds.filterNot { dao.categoryUsed(it) }.forEach { db.categories().delete(it) }
        val group = import.groupId
        if (group != null && import.madeGroup && !dao.groupUsed(group)) deleteGroup(group)
        val repeating = db.more().allRecurring().flatMap { it.participantIds + it.paidBy }.toSet()
        val balances = db.shared().allExpenses().map { it.paidBy } + db.shared().allShares().map { it.personId } + db.shared().allSettlements().map { it.personId }
        import.peopleIds.filter { it !in repeating && it !in balances }.forEach { person ->
            if (group != null) dao.leaveGroup(group, person)
            if (!dao.personUsed(person)) dao.deletePerson(person)
        }
        dao.delete(id)
    }

    /**
     * Adds a history from another app. Rows name their category; ones Leftover doesn't have are made when [addCategories]
     * is on. With [keepBalances], each account's opening balance moves the other way by what was added, so today's
     * balances stay as they are and only the history is new.
     */
    suspend fun importHistory(rows: List<Pair<TransactionEntity, String?>>, addCategories: Boolean, keepBalances: Boolean, name: String = "Money Manager"): Long = db.withTransaction {
        val import = db.imports().insert(ImportEntity(name = name, at = System.currentTimeMillis(), keptBalances = keepBalances))
        val made = mutableListOf<Long>()
        fun key(name: String, kind: CategoryKind) = name.trim().lowercase() to kind
        val known = db.categories().all().associateTo(HashMap()) { key(it.name, it.kind) to it.id }
        val transactions = rows.map { (tx, category) ->
            val kind = when (tx.type) { TxType.EXPENSE -> CategoryKind.EXPENSE; TxType.INCOME -> CategoryKind.INCOME; else -> null }
            if (category.isNullOrBlank() || kind == null) tx.copy(importId = import)
            else {
                val id = known[key(category, kind)] ?: if (!addCategories) null else {
                    db.categories().insert(CategoryEntity(name = category, icon = app.leftover.domain.IconKeys.guess(category), color = if (kind == CategoryKind.INCOME) "lime" else "grey", kind = kind))
                        .also { known[key(category, kind)] = it; made += it }
                }
                tx.copy(categoryId = id, importId = import)
            }
        }
        db.transactions().insertAll(transactions)
        if (keepBalances) db.accounts().all().forEach { account ->
            val change = transactions.sumOf { app.leftover.domain.Ledger.effect(it, account.id) }
            if (change != 0L) db.accounts().update(account.copy(openingBalance = account.openingBalance - change))
        }
        if (made.isNotEmpty()) db.imports().get(import)?.let { db.imports().update(it.copy(categories = made.joinToString(","))) }
        import
    }

    /**
     * Adds a Splitwise group: its people, bills and payments. [people] gives the friend each member already is, or null to
     * add them. No account moves, because these were paid before Leftover knew about them.
     */
    suspend fun importSplitwise(name: String, groupId: Long?, members: List<String>, me: Int, people: Map<Int, Long>, plan: app.leftover.domain.SplitwisePlan, colors: List<String>): Long = db.withTransaction {
        val made = mutableListOf<Long>()
        var added = db.shared().allPeople().size
        val ids = members.indices.associateWith { i ->
            if (i == me) app.leftover.domain.ME
            else people[i] ?: db.shared().insertPerson(PersonEntity(name = members[i], color = colors[added++ % colors.size])).also { made += it }
        }
        val group = groupId ?: db.shared().insertGroup(GroupEntity(name = name, kind = GroupKind.FRIENDS))
        val import = db.imports().insert(ImportEntity(name = "Splitwise · $name", at = System.currentTimeMillis(), groupId = group, madeGroup = groupId == null, people = made.joinToString(",")))
        val inGroup = db.shared().allMembers().filter { it.groupId == group }.map { it.personId }.toSet()
        db.shared().insertMembers(ids.filterKeys { it != me }.values.toSet().minus(inGroup).map { GroupMemberEntity(group, it) })
        val categories = db.categories().all().filter { it.kind == CategoryKind.EXPENSE && !it.hidden }
        fun categoryFor(text: String) = app.leftover.domain.IconKeys.guess(text).takeIf { it != "other" }?.let { icon -> categories.firstOrNull { it.icon == icon }?.id }
        fun noon(date: java.time.LocalDate) = date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        plan.bills.forEach { bill ->
            addSharedExpense(
                NewSharedExpense(
                    title = bill.title, total = bill.total, paidBy = ids.getValue(bill.payer), shares = bill.shares.mapKeys { ids.getValue(it.key) }, groupId = group,
                    categoryId = categoryFor(bill.title) ?: categoryFor(bill.category), accountId = null, occurredAt = noon(bill.date), note = "From Splitwise", importId = import,
                ),
            )
        }
        db.shared().insertSettlements(plan.payments.map {
            SettlementEntity(personId = ids.getValue(it.other), amount = it.amount, direction = it.direction, method = SettleMethod.CASH, occurredAt = noon(it.date), groupId = group, note = "From Splitwise", importId = import)
        })
        import
    }

    suspend fun addEmi(emi: EmiEntity): Long = db.emis().insert(emi)
    suspend fun updateEmi(emi: EmiEntity) = db.emis().update(emi)

    /** Records one instalment as an expense and moves the EMI on a month. The last one finishes the plan. Returns the id of that expense. */
    suspend fun markEmiPaid(emi: EmiEntity, dueDate: LocalDate, fromAccountId: Long): Long = db.withTransaction {
        val paid = emi.paidMonths + 1
        db.emis().update(emi.copy(paidMonths = paid, paidThroughEpochDay = dueDate.toEpochDay(), archived = paid >= emi.totalMonths))
        addTransaction(TransactionEntity(type = TxType.EXPENSE, amount = emi.monthlyAmount, accountId = fromAccountId, merchant = emi.name, note = "EMI ${paid} of ${emi.totalMonths}", occurredAt = System.currentTimeMillis()))
    }

    suspend fun keepSubscription(id: Long) = settingsRepository.keepSubscription(id)

    companion object {
        fun billIcon(name: String): String = when (name.lowercase()) {
            "rent" -> "home"
            "recharge", "jio recharge" -> "phone"
            "electricity" -> "bolt"
            "gym" -> "gym"
            "spotify" -> "music"
            "card bill" -> "card"
            "wi-fi", "wifi" -> "wifi"
            "ott", "netflix" -> "tv"
            "emi" -> "card"
            else -> app.leftover.domain.BillCatalog.find(name).icon.ifEmpty { null } ?: app.leftover.domain.IconKeys.guess(name).takeIf { it != "other" } ?: "calendar"
        }
    }
}
