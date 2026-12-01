package com.example.features.categories

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class CategoryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing categories.")
    }

    /**
     * Observes user custom categories under users/{uid}/categories and merges them after defaults.
     */
    fun observeCategories(userId: String): Flow<List<Category>> = flow {
        val path = "users/$userId/categories"
        emitAll(
            db.collection("users").document(userId).collection("categories")
                .snapshots()
                .map { snapshot ->
                    val customList = snapshot
                        .toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                    val defaultIds = DefaultCategories.ALL.map { it.id }.toSet()
                    DefaultCategories.ALL + customList.filter { it.id !in defaultIds }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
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

    suspend fun addCustomCategory(
        name: String,
        iconKey: String,
        colorHex: Long
    ): Result<Unit> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 32) {
            return Result.failure(IllegalArgumentException("Category name must be 1 to 32 characters."))
        }
        val safeIconKey = if (CategoryIconRegistry.OPTIONS.any { it.key == iconKey }) iconKey else "category"
        val safeColor = colorHex and 0xFFFFFFFFL

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("categories").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "name" to trimmedName,
                "iconKey" to safeIconKey,
                "colorHex" to safeColor,
                "custom" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val task = docRef.set(payload)
            task.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.CREATE, docPath)
            }
            // Wait briefly for online ack; if offline, local cache already saved and will sync later
            withTimeoutOrNull(1500L) { task.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomCategory(categoryId: String): Result<Unit> {
        if (categoryId.isBlank() || DefaultCategories.ALL.any { it.id == categoryId }) {
            return Result.failure(IllegalArgumentException("Default categories cannot be deleted."))
        }
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/$categoryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("categories").document(categoryId)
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
