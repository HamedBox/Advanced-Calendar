package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.calendar.CalendarSystem
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.CurrencyCode
import com.example.core.format.PersianFormatter
import com.example.core.security.SecurityManager
import com.example.data.backup.BackupPreview
import com.example.data.local.entity.FinancialSpaceEntity
import com.example.domain.model.AccentPalette
import com.example.domain.model.AppThemeMode
import com.example.domain.model.SpaceType
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HamedNoteUiState
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

@Composable
fun MoreHubScreen(
    state: HamedNoteUiState,
    onOpenCalendar: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenBusinessExtras: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Text("ابزارها و امکانات بیشتر", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 4.dp))
        }
        item {
            MoreMenuRow(Icons.Default.CalendarMonth, "تقویم هجری شمسی و میلادی", "مشاهده یادداشت‌ها، کارها، اقساط و رویدادها", onOpenCalendar)
        }
        item {
            MoreMenuRow(Icons.Default.People, "بدهی‌ها، طلب‌ها و اشخاص", "مدیریت قرض‌ها، مشتریان و صورت‌حساب اشخاص", onOpenDebts)
        }
        item {
            MoreMenuRow(Icons.Default.Savings, "بودجه‌بندی و اهداف پس‌انداز", "سقف هزینه‌های ماهانه و اهداف مالی", onOpenBudgets)
        }
        item {
            MoreMenuRow(Icons.Default.PieChart, "گزارش‌های مالی و خروجی PDF / اکسل", "نمودارها، جریان نقدی و خروجی گزارش", onOpenReports)
        }
        if (state.prefs.enableInventoryModule || state.prefs.enableAssetsModule || state.prefs.enableInvoicesModule) {
            item {
                MoreMenuRow(Icons.Default.Inventory2, "انبار کالا، دارایی و فاکتور مغازه", "ماژول‌های اختیاری کسب‌وکار", onOpenBusinessExtras)
            }
        }
        item {
            MoreMenuRow(Icons.Default.Backup, "پشتیبان‌گیری و بازیابی اطلاعات", "پشتیبان کامل محلی با رمزگذاری اختیاری", onOpenBackup, Modifier.testTag("more_backup_item"))
        }
        item {
            MoreMenuRow(Icons.Default.Settings, "تنظیمات و امنیت برنامه", "تم، فونت، تقویم، رمز عبور، ماژول‌ها و بررسی سلامت", onOpenSettings, Modifier.testTag("more_settings_item"))
        }
        item {
            MoreMenuRow(Icons.Default.HelpOutline, "راهنمای فارسی و درباره حامد نوت", "آموزش کار با بخش‌های مختلف و قوانین حسابداری", onOpenHelp)
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronLeft, contentDescription = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current

    var backupPassword by remember { mutableStateOf("") }
    var useEncryption by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingRestorePreview by remember { mutableStateOf<BackupPreview?>(null) }
    var restorePasswordInput by remember { mutableStateOf("") }
    var inspectError by remember { mutableStateOf<String?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            viewModel.createBackup(if (useEncryption) backupPassword else null, uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            scope.launch {
                runCatching { viewModel.inspectBackupUri(uri, null) }
                    .onSuccess { pendingRestorePreview = it; inspectError = it.errorMessageFa }
                    .onFailure { inspectError = it.message }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("پشتیبان‌گیری و بازیابی") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = semantic.warningBg)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("نکته بسیار مهم حفظ اطلاعات", style = MaterialTheme.typography.titleSmall, color = semantic.warning)
                        Text(
                            "تمام داده‌های حامد نوت به صورت کاملاً آفلاین روی حافظه همین گوشی ذخیره می‌شوند. در صورت پاک کردن برنامه یا مفقود شدن گوشی، بدون فایل پشتیبان خارجی اطلاعات قابل بازیابی نیستند.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Text("ساخت پشتیبان کامل (یادداشت‌ها، کارها، حساب‌ها، بدهی‌ها و پیوست‌ها)", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = useEncryption, onCheckedChange = { useEncryption = it })
                            Text("محافظت فایل پشتیبان با رمز عبور (AES-256)", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (useEncryption) {
                            OutlinedTextField(
                                value = backupPassword,
                                onValueChange = { backupPassword = it },
                                label = { Text("رمز عبور پشتیبان") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "هشدار: اگر رمز عبور فایل پشتیبان را فراموش کنید، بازیابی آن فایل غیرممکن خواهد بود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.expense
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = !state.isBusy && (!useEncryption || backupPassword.length >= 4),
                                onClick = { viewModel.createBackup(if (useEncryption) backupPassword else null, null) },
                                modifier = Modifier.weight(1f)
                            ) { Text("پشتیبان محلی") }
                            OutlinedButton(
                                enabled = !state.isBusy && (!useEncryption || backupPassword.length >= 4),
                                onClick = {
                                    val ext = if (useEncryption) "hnbak.enc" else "hnbak.zip"
                                    saveBackupLauncher.launch("hamed_note_backup_${System.currentTimeMillis()}.$ext")
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("ذخیره در پوشه دلخواه") }
                        }
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Text("بازیابی اطلاعات از فایل پشتیبان", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("انتخاب فایل پشتیبان جهت بررسی و بازیابی")
                        }
                    }
                }
            }

            if (state.backupHistory.isNotEmpty()) {
                item { Text("تاریخچه پشتیبان‌های داخلی", style = MaterialTheme.typography.titleSmall) }
                items(state.backupHistory.size) { idx ->
                    val meta = state.backupHistory[idx]
                    Card {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(meta.fileName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${SolarHijriCalendar.formatShortDate(meta.createdAt, prefs.calendarSystem, prefs.usePersianDigits)} • ${meta.recordCount} رکورد ${if (meta.isEncrypted) "• رمزگذاری‌شده" else ""}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!meta.isEncrypted && File(meta.filePath).exists()) {
                                TextButton(onClick = { viewModel.restoreFromLocalBackupFile(meta.filePath, null) }) {
                                    Text("بازیابی")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRestorePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = { pendingRestorePreview = null; pendingRestoreUri = null },
            title = { Text("بررسی و تأیید بازیابی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (preview.needsPassword) {
                        Text("این فایل پشتیبان رمزگذاری شده است. رمز عبور را وارد کنید:")
                        OutlinedTextField(
                            value = restorePasswordInput,
                            onValueChange = { restorePasswordInput = it },
                            label = { Text("رمز عبور پشتیبان") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true
                        )
                        Button(onClick = {
                            val uri = pendingRestoreUri ?: return@Button
                            scope.launch {
                                val updated = viewModel.inspectBackupUri(uri, restorePasswordInput)
                                pendingRestorePreview = updated
                                inspectError = updated.errorMessageFa
                            }
                        }) { Text("بررسی رمز") }
                    } else if (preview.isValid) {
                        Text("نسخه پشتیبان معتبر است:")
                        Text("• یادداشت‌ها: ${preview.notesCount}")
                        Text("• کارها: ${preview.tasksCount}")
                        Text("• حساب‌ها: ${preview.accountsCount}")
                        Text("• تراکنش‌ها: ${preview.transactionsCount}")
                        Text("• پیوست‌ها: ${preview.attachmentsCount}")
                        Text(
                            "توجه: اطلاعات فعلی جایگزین داده‌های این پشتیبان می‌شود (قبل از بازیابی یک پشتیبان ایمنی خودکار گرفته خواهد شد).",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.warning
                        )
                    }
                    inspectError?.let { Text(it, color = semantic.expense, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                if (preview.isValid) {
                    Button(onClick = {
                        val uri = pendingRestoreUri
                        if (uri != null) {
                            viewModel.restoreFromUri(uri, if (preview.isEncrypted) restorePasswordInput else null)
                        }
                        pendingRestorePreview = null
                        pendingRestoreUri = null
                    }) { Text("تأیید و بازیابی کامل") }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestorePreview = null; pendingRestoreUri = null }) { Text("انصراف") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: HamedNoteUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = state.prefs
    val semantic = LocalSemanticColors.current

    var userName by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var businessName by remember(prefs.businessName) { mutableStateOf(prefs.businessName) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showAddBusinessDialog by remember { mutableStateOf(false) }

    val dbSizeKb = remember {
        val f = context.getDatabasePath(com.example.data.local.HamedNoteDatabase.DATABASE_NAME)
        if (f.exists()) f.length() / 1024 else 0L
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تنظیمات کامل برنامه") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            // Profile & Business
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                        Text("پروفایل و مشخصات کسب‌وکار", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = userName, onValueChange = { userName = it }, label = { Text("نام کاربر") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("نام مغازه / کسب‌وکار") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(onClick = { scope.launch { viewModel.settingsStore.setProfile(userName, businessName) } }) {
                            Text("ذخیره مشخصات")
                        }
                    }
                }
            }

            // Appearance & Localization
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Text("ظاهر، تقویم و قالب‌بندی", style = MaterialTheme.typography.titleMedium)

                        Text("تم برنامه:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.themeMode == mode,
                                    onClick = { scope.launch { viewModel.settingsStore.setThemeMode(mode) } },
                                    label = { Text(mode.labelFa) }
                                )
                            }
                        }

                        Text("رنگ تاکیدی:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            AccentPalette.entries.forEach { pal ->
                                FilterChip(
                                    selected = prefs.accentPalette == pal,
                                    onClick = { scope.launch { viewModel.settingsStore.setAccentPalette(pal) } },
                                    label = { Text(pal.labelFa) }
                                )
                            }
                        }

                        Text("اندازه فونت:", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = prefs.fontScaleMultiplier,
                            onValueChange = { scope.launch { viewModel.settingsStore.setFontScale(it) } },
                            valueRange = 0.85f..1.25f,
                            steps = 3
                        )

                        Text("تقویم:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            CalendarSystem.entries.forEach { cal ->
                                FilterChip(
                                    selected = prefs.calendarSystem == cal,
                                    onClick = { scope.launch { viewModel.settingsStore.setCalendarSystem(cal) } },
                                    label = { Text(cal.displayNameFa) }
                                )
                            }
                        }

                        Text("واحد پول پیش‌فرض:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            CurrencyCode.entries.forEach { cur ->
                                FilterChip(
                                    selected = prefs.defaultCurrency == cur.code,
                                    onClick = { scope.launch { viewModel.settingsStore.setCurrency(cur.code) } },
                                    label = { Text(cur.labelFa) }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("نمایش اعداد با ارقام فارسی (۱۲۳)")
                            Switch(
                                checked = prefs.usePersianDigits,
                                onCheckedChange = { scope.launch { viewModel.settingsStore.setUsePersianDigits(it) } }
                            )
                        }
                    }
                }
            }

            // Security & Privacy
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                        Text("امنیت و حریم خصوصی", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("قفل برنامه با پین / رمز عبور")
                            Button(onClick = { showPinDialog = true }) {
                                Text(if (prefs.appLockEnabled) "تغییر / غیرفعال" else "تنظیم رمز")
                            }
                        }
                        if (prefs.appLockEnabled) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("باز کردن قفل با اثر انگشت")
                                Switch(checked = prefs.biometricEnabled, onCheckedChange = { scope.launch { viewModel.settingsStore.setBiometricEnabled(it) } })
                            }
                            OutlinedButton(onClick = { viewModel.lockNow() }, modifier = Modifier.fillMaxWidth()) {
                                Text("قفل کردن فوری برنامه")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("جلوگیری از گرفتن اسکرین‌شات")
                            Switch(checked = prefs.preventScreenshots, onCheckedChange = { scope.launch { viewModel.settingsStore.setPreventScreenshots(it) } })
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("حالت اعلان خصوصی (مخفی کردن متن اعلان)")
                            Switch(checked = prefs.privateNotifications, onCheckedChange = { scope.launch { viewModel.settingsStore.setPrivateNotifications(it) } })
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("فعال‌سازی اعلان‌ها و یادآورهای آفلاین")
                            Switch(checked = prefs.notificationsEnabled, onCheckedChange = { scope.launch { viewModel.settingsStore.setNotificationsEnabled(it) } })
                        }
                    }
                }
            }

            // Optional Modules
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                        Text("ماژول‌های اختیاری کسب‌وکار", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("مدیریت موجودی کالا (انبار ساده)")
                            Switch(checked = prefs.enableInventoryModule, onCheckedChange = {
                                scope.launch { viewModel.settingsStore.setModuleVisibility(it, prefs.enableAssetsModule, prefs.enableInvoicesModule, prefs.enableMultiBusiness) }
                            })
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("مدیریت دارایی‌های ثابت مغازه")
                            Switch(checked = prefs.enableAssetsModule, onCheckedChange = {
                                scope.launch { viewModel.settingsStore.setModuleVisibility(prefs.enableInventoryModule, it, prefs.enableInvoicesModule, prefs.enableMultiBusiness) }
                            })
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("صدور فاکتور مشتریان")
                            Switch(checked = prefs.enableInvoicesModule, onCheckedChange = {
                                scope.launch { viewModel.settingsStore.setModuleVisibility(prefs.enableInventoryModule, prefs.enableAssetsModule, it, prefs.enableMultiBusiness) }
                            })
                        }
                        OutlinedButton(onClick = { showAddBusinessDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("+ افزودن کسب‌وکار / مغازه دوم")
                        }
                    }
                }
            }

            // Diagnostics, Storage & Reset
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                        Text("سلامت پایگاه‌داده و فضای ذخیره‌سازی", style = MaterialTheme.typography.titleMedium)
                        Text("حجم فعلی پایگاه‌داده محلی: ${PersianFormatter.toPersianDigits(dbSizeKb.toString())} کیلوبایت", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { viewModel.runIntegrityCheck() }, modifier = Modifier.fillMaxWidth()) {
                            Text("بررسی سلامت و توازن دفتر کل")
                        }
                        state.integrityReport?.let { rep ->
                            Surface(
                                color = if (rep.isHealthy) semantic.incomeBg else semantic.expenseBg,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    rep.detailsFa.forEach { line ->
                                        Text("• $line", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        OutlinedButton(
                            onClick = { showResetDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.expense),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("بازنشانی کامل برنامه (حذف تمام اطلاعات)")
                        }
                    }
                }
            }

            // Audit logs preview
            if (state.auditLogs.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
                            Text("گزارش ممیزی تغییرات مالی", style = MaterialTheme.typography.titleMedium)
                            state.auditLogs.take(8).forEach { log ->
                                Text(
                                    "• ${log.summary} (${SolarHijriCalendar.formatShortDate(log.createdAt, prefs.calendarSystem, prefs.usePersianDigits)})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("تنظیم رمز عبور برنامه") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 12) newPin = it },
                    label = { Text("پین جدید (حداقل ۴ رقم)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (prefs.appLockEnabled) {
                        TextButton(onClick = {
                            scope.launch { viewModel.settingsStore.setPinCredentials("", "", false) }
                            showPinDialog = false
                        }) { Text("حذف قفل") }
                    }
                    Button(enabled = newPin.length >= 4, onClick = {
                        val salt = SecurityManager.generateSaltBase64()
                        val hash = SecurityManager.hashPinOrPassword(newPin, salt)
                        scope.launch { viewModel.settingsStore.setPinCredentials(hash, salt, true) }
                        showPinDialog = false
                    }) { Text("ذخیره رمز") }
                }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("لغو") } }
        )
    }

    if (showAddBusinessDialog) {
        var bizName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBusinessDialog = false },
            title = { Text("افزودن کسب‌وکار جدید") },
            text = { OutlinedTextField(value = bizName, onValueChange = { bizName = it }, label = { Text("نام کسب‌وکار جدید") }) },
            confirmButton = {
                Button(onClick = {
                    if (bizName.isNotBlank()) {
                        scope.launch {
                            viewModel.accountingRepo.createSpace(
                                FinancialSpaceEntity(UUID.randomUUID().toString(), bizName.trim(), SpaceType.BUSINESS.name)
                            )
                        }
                        showAddBusinessDialog = false
                    }
                }) { Text("ایجاد") }
            },
            dismissButton = { TextButton(onClick = { showAddBusinessDialog = false }) { Text("لغو") } }
        )
    }

    if (showResetDialog) {
        ConfirmDestructiveDialog(
            title = "بازنشانی کامل برنامه",
            message = "آیا مطمئن هستید؟ توصیه می‌کنیم ابتدا یک پشتیبان کامل بگیرید. تمام یادداشت‌ها، کارها و حساب‌های مالی پاک خواهند شد.",
            confirmLabel = "بازنشانی همه‌چیز",
            onConfirm = {
                viewModel.resetAllApplicationData()
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpUserGuideScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("راهنمای فارسی حامد نوت") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            item {
                GuideCard(
                    "۱. کارکرد کاملاً آفلاین و حفظ حریم خصوصی",
                    "حامد نوت هیچ دسترسی به اینترنت ندارد و تمام اطلاعات شما به صورت محلی روی دستگاه شما نگهداری می‌شود. برای امنیت بیشتر در بخش تنظیمات می‌توانید رمز عبور یا اثر انگشت فعال کنید و به صورت منظم پشتیبان کامل بگیرید."
                )
            }
            item {
                GuideCard(
                    "۲. تفکیک حسابداری شخصی و مغازه",
                    "حساب‌های شخصی و صندوق مغازه کاملاً از یکدیگر جدا هستند. اگر از صندوق مغازه برای مصارف شخصی پول بردارید، از گزینه «برداشت شخصی» استفاده کنید تا هزینه عملیاتی مغازه به اشتباه بالا نرود و در گزارش ترکیبی هم درآمد تکراری ایجاد نشود."
                )
            }
            item {
                GuideCard(
                    "۳. سرمایه، بدهی‌ها و نتیجه عملیات",
                    "سرمایه‌گذاری مالک در مغازه درآمد فروش محسوب نمی‌شود. همچنین پرداخت اصل بدهی هزینه جدید حساب نمی‌شود تا سود واقعی نقدی شما دقیق بماند."
                )
            }
            item {
                GuideCard(
                    "۴. یادداشت‌ها، چک‌لیست و کارهای روزانه",
                    "یادداشت‌ها به صورت خودکار ذخیره می‌شوند و می‌توانید هر مورد چک‌لیست را با یک لمس به «کار روزانه» تبدیل کنید. کارهای تکرارشونده پس از تکمیل، سابقه خود را حفظ کرده و به سررسید بعدی منتقل می‌شوند."
                )
            }
        }
    }
}

@Composable
private fun GuideCard(title: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
