package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.SecurityManager
import com.example.data.backup.BackupRestoreManager
import com.example.data.local.HamedNoteDatabase
import com.example.data.local.entity.AttachmentEntity
import com.example.data.local.entity.NoteEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.repository.AccountingRepository
import com.example.data.repository.ProductivityRepository
import com.example.domain.model.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HamedNoteAcceptanceTest {

    private lateinit var context: Context
    private lateinit var db: HamedNoteDatabase
    private lateinit var accountingRepo: AccountingRepository
    private lateinit var prodRepo: ProductivityRepository
    private lateinit var backupManager: BackupRestoreManager

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = HamedNoteDatabase.createInMemoryForTest(context)
        accountingRepo = AccountingRepository(db)
        prodRepo = ProductivityRepository(db)
        backupManager = BackupRestoreManager(context, db)
        accountingRepo.ensureDefaultSpacesAndCategories("AFN", 0L, 0L)
        prodRepo.ensureDefaultFolders()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `acceptance test 1 - opening balance 1000 plus 500 income minus 200 expense equals 1300`() = runBlocking {
        val accId = accountingRepo.createAccount(
            spaceId = "space_personal",
            name = "کیف پول تست",
            type = AccountType.WALLET,
            currency = "AFN",
            openingBalanceMinor = 100_000L // 1000 AFN
        )
        accountingRepo.recordStandardTransaction("space_personal", accId, "درآمد تست", TransactionType.INCOME, 50_000L)
        accountingRepo.recordStandardTransaction("space_personal", accId, "مصرف تست", TransactionType.EXPENSE, 20_000L)

        val account = db.financeDao().getAccountById(accId)!!
        assertEquals(130_000L, account.currentBalanceMinor) // 1300 AFN

        val integrity = accountingRepo.runIntegrityCheck()
        assertTrue(integrity.isHealthy)
    }

    @Test
    fun `acceptance test 2 - internal transfer preserves combined balance and creates zero income or expense`() = runBlocking {
        val accA = accountingRepo.createAccount("space_personal", "حساب الف", AccountType.PERSONAL_CASH, "AFN", 100_000L)
        val accB = accountingRepo.createAccount("space_personal", "حساب ب", AccountType.BANK, "AFN", 40_000L)

        accountingRepo.transferBetweenAccounts(accA, accB, 50_000L)

        val aAfter = db.financeDao().getAccountById(accA)!!
        val bAfter = db.financeDao().getAccountById(accB)!!
        assertEquals(50_000L, aAfter.currentBalanceMinor)
        assertEquals(90_000L, bAfter.currentBalanceMinor)
        assertEquals(140_000L, aAfter.currentBalanceMinor + bAfter.currentBalanceMinor)

        val txs = db.financeDao().getAllTransactionsOnce()
        val operatingIncomes = txs.filter { TransactionType.valueOf(it.type).isOperatingIncome }
        val operatingExpenses = txs.filter { TransactionType.valueOf(it.type).isOperatingExpense }
        assertTrue(operatingIncomes.isEmpty())
        assertTrue(operatingExpenses.isEmpty())
    }

    @Test
    fun `acceptance test 3 - capital contribution 2000 increases business cash without revenue or profit`() = runBlocking {
        accountingRepo.recordStandardTransaction(
            spaceId = "space_business",
            accountId = "acc_business_cash",
            title = "سرمایه مالک",
            type = TransactionType.CAPITAL_CONTRIBUTION,
            amountMinor = 200_000L // 2000 AFN
        )

        val bizCash = db.financeDao().getAccountById("acc_business_cash")!!
        assertEquals(200_000L, bizCash.currentBalanceMinor)

        val bizTxs = db.financeDao().getAllTransactionsOnce().filter { it.spaceId == "space_business" }
        val operatingRevenue = bizTxs.filter { TransactionType.valueOf(it.type).isOperatingIncome }.sumOf { it.amountMinor }
        assertEquals(0L, operatingRevenue)
    }

    @Test
    fun `acceptance test 4 - owner withdrawal 500 moves cash to personal without inflating business expenses`() = runBlocking {
        accountingRepo.recordStandardTransaction("space_business", "acc_business_cash", "فروش", TransactionType.INCOME, 100_000L)
        accountingRepo.transferBetweenAccounts(
            fromAccountId = "acc_business_cash",
            toAccountId = "acc_personal_cash",
            amountMinor = 50_000L, // 500 AFN
            isOwnerWithdrawal = true
        )

        val bizCash = db.financeDao().getAccountById("acc_business_cash")!!
        val perCash = db.financeDao().getAccountById("acc_personal_cash")!!
        assertEquals(50_000L, bizCash.currentBalanceMinor)
        assertEquals(50_000L, perCash.currentBalanceMinor)

        val bizExpenses = db.financeDao().getAllTransactionsOnce()
            .filter { it.spaceId == "space_business" && TransactionType.valueOf(it.type).isOperatingExpense }
            .sumOf { it.amountMinor }
        assertEquals(0L, bizExpenses)
    }

    @Test
    fun `acceptance test 5 - debt 1000 repay 300 leaves 700 and updates cash without duplicate expense`() = runBlocking {
        accountingRepo.recordStandardTransaction("space_personal", "acc_personal_cash", "موجودی", TransactionType.INCOME, 100_000L)

        val debtId = accountingRepo.registerDebtOrReceivable(
            spaceId = "space_personal",
            contactId = null,
            personName = "احمد",
            direction = DebtDirection.DEBT_OWED_BY_ME,
            amountMinor = 100_000L, // 1000 AFN
            currency = "AFN",
            accountId = null,
            affectCashAccount = false
        )

        accountingRepo.recordDebtRepayment(
            debtId = debtId,
            accountId = "acc_personal_cash",
            principalMinor = 30_000L // 300 AFN
        )

        val debt = db.financeDao().getDebtById(debtId)!!
        assertEquals(30_000L, debt.paidAmountMinor)
        assertEquals(70_000L, debt.originalAmountMinor - debt.paidAmountMinor)
        assertEquals(DebtStatus.PARTIAL.name, debt.status)

        val cash = db.financeDao().getAccountById("acc_personal_cash")!!
        assertEquals(70_000L, cash.currentBalanceMinor)

        val operatingExpenses = db.financeDao().getAllTransactionsOnce()
            .filter { TransactionType.valueOf(it.type).isOperatingExpense }
            .sumOf { it.amountMinor }
        assertEquals(0L, operatingExpenses)
    }

    @Test
    fun `acceptance test 6 - business revenue 5000 minus expenses 1500 equals 3500 unaffected by owner withdrawal`() = runBlocking {
        accountingRepo.recordStandardTransaction("space_business", "acc_business_cash", "فروش خدمات", TransactionType.INCOME, 500_000L)
        accountingRepo.recordStandardTransaction("space_business", "acc_business_cash", "کرایه و برق", TransactionType.EXPENSE, 150_000L)
        accountingRepo.transferBetweenAccounts(
            fromAccountId = "acc_business_cash",
            toAccountId = "acc_personal_cash",
            amountMinor = 50_000L,
            isOwnerWithdrawal = true
        )

        val bizTxs = db.financeDao().getAllTransactionsOnce().filter { it.spaceId == "space_business" && !it.isReversed }
        val revenue = bizTxs.filter { TransactionType.valueOf(it.type).isOperatingIncome }.sumOf { it.amountMinor }
        val expenses = bizTxs.filter { TransactionType.valueOf(it.type).isOperatingExpense }.sumOf { it.amountMinor }
        val operatingResult = revenue - expenses
        assertEquals(350_000L, operatingResult) // 3500 AFN

        val closing = accountingRepo.saveDailyClosing("space_business", System.currentTimeMillis(), 300_000L, "بستن روز")
        assertEquals(350_000L, closing.operatingResultMinor)
        assertEquals(300_000L, closing.expectedCashMinor)
        assertEquals(0L, closing.discrepancyMinor)
    }

    @Test
    fun `acceptance test 7 - full encrypted backup and restore into clean database preserves records and attachments`() = runBlocking {
        // Populate data
        accountingRepo.recordStandardTransaction("space_personal", "acc_personal_cash", "معاش", TransactionType.INCOME, 250_000L)
        val noteId = prodRepo.saveNote(NoteEntity(id = UUID.randomUUID().toString(), title = "یادداشت مهم", content = "متن تست"))
        val taskId = prodRepo.saveTask(TaskEntity(id = UUID.randomUUID().toString(), title = "کار تست"))

        val attFile = File(backupManager.getAttachmentsDir(), "sample_att.txt").apply {
            writeText("محتوای فایل پیوست")
        }
        prodRepo.saveAttachment(
            AttachmentEntity(
                id = UUID.randomUUID().toString(),
                ownerType = "NOTE",
                ownerId = noteId,
                fileName = "sample_att.txt",
                mimeType = "text/plain",
                localPath = attFile.absolutePath,
                sizeBytes = attFile.length()
            )
        )

        val meta = backupManager.createFullBackup(password = "Secret1234")
        val backupBytes = File(meta.filePath).readBytes()

        // Create clean DB
        val cleanDb = HamedNoteDatabase.createInMemoryForTest(context)
        val cleanBackupMgr = BackupRestoreManager(context, cleanDb)
        val preview = cleanBackupMgr.restoreFullBackup(backupBytes, password = "Secret1234", createSafetyBackupFirst = false)

        assertTrue(preview.isValid)
        assertTrue(preview.isEncrypted)
        assertEquals(1, cleanDb.productivityDao().getAllNotesOnce().size)
        assertEquals(1, cleanDb.productivityDao().getAllTasksOnce().size)
        assertEquals(1, cleanDb.productivityDao().getAllAttachmentsOnce().size)
        assertEquals(250_000L, cleanDb.financeDao().getAccountById("acc_personal_cash")!!.currentBalanceMinor)
        cleanDb.close()
    }

    @Test
    fun `acceptance test 9 - failed transfer rolls back atomically with zero partial state`() = runBlocking {
        val accBefore = db.financeDao().getAccountById("acc_personal_cash")!!.currentBalanceMinor
        var failed = false
        try {
            accountingRepo.transferBetweenAccounts("acc_personal_cash", "non_existent_account", 25_000L)
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals(accBefore, db.financeDao().getAccountById("acc_personal_cash")!!.currentBalanceMinor)
        assertTrue(db.financeDao().getAllTransactionsOnce().isEmpty())
    }

    @Test
    fun `notes tasks recurring completion history and security hashing work reliably`() = runBlocking {
        val noteId = prodRepo.saveNote(NoteEntity(id = "", title = "خرید", content = "لیست"))
        val taskId = prodRepo.convertChecklistItemToTask(noteId, "خرید کاغذ A4", System.currentTimeMillis())
        val task = db.productivityDao().getTaskById(taskId)!!
        prodRepo.saveTask(task.copy(recurrenceRule = RecurrenceFrequency.DAILY.name))

        val origDue = task.dueAt!!
        prodRepo.toggleTaskCompleted(taskId, true)

        val updatedTask = db.productivityDao().getTaskById(taskId)!!
        assertEquals(TaskStatus.NOT_STARTED.name, updatedTask.status)
        assertTrue(updatedTask.dueAt!! > origDue)
        assertEquals(1, db.productivityDao().getAllCompletionHistoryOnce().size)

        // Security PIN hashing
        val salt = SecurityManager.generateSaltBase64()
        val hash = SecurityManager.hashPinOrPassword("2580", salt)
        assertTrue(SecurityManager.verifyPinOrPassword("2580", hash, salt))
        assertFalse(SecurityManager.verifyPinOrPassword("1111", hash, salt))
    }
}
