package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.local.HamedNoteDatabase
import com.example.data.local.entity.*
import com.example.domain.model.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class IntegrityReport(
    val isHealthy: Boolean,
    val sqliteCheckOk: Boolean,
    val accountBalanceMismatches: Int,
    val unbalancedLedgerTransactions: Int,
    val detailsFa: List<String>
)

class AccountingRepository(private val db: HamedNoteDatabase) {

    private val dao = db.financeDao()

    val spaces: Flow<List<FinancialSpaceEntity>> = dao.observeSpaces()
    val accounts: Flow<List<AccountEntity>> = dao.observeAllAccounts()
    val categories: Flow<List<CategoryEntity>> = dao.observeAllCategories()
    val postedTransactions: Flow<List<TransactionEntity>> = dao.observePostedTransactions()
    val draftTransactions: Flow<List<TransactionEntity>> = dao.observeDraftTransactions()
    val contacts: Flow<List<ContactEntity>> = dao.observeContacts()
    val debts: Flow<List<DebtEntity>> = dao.observeDebts()
    val budgets: Flow<List<BudgetEntity>> = dao.observeBudgets()
    val savingsGoals: Flow<List<SavingsGoalEntity>> = dao.observeSavingsGoals()
    val recurringRules: Flow<List<RecurringRuleEntity>> = dao.observeRecurringRules()
    val dailyClosings: Flow<List<DailyClosingEntity>> = dao.observeDailyClosings()
    val auditLogs: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
    val inventoryItems: Flow<List<InventoryItemEntity>> = dao.observeInventory()
    val businessAssets: Flow<List<BusinessAssetEntity>> = dao.observeBusinessAssets()
    val invoices: Flow<List<InvoiceEntity>> = dao.observeInvoices()

    fun observeGoalContributions(goalId: String): Flow<List<SavingsContributionEntity>> =
        dao.observeGoalContributions(goalId)

    fun observeDebtRepayments(debtId: String): Flow<List<DebtRepaymentEntity>> =
        dao.observeDebtRepayments(debtId)

    suspend fun ensureDefaultSpacesAndCategories(
        defaultCurrency: String = "AFN",
        personalCashOpeningMinor: Long = 0L,
        businessCashOpeningMinor: Long = 0L,
        bankAccountName: String? = null,
        bankAccountOpeningMinor: Long = 0L
    ) {
        db.withTransaction {
            val existingSpaces = dao.getAllSpacesOnce()
            if (existingSpaces.isEmpty()) {
                dao.insertSpace(
                    FinancialSpaceEntity(
                        id = "space_personal",
                        name = "حساب‌های شخصی",
                        spaceType = SpaceType.PERSONAL.name,
                        isDefault = true
                    )
                )
                dao.insertSpace(
                    FinancialSpaceEntity(
                        id = "space_business",
                        name = "حساب‌های مغازه",
                        spaceType = SpaceType.BUSINESS.name,
                        businessType = "فروشگاه / خدمات",
                        isDefault = true
                    )
                )
            }

            if (dao.getAllAccountsOnce().isEmpty()) {
                createAccountInternal(
                    id = "acc_personal_cash",
                    spaceId = "space_personal",
                    name = "پول نقد شخصی",
                    type = AccountType.PERSONAL_CASH,
                    currency = defaultCurrency,
                    openingBalanceMinor = personalCashOpeningMinor,
                    iconName = "Wallet",
                    colorHex = 0xFF156B45
                )
                createAccountInternal(
                    id = "acc_business_cash",
                    spaceId = "space_business",
                    name = "صندوق مغازه",
                    type = AccountType.BUSINESS_CASH,
                    currency = defaultCurrency,
                    openingBalanceMinor = businessCashOpeningMinor,
                    iconName = "Storefront",
                    colorHex = 0xFF0B4E61
                )
                createAccountInternal(
                    id = "acc_personal_savings",
                    spaceId = "space_personal",
                    name = "صندوق پس‌انداز",
                    type = AccountType.SAVINGS,
                    currency = defaultCurrency,
                    openingBalanceMinor = 0L,
                    iconName = "Savings",
                    colorHex = 0xFF1D4E89
                )
                if (!bankAccountName.isNullOrBlank()) {
                    createAccountInternal(
                        id = UUID.randomUUID().toString(),
                        spaceId = "space_personal",
                        name = bankAccountName.trim(),
                        type = AccountType.BANK,
                        currency = defaultCurrency,
                        openingBalanceMinor = bankAccountOpeningMinor,
                        iconName = "AccountBalance",
                        colorHex = 0xFF2D6A4F
                    )
                }
            }

            if (dao.getAllCategoriesOnce().isEmpty()) {
                seedDefaultCategories()
            }
        }
    }

