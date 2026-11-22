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

    private val callbackLock = Any()
    private var isInitialized = false
    private var activeDefaultNetwork: Network? = null
    private var isActiveNetworkBlocked = false
    private var lastKnownCapabilitiesOnline = false
    private var testingOverride: Boolean? = null

    fun setOnlineForTesting(online: Boolean?) {
        if (!BuildConfig.DEBUG) return
        testingOverride = online
        if (online != null) {
            _isOnline.value = online
        }
    }

    fun init(context: Context) {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            if (!hasTestingOverride()) {
                _isOnline.value = false
            }
            return
        }

        // Always refresh initial connectivity (even if process stayed alive across Activity recreations)
        refreshFromManager(cm)

        synchronized(callbackLock) {
            if (isInitialized) return
            isInitialized = true
        }

        // Primary callback for registerDefaultNetworkCallback: Android exclusively delivers events
        // for the app's active default network. Never query cm.activeNetwork inside these callbacks
        // to avoid Android 11+ Binder race conditions.
        val defaultCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (hasTestingOverride()) return
                val caps = try {
                    cm.getNetworkCapabilities(network)
                } catch (_: Exception) {
                    null
                }
                val validated = caps != null && hasValidatedInternet(caps)
                synchronized(callbackLock) {
                    activeDefaultNetwork = network
                    isActiveNetworkBlocked = false
                    lastKnownCapabilitiesOnline = validated
                    _isOnline.value = validated
                }
            }

            override fun onLost(network: Network) {
                if (hasTestingOverride()) return
                synchronized(callbackLock) {
                    if (activeDefaultNetwork == null || activeDefaultNetwork == network) {
                        activeDefaultNetwork = null
                        isActiveNetworkBlocked = false
                        lastKnownCapabilitiesOnline = false
                        _isOnline.value = false
                    }
                }
            }

            override fun onUnavailable() {
                if (hasTestingOverride()) return
                synchronized(callbackLock) {
                    activeDefaultNetwork = null
                    isActiveNetworkBlocked = false
                    lastKnownCapabilitiesOnline = false
                    _isOnline.value = false
                }
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (hasTestingOverride()) return
                val validated = hasValidatedInternet(networkCapabilities)
                synchronized(callbackLock) {
                    activeDefaultNetwork = network
                    lastKnownCapabilitiesOnline = validated
                    _isOnline.value = validated && !isActiveNetworkBlocked
                }
            }

            override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                if (hasTestingOverride()) return
                synchronized(callbackLock) {
                    if (activeDefaultNetwork == null || activeDefaultNetwork == network) {
                        activeDefaultNetwork = network
                        isActiveNetworkBlocked = blocked
                        _isOnline.value = lastKnownCapabilitiesOnline && !blocked
                    }
                }
            }
        }

        try {
            cm.registerDefaultNetworkCallback(defaultCallback)
        } catch (_: Exception) {
            val validatedNetworks = mutableSetOf<Network>()
            val fallbackCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    if (hasTestingOverride()) return
                    synchronized(callbackLock) {
                        if (hasValidatedInternet(networkCapabilities)) {
                            validatedNetworks.add(network)
                        } else {
                            validatedNetworks.remove(network)
                        }
                        _isOnline.value = validatedNetworks.isNotEmpty()
                    }
                }

                override fun onLost(network: Network) {
                    if (hasTestingOverride()) return
                    synchronized(callbackLock) {
                        validatedNetworks.remove(network)
                        _isOnline.value = validatedNetworks.isNotEmpty()
                    }
                }

                override fun onUnavailable() {
                    if (hasTestingOverride()) return
                    synchronized(callbackLock) {
                        validatedNetworks.clear()
                        _isOnline.value = false
                    }
                }
            }
            try {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    .build()
                cm.registerNetworkCallback(request, fallbackCallback)
            } catch (_: Exception) {
                refreshFromManager(cm)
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
        return refreshFromManager(cm)
    }

    private fun hasTestingOverride(): Boolean = BuildConfig.DEBUG && testingOverride != null

    private fun refreshFromManager(cm: ConnectivityManager): Boolean {
        if (hasTestingOverride()) return _isOnline.value
        val activeNetwork = try {
            cm.activeNetwork
        } catch (_: Exception) {
            null
        }
        val caps = if (activeNetwork != null) {
            try {
                cm.getNetworkCapabilities(activeNetwork)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        val online = caps != null && hasValidatedInternet(caps)
        synchronized(callbackLock) {
            activeDefaultNetwork = activeNetwork
            lastKnownCapabilitiesOnline = online
            if (activeNetwork == null) {
                isActiveNetworkBlocked = false
            }
            val effectiveOnline = online && !isActiveNetworkBlocked
            _isOnline.value = effectiveOnline
            return effectiveOnline
        }
    }

    private fun hasValidatedInternet(caps: NetworkCapabilities): Boolean {
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
