package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DxSpot(
    @param:Json(name = "id") val id: Long? = null,
    @param:Json(name = "de_call") val deCall: String? = null,
    @param:Json(name = "dx_call") val dxCall: String? = null,
    @param:Json(name = "frequency") val frequency: Double? = null,
    @param:Json(name = "time") val time: String? = null,
    @param:Json(name = "info") val info: String? = null,
    @param:Json(name = "dx_country") val dxCountry: String? = null,
    @param:Json(name = "de_latitude") val deLatitude: Double? = null,
    @param:Json(name = "dx_latitude") val dxLatitude: Double? = null,
    @param:Json(name = "dx_longitude") val dxLongitude: Double? = null,
    @param:Json(name = "de_longitude") val deLongitude: Double? = null
)

@JsonClass(generateAdapter = true)
data class DxSpotRequest(
    @param:Json(name = "de_call") val deCall: String,
    @param:Json(name = "dx_call") val dxCall: String,
    @param:Json(name = "frequency") val frequency: Double,
    @param:Json(name = "info") val info: String
)
