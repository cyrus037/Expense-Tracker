package com.example.features.statements

import androidx.annotation.Keep
import com.example.CategorySlice
import com.example.core.util.YearMonthKey
import com.example.features.budgets.CategoryBudgetStatus
import com.example.features.categories.Category
import com.example.features.expenses.Expense
import com.example.features.expenses.PaymentMethod
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar

@Keep
@IgnoreExtraProperties
data class StatementSettings(
    @DocumentId val id: String = "statement",
    val userId: String = "",
    val recipientEmail: String = "",
    val autoMonthlyEnabled: Boolean = false,
    val deliveryDayOfMonth: Int = 1,
    val includeTransactions: Boolean = true,
    val includeBudgets: Boolean = true,
    val lastSentYearMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Returns the previous completed month if automatic monthly statements are enabled,
     * today is on or past [deliveryDayOfMonth], and that month has not yet been sent.
     */
    fun pendingAutoStatementMonth(): YearMonthKey? {
        if (!autoMonthlyEnabled || recipientEmail.isBlank()) return null
        val today = Calendar.getInstance()
        val currentDay = today.get(Calendar.DAY_OF_MONTH)
        if (currentDay < deliveryDayOfMonth) return null
        val prevMonth = YearMonthKey.current().plusMonths(-1)
        return if (lastSentYearMonth != prevMonth.storageKey) prevMonth else null
    }
}

data class StatementSettingsSnapshot(
    val settings: StatementSettings,
    val existsInFirestore: Boolean
)

data class MonthlyStatementReport(
    val periodLabel: String,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val fileSlug: String,
    val isMultiMonth: Boolean,
    val completedMonth: YearMonthKey?,
    val totalPaise: Long,
    val expenses: List<Expense>,
    val categoryById: Map<String, Category>,
    val categorySlices: List<CategorySlice>,
    val paymentMethodTotals: Map<PaymentMethod, Long>,
    val budgetStatuses: List<CategoryBudgetStatus>
) {
    val periodTitle: String
        get() = periodLabel

    val dateRangeLabel: String
        get() = com.example.core.util.DateUtils.formatDateRange(startDateMillis, endDateMillis)
}
