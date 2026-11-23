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
    private const val PREFS_NAME = "network_monitor_prefs"
    private const val KEY_OFFLINE_DIALOG_SHOWN = "offline_dialog_shown"

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val callbackLock = Any()
    private var isInitialized = false
    private var activeDefaultNetwork: Network? = null
    private var isActiveNetworkBlocked = false
    private var lastKnownCapabilitiesOnline = false
    private var testingOverride: Boolean? = null
    @Volatile
    private var appContextRef: Context? = null

    fun setOnlineForTesting(online: Boolean?) {
        if (!BuildConfig.DEBUG) return
        testingOverride = online
        if (online != null) {
            setOnlineState(online)
        }
    }

    fun hasShownOfflineDialogForCurrentDisconnect(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        return appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_OFFLINE_DIALOG_SHOWN, false)
    }

    fun markOfflineDialogShown(context: Context) {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_OFFLINE_DIALOG_SHOWN, true)
            .apply()
    }

    fun resetOfflineDialogShown(context: Context? = null) {
        val appCtx = context?.applicationContext ?: context ?: appContextRef ?: return
        appContextRef = appCtx
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_OFFLINE_DIALOG_SHOWN, false)) {
            prefs.edit().putBoolean(KEY_OFFLINE_DIALOG_SHOWN, false).apply()
        }
    }

    private fun setOnlineState(online: Boolean) {
        _isOnline.value = online
        if (online) {
            resetOfflineDialogShown()
        }
    }

    fun init(context: Context) {
        appContextRef = context.applicationContext ?: context
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            if (!hasTestingOverride()) {
                setOnlineState(false)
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
                    setOnlineState(validated)
                }
            }

            override fun onLost(network: Network) {
                if (hasTestingOverride()) return
                synchronized(callbackLock) {
                    if (activeDefaultNetwork == null || activeDefaultNetwork == network) {
                        activeDefaultNetwork = null
                        isActiveNetworkBlocked = false
                        lastKnownCapabilitiesOnline = false
                        setOnlineState(false)
                    }
                }
            }

            override fun onUnavailable() {
                if (hasTestingOverride()) return
                synchronized(callbackLock) {
                    activeDefaultNetwork = null
                    isActiveNetworkBlocked = false
                    lastKnownCapabilitiesOnline = false
                    setOnlineState(false)
                }
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (hasTestingOverride()) return
                val validated = hasValidatedInternet(networkCapabilities)
                synchronized(callbackLock) {
                    activeDefaultNetwork = network
                    lastKnownCapabilitiesOnline = validated
                    setOnlineState(validated && !isActiveNetworkBlocked)
                }
            }

            override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                if (hasTestingOverride()) return
                synchronized(callbackLock) {
                    if (activeDefaultNetwork == null || activeDefaultNetwork == network) {
                        activeDefaultNetwork = network
                        isActiveNetworkBlocked = blocked
                        setOnlineState(lastKnownCapabilitiesOnline && !blocked)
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
                        setOnlineState(validatedNetworks.isNotEmpty())
                    }
                }

                override fun onLost(network: Network) {
                    if (hasTestingOverride()) return
                    synchronized(callbackLock) {
                        validatedNetworks.remove(network)
                        setOnlineState(validatedNetworks.isNotEmpty())
                    }
                }

                override fun onUnavailable() {
                    if (hasTestingOverride()) return
                    synchronized(callbackLock) {
                        validatedNetworks.clear()
                        setOnlineState(false)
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
        appContextRef = context.applicationContext ?: context
        if (BuildConfig.DEBUG) {
            testingOverride?.let {
                setOnlineState(it)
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
            setOnlineState(effectiveOnline)
            return effectiveOnline
        }
    }

    private fun hasValidatedInternet(caps: NetworkCapabilities): Boolean {
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
