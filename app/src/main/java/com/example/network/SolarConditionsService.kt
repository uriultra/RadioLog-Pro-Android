package com.example.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.concurrent.TimeUnit

data class HfBandCondition(
    val bandRange: String,
    val dayCondition: String,
    val nightCondition: String
)

data class SolarConditions(
    val solarFlux: Int? = null,
    val aIndex: Int? = null,
    val kIndex: Int? = null,
    val sunspots: Int? = null,
    val xray: String? = null,
    val geomagField: String? = null,
    val signalNoise: String? = null,
    val updatedUtc: String? = null,
    val bandConditions: List<HfBandCondition> = emptyList(),
    val sourceName: String = "HamQSL / NOAA"
) {
    fun summaryBadgeText(): String {
        val parts = buildList {
            solarFlux?.let { add("SFI $it") }
            kIndex?.let { add("K $it") }
            aIndex?.let { add("A $it") }
        }
        return if (parts.isEmpty()) "Solar" else parts.joinToString(" · ")
    }
}

object SolarConditionsService {
    private const val TAG = "SolarConditionsService"
    private const val HAMQSL_URL = "https://www.hamqsl.com/solarxml.php"
    private const val NOAA_FLUX_URL = "https://services.swpc.noaa.gov/products/summary/10cm-flux.json"
    private const val NOAA_KP_URL = "https://services.swpc.noaa.gov/products/noaa-planetary-k-index.json"
    private const val CACHE_DURATION_MS = 15L * 60L * 1000L

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cached: SolarConditions? = null

    @Volatile
    private var cachedAtMs: Long = 0L

    suspend fun fetchSolarConditions(forceRefresh: Boolean = false): SolarConditions? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val currentCache = cached
        if (!forceRefresh && currentCache != null && (now - cachedAtMs) < CACHE_DURATION_MS) {
            return@withContext currentCache
        }

        // Primary: HamQSL solar XML (includes SFI, A, K, SSN, X-Ray, and Day/Night HF band openings)
        try {
            val req = Request.Builder()
                .url(HAMQSL_URL)
                .header("User-Agent", "RadioLogPro-Android")
                .build()
            client.newCall(req).execute().use { response ->
                if (response.isSuccessful) {
                    val xml = response.body?.string().orEmpty()
                    val parsed = parseHamQslXml(xml)
                    if (parsed != null) {
                        cached = parsed
                        cachedAtMs = now
                        return@withContext parsed
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "HamQSL fetch failed, trying NOAA fallback: ${e.message}")
        }

        // Fallback: NOAA SWPC JSON summaries
        try {
            var sfi: Int? = null
            var kp: Int? = null
            var updated: String? = null

            val fluxReq = Request.Builder().url(NOAA_FLUX_URL).build()
            client.newCall(fluxReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    sfi = obj.optString("Flux").toDoubleOrNull()?.toInt()
                        ?: obj.optInt("Flux").takeIf { it > 0 }
                    updated = obj.optString("TimeStamp", "").ifBlank { null }
                }
            }

            val kpReq = Request.Builder().url(NOAA_KP_URL).build()
            client.newCall(kpReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    if (arr.length() > 1) {
                        val last = arr.optJSONArray(arr.length() - 1)
                        val kpVal = last?.optString(1)?.toDoubleOrNull()
                        kp = kpVal?.let { Math.round(it).toInt() }
                        if (updated == null) updated = last?.optString(0)?.ifBlank { null }
                    }
                }
            }

            if (sfi != null || kp != null) {
                val fallback = SolarConditions(
                    solarFlux = sfi,
                    kIndex = kp,
                    updatedUtc = updated,
                    sourceName = "NOAA SWPC"
                )
                cached = fallback
                cachedAtMs = now
                return@withContext fallback
            }
        } catch (e: Exception) {
            Log.w(TAG, "NOAA fallback fetch failed: ${e.message}")
        }

        currentCache
    }

    fun parseHamQslXml(xml: String): SolarConditions? {
        if (xml.isBlank()) return null
        return try {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var solarFlux: Int? = null
            var aIndex: Int? = null
            var kIndex: Int? = null
            var sunspots: Int? = null
            var xray: String? = null
            var geomagField: String? = null
            var signalNoise: String? = null
            var updatedUtc: String? = null

            val bandDayMap = linkedMapOf<String, String>()
            val bandNightMap = linkedMapOf<String, String>()

            var currentTag = ""
            var currentBandName = ""
            var currentBandTime = ""
            var eventType = parser.eventType

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.lowercase(java.util.Locale.US)
                        if (currentTag == "band") {
                            currentBandName = parser.getAttributeValue(null, "name").orEmpty().trim()
                            currentBandTime = parser.getAttributeValue(null, "time").orEmpty().trim().lowercase(java.util.Locale.US)
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            when (currentTag) {
                                "updated" -> updatedUtc = text
                                "solarflux" -> solarFlux = text.toDoubleOrNull()?.toInt()
                                "aindex" -> aIndex = text.toDoubleOrNull()?.toInt()
                                "kindex" -> kIndex = text.toDoubleOrNull()?.toInt()
                                "sunspots" -> sunspots = text.toDoubleOrNull()?.toInt()
                                "xray" -> xray = text
                                "geomagfield" -> geomagField = text
                                "signalnoise" -> signalNoise = text
                                "band" -> {
                                    if (currentBandName.isNotEmpty()) {
                                        if (currentBandTime == "day") bandDayMap[currentBandName] = text
                                        else if (currentBandTime == "night") bandNightMap[currentBandName] = text
                                    }
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("band", ignoreCase = true)) {
                            currentBandName = ""
                            currentBandTime = ""
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }

            val allBands = (bandDayMap.keys + bandNightMap.keys).distinct()
            val conditions = allBands.map { name ->
                HfBandCondition(
                    bandRange = name,
                    dayCondition = bandDayMap[name] ?: "—",
                    nightCondition = bandNightMap[name] ?: "—"
                )
            }

            if (solarFlux == null && aIndex == null && kIndex == null && conditions.isEmpty()) {
                null
            } else {
                SolarConditions(
                    solarFlux = solarFlux,
                    aIndex = aIndex,
                    kIndex = kIndex,
                    sunspots = sunspots,
                    xray = xray,
                    geomagField = geomagField,
                    signalNoise = signalNoise,
                    updatedUtc = updatedUtc,
                    bandConditions = conditions,
                    sourceName = "HamQSL / NOAA"
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing HamQSL XML: ${e.message}")
            null
        }
    }
}
