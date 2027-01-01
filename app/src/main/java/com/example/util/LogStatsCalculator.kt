package com.example.util

import com.example.data.Qso
import com.example.network.DxccCoordinates
import com.example.network.getDxccCodeForEntity
import com.example.network.getPrefixData
import java.util.Locale

data class WorkedMapPoint(
    val lat: Double,
    val lon: Double,
    val label: String,
    val count: Int,
    val isExactGrid: Boolean,
    val grid4: String?
)

data class LogbookStats(
    val totalQsos: Int,
    val uniqueCallsigns: Int,
    val uniqueDxccCount: Int,
    val uniqueCqZones: Set<Int>,
    val uniqueItuZones: Set<Int>,
    val uniqueGrids: Set<String>,
    val potaQsosCount: Int,
    val sotaQsosCount: Int,
    val uniquePotaRefs: Int,
    val uniqueSotaRefs: Int,
    val bandBreakdown: List<Pair<String, Int>>,
    val modeBreakdown: List<Pair<String, Int>>,
    val topCountries: List<Triple<String, String, Int>>,
    val mapPoints: List<WorkedMapPoint>,
    val workedGrid4Cells: Set<String>,
    val homeLatLon: LatLon?
)

object LogStatsCalculator {
    private val BAND_ORDER = listOf(
        "2200m", "630m", "160m", "80m", "60m", "40m", "30m", "20m", "17m", "15m",
        "12m", "10m", "8m", "6m", "4m", "2m", "1.25m", "70cm", "33cm", "23cm",
        "13cm", "9cm", "5cm", "3cm", "1.2cm", "6mm", "4mm", "2.5mm", "2mm", "1mm", "submm"
    )