    private suspend fun seedDefaultCategories() {
        val personalExpenses = listOf(
            "cat_p_food" to "مواد غذایی",
            "cat_p_home" to "خرید خانه",
            "cat_p_rent" to "کرایه خانه",
            "cat_p_utilities" to "آب و برق",
            "cat_p_internet" to "اینترنت",
            "cat_p_mobile" to "موبایل",
            "cat_p_transport" to "حمل‌ونقل",
            "cat_p_fuel" to "سوخت",
            "cat_p_clothes" to "لباس",
            "cat_p_health" to "درمان و دارو",
            "cat_p_edu" to "آموزش",
            "cat_p_fun" to "تفریح و سرگرمی",
            "cat_p_party" to "مهمانی",
            "cat_p_family" to "کمک به خانواده",
            "cat_p_gifts" to "هدایا",
            "cat_p_misc" to "هزینه‌های متفرقه"
        )
        personalExpenses.forEach { (id, name) ->
            dao.insertCategory(
                CategoryEntity(
                    id = id,
                    spaceId = "space_personal",
                    name = name,
                    kind = CategoryKind.EXPENSE.name,
                    colorHex = 0xFFC62828,
                    isDefault = true
                )
            )
        }

        val personalIncomes = listOf(
            "cat_pi_salary" to "معاش",
            "cat_pi_freelance" to "درآمد آزاد",
            "cat_pi_draw" to "برداشت از مغازه",
            "cat_pi_gift" to "هدیه",
            "cat_pi_extra" to "درآمد اضافی",
            "cat_pi_other" to "سایر منابع درآمد"
        )
        personalIncomes.forEach { (id, name) ->
            dao.insertCategory(
                CategoryEntity(
                    id = id,
                    spaceId = "space_personal",
                    name = name,
                    kind = CategoryKind.INCOME.name,
                    colorHex = 0xFF1B7A43,
                    isDefault = true
                )
            )
        }

        val businessIncomes = listOf(
            "cat_bi_sales" to "فروش روزانه",
            "cat_bi_service" to "درآمد خدمات",
            "cat_bi_print" to "درآمد چاپ و فوتوکاپی",
            "cat_bi_photo" to "درآمد عکاسی",
            "cat_bi_netcafe" to "درآمد کافی‌نت",
            "cat_bi_other" to "سایر درآمدهای مغازه"
        )
        businessIncomes.forEach { (id, name) ->
            dao.insertCategory(
                CategoryEntity(
                    id = id,
                    spaceId = "space_business",
                    name = name,
                    kind = CategoryKind.INCOME.name,
                    colorHex = 0xFF0B4E61,
                    isDefault = true
                )
            )
        }

        val businessExpenses = listOf(
            "cat_be_ink" to "خرید رنگ پرینتر",
            "cat_be_toner" to "خرید تونر",
            "cat_be_paper" to "خرید کاغذ",
            "cat_be_photo" to "خرید لوازم عکاسی",
            "cat_be_consumables" to "خرید لوازم مصرفی",
            "cat_be_rent" to "کرایه مغازه",
            "cat_be_electric" to "پول برق",
            "cat_be_internet" to "پول اینترنت",
            "cat_be_staff" to "معاش کارکنان",
            "cat_be_repair" to "تعمیرات وسایل",
            "cat_be_equip" to "خرید تجهیزات",
            "cat_be_ads" to "تبلیغات",
            "cat_be_transport" to "حمل‌ونقل",
            "cat_be_tax" to "مالیات و عوارض",
            "cat_be_other" to "سایر هزینه‌ها"
        )
        businessExpenses.forEach { (id, name) ->
            dao.insertCategory(
                CategoryEntity(
                    id = id,
                    spaceId = "space_business",
                    name = name,
                    kind = CategoryKind.EXPENSE.name,
                    colorHex = 0xFFD84315,
                    isDefault = true
                )
            )
        }
    }

    suspend fun createAccount(
        spaceId: String,
        name: String,
        type: AccountType,
        currency: String,
        openingBalanceMinor: Long,
        description: String = "",
        colorHex: Long = 0xFF0B4E61
    ): String {
        val id = UUID.randomUUID().toString()
        db.withTransaction {
            createAccountInternal(
                id = id,
                spaceId = spaceId,
                name = name.trim(),
                type = type,
                currency = currency,
                openingBalanceMinor = openingBalanceMinor,
                description = description,
                colorHex = colorHex
            )
        }
        return id
    }

