package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.TransactionType
import com.example.ui.components.DashboardCustomizationDialog
import com.example.ui.components.QuickTransactionDialog
import com.example.ui.components.TransferMoneyDialog
import com.example.ui.screens.*
import com.example.ui.theme.HamedNoteTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.widget.HamedNoteWidgetProvider
import kotlinx.coroutines.launch

enum class MainTab(val labelFa: String, val icon: ImageVector, val testTag: String) {
    HOME("خانه", Icons.Default.Home, "nav_home"),
    NOTES("یادداشت‌ها", Icons.Default.Description, "nav_notes"),
    TASKS("کارها", Icons.Default.CheckCircle, "nav_tasks"),
    ACCOUNTING("حسابداری", Icons.Default.AccountBalanceWallet, "nav_accounting"),
    MORE("بیشتر", Icons.Default.Apps, "nav_more")
}

sealed interface SubRoute {
    data object None : SubRoute
    data object Search : SubRoute
    data object Calendar : SubRoute
    data object DebtsContacts : SubRoute
    data object BudgetsGoals : SubRoute
    data object Reports : SubRoute
    data object BusinessExtras : SubRoute
    data object BackupRestore : SubRoute
    data object Settings : SubRoute
    data object Help : SubRoute
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val widgetQuickAction = intent?.getStringExtra(HamedNoteWidgetProvider.EXTRA_QUICK_ACTION)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val prefs = state.prefs

            // Enforce optional screenshot prevention
            LaunchedEffect(prefs.preventScreenshots) {
                if (prefs.preventScreenshots) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            HamedNoteTheme(
                themeMode = prefs.themeMode,
                accentPalette = prefs.accentPalette,
                fontScaleMultiplier = prefs.fontScaleMultiplier
            ) {
                when {
                    !prefs.onboardingCompleted -> {
                        OnboardingScreen(
                            isBusy = state.isBusy,
                            onComplete = { user, biz, cur, cal, pOpen, bOpen, bankName, bankOpen, pin, demo ->
                                viewModel.completeOnboarding(user, biz, cur, cal, pOpen, bOpen, bankName, bankOpen, pin, demo)
                            }
                        )
                    }
                    state.isLocked -> {
                        LockScreen(
                            biometricEnabled = prefs.biometricEnabled,
                            onVerifyPin = { viewModel.unlockWithPin(it) },
                            onRequestBiometric = { promptBiometricUnlock() }
                        )
                    }
                    else -> {
                        HamedNoteMainScaffold(
                            state = state,
                            viewModel = viewModel,
                            initialWidgetAction = widgetQuickAction
                        )
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    private fun promptBiometricUnlock() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val prompt = BiometricPrompt.Builder(this)
                .setTitle("ورود به حامد نوت")
                .setSubtitle("اثر انگشت یا چهره خود را تأیید کنید")
                .setNegativeButton("استفاده از رمز", mainExecutor) { _, _ -> }
                .build()
            prompt.authenticate(
                CancellationSignal(),
                mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        viewModel.unlockWithBiometric()
                    }
                }
            )
        }
    }
}

