package com.example.network

import android.util.Log
import com.example.data.Qso
import com.example.util.AdifHelper
import com.example.util.CallsignHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class ExternalUploadResult(
    val success: Boolean,
    val message: String
)

data class LotwSyncResult(
    val success: Boolean,
    val message: String,
    val totalConfirmations: Int = 0,
    val matchedInCurrentLog: Int = 0,
    val lastQslTimestamp: String = ""
)

object ExternalLogbookService {
    private const val TAG = "ExternalLogbookService"
    private const val EQSL_UPLOAD_URL = "https://www.eqsl.cc/qslcard/importADIF.cfm"
    private const val EQSL_INBOX_URL = "https://www.eqsl.cc/qslcard/DownloadInBox.cfm"
    private const val LOTW_REPORT_URL = "https://lotw.arrl.org/lotwuser/lotwreport.adi"
    private const val LOTW_UPLOAD_URL = "https://lotw.arrl.org/lotw/upload"
    const val LOTW_PORTAL_URL = "https://lotw.arrl.org/lotwuser/default"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun stripHtml(html: String): String {
        val withoutScripts = html
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
        return withoutScripts
            .replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    // =========================================================================
    // eQSL.cc API
    // =========================================================================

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
        val plain = stripHtml(body)
        val lower = plain.lowercase(Locale.US)
        return when {
            lower.contains("no match on e-mail/password") ||
                lower.contains("no such user") ||
                lower.contains("no such callsign") ||
                lower.contains("invalid password") ||
                lower.contains("error:") -> ExternalUploadResult(
                success = false,
                message = extractEqslError(plain).ifBlank { "eQSL rejected credentials or ADIF upload." }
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

    private fun extractEqslError(plain: String): String {
        val idx = plain.indexOf("Error:", ignoreCase = true)
        return if (idx >= 0) {
            plain.substring(idx).trim().take(180)
        } else {
            plain.take(180)
        }
    }

    fun parseEqslValidationResponse(body: String): ExternalUploadResult {
        val plain = stripHtml(body)
        val lower = plain.lowercase(Locale.US)
        val lowerRaw = body.lowercase(Locale.US)
        return when {
            lower.contains("error:") ||
                lower.contains("no such callsign") ||
                lower.contains("no such username") ||
                lower.contains("no such user") ||
                lower.contains("no match on") ||
                lower.contains("invalid password") ||
                lower.contains("incorrect password") ||
                lower.contains("not a valid qth") ||
                (lower.contains("qthnickname") && lower.contains("not found")) -> ExternalUploadResult(
                success = false,
                message = extractEqslError(plain).ifBlank { "Invalid eQSL.cc credentials or QTH Nickname." }
            )
            lower.contains("your adif log file has been built") ||
                lower.contains("you have no log entries") ||
                lower.contains("no records found") ||
                lowerRaw.contains("/downloadedfiles/") ||
                lowerRaw.contains("<eoh>") -> ExternalUploadResult(
                success = true,
                message = "Connected to eQSL.cc."
            )
            else -> ExternalUploadResult(
                success = false,
                message = plain.take(180).ifBlank { "Unable to verify eQSL.cc account." }
            )
        }
    }

    suspend fun validateEqslCredentials(
        username: String,
        password: String,
        qthNickname: String = ""
    ): ExternalUploadResult = withContext(Dispatchers.IO) {
        val cleanUser = username.trim().uppercase(Locale.US)
        val cleanNick = qthNickname.trim()
        if (cleanUser.isBlank() || password.isBlank()) {
            return@withContext ExternalUploadResult(false, "Please enter your eQSL username and password.")
        }
        try {
            val urlBuilder = EQSL_INBOX_URL.toHttpUrl().newBuilder()
                .addQueryParameter("UserName", cleanUser)
                .addQueryParameter("Password", password)
                .addQueryParameter("RcvdSince", "20990101")
            if (cleanNick.isNotEmpty()) {
                urlBuilder.addQueryParameter("QTHNickname", cleanNick)
            }
            val request = Request.Builder()
                .url(urlBuilder.build())
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ExternalUploadResult(false, "eQSL returned HTTP ${response.code}.")
                }
                parseEqslValidationResponse(body)
            }
        } catch (e: Exception) {
            Log.w(TAG, "eQSL validation failed: ${e.message}")
            ExternalUploadResult(false, "Connection failed: ${e.localizedMessage ?: "network error"}")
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
            return@withContext ExternalUploadResult(false, "Please connect your eQSL.cc account first.")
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

    // =========================================================================
    // ARRL LoTW API (lotwreport.adi & .tq8 HTTPS upload)
    // =========================================================================

    fun parseLotwValidationResponse(body: String): ExternalUploadResult {
        val lower = body.lowercase(Locale.US)
        val isHtml = lower.contains("<html") || lower.contains("<!doctype html")
        return when {
            lower.contains("username/password incorrect") -> ExternalUploadResult(
                success = false,
                message = "Invalid LoTW username or password."
            )
            !isHtml && (
                lower.contains("arrl logbook of the world status report") ||
                    lower.contains("<programid:4>lotw") ||
                    lower.contains("<eoh>")
                ) -> ExternalUploadResult(
                success = true,
                message = "Connected to ARRL LoTW."
            )
            isHtml -> {
                val plain = stripHtml(body)
                ExternalUploadResult(
                    success = false,
                    message = if (plain.contains("password", ignoreCase = true)) {
                        "Invalid LoTW username or password."
                    } else {
                        "LoTW authentication failed. Please check your credentials."
                    }
                )
            }
            else -> ExternalUploadResult(
                success = false,
                message = "Unexpected response from LoTW."
            )
        }
    }

    suspend fun validateLotwCredentials(
        username: String,
        password: String
    ): ExternalUploadResult = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.isBlank() || password.isBlank()) {
            return@withContext ExternalUploadResult(false, "Please enter your LoTW username and password.")
        }
        try {
            val url = LOTW_REPORT_URL.toHttpUrl().newBuilder()
                .addQueryParameter("login", cleanUser)
                .addQueryParameter("password", password)
                .addQueryParameter("qso_query", "1")
                .addQueryParameter("qso_qsl", "yes")
                .addQueryParameter("qso_qslsince", "2099-01-01")
                .build()
            val request = Request.Builder()
                .url(url)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ExternalUploadResult(false, "LoTW returned HTTP ${response.code}.")
                }
                parseLotwValidationResponse(body)
            }
        } catch (e: Exception) {
            Log.w(TAG, "LoTW validation failed: ${e.message}")
            ExternalUploadResult(false, "Connection failed: ${e.localizedMessage ?: "network error"}")
        }
    }

    private fun extractAdifTagValue(adif: String, tagName: String): String {
        val regex = Regex("<${Regex.escape(tagName)}:(\\d+)(?::[^>]*)?>", RegexOption.IGNORE_CASE)
        val match = regex.find(adif) ?: return ""
        val len = match.groupValues[1].toIntOrNull() ?: return ""
        val start = match.range.last + 1
        if (start >= adif.length) return ""
        val end = (start + len).coerceAtMost(adif.length)
        return adif.substring(start, end).trim()
    }

    fun parseLotwReportResponse(
        body: String,
        localQsos: List<Qso>,
        logName: String
    ): LotwSyncResult {
        val validation = parseLotwValidationResponse(body)
        if (!validation.success) {
            return LotwSyncResult(success = false, message = validation.message)
        }
        val numRec = extractAdifTagValue(body, "APP_LoTW_NUMREC").toIntOrNull()
        val lastQsl = extractAdifTagValue(body, "APP_LoTW_LASTQSL")
        val confirmedQsos = AdifHelper.parseAdif(body, logProfileId = 0)
        val total = numRec ?: confirmedQsos.size

        val utcDateFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val confirmedKeys = confirmedQsos.mapTo(mutableSetOf()) { q ->
            val baseCall = CallsignHelper.extractBaseCallsign(q.callsign).uppercase(Locale.US)
            val dateStr = utcDateFmt.format(Date(q.startDate))
            "$baseCall|${q.band.lowercase(Locale.US)}|$dateStr"
        }
        val matched = localQsos.count { q ->
            val baseCall = CallsignHelper.extractBaseCallsign(q.callsign).uppercase(Locale.US)
            val dateStr = utcDateFmt.format(Date(q.startDate))
            "$baseCall|${q.band.lowercase(Locale.US)}|$dateStr" in confirmedKeys
        }

        val logLabel = logName.ifBlank { "current log" }
        val msg = if (total == 0) {
            "Connected to LoTW. No QSL confirmations found yet."
        } else {
            "LoTW sync complete: $total confirmation(s) on LoTW ($matched matched in '$logLabel')."
        }
        return LotwSyncResult(
            success = true,
            message = msg,
            totalConfirmations = total,
            matchedInCurrentLog = matched,
            lastQslTimestamp = lastQsl
        )
    }

    suspend fun syncLotwConfirmations(
        username: String,
        password: String,
        localQsos: List<Qso>,
        logName: String
    ): LotwSyncResult = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.isBlank() || password.isBlank()) {
            return@withContext LotwSyncResult(false, "Please connect your LoTW account first.")
        }
        try {
            val url = LOTW_REPORT_URL.toHttpUrl().newBuilder()
                .addQueryParameter("login", cleanUser)
                .addQueryParameter("password", password)
                .addQueryParameter("qso_query", "1")
                .addQueryParameter("qso_qsl", "yes")
                .addQueryParameter("qso_qsldetail", "yes")
                .build()
            val request = Request.Builder()
                .url(url)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext LotwSyncResult(false, "LoTW returned HTTP ${response.code}.")
                }
                parseLotwReportResponse(body, localQsos, logName)
            }
        } catch (e: Exception) {
            Log.w(TAG, "LoTW confirmation sync failed: ${e.message}")
            LotwSyncResult(false, "LoTW sync failed: ${e.localizedMessage ?: "network error"}")
        }
    }

    fun parseLotwUploadResponse(body: String): ExternalUploadResult {
        val plain = stripHtml(body)
        val lower = plain.lowercase(Locale.US)
        return when {
            lower.contains("queued for processing") ||
                lower.contains("file accepted") ||
                lower.contains("accepted for processing") -> ExternalUploadResult(
                success = true,
                message = "Signed .tq8 file uploaded and queued for processing by ARRL LoTW."
            )
            lower.contains("error") || lower.contains("invalid") || lower.contains("rejected") || lower.contains("corrupt") -> ExternalUploadResult(
                success = false,
                message = plain.take(180).ifBlank { "LoTW rejected the uploaded .tq8 file." }
            )
            else -> ExternalUploadResult(
                success = false,
                message = plain.take(180).ifBlank { "Unexpected response from LoTW upload service." }
            )
        }
    }

    suspend fun uploadLotwTq8(
        tq8Bytes: ByteArray,
        fileName: String
    ): ExternalUploadResult = withContext(Dispatchers.IO) {
        if (tq8Bytes.isEmpty()) {
            return@withContext ExternalUploadResult(false, "The selected .tq8 file is empty.")
        }
        val safeName = fileName.trim().ifBlank { "log.tq8" }.let {
            if (it.lowercase(Locale.US).endsWith(".tq8")) it else "$it.tq8"
        }
        try {
            val fileBody = tq8Bytes.toRequestBody("application/octet-stream".toMediaType())
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upfile", safeName, fileBody)
                .build()
            val request = Request.Builder()
                .url(LOTW_UPLOAD_URL)
                .post(multipart)
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext ExternalUploadResult(false, "LoTW upload returned HTTP ${response.code}.")
                }
                parseLotwUploadResponse(body)
            }
        } catch (e: Exception) {
            Log.w(TAG, "LoTW .tq8 upload failed: ${e.message}")
            ExternalUploadResult(false, "Upload failed: ${e.localizedMessage ?: "network error"}")
        }
    }
}
