package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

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

    private fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    fun isLocationEnabled(context: Context): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return androidx.core.location.LocationManagerCompat.isLocationEnabled(locationManager)
    }

    fun promptEnableLocation(context: Context) {
        android.widget.Toast.makeText(
            context,
            "Please turn on the device's location",
            android.widget.Toast.LENGTH_LONG
        ).show()
        val intent = android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            if (context !is android.app.Activity) {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        for (provider in providers) {
            try {
                if (locationManager.isProviderEnabled(provider)) {
                    locationManager.getLastKnownLocation(provider)?.let { return it }
                }
            } catch (_: Exception) {}
        }
        return null
    }

    @SuppressLint("MissingPermission")
    suspend fun requestCurrentLocation(context: Context): Location? {
        getCurrentLocation(context)?.let { return it }
        if (!hasLocationPermission(context)) return null
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.filter {
            try {
                locationManager.isProviderEnabled(it)
            } catch (_: Exception) {
                false
            }
        }
        val chosenProvider = providers.firstOrNull() ?: return null

        return withContext(Dispatchers.Main) {
            withTimeoutOrNull(6000L) {
                suspendCancellableCoroutine { continuation ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val signal = CancellationSignal()
                        continuation.invokeOnCancellation { signal.cancel() }
                        try {
                            locationManager.getCurrentLocation(
                                chosenProvider,
                                signal,
                                ContextCompat.getMainExecutor(context)
                            ) { loc ->
                                if (continuation.isActive) {
                                    continuation.resume(loc)
                                }
                            }
                        } catch (_: Exception) {
                            if (continuation.isActive) continuation.resume(null)
                        }
                    } else {
                        val listener = object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                try {
                                    locationManager.removeUpdates(this)
                                } catch (_: Exception) {}
                                if (continuation.isActive) {
                                    continuation.resume(location)
                                }
                            }
                            @Suppress("OVERRIDE_DEPRECATION")
                            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                            override fun onProviderEnabled(provider: String) {}
                            override fun onProviderDisabled(provider: String) {}
                        }
                        continuation.invokeOnCancellation {
                            try {
                                locationManager.removeUpdates(listener)
                            } catch (_: Exception) {}
                        }
                        try {
                            @Suppress("DEPRECATION")
                            locationManager.requestSingleUpdate(chosenProvider, listener, Looper.getMainLooper())
                        } catch (_: Exception) {
                            if (continuation.isActive) continuation.resume(null)
                        }
                    }
                }
            }
        }
    }

    fun getGridSquare(latitude: Double, longitude: Double): String {
        var lon = (longitude + 180.0).coerceIn(0.0, 359.999999)
        var lat = (latitude + 90.0).coerceIn(0.0, 179.999999)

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
