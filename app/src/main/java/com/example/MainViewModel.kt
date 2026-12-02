package com.example

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.UiState
import com.example.core.util.DateUtils
import com.example.core.util.YearMonthKey
import com.example.features.budgets.Budget
import com.example.features.budgets.BudgetRepository
import com.example.features.budgets.CategoryBudgetStatus
import com.example.features.categories.Category
import com.example.features.categories.CategoryRepository
import com.example.features.categories.DefaultCategories
import com.example.features.expenses.Expense
import com.example.features.expenses.ExpenseDayGroup
import com.example.features.expenses.ExpenseRepository
import com.example.features.expenses.ExpensesSnapshotResult
import com.example.features.expenses.PaymentMethod
import com.example.features.statements.MonthlyStatementReport
import com.example.features.statements.StatementRepository
import com.example.features.statements.StatementSettings
import com.example.features.statements.StatementSettingsSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategorySlice(
    val category: Category,
    val totalPaise: Long,
    val count: Int,
    val percentage: Float
)

data class MonthlyBarPoint(
    val month: YearMonthKey,
    val totalPaise: Long,
    val selected: Boolean
)

data class DashboardState(
    val selectedMonth: YearMonthKey = YearMonthKey.current(),
    val categories: List<Category> = DefaultCategories.ALL,
    val categoryById: Map<String, Category> = DefaultCategories.ALL.associateBy { it.id },
    val monthExpenses: List<Expense> = emptyList(),
    val groupedByDate: List<ExpenseDayGroup> = emptyList(),
    val monthTotalPaise: Long = 0L,
    val paymentMethodTotals: Map<PaymentMethod, Long> = emptyMap(),
    val categorySlices: List<CategorySlice> = emptyList(),
    val sixMonthBars: List<MonthlyBarPoint> = emptyList(),
    val budgetStatuses: List<CategoryBudgetStatus> = emptyList(),
    val totalBudgetedPaise: Long = 0L,
    val totalSpentOnBudgetedPaise: Long = 0L,
    val hasPendingWrites: Boolean = false,
    val fromCache: Boolean = false,
    val statementSettings: StatementSettingsSnapshot = StatementSettingsSnapshot(
        settings = StatementSettings(),
        existsInFirestore = false
    ),
    val pendingAutoStatementMonth: YearMonthKey? = null
)

