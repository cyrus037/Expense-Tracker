package com.example.features.statements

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

class StatementRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing statement settings.")
    }

    fun observeSettings(userId: String, defaultEmail: String): Flow<StatementSettingsSnapshot> = flow {
        val path = "users/$userId/settings/statement"
        emitAll(
            db.collection("users").document(userId)
                .collection("settings").document("statement")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        val parsed = snapshot.toObject(
                            StatementSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: StatementSettings(userId = userId, recipientEmail = defaultEmail)
                        StatementSettingsSnapshot(
                            settings = parsed.copy(
                                recipientEmail = parsed.recipientEmail.ifBlank { defaultEmail }
                            ),
                            existsInFirestore = true
                        )
                    } else {
                        StatementSettingsSnapshot(
                            settings = StatementSettings(
                                userId = userId,
                                recipientEmail = defaultEmail,
                                autoMonthlyEnabled = false,
                                deliveryDayOfMonth = 1,
                                includeTransactions = true,
                                includeBudgets = true,
                                lastSentYearMonth = ""
                            ),
                            existsInFirestore = false
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveSettings(
        recipientEmail: String,
        autoMonthlyEnabled: Boolean,
        deliveryDayOfMonth: Int,
        includeTransactions: Boolean,
        includeBudgets: Boolean,
        lastSentYearMonth: String,
        existsInFirestore: Boolean
    ): Result<Unit> {
        val cleanEmail = recipientEmail.trim()
        if (cleanEmail.length > 120) {
            return Result.failure(IllegalArgumentException("Email address is too long."))
        }
        if (autoMonthlyEnabled && !isValidEmailFormat(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Enter a valid email address for monthly statements."))
        }
        val safeDay = deliveryDayOfMonth.coerceIn(1, 28)
        val safeLastSent = if (lastSentYearMonth.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) lastSentYearMonth else ""

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/statement"
        val op = if (existsInFirestore) OperationType.UPDATE else OperationType.CREATE
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("settings").document("statement")
            docPath = docRef.path

            val task = if (existsInFirestore) {
                docRef.update(
                    mapOf(
                        "recipientEmail" to cleanEmail,
                        "autoMonthlyEnabled" to autoMonthlyEnabled,
                        "deliveryDayOfMonth" to safeDay,
                        "includeTransactions" to includeTransactions,
                        "includeBudgets" to includeBudgets,
                        "lastSentYearMonth" to safeLastSent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "recipientEmail" to cleanEmail,
                        "autoMonthlyEnabled" to autoMonthlyEnabled,
                        "deliveryDayOfMonth" to safeDay,
                        "includeTransactions" to includeTransactions,
                        "includeBudgets" to includeBudgets,
                        "lastSentYearMonth" to safeLastSent,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            task.addOnFailureListener { e -> handleFirestoreError(e, op, docPath) }
            withTimeoutOrNull(1500L) { task.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }

    suspend fun markMonthSent(
        yearMonthKey: String,
        current: StatementSettingsSnapshot
    ): Result<Unit> {
        return saveSettings(
            recipientEmail = current.settings.recipientEmail,
            autoMonthlyEnabled = current.settings.autoMonthlyEnabled,
            deliveryDayOfMonth = current.settings.deliveryDayOfMonth,
            includeTransactions = current.settings.includeTransactions,
            includeBudgets = current.settings.includeBudgets,
            lastSentYearMonth = yearMonthKey,
            existsInFirestore = current.existsInFirestore
        )
    }

    companion object {
        fun isValidEmailFormat(email: String): Boolean {
            val trimmed = email.trim()
            return trimmed.isNotEmpty() &&
                trimmed.length <= 120 &&
                trimmed.contains("@") &&
                trimmed.indexOf('@') > 0 &&
                trimmed.indexOf('.', trimmed.indexOf('@')) > trimmed.indexOf('@') + 1 &&
                !trimmed.endsWith(".")
        }
    }
}
