package com.example.billing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.os.FileObserver
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.AppDatabase
import com.example.data.QsoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.abs

object SubscriptionFailsafeManager {

    private const val PREFS_NAME = "subscription_failsafe_prefs"
    private const val KEY_LAST_ONLINE_TIMESTAMP = "last_online_timestamp"
    private const val KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP = "last_subscription_check_timestamp"
    private const val KEY_OFFLINE_START_ELAPSED_MS = "offline_start_elapsed_ms"
    private const val KEY_SHOWN_DAY_2_WARNING = "shown_day_2_warning"
    private const val KEY_SHOWN_DAY_4_WARNING = "shown_day_4_warning"
    private const val KEY_IS_PAUSED_BY_FAILSAFE = "is_paused_by_failsafe"
    private const val KEY_HAD_PREMIUM_BEFORE_PAUSE = "had_premium_before_pause"

    private const val ONE_DAY_MS = 24 * 60 * 60 * 1000L
    private const val TWO_DAYS_MS = 2 * ONE_DAY_MS
    private const val FOUR_DAYS_MS = 4 * ONE_DAY_MS
    private const val SEVEN_DAYS_MS = 7 * ONE_DAY_MS

    data class FailsafePopup(
        val title: String,
        val message: String,
        val isPausedAlert: Boolean = false,
        val isReactivatedAlert: Boolean = false
    )

    private val _popupState = MutableStateFlow<FailsafePopup?>(null)
    val popupState: StateFlow<FailsafePopup?> = _popupState.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _offlineDaysState = MutableStateFlow(0)
    val offlineDaysState: StateFlow<Int> = _offlineDaysState.asStateFlow()

    private val checkMutex = Mutex()

    private fun getPrefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun computeOfflineDurationMs(context: Context, updateState: Boolean = true): Long {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        var lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, now)
        val alreadyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(context)

        if (!alreadyPaused && lastOnline > now + 60_000L) {
            lastOnline = now
            if (updateState) {
                prefs.edit()
                    .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
                    .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                    .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                    .apply()
            }
        }

