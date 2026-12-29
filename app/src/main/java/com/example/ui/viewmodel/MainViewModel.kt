package com.example.ui.viewmodel

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.ContactsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.HamedNoteApp
import com.example.core.calendar.CalendarSystem
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.core.security.SecurityManager
import com.example.data.backup.BackupPreview
import com.example.data.export.ImportPreviewRow
import com.example.data.local.entity.*
import com.example.data.preferences.UserPreferences
import com.example.data.repository.IntegrityReport
import com.example.data.repository.ProductivityRepository
import com.example.domain.model.*
import com.example.service.OfflineNotificationManager
import com.example.widget.HamedNoteWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class HamedNoteUiState(
    val prefs: UserPreferences = UserPreferences(),
    val spaces: List<FinancialSpaceEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val draftTransactions: List<TransactionEntity> = emptyList(),
    val contacts: List<ContactEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val recurringRules: List<RecurringRuleEntity> = emptyList(),
    val dailyClosings: List<DailyClosingEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val inventoryItems: List<InventoryItemEntity> = emptyList(),
    val businessAssets: List<BusinessAssetEntity> = emptyList(),
    val invoices: List<InvoiceEntity> = emptyList(),
    val folders: List<NoteFolderEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val trashedNotes: List<NoteEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val trashedTasks: List<TaskEntity> = emptyList(),
    val completionHistory: List<TaskCompletionHistoryEntity> = emptyList(),
    val backupHistory: List<BackupMetadataEntity> = emptyList(),
    val isLocked: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val integrityReport: IntegrityReport? = null,
    val isBusy: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as HamedNoteApp
    private val container = app.container
    val accountingRepo = container.accountingRepo
    val productivityRepo = container.productivityRepo
    val settingsStore = container.settingsDataStore
    val backupManager = container.backupManager
    val exportManager = container.exportManager

    private val _isLocked = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _integrityReport = MutableStateFlow<IntegrityReport?>(null)
    private val _isBusy = MutableStateFlow(false)

    private var lastBackgroundTimestamp = 0L

    private val financePart1 = combine(
        accountingRepo.spaces,
        accountingRepo.accounts,
        accountingRepo.categories,
        accountingRepo.postedTransactions,
        accountingRepo.draftTransactions
    ) { spaces, accounts, cats, txs, drafts ->
        FinanceBundle1(spaces, accounts, cats, txs, drafts)
    }

    private val financePart2 = combine(
        accountingRepo.contacts,
        accountingRepo.debts,
        accountingRepo.budgets,
        accountingRepo.savingsGoals,
        accountingRepo.recurringRules
    ) { contacts, debts, budgets, goals, rules ->
        FinanceBundle2(contacts, debts, budgets, goals, rules)
    }

    private val financePart3 = combine(
        accountingRepo.dailyClosings,
        accountingRepo.auditLogs,
        accountingRepo.inventoryItems,
        accountingRepo.businessAssets,
        accountingRepo.invoices
    ) { closings, logs, inv, assets, invoices ->
        FinanceBundle3(closings, logs, inv, assets, invoices)
    }

    private val prodPart = combine(
        productivityRepo.folders,
        productivityRepo.activeNotes,
        productivityRepo.trashedNotes,
        productivityRepo.activeTasks,
        productivityRepo.trashedTasks,
        productivityRepo.completionHistory
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        ProdBundle(
            folders = arr[0] as List<NoteFolderEntity>,
            notes = arr[1] as List<NoteEntity>,
            trashedNotes = arr[2] as List<NoteEntity>,
            tasks = arr[3] as List<TaskEntity>,
            trashedTasks = arr[4] as List<TaskEntity>,
            history = arr[5] as List<TaskCompletionHistoryEntity>
        )
    }

    private val metaPart = combine(
        settingsStore.preferencesFlow,
        backupManager.backupHistory,
        _isLocked,
        _statusMessage,
        _errorMessage,
        _integrityReport,
        _isBusy
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        MetaBundle(
            prefs = arr[0] as UserPreferences,
            backups = arr[1] as List<BackupMetadataEntity>,
            isLocked = arr[2] as Boolean,
            status = arr[3] as String?,
            error = arr[4] as String?,
            integrity = arr[5] as IntegrityReport?,
            busy = arr[6] as Boolean
        )
    }

    val uiState: StateFlow<HamedNoteUiState> = combine(
        financePart1,
        financePart2,
        financePart3,
        prodPart,
        metaPart
    ) { f1, f2, f3, p, m ->
        HamedNoteUiState(
            prefs = m.prefs,
            spaces = f1.spaces,
            accounts = f1.accounts,
            categories = f1.categories,
            transactions = f1.txs,
            draftTransactions = f1.drafts,
            contacts = f2.contacts,
            debts = f2.debts,
            budgets = f2.budgets,
            savingsGoals = f2.goals,
            recurringRules = f2.rules,
            dailyClosings = f3.closings,
            auditLogs = f3.logs,
            inventoryItems = f3.inventory,
            businessAssets = f3.assets,
            invoices = f3.invoices,
            folders = p.folders,
            notes = p.notes,
            trashedNotes = p.trashedNotes,
            tasks = p.tasks,
            trashedTasks = p.trashedTasks,
            completionHistory = p.history,
            backupHistory = m.backups,
            isLocked = m.isLocked,
            statusMessage = m.status,
            errorMessage = m.error,
            integrityReport = m.integrity,
            isBusy = m.busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HamedNoteUiState()
    )

    init {
        viewModelScope.launch {
            val prefs = settingsStore.preferencesFlow.first()
            if (prefs.appLockEnabled && prefs.pinHash.isNotBlank()) {
                _isLocked.value = true
            }
            if (prefs.onboardingCompleted) {
                accountingRepo.ensureDefaultSpacesAndCategories(prefs.defaultCurrency)
                productivityRepo.ensureDefaultFolders()
                accountingRepo.processDueAutoRecurringTransactions()
            }
        }
    }

    fun onAppBackgrounded() {
        lastBackgroundTimestamp = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        val prefs = uiState.value.prefs
        if (prefs.appLockEnabled && prefs.pinHash.isNotBlank() && lastBackgroundTimestamp > 0L) {
            val elapsedSec = (System.currentTimeMillis() - lastBackgroundTimestamp) / 1000L
            if (elapsedSec >= prefs.lockTimeoutSeconds) {
                _isLocked.value = true
            }
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val prefs = uiState.value.prefs
        val ok = SecurityManager.verifyPinOrPassword(pin, prefs.pinHash, prefs.pinSalt)
        if (ok) {
            _isLocked.value = false
        }
        return ok
    }

    fun unlockWithBiometric() {
        _isLocked.value = false
    }

    fun lockNow() {
        if (uiState.value.prefs.appLockEnabled) {
            _isLocked.value = true
        }
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun completeOnboarding(
        userName: String,
        businessName: String,
        currency: String,
        calendar: CalendarSystem,
        personalOpeningMinor: Long,
        businessOpeningMinor: Long,
        bankName: String,
        bankOpeningMinor: Long,
        pinCode: String,
        loadDemoData: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                accountingRepo.ensureDefaultSpacesAndCategories(
                    defaultCurrency = currency,
                    personalCashOpeningMinor = personalOpeningMinor,
                    businessCashOpeningMinor = businessOpeningMinor,
                    bankAccountName = bankName.takeIf { it.isNotBlank() },
                    bankAccountOpeningMinor = bankOpeningMinor
                )
                productivityRepo.ensureDefaultFolders()
                if (pinCode.length >= 4) {
                    val salt = SecurityManager.generateSaltBase64()
                    val hash = SecurityManager.hashPinOrPassword(pinCode, salt)
                    settingsStore.setPinCredentials(hash, salt, true)
                }
                if (loadDemoData) {
                    seedOptionalDemoWorkspace(currency)
                }
                settingsStore.setOnboardingCompleted(userName, businessName, currency, calendar)
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure {
                _errorMessage.value = it.message ?: "خطا در راه‌اندازی اولیه"
            }
            _isBusy.value = false
        }
    }

    private suspend fun seedOptionalDemoWorkspace(currency: String) {
        val now = System.currentTimeMillis()
        productivityRepo.saveNote(
            NoteEntity(
                id = UUID.randomUUID().toString(),
                folderId = "folder_business",
                title = "برنامه کاری هفته جدید",
                content = "بررسی موجودی کاغذ A4، رنگ پرینتر و پیگیری حساب مشتریان.",
                checklistJson = ProductivityRepository.serializeChecklist(
                    listOf(
                        com.example.data.repository.ChecklistItem(text = "خرید تونر پرینتر", checked = false),
                        com.example.data.repository.ChecklistItem(text = "مرتب‌سازی میز کار", checked = true)
                    )
                ),
                isPinned = true,
                colorHex = 0xFFEBF5F7L,
                createdAt = now,
                updatedAt = now
            )
        )
        productivityRepo.saveTask(
            TaskEntity(
                id = UUID.randomUUID().toString(),
                title = "ثبت درآمد و مصارف امروز در پایان روز",
                description = "بستن حساب صندوق مغازه و بررسی موجودی نقد",
                category = "مغازه",
                spaceType = SpaceType.BUSINESS.name,
                dueAt = now,
                dueTimeText = "۱۸:۰۰",
                priority = PriorityLevel.HIGH.name,
                createdAt = now,
                updatedAt = now
            )
        )
        settingsStore.update { it[androidx.datastore.preferences.core.booleanPreferencesKey("demo_mode_active")] = true }
    }

    // --- Productivity Actions ---
    fun saveNote(note: NoteEntity) {
        viewModelScope.launch {
            runCatching { productivityRepo.saveNote(note) }
                .onSuccess { _statusMessage.value = "یادداشت ذخیره شد" }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun autoSaveNoteSilent(note: NoteEntity) {
        viewModelScope.launch {
            runCatching { productivityRepo.saveNote(note) }
        }
    }

    fun duplicateNote(noteId: String) {
        viewModelScope.launch {
            productivityRepo.duplicateNote(noteId)
            _statusMessage.value = "کاپی یادداشت ساخته شد"
        }
    }

    fun trashNote(noteId: String) {
        viewModelScope.launch {
            productivityRepo.trashNote(noteId)
            _statusMessage.value = "یادداشت به سطل زباله منتقل شد"
        }
    }

    fun restoreNote(noteId: String) {
        viewModelScope.launch {
            productivityRepo.restoreNote(noteId)
            _statusMessage.value = "یادداشت بازیابی شد"
        }
    }

    fun permanentlyDeleteNote(noteId: String) {
        viewModelScope.launch {
            productivityRepo.permanentlyDeleteNote(noteId)
            _statusMessage.value = "یادداشت برای همیشه حذف شد"
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            if (name.isNotBlank()) productivityRepo.createFolder(name)
        }
    }

    fun convertChecklistToTask(noteId: String, text: String) {
        viewModelScope.launch {
            productivityRepo.convertChecklistItemToTask(noteId, text, System.currentTimeMillis())
            _statusMessage.value = "به فهرست کارها اضافه شد"
            HamedNoteWidgetProvider.triggerRefresh(app)
        }
    }

    fun saveTask(task: TaskEntity) {
        viewModelScope.launch {
            val id = productivityRepo.saveTask(task)
            if (task.reminderAt != null && task.reminderAt > System.currentTimeMillis()) {
                OfflineNotificationManager.scheduleReminder(
                    app, "TASK", id, task.reminderAt, task.title, "یادآور انجام کار"
                )
            }
            _statusMessage.value = "کار ذخیره شد"
            HamedNoteWidgetProvider.triggerRefresh(app)
        }
    }

    fun toggleTaskCompleted(taskId: String, completed: Boolean) {
        viewModelScope.launch {
            productivityRepo.toggleTaskCompleted(taskId, completed)
            HamedNoteWidgetProvider.triggerRefresh(app)
        }
    }

    fun postponeTaskDays(taskId: String, days: Int) {
        viewModelScope.launch {
            val task = uiState.value.tasks.find { it.id == taskId } ?: return@launch
            val base = task.dueAt ?: System.currentTimeMillis()
            val newDue = SolarHijriCalendar.addDays(base, days)
            productivityRepo.postponeTask(taskId, newDue)
            _statusMessage.value = "کار به تعویق افتاد"
            HamedNoteWidgetProvider.triggerRefresh(app)
        }
    }

    fun duplicateTask(taskId: String) {
        viewModelScope.launch {
            productivityRepo.duplicateTask(taskId)
            _statusMessage.value = "کاپی کار ساخته شد"
        }
    }

    fun trashTask(taskId: String) {
        viewModelScope.launch {
            productivityRepo.trashTask(taskId)
            _statusMessage.value = "کار به سطل زباله منتقل شد"
            HamedNoteWidgetProvider.triggerRefresh(app)
        }
    }

    fun restoreTask(taskId: String) {
        viewModelScope.launch {
            productivityRepo.restoreTask(taskId)
            _statusMessage.value = "کار بازیابی شد"
        }
    }

    fun permanentlyDeleteTask(taskId: String) {
        viewModelScope.launch {
            productivityRepo.permanentlyDeleteTask(taskId)
        }
    }

    // --- Accounting Actions ---
    fun recordTransaction(
        spaceId: String,
        accountId: String,
        title: String,
        type: TransactionType,
        amountMinor: Long,
        categoryId: String? = null,
        contactId: String? = null,
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        referenceNumber: String = "",
        description: String = "",
        occurredAt: Long = System.currentTimeMillis(),
        isSummaryEntry: Boolean = false,
        isDraft: Boolean = false
    ) {
        viewModelScope.launch {
            runCatching {
                accountingRepo.recordStandardTransaction(
                    spaceId = spaceId,
                    accountId = accountId,
                    title = title,
                    type = type,
                    amountMinor = amountMinor,
                    categoryId = categoryId,
                    contactId = contactId,
                    paymentMethod = paymentMethod,
                    referenceNumber = referenceNumber,
                    description = description,
                    occurredAt = occurredAt,
                    isSummaryEntry = isSummaryEntry,
                    isDraft = isDraft
                )
            }.onSuccess {
                _statusMessage.value = if (isDraft) "پیش‌نویس ذخیره شد" else "تراکنش با موفقیت ثبت شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure {
                _errorMessage.value = it.message ?: "خطا در ثبت تراکنش"
            }
        }
    }

    fun transferMoney(
        fromAccountId: String,
        toAccountId: String,
        amountMinor: Long,
        exchangeRateStr: String,
        title: String,
        description: String,
        isOwnerWithdrawal: Boolean = false,
        isCapitalFromPersonal: Boolean = false
    ) {
        viewModelScope.launch {
            runCatching {
                accountingRepo.transferBetweenAccounts(
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    amountMinor = amountMinor,
                    exchangeRateStr = exchangeRateStr,
                    title = title,
                    description = description,
                    isOwnerWithdrawal = isOwnerWithdrawal,
                    isCapitalInjectionFromPersonal = isCapitalFromPersonal
                )
            }.onSuccess {
                _statusMessage.value = "انتقال وجه با موفقیت انجام شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure {
                _errorMessage.value = it.message ?: "خطا در انتقال وجه"
            }
        }
    }

    fun reverseTransaction(txId: String) {
        viewModelScope.launch {
            runCatching { accountingRepo.reverseTransaction(txId) }
                .onSuccess {
                    _statusMessage.value = "تراکنش با ثبت سند برگشتی اصلاح شد"
                    HamedNoteWidgetProvider.triggerRefresh(app)
                }
                .onFailure { _errorMessage.value = it.message }
        }
    }

    fun deleteDraft(txId: String) {
        viewModelScope.launch {
            accountingRepo.deleteDraftTransaction(txId)
            _statusMessage.value = "پیش‌نویس حذف شد"
        }
    }

    fun createAccount(
        spaceId: String,
        name: String,
        type: AccountType,
        currency: String,
        openingBalanceMinor: Long,
        description: String
    ) {
        viewModelScope.launch {
            runCatching {
                accountingRepo.createAccount(spaceId, name, type, currency, openingBalanceMinor, description)
            }.onSuccess {
                _statusMessage.value = "حساب جدید ایجاد شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun reconcileAccount(accountId: String, actualBalanceMinor: Long, reason: String) {
        viewModelScope.launch {
            accountingRepo.reconcileAccountBalance(accountId, actualBalanceMinor, reason)
            _statusMessage.value = "تعدیل موجودی ثبت شد"
            HamedNoteWidgetProvider.triggerRefresh(app)
        }
    }

    fun archiveAccount(accountId: String, archived: Boolean) {
        viewModelScope.launch {
            accountingRepo.setAccountArchived(accountId, archived)
        }
    }

    fun saveCategory(name: String, spaceId: String, kind: CategoryKind) {
        viewModelScope.launch {
            accountingRepo.saveCategory(
                CategoryEntity(
                    id = UUID.randomUUID().toString(),
                    spaceId = spaceId,
                    name = name.trim(),
                    kind = kind.name
                )
            )
            _statusMessage.value = "دسته‌بندی ذخیره شد"
        }
    }

    fun saveContact(contact: ContactEntity) {
        viewModelScope.launch {
            accountingRepo.saveContact(contact)
            _statusMessage.value = "شخص ذخیره شد"
        }
    }

    fun registerDebt(
        spaceId: String,
        contactId: String?,
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        currency: String,
        accountId: String?,
        affectCash: Boolean,
        dueAt: Long?,
        installmentCount: Int,
        description: String
    ) {
        viewModelScope.launch {
            runCatching {
                val id = accountingRepo.registerDebtOrReceivable(
                    spaceId, contactId, personName, direction, amountMinor, currency,
                    accountId, affectCash, System.currentTimeMillis(), dueAt, installmentCount, description
                )
                if (dueAt != null && dueAt > System.currentTimeMillis()) {
                    OfflineNotificationManager.scheduleReminder(
                        app, "DEBT", id, dueAt, "سررسید $personName",
                        "یادآور پرداخت یا دریافت بدهی/طلب"
                    )
                }
            }.onSuccess {
                _statusMessage.value = "بدهی/طلب ثبت شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun repayDebt(debtId: String, accountId: String, principalMinor: Long, interestMinor: Long, note: String) {
        viewModelScope.launch {
            runCatching {
                accountingRepo.recordDebtRepayment(debtId, accountId, principalMinor, interestMinor, System.currentTimeMillis(), note)
            }.onSuccess {
                _statusMessage.value = "پرداخت با موفقیت ثبت شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun saveBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            accountingRepo.saveBudget(budget)
            _statusMessage.value = "بودجه ذخیره شد"
        }
    }

    fun saveSavingsGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            accountingRepo.saveSavingsGoal(goal)
            _statusMessage.value = "هدف پس‌انداز ذخیره شد"
        }
    }

    fun contributeToGoal(goalId: String, fromAccountId: String, amountMinor: Long, note: String) {
        viewModelScope.launch {
            runCatching {
                accountingRepo.contributeToSavingsGoal(goalId, fromAccountId, amountMinor, note)
            }.onSuccess {
                _statusMessage.value = "مبلغ به هدف پس‌انداز منتقل شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun saveRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch {
            accountingRepo.saveRecurringRule(rule)
            _statusMessage.value = "قانون تکرار ذخیره شد"
        }
    }

    fun saveDailyClosing(spaceId: String, dateMillis: Long, actualCountedMinor: Long, note: String) {
        viewModelScope.launch {
            runCatching {
                accountingRepo.saveDailyClosing(spaceId, dateMillis, actualCountedMinor, note)
            }.onSuccess {
                _statusMessage.value = "بستن حساب روزانه ذخیره شد"
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    // Optional Business Modules
    fun saveInventoryItem(item: InventoryItemEntity) {
        viewModelScope.launch { accountingRepo.saveInventoryItem(item) }
    }

    fun saveBusinessAsset(asset: BusinessAssetEntity) {
        viewModelScope.launch { accountingRepo.saveBusinessAsset(asset) }
    }

    fun saveInvoice(invoice: InvoiceEntity) {
        viewModelScope.launch { accountingRepo.saveInvoice(invoice) }
    }

    // Attachments (Zero-permission Photo Picker / SAF copy into private app storage)
    suspend fun copyUriToPrivateAttachments(
        uri: Uri,
        ownerType: String,
        ownerId: String,
        displayName: String,
        mimeType: String
    ): AttachmentEntity = withContext(Dispatchers.IO) {
        val dir = backupManager.getAttachmentsDir()
        val id = UUID.randomUUID().toString()
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "file" }
        val dest = File(dir, "${id}_$safeName")
        app.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("خطا در خواندن فایل انتخاب‌شده")

        val entity = AttachmentEntity(
            id = id,
            ownerType = ownerType,
            ownerId = ownerId,
            fileName = safeName,
            mimeType = mimeType,
            localPath = dest.absolutePath,
            sizeBytes = dest.length()
        )
        productivityRepo.saveAttachment(entity)
        entity
    }

    // Import device contacts (only called after explicit READ_CONTACTS grant)
    fun importDeviceContacts(contentResolver: ContentResolver) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val existingNames = uiState.value.contacts.map { PersianFormatter.normalizeForSearch(it.name) }.toSet()
                var imported = 0
                val cursor = contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null, null, null
                )
                cursor?.use { c ->
                    val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val phoneIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (c.moveToNext()) {
                        val name = c.getString(nameIdx)?.trim().orEmpty()
                        val phone = c.getString(phoneIdx)?.trim().orEmpty()
                        if (name.isNotBlank() && !existingNames.contains(PersianFormatter.normalizeForSearch(name))) {
                            accountingRepo.saveContact(
                                ContactEntity(
                                    id = UUID.randomUUID().toString(),
                                    name = name,
                                    phone = phone,
                                    role = ContactRole.FRIEND.name
                                )
                            )
                            imported++
                        }
                    }
                }
                _statusMessage.value = "$imported مخاطب جدید وارد شد"
            }.onFailure {
                _errorMessage.value = "خطا در خواندن مخاطبین دستگاه"
            }
        }
    }

    // Backup & Export
    fun createBackup(password: String?, targetUri: Uri? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                backupManager.createFullBackup(
                    password = password,
                    targetUri = targetUri,
                    retentionCount = uiState.value.prefs.backupRetentionCount
                )
            }.onSuccess {
                _statusMessage.value = "پشتیبان کامل ساخته شد: ${it.fileName}"
            }.onFailure {
                _errorMessage.value = it.message ?: "خطا در ایجاد پشتیبان"
            }
            _isBusy.value = false
        }
    }

    suspend fun inspectBackupUri(uri: Uri, password: String?): BackupPreview {
        val bytes = withContext(Dispatchers.IO) {
            app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("فایل قابل خواندن نیست")
        }
        return backupManager.inspectBackup(bytes, password)
    }

    fun restoreFromUri(uri: Uri, password: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("فایل قابل خواندن نیست")
                }
                backupManager.restoreFullBackup(bytes, password, createSafetyBackupFirst = true)
            }.onSuccess {
                _statusMessage.value = "بازیابی کامل اطلاعات با موفقیت انجام شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure {
                _errorMessage.value = it.message ?: "خطا در بازیابی اطلاعات"
            }
            _isBusy.value = false
        }
    }

    fun restoreFromLocalBackupFile(filePath: String, password: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val bytes = withContext(Dispatchers.IO) { File(filePath).readBytes() }
                backupManager.restoreFullBackup(bytes, password, createSafetyBackupFirst = true)
            }.onSuccess {
                _statusMessage.value = "بازیابی اطلاعات انجام شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure {
                _errorMessage.value = it.message ?: "خطا در بازیابی اطلاعات"
            }
            _isBusy.value = false
        }
    }

    fun runIntegrityCheck() {
        viewModelScope.launch {
            _isBusy.value = true
            _integrityReport.value = accountingRepo.runIntegrityCheck()
            _isBusy.value = false
        }
    }

    fun resetAllApplicationData() {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                withContext(Dispatchers.IO) {
                    container.database.clearAllTables()
                }
                settingsStore.clearAll()
                _isLocked.value = false
                _statusMessage.value = "برنامه به حالت اولیه بازنشانی شد"
            }.onFailure {
                _errorMessage.value = it.message
            }
            _isBusy.value = false
        }
    }

    fun toggleHideAmounts() {
        viewModelScope.launch {
            val current = uiState.value.prefs.hideFinancialAmounts
            settingsStore.toggleHideAmounts(!current)
            HamedNoteWidgetProvider.triggerRefresh(app)
        }
    }

    fun previewCsvImport(csvText: String): List<ImportPreviewRow> {
        return exportManager.parseCsvForImport(csvText, uiState.value.transactions)
    }

    fun commitCsvImport(rows: List<ImportPreviewRow>, spaceId: String, accountId: String, skipDuplicates: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                exportManager.commitImportRows(rows, spaceId, accountId, skipDuplicates)
            }.onSuccess { count ->
                _statusMessage.value = "$count تراکنش با موفقیت وارد شد"
                HamedNoteWidgetProvider.triggerRefresh(app)
            }.onFailure {
                _errorMessage.value = it.message
            }
            _isBusy.value = false
        }
    }

    private data class FinanceBundle1(
        val spaces: List<FinancialSpaceEntity>,
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val txs: List<TransactionEntity>,
        val drafts: List<TransactionEntity>
    )

    private data class FinanceBundle2(
        val contacts: List<ContactEntity>,
        val debts: List<DebtEntity>,
        val budgets: List<BudgetEntity>,
        val goals: List<SavingsGoalEntity>,
        val rules: List<RecurringRuleEntity>
    )

    private data class FinanceBundle3(
        val closings: List<DailyClosingEntity>,
        val logs: List<AuditLogEntity>,
        val inventory: List<InventoryItemEntity>,
        val assets: List<BusinessAssetEntity>,
        val invoices: List<InvoiceEntity>
    )

    private data class ProdBundle(
        val folders: List<NoteFolderEntity>,
        val notes: List<NoteEntity>,
        val trashedNotes: List<NoteEntity>,
        val tasks: List<TaskEntity>,
        val trashedTasks: List<TaskEntity>,
        val history: List<TaskCompletionHistoryEntity>
    )

    private data class MetaBundle(
        val prefs: UserPreferences,
        val backups: List<BackupMetadataEntity>,
        val isLocked: Boolean,
        val status: String?,
        val error: String?,
        val integrity: IntegrityReport?,
        val busy: Boolean
    )
}
