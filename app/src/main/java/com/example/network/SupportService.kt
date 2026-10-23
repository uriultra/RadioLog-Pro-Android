package com.example.network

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

class SupportService {
    private val client = OkHttpClient()

    suspend fun sendSupportTicket(
        email: String,
        subject: String,
        message: String,
        appVersion: String = "1.0.0",
        osVersion: String = android.os.Build.VERSION.RELEASE,
        deviceModel: String = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val ticket = hashMapOf(
                "email" to email,
                "subject" to subject,
                "message" to message,
                "appVersion" to appVersion,
                "osVersion" to osVersion,
                "deviceModel" to deviceModel,
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("support_tickets").add(ticket).await()
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("SupportService", "Error saving support ticket to Firestore", e)
            Result.failure(e)
        }
    }

    suspend fun sendSupportEmail(
        email: String,
        subject: String,
        message: String,
        apiKey: String = "",
        appVersion: String = "1.0.0",
        osVersion: String = android.os.Build.VERSION.RELEASE,
        deviceModel: String = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        // 1. First attempt: Send directly to Firebase Firestore backend
        val ticketResult = sendSupportTicket(
            email = email,
            subject = subject,
            message = message,
            appVersion = appVersion,
            osVersion = osVersion,
            deviceModel = deviceModel
        )
        if (ticketResult.isSuccess) {
            return@withContext ticketResult
        }

        // 2. Second attempt: If Resend API key is configured, try Resend API
        val cleanApiKey = apiKey.trim().removeSurrounding("\"").removeSurrounding("'")
        if (cleanApiKey.isNotBlank() && 
            !cleanApiKey.equals("PLACEHOLDER", ignoreCase = true) && 
            !cleanApiKey.equals("MY_RESEND_API_KEY", ignoreCase = true)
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
                val authHeader = if (cleanApiKey.startsWith("Bearer ", ignoreCase = true)) cleanApiKey else "Bearer $cleanApiKey"
                val request = Request.Builder()
                    .url("https://api.resend.com/emails")
                    .post(requestBody)
                    .addHeader("Authorization", authHeader)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string()
                    if (response.isSuccessful) {
                        return@withContext Result.success(Unit)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("SupportService", "Error sending email via Resend", e)
            }
        }

        // Return the ticket failure to trigger client-side email app fallback
        ticketResult
    }
}
