package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.FinanceDao
import com.example.data.local.dao.ProductivityDao
import com.example.data.local.entity.*

@Database(
    entities = [
        FinancialSpaceEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        ContactEntity::class,
        TransactionEntity::class,
        LedgerEntryEntity::class,
        DebtEntity::class,
        DebtRepaymentEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        SavingsContributionEntity::class,
        RecurringRuleEntity::class,
        NoteFolderEntity::class,
        NoteEntity::class,
        TaskEntity::class,
        TaskCompletionHistoryEntity::class,
        AttachmentEntity::class,
        DailyClosingEntity::class,
        AuditLogEntity::class,
        BackupMetadataEntity::class,
        InventoryItemEntity::class,
        BusinessAssetEntity::class,
        InvoiceEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class HamedNoteDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao
    abstract fun productivityDao(): ProductivityDao

    companion object {
        const val DATABASE_NAME = "hamed_note_secure.db"

        /**
         * Example production migration preserving all existing user records across schema upgrades.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_updatedAt ON notes(updatedAt)")
            }
        }

        @Volatile
        private var INSTANCE: HamedNoteDatabase? = null

        fun getInstance(context: Context): HamedNoteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HamedNoteDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.execSQL("PRAGMA foreign_keys=ON;")
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun createInMemoryForTest(context: Context): HamedNoteDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                HamedNoteDatabase::class.java
            )
                .allowMainThreadQueries()
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys=ON;")
                    }
                })
                .build()
        }
    }
}
