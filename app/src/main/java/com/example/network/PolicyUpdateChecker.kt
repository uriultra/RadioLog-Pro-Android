package com.example.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.regex.Pattern

object PolicyUpdateChecker {
    const val PRIVACY_POLICY_URL = "https://www.privacy-policy.radiologpro.info/"
    const val TERMS_CONDITIONS_URL = "https://www.terms-and-conditions.radiologpro.info/"

    private const val PREFS_NAME = "policy_check_prefs_v2"
    private const val KEY_PRIVACY_HASH = "privacy_policy_hash_v2"
    private const val KEY_PRIVACY_DATE = "privacy_policy_date_v2"
    private const val KEY_TERMS_HASH = "terms_conditions_hash_v2"
    private const val KEY_TERMS_DATE = "terms_conditions_date_v2"
    private const val KEY_SETUP_COMPLETED = "policy_initial_setup_completed"

    // Baseline values corresponding to the app release / ship state prior to user modifications
    const val DEFAULT_PRIVACY_DATE = "September 2026"
    const val DEFAULT_PRIVACY_HASH = "8075da07233e66623aeebf8286a64cc11f110c834b676d98bd8328726998675b"

    const val DEFAULT_TERMS_DATE = "September 2026"
    const val DEFAULT_TERMS_HASH = "eade0ef66afd66de7c70a7c74e50567a451cad8d6793f972e64d1faf2550deb8"

    data class PageContent(
        val lastUpdated: String,
        val hash: String
    )

    data class CheckResult(
        val privacyPolicyUpdated: Boolean,
        val termsUpdated: Boolean,
        val newPrivacyHash: String? = null,
        val newPrivacyDate: String? = null,
        val newTermsHash: String? = null,
        val newTermsDate: String? = null
    ) {
        val hasAnyUpdate: Boolean get() = privacyPolicyUpdated || termsUpdated
    }

    @Volatile
    private var lastCheckResult: CheckResult? = null

