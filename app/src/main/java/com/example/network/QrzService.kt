package com.example.network

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

data class QrzResponse(
    val callsign: String? = null,
    val name: String? = null,
    val country: String? = null,
    val dxcc: String? = null,
    val grid: String? = null,
    val itu: String? = null,
    val cq: String? = null,
    val user: String? = null
)

enum class QrzApiKeyValidationResult {
    VALID,
    INVALID,
    NETWORK_ERROR
}

class QrzService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val authMutex = Mutex()
    @Volatile
    private var sessionKey: String? = null

    @Volatile
    private var currentUsername: String? = null

    suspend fun checkQrzConnection(username: String, password: String): Boolean = withContext(Dispatchers.IO) {
        authenticate(username, password) != null
    }

    suspend fun validateQrzApiKey(apiKey: String): QrzApiKeyValidationResult = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isBlank()) return@withContext QrzApiKeyValidationResult.INVALID
        val url = "https://logbook.qrz.com/api"
        val requestBody = okhttp3.FormBody.Builder()
            .add("KEY", trimmed)
            .add("ACTION", "STATUS")
            .build()
        val request = Request.Builder().url(url).post(requestBody).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext QrzApiKeyValidationResult.INVALID
                return@withContext if (body.contains("RESULT=OK")) {
                    QrzApiKeyValidationResult.VALID
                } else {
                    QrzApiKeyValidationResult.INVALID
                }
            }
        } catch (e: java.io.IOException) {
            Log.e("QrzService", "API Key Check Network Error", e)
            QrzApiKeyValidationResult.NETWORK_ERROR
        } catch (e: Exception) {
            Log.e("QrzService", "API Key Check Error", e)
            QrzApiKeyValidationResult.INVALID
        }
    }

    suspend fun checkQrzApiKey(apiKey: String): Boolean =
        validateQrzApiKey(apiKey) == QrzApiKeyValidationResult.VALID

    suspend fun insertQso(adif: String, apiKey: String): Boolean = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || adif.isBlank()) return@withContext false
        val url = "https://logbook.qrz.com/api"
        val requestBody = okhttp3.FormBody.Builder()
            .add("KEY", apiKey)
            .add("ACTION", "INSERT")
            .add("ADIF", adif)
            .build()
        val request = Request.Builder().url(url).post(requestBody).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext false
                return@withContext body.contains("RESULT=OK")
            }
        } catch (e: Exception) {
            Log.e("QrzService", "Insert Error", e)
            false
        }
    }

    suspend fun lookupCallsign(callsign: String, username: String, password: String): QrzResponse? = withContext(Dispatchers.IO) {
        try {
            var activeKey = authMutex.withLock {
                if (sessionKey == null || currentUsername != username) {
                    currentUsername = username
                    sessionKey = authenticate(username, password)
                }
                sessionKey
            } ?: return@withContext null

            var response = fetchCallsignData(callsign, activeKey)
            if (response == null || response.contains("<error>Session Timeout</error>", ignoreCase = true) || response.contains("<error>Invalid session key</error>", ignoreCase = true)) {
                activeKey = authMutex.withLock {
                    sessionKey = authenticate(username, password)
                    sessionKey
                } ?: return@withContext null
                response = fetchCallsignData(callsign, activeKey)
            }

            response?.let { parseQrzResponse(it) }
        } catch (e: Exception) {
            Log.e("QrzService", "Error looking up callsign", e)
            null
        }
    }

    private fun authenticate(username: String, password: String): String? {
        if (username.isEmpty() || password.isEmpty()) {
            Log.e("QrzService", "QRZ credentials not set")
            return null
        }

        val formBody = okhttp3.FormBody.Builder()
            .add("username", username)
            .add("password", password)
            .build()
        val request = Request.Builder()
            .url("https://xmldata.qrz.com/xml/current/")
            .post(formBody)
            .build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return null
                return parseSessionKey(body)
            }
        } catch (e: Exception) {
            Log.e("QrzService", "Auth error: ${e.javaClass.simpleName}")
            return null
        }
    }

    private fun fetchCallsignData(callsign: String, sessionKey: String): String? {
        val url = "https://xmldata.qrz.com/xml/current/".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("s", sessionKey)
            ?.addQueryParameter("callsign", callsign)
            ?.build()
            ?: return null
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { response ->
                return response.body?.string()
            }
        } catch (e: Exception) {
            Log.e("QrzService", "Fetch error", e)
            return null
        }
    }

    private fun parseSessionKey(xml: String): String? {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var currentTag = ""
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> currentTag = parser.name.lowercase(java.util.Locale.ROOT)
                XmlPullParser.TEXT -> {
                    if (currentTag == "key") {
                        return parser.text
                    }
                }
                XmlPullParser.END_TAG -> currentTag = ""
            }
            eventType = parser.next()
        }
        return null
    }

    private fun parseQrzResponse(xml: String): QrzResponse {
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var eventType = parser.eventType
        var currentTag = ""
        
        var call: String? = null
        var name: String? = null
        var country: String? = null
        var dxcc: String? = null
        var grid: String? = null
        var itu: String? = null
        var cq: String? = null
        var user: String? = null
        var lat: Double? = null
        var lon: Double? = null

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> currentTag = parser.name.lowercase(java.util.Locale.ROOT)
                XmlPullParser.TEXT -> {
                    val text = parser.text.trim()
                    if (text.isNotEmpty()) {
                        when (currentTag) {
                            "call" -> call = text
                            "fname" -> if (name == null) name = text else name = "$text $name"
                            "name" -> if (name == null) name = text else name = "$name $text".trim()
                            "land", "country" -> country = text
                            "dxcc" -> dxcc = text
                            "grid" -> grid = com.example.util.LocationHelper.formatGridSquare(text)
                            "lat" -> lat = text.toDoubleOrNull()
                            "lon" -> lon = text.toDoubleOrNull()
                            "ituzone", "itu" -> itu = text
                            "cqzone", "cqz" -> cq = text
                            "user" -> user = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> currentTag = ""
            }
            eventType = parser.next()
        }

        if (grid.isNullOrBlank() && lat != null && lon != null) {
            grid = com.example.util.LocationHelper.getGridSquare(lat, lon)
        }

        // Cross-verify with official ARRL reference dataset
        val prefixData = call?.let { getPrefixData(it) } ?: emptyMap()
        
        // If QRZ provided a country name or callsign prefix, ensure DXCC, ITU, and CQ match the official ARRL reference
        val officialByPrefix = prefixData
        val officialByCountry = country?.takeIf { it.isNotBlank() }?.let { getDxccDataByCountry(it) }

        // Preferred authoritative DXCC and zones from official ARRL list
        val resolvedDxcc = officialByPrefix["dxcc"]
            ?: officialByCountry?.get("dxcc")
            ?: dxcc

        val resolvedCountry = officialByPrefix["country"]
            ?: officialByCountry?.get("country")
            ?: country

        val resolvedItu = itu?.takeIf { it.isNotBlank() }
            ?: officialByPrefix["itu"]
            ?: officialByCountry?.get("itu")

        val resolvedCq = cq?.takeIf { it.isNotBlank() }
            ?: officialByPrefix["cq"]
            ?: officialByCountry?.get("cq")

        return QrzResponse(
            callsign = call,
            name = name?.trim(),
            country = resolvedCountry,
            dxcc = resolvedDxcc,
            grid = grid?.takeIf { it.isNotBlank() }?.let { com.example.util.LocationHelper.formatGridSquare(it) },
            itu = resolvedItu,
            cq = resolvedCq,
            user = user
        )
    }
}
