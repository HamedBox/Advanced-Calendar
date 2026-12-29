package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.calendar.CalendarSystem
import com.example.core.calendar.SimpleDate
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ContactEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.model.*
import com.example.ui.theme.LocalSemanticColors

@Composable
fun MoneyText(
    amountMinor: Long,
    currency: String,
    prefs: UserPreferences,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    showSign: Boolean = false,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium
) {
    Text(
        text = PersianFormatter.formatMoney(
            amountMinor = amountMinor,
            currencyCode = currency,
            usePersianDigits = prefs.usePersianDigits,
            hideAmounts = prefs.hideFinancialAmounts,
            showSign = showSign
        ),
        style = style.copy(fontWeight = FontWeight.Bold),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun SemanticStatusChip(
    label: String,
    icon: ImageVector,
    color: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    message: String,
    confirmLabel: String = "تأیید و ادامه",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.WarningAmber,
                contentDescription = null,
                tint = LocalSemanticColors.current.expense
            )
        },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = LocalSemanticColors.current.expense)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun SolarHijriDatePickerDialog(
    initialMillis: Long,
    calendarSystem: CalendarSystem,
    usePersianDigits: Boolean,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val initDate = remember(initialMillis, calendarSystem) {
        SolarHijriCalendar.epochMillisToDate(initialMillis, calendarSystem)
    }
    var currentYear by remember { mutableIntStateOf(initDate.year) }
    var currentMonth by remember { mutableIntStateOf(initDate.month) }
    var selectedDay by remember { mutableIntStateOf(initDate.day) }

    val monthLen = SolarHijriCalendar.getMonthLength(currentYear, currentMonth, calendarSystem)
    val clampedDay = selectedDay.coerceAtMost(monthLen)
    val monthTitle = "${SolarHijriCalendar.getMonthName(currentMonth, calendarSystem)} ${
        if (usePersianDigits) PersianFormatter.toPersianDigits(currentYear.toString()) else currentYear
    }"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = {
                    if (currentMonth == 1) {
                        currentMonth = 12; currentYear--
                    } else currentMonth--
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ماه قبل")
                }
                Text(monthTitle, style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = {
                    if (currentMonth == 12) {
                        currentMonth = 1; currentYear++
                    } else currentMonth++
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "ماه بعد")
                }
            }
        },
        text = {
            Column {
                val days = (1..monthLen).toList()
                days.chunked(7).forEach { week ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        week.forEach { day ->
                            val isSelected = day == clampedDay
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clickable { selectedDay = day }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (usePersianDigits) PersianFormatter.toPersianDigits(day.toString()) else day.toString(),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                        repeat(7 - week.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    val today = SolarHijriCalendar.epochMillisToDate(System.currentTimeMillis(), calendarSystem)
                    currentYear = today.year
                    currentMonth = today.month
                    selectedDay = today.day
                }) {
                    Text("برو به امروز")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val chosen = SolarHijriCalendar.dateToEpochMillis(
                    SimpleDate(currentYear, currentMonth, clampedDay),
                    calendarSystem
                )
                onDateSelected(chosen)
            }) {
                Text("انتخاب تاریخ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لغو") }
        }
    )
}

