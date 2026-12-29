package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.data.local.entity.ContactEntity
import com.example.data.local.entity.DebtEntity
import com.example.domain.model.ContactRole
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.SemanticStatusChip
import com.example.ui.components.SolarHijriDatePickerDialog
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtsContactsScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current

    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Debts & Receivables, 1 = Contacts
    var directionFilter by remember { mutableStateOf<DebtDirection?>(null) }
    var showNewDebtDialog by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<DebtEntity?>(null) }
    var showNewContactDialog by remember { mutableStateOf(false) }
    var selectedContactStatement by remember { mutableStateOf<ContactEntity?>(null) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.importDeviceContacts(context.contentResolver)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("بدهی‌ها، طلب‌ها و اشخاص") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (tabIndex == 0) showNewDebtDialog = true else showNewContactDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "افزودن")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("بدهی‌ها و طلب‌ها") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("اشخاص و مشتریان") })
            }
            Spacer(Modifier.height(10.dp))

            if (tabIndex == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = directionFilter == null, onClick = { directionFilter = null }, label = { Text("همه") })
                    FilterChip(selected = directionFilter == DebtDirection.DEBT_OWED_BY_ME, onClick = { directionFilter = DebtDirection.DEBT_OWED_BY_ME }, label = { Text("بدهی‌های من") })
                    FilterChip(selected = directionFilter == DebtDirection.RECEIVABLE_OWED_TO_ME, onClick = { directionFilter = DebtDirection.RECEIVABLE_OWED_TO_ME }, label = { Text("طلب‌های من") })
                }
                Spacer(Modifier.height(8.dp))

                val list = state.debts.filter { directionFilter == null || it.direction == directionFilter!!.name }
                if (list.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "بدهی یا طلبی ثبت نشده",
                        subtitle = "قرض‌ها، خریدهای نسیه، فروش نسیه و اقساط را بدون تکراری شدن در درآمد و هزینه مدیریت کنید.",
                        actionLabel = "ثبت بدهی / طلب",
                        onAction = { showNewDebtDialog = true }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                        items(list, key = { it.id }) { debt ->
                            val dir = DebtDirection.valueOf(debt.direction)
                            val st = DebtStatus.valueOf(debt.status)
                            val remaining = debt.originalAmountMinor - debt.paidAmountMinor
                            Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(debt.personName, style = MaterialTheme.typography.titleMedium)
                                        SemanticStatusChip(
                                            label = st.labelFa,
                                            icon = if (st == DebtStatus.SETTLED) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                            color = when (st) {
                                                DebtStatus.SETTLED -> semantic.income
                                                DebtStatus.OVERDUE -> semantic.expense
                                                else -> semantic.warning
                                            },
                                            backgroundColor = when (st) {
                                                DebtStatus.SETTLED -> semantic.incomeBg
                                                DebtStatus.OVERDUE -> semantic.expenseBg
                                                else -> semantic.warningBg
                                            }
                                        )
                                    }
                                    Text(dir.labelFa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text("اصل مبلغ: ${PersianFormatter.formatMoney(debt.originalAmountMinor, debt.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}")
                                        Text(
                                            "باقی‌مانده: ${PersianFormatter.formatMoney(remaining, debt.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}",
                                            color = if (dir == DebtDirection.DEBT_OWED_BY_ME) semantic.expense else semantic.income,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    debt.dueAt?.let { due ->
                                        Text(
                                            "سررسید: ${SolarHijriCalendar.formatShortDate(due, prefs.calendarSystem, prefs.usePersianDigits)}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    if (remaining > 0L) {
                                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                            FilledTonalButton(onClick = { repayTarget = debt }) {
                                                Text(if (dir == DebtDirection.DEBT_OWED_BY_ME) "پرداخت قسط / تسویه" else "دریافت قسط / تسویه")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                var contactQuery by remember { mutableStateOf("") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = contactQuery,
                        onValueChange = { contactQuery = it },
                        placeholder = { Text("جستجوی شخص...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
                        if (granted) viewModel.importDeviceContacts(context.contentResolver)
                        else contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }) {
                        Text("از گوشی")
                    }
                }
                Spacer(Modifier.height(8.dp))

                val contacts = state.contacts.filter {
                    contactQuery.isBlank() || PersianFormatter.containsNormalized(it.name, contactQuery) ||
                        PersianFormatter.containsNormalized(it.phone, contactQuery)
                }

                if (contacts.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.People,
                        title = "شخصی ثبت نشده است",
                        subtitle = "مشتریان، تأمین‌کنندگان، دوستان و طلبکاران خود را ثبت کنید تا صورت‌حساب کامل داشته باشید.",
                        actionLabel = "افزودن شخص جدید",
                        onAction = { showNewContactDialog = true }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(contacts, key = { it.id }) { contact ->
                            val personDebts = state.debts.filter { it.contactId == contact.id || it.personName == contact.name }
                            val netPos = personDebts.sumOf { d ->
                                val rem = d.originalAmountMinor - d.paidAmountMinor
                                if (d.direction == DebtDirection.RECEIVABLE_OWED_TO_ME.name) rem else -rem
                            }
                            Card(modifier = Modifier.fillMaxWidth().clickable { selectedContactStatement = contact }) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(14.dp)
                                ) {
                                    Column {
                                        Text(contact.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${ContactRole.valueOf(contact.role).labelFa} ${if (contact.phone.isNotBlank()) "• ${contact.phone}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    MoneyText(
                                        netPos,
                                        prefs.defaultCurrency,
                                        prefs,
                                        color = if (netPos >= 0) semantic.income else semantic.expense,
                                        showSign = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDebtDialog) {
        NewDebtDialog(
            state = state,
            onSave = { sp, contactId, personName, dir, amt, accId, affectCash, dueAt, inst, desc ->
                viewModel.registerDebt(sp, contactId, personName, dir, amt, prefs.defaultCurrency, accId, affectCash, dueAt, inst, desc)
                showNewDebtDialog = false
            },
            onDismiss = { showNewDebtDialog = false }
        )
    }

    repayTarget?.let { debt ->
        RepayDebtDialog(
            debt = debt,
            state = state,
            onRepay = { accId, principal, interest, note ->
                viewModel.repayDebt(debt.id, accId, principal, interest, note)
                repayTarget = null
            },
            onDismiss = { repayTarget = null }
        )
    }

    if (showNewContactDialog) {
        NewContactDialog(
            onSave = { viewModel.saveContact(it); showNewContactDialog = false },
            onDismiss = { showNewContactDialog = false }
        )
    }

    selectedContactStatement?.let { contact ->
        val personTx = state.transactions.filter { it.contactId == contact.id && !it.isDraft }
        AlertDialog(
            onDismissRequest = { selectedContactStatement = null },
            title = { Text("صورت‌حساب ${contact.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تلفن: ${contact.phone.ifBlank { "-" }}")
                    Text("آدرس: ${contact.address.ifBlank { "-" }}")
                    Text("تعداد تراکنش مرتبط: ${personTx.size}")
                    personTx.take(6).forEach { tx ->
                        Text("• ${tx.title}: ${PersianFormatter.formatMoney(tx.amountMinor, tx.currency, prefs.usePersianDigits, prefs.hideFinancialAmounts)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val file = viewModel.exportManager.exportFinancialReportPdf(
                            titleFa = "صورت‌حساب ${contact.name}",
                            businessName = prefs.businessName,
                            dateRangeLabel = "تمام سوابق",
                            transactions = personTx,
                            accounts = state.accounts.associateBy { it.id },
                            categories = state.categories.associateBy { it.id },
                            calendarSystem = prefs.calendarSystem,
                            usePersianDigits = prefs.usePersianDigits
                        )
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "چاپ یا ارسال صورت‌حساب PDF"))
                    }
                }) { Text("خروجی PDF") }
            },
            dismissButton = { TextButton(onClick = { selectedContactStatement = null }) { Text("بستن") } }
        )
    }
}

@Composable
private fun NewDebtDialog(
    state: HamedNoteUiState,
    onSave: (String, String?, String, DebtDirection, Long, String?, Boolean, Long?, Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var spaceId by remember { mutableStateOf("space_personal") }
    var direction by remember { mutableStateOf(DebtDirection.DEBT_OWED_BY_ME) }
    var personName by remember { mutableStateOf("") }
    var selectedContactId by remember { mutableStateOf<String?>(null) }
    var amountText by remember { mutableStateOf("") }
    var affectCash by remember { mutableStateOf(false) }
    var selectedAccId by remember(spaceId) {
        mutableStateOf(state.accounts.firstOrNull { !it.isArchived && it.spaceId == spaceId }?.id)
    }
    var dueAt by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت بدهی یا طلب جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = direction == DebtDirection.DEBT_OWED_BY_ME, onClick = { direction = DebtDirection.DEBT_OWED_BY_ME }, label = { Text("بدهی من") })
                    FilterChip(selected = direction == DebtDirection.RECEIVABLE_OWED_TO_ME, onClick = { direction = DebtDirection.RECEIVABLE_OWED_TO_ME }, label = { Text("طلب من") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = spaceId == "space_personal", onClick = { spaceId = "space_personal" }, label = { Text("شخصی") })
                    FilterChip(selected = spaceId == "space_business", onClick = { spaceId = "space_business" }, label = { Text("مغازه") })
                }
                OutlinedTextField(value = personName, onValueChange = { personName = it }, label = { Text("نام شخص یا شرکت") }, singleLine = true)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("مبلغ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = affectCash, onCheckedChange = { affectCash = it })
                    Text("هم‌زمان روی موجودی حساب نقد/بانک اعمال شود", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(dueAt?.let { "سررسید: ${SolarHijriCalendar.formatShortDate(it, state.prefs.calendarSystem, state.prefs.usePersianDigits)}" } ?: "انتخاب تاریخ سررسید (اختیاری)")
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("توضیحات") })
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = PersianFormatter.parseAmountToMinor(amountText)
                if (personName.isNotBlank() && amt != null && amt > 0L) {
                    onSave(spaceId, selectedContactId, personName, direction, amt, selectedAccId, affectCash, dueAt, 1, desc)
                }
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )

    if (showDatePicker) {
        SolarHijriDatePickerDialog(
            initialMillis = dueAt ?: System.currentTimeMillis(),
            calendarSystem = state.prefs.calendarSystem,
            usePersianDigits = state.prefs.usePersianDigits,
            onDateSelected = { dueAt = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun RepayDebtDialog(
    debt: DebtEntity,
    state: HamedNoteUiState,
    onRepay: (accountId: String, principalMinor: Long, interestMinor: Long, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val remaining = debt.originalAmountMinor - debt.paidAmountMinor
    var principalText by remember { mutableStateOf(PersianFormatter.minorToEditableString(remaining)) }
    var interestText by remember { mutableStateOf("0") }
    var note by remember { mutableStateOf("") }
    val accounts = state.accounts.filter { !it.isArchived }
    var selectedAccId by remember { mutableStateOf(accounts.firstOrNull { it.spaceId == debt.spaceId }?.id ?: accounts.firstOrNull()?.id.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("پرداخت / تسویه با ${debt.personName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("باقی‌مانده فعلی: ${PersianFormatter.formatMoney(remaining, debt.currency, state.prefs.usePersianDigits)}")
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it },
                    label = { Text("مبلغ اصل پرداختی") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = interestText,
                    onValueChange = { interestText = it },
                    label = { Text("سود یا کارمزد (در صورت وجود، به عنوان هزینه ثبت می‌شود)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                accounts.take(3).forEach { acc ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { selectedAccId = acc.id }) {
                        RadioButton(selected = selectedAccId == acc.id, onClick = { selectedAccId = acc.id })
                        Text(acc.name)
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("توضیحات") })
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = PersianFormatter.parseAmountToMinor(principalText) ?: 0L
                val i = PersianFormatter.parseAmountToMinor(interestText) ?: 0L
                if (p > 0L && selectedAccId.isNotBlank()) {
                    onRepay(selectedAccId, p, i, note)
                }
            }) { Text("ثبت پرداخت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}

@Composable
private fun NewContactDialog(
    onSave: (ContactEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(ContactRole.CUSTOMER) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت شخص جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام کامل") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("شماره تماس") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("آدرس") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    ContactRole.entries.forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.labelFa) })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("یادداشت") })
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(ContactEntity(UUID.randomUUID().toString(), name.trim(), phone.trim(), address.trim(), role.name, notes.trim()))
                }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}