    fun fetchPageContent(urlString: String): PageContent? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 10000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) RadioLogPro")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return null
            }

            val reader = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8))
            val rawHtml = reader.use { it.readText() }

            // Unescape common HTML entities
            var text = rawHtml
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ")

            // Strip style and script tags
            text = text.replace(Regex("<style[^>]*>.*?</style>", RegexOption.DOT_MATCHES_ALL), " ")
            text = text.replace(Regex("<script[^>]*>.*?</script>", RegexOption.DOT_MATCHES_ALL), " ")
            text = text.replace(Regex("<[^>]+>"), " ")
            val clean = text.replace(Regex("\\s+"), " ").trim()

            // Extract "Last Updated: ..." if available
            val pattern = Pattern.compile("Last Updated:\\s*([^\\n\\r]+?)(?:\\s+\\d+\\.|\\s*$)", Pattern.CASE_INSENSITIVE)
            val matcher = pattern.matcher(clean)
            val lastUpdated = if (matcher.find()) matcher.group(1)?.trim().orEmpty() else ""

            // Extract core policy content between title and Google Sites footer
            val startMatch = Pattern.compile("RadioLog Pro\\s*-\\s*(?:Privacy Policy|Terms\\s*&\\s*Conditions)", Pattern.CASE_INSENSITIVE).matcher(clean)
            val startPos = if (startMatch.find()) startMatch.start() else 0
            val endPos = clean.indexOf("Google Sites Report abuse")
            val core = if (endPos != -1 && endPos > startPos) {
                clean.substring(startPos, endPos).trim()
            } else {
                clean.substring(startPos).trim()
            }

            val md = MessageDigest.getInstance("SHA-256")
            val hashBytes = md.digest(core.toByteArray(Charsets.UTF_8))
            val hashStr = hashBytes.joinToString("") { "%02x".format(it) }

            PageContent(lastUpdated = lastUpdated, hash = hashStr)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun checkForUpdates(context: Context): CheckResult = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // If initial setup is not completed, do not report policy updates
        if (!isSetupCompleted(context)) {
            return@withContext CheckResult(privacyPolicyUpdated = false, termsUpdated = false)
        }

        val storedPrivacyHash = prefs.getString(KEY_PRIVACY_HASH, null)
        val storedPrivacyDate = prefs.getString(KEY_PRIVACY_DATE, null)

        val storedTermsHash = prefs.getString(KEY_TERMS_HASH, null)
        val storedTermsDate = prefs.getString(KEY_TERMS_DATE, null)

        val privacyData = fetchPageContent(PRIVACY_POLICY_URL)
        val termsData = fetchPageContent(TERMS_CONDITIONS_URL)

        if (privacyData == null && termsData == null) {
            return@withContext CheckResult(privacyPolicyUpdated = false, termsUpdated = false)
        }

        // If baseline has never been recorded in prefs, initialize it now from current data and return no updates
        if (storedPrivacyHash == null || storedTermsHash == null) {
            prefs.edit().apply {
                putBoolean(KEY_SETUP_COMPLETED, true)
                if (storedPrivacyHash == null) {
                    putString(KEY_PRIVACY_HASH, privacyData?.hash ?: DEFAULT_PRIVACY_HASH)
                    putString(KEY_PRIVACY_DATE, privacyData?.lastUpdated?.ifEmpty { DEFAULT_PRIVACY_DATE } ?: DEFAULT_PRIVACY_DATE)
                }
                if (storedTermsHash == null) {
                    putString(KEY_TERMS_HASH, termsData?.hash ?: DEFAULT_TERMS_HASH)
                    putString(KEY_TERMS_DATE, termsData?.lastUpdated?.ifEmpty { DEFAULT_TERMS_DATE } ?: DEFAULT_TERMS_DATE)
                }
                apply()
            }
            return@withContext CheckResult(privacyPolicyUpdated = false, termsUpdated = false)
        }

        val privacyUpdated = if (privacyData != null) {
            val hashChanged = privacyData.hash != storedPrivacyHash
            val dateChanged = privacyData.lastUpdated.isNotEmpty() && !storedPrivacyDate.isNullOrEmpty() && privacyData.lastUpdated != storedPrivacyDate
            hashChanged || dateChanged
        } else false

        val termsUpdated = if (termsData != null) {
            val hashChanged = termsData.hash != storedTermsHash
            val dateChanged = termsData.lastUpdated.isNotEmpty() && !storedTermsDate.isNullOrEmpty() && termsData.lastUpdated != storedTermsDate
            hashChanged || dateChanged
        } else false

        val result = CheckResult(
            privacyPolicyUpdated = privacyUpdated,
            termsUpdated = termsUpdated,
            newPrivacyHash = privacyData?.hash,
            newPrivacyDate = privacyData?.lastUpdated,
            newTermsHash = termsData?.hash,
            newTermsDate = termsData?.lastUpdated
        )
        lastCheckResult = result
        result
    }

    fun isSetupCompleted(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SETUP_COMPLETED, false)
    }

    fun markSetupCompleted(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SETUP_COMPLETED, true).apply()
    }

    fun recordDefaultBaseline(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putBoolean(KEY_SETUP_COMPLETED, true)
            if (!prefs.contains(KEY_PRIVACY_HASH)) {
                putString(KEY_PRIVACY_HASH, DEFAULT_PRIVACY_HASH)
                putString(KEY_PRIVACY_DATE, DEFAULT_PRIVACY_DATE)
            }
            if (!prefs.contains(KEY_TERMS_HASH)) {
                putString(KEY_TERMS_HASH, DEFAULT_TERMS_HASH)
                putString(KEY_TERMS_DATE, DEFAULT_TERMS_DATE)
            }
            apply()
        }
    }

    fun acknowledgeUpdate(context: Context, result: CheckResult? = null) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val res = result ?: lastCheckResult
        prefs.edit().apply {
            putBoolean(KEY_SETUP_COMPLETED, true)
            if (res != null) {
                res.newPrivacyHash?.let { putString(KEY_PRIVACY_HASH, it) }
                res.newPrivacyDate?.let { putString(KEY_PRIVACY_DATE, it) }
                res.newTermsHash?.let { putString(KEY_TERMS_HASH, it) }
                res.newTermsDate?.let { putString(KEY_TERMS_DATE, it) }
            }
            apply()
        }
    }

    suspend fun recordCurrentBaseline(context: Context) = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val privacyData = fetchPageContent(PRIVACY_POLICY_URL)
        val termsData = fetchPageContent(TERMS_CONDITIONS_URL)
        prefs.edit().apply {
            putBoolean(KEY_SETUP_COMPLETED, true)
            putString(KEY_PRIVACY_DATE, privacyData?.lastUpdated?.ifEmpty { DEFAULT_PRIVACY_DATE } ?: DEFAULT_PRIVACY_DATE)
            putString(KEY_PRIVACY_HASH, privacyData?.hash ?: DEFAULT_PRIVACY_HASH)
            putString(KEY_TERMS_DATE, termsData?.lastUpdated?.ifEmpty { DEFAULT_TERMS_DATE } ?: DEFAULT_TERMS_DATE)
            putString(KEY_TERMS_HASH, termsData?.hash ?: DEFAULT_TERMS_HASH)
            apply()
        }
    }
}