    fun calculate(qsos: List<Qso>, homeGridSquare: String): LogbookStats {
        val uniqueCalls = mutableSetOf<String>()
        val uniqueDxccs = mutableSetOf<String>()
        val uniqueCq = mutableSetOf<Int>()
        val uniqueItu = mutableSetOf<Int>()
        val uniqueGrids = mutableSetOf<String>()
        val workedGrid4 = mutableSetOf<String>()
        val potaRefs = mutableSetOf<String>()
        val sotaRefs = mutableSetOf<String>()
        var potaCount = 0
        var sotaCount = 0

        val bandCounts = mutableMapOf<String, Int>()
        val modeCounts = mutableMapOf<String, Int>()
        val countryCounts = mutableMapOf<String, Pair<String, Int>>() // key -> (displayName, count)

        data class PointAccum(
            var lat: Double,
            var lon: Double,
            var label: String,
            var count: Int,
            var isExact: Boolean,
            var grid4: String?
        )
        val pointBuckets = mutableMapOf<String, PointAccum>()

        for (qso in qsos) {
            val call = qso.callsign.trim().uppercase(Locale.US)
            if (call.isNotEmpty()) uniqueCalls.add(call)

            val prefix = if (call.isNotEmpty()) getPrefixData(call) else emptyMap()
            val resolvedCountry = qso.country.trim().ifBlank { prefix["country"].orEmpty() }
            val resolvedDxcc = qso.dxcc.trim().ifBlank {
                prefix["dxcc"] ?: resolvedCountry.takeIf { it.isNotEmpty() }?.let { getDxccCodeForEntity(it) }.orEmpty()
            }
            if (resolvedDxcc.isNotEmpty()) uniqueDxccs.add(resolvedDxcc.trimStart('0').ifEmpty { "0" })
            else if (resolvedCountry.isNotEmpty()) uniqueDxccs.add(resolvedCountry.uppercase(Locale.US))

            qso.cqZone.trim().toIntOrNull()?.takeIf { it in 1..40 }?.let { uniqueCq.add(it) }
                ?: prefix["cq"]?.toIntOrNull()?.takeIf { it in 1..40 }?.let { uniqueCq.add(it) }
            qso.ituZone.trim().toIntOrNull()?.takeIf { it in 1..90 }?.let { uniqueItu.add(it) }
                ?: prefix["itu"]?.toIntOrNull()?.takeIf { it in 1..90 }?.let { uniqueItu.add(it) }

            val cleanGrid = LocationHelper.filterGridSquare(qso.gridSquare)
            val validGrid = cleanGrid.takeIf { it.length >= 4 && LocationHelper.isValidGridSquare(it) }
            if (validGrid != null) {
                uniqueGrids.add(validGrid)
                workedGrid4.add(validGrid.take(4).uppercase(Locale.US))
            }

            // Portable activity
            val theirPota = qso.sigInfo.isNotBlank() && AdifHelper.resolvePortableProgram(qso.sig, qso.sigInfo) == "POTA"
            val myPota = qso.mySigInfo.isNotBlank() && AdifHelper.resolvePortableProgram(qso.mySig, qso.mySigInfo) == "POTA"
            if (theirPota || myPota) {
                potaCount++
                if (theirPota) potaRefs.addAll(AdifHelper.normalizePortableRefForExport("POTA", qso.sigInfo).split(",").filter { it.isNotBlank() })
                if (myPota) potaRefs.addAll(AdifHelper.normalizePortableRefForExport("POTA", qso.mySigInfo).split(",").filter { it.isNotBlank() })
            }
            val theirSota = qso.sigInfo.isNotBlank() && AdifHelper.resolvePortableProgram(qso.sig, qso.sigInfo) == "SOTA"
            val mySota = qso.mySigInfo.isNotBlank() && AdifHelper.resolvePortableProgram(qso.mySig, qso.mySigInfo) == "SOTA"
            if (theirSota || mySota) {
                sotaCount++
                if (theirSota) sotaRefs.add(AdifHelper.normalizePortableRefForExport("SOTA", qso.sigInfo))
                if (mySota) sotaRefs.add(AdifHelper.normalizePortableRefForExport("SOTA", qso.mySigInfo))
            }

            val bandKey = qso.band.trim().ifBlank { "Unknown" }
            bandCounts[bandKey] = (bandCounts[bandKey] ?: 0) + 1

            val modeKey = qso.mode.trim().uppercase(Locale.US).ifBlank { "Unknown" }
            modeCounts[modeKey] = (modeCounts[modeKey] ?: 0) + 1

            if (resolvedCountry.isNotEmpty()) {
                val cKey = resolvedDxcc.ifBlank { resolvedCountry.uppercase(Locale.US) }
                val existing = countryCounts[cKey]
                countryCounts[cKey] = Pair(resolvedCountry, (existing?.second ?: 0) + 1)
            }

            // World map plotting point
            val exactLatLon = validGrid?.let { GridDistanceHelper.gridToLatLon(it) }
            if (exactLatLon != null) {
                val g4 = validGrid.take(4).uppercase(Locale.US)
                val key = "G:$g4"
                val existing = pointBuckets[key]
                if (existing == null) {
                    pointBuckets[key] = PointAccum(exactLatLon.lat, exactLatLon.lon, g4, 1, true, g4)
                } else {
                    existing.count++
                }
            } else {
                val approx = DxccCoordinates.getApproximateLatLon(
                    resolvedDxcc,
                    qso.cqZone.ifBlank { prefix["cq"] }
                )
                if (approx != null) {
                    val key = "D:${resolvedDxcc.ifBlank { resolvedCountry }}"
                    val label = resolvedCountry.ifBlank { "DXCC $resolvedDxcc" }
                    val existing = pointBuckets[key]
                    if (existing == null) {
                        pointBuckets[key] = PointAccum(approx.lat, approx.lon, label, 1, false, null)
                    } else {
                        existing.count++
                    }
                }
            }
        }

        val bandBreakdown = bandCounts.entries
            .sortedWith(
                compareBy<Map.Entry<String, Int>> { entry ->
                    val idx = BAND_ORDER.indexOfFirst { it.equals(entry.key, ignoreCase = true) }
                    if (idx >= 0) idx else BAND_ORDER.size
                }.thenByDescending { it.value }
            )
            .map { it.key to it.value }

        val modeBreakdown = modeCounts.entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val topCountries = countryCounts.entries
            .sortedByDescending { it.value.second }
            .take(10)
            .map { Triple(it.key, it.value.first, it.value.second) }

        val mapPoints = pointBuckets.values.map {
            WorkedMapPoint(
                lat = it.lat,
                lon = it.lon,
                label = it.label,
                count = it.count,
                isExactGrid = it.isExact,
                grid4 = it.grid4
            )
        }

        val homeLatLon = GridDistanceHelper.gridToLatLon(homeGridSquare)

        return LogbookStats(
            totalQsos = qsos.size,
            uniqueCallsigns = uniqueCalls.size,
            uniqueDxccCount = uniqueDxccs.size,
            uniqueCqZones = uniqueCq,
            uniqueItuZones = uniqueItu,
            uniqueGrids = uniqueGrids,
            potaQsosCount = potaCount,
            sotaQsosCount = sotaCount,
            uniquePotaRefs = potaRefs.size,
            uniqueSotaRefs = sotaRefs.size,
            bandBreakdown = bandBreakdown,
            modeBreakdown = modeBreakdown,
            topCountries = topCountries,
            mapPoints = mapPoints,
            workedGrid4Cells = workedGrid4,
            homeLatLon = homeLatLon
        )
    }
}