@Composable
private fun HamedNoteMainScaffold(
    state: com.example.ui.viewmodel.HamedNoteUiState,
    viewModel: MainViewModel,
    initialWidgetAction: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var subRoute by remember { mutableStateOf<SubRoute>(SubRoute.None) }
    var accountingInitialSpace by remember { mutableStateOf("space_personal") }
    var editingNoteId by remember { mutableStateOf<String?>(null) }
    var openNewTaskDialog by remember { mutableStateOf(false) }

    var showQuickActionSheet by remember { mutableStateOf(false) }
    var quickTxDialogArgs by remember { mutableStateOf<Pair<String, TransactionType>?>(null) }
    var showQuickTransferDialog by remember { mutableStateOf(false) }
    var showCustomizeDashboard by remember { mutableStateOf(false) }

    // Request POST_NOTIFICATIONS politely on Android 13+ once after onboarding
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        when (initialWidgetAction) {
            HamedNoteWidgetProvider.ACTION_QUICK_NOTE -> {
                currentTab = MainTab.NOTES
                editingNoteId = "NEW"
            }
            HamedNoteWidgetProvider.ACTION_QUICK_EXPENSE -> {
                quickTxDialogArgs = "space_personal" to TransactionType.EXPENSE
            }
        }
    }

    LaunchedEffect(state.statusMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    // Handle sub-routes cleanly
    when (subRoute) {
        SubRoute.Search -> {
            SearchScreen(
                state = state,
                onBack = { subRoute = SubRoute.None },
                onOpenNote = { noteId ->
                    subRoute = SubRoute.None
                    currentTab = MainTab.NOTES
                    editingNoteId = noteId
                }
            )
            return
        }
        SubRoute.DebtsContacts -> {
            DebtsContactsScreen(state = state, viewModel = viewModel, onBack = { subRoute = SubRoute.None })
            return
        }
        SubRoute.BudgetsGoals -> {
            BudgetsGoalsScreen(state = state, viewModel = viewModel, onBack = { subRoute = SubRoute.None })
            return
        }
        SubRoute.Reports -> {
            ReportsScreen(state = state, viewModel = viewModel, onBack = { subRoute = SubRoute.None })
            return
        }
        SubRoute.BusinessExtras -> {
            BusinessExtrasScreen(state = state, viewModel = viewModel, onBack = { subRoute = SubRoute.None })
            return
        }
        SubRoute.BackupRestore -> {
            BackupRestoreScreen(state = state, viewModel = viewModel, onBack = { subRoute = SubRoute.None })
            return
        }
        SubRoute.Settings -> {
            SettingsScreen(state = state, viewModel = viewModel, onBack = { subRoute = SubRoute.None })
            return
        }
        SubRoute.Help -> {
            HelpUserGuideScreen(onBack = { subRoute = SubRoute.None })
            return
        }
        SubRoute.Calendar -> {
            // Rendered inside scaffold or dedicated view with back
        }
        SubRoute.None -> {}
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp
        val showChrome = !(currentTab == MainTab.NOTES && editingNoteId != null) && subRoute == SubRoute.None

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isWide && showChrome) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab; subRoute = SubRoute.None },
                                icon = { Icon(tab.icon, contentDescription = tab.labelFa) },
                                label = { Text(tab.labelFa) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (showChrome) {
                    FloatingActionButton(
                        onClick = { showQuickActionSheet = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("quick_action_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "ایجاد سریع")
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isWide && showChrome) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab; subRoute = SubRoute.None },
                                icon = { Icon(tab.icon, contentDescription = tab.labelFa) },
                                label = { Text(tab.labelFa) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (subRoute == SubRoute.Calendar) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                IconButton(onClick = { subRoute = SubRoute.None }) {
                                    Icon(Icons.Default.ArrowForward, contentDescription = "بازگشت")
                                }
                                Text("تقویم یکپارچه", style = MaterialTheme.typography.titleLarge)
                            }
                            CalendarScreen(
                                state = state,
                                onChangeCalendarSystem = { sys ->
                                    scope.launch { viewModel.settingsStore.setCalendarSystem(sys) }
                                },
                                onQuickAddTask = {
                                    subRoute = SubRoute.None
                                    currentTab = MainTab.TASKS
                                    openNewTaskDialog = true
                                },
                                onQuickAddTx = {
                                    quickTxDialogArgs = "space_personal" to TransactionType.EXPENSE
                                }
                            )
                        }
                    } else {
                        when (currentTab) {
                            MainTab.HOME -> HomeScreen(
                                state = state,
                                onToggleHideAmounts = { viewModel.toggleHideAmounts() },
                                onToggleTask = { id, done -> viewModel.toggleTaskCompleted(id, done) },
                                onOpenNote = { noteId ->
                                    currentTab = MainTab.NOTES
                                    editingNoteId = noteId
                                },
                                onNavigateToTasks = { currentTab = MainTab.TASKS },
                                onNavigateToNotes = { currentTab = MainTab.NOTES },
                                onNavigateToAccounting = { spaceId ->
                                    accountingInitialSpace = spaceId
                                    currentTab = MainTab.ACCOUNTING
                                },
                                onNavigateToDebts = { subRoute = SubRoute.DebtsContacts },
                                onNavigateToSearch = { subRoute = SubRoute.Search },
                                onOpenCustomize = { showCustomizeDashboard = true }
                            )

                            MainTab.NOTES -> NotesScreen(
                                state = state,
                                viewModel = viewModel,
                                editingNoteId = editingNoteId,
                                onOpenNote = { editingNoteId = it },
                                onCloseEditor = { editingNoteId = null }
                            )

                            MainTab.TASKS -> TasksScreen(
                                state = state,
                                viewModel = viewModel,
                                showNewTaskDialogExternal = openNewTaskDialog,
                                onDismissExternalDialog = { openNewTaskDialog = false }
                            )

                            MainTab.ACCOUNTING -> AccountingScreen(
                                state = state,
                                viewModel = viewModel,
                                initialSpaceId = accountingInitialSpace,
                                onNavigateToDebts = { subRoute = SubRoute.DebtsContacts },
                                onNavigateToBudgets = { subRoute = SubRoute.BudgetsGoals },
                                onNavigateToReports = { subRoute = SubRoute.Reports },
                                onNavigateToBusinessExtras = { subRoute = SubRoute.BusinessExtras }
                            )

                            MainTab.MORE -> MoreHubScreen(
                                state = state,
                                onOpenCalendar = { subRoute = SubRoute.Calendar },
                                onOpenDebts = { subRoute = SubRoute.DebtsContacts },
                                onOpenBudgets = { subRoute = SubRoute.BudgetsGoals },
                                onOpenReports = { subRoute = SubRoute.Reports },
                                onOpenBusinessExtras = { subRoute = SubRoute.BusinessExtras },
                                onOpenBackup = { subRoute = SubRoute.BackupRestore },
                                onOpenSettings = { subRoute = SubRoute.Settings },
                                onOpenHelp = { subRoute = SubRoute.Help }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQuickActionSheet) {
        QuickActionMenuDialog(
            onDismiss = { showQuickActionSheet = false },
            onNewNote = {
                showQuickActionSheet = false
                subRoute = SubRoute.None
                currentTab = MainTab.NOTES
                editingNoteId = "NEW"
            },
            onNewTask = {
                showQuickActionSheet = false
                subRoute = SubRoute.None
                currentTab = MainTab.TASKS
                openNewTaskDialog = true
            },
            onPersonalIncome = {
                showQuickActionSheet = false
                quickTxDialogArgs = "space_personal" to TransactionType.INCOME
            },
            onPersonalExpense = {
                showQuickActionSheet = false
                quickTxDialogArgs = "space_personal" to TransactionType.EXPENSE
            },
            onBusinessIncome = {
                showQuickActionSheet = false
                quickTxDialogArgs = "space_business" to TransactionType.INCOME
            },
            onBusinessExpense = {
                showQuickActionSheet = false
                quickTxDialogArgs = "space_business" to TransactionType.EXPENSE
            },
            onTransfer = {
                showQuickActionSheet = false
                showQuickTransferDialog = true
            },
            onDebt = {
                showQuickActionSheet = false
                subRoute = SubRoute.DebtsContacts
            }
        )
    }

    quickTxDialogArgs?.let { (spaceId, txType) ->
        QuickTransactionDialog(
            initialSpaceId = spaceId,
            initialType = txType,
            accounts = state.accounts,
            categories = state.categories,
            contacts = state.contacts,
            prefs = state.prefs,
            onSave = { sp, acc, title, type, amt, cat, contact, pm, desc, date, summary, draft ->
                viewModel.recordTransaction(sp, acc, title, type, amt, cat, contact, pm, "", desc, date, summary, draft)
                quickTxDialogArgs = null
            },
            onDismiss = { quickTxDialogArgs = null }
        )
    }

    if (showQuickTransferDialog) {
        TransferMoneyDialog(
            accounts = state.accounts,
            prefs = state.prefs,
            onTransfer = { fromId, toId, amt, rate, title, desc, draw, cap ->
                viewModel.transferMoney(fromId, toId, amt, rate, title, desc, draw, cap)
                showQuickTransferDialog = false
            },
            onDismiss = { showQuickTransferDialog = false }
        )
    }

    if (showCustomizeDashboard) {
        DashboardCustomizationDialog(
            currentOrderCsv = state.prefs.dashboardOrderCsv,
            hiddenCsv = state.prefs.hiddenDashboardSectionsCsv,
            onSave = { order, hidden ->
                scope.launch { viewModel.settingsStore.setDashboardLayout(order, hidden) }
            },
            onDismiss = { showCustomizeDashboard = false }
        )
    }
}

@Composable
private fun QuickActionMenuDialog(
    onDismiss: () -> Unit,
    onNewNote: () -> Unit,
    onNewTask: () -> Unit,
    onPersonalIncome: () -> Unit,
    onPersonalExpense: () -> Unit,
    onBusinessIncome: () -> Unit,
    onBusinessExpense: () -> Unit,
    onTransfer: () -> Unit,
    onDebt: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ایجاد سریع") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onNewNote, modifier = Modifier.weight(1f).testTag("qa_new_note")) { Text("یادداشت جدید") }
                    FilledTonalButton(onClick = onNewTask, modifier = Modifier.weight(1f).testTag("qa_new_task")) { Text("کار جدید") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onPersonalIncome, modifier = Modifier.weight(1f).testTag("qa_personal_income")) { Text("درآمد شخصی") }
                    FilledTonalButton(onClick = onPersonalExpense, modifier = Modifier.weight(1f).testTag("qa_personal_expense")) { Text("هزینه شخصی") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onBusinessIncome, modifier = Modifier.weight(1f).testTag("qa_business_income")) { Text("درآمد مغازه") }
                    FilledTonalButton(onClick = onBusinessExpense, modifier = Modifier.weight(1f).testTag("qa_business_expense")) { Text("هزینه مغازه") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onTransfer, modifier = Modifier.weight(1f).testTag("qa_transfer")) { Text("انتقال وجه") }
                    OutlinedButton(onClick = onDebt, modifier = Modifier.weight(1f).testTag("qa_debt")) { Text("بدهی / طلب") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