        val currentElapsed = SystemClock.elapsedRealtime()
        var savedOfflineElapsed = prefs.getLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
        if (isOnline) {
            if (updateState && savedOfflineElapsed != -1L) {
                prefs.edit().putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L).apply()
            }
            savedOfflineElapsed = -1L
        } else {
            if (savedOfflineElapsed < 0L || currentElapsed < savedOfflineElapsed) {
                savedOfflineElapsed = currentElapsed
                if (updateState) {
                    prefs.edit().putLong(KEY_OFFLINE_START_ELAPSED_MS, currentElapsed).apply()
                }
            }
        }

        val wallOfflineMs = (now - lastOnline).coerceAtLeast(0L)
        val monotonicOfflineMs = if (!isOnline && savedOfflineElapsed >= 0L && currentElapsed >= savedOfflineElapsed) {
            (currentElapsed - savedOfflineElapsed).coerceAtLeast(0L)
        } else {
            0L
        }
        return maxOf(wallOfflineMs, monotonicOfflineMs)
    }

    fun init(context: Context) {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        if (!prefs.contains(KEY_LAST_ONLINE_TIMESTAMP)) {
            prefs.edit().putLong(KEY_LAST_ONLINE_TIMESTAMP, now).apply()
        }
        if (!prefs.contains(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP)) {
            prefs.edit().putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now).apply()
        }
        val paused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        _isPaused.value = paused

        val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
        if (isOnline && !paused) {
            prefs.edit()
                .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
                .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
                .apply()
            _offlineDaysState.value = 0
        } else {
            val offlineDurationMs = computeOfflineDurationMs(context, updateState = true)
            _offlineDaysState.value = (offlineDurationMs / ONE_DAY_MS).toInt()
        }
    }

    fun dismissPopup() {
        _popupState.value = null
    }

    fun recordActiveEntitlementSeenOffline(context: Context) {
        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)) {
            prefs.edit().putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true).apply()
        }
    }

    fun markUserHasActiveSubscription(context: Context, forceResetOfflineState: Boolean = false) {
        val isOnline = forceResetOfflineState || com.example.util.NetworkMonitor.isCurrentlyOnline(context)
        if (!isOnline) {
            recordActiveEntitlementSeenOffline(context)
            return
        }
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
            .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now)
            .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
            .apply()
        _isPaused.value = false
        _offlineDaysState.value = 0
    }

    fun markUserHasNoActiveSubscription(context: Context) {
        if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) return
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
            .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now)
            .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
            .apply()
        _isPaused.value = false
        _offlineDaysState.value = 0
    }

    fun checkOfflineStatus(
        context: Context,
        isPremium: Boolean,
        onPause: () -> Unit
    ) {
        val prefs = getPrefs(context)
        val offlineDurationMs = computeOfflineDurationMs(context, updateState = true)
        val offlineDays = (offlineDurationMs / ONE_DAY_MS).toInt()
        _offlineDaysState.value = offlineDays

        val alreadyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        if (!alreadyPaused) {
            if (offlineDurationMs < TWO_DAYS_MS && prefs.getBoolean(KEY_SHOWN_DAY_2_WARNING, false)) {
                prefs.edit()
                    .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                    .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                    .apply()
            } else if (offlineDurationMs < FOUR_DAYS_MS && prefs.getBoolean(KEY_SHOWN_DAY_4_WARNING, false)) {
                prefs.edit()
                    .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                    .apply()
            }
        }

        val hadPremium = isPremium ||
            prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false) ||
            alreadyPaused

        if (!hadPremium) return

        when {
            offlineDurationMs >= SEVEN_DAYS_MS -> {
                if (!alreadyPaused || isPremium) {
                    prefs.edit()
                        .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, true)
                        .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
                        .apply()
                    _isPaused.value = true
                    onPause()
                    _popupState.value = FailsafePopup(
                        title = "Subscription Paused",
                        message = "Your device hasn't had an internet connection for more than a week (7 days), so the app could not perform its weekly subscription check.\n\nYour premium subscription has been paused. The moment you connect to the internet, the app will check for an active subscription and immediately reactivate your premium features.",
                        isPausedAlert = true,
                        isReactivatedAlert = false
                    )
                }
            }
            offlineDurationMs >= FOUR_DAYS_MS -> {
                val shownDay4 = prefs.getBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                if (isPremium && !shownDay4) {
                    prefs.edit()
                        .putBoolean(KEY_SHOWN_DAY_2_WARNING, true)
                        .putBoolean(KEY_SHOWN_DAY_4_WARNING, true)
                        .apply()
                    _popupState.value = FailsafePopup(
                        title = "Subscription Pause Warning",
                        message = "You haven't had an internet connection on this device for 4 days. If you don't connect to the internet within 3 days, your subscription will be paused until you connect to the internet.",
                        isPausedAlert = false,
                        isReactivatedAlert = false
                    )
                }
            }
            offlineDurationMs >= TWO_DAYS_MS -> {
                val shownDay2 = prefs.getBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                if (isPremium && !shownDay2) {
                    prefs.edit()
                        .putBoolean(KEY_SHOWN_DAY_2_WARNING, true)
                        .apply()
                    _popupState.value = FailsafePopup(
                        title = "Offline Subscription Notice",
                        message = "You haven't had an internet connection on this device for 2 days. If you don't connect to the internet within 5 days, your subscription will be paused until you connect to the internet.",
                        isPausedAlert = false,
                        isReactivatedAlert = false
                    )
                }
            }
        }
    }

    fun onDeviceOnline(
        context: Context,
        coroutineScope: CoroutineScope,
        isPremiumCurrent: Boolean,
        onUnlock: () -> Unit,
        onLock: () -> Unit
    ) {
        if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
            checkOfflineStatus(
                context = context,
                isPremium = isPremiumCurrent,
                onPause = onLock
            )
            return
        }

        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) {
            val now = System.currentTimeMillis()
            prefs.edit()
                .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
                .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
                .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                .apply()
            _offlineDaysState.value = 0
        }

        coroutineScope.launch(Dispatchers.IO) {
            checkMutex.withLock {
                try {
                    if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                        return@withLock
                    }

                    val wasPausedByFailsafe = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                    val tempBillingManager = BillingManager(
                        context = context.applicationContext,
                        coroutineScope = this,
                        onPurchaseSuccess = {}
                    )
                    val hasActiveSub = try {
                        var res = tempBillingManager.checkPurchasesAsync(
                            forceServerFetch = true,
                            allowCacheFallback = !wasPausedByFailsafe
                        )
                        if (res == null && wasPausedByFailsafe && com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                            delay(1500L)
                            res = tempBillingManager.checkPurchasesAsync(
                                forceServerFetch = true,
                                allowCacheFallback = false
                            )
                        }
                        res
                    } finally {
                        tempBillingManager.endConnection()
                    }

                    withContext(Dispatchers.Main) {
                        val checkTime = System.currentTimeMillis()
                        if (hasActiveSub == true) {
                            val currentlyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false) || wasPausedByFailsafe
                            prefs.edit()
                                .putLong(KEY_LAST_ONLINE_TIMESTAMP, checkTime)
                                .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, checkTime)
                                .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
                                .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                                .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
                                .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                                .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                                .apply()
                            _isPaused.value = false
                            _offlineDaysState.value = 0
                            onUnlock()

                            if (currentlyPaused) {
                                _popupState.value = FailsafePopup(
                                    title = "Subscription Reactivated",
                                    message = "Internet connection restored! We verified your active premium subscription and immediately reactivated all your premium features.",
                                    isPausedAlert = false,
                                    isReactivatedAlert = true
                                )
                            } else if (_popupState.value?.isReactivatedAlert == false) {
                                _popupState.value = null
                            }
                        } else if (hasActiveSub == false) {
                            val hadPremiumBefore = prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
                            prefs.edit()
                                .putLong(KEY_LAST_ONLINE_TIMESTAMP, checkTime)
                                .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, checkTime)
                                .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
                                .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                                .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
                                .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                                .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                                .apply()
                            _isPaused.value = false
                            _offlineDaysState.value = 0
                            onLock()

                            if (wasPausedByFailsafe || (isPremiumCurrent && hadPremiumBefore)) {
                                _popupState.value = FailsafePopup(
                                    title = "Subscription Ended",
                                    message = "Your premium subscription is no longer active. Premium features have been turned off.",
                                    isPausedAlert = true,
                                    isReactivatedAlert = false
                                )
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("SubscriptionFailsafe", "Error verifying subscription status: ${e.message}")
                }
            }
        }
    }

    fun checkPeriodicStatus(
        context: Context,
        coroutineScope: CoroutineScope,
        isOnline: Boolean,
        isPremiumCurrent: Boolean,
        onUnlock: () -> Unit,
        onPause: () -> Unit
    ) {
        val actuallyOnline = isOnline && com.example.util.NetworkMonitor.isCurrentlyOnline(context)
        if (actuallyOnline) {
            val prefs = getPrefs(context)
            val now = System.currentTimeMillis()
            val wasPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            if (!wasPaused) {
                prefs.edit()
                    .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
                    .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
                    .apply()
                _offlineDaysState.value = 0
            }

            val lastSubCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, 0L)
            val isWeeklyCheckDue = (lastSubCheck == 0L) || ((now - lastSubCheck) >= SEVEN_DAYS_MS)

            if (wasPaused || !isPremiumCurrent || (isPremiumCurrent && isWeeklyCheckDue)) {
                onDeviceOnline(
                    context = context,
                    coroutineScope = coroutineScope,
                    isPremiumCurrent = isPremiumCurrent,
                    onUnlock = onUnlock,
                    onLock = onPause
                )
            }
        } else {
            checkOfflineStatus(
                context = context,
                isPremium = isPremiumCurrent,
                onPause = onPause
            )
        }
    }

    fun simulateOfflineDays(
        context: Context,
        days: Int,
        onPause: () -> Unit
    ) {
        val prefs = getPrefs(context)
        val simulatedLastOnline = System.currentTimeMillis() - (days * ONE_DAY_MS) - 60_000L
        prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, simulatedLastOnline)
            .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, days > 2)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, days > 4)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            .apply()
        _isPaused.value = false
        checkOfflineStatus(context = context, isPremium = true, onPause = onPause)
    }

    fun isPausedByOfflineFailsafe(context: Context): Boolean {
        val prefs = getPrefs(context)
        if (prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) return true
        val offlineDurationMs = computeOfflineDurationMs(context, updateState = false)
        return offlineDurationMs >= SEVEN_DAYS_MS
    }

    suspend fun verifyAndSyncDatabasePremiumState(
        context: Context,
        isOnline: Boolean,
        currentDbIsPremium: Boolean,
        onSetPremiumStatus: suspend (Boolean) -> Unit,
        subscriptionChecker: (suspend (Boolean) -> Boolean?)? = null
    ): Boolean? {
        return checkMutex.withLock {
            try {
                if (!isOnline && isPausedByOfflineFailsafe(context)) {
                    val prefs = getPrefs(context)
                    if (currentDbIsPremium || !prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) {
                        withContext(Dispatchers.Main) {
                            checkOfflineStatus(
                                context = context,
                                isPremium = currentDbIsPremium,
                                onPause = {}
                            )
                        }
                    }
                    if (currentDbIsPremium) {
                        onSetPremiumStatus(false)
                    }
                    return@withLock false
                }

                val hasActiveSub = if (subscriptionChecker != null) {
                    subscriptionChecker(isOnline)
                } else {
                    val scope = CoroutineScope(Dispatchers.IO)
                    val tempBillingManager = BillingManager(
                        context = context.applicationContext,
                        coroutineScope = scope,
                        onPurchaseSuccess = {}
                    )
                    try {
                        tempBillingManager.checkPurchasesAsync(forceServerFetch = isOnline)
                    } finally {
                        tempBillingManager.endConnection()
                    }
                }

                if (hasActiveSub != null) {
                    if (hasActiveSub) {
                        if (isOnline) {
                            markUserHasActiveSubscription(context)
                        } else {
                            recordActiveEntitlementSeenOffline(context)
                        }
                        if (!currentDbIsPremium) {
                            Log.w("SubscriptionFailsafe", "isPremium in DB was 0 despite active subscription; restoring to 1")
                            onSetPremiumStatus(true)
                        }
                    } else {
                        if (currentDbIsPremium) {
                            Log.w("SubscriptionFailsafe", "isPremium in DB was 1 without active subscription; resetting to 0")
                            onSetPremiumStatus(false)
                        }
                    }
                }
                hasActiveSub
            } catch (e: Exception) {
                Log.w("SubscriptionFailsafe", "Failed to verify DB premium state: ${e.message}")
                null
            }
        }
    }

    fun startDatabasePremiumMonitor(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        database: AppDatabase,
        repository: QsoRepository
    ) {
        val appContext = context.applicationContext
        val prefs = getPrefs(appContext)
        val triggerChannel = Channel<Unit>(Channel.CONFLATED)

        suspend fun evaluateOfflineOrOnlineTimeState() {
            val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(appContext)
            val currentDbIsPremium = repository.getIsPremiumSync() ?: false
            if (!isOnline) {
                withContext(Dispatchers.Main) {
                    checkOfflineStatus(
                        context = appContext,
                        isPremium = currentDbIsPremium,
                        onPause = {
                            lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                repository.setPremiumStatus(false)
                                database.invalidationTracker.refreshVersionsAsync()
                            }
                        }
                    )
                }
            } else {
                val now = System.currentTimeMillis()
                if (prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) {
                    withContext(Dispatchers.Main) {
                        onDeviceOnline(
                            context = appContext,
                            coroutineScope = lifecycleOwner.lifecycleScope,
                            isPremiumCurrent = currentDbIsPremium,
                            onUnlock = {
                                lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                    repository.setPremiumStatus(true)
                                    database.invalidationTracker.refreshVersionsAsync()
                                }
                            },
                            onLock = {
                                lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                    repository.setPremiumStatus(false)
                                    database.invalidationTracker.refreshVersionsAsync()
                                }
                            }
                        )
                    }
                } else {
                    val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, 0L)
                    if (abs(now - lastOnline) >= 60_000L) {
                        prefs.edit()
                            .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
                            .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
                            .apply()
                        _offlineDaysState.value = 0
                    }
                }
            }
        }

        // Keep BroadcastReceiver active across the Activity's entire lifetime (including while user
        // briefly visits Android Settings -> Date & time without closing the app)
        lifecycleOwner.lifecycleScope.launch(Dispatchers.Main) {
            val timeAndConnectivityReceiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    triggerChannel.trySend(Unit)
                    lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        try {
                            evaluateOfflineOrOnlineTimeState()
                        } catch (_: Exception) {}
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                @Suppress("DEPRECATION")
                addAction(ConnectivityManager.CONNECTIVITY_ACTION)
            }
            var registered = false
            try {
                ContextCompat.registerReceiver(
                    appContext,
                    timeAndConnectivityReceiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
                registered = true
                awaitCancellation()
            } catch (_: Exception) {
            } finally {
                if (registered) {
                    try {
                        appContext.unregisterReceiver(timeAndConnectivityReceiver)
                    } catch (_: Exception) {}
                }
            }
        }

        val dbFile = appContext.getDatabasePath("logbook_database")
        val dbDir = dbFile.parentFile
        val fileObserver = if (dbDir != null) {
            @Suppress("DEPRECATION")
            object : FileObserver(
                dbDir.absolutePath,
                MODIFY or CLOSE_WRITE or MOVED_TO or ATTRIB
            ) {
                override fun onEvent(event: Int, path: String?) {
                    if (path == null || path.startsWith("logbook_database")) {
                        triggerChannel.trySend(Unit)
                    }
                }
            }
        } else null

        lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var lastVerifiedDbIsPremium: Boolean? = null

                suspend fun checkAndEnforce(forceCheck: Boolean = false) {
                    evaluateOfflineOrOnlineTimeState()

                    val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(appContext)
                    val currentDbIsPremium = repository.getIsPremiumSync() ?: return
                    val pausedNow = !isOnline && isPausedByOfflineFailsafe(appContext)
                    if (!forceCheck && currentDbIsPremium == lastVerifiedDbIsPremium && !(pausedNow && currentDbIsPremium)) {
                        return
                    }

                    database.invalidationTracker.refreshVersionsAsync()

                    val authoritative = verifyAndSyncDatabasePremiumState(
                        context = appContext,
                        isOnline = isOnline,
                        currentDbIsPremium = currentDbIsPremium,
                        onSetPremiumStatus = { shouldBePremium ->
                            repository.setPremiumStatus(shouldBePremium)
                            database.invalidationTracker.refreshVersionsAsync()
                        }
                    )
                    lastVerifiedDbIsPremium = authoritative ?: repository.getIsPremiumSync() ?: currentDbIsPremium
                }

                try {
                    try {
                        fileObserver?.startWatching()
                    } catch (_: Exception) {}

                    launch {
                        repository.appSettings
                            .map { it?.isPremium }
                            .distinctUntilChanged()
                            .collect {
                                triggerChannel.trySend(Unit)
                            }
                    }

                    launch {
                        while (isActive) {
                            delay(1000L)
                            triggerChannel.trySend(Unit)
                        }
                    }

                    checkAndEnforce(forceCheck = true)

                    for (signal in triggerChannel) {
                        checkAndEnforce(forceCheck = false)
                    }
                } finally {
                    try {
                        fileObserver?.stopWatching()
                    } catch (_: Exception) {}
                }
            }
        }
    }

    fun resetSimulation(
        context: Context,
        onUnlock: () -> Unit
    ) {
        markUserHasActiveSubscription(context, forceResetOfflineState = true)
        onUnlock()
        _popupState.value = FailsafePopup(
            title = "Subscription Reactivated",
            message = "Internet connection restored! We verified your active premium subscription and immediately reactivated all your premium features.",
            isPausedAlert = false,
            isReactivatedAlert = true
        )
    }
}
