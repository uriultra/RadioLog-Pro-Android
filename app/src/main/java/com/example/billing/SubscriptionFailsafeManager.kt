package com.example.billing

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object SubscriptionFailsafeManager {

    private const val PREFS_NAME = "subscription_failsafe_prefs"
    private const val KEY_LAST_ONLINE_TIMESTAMP = "last_online_timestamp"
    private const val KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP = "last_subscription_check_timestamp"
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

        val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, now)
        val offlineDays = ((now - lastOnline).coerceAtLeast(0L) / ONE_DAY_MS).toInt()
        _offlineDaysState.value = offlineDays
    }

    fun dismissPopup() {
        _popupState.value = null
    }

    fun markUserHasActiveSubscription(context: Context) {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
            .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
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
        val now = System.currentTimeMillis()
        val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, now)
        val offlineDurationMs = (now - lastOnline).coerceAtLeast(0L)
        val offlineDays = (offlineDurationMs / ONE_DAY_MS).toInt()
        _offlineDaysState.value = offlineDays

        if (isPremium && !prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)) {
            prefs.edit().putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true).apply()
        }

        val hadPremium = isPremium ||
            prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false) ||
            prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)

        if (!hadPremium) return

        when {
            offlineDurationMs >= SEVEN_DAYS_MS -> {
                val alreadyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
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
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val wasPausedByFailsafe = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, now)
        val wasOffline = (now - lastOnline) >= 60_000L ||
            prefs.getBoolean(KEY_SHOWN_DAY_2_WARNING, false) ||
            prefs.getBoolean(KEY_SHOWN_DAY_4_WARNING, false)
        val lastSubCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, 0L)
        val isWeeklyCheckDue = (lastSubCheck == 0L) || ((now - lastSubCheck) >= SEVEN_DAYS_MS)

        prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
            .apply()
        _offlineDaysState.value = 0

        if (isPremiumCurrent && !prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)) {
            prefs.edit().putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true).apply()
        }

        val shouldVerifyPlayBilling = wasPausedByFailsafe || !isPremiumCurrent || isWeeklyCheckDue || wasOffline
        if (!shouldVerifyPlayBilling) return

        coroutineScope.launch(Dispatchers.IO) {
            checkMutex.withLock {
                try {
                    val tempBillingManager = BillingManager(
                        context = context.applicationContext,
                        coroutineScope = this,
                        onPurchaseSuccess = {}
                    )
                    val hasActiveSub = try {
                        tempBillingManager.checkPurchasesAsync()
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
                                .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                                .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
                                .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                                .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                                .apply()
                            _isPaused.value = false
                            onUnlock()

                            if (currentlyPaused) {
                                _popupState.value = FailsafePopup(
                                    title = "Subscription Reactivated",
                                    message = "Internet connection restored! We verified your active premium subscription and immediately reactivated all your premium features.",
                                    isPausedAlert = false,
                                    isReactivatedAlert = true
                                )
                            }
                        } else if (hasActiveSub == false) {
                            val hadPremiumBefore = prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
                            prefs.edit()
                                .putLong(KEY_LAST_ONLINE_TIMESTAMP, checkTime)
                                .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, checkTime)
                                .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                                .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
                                .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                                .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                                .apply()
                            _isPaused.value = false
                            if (isPremiumCurrent) {
                                onLock()
                            }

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
        if (isOnline) {
            val prefs = getPrefs(context)
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_LAST_ONLINE_TIMESTAMP, now).apply()
            _offlineDaysState.value = 0

            val lastSubCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, 0L)
            val isWeeklyCheckDue = (lastSubCheck == 0L) || ((now - lastSubCheck) >= SEVEN_DAYS_MS)
            val wasPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)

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
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, days > 2)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, days > 4)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            .apply()
        _isPaused.value = false
        checkOfflineStatus(context = context, isPremium = true, onPause = onPause)
    }

    fun resetSimulation(
        context: Context,
        onUnlock: () -> Unit
    ) {
        markUserHasActiveSubscription(context)
        onUnlock()
        _popupState.value = FailsafePopup(
            title = "Subscription Reactivated",
            message = "Internet connection restored! We verified your active premium subscription and immediately reactivated all your premium features.",
            isPausedAlert = false,
            isReactivatedAlert = true
        )
    }
}
