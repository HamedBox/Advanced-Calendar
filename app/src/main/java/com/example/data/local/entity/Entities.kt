package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "financial_spaces")
data class FinancialSpaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val spaceType: String, // PERSONAL, BUSINESS
    val businessType: String = "",
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "accounts",
    foreignKeys = [
        ForeignKey(
            entity = FinancialSpaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["spaceId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("spaceId"), Index("isArchived")]
)
data class AccountEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val name: String,
    val type: String, // AccountType.name
    val currency: String = "AFN",
    val openingBalanceMinor: Long = 0L,
    val currentBalanceMinor: Long = 0L,
    val iconName: String = "AccountBalanceWallet",
    val colorHex: Long = 0xFF0B4E61,
    val description: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "categories",
    indices = [Index("spaceId"), Index("kind"), Index("parentId")]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val name: String,
    val kind: String, // CategoryKind.name
    val parentId: String? = null,
    val iconName: String = "Category",
    val colorHex: Long = 0xFF1F7A6B,
    val isArchived: Boolean = false,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "contacts",
    indices = [Index("name"), Index("role")]
)
data class ContactEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val role: String = "CUSTOMER",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = FinancialSpaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["spaceId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("spaceId"),
        Index("accountId"),
        Index("categoryId"),
        Index("contactId"),
        Index("debtId"),
        Index("occurredAt"),
        Index("type"),
        Index("linkedTransactionId")
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val accountId: String,
    val relatedAccountId: String? = null,
    val linkedTransactionId: String? = null,
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val contactId: String? = null,
    val debtId: String? = null,
    val goalId: String? = null,
    val title: String,
    val type: String, // TransactionType.name
    val amountMinor: Long,
    val currency: String = "AFN",
    val exchangeRateStr: String = "1",
    val paymentMethod: String = "CASH",
    val referenceNumber: String = "",
    val description: String = "",
    val receiptPath: String = "",
    val tagsCsv: String = "",
    val occurredAt: Long,
    val isSummaryEntry: Boolean = false,
    val isReversed: Boolean = false,
    val reversedByTxId: String? = null,
    val isDraft: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ledger_entries",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId"), Index("spaceId"), Index("occurredAt")]
)
data class LedgerEntryEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val spaceId: String,
    val accountKey: String,
    val ledgerNature: String, // ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE
    val debitMinor: Long,
    val creditMinor: Long,
    val currency: String = "AFN",
    val occurredAt: Long
)

@Entity(
    tableName = "debts",
    indices = [Index("spaceId"), Index("contactId"), Index("direction"), Index("status"), Index("dueAt")]
)
data class DebtEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val contactId: String? = null,
    val personName: String,
    val direction: String, // DEBT_OWED_BY_ME, RECEIVABLE_OWED_TO_ME
    val originalAmountMinor: Long,
    val paidAmountMinor: Long = 0L,
    val currency: String = "AFN",
    val accountId: String? = null,
    val registeredAt: Long,
    val dueAt: Long? = null,
    val installmentCount: Int = 1,
    val description: String = "",
    val attachmentPath: String = "",
    val status: String = "UNPAID",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "debt_repayments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("debtId"), Index("transactionId")]
)
data class DebtRepaymentEntity(
    @PrimaryKey val id: String,
    val debtId: String,
    val accountId: String,
    val transactionId: String,
    val amountMinor: Long,
    val principalMinor: Long,
    val interestMinor: Long = 0L,
    val paidAt: Long,
    val note: String = ""
)

@Entity(
    tableName = "budgets",
    indices = [Index("spaceId"), Index("categoryId"), Index("isArchived")]
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val name: String,
    val categoryId: String? = null, // null = overall spending budget for space
    val periodType: String = "MONTHLY",
    val plannedAmountMinor: Long,
    val startAt: Long,
    val endAt: Long,
    val warningThresholdPercent: Int = 80,
    val currency: String = "AFN",
    val isArchived: Boolean = false
)

@Entity(
    tableName = "savings_goals",
    indices = [Index("linkedAccountId"), Index("isArchived")]
)
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmountMinor: Long,
    val savedAmountMinor: Long = 0L,
    val linkedAccountId: String,
    val targetDate: Long? = null,
    val iconName: String = "Savings",
    val imagePath: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "savings_contributions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("goalId")]
)
data class SavingsContributionEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val fromAccountId: String,
    val toAccountId: String,
    val transactionId: String? = null,
    val amountMinor: Long,
    val contributedAt: Long,
    val note: String = ""
)

