package com.example.util

import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

data class PathInfo(
    val distanceKm: Double,
    val distanceMiles: Double,
    val shortPathAzimuthDeg: Int,
    val longPathAzimuthDeg: Int,
    val isApproximate: Boolean = false
)

object GridDistanceHelper {
    private const val EARTH_RADIUS_KM = 6371.0088
    private const val KM_TO_MILES = 0.6213711922

    /**
     * Converts a 4-, 6-, or 8-character Maidenhead locator into the center latitude/longitude.
     * Returns null if the grid square is invalid or too short.
     */
    fun gridToLatLon(grid: String): LatLon? {
        val clean = LocationHelper.filterGridSquare(grid)
        if (clean.length < 4 || !LocationHelper.isValidGridSquare(clean)) return null

        val fieldLon = (clean[0] - 'A') * 20.0
        val fieldLat = (clean[1] - 'A') * 10.0
        val squareLon = (clean[2] - '0') * 2.0
        val squareLat = (clean[3] - '0') * 1.0

        var lon = -180.0 + fieldLon + squareLon
        var lat = -90.0 + fieldLat + squareLat
        var width = 2.0
        var height = 1.0

        if (clean.length >= 6) {
            val subLon = (clean[4].lowercaseChar() - 'a') * (2.0 / 24.0)
            val subLat = (clean[5].lowercaseChar() - 'a') * (1.0 / 24.0)
            lon += subLon
            lat += subLat
            width = 2.0 / 24.0
            height = 1.0 / 24.0
        }

        if (clean.length >= 8) {
            val extLon = (clean[6] - '0') * (2.0 / 240.0)
            val extLat = (clean[7] - '0') * (1.0 / 240.0)
            lon += extLon
            lat += extLat
            width = 2.0 / 240.0
            height = 1.0 / 240.0
        }

        return LatLon(
            lat = (lat + height / 2.0).coerceIn(-89.9999, 89.9999),
            lon = (lon + width / 2.0).coerceIn(-180.0, 180.0)
        )
    }

    /**
     * Computes great-circle Haversine distance and forward Short Path / Long Path azimuths.
     */
    fun computePath(from: LatLon, to: LatLon, isApproximate: Boolean = false): PathInfo {
        val lat1 = Math.toRadians(from.lat)
        val lon1 = Math.toRadians(from.lon)
        val lat2 = Math.toRadians(to.lat)
        val lon2 = Math.toRadians(to.lon)

        val dLat = lat2 - lat1
        val dLon = lon2 - lon1

        val sinHalfLat = sin(dLat / 2.0)
        val sinHalfLon = sin(dLon / 2.0)
        val a = (sinHalfLat * sinHalfLat + cos(lat1) * cos(lat2) * sinHalfLon * sinHalfLon)
            .coerceIn(0.0, 1.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        val distanceKm = EARTH_RADIUS_KM * c
        val distanceMiles = distanceKm * KM_TO_MILES

        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val rawAzimuth = if (abs(x) < 1e-12 && abs(y) < 1e-12) {
            0.0
        } else {
            (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
        }
        val sp = rawAzimuth.roundToInt() % 360
        val lp = (sp + 180) % 360

        return PathInfo(
            distanceKm = distanceKm,
            distanceMiles = distanceMiles,
            shortPathAzimuthDeg = sp,
            longPathAzimuthDeg = lp,
            isApproximate = isApproximate
        )
    }

    fun computePathBetweenGrids(myGrid: String, theirGrid: String): PathInfo? {
        val from = gridToLatLon(myGrid) ?: return null
        val to = gridToLatLon(theirGrid) ?: return null
        return computePath(from, to, isApproximate = false)
    }

    fun formatFull(path: PathInfo): String {
        val prefix = if (path.isApproximate) "~" else ""
        val km = String.format(Locale.US, "%,d", path.distanceKm.roundToInt())
        val mi = String.format(Locale.US, "%,d", path.distanceMiles.roundToInt())
        return "${prefix}$km km ($mi mi) • SP ${path.shortPathAzimuthDeg}° / LP ${path.longPathAzimuthDeg}°"
    }

    fun formatCompact(path: PathInfo): String {
        val prefix = if (path.isApproximate) "~" else ""
        val km = String.format(Locale.US, "%,d", path.distanceKm.roundToInt())
        return "${prefix}$km km • ${path.shortPathAzimuthDeg}°"
    }

    /**
     * Generates intermediate points along the shortest great-circle path between [from] and [to].
     * Splits into segments when crossing the ±180° antimeridian so lines do not draw across the map.
     */
    fun greatCircleSegments(from: LatLon, to: LatLon, steps: Int = 24): List<List<LatLon>> {
        val lat1 = Math.toRadians(from.lat)
        val lon1 = Math.toRadians(from.lon)
        val lat2 = Math.toRadians(to.lat)
        val lon2 = Math.toRadians(to.lon)

        val d = 2.0 * atan2(
            sqrt(
                (sin((lat2 - lat1) / 2.0).let { it * it } +
                    cos(lat1) * cos(lat2) * sin((lon2 - lon1) / 2.0).let { it * it }).coerceIn(0.0, 1.0)
            ),
            sqrt(
                (1.0 - (sin((lat2 - lat1) / 2.0).let { it * it } +
                    cos(lat1) * cos(lat2) * sin((lon2 - lon1) / 2.0).let { it * it })).coerceAtLeast(0.0)
            )
        )
        if (d < 0.001) return listOf(listOf(from, to))
        val sinD = sin(d)

        val segments = mutableListOf<MutableList<LatLon>>()
        var current = mutableListOf<LatLon>()
        var prevLon: Double? = null

        for (i in 0..steps) {
            val f = i.toDouble() / steps.toDouble()
            val a = sin((1.0 - f) * d) / sinD
            val b = sin(f * d) / sinD
            val x = a * cos(lat1) * cos(lon1) + b * cos(lat2) * cos(lon2)
            val y = a * cos(lat1) * sin(lon1) + b * cos(lat2) * sin(lon2)
            val z = a * sin(lat1) + b * sin(lat2)
            val lat = Math.toDegrees(atan2(z, sqrt(x * x + y * y)))
            val lon = Math.toDegrees(atan2(y, x))

            if (prevLon != null && abs(lon - prevLon) > 180.0) {
                if (current.isNotEmpty()) segments.add(current)
                current = mutableListOf()
            }
            current.add(LatLon(lat, lon))
            prevLon = lon
        }
        if (current.isNotEmpty()) segments.add(current)
        return segments
    }
}
