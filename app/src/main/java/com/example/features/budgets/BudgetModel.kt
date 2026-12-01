package com.example.features.budgets

import androidx.annotation.Keep
import com.example.features.categories.Category
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Budget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val categoryId: String = "",
    val limitPaise: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class BudgetAlertLevel {
    SAFE,      // < 80%
    WARNING,   // 80% to < 100% (Orange)
    EXCEEDED   // >= 100% (Red)
}

data class CategoryBudgetStatus(
    val category: Category,
    val budget: Budget?,
    val spentPaise: Long
) {
    val limitPaise: Long get() = budget?.limitPaise ?: 0L

    val rawRatio: Float
        get() = if (limitPaise > 0L) spentPaise.toFloat() / limitPaise.toFloat() else 0f

    val clampedProgress: Float
        get() = rawRatio.coerceIn(0f, 1f)

    val percentUsed: Int
        get() = if (limitPaise > 0L) ((spentPaise * 100L) / limitPaise).toInt() else 0

    val alertLevel: BudgetAlertLevel
        get() = when {
            limitPaise <= 0L -> BudgetAlertLevel.SAFE
            spentPaise >= limitPaise -> BudgetAlertLevel.EXCEEDED
            spentPaise * 100L >= limitPaise * 80L -> BudgetAlertLevel.WARNING
            else -> BudgetAlertLevel.SAFE
        }
}
