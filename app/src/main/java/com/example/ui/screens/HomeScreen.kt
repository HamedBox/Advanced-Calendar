package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.preferences.UserPreferences
import com.example.domain.model.*
import com.example.ui.components.MoneyText
import com.example.ui.components.SemanticStatusChip
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState

enum class DashboardPeriodFilter(val labelFa: String) {
    TODAY("امروز"),
    THIS_MONTH("این ماه"),
    ALL("همه")
}

@Composable
fun HomeScreen(
    state: HamedNoteUiState,
    onToggleHideAmounts: () -> Unit,
    onToggleTask: (String, Boolean) -> Unit,
    onOpenNote: (String) -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToNotes: () -> Unit,
    onNavigateToAccounting: (String) -> Unit,
    onNavigateToDebts: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onOpenCustomize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current
    var periodFilter by remember { mutableStateOf(DashboardPeriodFilter.TODAY) }

    val now = System.currentTimeMillis()
    val startToday = SolarHijriCalendar.startOfDayMillis(now)
    val endToday = SolarHijriCalendar.endOfDayMillis(now)
    val startMonth = SolarHijriCalendar.startOfMonthMillis(now, prefs.calendarSystem)
    val endMonth = SolarHijriCalendar.endOfMonthMillis(now, prefs.calendarSystem)

    val todayFormatted = SolarHijriCalendar.formatFullDate(now, prefs.calendarSystem, prefs.usePersianDigits)

    // Productivity calculations
    val activeTasks = state.tasks
    val todayTasks = activeTasks.filter {
        it.dueAt != null && it.dueAt in startToday..endToday
    }
    val completedToday = todayTasks.count { it.status == TaskStatus.COMPLETED.name }
    val remainingToday = todayTasks.count { it.status != TaskStatus.COMPLETED.name && it.status != TaskStatus.CANCELLED.name }
    val overdueTasks = activeTasks.filter {
        it.dueAt != null && it.dueAt < startToday &&
            it.status != TaskStatus.COMPLETED.name && it.status != TaskStatus.CANCELLED.name
    }
    val importantTasks = activeTasks.filter {
        (it.priority == PriorityLevel.HIGH.name || it.priority == PriorityLevel.URGENT.name) &&
            it.status != TaskStatus.COMPLETED.name
    }
    val completionPercent = if (todayTasks.isEmpty()) 0f else completedToday.toFloat() / todayTasks.size.toFloat()

    // Financial calculations (strict separation)
    val spaceMap = state.spaces.associateBy { it.id }
    val activeAccounts = state.accounts.filter { !it.isArchived }
    val personalBalance = activeAccounts.filter {
        spaceMap[it.spaceId]?.spaceType == SpaceType.PERSONAL.name && it.currency == prefs.defaultCurrency
    }.sumOf { it.currentBalanceMinor }
    val businessBalance = activeAccounts.filter {
        spaceMap[it.spaceId]?.spaceType == SpaceType.BUSINESS.name && it.currency == prefs.defaultCurrency
    }.sumOf { it.currentBalanceMinor }

    val validTx = state.transactions.filter { !it.isReversed && !it.isDraft }
    val periodRange = when (periodFilter) {
        DashboardPeriodFilter.TODAY -> startToday..endToday
        DashboardPeriodFilter.THIS_MONTH -> startMonth..endMonth
        DashboardPeriodFilter.ALL -> 0L..Long.MAX_VALUE
    }

    val personalTx = validTx.filter { spaceMap[it.spaceId]?.spaceType == SpaceType.PERSONAL.name }
    val businessTx = validTx.filter { spaceMap[it.spaceId]?.spaceType == SpaceType.BUSINESS.name }

    val personalIncome = personalTx.filter {
        it.occurredAt in periodRange && TransactionType.valueOf(it.type).isOperatingIncome
    }.sumOf { it.amountMinor }
    val personalExpense = personalTx.filter {
        it.occurredAt in periodRange && TransactionType.valueOf(it.type).isOperatingExpense
    }.sumOf { it.amountMinor }
    val totalSavings = state.savingsGoals.sumOf { it.savedAmountMinor }

    val businessIncome = businessTx.filter {
        it.occurredAt in periodRange && TransactionType.valueOf(it.type).isOperatingIncome
    }.sumOf { it.amountMinor }
    val businessExpense = businessTx.filter {
        it.occurredAt in periodRange && TransactionType.valueOf(it.type).isOperatingExpense
    }.sumOf { it.amountMinor }
    val businessOperatingResult = businessIncome - businessExpense
    val businessCapital = businessTx.filter {
        TransactionType.valueOf(it.type) == TransactionType.CAPITAL_CONTRIBUTION
    }.sumOf { it.amountMinor } - businessTx.filter {
        TransactionType.valueOf(it.type) == TransactionType.CAPITAL_WITHDRAWAL
    }.sumOf { it.amountMinor }
    val ownerWithdrawals = businessTx.filter {
        it.occurredAt in periodRange && TransactionType.valueOf(it.type) == TransactionType.OWNER_WITHDRAWAL
    }.sumOf { it.amountMinor }

    val personalDebts = state.debts.filter {
        spaceMap[it.spaceId]?.spaceType == SpaceType.PERSONAL.name &&
            it.direction == DebtDirection.DEBT_OWED_BY_ME.name &&
            it.status != DebtStatus.SETTLED.name
    }.sumOf { it.originalAmountMinor - it.paidAmountMinor }
    val personalReceivables = state.debts.filter {
        spaceMap[it.spaceId]?.spaceType == SpaceType.PERSONAL.name &&
            it.direction == DebtDirection.RECEIVABLE_OWED_TO_ME.name &&
            it.status != DebtStatus.SETTLED.name
    }.sumOf { it.originalAmountMinor - it.paidAmountMinor }
    val businessDebts = state.debts.filter {
        spaceMap[it.spaceId]?.spaceType == SpaceType.BUSINESS.name &&
            it.direction == DebtDirection.DEBT_OWED_BY_ME.name &&
            it.status != DebtStatus.SETTLED.name
    }.sumOf { it.originalAmountMinor - it.paidAmountMinor }
    val businessReceivables = state.debts.filter {
        spaceMap[it.spaceId]?.spaceType == SpaceType.BUSINESS.name &&
            it.direction == DebtDirection.RECEIVABLE_OWED_TO_ME.name &&
            it.status != DebtStatus.SETTLED.name
    }.sumOf { it.originalAmountMinor - it.paidAmountMinor }

    val sectionOrder = prefs.dashboardOrderCsv.split(",").filter { it.isNotBlank() }
    val hiddenSections = prefs.hiddenDashboardSectionsCsv.split(",").filter { it.isNotBlank() }.toSet()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Greeting & Date Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "سلام ${prefs.userName}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                todayFormatted,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                        Row {
                            IconButton(
                                onClick = onNavigateToSearch,
                                modifier = Modifier.testTag("home_search_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "جستجوی سراسری", tint = MaterialTheme.colorScheme.onPrimary)
                            }
                            IconButton(
                                onClick = onToggleHideAmounts,
                                modifier = Modifier.testTag("toggle_privacy_button")
                            ) {
                                Icon(
                                    if (prefs.hideFinancialAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "مخفی/نمایش مبالغ",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            IconButton(onClick = onOpenCustomize) {
                                Icon(Icons.Default.Tune, contentDescription = "شخصی‌سازی داشبورد", tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardPeriodFilter.entries.forEach { f ->
                            FilterChip(
                                selected = periodFilter == f,
                                onClick = { periodFilter = f },
                                label = { Text(f.labelFa) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    labelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        sectionOrder.filter { !hiddenSections.contains(it) }.forEach { section ->
            when (section) {
                "PRODUCTIVITY" -> item(key = "PRODUCTIVITY") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.TaskAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("کارهای امروز و بهره‌وری", style = MaterialTheme.typography.titleMedium)
                                }
                                TextButton(onClick = onNavigateToTasks) { Text("همه کارها") }
                            }

                            val pctInt = (completionPercent * 100).toInt()
                            val pctText = if (prefs.usePersianDigits) PersianFormatter.toPersianDigits("$pctInt%") else "$pctInt%"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("پیشرفت امروز: $pctText", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "انجام‌شده: ${formatCount(completedToday, prefs.usePersianDigits)} | مانده: ${formatCount(remainingToday, prefs.usePersianDigits)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { completionPercent },
                                modifier = Modifier.fillMaxWidth().height(8.dp)
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (overdueTasks.isNotEmpty()) {
                                    SemanticStatusChip(
                                        label = "${formatCount(overdueTasks.size, prefs.usePersianDigits)} عقب‌افتاده",
                                        icon = Icons.Default.Schedule,
                                        color = semantic.expense,
                                        backgroundColor = semantic.expenseBg
                                    )
                                }
                                if (importantTasks.isNotEmpty()) {
                                    SemanticStatusChip(
                                        label = "${formatCount(importantTasks.size, prefs.usePersianDigits)} مهم",
                                        icon = Icons.Default.Flag,
                                        color = semantic.warning,
                                        backgroundColor = semantic.warningBg
                                    )
                                }
                            }

                            val displayTasks = (todayTasks + overdueTasks).distinctBy { it.id }.take(4)
                            if (displayTasks.isEmpty()) {
                                Text(
                                    "امروز کار ثبت‌شده‌ای ندارید. از دکمه + برای افزودن کار جدید استفاده کنید.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                displayTasks.forEach { task ->
                                    val done = task.status == TaskStatus.COMPLETED.name
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleTask(task.id, !done) }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Checkbox(
                                            checked = done,
                                            onCheckedChange = { onToggleTask(task.id, it) }
                                        )
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (task.dueTimeText.isNotBlank()) {
                                            Text(
                                                task.dueTimeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "RECENT_NOTES" -> item(key = "RECENT_NOTES") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("یادداشت‌های سنجاق‌شده و اخیر", style = MaterialTheme.typography.titleMedium)
                                }
                                TextButton(onClick = onNavigateToNotes) { Text("همه یادداشت‌ها") }
                            }

                            val recentNotes = state.notes.filter { !it.isArchived }.take(3)
                            if (recentNotes.isEmpty()) {
                                Text(
                                    "هنوز یادداشتی ثبت نشده است.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                recentNotes.forEach { note ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenNote(note.id) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(12.dp)
                                        ) {
                                            if (note.isPinned) {
                                                Icon(
                                                    Icons.Default.PushPin,
                                                    contentDescription = "سنجاق‌شده",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    note.title.ifBlank { "بدون عنوان" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (note.content.isNotBlank()) {
                                                    Text(
                                                        note.content,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "PERSONAL_FINANCE" -> item(key = "PERSONAL_FINANCE") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier.clickable { onNavigateToAccounting("space_personal") }
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Wallet, contentDescription = null, tint = semantic.income)
                                    Spacer(Modifier.width(8.dp))
                                    Text("حسابداری شخصی (${periodFilter.labelFa})", style = MaterialTheme.typography.titleMedium)
                                }
                                MoneyText(personalBalance, prefs.defaultCurrency, prefs, color = semantic.income)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FinanceMetricBox(
                                    label = "درآمد",
                                    amountMinor = personalIncome,
                                    color = semantic.income,
                                    bg = semantic.incomeBg,
                                    prefs = prefs,
                                    modifier = Modifier.weight(1f)
                                )
                                FinanceMetricBox(
                                    label = "مخارج",
                                    amountMinor = personalExpense,
                                    color = semantic.expense,
                                    bg = semantic.expenseBg,
                                    prefs = prefs,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "پس‌انداز: ${PersianFormatter.formatMoney(totalSavings, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "بدهی: ${PersianFormatter.formatMoney(personalDebts, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.expense
                                )
                            }
                        }
                    }
                }

                "BUSINESS_FINANCE" -> item(key = "BUSINESS_FINANCE") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier.clickable { onNavigateToAccounting("space_business") }
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("${prefs.businessName} (${periodFilter.labelFa})", style = MaterialTheme.typography.titleMedium)
                                }
                                MoneyText(businessBalance, prefs.defaultCurrency, prefs, color = MaterialTheme.colorScheme.primary)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FinanceMetricBox(
                                    label = "فروش و درآمد",
                                    amountMinor = businessIncome,
                                    color = semantic.income,
                                    bg = semantic.incomeBg,
                                    prefs = prefs,
                                    modifier = Modifier.weight(1f)
                                )
                                FinanceMetricBox(
                                    label = "مصارف کاری",
                                    amountMinor = businessExpense,
                                    color = semantic.expense,
                                    bg = semantic.expenseBg,
                                    prefs = prefs,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = semantic.transfer, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("نتیجه نقدی عملیات:", style = MaterialTheme.typography.bodySmall)
                                }
                                MoneyText(
                                    businessOperatingResult,
                                    prefs.defaultCurrency,
                                    prefs,
                                    color = if (businessOperatingResult >= 0) semantic.income else semantic.expense,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "سرمایه ثبت‌شده: ${PersianFormatter.formatMoney(businessCapital, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "برداشت شخصی: ${PersianFormatter.formatMoney(ownerWithdrawals, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.transfer
                                )
                            }
                        }
                    }
                }

                "DEBTS_SUMMARY" -> item(key = "DEBTS_SUMMARY") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                        modifier = Modifier.clickable(onClick = onNavigateToDebts)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("بدهی‌ها و طلب‌ها", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "طلب کل: ${PersianFormatter.formatMoney(personalReceivables + businessReceivables, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.income
                                )
                                Text(
                                    "بدهی کل: ${PersianFormatter.formatMoney(personalDebts + businessDebts, prefs.defaultCurrency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.expense
                                )
                            }
                            FilledTonalButton(onClick = onNavigateToDebts) {
                                Text("مدیریت")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinanceMetricBox(
    label: String,
    amountMinor: Long,
    color: Color,
    bg: Color,
    prefs: UserPreferences,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = color)
            Spacer(Modifier.height(4.dp))
            MoneyText(
                amountMinor = amountMinor,
                currency = prefs.defaultCurrency,
                prefs = prefs,
                color = color,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

private fun formatCount(n: Int, persian: Boolean): String =
    if (persian) PersianFormatter.toPersianDigits(n.toString()) else n.toString()
