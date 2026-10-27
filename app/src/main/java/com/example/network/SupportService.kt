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
        return if (ctx != null) {
            val app = FirebaseInitializer.ensureInitialized(ctx)
            try {
                FirebaseFirestore.getInstance(app)
            } catch (_: Exception) {
                FirebaseFirestore.getInstance()
            }
        } else {
            FirebaseFirestore.getInstance()
        }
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

    suspend fun fetchRemoteKey(field: String = "web3forms_access_key", context: Context? = null): String? = withContext(Dispatchers.IO) {
        val path = "app_config/support"
        val sdkKey = try {
            val db = resolveFirestore(context)
            val doc = db.collection("app_config").document("support").get().await()
            if (doc != null && doc.exists()) {
                doc.getString(field)?.trim()?.takeIf { it.isNotBlank() }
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
        if (firestore == null && field == "resend_api_key") {
            return@withContext fetchRemoteResendKeyViaRest()
        }
        null
    }

    suspend fun fetchRemoteResendKey(context: Context? = null): String? =
        fetchRemoteKey("resend_api_key", context)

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
        // 1. Always attempt saving to Firestore as a permanent record
        try {
            sendSupportTicket(
                email = email,
                subject = subject,
                message = message,
                appVersion = appVersion,
                osVersion = osVersion,
                deviceModel = deviceModel,
                context = context
            )
        } catch (_: Exception) {}

        // 2. Prepare structured email body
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

        var directSendSuccess = false
        var lastDeliveryError: String? = null

        // 3. Attempt Web3Forms if configured (primary choice)
        val web3Key = try {
            com.example.BuildConfig.WEB3FORMS_ACCESS_KEY.trim().removeSurrounding("\"").removeSurrounding("'")
        } catch (_: Exception) { "" }.takeIf {
            it.isNotBlank() && !it.equals("PLACEHOLDER", ignoreCase = true)
        } ?: fetchRemoteKey("web3forms_access_key", context)

        if (!web3Key.isNullOrBlank() && !web3Key.equals("PLACEHOLDER", ignoreCase = true)) {
            try {
                val json = JSONObject().apply {
                    put("access_key", web3Key)
                    put("email", email)
                    put("from_name", "RadioLog Pro User")
                    put("name", "RadioLog Pro User")
                    put("subject", "[RadioLog Pro Support] $subject")
                    put("message", emailBody)
                }

                val requestBody = json.toString().toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url("https://api.web3forms.com/submit")
                    .post(requestBody)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    val respBody = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val jsonResp = try { JSONObject(respBody) } catch (_: Exception) { null }
                        if (jsonResp?.optBoolean("success", false) == true) {
                            directSendSuccess = true
                        } else {
                            val msg = jsonResp?.optString("message") ?: "Web3Forms submission failed"
                            android.util.Log.e("SupportService", "Web3Forms error: $msg")
                            lastDeliveryError = msg
                        }
                    } else {
                        lastDeliveryError = "Web3Forms HTTP ${response.code}"
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("SupportService", "Error sending email via Web3Forms", e)
                lastDeliveryError = e.message
            }
        }

        // 4. Attempt Resend API if Web3Forms not used/successful
        if (!directSendSuccess) {
            val brevoKey = try {
                com.example.BuildConfig.BREVO_API_KEY.trim().removeSurrounding("\"").removeSurrounding("'")
            } catch (_: Exception) { "" }

            if (brevoKey.isNotBlank() && !brevoKey.equals("PLACEHOLDER", ignoreCase = true)) {
                try {
                    val json = JSONObject().apply {
                        put("sender", JSONObject().apply {
                            put("name", "RadioLog Pro Support")
                            put("email", "radiologpro.support@gmail.com")
                        })
                        put("to", JSONArray().apply {
                            put(JSONObject().apply { put("email", "radiologpro.support@gmail.com") })
                        })
                        put("replyTo", JSONObject().apply { put("email", email) })
                        put("subject", "[RadioLog Pro Support] $subject")
                        put("textContent", emailBody)
                    }

                    val requestBody = json.toString().toRequestBody("application/json".toMediaType())
                    val request = Request.Builder()
                        .url("https://api.brevo.com/v3/smtp/email")
                        .post(requestBody)
                        .addHeader("api-key", brevoKey)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Accept", "application/json")
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            directSendSuccess = true
                        } else {
                            val errBody = response.body?.string().orEmpty()
                            android.util.Log.e("SupportService", "Brevo failed HTTP ${response.code}: $errBody")
                            lastDeliveryError = "Brevo HTTP ${response.code}"
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SupportService", "Error sending email via Brevo", e)
                    lastDeliveryError = e.message
                }
            }
        }

        // 5. Attempt Formspree if configured
        if (!directSendSuccess) {
            val formspreeId = try {
                com.example.BuildConfig.FORMSPREE_ID.trim().removeSurrounding("\"").removeSurrounding("'")
            } catch (_: Exception) { "" }

            if (formspreeId.isNotBlank() && !formspreeId.equals("PLACEHOLDER", ignoreCase = true)) {
                try {
                    val json = JSONObject().apply {
                        put("email", email)
                        put("subject", "[RadioLog Pro Support] $subject")
                        put("message", emailBody)
                    }

                    val requestBody = json.toString().toRequestBody("application/json".toMediaType())
                    val request = Request.Builder()
                        .url("https://formspree.io/f/$formspreeId")
                        .post(requestBody)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Accept", "application/json")
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            directSendSuccess = true
                        } else {
                            lastDeliveryError = "Formspree HTTP ${response.code}"
                        }
                    }
                } catch (e: Exception) {
                    lastDeliveryError = e.message
                }
            }
        }

        if (directSendSuccess) {
            return@withContext Result.success(Unit)
        }

        val failureReason = lastDeliveryError ?: "Direct email service not configured"
        Result.failure(Exception(failureReason))
    }
}
