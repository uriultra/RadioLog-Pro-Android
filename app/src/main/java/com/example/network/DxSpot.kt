package com.example.network

import java.util.Locale

data class DxSpot(
    val id: Long? = null,
    val deCall: String? = null,
    val dxCall: String? = null,
    val frequency: Double? = null,
    val rawFrequency: String? = null,
    val time: String? = null,
    val info: String? = null,
    val dxCountry: String? = null,
    val deLatitude: Double? = null,
    val dxLatitude: Double? = null,
    val dxLongitude: Double? = null,
    val deLongitude: Double? = null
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

data class DxSpotRequest(
    val deCall: String,
    val dxCall: String,
    val frequency: Double,
    val info: String
)
