package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ForwardToInbox
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.firebase.FirestoreProvider
import com.example.core.model.UiState
import com.example.core.prefs.ThemeMode
import com.example.core.prefs.ThemePreferences
import com.example.features.auth.AuthScreen
import com.example.features.auth.authStateFlow
import com.example.features.auth.signOutUser
import com.example.features.budgets.BudgetRepository
import com.example.features.budgets.BudgetsScreen
import com.example.features.categories.CategoryManagerSheet
import com.example.features.categories.CategoryRepository
import com.example.features.expenses.Expense
import com.example.features.expenses.ExpenseFormSheet
import com.example.features.expenses.ExpenseRepository
import com.example.features.expenses.HomeScreen
import com.example.features.reports.ReportsScreen
import com.example.features.statements.ResendDeliveryResult
import com.example.features.statements.ResendEmailService
import com.example.features.statements.StatementCenterSheet
import com.example.features.statements.StatementDispatchResult
import com.example.features.statements.StatementDispatcher
import com.example.features.statements.StatementRepository
import com.example.ui.theme.PaisaFlowTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        route = "home",
        labelRes = R.string.nav_expenses,
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet
    ),
    REPORTS(
        route = "reports",
        labelRes = R.string.nav_reports,
        selectedIcon = Icons.Rounded.PieChart,
        unselectedIcon = Icons.Outlined.PieChart
    ),
    BUDGETS(
        route = "budgets",
        labelRes = R.string.nav_budgets,
        selectedIcon = Icons.Rounded.TrackChanges,
        unselectedIcon = Icons.Outlined.TrackChanges
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context) }
            val themeMode by themePrefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()

            PaisaFlowTheme(darkTheme = darkTheme) {
                PaisaFlowRoot(
                    themeMode = themeMode,
                    onCycleThemeMode = {
                        scope.launch { themePrefs.setThemeMode(themeMode.next()) }
                    }
                )
            }
        }
    }
}

@Composable
private fun PaisaFlowRoot(
    themeMode: ThemeMode,
    onCycleThemeMode: () -> Unit
) {
    val context = LocalContext.current
    val firebaseReady = remember(context) {
        runCatching {
            FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)
    }

    if (!firebaseReady) {
        FirebaseConfigMissingScreen()
        return
    }

    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        // Key composition & ViewModel by uid so sign-out or account switches cleanly dispose listeners
        key(user.uid) {
            PaisaFlowMainShell(
                currentUser = user,
                themeMode = themeMode,
                onCycleThemeMode = onCycleThemeMode
            )
        }
    }
}

