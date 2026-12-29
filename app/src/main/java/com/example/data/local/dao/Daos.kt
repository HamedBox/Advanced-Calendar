package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    // Spaces
    @Query("SELECT * FROM financial_spaces WHERE isArchived = 0 ORDER BY isDefault DESC, createdAt ASC")
    fun observeSpaces(): Flow<List<FinancialSpaceEntity>>

    @Query("SELECT * FROM financial_spaces")
    suspend fun getAllSpacesOnce(): List<FinancialSpaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpace(space: FinancialSpaceEntity)

    // Accounts
    @Query("SELECT * FROM accounts ORDER BY isArchived ASC, createdAt ASC")
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts")
    suspend fun getAllAccountsOnce(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity)

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Query("UPDATE accounts SET currentBalanceMinor = currentBalanceMinor + :deltaMinor, updatedAt = :updatedAt WHERE id = :accountId")
    suspend fun adjustAccountBalance(accountId: String, deltaMinor: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE accounts SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :accountId")
    suspend fun setAccountArchived(accountId: String, archived: Boolean, updatedAt: Long = System.currentTimeMillis())

    // Categories
    @Query("SELECT * FROM categories ORDER BY isArchived ASC, name ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    // Transactions & Ledger
    @Query("SELECT * FROM transactions WHERE isDraft = 0 ORDER BY occurredAt DESC, createdAt DESC")
    fun observePostedTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDraft = 1 ORDER BY updatedAt DESC")
    fun observeDraftTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE linkedTransactionId = :txId OR id = :txId")
    suspend fun getLinkedTransactions(txId: String): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity)

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id AND isDraft = 1")
    suspend fun deleteDraftTransaction(id: String)

    @Query("SELECT * FROM ledger_entries ORDER BY occurredAt DESC")
    suspend fun getAllLedgerEntriesOnce(): List<LedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLedgerEntries(entries: List<LedgerEntryEntity>)

    // Contacts
    @Query("SELECT * FROM contacts ORDER BY name ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts")
    suspend fun getAllContactsOnce(): List<ContactEntity>

    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    suspend fun getContactById(id: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity)

    @Delete
    suspend fun deleteContact(contact: ContactEntity)

    // Debts & Repayments
    @Query("SELECT * FROM debts ORDER BY CASE status WHEN 'OVERDUE' THEN 0 WHEN 'PARTIAL' THEN 1 WHEN 'UNPAID' THEN 2 ELSE 3 END, registeredAt DESC")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts")
    suspend fun getAllDebtsOnce(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id LIMIT 1")
    suspend fun getDebtById(id: String): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity)

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Query("SELECT * FROM debt_repayments WHERE debtId = :debtId ORDER BY paidAt DESC")
    fun observeDebtRepayments(debtId: String): Flow<List<DebtRepaymentEntity>>

    @Query("SELECT * FROM debt_repayments")
    suspend fun getAllDebtRepaymentsOnce(): List<DebtRepaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebtRepayment(repayment: DebtRepaymentEntity)

    // Budgets
    @Query("SELECT * FROM budgets WHERE isArchived = 0 ORDER BY startAt DESC")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgetsOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity)

    @Query("UPDATE budgets SET isArchived = 1 WHERE id = :id")
    suspend fun archiveBudget(id: String)

    // Savings Goals
    @Query("SELECT * FROM savings_goals WHERE isArchived = 0 ORDER BY createdAt DESC")
    fun observeSavingsGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllSavingsGoalsOnce(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id LIMIT 1")
    suspend fun getSavingsGoalById(id: String): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsGoal(goal: SavingsGoalEntity)

    @Update
    suspend fun updateSavingsGoal(goal: SavingsGoalEntity)

    @Query("SELECT * FROM savings_contributions WHERE goalId = :goalId ORDER BY contributedAt DESC")
    fun observeGoalContributions(goalId: String): Flow<List<SavingsContributionEntity>>

    @Query("SELECT * FROM savings_contributions")
    suspend fun getAllSavingsContributionsOnce(): List<SavingsContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsContribution(contribution: SavingsContributionEntity)

    // Recurring Rules
    @Query("SELECT * FROM recurring_rules ORDER BY nextDueAt ASC")
    fun observeRecurringRules(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules")
    suspend fun getAllRecurringRulesOnce(): List<RecurringRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringRule(rule: RecurringRuleEntity)

    @Update
    suspend fun updateRecurringRule(rule: RecurringRuleEntity)

    @Delete
    suspend fun deleteRecurringRule(rule: RecurringRuleEntity)

    // Daily Closings
    @Query("SELECT * FROM daily_closings ORDER BY closingDateEpochDay DESC, createdAt DESC")
    fun observeDailyClosings(): Flow<List<DailyClosingEntity>>

    @Query("SELECT * FROM daily_closings")
    suspend fun getAllDailyClosingsOnce(): List<DailyClosingEntity>

    @Query("SELECT * FROM daily_closings WHERE spaceId = :spaceId AND closingDateEpochDay = :epochDay LIMIT 1")
    suspend fun getDailyClosingForDay(spaceId: String, epochDay: Long): DailyClosingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyClosing(closing: DailyClosingEntity)

    // Audit Logs
    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs")
    suspend fun getAllAuditLogsOnce(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    // Optional Business Modules
    @Query("SELECT * FROM inventory_items ORDER BY name ASC")
    fun observeInventory(): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items")
    suspend fun getAllInventoryOnce(): List<InventoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInventoryItem(item: InventoryItemEntity)

    @Delete
    suspend fun deleteInventoryItem(item: InventoryItemEntity)

    @Query("SELECT * FROM business_assets ORDER BY purchaseDate DESC")
    fun observeBusinessAssets(): Flow<List<BusinessAssetEntity>>

    @Query("SELECT * FROM business_assets")
    suspend fun getAllBusinessAssetsOnce(): List<BusinessAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBusinessAsset(asset: BusinessAssetEntity)

    @Delete
    suspend fun deleteBusinessAsset(asset: BusinessAssetEntity)

    @Query("SELECT * FROM invoices ORDER BY issuedAt DESC")
    fun observeInvoices(): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices")
    suspend fun getAllInvoicesOnce(): List<InvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity)

    @Delete
    suspend fun deleteInvoice(invoice: InvoiceEntity)
}

@Dao
interface ProductivityDao {
    // Note Folders
    @Query("SELECT * FROM note_folders ORDER BY name ASC")
    fun observeNoteFolders(): Flow<List<NoteFolderEntity>>

    @Query("SELECT * FROM note_folders")
    suspend fun getAllNoteFoldersOnce(): List<NoteFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNoteFolder(folder: NoteFolderEntity)

    @Delete
    suspend fun deleteNoteFolder(folder: NoteFolderEntity)

    // Notes
    @Query("SELECT * FROM notes WHERE isTrashed = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeActiveNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashedNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesOnce(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun hardDeleteNote(id: String)

    @Query("DELETE FROM notes WHERE isTrashed = 1 AND trashedAt < :cutoffMillis")
    suspend fun purgeOldTrashedNotes(cutoffMillis: Long)

    // Tasks
    @Query("SELECT * FROM tasks WHERE isTrashed = 0 ORDER BY sortOrder ASC, dueAt ASC, createdAt DESC")
    fun observeActiveTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashedTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun hardDeleteTask(id: String)

    // Task completion history
    @Query("SELECT * FROM task_completion_history ORDER BY completedAt DESC")
    fun observeCompletionHistory(): Flow<List<TaskCompletionHistoryEntity>>

    @Query("SELECT * FROM task_completion_history")
    suspend fun getAllCompletionHistoryOnce(): List<TaskCompletionHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletionHistory(entry: TaskCompletionHistoryEntity)

    // Attachments
    @Query("SELECT * FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId ORDER BY createdAt DESC")
    fun observeAttachments(ownerType: String, ownerId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments")
    suspend fun getAllAttachmentsOnce(): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: AttachmentEntity)

    @Delete
    suspend fun deleteAttachment(attachment: AttachmentEntity)

    // Backup Metadata
    @Query("SELECT * FROM backup_metadata ORDER BY createdAt DESC")
    fun observeBackupMetadata(): Flow<List<BackupMetadataEntity>>

    @Query("SELECT * FROM backup_metadata")
    suspend fun getAllBackupMetadataOnce(): List<BackupMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupMetadata(meta: BackupMetadataEntity)
}
