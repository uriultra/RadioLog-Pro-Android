package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NetworkMonitor {
    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private var isInitialized = false
    private var testingOverride: Boolean? = null

    fun setOnlineForTesting(online: Boolean?) {
        if (!BuildConfig.DEBUG) return
        testingOverride = online
        if (online != null) {
            _isOnline.value = online
        }
    }

    fun init(context: Context) {
        if (isInitialized) return
        isInitialized = true

        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            _isOnline.value = false
            return
        }

        // Initial state
        _isOnline.value = checkConnectivity(cm)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOnline.value = checkConnectivity(cm)
            }

            override fun onLost(network: Network) {
                val active = cm.activeNetwork
                if (active == null || active == network) {
                    _isOnline.value = false
                } else {
                    _isOnline.value = checkConnectivity(cm)
                }
            }

            override fun onUnavailable() {
                _isOnline.value = false
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val active = cm.activeNetwork
                if (active == null || active == network) {
                    _isOnline.value = hasValidatedInternet(networkCapabilities)
                }
            }
        }

        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            try {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    .build()
                cm.registerNetworkCallback(request, callback)
            } catch (_: Exception) {
                _isOnline.value = checkConnectivity(cm)
            }
        }
    }

    fun isCurrentlyOnline(context: Context): Boolean {
        if (BuildConfig.DEBUG) {
            testingOverride?.let {
                _isOnline.value = it
                return it
            }
        }
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return _isOnline.value
        val online = checkConnectivity(cm)
        _isOnline.value = online
        return online
    }

    private fun hasValidatedInternet(caps: NetworkCapabilities): Boolean {
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun checkConnectivity(cm: ConnectivityManager): Boolean {
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return hasValidatedInternet(caps)
    }
}
