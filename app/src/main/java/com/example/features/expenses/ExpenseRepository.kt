package com.example.features.expenses

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.util.DateUtils
import com.example.core.util.YearMonthKey
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class ExpenseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing expenses.")
    }

    /**
     * Observes all user expenses ordered newest-first, including metadata changes so the UI can
     * indicate offline pending-sync status accurately.
     */
    fun observeExpenses(userId: String): Flow<ExpensesSnapshotResult> = flow {
        val path = "users/$userId/expenses"
        emitAll(
            db.collection("users").document(userId).collection("expenses")
                .orderBy("dateMillis", Query.Direction.DESCENDING)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val items = snapshot
                        .toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Expense> { it.dateMillis }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                    ExpensesSnapshotResult(
                        expenses = items,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                        fromCache = snapshot.metadata.isFromCache
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addExpense(
        amountPaise: Long,
        categoryId: String,
        dateMillis: Long,
        note: String,
        paymentMethod: PaymentMethod
    ): Result<Unit> {
        validateExpenseFields(amountPaise, categoryId, dateMillis, note)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val normalizedDate = DateUtils.normalizeToLocalNoon(dateMillis)
            val ym = YearMonthKey.fromMillis(normalizedDate).storageKey
            val docRef = db.collection("users").document(uid).collection("expenses").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "amountPaise" to amountPaise,
                "categoryId" to categoryId,
                "dateMillis" to normalizedDate,
                "yearMonth" to ym,
                "note" to note.trim(),
                "paymentMethod" to paymentMethod.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val task = docRef.set(payload)
            task.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.CREATE, docPath)
            }
            withTimeoutOrNull(1500L) { task.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        expenseId: String,
        amountPaise: Long,
        categoryId: String,
        dateMillis: Long,
        note: String,
        paymentMethod: PaymentMethod
    ): Result<Unit> {
        if (expenseId.isBlank()) {
            return Result.failure(IllegalArgumentException("Expense ID is required."))
        }
        validateExpenseFields(amountPaise, categoryId, dateMillis, note)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val normalizedDate = DateUtils.normalizeToLocalNoon(dateMillis)
            val ym = YearMonthKey.fromMillis(normalizedDate).storageKey
            val docRef = db.collection("users").document(uid).collection("expenses").document(expenseId)
            docPath = docRef.path

            // Partial update preserving immutable userId & createdAt fields
            val updates = mapOf(
                "amountPaise" to amountPaise,
                "categoryId" to categoryId,
                "dateMillis" to normalizedDate,
                "yearMonth" to ym,
                "note" to note.trim(),
                "paymentMethod" to paymentMethod.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val task = docRef.update(updates)
            task.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            withTimeoutOrNull(1500L) { task.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        if (expenseId.isBlank()) {
            return Result.failure(IllegalArgumentException("Expense ID is required."))
        }
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("expenses").document(expenseId)
            docPath = docRef.path

            val task = docRef.delete()
            task.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            withTimeoutOrNull(1500L) { task.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Re-creates a swiped-to-delete expense when the user taps Undo.
     */
    suspend fun restoreExpense(expense: Expense): Result<Unit> {
        return addExpense(
            amountPaise = expense.amountPaise,
            categoryId = expense.categoryId,
            dateMillis = expense.dateMillis,
            note = expense.note,
            paymentMethod = expense.parsedPaymentMethod()
        )
    }

    private fun validateExpenseFields(
        amountPaise: Long,
        categoryId: String,
        dateMillis: Long,
        note: String
    ): String? {
        if (amountPaise <= 0L || amountPaise > 100_000_000_000L) {
            return "Amount must be greater than ₹0.00."
        }
        if (categoryId.isBlank() || categoryId.length > 64) {
            return "Please select a valid category."
        }
        if (dateMillis <= 0L || dateMillis > 4_102_444_800_000L) {
            return "Please pick a valid date."
        }
        if (note.trim().length > 200) {
            return "Note must be 200 characters or fewer."
        }
        return null
    }
}