@Composable
private fun FirebaseConfigMissingScreen() {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Text(
                        text = "Firebase Config Missing",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "This APK was built without app/google-services.json, so Firebase Authentication and Cloud Firestore could not initialize.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "How to fix for GitHub APK builds:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "1. Open Firebase Console → Project Settings → Your apps → download google-services.json.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "2. In GitHub, open Settings → Secrets and variables → Actions → add GOOGLE_SERVICES_JSON with that file's contents.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "3. Re-run the Android CI/CD workflow and install the newly built APK.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaisaFlowMainShell(
    currentUser: FirebaseUser,
    themeMode: ThemeMode,
    onCycleThemeMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreProvider.getDatabase(app)
                MainViewModel(
                    expenseRepository = ExpenseRepository(db),
                    categoryRepository = CategoryRepository(db),
                    budgetRepository = BudgetRepository(db),
                    statementRepository = StatementRepository(db),
                    currentUserId = currentUser.uid,
                    userEmail = currentUser.email.orEmpty()
                )
            }
        }
    )

    val uiState by viewModel.dashboardState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showExpenseForm by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var showStatementSheet by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val dispatchStatementViaApp: (
        com.example.features.statements.MonthlyStatementReport,
        String,
        Boolean,
        Boolean,
        Boolean
    ) -> Unit = { report, recipient, attachPdf, includeBudgets, includeTransactions ->
        val result = StatementDispatcher.launchEmailStatement(
            context = context,
            report = report,
            recipientEmail = recipient,
            accountName = currentUser.displayName,
            attachPdf = attachPdf,
            includeBudgets = includeBudgets,
            includeTransactions = includeTransactions
        )
        if (result is StatementDispatchResult.LaunchedEmail && report.completedMonth != null) {
            viewModel.markStatementSent(report.completedMonth)
        }
        scope.launch {
            val msg = when (result) {
                is StatementDispatchResult.LaunchedEmail ->
                    if (result.withPdf) "PDF statement prepared for ${result.recipient}"
                    else "Email summary prepared for ${result.recipient}"
                is StatementDispatchResult.CopiedFallback -> result.message
                is StatementDispatchResult.Failed -> result.message
            }
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    val sendStatementViaResend: (
        com.example.features.statements.MonthlyStatementReport,
        String,
        Boolean,
        Boolean,
        Boolean,
        (ResendDeliveryResult) -> Unit
    ) -> Unit = { report, recipient, attachPdf, includeBudgets, includeTransactions, onComplete ->
        scope.launch {
            val result = ResendEmailService.sendStatementEmail(
                context = context,
                report = report,
                recipientEmail = recipient,
                accountName = currentUser.displayName,
                attachPdf = attachPdf,
                includeBudgets = includeBudgets,
                includeTransactions = includeTransactions
            )
            if (result is ResendDeliveryResult.Sent && report.completedMonth != null) {
                viewModel.markStatementSent(report.completedMonth)
            }
            onComplete(result)
            val snackbarMsg = when (result) {
                is ResendDeliveryResult.Sent ->
                    if (result.withPdf) "Statement & PDF emailed to ${result.recipient}"
                    else "Statement emailed to ${result.recipient}"
                is ResendDeliveryResult.NotConfigured -> result.message
                is ResendDeliveryResult.Failed -> result.message
            }
            snackbarHostState.showSnackbar(snackbarMsg, duration = SnackbarDuration.Long)
        }
    }

    // Return to Home tab on system back press from secondary tabs
    BackHandler(enabled = activeTab != AppTab.HOME) {
        activeTab = AppTab.HOME
    }

    val themeIcon = when (themeMode) {
        ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
        ThemeMode.LIGHT -> Icons.Rounded.LightMode
        ThemeMode.DARK -> Icons.Rounded.DarkMode
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CurrencyRupee,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showStatementSheet = true },
                            modifier = Modifier.testTag("top_statement_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ForwardToInbox,
                                contentDescription = stringResource(R.string.cd_email_statement)
                            )
                        }
                        IconButton(
                            onClick = onCycleThemeMode,
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = themeIcon,
                                contentDescription = stringResource(R.string.cd_theme_toggle)
                            )
                        }
                        IconButton(
                            onClick = { showCategorySheet = true },
                            modifier = Modifier.testTag("top_categories_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = stringResource(R.string.action_manage_categories)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showAccountMenu = true },
                                modifier = Modifier.testTag("account_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = stringResource(R.string.cd_account_menu)
                                )
                            }
                            DropdownMenu(
                                expanded = showAccountMenu,
                                onDismissRequest = { showAccountMenu = false }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    val primaryIdentity = currentUser.displayName?.takeIf { it.isNotBlank() }
                                        ?: currentUser.phoneNumber?.takeIf { it.isNotBlank() }
                                        ?: "Signed in"
                                    val secondaryIdentity = currentUser.email?.takeIf { it.isNotBlank() }
                                        ?: currentUser.phoneNumber?.takeIf { it.isNotBlank() && it != primaryIdentity }
                                    Text(
                                        text = primaryIdentity,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    secondaryIdentity?.let { subtitle ->
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Theme: ${themeMode.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.auth_sign_out)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        signOutUser(credentialManager, scope)
                                    },
                                    modifier = Modifier.testTag("sign_out_menu_item")
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingExpense = null
                        showExpenseForm = true
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null
                        )
                    },
                    text = { Text(stringResource(R.string.action_add_expense)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_expense_fab")
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_tab_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                    ) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator()
                                        Text(
                                            text = "Syncing your ledger…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "Unable to sync ledger",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = state.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val dashboard = state.data
                                when (activeTab) {
                                    AppTab.HOME -> {
                                        HomeScreen(
                                            dashboard = dashboard,
                                            onPreviousMonth = viewModel::selectPreviousMonth,
                                            onNextMonth = viewModel::selectNextMonth,
                                            onJumpToCurrentMonth = viewModel::selectCurrentMonth,
                                            onAddExpenseClick = {
                                                editingExpense = null
                                                showExpenseForm = true
                                            },
                                            onEditExpense = { expense ->
                                                editingExpense = expense
                                                showExpenseForm = true
                                            },
                                            onDeleteExpense = { deleted ->
                                                viewModel.deleteExpense(deleted) { res ->
                                                    scope.launch {
                                                        if (res.isSuccess) {
                                                            snackbarHostState.currentSnackbarData?.dismiss()
                                                            val result = snackbarHostState.showSnackbar(
                                                                message = "Expense deleted",
                                                                actionLabel = "Undo",
                                                                duration = SnackbarDuration.Short
                                                            )
                                                            if (result == SnackbarResult.ActionPerformed) {
                                                                viewModel.restoreExpense(deleted)
                                                            }
                                                        } else {
                                                            snackbarHostState.showSnackbar(
                                                                message = res.exceptionOrNull()?.localizedMessage
                                                                    ?: "Failed to delete expense"
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                            onManageCategories = { showCategorySheet = true },
                                            onSendAutoStatement = { readyMonth ->
                                                val settings = dashboard.statementSettings.settings
                                                val report = viewModel.buildStatementReport(readyMonth)
                                                val recipient = settings.recipientEmail.ifBlank { currentUser.email.orEmpty() }
                                                if (ResendEmailService.isConfigured()) {
                                                    sendStatementViaResend(
                                                        report,
                                                        recipient,
                                                        true,
                                                        settings.includeBudgets,
                                                        settings.includeTransactions
                                                    ) {}
                                                } else {
                                                    dispatchStatementViaApp(
                                                        report,
                                                        recipient,
                                                        true,
                                                        settings.includeBudgets,
                                                        settings.includeTransactions
                                                    )
                                                }
                                            },
                                            onDismissAutoStatement = viewModel::dismissAutoStatementBanner
                                        )
                                    }

                                    AppTab.REPORTS -> {
                                        ReportsScreen(
                                            dashboard = dashboard,
                                            onPreviousMonth = viewModel::selectPreviousMonth,
                                            onNextMonth = viewModel::selectNextMonth,
                                            onJumpToCurrentMonth = viewModel::selectCurrentMonth,
                                            onSelectMonth = viewModel::selectMonth,
                                            onOpenStatementCenter = { showStatementSheet = true }
                                        )
                                    }

                                    AppTab.BUDGETS -> {
                                        BudgetsScreen(
                                            dashboard = dashboard,
                                            onPreviousMonth = viewModel::selectPreviousMonth,
                                            onNextMonth = viewModel::selectNextMonth,
                                            onJumpToCurrentMonth = viewModel::selectCurrentMonth,
                                            onSaveBudget = { catId, limitPaise, existsAlready, onDone ->
                                                viewModel.saveBudget(catId, limitPaise, existsAlready, onDone)
                                            },
                                            onRemoveBudget = { catId, onDone ->
                                                viewModel.removeBudget(catId, onDone)
                                            },
                                            onManageCategories = { showCategorySheet = true }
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

    val currentCategories = (uiState as? UiState.Success)?.data?.categories
        ?: com.example.features.categories.DefaultCategories.ALL

    if (showExpenseForm) {
        ExpenseFormSheet(
            editingExpense = editingExpense,
            categories = currentCategories,
            onOpenCategoryManager = { showCategorySheet = true },
            onSave = { editId, amountPaise, catId, dateMillis, note, method, onDone ->
                viewModel.saveExpense(editId, amountPaise, catId, dateMillis, note, method) { res ->
                    onDone(res)
                }
            },
            onDismiss = {
                showExpenseForm = false
                editingExpense = null
            }
        )
    }

    if (showCategorySheet) {
        CategoryManagerSheet(
            categories = currentCategories,
            onAddCategory = { name, iconKey, colorHex, onDone ->
                viewModel.addCustomCategory(name, iconKey, colorHex, onDone)
            },
            onDeleteCategory = { catId, onDone ->
                viewModel.deleteCustomCategory(catId, onDone)
            },
            onDismiss = { showCategorySheet = false }
        )
    }

    if (showStatementSheet) {
        val currentDash = (uiState as? UiState.Success)?.data
        val selectedMonth = currentDash?.selectedMonth ?: com.example.core.util.YearMonthKey.current()
        val settingsSnap = currentDash?.statementSettings
            ?: com.example.features.statements.StatementSettingsSnapshot(
                settings = com.example.features.statements.StatementSettings(
                    userId = currentUser.uid,
                    recipientEmail = currentUser.email.orEmpty()
                ),
                existsInFirestore = false
            )
        StatementCenterSheet(
            selectedMonth = selectedMonth,
            settingsSnapshot = settingsSnap,
            isResendConfigured = ResendEmailService.isConfigured(),
            buildReportForMonth = viewModel::buildStatementReport,
            buildReportForRange = { start, end, label, slug, multi ->
                viewModel.buildStatementReportForRange(start, end, label, slug, multi)
            },
            onSendViaResend = sendStatementViaResend,
            onDispatchEmailApp = dispatchStatementViaApp,
            onSaveSchedule = { email, autoEnabled, day, incTx, incBudgets, onDone ->
                viewModel.saveStatementSchedule(email, autoEnabled, day, incTx, incBudgets, onDone)
            },
            onDismiss = { showStatementSheet = false }
        )
    }
}