class MainViewModel(
    private val expenseRepository: ExpenseRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val statementRepository: StatementRepository,
    private val currentUserId: String,
    private val userEmail: String
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(YearMonthKey.current())
    val selectedMonth: StateFlow<YearMonthKey> = _selectedMonth.asStateFlow()

    private val _dismissedAutoStatementMonth = MutableStateFlow<String?>(null)

    private val expensesFlow: StateFlow<UiState<ExpensesSnapshotResult>> =
        expenseRepository.observeExpenses(currentUserId)
            .map<ExpensesSnapshotResult, UiState<ExpensesSnapshotResult>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing expenses", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load expenses"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val categoriesFlow: StateFlow<UiState<List<Category>>> =
        categoryRepository.observeCategories(currentUserId)
            .map<List<Category>, UiState<List<Category>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing categories", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load categories"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(DefaultCategories.ALL)
            )

    private val budgetsFlow: StateFlow<UiState<List<Budget>>> =
        budgetRepository.observeBudgets(currentUserId)
            .map<List<Budget>, UiState<List<Budget>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing budgets", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load budgets"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList())
            )

    private val statementSettingsFlow: StateFlow<StatementSettingsSnapshot> =
        statementRepository.observeSettings(currentUserId, userEmail)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing statement settings", rootError)
                emit(
                    StatementSettingsSnapshot(
                        settings = StatementSettings(userId = currentUserId, recipientEmail = userEmail),
                        existsInFirestore = false
                    )
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = StatementSettingsSnapshot(
                    settings = StatementSettings(userId = currentUserId, recipientEmail = userEmail),
                    existsInFirestore = false
                )
            )

    private val baseDataFlow = combine(
        _selectedMonth,
        expensesFlow,
        categoriesFlow,
        budgetsFlow
    ) { month, expState, catState, budState ->
        Quad(month, expState, catState, budState)
    }

    val dashboardState: StateFlow<UiState<DashboardState>> = combine(
        baseDataFlow,
        statementSettingsFlow,
        _dismissedAutoStatementMonth
    ) { (month, expState, catState, budState), settingsSnap, dismissedMonth ->
        when {
            expState is UiState.Error -> UiState.Error(expState.message)
            catState is UiState.Error -> UiState.Error(catState.message)
            budState is UiState.Error -> UiState.Error(budState.message)
            expState is UiState.Loading -> UiState.Loading
            else -> {
                val snapshot = (expState as UiState.Success).data
                val categories = (catState as? UiState.Success)?.data ?: DefaultCategories.ALL
                val budgets = (budState as? UiState.Success)?.data ?: emptyList()
                val pendingMonth = settingsSnap.settings.pendingAutoStatementMonth()
                    ?.takeIf { it.storageKey != dismissedMonth }
                UiState.Success(
                    buildDashboard(month, snapshot, categories, budgets, settingsSnap, pendingMonth)
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private fun buildDashboard(
        selectedMonth: YearMonthKey,
        snapshot: ExpensesSnapshotResult,
        categories: List<Category>,
        budgets: List<Budget>,
        settingsSnapshot: StatementSettingsSnapshot,
        pendingAutoStatementMonth: YearMonthKey?
    ): DashboardState {
        val categoryMap = categories.associateBy { it.id }
        val allExpenses = snapshot.expenses
        val monthKey = selectedMonth.storageKey

        // Expenses for the selected month
        val monthExpenses = allExpenses.filter { expense ->
            val ym = expense.yearMonth.ifBlank { YearMonthKey.fromMillis(expense.dateMillis).storageKey }
            ym == monthKey
        }
        val monthTotalPaise = monthExpenses.sumOf { it.amountPaise }

        // Group expenses by calendar date (newest day first)
        val groupedByDate = monthExpenses
            .groupBy { DateUtils.dayKey(it.dateMillis) }
            .entries
            .sortedByDescending { it.key }
            .map { (dayKey, items) ->
                ExpenseDayGroup(
                    dayKey = dayKey,
                    headerLabel = DateUtils.formatSectionHeader(items.first().dateMillis),
                    dayTotalPaise = items.sumOf { it.amountPaise },
                    expenses = items
                )
            }

        // Payment method totals for selected month
        val paymentTotals = PaymentMethod.entries.associateWith { method ->
            monthExpenses
                .filter { it.parsedPaymentMethod() == method }
                .sumOf { it.amountPaise }
        }

        // Pie chart slices by category for selected month
        val spentByCategoryId = monthExpenses.groupBy { it.categoryId }
        val categorySlices = spentByCategoryId
            .map { (catId, list) ->
                val cat = categoryMap[catId] ?: DefaultCategories.FALLBACK
                val total = list.sumOf { it.amountPaise }
                val pct = if (monthTotalPaise > 0L) (total.toFloat() / monthTotalPaise.toFloat()) else 0f
                CategorySlice(
                    category = cat,
                    totalPaise = total,
                    count = list.size,
                    percentage = pct
                )
            }
            .sortedByDescending { it.totalPaise }

        // Last 6 months bar chart calculated on device
        val sixMonths = YearMonthKey.lastSixMonthsEndingAt(selectedMonth)
        val totalsByMonth = allExpenses.groupBy { expense ->
            expense.yearMonth.ifBlank { YearMonthKey.fromMillis(expense.dateMillis).storageKey }
        }.mapValues { (_, list) -> list.sumOf { it.amountPaise } }

        val sixMonthBars = sixMonths.map { ym ->
            MonthlyBarPoint(
                month = ym,
                totalPaise = totalsByMonth[ym.storageKey] ?: 0L,
                selected = ym == selectedMonth
            )
        }

        // Monthly budgets per category
        val budgetByCatId = budgets.associateBy { it.categoryId }
        val budgetStatuses = categories.map { category ->
            val spent = spentByCategoryId[category.id]?.sumOf { it.amountPaise } ?: 0L
            CategoryBudgetStatus(
                category = category,
                budget = budgetByCatId[category.id],
                spentPaise = spent
            )
        }.sortedWith(
            compareByDescending<CategoryBudgetStatus> { it.budget != null }
                .thenByDescending { it.rawRatio }
                .thenByDescending { it.spentPaise }
        )

        val budgeted = budgetStatuses.filter { it.budget != null }
        val totalBudgetedPaise = budgeted.sumOf { it.limitPaise }
        val totalSpentOnBudgetedPaise = budgeted.sumOf { it.spentPaise }

        return DashboardState(
            selectedMonth = selectedMonth,
            categories = categories,
            categoryById = categoryMap,
            monthExpenses = monthExpenses,
            groupedByDate = groupedByDate,
            monthTotalPaise = monthTotalPaise,
            paymentMethodTotals = paymentTotals,
            categorySlices = categorySlices,
            sixMonthBars = sixMonthBars,
            budgetStatuses = budgetStatuses,
            totalBudgetedPaise = totalBudgetedPaise,
            totalSpentOnBudgetedPaise = totalSpentOnBudgetedPaise,
            hasPendingWrites = snapshot.hasPendingWrites,
            fromCache = snapshot.fromCache,
            statementSettings = settingsSnapshot,
            pendingAutoStatementMonth = pendingAutoStatementMonth
        )
    }

    /**
     * Compiles a complete statement report for a single calendar month (mid-month MTD if current month).
     */
    fun buildStatementReport(targetMonth: YearMonthKey): MonthlyStatementReport {
        val isCurrent = targetMonth == YearMonthKey.current()
        val startMillis = DateUtils.monthStartMillis(targetMonth)
        val endMillis = if (isCurrent) {
            DateUtils.endOfDayMillis(System.currentTimeMillis())
        } else {
            DateUtils.monthEndMillis(targetMonth)
        }
        val label = if (isCurrent) {
            "${targetMonth.formatFull()} (Mid-Month)"
        } else {
            targetMonth.formatFull()
        }
        val slug = if (isCurrent) "${targetMonth.storageKey}_MTD" else "${targetMonth.storageKey}_Full"
        return buildStatementReportForRange(
            startDateMillis = startMillis,
            endDateMillis = endMillis,
            periodLabel = label,
            fileSlug = slug,
            isMultiMonth = false,
            completedMonth = if (isCurrent) null else targetMonth
        )
    }

    /**
     * Compiles a complete statement report for any custom or preset date range directly from live
     * on-device cached Firestore data.
     */
    fun buildStatementReportForRange(
        startDateMillis: Long,
        endDateMillis: Long,
        periodLabel: String,
        fileSlug: String,
        isMultiMonth: Boolean,
        completedMonth: YearMonthKey? = null
    ): MonthlyStatementReport {
        val normalizedStart = DateUtils.startOfDayMillis(minOf(startDateMillis, endDateMillis))
        val normalizedEnd = DateUtils.endOfDayMillis(maxOf(startDateMillis, endDateMillis))

        val allExpenses = (expensesFlow.value as? UiState.Success)?.data?.expenses.orEmpty()
        val categories = (categoriesFlow.value as? UiState.Success)?.data ?: DefaultCategories.ALL
        val budgets = (budgetsFlow.value as? UiState.Success)?.data ?: emptyList()
        val categoryMap = categories.associateBy { it.id }

        val rangedExpenses = allExpenses
            .filter { it.dateMillis in normalizedStart..normalizedEnd }
            .sortedByDescending { it.dateMillis }

        val totalPaise = rangedExpenses.sumOf { it.amountPaise }
        val paymentTotals = PaymentMethod.entries.associateWith { method ->
            rangedExpenses.filter { it.parsedPaymentMethod() == method }.sumOf { it.amountPaise }
        }
        val spentByCategory = rangedExpenses.groupBy { it.categoryId }
        val slices = spentByCategory
            .map { (catId, list) ->
                val cat = categoryMap[catId] ?: DefaultCategories.FALLBACK
                val total = list.sumOf { it.amountPaise }
                val pct = if (totalPaise > 0L) total.toFloat() / totalPaise.toFloat() else 0f
                CategorySlice(category = cat, totalPaise = total, count = list.size, percentage = pct)
            }
            .sortedByDescending { it.totalPaise }

        val budgetByCatId = budgets.associateBy { it.categoryId }
        val budgetStatuses = categories.map { category ->
            val spent = spentByCategory[category.id]?.sumOf { it.amountPaise } ?: 0L
            CategoryBudgetStatus(
                category = category,
                budget = budgetByCatId[category.id],
                spentPaise = spent
            )
        }.filter { it.budget != null }

        return MonthlyStatementReport(
            periodLabel = periodLabel,
            startDateMillis = normalizedStart,
            endDateMillis = normalizedEnd,
            fileSlug = fileSlug,
            isMultiMonth = isMultiMonth,
            completedMonth = completedMonth,
            totalPaise = totalPaise,
            expenses = rangedExpenses,
            categoryById = categoryMap,
            categorySlices = slices,
            paymentMethodTotals = paymentTotals,
            budgetStatuses = budgetStatuses
        )
    }

    fun dismissAutoStatementBanner(month: YearMonthKey) {
        _dismissedAutoStatementMonth.value = month.storageKey
    }

    fun saveStatementSchedule(
        recipientEmail: String,
        autoMonthlyEnabled: Boolean,
        deliveryDayOfMonth: Int,
        includeTransactions: Boolean,
        includeBudgets: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        val currentSnap = statementSettingsFlow.value
        viewModelScope.launch {
            val result = statementRepository.saveSettings(
                recipientEmail = recipientEmail,
                autoMonthlyEnabled = autoMonthlyEnabled,
                deliveryDayOfMonth = deliveryDayOfMonth,
                includeTransactions = includeTransactions,
                includeBudgets = includeBudgets,
                lastSentYearMonth = currentSnap.settings.lastSentYearMonth,
                existsInFirestore = currentSnap.existsInFirestore
            )
            onResult(result)
        }
    }

    fun markStatementSent(month: YearMonthKey) {
        val currentSnap = statementSettingsFlow.value
        viewModelScope.launch {
            statementRepository.markMonthSent(month.storageKey, currentSnap)
        }
    }

    fun selectPreviousMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(-1)
    }

    fun selectNextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
    }

    fun selectCurrentMonth() {
        _selectedMonth.value = YearMonthKey.current()
    }

    fun selectMonth(month: YearMonthKey) {
        _selectedMonth.value = month
    }

    fun saveExpense(
        editingExpenseId: String?,
        amountPaise: Long,
        categoryId: String,
        dateMillis: Long,
        note: String,
        paymentMethod: PaymentMethod,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = if (editingExpenseId.isNullOrBlank()) {
                expenseRepository.addExpense(amountPaise, categoryId, dateMillis, note, paymentMethod)
            } else {
                expenseRepository.updateExpense(editingExpenseId, amountPaise, categoryId, dateMillis, note, paymentMethod)
            }
            onResult(result)
        }
    }

    fun deleteExpense(expense: Expense, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = expenseRepository.deleteExpense(expense.id)
            onResult(result)
        }
    }

    fun restoreExpense(expense: Expense, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = expenseRepository.restoreExpense(expense)
            onResult(result)
        }
    }

    fun addCustomCategory(
        name: String,
        iconKey: String,
        colorHex: Long,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = categoryRepository.addCustomCategory(name, iconKey, colorHex)
            onResult(result)
        }
    }

    fun deleteCustomCategory(categoryId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = categoryRepository.deleteCustomCategory(categoryId)
            onResult(result)
        }
    }

    fun saveBudget(
        categoryId: String,
        limitPaise: Long,
        existsAlready: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = budgetRepository.upsertBudget(categoryId, limitPaise, existsAlready)
            onResult(result)
        }
    }

    fun removeBudget(categoryId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = budgetRepository.deleteBudget(categoryId)
            onResult(result)
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
