package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.util.Locale

@JsonClass(generateAdapter = true)
data class DxSpot(
    @param:Json(name = "id") val id: Long? = null,
    @param:Json(name = "de_call") val deCall: String? = null,
    @param:Json(name = "dx_call") val dxCall: String? = null,
    @param:Json(name = "frequency") val frequency: Double? = null,
    @param:Json(name = "raw_frequency") val rawFrequency: String? = null,
    @param:Json(name = "time") val time: String? = null,
    @param:Json(name = "info") val info: String? = null,
    @param:Json(name = "dx_country") val dxCountry: String? = null,
    @param:Json(name = "de_latitude") val deLatitude: Double? = null,
    @param:Json(name = "dx_latitude") val dxLatitude: Double? = null,
    @param:Json(name = "dx_longitude") val dxLongitude: Double? = null,
    @param:Json(name = "de_longitude") val deLongitude: Double? = null
)

val DxSpot.formattedFrequency: String
    get() = formatSpotFrequency(this)

fun formatSpotFrequency(spot: DxSpot): String {
    val raw = spot.rawFrequency?.trim()
    if (!raw.isNullOrEmpty()) {
        val dotIndex = raw.indexOf('.')
        if (dotIndex == -1) {
            return raw
        }
        val afterDot = raw.substring(dotIndex + 1)
        if (afterDot.isEmpty() || afterDot.all { it == '0' }) {
            return raw.substring(0, dotIndex)
        }
        return raw.trimEnd('0').trimEnd('.')
    }
    val freq = spot.frequency ?: return ""
    return if (freq % 1.0 == 0.0) {
        freq.toLong().toString()
    } else {
        String.format(Locale.US, "%.3f", freq).trimEnd('0').trimEnd('.')
    }
}

@JsonClass(generateAdapter = true)
data class DxSpotRequest(
    @param:Json(name = "de_call") val deCall: String,
    @param:Json(name = "dx_call") val dxCall: String,
    @param:Json(name = "frequency") val frequency: Double,
    @param:Json(name = "info") val info: String
)