    private suspend fun createAccountInternal(
        id: String,
        spaceId: String,
        name: String,
        type: AccountType,
        currency: String,
        openingBalanceMinor: Long,
        iconName: String = "AccountBalanceWallet",
        colorHex: Long = 0xFF0B4E61,
        description: String = ""
    ) {
        val now = System.currentTimeMillis()
        val account = AccountEntity(
            id = id,
            spaceId = spaceId,
            name = name,
            type = type.name,
            currency = currency,
            openingBalanceMinor = openingBalanceMinor,
            currentBalanceMinor = openingBalanceMinor,
            iconName = iconName,
            colorHex = colorHex,
            description = description,
            createdAt = now,
            updatedAt = now
        )
        dao.insertAccount(account)

        if (openingBalanceMinor != 0L) {
            val txId = UUID.randomUUID().toString()
            val tx = TransactionEntity(
                id = txId,
                spaceId = spaceId,
                accountId = id,
                title = "موجودی اولیه - $name",
                type = TransactionType.OPENING_BALANCE.name,
                amountMinor = kotlin.math.abs(openingBalanceMinor),
                currency = currency,
                occurredAt = now,
                createdAt = now,
                updatedAt = now
            )
            dao.insertTransaction(tx)
            dao.insertLedgerEntries(
                listOf(
                    LedgerEntryEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = txId,
                        spaceId = spaceId,
                        accountKey = "ASSET:$id",
                        ledgerNature = LedgerNature.ASSET.name,
                        debitMinor = if (openingBalanceMinor > 0) openingBalanceMinor else 0L,
                        creditMinor = if (openingBalanceMinor < 0) -openingBalanceMinor else 0L,
                        currency = currency,
                        occurredAt = now
                    ),
                    LedgerEntryEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = txId,
                        spaceId = spaceId,
                        accountKey = "EQUITY:OPENING_BALANCE",
                        ledgerNature = LedgerNature.EQUITY.name,
                        debitMinor = if (openingBalanceMinor < 0) -openingBalanceMinor else 0L,
                        creditMinor = if (openingBalanceMinor > 0) openingBalanceMinor else 0L,
                        currency = currency,
                        occurredAt = now
                    )
                )
            )
        }
    }

    suspend fun recordStandardTransaction(
        spaceId: String,
        accountId: String,
        title: String,
        type: TransactionType,
        amountMinor: Long,
        categoryId: String? = null,
        subcategoryId: String? = null,
        contactId: String? = null,
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        referenceNumber: String = "",
        description: String = "",
        receiptPath: String = "",
        tagsCsv: String = "",
        occurredAt: Long = System.currentTimeMillis(),
        isSummaryEntry: Boolean = false,
        isDraft: Boolean = false
    ): String {
        require(amountMinor > 0L) { "مبلغ باید بزرگ‌تر از صفر باشد" }
        val txId = UUID.randomUUID().toString()

        db.withTransaction {
            val account = dao.getAccountById(accountId)
                ?: throw IllegalArgumentException("حساب انتخاب‌شده یافت نشد")

            val now = System.currentTimeMillis()
            val tx = TransactionEntity(
                id = txId,
                spaceId = spaceId,
                accountId = accountId,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                contactId = contactId,
                title = title.trim(),
                type = type.name,
                amountMinor = amountMinor,
                currency = account.currency,
                paymentMethod = paymentMethod.name,
                referenceNumber = referenceNumber.trim(),
                description = description.trim(),
                receiptPath = receiptPath,
                tagsCsv = tagsCsv,
                occurredAt = occurredAt,
                isSummaryEntry = isSummaryEntry,
                isDraft = isDraft,
                createdAt = now,
                updatedAt = now
            )
            dao.insertTransaction(tx)

            if (!isDraft) {
                val delta = amountMinor * type.cashImpactSign()
                dao.adjustAccountBalance(accountId, delta, now)
                dao.insertLedgerEntries(buildLedgerForStandardTx(tx))
            }
        }
        return txId
    }

    /**
     * Atomic internal transfer between any two accounts (same space or cross-space).
     * Never inflates operating income or expenses.
     */
    suspend fun transferBetweenAccounts(
        fromAccountId: String,
        toAccountId: String,
        amountMinor: Long,
        exchangeRateStr: String = "1",
        title: String = "انتقال وجه",
        description: String = "",
        occurredAt: Long = System.currentTimeMillis(),
        isOwnerWithdrawal: Boolean = false,
        isCapitalInjectionFromPersonal: Boolean = false
    ): Pair<String, String> {
        require(fromAccountId != toAccountId) { "حساب مبدأ و مقصد نمی‌توانند یکسان باشند" }
        require(amountMinor > 0L) { "مبلغ انتقال باید بزرگ‌تر از صفر باشد" }

        val outTxId = UUID.randomUUID().toString()
        val inTxId = UUID.randomUUID().toString()

        db.withTransaction {
            val fromAcc = dao.getAccountById(fromAccountId)
                ?: throw IllegalArgumentException("حساب مبدأ یافت نشد")
            val toAcc = dao.getAccountById(toAccountId)
                ?: throw IllegalArgumentException("حساب مقصد یافت نشد")

            val targetAmountMinor = if (fromAcc.currency == toAcc.currency) {
                amountMinor
            } else {
                PersianFormatter.convertCrossCurrency(amountMinor, exchangeRateStr)
                    ?: throw IllegalArgumentException("نرخ تبدیل ارز معتبر نیست")
            }

            val outType = when {
                isOwnerWithdrawal -> TransactionType.OWNER_WITHDRAWAL
                else -> TransactionType.TRANSFER_OUT
            }
            val inType = when {
                isCapitalInjectionFromPersonal -> TransactionType.CAPITAL_CONTRIBUTION
                else -> TransactionType.TRANSFER_IN
            }

            val now = System.currentTimeMillis()
            val outTx = TransactionEntity(
                id = outTxId,
                spaceId = fromAcc.spaceId,
                accountId = fromAcc.id,
                relatedAccountId = toAcc.id,
                linkedTransactionId = inTxId,
                title = title,
                type = outType.name,
                amountMinor = amountMinor,
                currency = fromAcc.currency,
                exchangeRateStr = exchangeRateStr,
                description = description,
                occurredAt = occurredAt,
                createdAt = now,
                updatedAt = now
            )
            val inTx = TransactionEntity(
                id = inTxId,
                spaceId = toAcc.spaceId,
                accountId = toAcc.id,
                relatedAccountId = fromAcc.id,
                linkedTransactionId = outTxId,
                title = title,
                type = inType.name,
                amountMinor = targetAmountMinor,
                currency = toAcc.currency,
                exchangeRateStr = exchangeRateStr,
                description = description,
                occurredAt = occurredAt,
                createdAt = now,
                updatedAt = now
            )

            dao.insertTransaction(outTx)
            dao.insertTransaction(inTx)
            dao.adjustAccountBalance(fromAcc.id, -amountMinor, now)
            dao.adjustAccountBalance(toAcc.id, +targetAmountMinor, now)

            dao.insertLedgerEntries(
                listOf(
                    LedgerEntryEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = outTxId,
                        spaceId = fromAcc.spaceId,
                        accountKey = if (isOwnerWithdrawal) "EQUITY:OWNER_DRAW" else "ASSET:${toAcc.id}",
                        ledgerNature = if (isOwnerWithdrawal) LedgerNature.EQUITY.name else LedgerNature.ASSET.name,
                        debitMinor = amountMinor,
                        creditMinor = 0L,
                        currency = fromAcc.currency,
                        occurredAt = occurredAt
                    ),
                    LedgerEntryEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = outTxId,
                        spaceId = fromAcc.spaceId,
                        accountKey = "ASSET:${fromAcc.id}",
                        ledgerNature = LedgerNature.ASSET.name,
                        debitMinor = 0L,
                        creditMinor = amountMinor,
                        currency = fromAcc.currency,
                        occurredAt = occurredAt
                    ),
                    LedgerEntryEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = inTxId,
                        spaceId = toAcc.spaceId,
                        accountKey = "ASSET:${toAcc.id}",
                        ledgerNature = LedgerNature.ASSET.name,
                        debitMinor = targetAmountMinor,
                        creditMinor = 0L,
                        currency = toAcc.currency,
                        occurredAt = occurredAt
                    ),
                    LedgerEntryEntity(
                        id = UUID.randomUUID().toString(),
                        transactionId = inTxId,
                        spaceId = toAcc.spaceId,
                        accountKey = if (isCapitalInjectionFromPersonal) "EQUITY:CAPITAL" else "ASSET:${fromAcc.id}",
                        ledgerNature = if (isCapitalInjectionFromPersonal) LedgerNature.EQUITY.name else LedgerNature.ASSET.name,
                        debitMinor = 0L,
                        creditMinor = targetAmountMinor,
                        currency = toAcc.currency,
                        occurredAt = occurredAt
                    )
                )
            )
        }
        return outTxId to inTxId
    }

    /**
     * Reconcile account balance via a documented BALANCE_ADJUSTMENT transaction.
     */
    suspend fun reconcileAccountBalance(
        accountId: String,
        actualBalanceMinor: Long,
        reason: String
    ) {
        db.withTransaction {
            val acc = dao.getAccountById(accountId) ?: return@withTransaction
            val diff = actualBalanceMinor - acc.currentBalanceMinor
            if (diff == 0L) return@withTransaction
            val now = System.currentTimeMillis()
            val txId = UUID.randomUUID().toString()
            val tx = TransactionEntity(
                id = txId,
                spaceId = acc.spaceId,
                accountId = acc.id,
                title = "تعدیل موجودی: $reason",
                type = TransactionType.BALANCE_ADJUSTMENT.name,
                amountMinor = diff, // signed adjustment
                currency = acc.currency,
                description = reason,
                occurredAt = now,
                createdAt = now,
                updatedAt = now
            )
            dao.insertTransaction(tx)
            dao.adjustAccountBalance(acc.id, diff, now)
            dao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    entityType = "ACCOUNT",
                    entityId = acc.id,
                    action = "RECONCILE",
                    summary = "تعدیل موجودی حساب ${acc.name} به مبلغ $actualBalanceMinor",
                    createdAt = now
                )
            )
        }
    }

    /**
     * Safely reverses a posted transaction and any linked pair without deleting financial history.
     */
    suspend fun reverseTransaction(txId: String, reason: String = "اصلاح و برگشت سند") {
        db.withTransaction {
            val allRelated = dao.getLinkedTransactions(txId)
            val now = System.currentTimeMillis()
            for (orig in allRelated) {
                if (orig.isReversed || orig.isDraft) continue
                val origType = runCatching { TransactionType.valueOf(orig.type) }.getOrNull() ?: continue
                val origImpact = orig.amountMinor * origType.cashImpactSign()
                val reversalDelta = -origImpact

                val reversalId = UUID.randomUUID().toString()
                val reversalTx = orig.copy(
                    id = reversalId,
                    title = "برگشت: ${orig.title}",
                    type = TransactionType.BALANCE_ADJUSTMENT.name,
                    amountMinor = reversalDelta,
                    description = reason,
                    linkedTransactionId = orig.id,
                    isReversed = false,
                    reversedByTxId = null,
                    occurredAt = now,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertTransaction(reversalTx)
                dao.updateTransaction(orig.copy(isReversed = true, reversedByTxId = reversalId, updatedAt = now))
                dao.adjustAccountBalance(orig.accountId, reversalDelta, now)
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        entityType = "TRANSACTION",
                        entityId = orig.id,
                        action = "REVERSE",
                        summary = "برگشت سند مالی: ${orig.title}",
                        createdAt = now
                    )
                )
            }
        }
    }

    /**
     * Creates a Debt or Receivable. If affectCashAccount == true, updates cash balance as DEBT_BORROWED or RECEIVABLE_LENT
     * without counting it as earned income or consumption expense.
     */
    suspend fun registerDebtOrReceivable(
        spaceId: String,
        contactId: String?,
        personName: String,
        direction: DebtDirection,
        amountMinor: Long,
        currency: String,
        accountId: String?,
        affectCashAccount: Boolean,
        registeredAt: Long = System.currentTimeMillis(),
        dueAt: Long? = null,
        installmentCount: Int = 1,
        description: String = ""
    ): String {
        require(amountMinor > 0L) { "مبلغ بدهی/طلب باید بزرگ‌تر از صفر باشد" }
        val debtId = UUID.randomUUID().toString()
        db.withTransaction {
            val now = System.currentTimeMillis()
            val status = if (dueAt != null && dueAt < now) DebtStatus.OVERDUE.name else DebtStatus.UNPAID.name
            val debt = DebtEntity(
                id = debtId,
                spaceId = spaceId,
                contactId = contactId,
                personName = personName.trim(),
                direction = direction.name,
                originalAmountMinor = amountMinor,
                paidAmountMinor = 0L,
                currency = currency,
                accountId = accountId,
                registeredAt = registeredAt,
                dueAt = dueAt,
                installmentCount = installmentCount.coerceAtLeast(1),
                description = description.trim(),
                status = status,
                createdAt = now,
                updatedAt = now
            )
            dao.insertDebt(debt)

            if (affectCashAccount && !accountId.isNullOrBlank()) {
                val txType = if (direction == DebtDirection.DEBT_OWED_BY_ME) {
                    TransactionType.DEBT_BORROWED
                } else {
                    TransactionType.RECEIVABLE_LENT
                }
                val txId = UUID.randomUUID().toString()
                val tx = TransactionEntity(
                    id = txId,
                    spaceId = spaceId,
                    accountId = accountId,
                    contactId = contactId,
                    debtId = debtId,
                    title = if (direction == DebtDirection.DEBT_OWED_BY_ME) "دریافت قرض از $personName" else "پرداخت قرض/نسیه به $personName",
                    type = txType.name,
                    amountMinor = amountMinor,
                    currency = currency,
                    description = description,
                    occurredAt = registeredAt,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertTransaction(tx)
                dao.adjustAccountBalance(accountId, amountMinor * txType.cashImpactSign(), now)
                dao.insertLedgerEntries(buildLedgerForStandardTx(tx))
            }
        }
        return debtId
    }

    /**
     * Pays/collects partial or full debt principal (plus optional interest expense) atomically.
     * Never duplicates revenue or operating expenses for principal settlement.
     */
    suspend fun recordDebtRepayment(
        debtId: String,
        accountId: String,
        principalMinor: Long,
        interestMinor: Long = 0L,
        paidAt: Long = System.currentTimeMillis(),
        note: String = ""
    ) {
        require(principalMinor > 0L) { "مبلغ پرداختی باید بزرگ‌تر از صفر باشد" }
        db.withTransaction {
            val debt = dao.getDebtById(debtId) ?: throw IllegalArgumentException("رکورد بدهی یافت نشد")
            val remaining = debt.originalAmountMinor - debt.paidAmountMinor
            require(principalMinor <= remaining) { "مبلغ پرداختی از باقی‌مانده بدهی بیشتر است" }
            val account = dao.getAccountById(accountId) ?: throw IllegalArgumentException("حساب یافت نشد")

            val direction = DebtDirection.valueOf(debt.direction)
            val txType = if (direction == DebtDirection.DEBT_OWED_BY_ME) {
                TransactionType.DEBT_REPAYMENT
            } else {
                TransactionType.RECEIVABLE_COLLECTION
            }

            val now = System.currentTimeMillis()
            val txId = UUID.randomUUID().toString()
            val tx = TransactionEntity(
                id = txId,
                spaceId = debt.spaceId,
                accountId = account.id,
                contactId = debt.contactId,
                debtId = debt.id,
                title = if (direction == DebtDirection.DEBT_OWED_BY_ME) {
                    "پرداخت بدهی به ${debt.personName}"
                } else {
                    "دریافت طلب از ${debt.personName}"
                },
                type = txType.name,
                amountMinor = principalMinor,
                currency = account.currency,
                description = note,
                occurredAt = paidAt,
                createdAt = now,
                updatedAt = now
            )
            dao.insertTransaction(tx)
            dao.adjustAccountBalance(account.id, principalMinor * txType.cashImpactSign(), now)
            dao.insertLedgerEntries(buildLedgerForStandardTx(tx))

            if (interestMinor > 0L) {
                val intTxId = UUID.randomUUID().toString()
                val intTx = TransactionEntity(
                    id = intTxId,
                    spaceId = debt.spaceId,
                    accountId = account.id,
                    contactId = debt.contactId,
                    debtId = debt.id,
                    title = "سود / کارمزد بدهی - ${debt.personName}",
                    type = TransactionType.DEBT_INTEREST_EXPENSE.name,
                    amountMinor = interestMinor,
                    currency = account.currency,
                    description = note,
                    occurredAt = paidAt,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertTransaction(intTx)
                dao.adjustAccountBalance(account.id, -interestMinor, now)
                dao.insertLedgerEntries(buildLedgerForStandardTx(intTx))
            }

            val newPaid = debt.paidAmountMinor + principalMinor
            val newStatus = when {
                newPaid >= debt.originalAmountMinor -> DebtStatus.SETTLED.name
                debt.dueAt != null && debt.dueAt < now -> DebtStatus.OVERDUE.name
                else -> DebtStatus.PARTIAL.name
            }
            dao.updateDebt(debt.copy(paidAmountMinor = newPaid, status = newStatus, updatedAt = now))
            dao.insertDebtRepayment(
                DebtRepaymentEntity(
                    id = UUID.randomUUID().toString(),
                    debtId = debt.id,
                    accountId = account.id,
                    transactionId = txId,
                    amountMinor = principalMinor + interestMinor,
                    principalMinor = principalMinor,
                    interestMinor = interestMinor,
                    paidAt = paidAt,
                    note = note
                )
            )
        }
    }

    /**
     * Contribute to a savings goal by transferring from a source account to the goal's linked savings account.
     * Recorded as an allocation/transfer, not an artificial expense.
     */
    suspend fun contributeToSavingsGoal(
        goalId: String,
        fromAccountId: String,
        amountMinor: Long,
        note: String = ""
    ) {
        require(amountMinor > 0L) { "مبلغ پس‌انداز باید بزرگ‌تر از صفر باشد" }
        db.withTransaction {
            val goal = dao.getSavingsGoalById(goalId) ?: throw IllegalArgumentException("هدف پس‌انداز یافت نشد")
            val now = System.currentTimeMillis()
            val txId = if (fromAccountId != goal.linkedAccountId) {
                val (outId, _) = transferBetweenAccounts(
                    fromAccountId = fromAccountId,
                    toAccountId = goal.linkedAccountId,
                    amountMinor = amountMinor,
                    title = "پس‌انداز: ${goal.name}",
                    description = note,
                    occurredAt = now
                )
                outId
            } else {
                null
            }
            dao.updateSavingsGoal(goal.copy(savedAmountMinor = goal.savedAmountMinor + amountMinor))
            dao.insertSavingsContribution(
                SavingsContributionEntity(
                    id = UUID.randomUUID().toString(),
                    goalId = goalId,
                    fromAccountId = fromAccountId,
                    toAccountId = goal.linkedAccountId,
                    transactionId = txId,
                    amountMinor = amountMinor,
                    contributedAt = now,
                    note = note
                )
            )
        }
    }

    /**
     * Saves or reopens Business Daily Closing ("بستن حساب روزانه") with full audit logging.
     */
    suspend fun saveDailyClosing(
        spaceId: String,
        dateMillis: Long,
        actualCountedCashMinor: Long,
        note: String = ""
    ): DailyClosingEntity {
        val startOfDay = SolarHijriCalendar.startOfDayMillis(dateMillis)
        val endOfDay = SolarHijriCalendar.endOfDayMillis(dateMillis)
        val epochDay = SolarHijriCalendar.epochDay(dateMillis)

        return db.withTransaction {
            val allTx = dao.getAllTransactionsOnce()
                .filter { !it.isDraft && !it.isReversed && it.spaceId == spaceId }
            val businessCashAccount = dao.getAllAccountsOnce()
                .firstOrNull { it.spaceId == spaceId && it.type == AccountType.BUSINESS_CASH.name && !it.isArchived }
                ?: dao.getAllAccountsOnce().firstOrNull { it.spaceId == spaceId && !it.isArchived }

            val dayTx = allTx.filter { it.occurredAt in startOfDay..endOfDay }
            val beforeDayTx = allTx.filter { it.occurredAt < startOfDay && it.accountId == businessCashAccount?.id }

            val openingCash = (businessCashAccount?.openingBalanceMinor ?: 0L) +
                beforeDayTx.sumOf { tx ->
                    val t = TransactionType.valueOf(tx.type)
                    if (t == TransactionType.OPENING_BALANCE) 0L else tx.amountMinor * t.cashImpactSign()
                }

            var totalSales = 0L
            var cashRevenue = 0L
            var nonCashRevenue = 0L
            var totalExpenses = 0L
            var ownerWithdrawals = 0L
            var capitalContributions = 0L
            var netTransfers = 0L

            for (tx in dayTx) {
                val t = TransactionType.valueOf(tx.type)
                when {
                    t.isOperatingIncome -> {
                        totalSales += tx.amountMinor
                        if (tx.paymentMethod == PaymentMethod.CASH.name) cashRevenue += tx.amountMinor
                        else nonCashRevenue += tx.amountMinor
                    }
                    t.isOperatingExpense -> totalExpenses += tx.amountMinor
                    t == TransactionType.OWNER_WITHDRAWAL -> ownerWithdrawals += tx.amountMinor
                    t == TransactionType.CAPITAL_CONTRIBUTION -> capitalContributions += tx.amountMinor
                    t == TransactionType.TRANSFER_IN -> netTransfers += tx.amountMinor
                    t == TransactionType.TRANSFER_OUT -> netTransfers -= tx.amountMinor
                }
            }

            val expectedCash = openingCash + cashRevenue + capitalContributions + netTransfers - totalExpenses - ownerWithdrawals
            val discrepancy = actualCountedCashMinor - expectedCash
            val operatingResult = totalSales - totalExpenses

            val existing = dao.getDailyClosingForDay(spaceId, epochDay)
            val now = System.currentTimeMillis()
            val entity = DailyClosingEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                spaceId = spaceId,
                closingDateEpochDay = epochDay,
                openingCashMinor = openingCash,
                totalSalesMinor = totalSales,
                cashRevenueMinor = cashRevenue,
                nonCashRevenueMinor = nonCashRevenue,
                totalExpensesMinor = totalExpenses,
                ownerWithdrawalsMinor = ownerWithdrawals,
                capitalContributionsMinor = capitalContributions,
                netTransfersMinor = netTransfers,
                expectedCashMinor = expectedCash,
                actualCountedCashMinor = actualCountedCashMinor,
                discrepancyMinor = discrepancy,
                operatingResultMinor = operatingResult,
                note = note,
                isReopened = existing != null,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            dao.insertDailyClosing(entity)
            if (existing != null) {
                dao.insertAuditLog(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        entityType = "DAILY_CLOSING",
                        entityId = entity.id,
                        action = "REOPEN_AND_UPDATE",
                        summary = "بازگشایی و ویرایش بستن حساب روزانه",
                        createdAt = now
                    )
                )
            }
            entity
        }
    }

    /**
     * Executes due recurring financial rules idempotently (no duplicate postings).
     */
    suspend fun processDueAutoRecurringTransactions(now: Long = System.currentTimeMillis()): Int {
        var createdCount = 0
        db.withTransaction {
            val rules = dao.getAllRecurringRulesOnce()
                .filter { it.isActive && it.kind == "TRANSACTION" && it.autoPost && it.nextDueAt <= now }
            for (rule in rules) {
                if (rule.endAt != null && rule.nextDueAt > rule.endAt) {
                    dao.updateRecurringRule(rule.copy(isActive = false))
                    continue
                }
                if (rule.lastExecutedAt != null && rule.lastExecutedAt >= rule.nextDueAt) continue

                val txType = runCatching { TransactionType.valueOf(rule.txType) }.getOrDefault(TransactionType.EXPENSE)
                val txId = UUID.randomUUID().toString()
                val account = dao.getAccountById(rule.accountId) ?: continue
                val tx = TransactionEntity(
                    id = txId,
                    spaceId = rule.spaceId,
                    accountId = rule.accountId,
                    categoryId = rule.categoryId,
                    title = "${rule.title} (تکرار خودکار)",
                    type = txType.name,
                    amountMinor = rule.amountMinor,
                    currency = account.currency,
                    occurredAt = rule.nextDueAt,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertTransaction(tx)
                dao.adjustAccountBalance(account.id, rule.amountMinor * txType.cashImpactSign(), now)
                dao.insertLedgerEntries(buildLedgerForStandardTx(tx))

                val nextDue = computeNextDue(rule.nextDueAt, rule.frequency, rule.intervalValue)
                dao.updateRecurringRule(
                    rule.copy(
                        lastExecutedAt = rule.nextDueAt,
                        nextDueAt = nextDue,
                        isActive = rule.endAt == null || nextDue <= rule.endAt
                    )
                )
                createdCount++
            }
        }
        return createdCount
    }

    private fun computeNextDue(currentDue: Long, frequency: String, intervalValue: Int): Long {
        val step = intervalValue.coerceAtLeast(1)
        return when (runCatching { RecurrenceFrequency.valueOf(frequency) }.getOrDefault(RecurrenceFrequency.MONTHLY)) {
            RecurrenceFrequency.DAILY -> SolarHijriCalendar.addDays(currentDue, step)
            RecurrenceFrequency.WEEKLY -> SolarHijriCalendar.addDays(currentDue, 7 * step)
            RecurrenceFrequency.MONTHLY -> SolarHijriCalendar.addMonths(currentDue, step, com.example.core.calendar.CalendarSystem.AFGHAN_SOLAR_HIJRI)
            RecurrenceFrequency.YEARLY -> SolarHijriCalendar.addYears(currentDue, step, com.example.core.calendar.CalendarSystem.AFGHAN_SOLAR_HIJRI)
            RecurrenceFrequency.CUSTOM_DAYS -> SolarHijriCalendar.addDays(currentDue, step)
            RecurrenceFrequency.NONE -> currentDue
        }
    }

    suspend fun saveCategory(category: CategoryEntity) = dao.insertCategory(category)
    suspend fun saveContact(contact: ContactEntity) = dao.insertContact(contact)
    suspend fun deleteContact(contact: ContactEntity) = dao.deleteContact(contact)
    suspend fun saveBudget(budget: BudgetEntity) = dao.insertBudget(budget)
    suspend fun archiveBudget(id: String) = dao.archiveBudget(id)
    suspend fun saveSavingsGoal(goal: SavingsGoalEntity) = dao.insertSavingsGoal(goal)
    suspend fun saveRecurringRule(rule: RecurringRuleEntity) = dao.insertRecurringRule(rule)
    suspend fun deleteRecurringRule(rule: RecurringRuleEntity) = dao.deleteRecurringRule(rule)
    suspend fun setAccountArchived(accountId: String, archived: Boolean) = dao.setAccountArchived(accountId, archived)
    suspend fun updateAccount(account: AccountEntity) = dao.updateAccount(account)
    suspend fun deleteDraftTransaction(txId: String) = dao.deleteDraftTransaction(txId)
    suspend fun saveInventoryItem(item: InventoryItemEntity) = dao.insertInventoryItem(item)
    suspend fun deleteInventoryItem(item: InventoryItemEntity) = dao.deleteInventoryItem(item)
    suspend fun saveBusinessAsset(asset: BusinessAssetEntity) = dao.insertBusinessAsset(asset)
    suspend fun deleteBusinessAsset(asset: BusinessAssetEntity) = dao.deleteBusinessAsset(asset)
    suspend fun saveInvoice(invoice: InvoiceEntity) = dao.insertInvoice(invoice)
    suspend fun deleteInvoice(invoice: InvoiceEntity) = dao.deleteInvoice(invoice)
    suspend fun createSpace(space: FinancialSpaceEntity) = dao.insertSpace(space)

    suspend fun runIntegrityCheck(): IntegrityReport {
        val accounts = dao.getAllAccountsOnce()
        val allTx = dao.getAllTransactionsOnce().filter { !it.isDraft }
        val ledgers = dao.getAllLedgerEntriesOnce()

        var mismatches = 0
        val details = mutableListOf<String>()

        for (acc in accounts) {
            val accTx = allTx.filter { it.accountId == acc.id }
            val computed = accTx.sumOf { tx ->
                val t = runCatching { TransactionType.valueOf(tx.type) }.getOrNull() ?: TransactionType.INCOME
                tx.amountMinor * t.cashImpactSign()
            }
            if (computed != acc.currentBalanceMinor) {
                mismatches++
                details.add("عدم تطابق موجودی حساب ${acc.name}")
            }
        }

        val ledgerByTx = ledgers.groupBy { it.transactionId }
        var unbalanced = 0
        for ((txId, entries) in ledgerByTx) {
            val debits = entries.sumOf { it.debitMinor }
            val credits = entries.sumOf { it.creditMinor }
            if (debits != credits) {
                unbalanced++
                details.add("عدم توازن دفتر کل برای سند $txId")
            }
        }

        var sqliteOk = true
        try {
            val cursor = db.openHelper.readableDatabase.query("PRAGMA integrity_check")
            cursor.use {
                if (it.moveToFirst()) {
                    sqliteOk = it.getString(0).equals("ok", ignoreCase = true)
                }
            }
        } catch (_: Exception) {
            sqliteOk = false
        }

        if (mismatches == 0 && unbalanced == 0 && sqliteOk) {
            details.add("تمام حساب‌ها، تراکنش‌ها و دفتر کل در وضعیت کاملاً سالم و متوازن قرار دارند.")
        }

        return IntegrityReport(
            isHealthy = sqliteOk && mismatches == 0 && unbalanced == 0,
            sqliteCheckOk = sqliteOk,
            accountBalanceMismatches = mismatches,
            unbalancedLedgerTransactions = unbalanced,
            detailsFa = details
        )
    }

    private fun buildLedgerForStandardTx(tx: TransactionEntity): List<LedgerEntryEntity> {
        val type = TransactionType.valueOf(tx.type)
        val assetKey = "ASSET:${tx.accountId}"
        val counterKey = when (type) {
            TransactionType.INCOME, TransactionType.DAILY_SUMMARY_INCOME -> "REVENUE:${tx.categoryId ?: "GENERAL"}"
            TransactionType.EXPENSE, TransactionType.DEBT_INTEREST_EXPENSE -> "EXPENSE:${tx.categoryId ?: "GENERAL"}"
            TransactionType.CAPITAL_CONTRIBUTION, TransactionType.CAPITAL_WITHDRAWAL -> "EQUITY:CAPITAL"
            TransactionType.OWNER_WITHDRAWAL -> "EQUITY:OWNER_DRAW"
            TransactionType.DEBT_BORROWED, TransactionType.DEBT_REPAYMENT -> "LIABILITY:DEBT"
            TransactionType.RECEIVABLE_LENT, TransactionType.RECEIVABLE_COLLECTION -> "ASSET:RECEIVABLE"
            TransactionType.ASSET_PURCHASE -> "ASSET:FIXED_ASSETS"
            TransactionType.REFUND_INCOME -> "EXPENSE:REFUND"
            TransactionType.REFUND_EXPENSE -> "REVENUE:REFUND"
            else -> "EQUITY:ADJUSTMENT"
        }
        val counterNature = when {
            counterKey.startsWith("REVENUE") -> LedgerNature.REVENUE.name
            counterKey.startsWith("EXPENSE") -> LedgerNature.EXPENSE.name
            counterKey.startsWith("LIABILITY") -> LedgerNature.LIABILITY.name
            counterKey.startsWith("ASSET") -> LedgerNature.ASSET.name
            else -> LedgerNature.EQUITY.name
        }

        val isAssetIncrease = type.cashImpactSign() > 0
        return listOf(
            LedgerEntryEntity(
                id = UUID.randomUUID().toString(),
                transactionId = tx.id,
                spaceId = tx.spaceId,
                accountKey = assetKey,
                ledgerNature = LedgerNature.ASSET.name,
                debitMinor = if (isAssetIncrease) tx.amountMinor else 0L,
                creditMinor = if (!isAssetIncrease) tx.amountMinor else 0L,
                currency = tx.currency,
                occurredAt = tx.occurredAt
            ),
            LedgerEntryEntity(
                id = UUID.randomUUID().toString(),
                transactionId = tx.id,
                spaceId = tx.spaceId,
                accountKey = counterKey,
                ledgerNature = counterNature,
                debitMinor = if (!isAssetIncrease) tx.amountMinor else 0L,
                creditMinor = if (isAssetIncrease) tx.amountMinor else 0L,
                currency = tx.currency,
                occurredAt = tx.occurredAt
            )
        )
    }
}
