package com.example.core.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

/**
 * Provides the provisioned named FirebaseFirestore instance with persistent disk cache
 * explicitly enabled for offline-first expense tracking.
 */
object FirestoreProvider {
    @Volatile
    private var configuredDatabaseId: String? = null

    fun getDatabase(context: Context): FirebaseFirestore {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        if (configuredDatabaseId != databaseId) {
            synchronized(this) {
                if (configuredDatabaseId != databaseId) {
                    try {
                        val settings = FirebaseFirestoreSettings.Builder()
                            .setLocalCacheSettings(
                                PersistentCacheSettings.newBuilder().build()
                            )
                            .build()
                        db.firestoreSettings = settings
                    } catch (e: IllegalStateException) {
                        // Firestore instance was already started; persistent cache is active by default.
                        Log.d("FirestoreProvider", "Firestore already initialized: ${e.message}")
                    }
                    configuredDatabaseId = databaseId
                }
            }
        }
        return db
    }
}
