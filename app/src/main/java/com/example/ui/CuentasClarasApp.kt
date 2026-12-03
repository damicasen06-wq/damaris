package com.example.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthHelper
import com.example.data.FinanceRepository
import com.example.data.UserPreferencesStore
import com.example.model.BankAccount
import com.example.model.ThemePreference
import com.example.model.TransactionType
import com.example.notifications.BankNotificationListenerService
import com.example.notifications.ReminderNotificationManager
import com.example.security.BiometricAuthHelper
import com.example.ui.screens.AccountsAndSecurityScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BiometricLockScreen
import com.example.ui.screens.CategoriesAndBudgetsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.TransactionFormSheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.CuentasClarasTheme
import com.example.util.BankCsvParser
import com.example.util.Formatters
import com.example.util.ParsedCsvTransaction
import com.example.util.PdfReportExporter
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.FinanceEvent
import com.example.viewmodel.FinanceViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "tab_dashboard"),
    TRANSACTIONS(R.string.nav_transactions, Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "tab_transactions"),
    ANALYTICS(R.string.nav_analytics, Icons.Rounded.Analytics, Icons.Outlined.Analytics, "tab_analytics"),
    CATEGORIES(R.string.nav_categories, Icons.Rounded.Category, Icons.Outlined.Category, "tab_categories"),
    ACCOUNTS(R.string.nav_accounts, Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance, "tab_accounts")
}

@Composable
fun CuentasClarasApp() {
    val context = LocalContext.current
    val prefsStore = remember(context) { UserPreferencesStore(context.applicationContext) }
    val themePreference by prefsStore.themePreference.collectAsStateWithLifecycle(initialValue = ThemePreference.DARK)
    val biometricLockEnabled by prefsStore.biometricLockEnabled.collectAsStateWithLifecycle(initialValue = false)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CuentasClarasTheme(themePreference = themePreference) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            val displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Usuario"
            key(uid) {
                BiometricAndSessionHost(
                    currentUserId = uid,
                    initialDisplayName = displayName,
                    biometricLockEnabled = biometricLockEnabled
                )
            }
        }
    }
}

