package com.example.features.budgets

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class BudgetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing budgets.")
    }

    fun observeBudgets(userId: String): Flow<List<Budget>> = flow {
        val path = "users/$userId/budgets"
        emitAll(
            db.collection("users").document(userId).collection("budgets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Budget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    /**
     * Creates or updates the monthly limit for a category under users/{uid}/budgets/{categoryId}.
     */
    suspend fun upsertBudget(
        categoryId: String,
        limitPaise: Long,
        existsAlready: Boolean
    ): Result<Unit> {
        if (categoryId.isBlank() || categoryId.length > 64) {
            return Result.failure(IllegalArgumentException("Invalid category."))
        }
        if (limitPaise <= 0L || limitPaise > 100_000_000_000L) {
            return Result.failure(IllegalArgumentException("Budget limit must be greater than ₹0.00."))
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/budgets/$categoryId"
        val op = if (existsAlready) OperationType.UPDATE else OperationType.CREATE
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("budgets").document(categoryId)
            docPath = docRef.path

            val task = if (existsAlready) {
                docRef.update(
                    mapOf(
                        "limitPaise" to limitPaise,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "categoryId" to categoryId,
                        "limitPaise" to limitPaise,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            task.addOnFailureListener { e ->
                handleFirestoreError(e, op, docPath)
            }
            withTimeoutOrNull(1500L) { task.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(categoryId: String): Result<Unit> {
        if (categoryId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid budget ID."))
        }
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/budgets/$categoryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("budgets").document(categoryId)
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
}
