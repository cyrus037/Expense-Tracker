package com.example.features.expenses

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    CASH("Cash"),
    CARD("Card");

    companion object {
        fun fromRaw(raw: String): PaymentMethod {
            return entries.firstOrNull { it.name == raw } ?: UPI
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amountPaise: Long = 0L,
    val categoryId: String = "cat_other",
    val dateMillis: Long = 0L,
    val yearMonth: String = "",
    val note: String = "",
    val paymentMethod: String = PaymentMethod.UPI.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedPaymentMethod(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
}

data class ExpenseDayGroup(
    val dayKey: String,
    val headerLabel: String,
    val dayTotalPaise: Long,
    val expenses: List<Expense>
)

data class ExpensesSnapshotResult(
    val expenses: List<Expense>,
    val hasPendingWrites: Boolean,
    val fromCache: Boolean
)
