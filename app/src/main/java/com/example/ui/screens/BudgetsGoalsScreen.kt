package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetPeriod
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SemanticStatusChip
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState
import com.example.ui.viewmodel.MainViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsGoalsScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val prefs = state.prefs
    val semantic = LocalSemanticColors.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var showNewBudgetDialog by remember { mutableStateOf(false) }
    var showNewGoalDialog by remember { mutableStateOf(false) }
    var contributeTarget by remember { mutableStateOf<SavingsGoalEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("بودجه‌بندی و پس‌انداز") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(onClick = { if (tabIndex == 0) showNewBudgetDialog = true else showNewGoalDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "افزودن")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("بودجه‌بندی") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("اهداف پس‌انداز") })
            }
            Spacer(Modifier.height(10.dp))

            if (tabIndex == 0) {
                if (state.budgets.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.DonutLarge,
                        title = "بودجه‌ای تعریف نشده است",
                        subtitle = "برای مخارج شخصی یا مغازه سقف بودجه تعیین کنید تا قبل از اضافه مصرف هشدار بگیرید.",
                        actionLabel = "ایجاد بودجه جدید",
                        onAction = { showNewBudgetDialog = true }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(state.budgets, key = { it.id }) { budget ->
                            // Exclude transfers and savings allocations from consumption spending
                            val actualSpent = state.transactions.filter { tx ->
                                !tx.isDraft && !tx.isReversed &&
                                    tx.spaceId == budget.spaceId &&
                                    tx.occurredAt in budget.startAt..budget.endAt &&
                                    TransactionType.valueOf(tx.type).isOperatingExpense &&
                                    (budget.categoryId == null || tx.categoryId == budget.categoryId)
                            }.sumOf { it.amountMinor }

                            val pct = if (budget.plannedAmountMinor > 0) ((actualSpent * 100) / budget.plannedAmountMinor).toInt() else 0
                            val remaining = budget.plannedAmountMinor - actualSpent
                            val isOver = actualSpent > budget.plannedAmountMinor
                            val isWarn = pct >= budget.warningThresholdPercent

                            Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(budget.name, style = MaterialTheme.typography.titleMedium)
                                        if (isOver || isWarn) {
                                            SemanticStatusChip(
                                                label = if (isOver) "عبور از بودجه" else "نزدیک سقف (${PersianFormatter.toPersianDigits("$pct%")})",
                                                icon = Icons.Default.WarningAmber,
                                                color = if (isOver) semantic.expense else semantic.warning,
                                                backgroundColor = if (isOver) semantic.expenseBg else semantic.warningBg
                                            )
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { (actualSpent.toFloat() / budget.plannedAmountMinor.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                                        color = if (isOver) semantic.expense else if (isWarn) semantic.warning else semantic.income,
                                        modifier = Modifier.fillMaxWidth().height(8.dp)
                                    )
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text("مصرف: ${PersianFormatter.formatMoney(actualSpent, budget.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}", style = MaterialTheme.typography.bodySmall)
                                        Text("سقف: ${PersianFormatter.formatMoney(budget.plannedAmountMinor, budget.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        if (remaining >= 0) "باقی‌مانده: ${PersianFormatter.formatMoney(remaining, budget.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}"
                                        else "اضافه مصرف: ${PersianFormatter.formatMoney(-remaining, budget.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (remaining >= 0) semantic.income else semantic.expense
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (state.savingsGoals.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.Savings,
                        title = "هدف پس‌اندازی ثبت نشده است",
                        subtitle = "برای خرید تجهیزات، توسعه مغازه یا صندوق اضطراری هدف بسازید.",
                        actionLabel = "ایجاد هدف پس‌انداز",
                        onAction = { showNewGoalDialog = true }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(state.savingsGoals, key = { it.id }) { goal ->
                            val pct = if (goal.targetAmountMinor > 0) ((goal.savedAmountMinor * 100) / goal.targetAmountMinor).toInt() else 0
                            val remaining = (goal.targetAmountMinor - goal.savedAmountMinor).coerceAtLeast(0L)
                            Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(goal.name, style = MaterialTheme.typography.titleMedium)
                                        Text("${PersianFormatter.toPersianDigits("$pct%")}", color = semantic.income)
                                    }
                                    LinearProgressIndicator(
                                        progress = { (goal.savedAmountMinor.toFloat() / goal.targetAmountMinor.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                                        color = semantic.income,
                                        modifier = Modifier.fillMaxWidth().height(8.dp)
                                    )
                                    Text(
                                        "پس‌انداز شده: ${PersianFormatter.formatMoney(goal.savedAmountMinor, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)} از ${PersianFormatter.formatMoney(goal.targetAmountMinor, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (remaining > 0L) {
                                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                            Text("مانده: ${PersianFormatter.formatMoney(remaining, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}", style = MaterialTheme.typography.labelSmall)
                                            FilledTonalButton(onClick = { contributeTarget = goal }) {
                                                Text("+ واریز به هدف")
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
    }

    if (showNewBudgetDialog) {
        var name by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var spaceId by remember { mutableStateOf("space_personal") }
        var threshold by remember { mutableIntStateOf(80) }
        AlertDialog(
            onDismissRequest = { showNewBudgetDialog = false },
            title = { Text("ایجاد بودجه جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("عنوان بودجه") }, singleLine = true)
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("سقف مبلغ ماهانه") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = spaceId == "space_personal", onClick = { spaceId = "space_personal" }, label = { Text("شخصی") })
                        FilterChip(selected = spaceId == "space_business", onClick = { spaceId = "space_business" }, label = { Text("مغازه") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(50, 75, 90, 100).forEach { pct ->
                            FilterChip(selected = threshold == pct, onClick = { threshold = pct }, label = { Text("${PersianFormatter.toPersianDigits(pct.toString())}%") })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = PersianFormatter.parseAmountToMinor(amountText)
                    if (name.isNotBlank() && amt != null && amt > 0L) {
                        val now = System.currentTimeMillis()
                        viewModel.saveBudget(
                            BudgetEntity(
                                id = UUID.randomUUID().toString(),
                                spaceId = spaceId,
                                name = name.trim(),
                                periodType = BudgetPeriod.MONTHLY.name,
                                plannedAmountMinor = amt,
                                startAt = SolarHijriCalendar.startOfMonthMillis(now, prefs.calendarSystem),
                                endAt = SolarHijriCalendar.endOfMonthMillis(now, prefs.calendarSystem),
                                warningThresholdPercent = threshold,
                                currency = prefs.defaultCurrency
                            )
                        )
                        showNewBudgetDialog = false
                    }
                }) { Text("ایجاد") }
            },
            dismissButton = { TextButton(onClick = { showNewBudgetDialog = false }) { Text("لغو") } }
        )
    }

    if (showNewGoalDialog) {
        var name by remember { mutableStateOf("") }
        var targetText by remember { mutableStateOf("") }
        val savingsAcc = state.accounts.firstOrNull { !it.isArchived && it.type == AccountType.SAVINGS.name }
            ?: state.accounts.firstOrNull { !it.isArchived }
        AlertDialog(
            onDismissRequest = { showNewGoalDialog = false },
            title = { Text("هدف پس‌انداز جدید") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام هدف (مثلاً خرید کمپیوتر)") }, singleLine = true)
                    OutlinedTextField(value = targetText, onValueChange = { targetText = it }, label = { Text("مبلغ هدف") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = PersianFormatter.parseAmountToMinor(targetText)
                    if (name.isNotBlank() && amt != null && amt > 0L && savingsAcc != null) {
                        viewModel.saveSavingsGoal(
                            SavingsGoalEntity(
                                id = UUID.randomUUID().toString(),
                                name = name.trim(),
                                targetAmountMinor = amt,
                                linkedAccountId = savingsAcc.id
                            )
                        )
                        showNewGoalDialog = false
                    }
                }) { Text("ایجاد") }
            },
            dismissButton = { TextButton(onClick = { showNewGoalDialog = false }) { Text("لغو") } }
        )
    }

    contributeTarget?.let { goal ->
        var amtText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        val sourceAccounts = state.accounts.filter { !it.isArchived }
        var fromAccId by remember { mutableStateOf(sourceAccounts.firstOrNull()?.id.orEmpty()) }
        AlertDialog(
            onDismissRequest = { contributeTarget = null },
            title = { Text("واریز به ${goal.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text("مبلغ واریز") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    sourceAccounts.take(3).forEach { acc ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { fromAccId = acc.id }) {
                            RadioButton(selected = fromAccId == acc.id, onClick = { fromAccId = acc.id })
                            Text(acc.name)
                        }
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("توضیح") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = PersianFormatter.parseAmountToMinor(amtText)
                    if (amt != null && amt > 0L && fromAccId.isNotBlank()) {
                        viewModel.contributeToGoal(goal.id, fromAccId, amt, note)
                        contributeTarget = null
                    }
                }) { Text("ثبت واریز") }
            },
            dismissButton = { TextButton(onClick = { contributeTarget = null }) { Text("لغو") } }
        )
    }
}
