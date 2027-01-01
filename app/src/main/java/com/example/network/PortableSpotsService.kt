package com.example.network

import android.util.Log
import com.example.util.CallsignHelper
import com.example.util.LocationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.Locale
import java.util.concurrent.TimeUnit

object PortableSpotsService {
    private const val TAG = "PortableSpotsService"
    private const val POTA_URL = "https://api.pota.app/spot/activator"
    const val SOTAWATCH_URL = "https://sotawatch.sota.org.uk"

    private val SOTA_REF_PATTERN = Regex("\\b([A-Z0-9]{1,4}/[A-Z0-9]{2,3}-\\d{3})\\b", RegexOption.IGNORE_CASE)
    private val POTA_REF_PATTERN = Regex("\\b([A-Z]{1,2}-\\d{4,5})\\b", RegexOption.IGNORE_CASE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun fetchPotaSpots(): List<DxSpot> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(POTA_URL)
            .header("User-Agent", "RadioLogPro-Android")
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "POTA API HTTP ${response.code}")
                    return@withContext emptyList()
                }
                val body = response.body?.string().orEmpty()
                parsePotaSpotsJson(body)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching POTA spots: ${e.message}")
            throw e
        }
    }

    /**
     * Extracts a portable award reference ("POTA" or "SOTA" paired with the normalized ref)
     * from a free-text DX Cluster spot comment.
     */
    fun extractPortableRefFromComment(comment: String?): Pair<String, String>? {
        if (comment.isNullOrBlank()) return null
        val upper = comment.uppercase(Locale.US)
        SOTA_REF_PATTERN.find(upper)?.let { match ->
            return "SOTA" to match.groupValues[1]
        }
        if (upper.contains("POTA")) {
            POTA_REF_PATTERN.find(upper)?.let { match ->
                return "POTA" to match.groupValues[1]
            }
        }
        return null
    }

    /**
     * Filters SOTA spots directly from the live public DX Cluster feed (avoiding SOTA's
     * private commercial-restricted API endpoints).
     */
    fun extractSotaSpotsFromCluster(clusterSpots: List<DxSpot>): List<DxSpot> {
        return clusterSpots.mapNotNull { spot ->
            if (spot.sig.equals("SOTA", ignoreCase = true) && !spot.sigInfo.isNullOrBlank()) {
                return@mapNotNull spot.copy(source = SpotSource.SOTA)
            }
            val infoUpper = spot.info.orEmpty().uppercase(Locale.US)
            val refMatch = SOTA_REF_PATTERN.find(infoUpper)?.groupValues?.get(1)
            val mentionsSota = infoUpper.contains("SOTA")
            if (refMatch != null || mentionsSota) {
                spot.copy(
                    source = SpotSource.SOTA,
                    sig = "SOTA",
                    sigInfo = refMatch ?: spot.sigInfo
                )
            } else {
                null
            }
        }
    }

    private fun extractUtcTime(isoTimestamp: String?): String {
        if (isoTimestamp.isNullOrBlank()) return ""
        val match = Regex("(\\d{2}):(\\d{2}):(\\d{2})").find(isoTimestamp)
        return if (match != null) "${match.value} UTC" else isoTimestamp.trim()
    }

    private fun normalizeFreqKhz(raw: String): Double? {
        val d = raw.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (d <= 0.0) return null
        return d
    }

    private fun formatKhz(khz: Double): String {
        return if (khz % 1.0 == 0.0) {
            khz.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", khz).trimEnd('0').trimEnd('.')
        }
    }

    fun parsePotaSpotsJson(json: String): List<DxSpot> {
        if (json.isBlank()) return emptyList()
        val array = try {
            JSONArray(json)
        } catch (_: Exception) {
            return emptyList()
        }
        val result = ArrayList<DxSpot>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val activator = obj.optString("activator", "").trim().uppercase(Locale.US)
            if (activator.isEmpty()) continue
            val spotter = obj.optString("spotter", "").trim().uppercase(Locale.US)
            val freqRaw = obj.optString("frequency", "")
            val freqKhz = normalizeFreqKhz(freqRaw) ?: continue
            val mode = obj.optString("mode", "").trim().uppercase(Locale.US).ifBlank { null }
            val ref = obj.optString("reference", "").trim().uppercase(Locale.US).ifBlank { null }
            val parkName = obj.optString("name", "").trim().ifBlank { null }
            val grid = LocationHelper.filterGridSquare(obj.optString("grid6", "").ifBlank { obj.optString("grid4", "") })
                .takeIf { it.length >= 4 && LocationHelper.isValidGridSquare(it) }
            val comments = obj.optString("comments", "").trim()
            val spotTime = extractUtcTime(obj.optString("spotTime", ""))
            val lat = obj.optDouble("latitude").takeIf { !it.isNaN() && it != 0.0 }
            val lon = obj.optDouble("longitude").takeIf { !it.isNaN() && it != 0.0 }

            val baseCall = CallsignHelper.extractBaseCallsign(activator)
            val country = getPrefixData(baseCall)["country"].orEmpty()
            val infoParts = buildList {
                if (mode != null) add(mode)
                if (parkName != null) add(parkName)
                if (comments.isNotBlank()) add(comments)
            }

            result.add(
                DxSpot(
                    id = obj.optLong("spotId", DxClusterService.nextSpotId()),
                    deCall = spotter.ifBlank { "POTA" },
                    dxCall = activator,
                    frequency = freqKhz,
                    rawFrequency = formatKhz(freqKhz),
                    time = spotTime,
                    info = infoParts.joinToString(" • "),
                    dxCountry = country,
                    dxLatitude = lat,
                    dxLongitude = lon,
                    source = SpotSource.POTA,
                    sig = "POTA",
                    sigInfo = ref,
                    gridSquare = grid,
                    mode = mode,
                    referenceName = parkName
                )
            )
        }
        return result
    }
}