@Entity(
    tableName = "recurring_rules",
    indices = [Index("kind"), Index("nextDueAt"), Index("isActive")]
)
data class RecurringRuleEntity(
    @PrimaryKey val id: String,
    val kind: String, // TRANSACTION, TASK
    val title: String,
    val spaceId: String = "space_personal",
    val accountId: String = "",
    val categoryId: String? = null,
    val txType: String = "EXPENSE",
    val amountMinor: Long = 0L,
    val frequency: String = "MONTHLY",
    val intervalValue: Int = 1,
    val startAt: Long,
    val endAt: Long? = null,
    val nextDueAt: Long,
    val lastExecutedAt: Long? = null,
    val autoPost: Boolean = false,
    val reminderMinutesBefore: Int = 60,
    val isActive: Boolean = true
)

@Entity(tableName = "note_folders")
data class NoteFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: Long = 0xFF0B4E61,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notes",
    indices = [Index("folderId"), Index("isTrashed"), Index("isArchived"), Index("isPinned"), Index("updatedAt")]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val folderId: String? = null,
    val title: String,
    val content: String,
    val formattingJson: String = "[]", // bold/italic/underline/strike/heading/list/align spans
    val checklistJson: String = "[]",  // list of {id, text, checked}
    val tagsCsv: String = "",
    val colorHex: Long = 0xFFFFFDF8,
    val priority: String = "MEDIUM",
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val isLocked: Boolean = false,
    val reminderAt: Long? = null,
    val scheduledDate: Long? = null,
    val linkedTaskId: String? = null,
    val linkedTransactionId: String? = null,
    val linkedContactId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tasks",
    indices = [Index("status"), Index("dueAt"), Index("isTrashed"), Index("spaceType"), Index("sortOrder")]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val category: String = "عمومی",
    val spaceType: String = "PERSONAL", // PERSONAL, BUSINESS
    val tagsCsv: String = "",
    val startAt: Long? = null,
    val dueAt: Long? = null,
    val dueTimeText: String = "",
    val priority: String = "MEDIUM",
    val status: String = "NOT_STARTED",
    val completedAt: Long? = null,
    val reminderAt: Long? = null,
    val recurrenceRule: String = "NONE",
    val sortOrder: Int = 0,
    val subtasksJson: String = "[]", // list of {id, title, done}
    val linkedNoteId: String? = null,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "task_completion_history",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId"), Index("completedAt")]
)
data class TaskCompletionHistoryEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val completedAt: Long,
    val occurrenceDate: Long
)

@Entity(
    tableName = "attachments",
    indices = [Index("ownerType", "ownerId")]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val ownerType: String, // NOTE, TASK, TRANSACTION, DEBT
    val ownerId: String,
    val fileName: String,
    val mimeType: String,
    val localPath: String,
    val sizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_closings",
    indices = [Index("spaceId"), Index("closingDateEpochDay")]
)
data class DailyClosingEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val closingDateEpochDay: Long,
    val openingCashMinor: Long,
    val totalSalesMinor: Long,
    val cashRevenueMinor: Long,
    val nonCashRevenueMinor: Long,
    val totalExpensesMinor: Long,
    val ownerWithdrawalsMinor: Long,
    val capitalContributionsMinor: Long,
    val netTransfersMinor: Long,
    val expectedCashMinor: Long,
    val actualCountedCashMinor: Long,
    val discrepancyMinor: Long,
    val operatingResultMinor: Long,
    val note: String = "",
    val isReopened: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index("entityType"), Index("createdAt")]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val summary: String,
    val detailsJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_metadata")
data class BackupMetadataEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val isEncrypted: Boolean,
    val recordCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "inventory_items",
    indices = [Index("spaceId")]
)
data class InventoryItemEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val name: String,
    val sku: String = "",
    val unitName: String = "عدد",
    val purchaseCostMinor: Long,
    val salePriceMinor: Long,
    val quantity: Int,
    val lowStockThreshold: Int = 5,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "business_assets",
    indices = [Index("spaceId")]
)
data class BusinessAssetEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val name: String,
    val category: String,
    val purchasePriceMinor: Long,
    val estimatedValueMinor: Long,
    val purchaseDate: Long,
    val maintenanceCostMinor: Long = 0L,
    val notes: String = ""
)

@Entity(
    tableName = "invoices",
    indices = [Index("spaceId"), Index("issuedAt")]
)
data class InvoiceEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val invoiceNumber: String,
    val contactId: String? = null,
    val customerName: String,
    val itemsJson: String, // [{name, qty, unitPriceMinor}]
    val subtotalMinor: Long,
    val discountMinor: Long = 0L,
    val totalMinor: Long,
    val paidMinor: Long = 0L,
    val issuedAt: Long,
    val dueAt: Long? = null,
    val status: String = "UNPAID"
)
