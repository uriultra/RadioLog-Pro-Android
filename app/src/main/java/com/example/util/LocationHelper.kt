package com.example.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat

object LocationHelper {
    
    fun isValidGridSquare(grid: String): Boolean {
        return grid.matches(Regex("^[A-Z]{2}[0-9]{2}([a-z]{2})?([0-9]{2})?$"))
    }

    fun filterGridSquare(input: String): String {
        val out = StringBuilder()
        for (c in input.trim()) {
            if (out.length >= 8) break
            when (out.length) {
                0, 1 -> if (c.isLetter()) out.append(c.uppercaseChar())
                2, 3 -> if (c.isDigit()) out.append(c)
                4, 5 -> if (c.isLetter()) out.append(c.lowercaseChar())
                6, 7 -> if (c.isDigit()) out.append(c)
            }
        }
        return out.toString()
    }
    
    fun formatGridSquare(grid: String): String {
        return filterGridSquare(grid)
    }

    fun getCurrentLocation(context: Context): Location? {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            
            var location: Location? = null
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            }
            if (location == null && locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                location = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            }
            return location
        }
        return null
    }

    fun getGridSquare(latitude: Double, longitude: Double): String {
        var lon = longitude + 180.0
        var lat = latitude + 90.0

        val grid = StringBuilder()
        
        grid.append(('A' + (lon / 20.0).toInt()))
        grid.append(('A' + (lat / 10.0).toInt()))

        lon %= 20.0
        lat %= 10.0

        grid.append((lon / 2.0).toInt())
        grid.append((lat / 1.0).toInt())

        lon %= 2.0
        lat %= 1.0

        grid.append(('a' + (lon / (2.0 / 24.0)).toInt()))
        grid.append(('a' + (lat / (1.0 / 24.0)).toInt()))

        return grid.toString()
    }
}
