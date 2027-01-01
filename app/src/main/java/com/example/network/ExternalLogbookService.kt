package com.example.network

import android.util.Log
import com.example.data.Qso
import com.example.util.AdifHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ExternalUploadResult(
    val success: Boolean,
    val message: String
)

object ExternalLogbookService {
    private const val TAG = "ExternalLogbookService"
    private const val EQSL_UPLOAD_URL = "https://www.eqsl.cc/qslcard/importADIF.cfm"
    private const val CLUBLOG_UPLOAD_URL = "https://clublog.org/putlogs.php"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    fun buildEqslAdif(
        qsos: List<Qso>,
        stationCallsign: String,
        username: String,
        password: String,
        qthNickname: String
    ): String {
        val cleanUser = username.trim().uppercase(Locale.US)
        val cleanPass = password
        val cleanNick = qthNickname.trim()
        val header = buildString {
            append("<ADIF_VER:5>3.1.4\n")
            append("<PROGRAMID:12>RadioLog Pro\n")
            append("<EQSL_USER:${cleanUser.length}>$cleanUser\n")
            append("<EQSL_PSWD:${cleanPass.length}>$cleanPass\n")
            if (cleanNick.isNotEmpty()) {
                append("<APP_EQSL_QTH_NICKNAME:${cleanNick.length}>$cleanNick\n")
            }
            append("<EOH>\n\n")
        }
        val bodyAdif = AdifHelper.exportToAdif(qsos, stationCallsign)
        val records = bodyAdif.substringAfter("<EOH>", bodyAdif).trimStart()
        return header + records
    }

    fun parseEqslResponse(body: String): ExternalUploadResult {
        val plain = body.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
        val lower = plain.lowercase(Locale.US)
        return when {
            lower.contains("no match on e-mail/password") ||
                lower.contains("no such user") ||
                lower.contains("invalid password") ||
                lower.contains("error:") -> ExternalUploadResult(
                success = false,
                message = plain.take(200).ifBlank { "eQSL rejected credentials or ADIF upload." }
            )
            lower.contains("result:") && lower.contains("records added") -> ExternalUploadResult(
                success = true,
                message = plain.substringAfter("Result:", plain).trim().take(160)
            )
            lower.contains("records added") || lower.contains("accepted") || lower.contains("processed") -> ExternalUploadResult(
                success = true,
                message = plain.take(160).ifBlank { "Uploaded to eQSL.cc successfully." }
            )
            else -> ExternalUploadResult(
                success = false,
                message = plain.take(180).ifBlank { "Unexpected response from eQSL.cc." }
            )
        }
    }

    suspend fun uploadToEqsl(
        qsos: List<Qso>,
        stationCallsign: String,
        username: String,
        password: String,
        qthNickname: String = ""
    ): ExternalUploadResult = withContext(Dispatchers.IO) {
        if (qsos.isEmpty()) {
            return@withContext ExternalUploadResult(false, "No QSOs in this log to upload.")
        }
        if (username.isBlank() || password.isBlank()) {
            return@withContext ExternalUploadResult(false, "Please save your eQSL username and password first.")
        }
        try {
            val adif = buildEqslAdif(qsos, stationCallsign, username, password, qthNickname)
            val formBody = FormBody.Builder()
                .add("ADIFData", adif)
                .build()
            val request = Request.Builder()
                .url(EQSL_UPLOAD_URL)
                .post(formBody)
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ExternalUploadResult(false, "eQSL returned HTTP ${response.code}.")
                }
                parseEqslResponse(body)
            }
        } catch (e: Exception) {
            Log.w(TAG, "eQSL upload failed: ${e.message}")
            ExternalUploadResult(false, "Upload failed: ${e.localizedMessage ?: "network error"}")
        }
    }

    suspend fun uploadToClubLog(
        qsos: List<Qso>,
        stationCallsign: String,
        email: String,
        password: String,
        clubLogCallsign: String,
        apiKey: String
    ): ExternalUploadResult = withContext(Dispatchers.IO) {
        if (qsos.isEmpty()) {
            return@withContext ExternalUploadResult(false, "No QSOs in this log to upload.")
        }
        if (email.isBlank() || password.isBlank() || clubLogCallsign.isBlank() || apiKey.isBlank()) {
            return@withContext ExternalUploadResult(false, "Please complete all Club Log fields first.")
        }
        try {
            val adif = AdifHelper.exportToAdif(qsos, stationCallsign)
            val fileBody = adif.toByteArray(Charsets.UTF_8)
                .toRequestBody("text/plain; charset=utf-8".toMediaType())
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("email", email.trim())
                .addFormDataPart("password", password)
                .addFormDataPart("callsign", clubLogCallsign.trim().uppercase(Locale.US))
                .addFormDataPart("api", apiKey.trim())
                .addFormDataPart("file", "log.adi", fileBody)
                .build()
            val request = Request.Builder()
                .url(CLUBLOG_UPLOAD_URL)
                .post(multipart)
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string()?.trim().orEmpty()
                if (response.isSuccessful) {
                    ExternalUploadResult(
                        true,
                        body.take(160).ifBlank { "Uploaded ${qsos.size} QSO(s) to Club Log." }
                    )
                } else {
                    ExternalUploadResult(
                        false,
                        "Club Log HTTP ${response.code}: ${body.take(140).ifBlank { "Check credentials and API key." }}"
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Club Log upload failed: ${e.message}")
            ExternalUploadResult(false, "Upload failed: ${e.localizedMessage ?: "network error"}")
        }
    }
}
