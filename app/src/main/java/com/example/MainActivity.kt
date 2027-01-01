package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AppDatabase
import com.example.data.QsoRepository
import com.example.data.effectivePrimaryColor
import com.example.ui.QsoViewModel
import com.example.ui.QsoViewModelFactory
import com.example.ui.screens.QsoEditScreen
import com.example.ui.screens.QsoListScreen
import com.example.data.effectiveLiquidGlassEnabled
import com.example.ui.components.ios.IosAlertDialog
import com.example.ui.components.ios.IosOverlayHost
import com.example.ui.components.liquid.LiquidGlassTextButton
import com.example.ui.theme.MyApplicationTheme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.network.AppUpdateChecker
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.AutomaticDateTimeDialog
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers

import androidx.compose.runtime.remember
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalFocusManager

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        val config = android.content.res.Configuration(newBase.resources.configuration).apply {
            setLayoutDirection(java.util.Locale.ENGLISH)
        }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    private fun isTabletOrFoldable(config: android.content.res.Configuration): Boolean {
        val smallestWidthDp = config.smallestScreenWidthDp
        if (smallestWidthDp != android.content.res.Configuration.SMALLEST_SCREEN_WIDTH_DP_UNDEFINED && smallestWidthDp >= 500) {
            return true
        }
        val minDimDp = minOf(config.screenWidthDp, config.screenHeightDp)
        if (minDimDp >= 500) {
            return true
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            if (packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_SENSOR_HINGE_ANGLE)) {
                return true
            }
            val sensorManager = getSystemService(android.content.Context.SENSOR_SERVICE) as? android.hardware.SensorManager
            if (sensorManager?.getDefaultSensor(android.hardware.Sensor.TYPE_HINGE_ANGLE) != null) {
                return true
            }
        }
        return false
    }

    private fun updateOrientationLock(config: android.content.res.Configuration) {
        val targetOrientation = if (isTabletOrFoldable(config)) {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != targetOrientation) {
            requestedOrientation = targetOrientation
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        newConfig.setLayoutDirection(java.util.Locale.ENGLISH)
        super.onConfigurationChanged(newConfig)
        window?.decorView?.layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR
        updateOrientationLock(newConfig)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateOrientationLock(resources.configuration)
        window?.decorView?.layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR
        enableEdgeToEdge()
        com.example.util.NetworkMonitor.init(this)
        try {
            com.example.billing.SubscriptionFailsafeManager.init(this)
        } catch (_: Exception) {}

        val database = AppDatabase.getDatabase(this)
        val repository = QsoRepository(database.qsoDao(), database.logProfileDao(), database.appSettingsDao(), context = this)
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                repository.migrateLegacyPlaintextCredentialsIfNeeded()
            } catch (_: Exception) {}
        }
        val sharedPrefs = getSharedPreferences("band_modes", android.content.Context.MODE_PRIVATE)
        val wasSetupCompleted = com.example.network.PolicyUpdateChecker.isSetupCompleted(this)
        val viewModelFactory = QsoViewModelFactory(repository, sharedPrefs, wasSetupCompleted)
        val viewModel = ViewModelProvider(this, viewModelFactory)[QsoViewModel::class.java]

        com.example.billing.SubscriptionFailsafeManager.startDatabasePremiumMonitor(
            context = this,
            lifecycleOwner = this,
            database = database,
            repository = repository
        )

        if (com.revenuecat.purchases.Purchases.isConfigured) {
            var customerInfoUpdateJob: kotlinx.coroutines.Job? = null
            com.revenuecat.purchases.Purchases.sharedInstance.updatedCustomerInfoListener =
                com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener { customerInfo ->
                    customerInfoUpdateJob?.cancel()
                    customerInfoUpdateJob = lifecycleScope.launch {
                        val onlineNow = kotlinx.coroutines.withContext(Dispatchers.IO) {
                            com.example.util.NetworkMonitor.isCurrentlyOnline(this@MainActivity)
                        }
                        val playStoreStatus = com.example.billing.BillingManager.queryPlayStoreSubscriptionStatus(this@MainActivity)
                        val expTime = com.example.billing.BillingManager.resolveExpirationTimeMs(customerInfo)
                        val resolvedWillRenew = com.example.billing.BillingManager.resolveWillRenew(customerInfo, playStoreStatus)
                        if (expTime != null || playStoreStatus?.hasActivePurchase == true) {
                            com.example.billing.SubscriptionFailsafeManager.recordEntitlementMetadata(
                                context = this@MainActivity,
                                expirationTimeMs = expTime,
                                willRenew = resolvedWillRenew
                            )
                        }
                        val playStoreSaysExpired = playStoreStatus != null &&
                                !playStoreStatus.hasActivePurchase &&
                                (onlineNow || com.example.billing.SubscriptionFailsafeManager.isCanceledOrExpiredInPlayStore(this@MainActivity))
                        val isPremium = !playStoreSaysExpired &&
                                com.example.billing.SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(
                                    context = this@MainActivity,
                                    customerInfo = customerInfo,
                                    isOnline = onlineNow,
                                    playStoreStatus = playStoreStatus
                                )
                        if (isPremium) {
                            if (playStoreStatus?.isAutoRenewing != null) {
                                com.example.billing.SubscriptionFailsafeManager.recordEntitlementMetadata(
                                    context = this@MainActivity,
                                    expirationTimeMs = expTime,
                                    willRenew = playStoreStatus.isAutoRenewing
                                )
                            }
                            if (onlineNow) {
                                com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(this@MainActivity)
                                viewModel.unlockAllPremiumFeatures()
                            } else {
                                com.example.billing.SubscriptionFailsafeManager.recordActiveEntitlementSeenOffline(this@MainActivity)
                                com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
                                    context = this@MainActivity,
                                    isPremium = true,
                                    onPause = { viewModel.pauseSubscription() },
                                    onUnlock = { viewModel.unlockAllPremiumFeatures() }
                                )
                                if (com.example.billing.SubscriptionFailsafeManager.isPausedByOfflineFailsafe(this@MainActivity)) {
                                    viewModel.pauseSubscription()
                                } else {
                                    viewModel.unlockAllPremiumFeatures()
                                }
                            }
                        } else {
                            val previouslyPremium = viewModel.appSettings.value?.isPremium == true ||
                                kotlinx.coroutines.withContext(Dispatchers.IO) { repository.getIsPremiumSync() == true } ||
                                com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(this@MainActivity)
                            if (com.example.billing.SubscriptionFailsafeManager.shouldDeferPassiveListenerLock(
                                    isOnline = onlineNow,
                                    previouslyPremium = previouslyPremium,
                                    hasActivePlayPurchase = playStoreStatus?.hasActivePurchase == true
                                )
                            ) {
                                // Leave previously saved Premium unlocked until an authoritative server
                                // verification finishes (prevents stale/cached RevenueCat emissions on cold
                                // start from momentarily locking Premium and wiping Display & Style settings).
                                com.example.billing.SubscriptionFailsafeManager.onDeviceOnline(
                                    context = this@MainActivity,
                                    coroutineScope = lifecycleScope,
                                    isPremiumCurrent = previouslyPremium,
                                    onUnlock = { viewModel.unlockAllPremiumFeatures() },
                                    onLock = { viewModel.pauseSubscription() }
                                )
                            } else if (!onlineNow) {
                                // Offline: preserve previously saved Premium status unless offline failsafe
                                // (7-day limit, exact expiration timestamp, or tamper) requires pausing.
                                com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
                                    context = this@MainActivity,
                                    isPremium = previouslyPremium,
                                    onPause = { viewModel.pauseSubscription() },
                                    onUnlock = { viewModel.unlockAllPremiumFeatures() }
                                )
                            } else {
                                if (onlineNow || playStoreSaysExpired || com.example.billing.SubscriptionFailsafeManager.isCanceledAndExpired(this@MainActivity)) {
                                    com.example.billing.SubscriptionFailsafeManager.markUserHasNoActiveSubscription(this@MainActivity, forceClear = playStoreSaysExpired)
                                }
                                viewModel.pauseSubscription()
                            }
                        }
                    }
                }
        }

        setContent {
            val settings by viewModel.appSettings.collectAsStateWithLifecycle()
            val isOnline by com.example.util.NetworkMonitor.isOnline.collectAsStateWithLifecycle()
            val failsafePopup by com.example.billing.SubscriptionFailsafeManager.popupState.collectAsStateWithLifecycle()
            val isPremiumActive = settings?.isPremium == true
            val effectiveThemeMode = if (isPremiumActive) settings?.themeMode else 1
            val isDarkTheme = when (effectiveThemeMode) {
                1 -> false
                2 -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            val primaryColor = settings.effectivePrimaryColor
            val effectiveAnimationsEnabled = if (isPremiumActive) (settings?.animationsEnabled != false) else true
            val effectiveLiquidGlassEnabled = settings.effectiveLiquidGlassEnabled
            val actualPrimaryColor = if (primaryColor == com.example.data.DEFAULT_PRIMARY_COLOR && isDarkTheme) {
                0xFF3584E4L
            } else {
                primaryColor
            }
            MyApplicationTheme(
                darkTheme = isDarkTheme,
                primaryColorOverride = actualPrimaryColor,
                liquidGlassEnabled = effectiveLiquidGlassEnabled,
                animationsEnabled = effectiveAnimationsEnabled
            ) {
                val localFocusManager = LocalFocusManager.current
                val context = androidx.compose.ui.platform.LocalContext.current
                var showNoInternetDialog by remember { androidx.compose.runtime.mutableStateOf(false) }
                var isAutoTimeEnabled by remember {
                    androidx.compose.runtime.mutableStateOf(
                        com.example.billing.SubscriptionFailsafeManager.isAutomaticDateTimeEnabled(context)
                    )
                }

                if (failsafePopup != null && showNoInternetDialog) {
                    showNoInternetDialog = false
                }

                androidx.compose.runtime.DisposableEffect(context) {
                    val autoTimeObserver = object : android.database.ContentObserver(
                        android.os.Handler(android.os.Looper.getMainLooper())
                    ) {
                        override fun onChange(selfChange: Boolean) {
                            isAutoTimeEnabled = com.example.billing.SubscriptionFailsafeManager.isAutomaticDateTimeEnabled(context)
                        }
                    }
                    var registered = false
                    try {
                        context.contentResolver.registerContentObserver(
                            android.provider.Settings.Global.getUriFor(android.provider.Settings.Global.AUTO_TIME),
                            false,
                            autoTimeObserver
                        )
                        registered = true
                    } catch (_: Exception) {}
                    onDispose {
                        if (registered) {
                            try {
                                context.contentResolver.unregisterContentObserver(autoTimeObserver)
                            } catch (_: Exception) {}
                        }
                    }
                }

                androidx.compose.runtime.LaunchedEffect(isOnline) {
                    isAutoTimeEnabled = com.example.billing.SubscriptionFailsafeManager.isAutomaticDateTimeEnabled(context)
                    if (!isOnline) {
                        val currentIsPremium = settings?.isPremium
                            ?: kotlinx.coroutines.withContext(Dispatchers.IO) { repository.getIsPremiumSync() }
                            ?: false
                        com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
                            context = context,
                            isPremium = currentIsPremium,
                            onPause = { viewModel.pauseSubscription() },
                            onUnlock = { viewModel.unlockAllPremiumFeatures() }
                        )
                        if (com.example.billing.SubscriptionFailsafeManager.popupState.value != null) {
                            showNoInternetDialog = false
                        } else if (!com.example.util.NetworkMonitor.hasShownOfflineDialogForCurrentDisconnect(context)) {
                            showNoInternetDialog = true
                            com.example.util.NetworkMonitor.markOfflineDialogShown(context)
                        }
                    } else {
                        com.example.util.NetworkMonitor.resetOfflineDialogShown(context)
                        showNoInternetDialog = false
                    }
                }

                androidx.compose.runtime.LaunchedEffect(failsafePopup) {
                    if (failsafePopup != null) {
                        showNoInternetDialog = false
                    }
                }

                androidx.compose.runtime.LaunchedEffect(isOnline, settings?.isPremium) {
                    val s = settings ?: return@LaunchedEffect
                    if (!isOnline) {
                        com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
                            context = context,
                            isPremium = s.isPremium,
                            onPause = { viewModel.pauseSubscription() },
                            onUnlock = { viewModel.unlockAllPremiumFeatures() }
                        )
                        if (com.example.billing.SubscriptionFailsafeManager.popupState.value != null) {
                            showNoInternetDialog = false
                        }
                    } else {
                        com.example.billing.SubscriptionFailsafeManager.onDeviceOnline(
                            context = context,
                            coroutineScope = this,
                            isPremiumCurrent = s.isPremium,
                            onUnlock = { viewModel.unlockAllPremiumFeatures() },
                            onLock = { viewModel.pauseSubscription() }
                        )
                    }
                }

                androidx.compose.runtime.LaunchedEffect(Unit) {
                    while (true) {
                        kotlinx.coroutines.delay(15 * 60 * 1000L)
                        try {
                            val currentOnline = com.example.util.NetworkMonitor.isOnline.value
                            val currentSettings = viewModel.appSettings.value
                            com.example.billing.SubscriptionFailsafeManager.checkPeriodicStatus(
                                context = context,
                                coroutineScope = this,
                                isOnline = currentOnline,
                                isPremiumCurrent = currentSettings?.isPremium == true,
                                onUnlock = { viewModel.unlockAllPremiumFeatures() },
                                onPause = { viewModel.pauseSubscription() }
                            )
                        } catch (_: Exception) {}
                    }
                }

                var showPolicyUpdate by remember { androidx.compose.runtime.mutableStateOf(false) }
                var policyUpdateMessage by remember { androidx.compose.runtime.mutableStateOf("Our Terms & Conditions and Privacy Policy have been updated. You can view them in Settings > About.") }
                var policyUpdateResult by remember { androidx.compose.runtime.mutableStateOf<com.example.network.PolicyUpdateChecker.CheckResult?>(null) }
                var appUpdateResult by remember { androidx.compose.runtime.mutableStateOf<AppUpdateChecker.UpdateResult?>(null) }
                val lifecycleOwner = LocalLifecycleOwner.current

                var isInitialSetupSession by remember { androidx.compose.runtime.mutableStateOf(false) }
                var initialSetupSessionEvaluated by remember { androidx.compose.runtime.mutableStateOf(false) }
                if (settings != null && !initialSetupSessionEvaluated) {
                    val isSetupIncomplete = settings!!.currentLogProfileId == -1 ||
                            !settings!!.hasAcceptedPrivacyPolicy ||
                            !com.example.network.PolicyUpdateChecker.isSetupCompleted(context)
                    isInitialSetupSession = isSetupIncomplete
                    if (!isSetupIncomplete) {
                        com.example.network.PolicyUpdateChecker.markSetupCompleted(context)
                    }
                    initialSetupSessionEvaluated = true
                }

                androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            lifecycleOwner.lifecycleScope.launch {
                                try {
                                    val currentOnline = kotlinx.coroutines.withContext(Dispatchers.IO) {
                                        com.example.util.NetworkMonitor.isCurrentlyOnline(context)
                                    }
                                    val autoEnabled = com.example.billing.SubscriptionFailsafeManager.isAutomaticDateTimeEnabled(context)
                                    isAutoTimeEnabled = autoEnabled
                                    val currentIsPremium = viewModel.appSettings.value?.isPremium
                                        ?: kotlinx.coroutines.withContext(Dispatchers.IO) { repository.getIsPremiumSync() }
                                        ?: false
                                    if (currentOnline) {
                                        com.example.util.NetworkMonitor.resetOfflineDialogShown(context)
                                        showNoInternetDialog = false
                                        com.example.billing.SubscriptionFailsafeManager.onDeviceOnline(
                                            context = context,
                                            coroutineScope = this,
                                            isPremiumCurrent = currentIsPremium,
                                            onUnlock = { viewModel.unlockAllPremiumFeatures() },
                                            onLock = { viewModel.pauseSubscription() }
                                        )
                                    } else {
                                        com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
                                            context = context,
                                            isPremium = currentIsPremium,
                                            onPause = { viewModel.pauseSubscription() },
                                            onUnlock = { viewModel.unlockAllPremiumFeatures() }
                                        )
                                        if (com.example.billing.SubscriptionFailsafeManager.popupState.value != null) {
                                            showNoInternetDialog = false
                                        } else if (!com.example.util.NetworkMonitor.hasShownOfflineDialogForCurrentDisconnect(context)) {
                                            showNoInternetDialog = true
                                            com.example.util.NetworkMonitor.markOfflineDialogShown(context)
                                        }
                                    }
                                } catch (_: Exception) {}

                                try {
                                    val result = AppUpdateChecker.checkForUpdate(context)
                                    if (result.isUpdateAvailable) {
                                        appUpdateResult = result
                                    } else {
                                        appUpdateResult = null
                                    }
                                } catch (_: Exception) {}

                                try {
                                    val s = viewModel.appSettings.value
                                    if (!isInitialSetupSession && s?.hasAcceptedPrivacyPolicy == true && s.currentLogProfileId != -1 && com.example.network.PolicyUpdateChecker.isSetupCompleted(context)) {
                                        val result = com.example.network.PolicyUpdateChecker.checkForUpdates(context)
                                        if (result.hasAnyUpdate) {
                                            policyUpdateResult = result
                                            policyUpdateMessage = when {
                                                result.privacyPolicyUpdated && result.termsUpdated ->
                                                    "Our Privacy Policy and Terms & Conditions have been updated. You can view them in Settings > About."
                                                result.privacyPolicyUpdated ->
                                                    "Our Privacy Policy has been updated. You can view it in Settings > About."
                                                else ->
                                                    "Our Terms & Conditions have been updated. You can view them in Settings > About."
                                            }
                                            showPolicyUpdate = true
                                        }
                                    }
                                } catch (_: Exception) {}
                            }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                androidx.compose.runtime.LaunchedEffect(Unit) {
                    try {
                        val updateRes = AppUpdateChecker.checkForUpdate(context)
                        if (updateRes.isUpdateAvailable) {
                            appUpdateResult = updateRes
                        }
                    } catch (_: Exception) {}
                }

                androidx.compose.runtime.LaunchedEffect(settings?.hasAcceptedPrivacyPolicy, settings?.currentLogProfileId, isInitialSetupSession) {
                    val s = settings
                    if (!isInitialSetupSession && s != null && s.hasAcceptedPrivacyPolicy && s.currentLogProfileId != -1 && com.example.network.PolicyUpdateChecker.isSetupCompleted(context)) {
                        try {
                            val result = com.example.network.PolicyUpdateChecker.checkForUpdates(context)
                            if (result.hasAnyUpdate) {
                                policyUpdateResult = result
                                policyUpdateMessage = when {
                                    result.privacyPolicyUpdated && result.termsUpdated ->
                                        "Our Privacy Policy and Terms & Conditions have been updated. You can view them in Settings > About."
                                    result.privacyPolicyUpdated ->
                                        "Our Privacy Policy has been updated. You can view it in Settings > About."
                                    else ->
                                        "Our Terms & Conditions have been updated. You can view them in Settings > About."
                                }
                                showPolicyUpdate = true
                            }
                        } catch (_: Exception) {}
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            localFocusManager.clearFocus()
                        })
                    },
                    color = MaterialTheme.colorScheme.background
                ) {
                    IosOverlayHost {
                    if (failsafePopup != null) {
                        val popup = failsafePopup!!
                        if (effectiveLiquidGlassEnabled) {
                            IosAlertDialog(
                                onDismissRequest = { com.example.billing.SubscriptionFailsafeManager.dismissPopup(context) },
                                title = popup.title,
                                message = popup.message,
                                confirmText = "OK",
                                onConfirm = { com.example.billing.SubscriptionFailsafeManager.dismissPopup(context) },
                                dismissOnClickOutside = false
                            )
                        } else {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { com.example.billing.SubscriptionFailsafeManager.dismissPopup(context) },
                                properties = androidx.compose.ui.window.DialogProperties(
                                    dismissOnBackPress = false,
                                    dismissOnClickOutside = false
                                ),
                                icon = {
                                    androidx.compose.material3.Icon(
                                        imageVector = if (popup.isReactivatedAlert) androidx.compose.material.icons.Icons.Default.CheckCircle
                                        else if (popup.isPausedAlert) androidx.compose.material.icons.Icons.Default.PauseCircle
                                        else androidx.compose.material.icons.Icons.Default.WifiOff,
                                        contentDescription = null,
                                        tint = if (popup.isReactivatedAlert) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.error
                                    )
                                },
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 6.dp,
                                title = {
                                    androidx.compose.material3.Text(
                                        popup.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                text = {
                                    androidx.compose.material3.Text(
                                        popup.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                confirmButton = {
                                    LiquidGlassTextButton(
                                        onClick = { com.example.billing.SubscriptionFailsafeManager.dismissPopup(context) }
                                    ) {
                                        androidx.compose.material3.Text(
                                            "OK",
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            )
                        }
                    }

                    if (showNoInternetDialog && !isOnline && failsafePopup == null) {
                        if (effectiveLiquidGlassEnabled) {
                            IosAlertDialog(
                                onDismissRequest = { showNoInternetDialog = false },
                                title = "No Internet Connection",
                                message = "No internet connection, some features may be unavailable.",
                                confirmText = "OK",
                                onConfirm = { showNoInternetDialog = false }
                            )
                        } else {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { showNoInternetDialog = false },
                                icon = {
                                    androidx.compose.material3.Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Default.WifiOff,
                                        contentDescription = "No Internet Connection",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 6.dp,
                                title = {
                                    androidx.compose.material3.Text(
                                        "No Internet Connection",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                text = {
                                    androidx.compose.material3.Text(
                                        "No internet connection, some features may be unavailable.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                confirmButton = {
                                    LiquidGlassTextButton(
                                        onClick = { showNoInternetDialog = false }
                                    ) {
                                        androidx.compose.material3.Text(
                                            "OK",
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            )
                        }
                    }

                    if (isOnline && !isAutoTimeEnabled && failsafePopup == null) {
                        AutomaticDateTimeDialog(
                            onOpenDateSettings = {
                                try {
                                    context.startActivity(
                                        android.content.Intent(android.provider.Settings.ACTION_DATE_SETTINGS)
                                    )
                                } catch (_: Exception) {
                                    try {
                                        context.startActivity(
                                            android.content.Intent(android.provider.Settings.ACTION_SETTINGS)
                                        )
                                    } catch (_: Exception) {}
                                }
                            }
                        )
                    }
                    if (showPolicyUpdate) {
                        if (effectiveLiquidGlassEnabled) {
                            IosAlertDialog(
                                onDismissRequest = {
                                    com.example.network.PolicyUpdateChecker.acknowledgeUpdate(context, policyUpdateResult)
                                    showPolicyUpdate = false
                                },
                                title = "Policies Updated",
                                message = policyUpdateMessage,
                                confirmText = "OK",
                                onConfirm = {
                                    com.example.network.PolicyUpdateChecker.acknowledgeUpdate(context, policyUpdateResult)
                                    showPolicyUpdate = false
                                }
                            )
                        } else {
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = {
                                    com.example.network.PolicyUpdateChecker.acknowledgeUpdate(context, policyUpdateResult)
                                    showPolicyUpdate = false
                                },
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp,
                                title = {
                                    androidx.compose.material3.Text(
                                        "Policies Updated",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                text = {
                                    androidx.compose.material3.Text(
                                        policyUpdateMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                confirmButton = {
                                    LiquidGlassTextButton(
                                        onClick = {
                                            com.example.network.PolicyUpdateChecker.acknowledgeUpdate(context, policyUpdateResult)
                                            showPolicyUpdate = false
                                        }
                                    ) {
                                        androidx.compose.material3.Text(
                                            "OK",
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            )
                        }
                    }
                    if (appUpdateResult != null && appUpdateResult!!.isUpdateAvailable) {
                        AppUpdateDialog(
                            updateResult = appUpdateResult!!,
                            onRedirectToPlayStore = {
                                AppUpdateChecker.openPlayStore(context)
                            },
                            onDismissSimulation = {
                                AppUpdateChecker.setSimulateUpdate(context, false)
                                appUpdateResult = null
                            }
                        )
                    }
                    if (settings != null) {
                        val navController = rememberNavController()
                        val startDestination = remember { if (settings!!.currentLogProfileId == -1 || !settings!!.hasAcceptedPrivacyPolicy) "onboarding" else "list" }

                        NavHost(
                            navController = navController,
                            startDestination = startDestination,
                            enterTransition = { if (effectiveAnimationsEnabled) slideInHorizontally(initialOffsetX = { 1000 }, animationSpec = tween(400)) + fadeIn(animationSpec = tween(400)) else EnterTransition.None },
                            exitTransition = { if (effectiveAnimationsEnabled) slideOutHorizontally(targetOffsetX = { -1000 }, animationSpec = tween(400)) + fadeOut(animationSpec = tween(400)) else ExitTransition.None },
                            popEnterTransition = { if (effectiveAnimationsEnabled) slideInHorizontally(initialOffsetX = { -1000 }, animationSpec = tween(400)) + fadeIn(animationSpec = tween(400)) else EnterTransition.None },
                            popExitTransition = { if (effectiveAnimationsEnabled) slideOutHorizontally(targetOffsetX = { 1000 }, animationSpec = tween(400)) + fadeOut(animationSpec = tween(400)) else ExitTransition.None }
                        ) {
                            composable("onboarding") {
                                OnboardingScreen(
                                    viewModel = viewModel,
                                    onComplete = {
                                        com.example.network.PolicyUpdateChecker.recordDefaultBaseline(context)
                                        com.example.network.PolicyUpdateChecker.markSetupCompleted(context)
                                        showPolicyUpdate = false
                                        policyUpdateResult = null
                                        lifecycleScope.launch(Dispatchers.IO) {
                                            try {
                                                com.example.network.PolicyUpdateChecker.recordCurrentBaseline(context)
                                            } catch (_: Exception) {}
                                        }
                                        navController.navigate("list") {
                                            popUpTo("onboarding") { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable("list") {
                                QsoListScreen(
                                    viewModel = viewModel,
                                    onAddClick = {
                                        viewModel.resetCurrentQso()
                                        navController.navigate("edit/0")
                                    },
                                    onQsoClick = { qso ->
                                        viewModel.setCurrentQso(qso)
                                        navController.navigate("edit/${qso.id}")
                                    },
                                    onSettingsClick = {
                                        navController.navigate("settings")
                                    },
                                    onStatsClick = {
                                        navController.navigate("stats")
                                    }
                                )
                            }
                            composable("stats") {
                                com.example.ui.screens.StatsAndMapScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            composable(
                                route = "edit/{qsoId}",
                                arguments = listOf(navArgument("qsoId") { type = NavType.IntType })
                            ) { backStackEntry ->
                                val qsoId = backStackEntry.arguments?.getInt("qsoId") ?: 0
                                QsoEditScreen(
                                    viewModel = viewModel,
                                    qsoId = qsoId,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            composable("settings") {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { navController.popBackStack() },
                                    onResetApp = {
                                        navController.navigate("onboarding") {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onPrivacyPolicyClick = {
                                        com.example.util.ExternalBrowserHelper.openUrl(
                                            context,
                                            com.example.network.PolicyUpdateChecker.PRIVACY_POLICY_URL
                                        )
                                    },
                                    onTermsClick = {
                                        com.example.util.ExternalBrowserHelper.openUrl(
                                            context,
                                            com.example.network.PolicyUpdateChecker.TERMS_CONDITIONS_URL
                                        )
                                    },
                                    onSimulateUpdate = {
                                        lifecycleScope.launch {
                                            val res = AppUpdateChecker.checkForUpdate(context)
                                            if (res.isUpdateAvailable) {
                                                appUpdateResult = res
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            androidx.compose.material3.CircularProgressIndicator()
                        }
                    }
                    }
                }
            }
        }
    }
}