@Composable
fun QuickTransactionDialog(
    initialSpaceId: String,
    initialType: TransactionType,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    contacts: List<ContactEntity>,
    prefs: UserPreferences,
    onSave: (
        spaceId: String,
        accountId: String,
        title: String,
        type: TransactionType,
        amountMinor: Long,
        categoryId: String?,
        contactId: String?,
        paymentMethod: PaymentMethod,
        description: String,
        occurredAt: Long,
        isSummaryEntry: Boolean,
        isDraft: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var spaceId by remember { mutableStateOf(initialSpaceId) }
    var txType by remember { mutableStateOf(initialType) }
    val spaceAccounts = accounts.filter { !it.isArchived && it.spaceId == spaceId }
    var selectedAccountId by remember(spaceId) {
        mutableStateOf(spaceAccounts.firstOrNull()?.id ?: accounts.firstOrNull()?.id.orEmpty())
    }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategoryId by remember(spaceId, txType) {
        val kind = if (txType.isOperatingIncome) CategoryKind.INCOME.name else CategoryKind.EXPENSE.name
        mutableStateOf(categories.firstOrNull { !it.isArchived && it.spaceId == spaceId && it.kind == kind }?.id)
    }
    var selectedContactId by remember { mutableStateOf<String?>(null) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var occurredAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isSummaryEntry by remember { mutableStateOf(txType == TransactionType.DAILY_SUMMARY_INCOME) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val filteredCategories = categories.filter {
        !it.isArchived && it.spaceId == spaceId &&
            (if (txType.isOperatingIncome) it.kind == CategoryKind.INCOME.name else it.kind == CategoryKind.EXPENSE.name)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (txType) {
                    TransactionType.INCOME, TransactionType.DAILY_SUMMARY_INCOME -> "ثبت درآمد"
                    TransactionType.CAPITAL_CONTRIBUTION -> "افزایش سرمایه مغازه"
                    TransactionType.ASSET_PURCHASE -> "خرید دارایی / تجهیزات"
                    TransactionType.REFUND_INCOME -> "بازگشت وجه هزینه"
                    else -> "ثبت هزینه / مصرف"
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = spaceId == "space_personal",
                        onClick = { spaceId = "space_personal" },
                        label = { Text("شخصی") }
                    )
                    FilterChip(
                        selected = spaceId == "space_business",
                        onClick = { spaceId = "space_business" },
                        label = { Text("مغازه") }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = txType == TransactionType.EXPENSE,
                        onClick = { txType = TransactionType.EXPENSE; isSummaryEntry = false },
                        label = { Text("مصرف") }
                    )
                    FilterChip(
                        selected = txType == TransactionType.INCOME || txType == TransactionType.DAILY_SUMMARY_INCOME,
                        onClick = { txType = TransactionType.INCOME },
                        label = { Text("درآمد") }
                    )
                    if (spaceId == "space_business") {
                        FilterChip(
                            selected = txType == TransactionType.CAPITAL_CONTRIBUTION,
                            onClick = { txType = TransactionType.CAPITAL_CONTRIBUTION; isSummaryEntry = false },
                            label = { Text("سرمایه") }
                        )
                    }
                }

                if (spaceId == "space_business" && (txType == TransactionType.INCOME || txType == TransactionType.DAILY_SUMMARY_INCOME)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isSummaryEntry,
                            onCheckedChange = {
                                isSummaryEntry = it
                                txType = if (it) TransactionType.DAILY_SUMMARY_INCOME else TransactionType.INCOME
                            }
                        )
                        Text("ثبت درآمد تجمیعی پایان روز", style = MaterialTheme.typography.bodySmall)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("عنوان تراکنش") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_title_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("مبلغ (${prefs.defaultCurrency})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                )

                Text("حساب مالی:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    spaceAccounts.take(3).forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name, maxLines = 1) }
                        )
                    }
                }

                if (filteredCategories.isNotEmpty() && txType != TransactionType.CAPITAL_CONTRIBUTION) {
                    Text("دسته‌بندی:", style = MaterialTheme.typography.labelMedium)
                    Column {
                        filteredCategories.chunked(3).take(4).forEach { rowCats ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowCats.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategoryId == cat.id,
                                        onClick = { selectedCategoryId = cat.id },
                                        label = { Text(cat.name, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER, PaymentMethod.CARD).forEach { pm ->
                        FilterChip(
                            selected = paymentMethod == pm,
                            onClick = { paymentMethod = pm },
                            label = { Text(pm.labelFa) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(SolarHijriCalendar.formatFullDate(occurredAt, prefs.calendarSystem, prefs.usePersianDigits))
                }

                if (contacts.isNotEmpty()) {
                    var expandContacts by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expandContacts = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(contacts.find { it.id == selectedContactId }?.name ?: "شخص مرتبط (اختیاری)")
                        }
                        DropdownMenu(expanded = expandContacts, onDismissRequest = { expandContacts = false }) {
                            DropdownMenuItem(text = { Text("هیچ‌کدام") }, onClick = { selectedContactId = null; expandContacts = false })
                            contacts.forEach { c ->
                                DropdownMenuItem(text = { Text(c.name) }, onClick = { selectedContactId = c.id; expandContacts = false })
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات (اختیاری)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                errorMsg?.let {
                    Text(it, color = LocalSemanticColors.current.expense, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    val amt = PersianFormatter.parseAmountToMinor(amountText)
                    if (amt == null || amt <= 0L) {
                        errorMsg = "لطفاً مبلغ معتبر وارد کنید"
                        return@TextButton
                    }
                    onSave(
                        spaceId, selectedAccountId,
                        title.ifBlank { filteredCategories.find { it.id == selectedCategoryId }?.name ?: txType.labelFa },
                        txType, amt, selectedCategoryId, selectedContactId, paymentMethod, description, occurredAt, isSummaryEntry, true
                    )
                }) {
                    Text("پیش‌نویس")
                }
                Button(
                    onClick = {
                        val amt = PersianFormatter.parseAmountToMinor(amountText)
                        if (amt == null || amt <= 0L) {
                            errorMsg = "لطفاً مبلغ معتبر وارد کنید"
                            return@Button
                        }
                        if (selectedAccountId.isBlank()) {
                            errorMsg = "حساب مالی را انتخاب کنید"
                            return@Button
                        }
                        onSave(
                            spaceId, selectedAccountId,
                            title.ifBlank { filteredCategories.find { it.id == selectedCategoryId }?.name ?: txType.labelFa },
                            txType, amt, selectedCategoryId, selectedContactId, paymentMethod, description, occurredAt, isSummaryEntry, false
                        )
                    },
                    modifier = Modifier.testTag("save_tx_button")
                ) {
                    Text("ثبت نهایی")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لغو") }
        }
    )

    if (showDatePicker) {
        SolarHijriDatePickerDialog(
            initialMillis = occurredAt,
            calendarSystem = prefs.calendarSystem,
            usePersianDigits = prefs.usePersianDigits,
            onDateSelected = { occurredAt = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun TransferMoneyDialog(
    accounts: List<AccountEntity>,
    prefs: UserPreferences,
    initialOwnerWithdrawal: Boolean = false,
    onTransfer: (
        fromId: String,
        toId: String,
        amountMinor: Long,
        rateStr: String,
        title: String,
        desc: String,
        isOwnerWithdrawal: Boolean,
        isCapitalFromPersonal: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val active = accounts.filter { !it.isArchived }
    var fromId by remember {
        mutableStateOf(
            if (initialOwnerWithdrawal) active.firstOrNull { it.spaceId == "space_business" }?.id ?: active.firstOrNull()?.id.orEmpty()
            else active.firstOrNull()?.id.orEmpty()
        )
    }
    var toId by remember {
        mutableStateOf(
            if (initialOwnerWithdrawal) active.firstOrNull { it.spaceId == "space_personal" }?.id ?: active.lastOrNull()?.id.orEmpty()
            else active.firstOrNull { it.id != fromId }?.id ?: active.firstOrNull()?.id.orEmpty()
        )
    }
    var amountText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("1") }
    var title by remember { mutableStateOf(if (initialOwnerWithdrawal) "برداشت شخصی از صندوق مغازه" else "انتقال بین حساب‌ها") }
    var desc by remember { mutableStateOf("") }
    var isOwnerWithdrawal by remember { mutableStateOf(initialOwnerWithdrawal) }
    var isCapitalFromPersonal by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fromAcc = active.find { it.id == fromId }
    val toAcc = active.find { it.id == toId }
    val needsRate = fromAcc != null && toAcc != null && fromAcc.currency != toAcc.currency

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("انتقال وجه / برداشت شخصی", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("از حساب:", style = MaterialTheme.typography.labelMedium)
                active.forEach { acc ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { fromId = acc.id }
                    ) {
                        RadioButton(selected = fromId == acc.id, onClick = { fromId = acc.id })
                        Text("${acc.name} (${PersianFormatter.formatMoney(acc.currentBalanceMinor, acc.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)})")
                    }
                }
                HorizontalDivider()
                Text("به حساب:", style = MaterialTheme.typography.labelMedium)
                active.forEach { acc ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { toId = acc.id }
                    ) {
                        RadioButton(selected = toId == acc.id, onClick = { toId = acc.id })
                        Text("${acc.name} (${PersianFormatter.formatMoney(acc.currentBalanceMinor, acc.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)})")
                    }
                }

                if (fromAcc?.spaceId == "space_business" && toAcc?.spaceId == "space_personal") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isOwnerWithdrawal, onCheckedChange = { isOwnerWithdrawal = it })
                        Text("ثبت به عنوان برداشت شخصی مالک", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (fromAcc?.spaceId == "space_personal" && toAcc?.spaceId == "space_business") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isCapitalFromPersonal, onCheckedChange = { isCapitalFromPersonal = it })
                        Text("ثبت به عنوان سرمایه‌گذاری در مغازه", style = MaterialTheme.typography.bodySmall)
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("مبلغ انتقال") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (needsRate) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("نرخ تبدیل (${fromAcc?.currency} به ${toAcc?.currency})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (fromAcc != null) {
                    val amt = PersianFormatter.parseAmountToMinor(amountText) ?: 0L
                    if (amt > fromAcc.currentBalanceMinor) {
                        Text(
                            "هشدار: مبلغ انتقال از موجودی فعلی حساب مبدأ بیشتر است.",
                            color = LocalSemanticColors.current.warning,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                errorMsg?.let {
                    Text(it, color = LocalSemanticColors.current.expense, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = PersianFormatter.parseAmountToMinor(amountText)
                if (amt == null || amt <= 0L) {
                    errorMsg = "مبلغ معتبر وارد کنید"
                    return@Button
                }
                if (fromId == toId) {
                    errorMsg = "حساب مبدأ و مقصد باید متفاوت باشند"
                    return@Button
                }
                onTransfer(fromId, toId, amt, rateText, title, desc, isOwnerWithdrawal, isCapitalFromPersonal)
            }) {
                Text("انجام انتقال")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
fun DashboardCustomizationDialog(
    currentOrderCsv: String,
    hiddenCsv: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val labels = mapOf(
        "PRODUCTIVITY" to "خلاصه بهره‌وری و کارهای امروز",
        "PERSONAL_FINANCE" to "نمای مالی شخصی",
        "BUSINESS_FINANCE" to "نمای مالی مغازه",
        "RECENT_NOTES" to "یادداشت‌های سنجاق‌شده و اخیر",
        "DEBTS_SUMMARY" to "بدهی‌ها، طلب‌ها و سررسیدها"
    )
    var order by remember {
        mutableStateOf(
            currentOrderCsv.split(",").filter { it.isNotBlank() }
                .ifEmpty { labels.keys.toList() }
        )
    }
    var hidden by remember {
        mutableStateOf(hiddenCsv.split(",").filter { it.isNotBlank() }.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("شخصی‌سازی صفحه اصلی", style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(order) { key ->
                    val isVisible = !hidden.contains(key)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = isVisible,
                                onCheckedChange = { checked ->
                                    hidden = if (checked) hidden - key else hidden + key
                                }
                            )
                            Text(
                                labels[key] ?: key,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                val idx = order.indexOf(key)
                                if (idx > 0) {
                                    val mutable = order.toMutableList()
                                    mutable.add(idx - 1, mutable.removeAt(idx))
                                    order = mutable
                                }
                            }) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "بالا")
                            }
                            IconButton(onClick = {
                                val idx = order.indexOf(key)
                                if (idx < order.lastIndex) {
                                    val mutable = order.toMutableList()
                                    mutable.add(idx + 1, mutable.removeAt(idx))
                                    order = mutable
                                }
                            }) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "پایین")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(order.joinToString(","), hidden.joinToString(","))
                onDismiss()
            }) { Text("ذخیره چیدمان") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لغو") }
        }
    )
}
