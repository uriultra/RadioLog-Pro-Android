package com.example.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class HamDbService {
    private val client = OkHttpClient()

    suspend fun lookupCallsign(callsign: String): QrzResponse? = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.hamdb.org/v1/${callsign.uppercase()}/json"
            val request = Request.Builder().url(url).build()
            
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                val hamdb = json.optJSONObject("hamdb") ?: return@withContext null
                val callData = hamdb.optJSONObject("callsign") ?: return@withContext null
                if (callData.optString("name") == "NOT_FOUND" || callData.optString("call") == "NOT_FOUND") {
                    return@withContext null
                }
                
                val fname = callData.optString("fname", "").takeIf { it.isNotBlank() }
                val lname = callData.optString("name", "").takeIf { it.isNotBlank() }
                val name = if (fname != null && lname != null) "$fname $lname" else fname ?: lname
                val country = callData.optString("country", "").takeIf { it.isNotBlank() }
                
                var grid = callData.optString("grid", "").takeIf { it.isNotBlank() }?.let { com.example.util.LocationHelper.formatGridSquare(it) }
                if (grid == null) {
                    val latStr = callData.optString("lat")
                    val lonStr = callData.optString("lon")
                    val lat = latStr.toDoubleOrNull()
                    val lon = lonStr.toDoubleOrNull()
                    if (lat != null && lon != null) {
                        grid = com.example.util.LocationHelper.getGridSquare(lat, lon)
                    }
                }

                // Try to infer missing data from prefix
                val prefixData = getPrefixData(callsign)
                
                QrzResponse(
                    callsign = callsign.uppercase(),
                    name = name,
                    country = country ?: prefixData["country"],
                    dxcc = prefixData["dxcc"],
                    grid = grid?.takeIf { it.isNotBlank() }?.let { com.example.util.LocationHelper.formatGridSquare(it) },
                    itu = prefixData["itu"],
                    cq = prefixData["cq"]
                )
            }
        } catch (e: Exception) {
            Log.e("HamDbService", "Error looking up callsign on HamDB", e)
            null
        }
    }

    
}