@Composable
private fun BiometricAndSessionHost(
    currentUserId: String,
    initialDisplayName: String,
    biometricLockEnabled: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isUnlocked by remember(currentUserId, biometricLockEnabled) {
        mutableStateOf(!biometricLockEnabled)
    }
    var biometricError by remember { mutableStateOf<String?>(null) }

    fun launchBiometricPrompt() {
        val activity = context as? FragmentActivity
        if (activity == null || !BiometricAuthHelper.isDeviceAuthAvailable(context)) {
            isUnlocked = true
            return
        }
        BiometricAuthHelper.authenticate(
            activity = activity,
            onSuccess = {
                biometricError = null
                isUnlocked = true
            },
            onError = { msg ->
                biometricError = msg
            }
        )
    }

    LaunchedEffect(biometricLockEnabled, isUnlocked) {
        if (biometricLockEnabled && !isUnlocked) {
            launchBiometricPrompt()
        }
    }

    if (biometricLockEnabled && !isUnlocked) {
        BiometricLockScreen(
            errorText = biometricError,
            onUnlockClicked = { launchBiometricPrompt() },
            onSignOutClicked = {
                AuthHelper.signOut(credentialManager, scope)
            }
        )
    } else {
        AuthenticatedAppShell(
            currentUserId = currentUserId,
            initialDisplayName = initialDisplayName
        )
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    initialDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: FinanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FinanceViewModel(
                    repository = FinanceRepository(db),
                    preferencesStore = UserPreferencesStore(app),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
    val biometricLockEnabled by viewModel.biometricLockEnabled.collectAsStateWithLifecycle()
    val budgetAlertsEnabled by viewModel.budgetAlertsEnabled.collectAsStateWithLifecycle()
    val bankNotificationSyncEnabled by viewModel.bankNotificationSyncEnabled.collectAsStateWithLifecycle()
    val bankNotificationAutoRecord by viewModel.bankNotificationAutoRecord.collectAsStateWithLifecycle()
    val bankSyncTargetAccountId by viewModel.bankSyncTargetAccountId.collectAsStateWithLifecycle()
    val pendingBankNotifications by viewModel.pendingBankNotifications.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val typeFilter by viewModel.typeFilter.collectAsStateWithLifecycle()
    val categoryFilterId by viewModel.categoryFilterId.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var txSheetInitialType by remember { mutableStateOf<TransactionType?>(null) }

    // Notification permissions & Bank Notification Listener state
    var hasNotificationPermission by remember {
        mutableStateOf(ReminderNotificationManager.hasNotificationPermission(context))
    }
    var bankNotificationListenerGranted by remember {
        mutableStateOf(BankNotificationListenerService.isPermissionGranted(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = ReminderNotificationManager.hasNotificationPermission(context)
                bankNotificationListenerGranted = BankNotificationListenerService.isPermissionGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    // PDF SAF CreateDocument launcher
    var pendingPdfSummary by remember { mutableStateOf<DashboardSummary?>(null) }
    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val summary = pendingPdfSummary
        pendingPdfSummary = null
        if (uri != null && summary != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            PdfReportExporter.writePdf(summary, out)
                        } ?: error("No se pudo abrir el destino del archivo.")
                    }
                }
                result.fold(
                    onSuccess = { snackbarHostState.showSnackbar("Reporte PDF guardado correctamente") },
                    onFailure = { snackbarHostState.showSnackbar("Error al guardar PDF: ${it.localizedMessage}") }
                )
            }
        }
    }

    // CSV Bank Statement OpenDocument launcher
    var csvTargetAccount by remember { mutableStateOf<BankAccount?>(null) }
    var parsedCsvPreview by remember { mutableStateOf<Pair<BankAccount, List<ParsedCsvTransaction>>?>(null) }
    val csvOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val acc = csvTargetAccount
        csvTargetAccount = null
        if (uri != null && acc != null) {
            scope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BankCsvParser.parse(stream)
                        } ?: emptyList()
                    }
                }
                parsed.fold(
                    onSuccess = { rows ->
                        if (rows.isEmpty()) {
                            snackbarHostState.showSnackbar("No se detectaron movimientos válidos en el CSV.")
                        } else {
                            parsedCsvPreview = acc to rows
                        }
                    },
                    onFailure = {
                        snackbarHostState.showSnackbar("Error al leer el archivo CSV: ${it.localizedMessage}")
                    }
                )
            }
        }
    }

    // Handle snackbar events & budget notifications
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is FinanceEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is FinanceEvent.BudgetThresholdCrossed -> {
                    ReminderNotificationManager.showBudgetAlert(
                        context = context,
                        categoryName = event.categoryName,
                        spent = event.spent,
                        budget = event.budget,
                        currencyCode = event.currencyCode
                    )
                    snackbarHostState.showSnackbar(
                        "Alerta: ${event.categoryName} alcanzó ${Formatters.currency(event.spent, event.currencyCode)} de ${Formatters.currency(event.budget, event.currencyCode)}"
                    )
                }
            }
        }
    }

    BackHandler(enabled = currentTab != AppTab.DASHBOARD) {
        currentTab = AppTab.DASHBOARD
    }

    fun sharePdfReport(summary: DashboardSummary) {
        scope.launch {
            val fileResult = withContext(Dispatchers.IO) {
                runCatching { PdfReportExporter.exportToCacheFile(context, summary) }
            }
            fileResult.fold(
                onSuccess = { file ->
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Reporte Cuentas Claras ${summary.selectedMonthKey}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Compartir reporte PDF"))
                },
                onFailure = {
                    snackbarHostState.showSnackbar("Error al generar PDF: ${it.localizedMessage}")
                }
            )
        }
    }

    fun requestSavePdf(summary: DashboardSummary) {
        pendingPdfSummary = summary
        pdfCreateLauncher.launch("CuentasClaras_${summary.selectedMonthKey}.pdf")
    }

    // CSV Preview & Confirmation Dialog
    val previewPair = parsedCsvPreview
    val successSummary = (dashboardState as? UiState.Success)?.data
    if (previewPair != null && successSummary != null) {
        val (acc, rows) = previewPair
        val incomes = rows.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expenses = rows.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val currency = successSummary.profile?.currencyCode ?: "USD"
        AlertDialog(
            onDismissRequest = { parsedCsvPreview = null },
            title = { Text("Confirmar importación bancaria") },
            text = {
                Column {
                    Text("Cuenta: ${acc.name}")
                    Spacer(Modifier.height(6.dp))
                    Text("Movimientos detectados: ${rows.size}")
                    Text("Ingresos / Transferencias: +${Formatters.currency(incomes, currency)}")
                    Text("Egresos: -${Formatters.currency(expenses, currency)}")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Al confirmar, se sincronizarán y balancearán automáticamente en tu cuenta.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.importBankCsv(acc, rows, successSummary.categories)
                        parsedCsvPreview = null
                    }
                ) { Text("Sincronizar ahora") }
            },
            dismissButton = {
                TextButton(onClick = { parsedCsvPreview = null }) { Text("Cancelar") }
            }
        )
    }

    if (txSheetInitialType != null && successSummary != null) {
        TransactionFormSheet(
            initialType = txSheetInitialType!!,
            accounts = successSummary.accounts,
            categories = successSummary.categories,
            onDismiss = { txSheetInitialType = null },
            onSubmit = { title, amount, type, category, account, destAccount, counterparty, note, millis ->
                viewModel.addTransaction(title, amount, type, category, account, destAccount, counterparty, note, millis)
                txSheetInitialType = null
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (successSummary != null && (currentTab == AppTab.DASHBOARD || currentTab == AppTab.TRANSACTIONS)) {
                    FloatingActionButton(
                        onClick = { txSheetInitialType = TransactionType.EXPENSE },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("main_add_fab")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Registrar movimiento")
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.safeDrawingPadding()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = dashboardState) {
                        UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("No pudimos conectar con tus datos", style = MaterialTheme.typography.titleLarge)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            val summary = state.data
                            when (currentTab) {
                                AppTab.DASHBOARD -> DashboardScreen(
                                    summary = summary,
                                    themePreference = themePreference,
                                    pendingBankNotifications = pendingBankNotifications,
                                    onToggleTheme = {
                                        val next = if (themePreference == ThemePreference.LIGHT) {
                                            ThemePreference.DARK
                                        } else {
                                            ThemePreference.LIGHT
                                        }
                                        viewModel.setThemePreference(next)
                                    },
                                    onPreviousMonth = { viewModel.shiftMonth(-1) },
                                    onNextMonth = { viewModel.shiftMonth(1) },
                                    onQuickAdd = { txSheetInitialType = it },
                                    onOpenCsvImport = {
                                        val firstAcc = summary.accounts.firstOrNull()
                                        if (firstAcc != null) {
                                            csvTargetAccount = firstAcc
                                            csvOpenLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                                        } else {
                                            currentTab = AppTab.ACCOUNTS
                                        }
                                    },
                                    onOpenSearch = { currentTab = AppTab.TRANSACTIONS },
                                    onOpenAnalytics = { currentTab = AppTab.ANALYTICS },
                                    onOpenBudgets = { currentTab = AppTab.CATEGORIES },
                                    onOpenAccounts = { currentTab = AppTab.ACCOUNTS },
                                    onConfirmBankNotification = { notif ->
                                        val targetAcc = summary.accounts.firstOrNull { it.id == bankSyncTargetAccountId }
                                            ?: summary.accounts.firstOrNull()
                                        if (targetAcc != null) {
                                            viewModel.confirmPendingBankNotification(notif, targetAcc, summary.categories)
                                        } else {
                                            currentTab = AppTab.ACCOUNTS
                                        }
                                    },
                                    onDismissBankNotification = viewModel::dismissPendingBankNotification,
                                    onExportPdf = { requestSavePdf(summary) }
                                )

                                AppTab.TRANSACTIONS -> TransactionsScreen(
                                    summary = summary,
                                    searchQuery = searchQuery,
                                    typeFilter = typeFilter,
                                    categoryFilterId = categoryFilterId,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onTypeFilterChange = viewModel::updateTypeFilter,
                                    onCategoryFilterChange = viewModel::updateCategoryFilter,
                                    onPreviousMonth = { viewModel.shiftMonth(-1) },
                                    onNextMonth = { viewModel.shiftMonth(1) },
                                    onDeleteTransaction = { tx ->
                                        viewModel.deleteTransaction(tx, summary.accounts)
                                    }
                                )

                                AppTab.ANALYTICS -> AnalyticsScreen(
                                    summary = summary,
                                    onPreviousMonth = { viewModel.shiftMonth(-1) },
                                    onNextMonth = { viewModel.shiftMonth(1) },
                                    onSharePdf = { sharePdfReport(summary) },
                                    onSavePdf = { requestSavePdf(summary) }
                                )

                                AppTab.CATEGORIES -> CategoriesAndBudgetsScreen(
                                    summary = summary,
                                    onAddCategory = viewModel::addCategory,
                                    onUpdateCategoryBudget = { id, budget ->
                                        viewModel.updateCategoryBudget(id, budget)
                                    },
                                    onDeleteCategory = viewModel::deleteCategory
                                )

                                AppTab.ACCOUNTS -> AccountsAndSecurityScreen(
                                    summary = summary,
                                    themePreference = themePreference,
                                    biometricLockEnabled = biometricLockEnabled,
                                    biometricAvailable = BiometricAuthHelper.isDeviceAuthAvailable(context),
                                    budgetAlertsEnabled = budgetAlertsEnabled,
                                    hasNotificationPermission = hasNotificationPermission,
                                    bankNotificationListenerGranted = bankNotificationListenerGranted,
                                    bankNotificationSyncEnabled = bankNotificationSyncEnabled,
                                    bankNotificationAutoRecord = bankNotificationAutoRecord,
                                    bankSyncTargetAccountId = bankSyncTargetAccountId,
                                    onRequestNotificationPermission = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    onOpenNotificationListenerSettings = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                        }.onFailure {
                                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                        }
                                    },
                                    onToggleBankNotificationSync = viewModel::setBankNotificationSyncEnabled,
                                    onToggleBankNotificationAutoRecord = viewModel::setBankNotificationAutoRecord,
                                    onSelectBankSyncTargetAccount = viewModel::setBankSyncTargetAccountId,
                                    onSetThemePreference = viewModel::setThemePreference,
                                    onToggleBiometricLock = viewModel::setBiometricLockEnabled,
                                    onToggleBudgetAlerts = viewModel::setBudgetAlertsEnabled,
                                    onAddAccount = viewModel::addAccount,
                                    onDeleteAccount = viewModel::deleteAccount,
                                    onOpenCsvImportForAccount = { acc ->
                                        csvTargetAccount = acc
                                        csvOpenLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                                    },
                                    onAddReminder = viewModel::addReminder,
                                    onToggleReminder = viewModel::toggleReminder,
                                    onDeleteReminder = viewModel::deleteReminder,
                                    onTestNotification = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            ReminderNotificationManager.showReminderNotification(
                                                context = context,
                                                reminderId = "test_preview",
                                                title = "Cuentas Claras • Recordatorio activo",
                                                body = "Tus alertas de presupuestos y pagos mensuales están configuradas."
                                            )
                                        }
                                    },
                                    onUpdateProfilePrefs = viewModel::updateProfilePreferences,
                                    onSignOut = {
                                        AuthHelper.signOut(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
