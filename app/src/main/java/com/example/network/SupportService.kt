package com.example.network

import android.content.Context
import com.example.R
import com.example.util.FirebaseInitializer
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class SupportService(
    private val firestore: FirebaseFirestore? = null,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        firestore = null,
        appContext = context.applicationContext ?: context
    )

    private val client = OkHttpClient()

    private fun resolveFirestore(context: Context?): FirebaseFirestore {
        if (firestore != null) {
            return firestore
        }
        val ctx = context?.applicationContext ?: context ?: appContext
        if (ctx != null) {
            val app = FirebaseInitializer.ensureInitialized(ctx)
            val dbId = try {
                ctx.getString(R.string.firestore_database_id).takeIf { it.isNotBlank() }
                    ?: FirebaseInitializer.DEFAULT_DATABASE_ID
            } catch (_: Exception) {
                FirebaseInitializer.DEFAULT_DATABASE_ID
            }
            return FirebaseFirestore.getInstance(app, dbId)
        }
        return FirebaseFirestore.getInstance(FirebaseInitializer.DEFAULT_DATABASE_ID)
    }

    private fun sendSupportTicketViaRest(
        email: String,
        subject: String,
        message: String,
        appVersion: String,
        osVersion: String,
        deviceModel: String
    ): Result<String> {
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(System.currentTimeMillis() - 1000L))

        val fieldsJson = JSONObject().apply {
            put("email", JSONObject().put("stringValue", email.trim()))
            put("subject", JSONObject().put("stringValue", subject.trim()))
            put("message", JSONObject().put("stringValue", message.trim()))
            put("appVersion", JSONObject().put("stringValue", appVersion.ifBlank { "1.0.0" }))
            put("osVersion", JSONObject().put("stringValue", osVersion.ifBlank { "Android" }))
            put("deviceModel", JSONObject().put("stringValue", deviceModel.ifBlank { "Android Device" }))
            put("status", JSONObject().put("stringValue", "open"))
            put("createdAt", JSONObject().put("timestampValue", nowIso))
        }
        val bodyJson = JSONObject().put("fields", fieldsJson)
        val requestBody = bodyJson.toString().toRequestBody("application/json".toMediaType())

        val databaseIds = listOf(
            FirebaseInitializer.DEFAULT_DATABASE_ID,
            FirebaseInitializer.SECONDARY_DATABASE_ID
        ).distinct()

        var lastError: Exception? = null
        var createdDocId: String? = null

        for (dbId in databaseIds) {
            try {
                val docId = UUID.randomUUID().toString().replace("-", "")
                val url = "https://firestore.googleapis.com/v1/projects/${FirebaseInitializer.FALLBACK_PROJECT_ID}/databases/$dbId/documents/support_tickets?documentId=$docId&key=${FirebaseInitializer.FALLBACK_API_KEY}"
                val request = Request.Builder()
                    .url(url)
                    .post(requestBody)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        createdDocId = docId
                    } else {
                        lastError = Exception("HTTP ${response.code}")
                    }
                }
            } catch (e: Exception) {
                lastError = e
            }
        }

        return if (createdDocId != null) {
            Result.success(createdDocId!!)
        } else {
            Result.failure(lastError ?: Exception("Failed to submit support ticket"))
        }
    }

    private fun fetchRemoteResendKeyViaRest(): String? {
        val databaseIds = listOf(
            FirebaseInitializer.SECONDARY_DATABASE_ID,
            FirebaseInitializer.DEFAULT_DATABASE_ID
        ).distinct()

        for (dbId in databaseIds) {
            try {
                val url = "https://firestore.googleapis.com/v1/projects/${FirebaseInitializer.FALLBACK_PROJECT_ID}/databases/$dbId/documents/app_config/support?key=${FirebaseInitializer.FALLBACK_API_KEY}"
                val request = Request.Builder()
                    .url(url)
                    .get()
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val bodyStr = response.body?.string().orEmpty()
                        if (bodyStr.isNotBlank()) {
                            val json = JSONObject(bodyStr)
                            val key = json.optJSONObject("fields")
                                ?.optJSONObject("resend_api_key")
                                ?.optString("stringValue")
                                ?.trim()
                            if (!key.isNullOrBlank()) {
                                return key
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    suspend fun sendSupportTicket(
        email: String,
        subject: String,
        message: String,
        appVersion: String = "1.0.0",
        osVersion: String = android.os.Build.VERSION.RELEASE ?: "Android",
        deviceModel: String = "${android.os.Build.MANUFACTURER ?: "Generic"} ${android.os.Build.MODEL ?: "Device"}".trim(),
        context: Context? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val path = "support_tickets"
        try {
            val db = resolveFirestore(context)
            val ticket = mapOf(
                "email" to email.trim(),
                "subject" to subject.trim(),
                "message" to message.trim(),
                "appVersion" to appVersion.ifBlank { "1.0.0" },
                "osVersion" to osVersion.ifBlank { "Android" },
                "deviceModel" to deviceModel.ifBlank { "Android Device" },
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp()
            )
            val docRef = db.collection(path).document()
            docRef.set(ticket).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            // Only fall back to REST when not using an explicitly injected test Firestore instance
            if (firestore == null) {
                val restResult = sendSupportTicketViaRest(
                    email = email,
                    subject = subject,
                    message = message,
                    appVersion = appVersion,
                    osVersion = osVersion,
                    deviceModel = deviceModel
                )
                if (restResult.isSuccess) {
                    return@withContext restResult
                }
            }
            Result.failure(e)
        }
    }

    suspend fun fetchRemoteResendKey(context: Context? = null): String? = withContext(Dispatchers.IO) {
        val path = "app_config/support"
        val sdkKey = try {
            val db = resolveFirestore(context)
            val doc = db.collection("app_config").document("support").get().await()
            if (doc != null && doc.exists()) {
                doc.getString("resend_api_key")?.trim()?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
        if (!sdkKey.isNullOrBlank()) {
            return@withContext sdkKey
        }
        if (firestore == null) {
            return@withContext fetchRemoteResendKeyViaRest()
        }
        null
    }

    suspend fun sendSupportEmail(
        email: String,
        subject: String,
        message: String,
        apiKey: String = "",
        appVersion: String = "1.0.0",
        osVersion: String = android.os.Build.VERSION.RELEASE ?: "Android",
        deviceModel: String = "${android.os.Build.MANUFACTURER ?: "Generic"} ${android.os.Build.MODEL ?: "Device"}".trim(),
        context: Context? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        // 1. First attempt: Save support ticket directly to provisioned Firebase Firestore database
        val ticketResult = sendSupportTicket(
            email = email,
            subject = subject,
            message = message,
            appVersion = appVersion,
            osVersion = osVersion,
            deviceModel = deviceModel,
            context = context
        )

        // 2. Also attempt forwarding via Resend API if a valid key is available (local BuildConfig or remote app_config/support)
        val localKey = apiKey.trim().removeSurrounding("\"").removeSurrounding("'")
        val effectiveApiKey = if (
            localKey.isNotBlank() &&
            !localKey.equals("PLACEHOLDER", ignoreCase = true) &&
            !localKey.equals("MY_RESEND_API_KEY", ignoreCase = true)
        ) {
            localKey
        } else {
            fetchRemoteResendKey(context) ?: ""
        }

        var resendSuccess = false
        if (effectiveApiKey.isNotBlank() &&
            !effectiveApiKey.equals("PLACEHOLDER", ignoreCase = true) &&
            !effectiveApiKey.equals("MY_RESEND_API_KEY", ignoreCase = true)
        ) {
            try {
                val emailBody = buildString {
                    appendLine("=== RadioLog Pro Support Request ===")
                    appendLine("Sender: $email")
                    appendLine("App Version: $appVersion")
                    appendLine("Android OS: $osVersion (API ${android.os.Build.VERSION.SDK_INT})")
                    appendLine("Device: $deviceModel")
                    appendLine("===============================")
                    appendLine()
                    appendLine("Message:")
                    appendLine(message)
                }

                val json = JSONObject().apply {
                    put("from", "RadioLog Pro App <onboarding@resend.dev>")
                    put("to", JSONArray().apply { put("radiologpro.support@gmail.com") })
                    put("reply_to", email)
                    put("subject", "[RadioLog Pro Support] $subject")
                    put("text", emailBody)
                }

                val requestBody = json.toString().toRequestBody("application/json".toMediaType())
                val authHeader = if (effectiveApiKey.startsWith("Bearer ", ignoreCase = true)) {
                    effectiveApiKey
                } else {
                    "Bearer $effectiveApiKey"
                }
                val request = Request.Builder()
                    .url("https://api.resend.com/emails")
                    .post(requestBody)
                    .addHeader("Authorization", authHeader)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        resendSuccess = true
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("SupportService", "Error sending email via Resend", e)
            }
        }

        if (ticketResult.isSuccess || resendSuccess) {
            return@withContext Result.success(Unit)
        }

        Result.failure(ticketResult.exceptionOrNull() ?: Exception("Support delivery failed"))
    }
}
