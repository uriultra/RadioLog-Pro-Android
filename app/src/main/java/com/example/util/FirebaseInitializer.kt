package com.example.util

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Exception, operationType: OperationType, path: String?): String {
    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", exception.message ?: exception.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

object FirebaseInitializer {
    const val FALLBACK_PROJECT_ID = "radiolog-pro-38696"
    const val FALLBACK_APP_ID = "1:267354937011:android:ff665ade6b635cd8de02c6"
    const val FALLBACK_API_KEY = "AIzaSyBwRLl0FYu6NXfOAuVPtZmJ-mnvBXx7cpg"
    const val FALLBACK_STORAGE_BUCKET = "radiolog-pro-38696.firebasestorage.app"
    const val FALLBACK_GCM_SENDER_ID = "267354937011"
    const val DEFAULT_DATABASE_ID = "(default)"
    const val SECONDARY_DATABASE_ID = "(default)"

    @Synchronized
    fun ensureInitialized(context: Context): FirebaseApp {
        try {
            return FirebaseApp.getInstance()
        } catch (_: Exception) {
            // Default FirebaseApp is not initialized yet; proceed to initialize it.
        }
        val appContext = context.applicationContext ?: context
        val initializedFromResource = try {
            FirebaseApp.initializeApp(appContext)
        } catch (_: Exception) {
            null
        }
        if (initializedFromResource != null) {
            return initializedFromResource
        }
        val options = FirebaseOptions.Builder()
            .setProjectId(FALLBACK_PROJECT_ID)
            .setApplicationId(FALLBACK_APP_ID)
            .setApiKey(FALLBACK_API_KEY)
            .setStorageBucket(FALLBACK_STORAGE_BUCKET)
            .setGcmSenderId(FALLBACK_GCM_SENDER_ID)
            .build()
        return try {
            FirebaseApp.initializeApp(appContext, options)
        } catch (_: Exception) {
            FirebaseApp.getInstance()
        }
    }

    fun getFirestore(context: Context): FirebaseFirestore {
        val app = ensureInitialized(context)
        return try {
            FirebaseFirestore.getInstance(app)
        } catch (_: Exception) {
            FirebaseFirestore.getInstance()
        }
    }
}

