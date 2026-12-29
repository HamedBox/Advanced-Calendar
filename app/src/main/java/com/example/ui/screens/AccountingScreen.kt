package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.CurrencyCode
import com.example.core.format.PersianFormatter
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.RecurringRuleEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.*
import com.example.ui.components.*
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState
import com.example.ui.viewmodel.MainViewModel
import java.util.UUID

enum class AccountingSubTab(val labelFa: String) {
    ACCOUNTS("حساب‌ها و صندوق"),
    TRANSACTIONS("تراکنش‌ها"),
    DAILY_CLOSING("بستن حساب روزانه"),
    RECURRING("دوره‌ای و اقساط")
}

@Composable
fun AccountingScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    initialSpaceId: String = "space_personal",
    onNavigateToDebts: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToBusinessExtras: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current
    var selectedSpaceMode by remember(initialSpaceId) { mutableStateOf(initialSpaceId) } // space_personal, space_business, COMBINED
    var subTab by remember { mutableStateOf(AccountingSubTab.ACCOUNTS) }

    var showNewAccountDialog by remember { mutableStateOf(false) }
    var reconcileAccountTarget by remember { mutableStateOf<AccountEntity?>(null) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var transferOwnerDraw by remember { mutableStateOf(false) }
    var showNewTxDialog by remember { mutableStateOf(false) }
    var newTxInitialType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showNewRecurringDialog by remember { mutableStateOf(false) }
    var reverseTxId by remember { mutableStateOf<String?>(null) }

    val spaceAccounts = remember(state.accounts, selectedSpaceMode) {
        if (selectedSpaceMode == "COMBINED") state.accounts
        else state.accounts.filter { it.spaceId == selectedSpaceMode }
    }

    val filteredTx = remember(state.transactions, selectedSpaceMode) {
        if (selectedSpaceMode == "COMBINED") state.transactions
        else state.transactions.filter { it.spaceId == selectedSpaceMode }
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))

        // Space switcher
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            state.spaces.forEach { sp ->
                FilterChip(
                    selected = selectedSpaceMode == sp.id,
                    onClick = { selectedSpaceMode = sp.id },
                    label = { Text(sp.name) }
                )
            }
            FilterChip(
                selected = selectedSpaceMode == "COMBINED",
                onClick = { selectedSpaceMode = "COMBINED" },
                label = { Text("نمای ترکیبی") }
            )
        }

        // Quick Module Shortcuts
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)
        ) {
            AssistChip(onClick = onNavigateToDebts, label = { Text("بدهی‌ها و اشخاص") }, leadingIcon = { Icon(Icons.Default.People, null, Modifier.size(16.dp)) })
            AssistChip(onClick = onNavigateToBudgets, label = { Text("بودجه و پس‌انداز") }, leadingIcon = { Icon(Icons.Default.Savings, null, Modifier.size(16.dp)) })
            AssistChip(onClick = onNavigateToReports, label = { Text("گزارش‌های مالی") }, leadingIcon = { Icon(Icons.Default.PieChart, null, Modifier.size(16.dp)) })
            if (prefs.enableInventoryModule || prefs.enableAssetsModule || prefs.enableInvoicesModule) {
                AssistChip(onClick = onNavigateToBusinessExtras, label = { Text("انبار، دارایی و فاکتور") }, leadingIcon = { Icon(Icons.Default.Inventory2, null, Modifier.size(16.dp)) })
            }
        }

        // Sub-tabs
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            AccountingSubTab.entries.forEach { tab ->
                FilterChip(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    label = { Text(tab.labelFa) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (subTab) {
            AccountingSubTab.ACCOUNTS -> {
                val groupedByCurrency = spaceAccounts.filter { !it.isArchived }.groupBy { it.currency }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 90.dp)
                ) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (selectedSpaceMode == "COMBINED") "مجموع موجودی کل (تفکیک‌شده بر اساس ارز)"
                                    else "مجموع موجودی فضای انتخاب‌شده",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (groupedByCurrency.isEmpty()) {
                                    Text("حساب فعالی وجود ندارد", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    groupedByCurrency.forEach { (cur, list) ->
                                        val sum = list.sumOf { it.currentBalanceMinor }
                                        MoneyText(sum, cur, prefs, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                                    FilledTonalButton(onClick = { showNewAccountDialog = true }, modifier = Modifier.weight(1f)) {
                                        Text("+ حساب جدید")
                                    }
                                    FilledTonalButton(onClick = { transferOwnerDraw = false; showTransferDialog = true }, modifier = Modifier.weight(1f)) {
                                        Text("انتقال وجه")
                                    }
                                }
                                if (selectedSpaceMode == "space_business") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { transferOwnerDraw = true; showTransferDialog = true }, modifier = Modifier.weight(1f)) {
                                            Text("برداشت شخصی")
                                        }
                                        OutlinedButton(onClick = {
                                            newTxInitialType = TransactionType.CAPITAL_CONTRIBUTION
                                            showNewTxDialog = true
                                        }, modifier = Modifier.weight(1f)) {
                                            Text("+ سرمایه مغازه")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(spaceAccounts, key = { it.id }) { acc ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (acc.isArchived) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(acc.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            runCatching { AccountType.valueOf(acc.type).labelFa }.getOrDefault(acc.type),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    MoneyText(
                                        acc.currentBalanceMinor,
                                        acc.currency,
                                        prefs,
                                        color = if (acc.currentBalanceMinor >= 0) semantic.income else semantic.expense
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                    TextButton(onClick = { reconcileAccountTarget = acc }) { Text("تعدیل موجودی") }
                                    TextButton(onClick = { viewModel.archiveAccount(acc.id, !acc.isArchived) }) {
                                        Text(if (acc.isArchived) "فعال‌سازی" else "بایگانی")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AccountingSubTab.TRANSACTIONS -> {
                var txSearch by remember { mutableStateOf("") }
                val accMap = state.accounts.associateBy { it.id }
                val catMap = state.categories.associateBy { it.id }
                val list = filteredTx.filter {
                    txSearch.isBlank() || PersianFormatter.containsNormalized(it.title, txSearch) ||
                        PersianFormatter.containsNormalized(it.description, txSearch)
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = txSearch,
                            onValueChange = { txSearch = it },
                            placeholder = { Text("جستجوی تراکنش...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { showNewCategoryDialog = true }) { Text("+ دسته") }
                    }
                    Spacer(Modifier.height(8.dp))

                    if (state.draftTransactions.isNotEmpty()) {
                        Text("پیش‌نویس‌های ثبت‌نشده (${state.draftTransactions.size})", style = MaterialTheme.typography.labelLarge, color = semantic.warning)
                        state.draftTransactions.forEach { draft ->
                            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                ) {
                                    Text("${draft.title} (${PersianFormatter.formatMoney(draft.amountMinor, draft.currency, prefs.usePersianDigits)})")
                                    TextButton(onClick = { viewModel.deleteDraft(draft.id) }) { Text("حذف پیش‌نویس", color = semantic.expense) }
                                }
                            }
                        }
                    }

                    if (list.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Default.ReceiptLong,
                            title = "تراکنشی یافت نشد",
                            subtitle = "درآمدها، مخارج، انتقال‌ها و سرمایه‌های خود را ثبت کنید.",
                            actionLabel = "ثبت تراکنش جدید",
                            onAction = {
                                newTxInitialType = TransactionType.EXPENSE
                                showNewTxDialog = true
                            }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 90.dp)
                        ) {
                            items(list, key = { it.id }) { tx ->
                                TransactionRowCard(
                                    tx = tx,
                                    accountName = accMap[tx.accountId]?.name ?: "-",
                                    categoryName = catMap[tx.categoryId]?.name,
                                    state = state,
                                    onReverse = { reverseTxId = tx.id }
                                )
                            }
                        }
                    }
                }
            }

            AccountingSubTab.DAILY_CLOSING -> {
                DailyClosingSection(state = state, viewModel = viewModel)
            }

            AccountingSubTab.RECURRING -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 90.dp)
                ) {
                    item {
                        Button(onClick = { showNewRecurringDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Repeat, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("تعریف پرداخت یا درآمد دوره‌ای جدید")
                        }
                    }
                    if (state.recurringRules.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.EventRepeat,
                                title = "تراکنش دوره‌ای ثبت نشده",
                                subtitle = "کرایه مغازه، کرایه خانه، پول برق، اینترنت یا معاش کارکنان را زمان‌بندی کنید."
                            )
                        }
                    } else {
                        items(state.recurringRules, key = { it.id }) { rule ->
                            Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(rule.title, style = MaterialTheme.typography.titleMedium)
                                        MoneyText(rule.amountMinor, prefs.defaultCurrency, prefs)
                                    }
                                    Text(
                                        "دوره: ${RecurrenceFrequency.valueOf(rule.frequency).labelFa} • سررسید بعدی: ${SolarHijriCalendar.formatShortDate(rule.nextDueAt, prefs.calendarSystem, prefs.usePersianDigits)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                                        FilledTonalButton(onClick = {
                                            val txType = runCatching { TransactionType.valueOf(rule.txType) }.getOrDefault(TransactionType.EXPENSE)
                                            viewModel.recordTransaction(
                                                spaceId = rule.spaceId,
                                                accountId = rule.accountId,
                                                title = rule.title,
                                                type = txType,
                                                amountMinor = rule.amountMinor,
                                                categoryId = rule.categoryId
                                            )
                                            val next = SolarHijriCalendar.addMonths(rule.nextDueAt, 1, prefs.calendarSystem)
                                            viewModel.saveRecurringRule(rule.copy(lastExecutedAt = System.currentTimeMillis(), nextDueAt = next))
                                        }) {
                                            Text("تأیید و ثبت پرداخت")
                                        }
                                        TextButton(onClick = {
                                            val next = SolarHijriCalendar.addMonths(rule.nextDueAt, 1, prefs.calendarSystem)
                                            viewModel.saveRecurringRule(rule.copy(nextDueAt = next))
                                        }) {
                                            Text("رد کردن این نوبت")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewAccountDialog) {
        NewAccountDialog(
            defaultSpaceId = if (selectedSpaceMode == "COMBINED") "space_personal" else selectedSpaceMode,
            defaultCurrency = prefs.defaultCurrency,
            onSave = { sp, name, type, cur, openMinor, desc ->
                viewModel.createAccount(sp, name, type, cur, openMinor, desc)
                showNewAccountDialog = false
            },
            onDismiss = { showNewAccountDialog = false }
        )
    }

    reconcileAccountTarget?.let { acc ->
        var actualText by remember { mutableStateOf(PersianFormatter.minorToEditableString(acc.currentBalanceMinor)) }
        var reason by remember { mutableStateOf("تطبیق صندوق واقعی") }
        AlertDialog(
            onDismissRequest = { reconcileAccountTarget = null },
            title = { Text("تعدیل و تطبیق موجودی ${acc.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = actualText,
                        onValueChange = { actualText = it },
                        label = { Text("موجودی واقعی شمارش‌شده") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("دلیل تعدیل") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    PersianFormatter.parseAmountToMinor(actualText)?.let { amt ->
                        viewModel.reconcileAccount(acc.id, amt, reason)
                    }
                    reconcileAccountTarget = null
                }) { Text("ثبت تعدیل") }
            },
            dismissButton = { TextButton(onClick = { reconcileAccountTarget = null }) { Text("لغو") } }
        )
    }

    if (showTransferDialog) {
        TransferMoneyDialog(
            accounts = state.accounts,
            prefs = prefs,
            initialOwnerWithdrawal = transferOwnerDraw,
            onTransfer = { fromId, toId, amt, rate, title, desc, draw, cap ->
                viewModel.transferMoney(fromId, toId, amt, rate, title, desc, draw, cap)
                showTransferDialog = false
            },
            onDismiss = { showTransferDialog = false }
        )
    }

    if (showNewTxDialog) {
        QuickTransactionDialog(
            initialSpaceId = if (selectedSpaceMode == "COMBINED") "space_personal" else selectedSpaceMode,
            initialType = newTxInitialType,
            accounts = state.accounts,
            categories = state.categories,
            contacts = state.contacts,
            prefs = prefs,
            onSave = { sp, acc, title, type, amt, cat, contact, pm, desc, date, summary, draft ->
                viewModel.recordTransaction(sp, acc, title, type, amt, cat, contact, pm, "", desc, date, summary, draft)
                showNewTxDialog = false
            },
            onDismiss = { showNewTxDialog = false }
        )
    }

    if (showNewCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        var catKind by remember { mutableStateOf(CategoryKind.EXPENSE) }
        val sp = if (selectedSpaceMode == "COMBINED") "space_personal" else selectedSpaceMode
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            title = { Text("دسته‌بندی جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = catName, onValueChange = { catName = it }, label = { Text("نام دسته‌بندی") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = catKind == CategoryKind.EXPENSE, onClick = { catKind = CategoryKind.EXPENSE }, label = { Text("هزینه") })
                        FilterChip(selected = catKind == CategoryKind.INCOME, onClick = { catKind = CategoryKind.INCOME }, label = { Text("درآمد") })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (catName.isNotBlank()) viewModel.saveCategory(catName, sp, catKind)
                    showNewCategoryDialog = false
                }) { Text("ایجاد") }
            },
            dismissButton = { TextButton(onClick = { showNewCategoryDialog = false }) { Text("لغو") } }
        )
    }

    if (showNewRecurringDialog) {
        NewRecurringDialog(
            state = state,
            onSave = { rule -> viewModel.saveRecurringRule(rule); showNewRecurringDialog = false },
            onDismiss = { showNewRecurringDialog = false }
        )
    }

    reverseTxId?.let { txId ->
        ConfirmDestructiveDialog(
            title = "برگشت سند مالی",
            message = "برای حفظ سلامت دفتر کل، این تراکنش حذف نمی‌شود بلکه یک سند برگشتی معادل آن ثبت می‌گردد تا موجودی اصلاح شود.",
            confirmLabel = "ثبت سند برگشت",
            onConfirm = { viewModel.reverseTransaction(txId); reverseTxId = null },
            onDismiss = { reverseTxId = null }
        )
    }
}

@Composable
private fun TransactionRowCard(
    tx: TransactionEntity,
    accountName: String,
    categoryName: String?,
    state: HamedNoteUiState,
    onReverse: () -> Unit
) {
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current
    val typeEnum = runCatching { TransactionType.valueOf(tx.type) }.getOrDefault(TransactionType.EXPENSE)
    val color = when {
        tx.isReversed -> MaterialTheme.colorScheme.onSurfaceVariant
        typeEnum.isOperatingIncome -> semantic.income
        typeEnum.isOperatingExpense -> semantic.expense
        else -> semantic.transfer
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    buildString {
                        append(typeEnum.labelFa)
                        append(" • ")
                        append(accountName)
                        if (!categoryName.isNullOrBlank()) append(" ($categoryName)")
                        append(" • ")
                        append(SolarHijriCalendar.formatShortDate(tx.occurredAt, prefs.calendarSystem, prefs.usePersianDigits))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (tx.isReversed) {
                    Text("برگشت داده شده", style = MaterialTheme.typography.labelSmall, color = semantic.warning)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                MoneyText(tx.amountMinor, tx.currency, prefs, color = color, style = MaterialTheme.typography.titleSmall)
                if (!tx.isReversed && typeEnum != TransactionType.BALANCE_ADJUSTMENT && typeEnum != TransactionType.OPENING_BALANCE) {
                    TextButton(onClick = onReverse, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("اصلاح / برگشت", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyClosingSection(state: HamedNoteUiState, viewModel: MainViewModel) {
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current
    val now = System.currentTimeMillis()
    val startToday = SolarHijriCalendar.startOfDayMillis(now)
    val endToday = SolarHijriCalendar.endOfDayMillis(now)

    val businessCash = state.accounts.firstOrNull {
        it.spaceId == "space_business" && it.type == AccountType.BUSINESS_CASH.name && !it.isArchived
    } ?: state.accounts.firstOrNull { it.spaceId == "space_business" && !it.isArchived }

    val dayTx = state.transactions.filter { !it.isDraft && !it.isReversed && it.spaceId == "space_business" && it.occurredAt in startToday..endToday }
    val cashRev = dayTx.filter { TransactionType.valueOf(it.type).isOperatingIncome && it.paymentMethod == PaymentMethod.CASH.name }.sumOf { it.amountMinor }
    val nonCashRev = dayTx.filter { TransactionType.valueOf(it.type).isOperatingIncome && it.paymentMethod != PaymentMethod.CASH.name }.sumOf { it.amountMinor }
    val expenses = dayTx.filter { TransactionType.valueOf(it.type).isOperatingExpense }.sumOf { it.amountMinor }
    val withdrawals = dayTx.filter { TransactionType.valueOf(it.type) == TransactionType.OWNER_WITHDRAWAL }.sumOf { it.amountMinor }
    val capitals = dayTx.filter { TransactionType.valueOf(it.type) == TransactionType.CAPITAL_CONTRIBUTION }.sumOf { it.amountMinor }
    val expectedCash = businessCash?.currentBalanceMinor ?: 0L
    val operatingResult = (cashRev + nonCashRev) - expenses

    var actualCountedText by remember(expectedCash) { mutableStateOf(PersianFormatter.minorToEditableString(expectedCash)) }
    var note by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                    Text("بستن حساب روزانه مغازه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(SolarHijriCalendar.formatFullDate(now, prefs.calendarSystem, prefs.usePersianDigits), style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    ClosingStatRow("فروش و درآمد نقدی امروز", cashRev, prefs, semantic.income)
                    ClosingStatRow("درآمد غیرنقدی / حواله", nonCashRev, prefs, semantic.transfer)
                    ClosingStatRow("مخارج عملیاتی امروز", expenses, prefs, semantic.expense)
                    ClosingStatRow("برداشت شخصی مالک", withdrawals, prefs, semantic.transfer)
                    ClosingStatRow("سرمایه جدید امروز", capitals, prefs, semantic.transfer)
                    ClosingStatRow("نتیجه نقدی عملیات امروز", operatingResult, prefs, if (operatingResult >= 0) semantic.income else semantic.expense)
                    HorizontalDivider()
                    ClosingStatRow("موجودی مورد انتظار صندوق", expectedCash, prefs, MaterialTheme.colorScheme.primary)

                    OutlinedTextField(
                        value = actualCountedText,
                        onValueChange = { actualCountedText = it },
                        label = { Text("پول نقد شمارش‌شده واقعی در صندوق") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val counted = PersianFormatter.parseAmountToMinor(actualCountedText) ?: expectedCash
                    val diff = counted - expectedCash
                    Text(
                        text = when {
                            diff == 0L -> "تطابق کامل صندوق (بدون کسر یا اضافه)"
                            diff > 0L -> "اضافه صندوق: ${PersianFormatter.formatMoney(diff, prefs.defaultCurrency, prefs.usePersianDigits)}"
                            else -> "کسری صندوق: ${PersianFormatter.formatMoney(-diff, prefs.defaultCurrency, prefs.usePersianDigits)}"
                        },
                        color = if (diff == 0L) semantic.income else semantic.warning,
                        style = MaterialTheme.typography.labelLarge
                    )
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("یادداشت پایان روز") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.saveDailyClosing("space_business", now, counted, note) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ثبت و بستن حساب امروز")
                    }
                }
            }
        }

        if (state.dailyClosings.isNotEmpty()) {
            item { Text("تاریخچه بستن حساب‌های قبلی", style = MaterialTheme.typography.titleSmall) }
            items(state.dailyClosings, key = { it.id }) { c ->
                Card {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                SolarHijriCalendar.formatShortDate(c.createdAt, prefs.calendarSystem, prefs.usePersianDigits),
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (c.isReopened) {
                                Text("اصلاح / بازگشایی شده", style = MaterialTheme.typography.labelSmall, color = semantic.warning)
                            }
                        }
                        Text("نتیجه عملیات: ${PersianFormatter.formatMoney(c.operatingResultMinor, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}")
                        Text("کسری/اضافه صندوق: ${PersianFormatter.formatMoney(c.discrepancyMinor, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}")
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosingStatRow(label: String, amountMinor: Long, prefs: com.example.data.preferences.UserPreferences, color: androidx.compose.ui.graphics.Color) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        MoneyText(amountMinor, prefs.defaultCurrency, prefs, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun NewAccountDialog(
    defaultSpaceId: String,
    defaultCurrency: String,
    onSave: (spaceId: String, name: String, type: AccountType, currency: String, openingMinor: Long, desc: String) -> Unit,
    onDismiss: () -> Unit
) {
    var spaceId by remember { mutableStateOf(defaultSpaceId) }
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AccountType.BANK) }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var openingText by remember { mutableStateOf("0") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ایجاد حساب مالی جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = spaceId == "space_personal", onClick = { spaceId = "space_personal" }, label = { Text("شخصی") })
                    FilterChip(selected = spaceId == "space_business", onClick = { spaceId = "space_business" }, label = { Text("مغازه") })
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام حساب") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelFa) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(CurrencyCode.AFN, CurrencyCode.USD, CurrencyCode.IRR).forEach { c ->
                        FilterChip(selected = currency == c.code, onClick = { currency = c.code }, label = { Text(c.code) })
                    }
                }
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("موجودی اولیه") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("توضیحات") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(spaceId, name, type, currency, PersianFormatter.parseAmountToMinor(openingText) ?: 0L, desc)
                }
            }) { Text("ایجاد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}

@Composable
private fun NewRecurringDialog(
    state: HamedNoteUiState,
    onSave: (RecurringRuleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var spaceId by remember { mutableStateOf("space_business") }
    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var frequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    var autoPost by remember { mutableStateOf(false) }
    val acc = state.accounts.firstOrNull { !it.isArchived && it.spaceId == spaceId } ?: state.accounts.firstOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("قانون تراکنش دوره‌ای") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان (مثلاً کرایه مغازه)") }, singleLine = true)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("مبلغ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = spaceId == "space_personal", onClick = { spaceId = "space_personal" }, label = { Text("شخصی") })
                    FilterChip(selected = spaceId == "space_business", onClick = { spaceId = "space_business" }, label = { Text("مغازه") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(RecurrenceFrequency.DAILY, RecurrenceFrequency.WEEKLY, RecurrenceFrequency.MONTHLY, RecurrenceFrequency.YEARLY).forEach { f ->
                        FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f.labelFa) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = autoPost, onCheckedChange = { autoPost = it })
                    Text("ثبت خودکار در سررسید (در غیر این صورت منتظر تأیید شما می‌ماند)", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = PersianFormatter.parseAmountToMinor(amountText)
                if (title.isNotBlank() && amt != null && amt > 0L && acc != null) {
                    val now = System.currentTimeMillis()
                    onSave(
                        RecurringRuleEntity(
                            id = UUID.randomUUID().toString(),
                            kind = "TRANSACTION",
                            title = title.trim(),
                            spaceId = spaceId,
                            accountId = acc.id,
                            txType = txType.name,
                            amountMinor = amt,
                            frequency = frequency.name,
                            startAt = now,
                            nextDueAt = SolarHijriCalendar.addMonths(now, 1, state.prefs.calendarSystem),
                            autoPost = autoPost
                        )
                    )
                }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}
