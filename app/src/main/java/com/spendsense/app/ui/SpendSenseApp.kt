package com.spendsense.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.spendsense.app.data.Expense
import com.spendsense.app.data.ExpenseCategory
import com.spendsense.app.forecast.ForecastEngine
import com.spendsense.app.util.ParsedExpense
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    FORECAST("Forecast", Icons.Filled.DateRange),
    WALLET("Wallet", Icons.Filled.AccountBox),
    HISTORY("History", Icons.Filled.List)
}

/** A request to open the Add form: empty (quick add) or filled from shared text. */
data class PendingAdd(val draft: ParsedExpense?)

@Composable
fun SpendSenseApp(
    viewModel: AppViewModel,
    pendingAdd: PendingAdd? = null,
    onPendingAddHandled: () -> Unit = {}
) {
    val expenses by viewModel.expenses.collectAsState()
    val budget by viewModel.budget.collectAsState()
    val wallet by viewModel.wallet.collectAsState()
    val received by viewModel.received.collectAsState()

    var tab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var historyCategory by rememberSaveable { mutableStateOf<ExpenseCategory?>(null) }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var draftForSheet by remember { mutableStateOf<ParsedExpense?>(null) }
    var showBudgetDialog by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Ask once for notice permission, after the user has started using the app.
    LaunchedEffect(Unit) {
        if (expenses.isNotEmpty() && viewModel.shouldAskNotifications()) {
            viewModel.markNotificationsAsked()
            askForNotifications()
        }
    }

    // A share from another app or the quick-add shortcut opens the Add form.
    LaunchedEffect(pendingAdd) {
        val pending = pendingAdd ?: return@LaunchedEffect
        editingExpense = null
        draftForSheet = pending.draft
        showSheet = true
        onPendingAddHandled()
    }

    fun openAddSheet() {
        editingExpense = null
        draftForSheet = null
        showSheet = true
    }

    // Refreshes when the date changes, so the app still shows the right day after midnight.
    val today by produceState(initialValue = LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            val nextMidnight = value.plusDays(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            delay((nextMidnight - System.currentTimeMillis()).coerceAtLeast(1_000L) + 500L)
        }
    }
    val analysis = remember(expenses, budget, today) {
        ForecastEngine.analyze(expenses = expenses, monthlyBudget = budget, today = today)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                AppTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = {
                            // Opening History from the bottom bar starts with no category filter.
                            if (item == AppTab.HISTORY && tab != AppTab.HISTORY) historyCategory = null
                            tab = item
                        },
                        icon = { Icon(imageVector = item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        },
        floatingActionButton = {
            // On an empty Home the card has its own Add expense button, so the FAB would overlap it.
            // The Forecast and Wallet tabs have no expense form.
            val showFab = (tab == AppTab.HOME || tab == AppTab.HISTORY) &&
                !(tab == AppTab.HOME && expenses.isEmpty())
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = { openAddSheet() },
                    icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Add expense") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (tab) {
                AppTab.HOME -> HomeScreen(
                    analysis = analysis,
                    expenses = expenses,
                    today = today,
                    onAddExpense = { openAddSheet() },
                    onEditBudget = { showBudgetDialog = true },
                    onOpenForecast = { tab = AppTab.FORECAST },
                    onOpenHistory = {
                        historyCategory = null
                        tab = AppTab.HISTORY
                    },
                    onOpenCategory = { category ->
                        historyCategory = category
                        tab = AppTab.HISTORY
                    }
                )

                AppTab.FORECAST -> ForecastScreen(
                    analysis = analysis,
                    expenses = expenses,
                    onAddExpense = {
                        tab = AppTab.HOME
                        openAddSheet()
                    }
                )

                AppTab.WALLET -> WalletScreen(
                    wallet = wallet,
                    received = received,
                    today = today,
                    onSaveWallet = { viewModel.saveWallet(it) },
                    onRecordReceived = { viewModel.addReceived(it) },
                    onDeleteReceived = { viewModel.deleteReceived(it) }
                )

                AppTab.HISTORY -> HistoryScreen(
                    expenses = expenses,
                    categoryFilter = historyCategory,
                    onCategoryFilterChange = { historyCategory = it },
                    onEdit = { expense ->
                        editingExpense = expense
                        draftForSheet = null
                        showSheet = true
                    },
                    onDelete = { expense ->
                        viewModel.deleteExpense(expense.id)
                        scope.launch {
                            // Replace the old message, so Undo always matches the last delete.
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = "Expense deleted",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.restoreExpense(expense)
                            }
                        }
                    },
                    buildBackup = { viewModel.backupJson() },
                    onRestoreBackup = { json -> viewModel.restoreBackup(json) }
                )
            }
        }
    }

    if (showSheet) {
        AddExpenseSheet(
            existing = editingExpense,
            draft = if (editingExpense == null) draftForSheet else null,
            onDismiss = {
                showSheet = false
                editingExpense = null
                draftForSheet = null
            },
            onSave = { expense -> viewModel.saveExpense(expense) }
        )
    }

    if (showBudgetDialog) {
        BudgetDialog(
            currentBudget = budget,
            onDismiss = { showBudgetDialog = false },
            onSave = { amount ->
                viewModel.setBudget(amount)
                if (amount > 0.0) {
                    viewModel.markNotificationsAsked()
                    askForNotifications()
                }
            }
        )
    }
}
