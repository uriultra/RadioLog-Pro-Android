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
    private const val KEY_LAST_SEEN_WALL_CLOCK_MS = "last_seen_wall_clock_ms"
    private const val KEY_SHOWN_DAY_2_WARNING = "shown_day_2_warning"
    private const val KEY_SHOWN_DAY_4_WARNING = "shown_day_4_warning"
    private const val KEY_SHOWN_DAY_7_PAUSED_ALERT = "shown_day_7_paused_alert"
    private const val KEY_IS_PAUSED_BY_FAILSAFE = "is_paused_by_failsafe"
    private const val KEY_HAD_PREMIUM_BEFORE_PAUSE = "had_premium_before_pause"
    private const val KEY_SUBSCRIPTION_EXPIRATION_MS = "subscription_expiration_ms"
    private const val KEY_SUBSCRIPTION_WILL_RENEW = "subscription_will_renew"
    private const val KEY_HAS_EVER_HAD_SUBSCRIPTION = "has_ever_had_subscription"
    private const val KEY_FREE_TRIAL_ELIGIBLE_CACHE = "free_trial_eligible_cache"
    private const val KEY_PENDING_SUBSCRIPTION_ENDED_POPUP = "pending_subscription_ended_popup"

    private const val ONE_DAY_MS = 24 * 60 * 60 * 1000L
    private const val TWO_DAYS_MS = 2 * ONE_DAY_MS
    private const val FOUR_DAYS_MS = 4 * ONE_DAY_MS
    private const val SEVEN_DAYS_MS = 7 * ONE_DAY_MS

    enum class PopupType {
        NONE,
        DAY_2_WARNING,
        DAY_4_WARNING,
        DAY_7_PAUSED,
        REACTIVATED,
        ENDED
    }

    data class FailsafePopup(
        val title: String,
        val message: String,
        val isPausedAlert: Boolean = false,
        val isReactivatedAlert: Boolean = false,
        val popupType: PopupType = PopupType.NONE
    )

    @Volatile
    private var appContextRef: Context? = null

    private val _popupState = MutableStateFlow<FailsafePopup?>(null)
    val popupState: StateFlow<FailsafePopup?> = _popupState.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _offlineDaysState = MutableStateFlow(0)
    val offlineDaysState: StateFlow<Int> = _offlineDaysState.asStateFlow()

    private val checkMutex = Mutex()

    private fun getPrefs(context: Context): SharedPreferences {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        return appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun signState(
        editor: SharedPreferences.Editor,
        context: Context,
        hadPremium: Boolean,
        isPaused: Boolean,
        lastOnline: Long,
        lastCheck: Long
    ): SharedPreferences.Editor {
        val sig = com.example.security.FailsafeStateSigner.computeSignature(
            context = context,
            hadPremium = hadPremium,
            isPaused = isPaused,
            lastOnline = lastOnline,
            lastCheck = lastCheck
        )
        return editor.putString(com.example.security.FailsafeStateSigner.KEY_STATE_SIGNATURE, sig)
    }

    fun hadPremiumBeforePause(context: Context): Boolean {
        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)) return false
        if (!com.example.security.FailsafeStateSigner.isSignatureValid(context, prefs)) {
            Log.e("SubscriptionFailsafe", "Security check failed: subscription_failsafe_prefs integrity invalid. Forged premium status rejected.")
            return false
        }
        return true
    }

    fun reSignStateForTesting(context: Context) {
        val prefs = getPrefs(context)
        val editor = prefs.edit()
        val hadPremium = prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
        val isPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, 0L)
        val lastCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, 0L)
        signState(editor, context, hadPremium = hadPremium, isPaused = isPaused, lastOnline = lastOnline, lastCheck = lastCheck)
        editor.commit()
    }

    fun hasEverHadSubscription(context: Context): Boolean {
        val prefs = getPrefs(context)
        if (prefs.getBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, false)) {
            return true
        }
        val inferredFromExistingMetadata =
            prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false) ||
                prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L) > 0L ||
                prefs.contains(KEY_SUBSCRIPTION_WILL_RENEW)
        if (inferredFromExistingMetadata) {
            prefs.edit()
                .putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, true)
                .putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
                .apply()
            return true
        }
        return false
    }

    fun markUserHasEverHadSubscription(context: Context) {
        getPrefs(context).edit()
            .putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, true)
            .putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
            .apply()
    }

    fun setCachedFreeTrialEligibility(context: Context, eligible: Boolean) {
        val finalEligible = eligible && !hasEverHadSubscription(context)
        getPrefs(context).edit()
            .putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, finalEligible)
            .apply()
    }

    fun isEligibleForFreeTrial(context: Context): Boolean {
        if (hasEverHadSubscription(context)) return false
        return getPrefs(context).getBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, true)
    }

    fun getSavedSubscriptionExpirationMs(context: Context): Long? {
        val exp = getPrefs(context).getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
        return if (exp > 0L) exp else null
    }

    fun getSavedSubscriptionWillRenew(context: Context): Boolean? {
        val prefs = getPrefs(context)
        return if (prefs.contains(KEY_SUBSCRIPTION_WILL_RENEW)) {
            prefs.getBoolean(KEY_SUBSCRIPTION_WILL_RENEW, true)
        } else {
            null
        }
    }

    private fun updateOnlineTimestampsAndSign(
        context: Context,
        prefs: SharedPreferences,
        now: Long = System.currentTimeMillis(),
        clearWarningFlags: Boolean = false
    ) {
        val rawHadPremium = prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
        val verifiedHadPremium = if (rawHadPremium) hadPremiumBeforePause(context) else false
        val isPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        val lastCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now)
        val editor = prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
            .putLong(KEY_LAST_SEEN_WALL_CLOCK_MS, now)
            .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
        if (rawHadPremium && !verifiedHadPremium) {
            editor.putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
        }
        if (clearWarningFlags) {
            editor
                .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                .putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
        }
        signState(editor, context, hadPremium = verifiedHadPremium, isPaused = isPaused, lastOnline = now, lastCheck = lastCheck)
        editor.apply()
    }

    fun hasCustomerEverSubscribed(customerInfo: com.revenuecat.purchases.CustomerInfo): Boolean {
        val productPrefix = "${BillingManager.PRODUCT_ID}:"
        return customerInfo.entitlements.all[BillingManager.ENTITLEMENT_ID] != null ||
            customerInfo.allPurchasedProductIds.any { it == BillingManager.PRODUCT_ID || it.startsWith(productPrefix) } ||
            customerInfo.allExpirationDatesByProduct.any { (k, v) -> v != null && (k == BillingManager.PRODUCT_ID || k.startsWith(productPrefix)) } ||
            customerInfo.allPurchaseDatesByProduct.any { (k, v) -> v != null && (k == BillingManager.PRODUCT_ID || k.startsWith(productPrefix)) }
    }

    fun recordEntitlementMetadata(context: Context, expirationTimeMs: Long?, willRenew: Boolean?) {
        val prefs = getPrefs(context)
        val editor = prefs.edit()
        var changed = false
        if (expirationTimeMs != null && expirationTimeMs > 0L) {
            if (prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L) != expirationTimeMs) {
                editor.putLong(KEY_SUBSCRIPTION_EXPIRATION_MS, expirationTimeMs)
                changed = true
            }
        }
        if (willRenew != null) {
            if (!prefs.contains(KEY_SUBSCRIPTION_WILL_RENEW) || prefs.getBoolean(KEY_SUBSCRIPTION_WILL_RENEW, true) != willRenew) {
                editor.putBoolean(KEY_SUBSCRIPTION_WILL_RENEW, willRenew)
                changed = true
            }
        }
        if ((expirationTimeMs != null && expirationTimeMs > 0L) || willRenew != null) {
            if (!prefs.getBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, false) ||
                prefs.getBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, true)
            ) {
                editor.putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, true)
                editor.putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
                changed = true
            }
        }
        if (changed) {
            editor.apply()
        }
    }

    fun isCanceledAndExpired(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = getPrefs(context)
        val hasWillRenew = prefs.contains(KEY_SUBSCRIPTION_WILL_RENEW)
        val willRenew = prefs.getBoolean(KEY_SUBSCRIPTION_WILL_RENEW, true)
        val expMs = prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
        return hasWillRenew && !willRenew && expMs in 1..nowMs
    }

    fun isPastKnownExpiration(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = getPrefs(context)
        val expMs = prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
        return expMs in 1..nowMs
    }

    fun shouldForceServerRefresh(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = getPrefs(context)
        val hasWillRenew = prefs.contains(KEY_SUBSCRIPTION_WILL_RENEW)
        val willRenew = prefs.getBoolean(KEY_SUBSCRIPTION_WILL_RENEW, true)
        val expMs = prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
        return (hasWillRenew && !willRenew) || (expMs in 1..nowMs)
    }

    fun isCanceledOrExpiredInPlayStore(context: Context): Boolean {
        val prefs = getPrefs(context)
        val hasWillRenew = prefs.contains(KEY_SUBSCRIPTION_WILL_RENEW)
        val willRenew = prefs.getBoolean(KEY_SUBSCRIPTION_WILL_RENEW, true)
        return (hasWillRenew && !willRenew) || isCanceledAndExpired(context)
    }

    fun hasActiveOrGraceEntitlement(
        context: Context,
        customerInfo: com.revenuecat.purchases.CustomerInfo,
        isOnline: Boolean,
        playStoreStatus: PlayStoreSubscriptionStatus? = null
    ): Boolean {
        if (com.example.security.AppIntegrityChecker.isAppTampered(context)) {
            Log.e("SubscriptionFailsafe", "App tampering detected! Disabling offline premium entitlement.")
            return false
        }
        val now = System.currentTimeMillis()
        val entitlement = customerInfo.entitlements[BillingManager.ENTITLEMENT_ID]
        val expTime = BillingManager.resolveExpirationTimeMs(customerInfo)
        val effectiveWillRenew = BillingManager.resolveWillRenew(customerInfo, playStoreStatus)
        if (hasCustomerEverSubscribed(customerInfo)) {
            markUserHasEverHadSubscription(context)
        }
        recordEntitlementMetadata(context, expTime, effectiveWillRenew)

        if (effectiveWillRenew == false && expTime != null && expTime <= now) {
            return false
        }
        if (playStoreStatus != null && !playStoreStatus.hasActivePurchase && isOnline) {
            return false
        }
        if (playStoreStatus?.hasActivePurchase == true && effectiveWillRenew != false) {
            return true
        }
        if (entitlement?.isActive == true && (expTime == null || expTime > now)) {
            return true
        }
        if (entitlement?.isActive == true && effectiveWillRenew == true && expTime != null && (now - expTime) <= 3 * 60 * 1000L) {
            return true
        }
        if (isOnline && expTime != null && expTime <= now) {
            return false
        }
        if (!isOnline && !isPausedByOfflineFailsafe(context) && !isCanceledAndExpired(context, now)) {
            val hasEntitlementRecord = entitlement != null ||
                customerInfo.allPurchasedProductIds.contains(BillingManager.PRODUCT_ID)
            if (hasEntitlementRecord && hadPremiumBeforePause(context)) {
                return true
            }
        }
        return false
    }

    private fun reconcileOfflineFlagsForDuration(
        prefs: SharedPreferences,
        offlineDurationMs: Long,
        clockMovedBackward: Boolean
    ) {
        val editor = prefs.edit()
        var changed = false

        if (offlineDurationMs < SEVEN_DAYS_MS) {
            if (prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) {
                editor.putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                changed = true
            }
            if (prefs.getBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)) {
                editor.putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
                changed = true
            }
            if (clockMovedBackward && prefs.getBoolean(KEY_SHOWN_DAY_4_WARNING, false)) {
                editor.putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                changed = true
            }
            _isPaused.value = false
            if (_popupState.value?.popupType == PopupType.DAY_7_PAUSED) {
                _popupState.value = null
            }
        }

        if (offlineDurationMs < FOUR_DAYS_MS) {
            if (prefs.getBoolean(KEY_SHOWN_DAY_4_WARNING, false)) {
                editor.putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                changed = true
            }
            if (clockMovedBackward && prefs.getBoolean(KEY_SHOWN_DAY_2_WARNING, false)) {
                editor.putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                changed = true
            }
            if (_popupState.value?.popupType == PopupType.DAY_4_WARNING) {
                _popupState.value = null
            }
        }

        if (offlineDurationMs < TWO_DAYS_MS) {
            if (prefs.getBoolean(KEY_SHOWN_DAY_2_WARNING, false)) {
                editor.putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                changed = true
            }
            if (prefs.getBoolean(KEY_SHOWN_DAY_4_WARNING, false)) {
                editor.putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                changed = true
            }
            if (_popupState.value?.popupType == PopupType.DAY_2_WARNING) {
                _popupState.value = null
            }
        }

        if (changed) {
            appContextRef?.let { ctx ->
                val hadPremium = prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
                val isPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, 0L)
                val lastCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, 0L)
                signState(editor, ctx, hadPremium = hadPremium, isPaused = isPaused, lastOnline = lastOnline, lastCheck = lastCheck)
            }
            editor.apply()
        }
    }

    private fun computeOfflineDurationMs(context: Context, updateState: Boolean = true): Long {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        var lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, now)
        val lastSeenWallClock = prefs.getLong(KEY_LAST_SEEN_WALL_CLOCK_MS, 0L)
        val clockMovedBackward = lastSeenWallClock > 0L && now < lastSeenWallClock - 60_000L
        val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(context)

        if (updateState) {
            prefs.edit().putLong(KEY_LAST_SEEN_WALL_CLOCK_MS, now).apply()
        }

        if (lastOnline > now + 60_000L) {
            lastOnline = now
            if (updateState) {
                val rawHadPremium = prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
                val verifiedHadPremium = if (rawHadPremium) hadPremiumBeforePause(context) else false
                val lastCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now)
                val editor = prefs.edit()
                    .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
                    .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                    .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                    .putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
                    .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                if (rawHadPremium && !verifiedHadPremium) {
                    editor.putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
                }
                signState(editor, context, hadPremium = verifiedHadPremium, isPaused = false, lastOnline = now, lastCheck = lastCheck)
                editor.apply()
                _isPaused.value = false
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
            if (savedOfflineElapsed < 0L || currentElapsed < savedOfflineElapsed || clockMovedBackward) {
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
        val durationMs = maxOf(wallOfflineMs, monotonicOfflineMs)
        if (updateState) {
            reconcileOfflineFlagsForDuration(prefs, durationMs, clockMovedBackward)
        }
        return durationMs
    }

    fun handleBackgroundTimeOrDateChanged(context: Context) {
        val appContext = context.applicationContext ?: context
        val prefs = getPrefs(appContext)
        val now = System.currentTimeMillis()
        val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(appContext)

        if (isOnline && !prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) {
            updateOnlineTimestampsAndSign(appContext, prefs, now = now, clearWarningFlags = true)
            _offlineDaysState.value = 0
            return
        }

        if (isCanceledAndExpired(appContext)) {
            val hadPremiumBefore = hadPremiumBeforePause(appContext) || prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
            markUserHasNoActiveSubscription(appContext)
            if (hadPremiumBefore) {
                prefs.edit().putBoolean(KEY_PENDING_SUBSCRIPTION_ENDED_POPUP, true).apply()
                _popupState.value = FailsafePopup(
                    title = "Subscription Ended",
                    message = "Your premium subscription is no longer active. Premium features have been turned off.",
                    isPausedAlert = true,
                    isReactivatedAlert = false,
                    popupType = PopupType.ENDED
                )
            }
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val database = AppDatabase.getDatabase(appContext)
                    val repository = QsoRepository(database.qsoDao(), database.logProfileDao(), database.appSettingsDao())
                    if (repository.getIsPremiumSync() == true) {
                        repository.setPremiumStatus(false)
                        database.invalidationTracker.refreshVersionsAsync()
                    }
                } catch (_: Exception) {}
            }
            return
        }

        val wasPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        val offlineDurationMs = computeOfflineDurationMs(appContext, updateState = true)
        _offlineDaysState.value = (offlineDurationMs / ONE_DAY_MS).toInt()

        val hadPremium = prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false) || wasPaused
        if (hadPremium && offlineDurationMs < SEVEN_DAYS_MS) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val database = AppDatabase.getDatabase(appContext)
                    val repository = QsoRepository(database.qsoDao(), database.logProfileDao(), database.appSettingsDao())
                    if (repository.getIsPremiumSync() == false) {
                        repository.setPremiumStatus(true)
                        database.invalidationTracker.refreshVersionsAsync()
                    }
                } catch (_: Exception) {}
            }
        }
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
            updateOnlineTimestampsAndSign(context, prefs, now = now, clearWarningFlags = true)
            _offlineDaysState.value = 0
        } else {
            val offlineDurationMs = computeOfflineDurationMs(context, updateState = true)
            _offlineDaysState.value = (offlineDurationMs / ONE_DAY_MS).toInt()
        }
        if (prefs.getBoolean(KEY_PENDING_SUBSCRIPTION_ENDED_POPUP, false) && _popupState.value == null) {
            _popupState.value = FailsafePopup(
                title = "Subscription Ended",
                message = "Your premium subscription is no longer active. Premium features have been turned off.",
                isPausedAlert = true,
                isReactivatedAlert = false,
                popupType = PopupType.ENDED
            )
        }
    }

    fun dismissPopup(context: Context? = null) {
        val currentPopup = _popupState.value
        val ctx = context?.applicationContext ?: appContextRef
        if (currentPopup != null && ctx != null) {
            val prefs = getPrefs(ctx)
            when (currentPopup.popupType) {
                PopupType.DAY_2_WARNING -> {
                    prefs.edit()
                        .putBoolean(KEY_SHOWN_DAY_2_WARNING, true)
                        .apply()
                }
                PopupType.DAY_4_WARNING -> {
                    prefs.edit()
                        .putBoolean(KEY_SHOWN_DAY_2_WARNING, true)
                        .putBoolean(KEY_SHOWN_DAY_4_WARNING, true)
                        .apply()
                }
                PopupType.DAY_7_PAUSED -> {
                    prefs.edit()
                        .putBoolean(KEY_SHOWN_DAY_2_WARNING, true)
                        .putBoolean(KEY_SHOWN_DAY_4_WARNING, true)
                        .putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, true)
                        .apply()
                }
                PopupType.ENDED -> {
                    prefs.edit()
                        .putBoolean(KEY_PENDING_SUBSCRIPTION_ENDED_POPUP, false)
                        .apply()
                }
                else -> {}
            }
        } else if (ctx != null && _popupState.value == null) {
            getPrefs(ctx).edit().putBoolean(KEY_PENDING_SUBSCRIPTION_ENDED_POPUP, false).apply()
        }
        _popupState.value = null
    }

    fun recordActiveEntitlementSeenOffline(context: Context) {
        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false) ||
            !prefs.getBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, false)
        ) {
            val editor = prefs.edit()
                .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
                .putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, true)
                .putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
            val isPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, System.currentTimeMillis())
            val lastCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, System.currentTimeMillis())
            signState(editor, context, hadPremium = true, isPaused = isPaused, lastOnline = lastOnline, lastCheck = lastCheck)
            editor.apply()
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
        val editor = prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
            .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now)
            .putLong(KEY_LAST_SEEN_WALL_CLOCK_MS, now)
            .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
            .putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
            .putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, true)
            .putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
            .putBoolean(KEY_PENDING_SUBSCRIPTION_ENDED_POPUP, false)
        signState(editor, context, hadPremium = true, isPaused = false, lastOnline = now, lastCheck = now)
        editor.apply()
        _isPaused.value = false
        _offlineDaysState.value = 0
    }

    fun markUserHasNoActiveSubscription(context: Context, forceClear: Boolean = false) {
        if (!forceClear && !com.example.util.NetworkMonitor.isCurrentlyOnline(context) && !isCanceledAndExpired(context)) return
        val prefs = getPrefs(context)
        val hadSubEver = hasEverHadSubscription(context)
        val now = System.currentTimeMillis()
        val editor = prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, now)
            .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now)
            .putLong(KEY_LAST_SEEN_WALL_CLOCK_MS, now)
            .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
            .putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
            .remove(KEY_SUBSCRIPTION_EXPIRATION_MS)
            .remove(KEY_SUBSCRIPTION_WILL_RENEW)
        if (hadSubEver) {
            editor
                .putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, true)
                .putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
        }
        signState(editor, context, hadPremium = false, isPaused = false, lastOnline = now, lastCheck = now)
        editor.apply()
        _isPaused.value = false
        _offlineDaysState.value = 0
    }

    fun checkOfflineStatus(
        context: Context,
        isPremium: Boolean,
        onPause: () -> Unit,
        onUnlock: (() -> Unit)? = null
    ) {
        val prefs = getPrefs(context)
        if (isCanceledAndExpired(context)) {
            val hadPremiumBefore = prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false) || isPremium
            markUserHasNoActiveSubscription(context)
            onPause()
            if (hadPremiumBefore) {
                _popupState.value = FailsafePopup(
                    title = "Subscription Ended",
                    message = "Your premium subscription is no longer active. Premium features have been turned off.",
                    isPausedAlert = true,
                    isReactivatedAlert = false,
                    popupType = PopupType.ENDED
                )
            }
            return
        }
        val wasPausedBeforeCheck = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        val offlineDurationMs = computeOfflineDurationMs(context, updateState = true)
        val offlineDays = (offlineDurationMs / ONE_DAY_MS).toInt()
        _offlineDaysState.value = offlineDays

        if (isPremium && !prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)) {
            prefs.edit().putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true).apply()
        }

        val hadPremium = isPremium ||
            prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false) ||
            wasPausedBeforeCheck

        if (!hadPremium) return

        if (offlineDurationMs < SEVEN_DAYS_MS && (wasPausedBeforeCheck || !isPremium) && prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)) {
            onUnlock?.invoke()
        }

        when {
            offlineDurationMs >= SEVEN_DAYS_MS -> {
                val alreadyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                val shownDay7 = prefs.getBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
                if (!alreadyPaused || isPremium) {
                    val editor = prefs.edit()
                        .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, true)
                        .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
                    val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, System.currentTimeMillis())
                    val lastCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, System.currentTimeMillis())
                    signState(editor, context, hadPremium = true, isPaused = true, lastOnline = lastOnline, lastCheck = lastCheck)
                    editor.apply()
                    _isPaused.value = true
                    onPause()
                } else {
                    _isPaused.value = true
                }
                if (!shownDay7) {
                    val durationText = if (offlineDays > 7) "more than 7 days" else "7 days"
                    _popupState.value = FailsafePopup(
                        title = "Subscription Paused",
                        message = "Your device hasn't had an internet connection for $durationText, so the app could not perform its weekly subscription check.\n\nYour premium subscription has been paused. The moment you connect to the internet, the app will check for an active subscription and immediately reactivate your premium features.",
                        isPausedAlert = true,
                        isReactivatedAlert = false,
                        popupType = PopupType.DAY_7_PAUSED
                    )
                }
            }
            offlineDurationMs >= FOUR_DAYS_MS -> {
                val shownDay4 = prefs.getBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                if (!shownDay4) {
                    val remainingDays = (7 - offlineDays).coerceAtLeast(1)
                    val remainingText = if (remainingDays == 1) "1 day" else "$remainingDays days"
                    _popupState.value = FailsafePopup(
                        title = "Subscription Pause Warning",
                        message = "You haven't had an internet connection on this device for $offlineDays days. If you don't connect to the internet within $remainingText, your subscription will be paused until you connect to the internet.",
                        isPausedAlert = false,
                        isReactivatedAlert = false,
                        popupType = PopupType.DAY_4_WARNING
                    )
                }
            }
            offlineDurationMs >= TWO_DAYS_MS -> {
                val shownDay2 = prefs.getBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                if (!shownDay2) {
                    val remainingDays = (7 - offlineDays).coerceAtLeast(1)
                    val remainingText = if (remainingDays == 1) "1 day" else "$remainingDays days"
                    _popupState.value = FailsafePopup(
                        title = "Offline Subscription Notice",
                        message = "You haven't had an internet connection on this device for $offlineDays days. If you don't connect to the internet within $remainingText, your subscription will be paused until you connect to the internet.",
                        isPausedAlert = false,
                        isReactivatedAlert = false,
                        popupType = PopupType.DAY_2_WARNING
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
                onPause = onLock,
                onUnlock = onUnlock
            )
            return
        }

        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) {
            updateOnlineTimestampsAndSign(context, prefs, clearWarningFlags = true)
            _offlineDaysState.value = 0
        }

        coroutineScope.launch(Dispatchers.IO) {
            checkMutex.withLock {
                try {
                    if (!com.example.util.NetworkMonitor.isCurrentlyOnline(context)) {
                        return@withLock
                    }

                    val wasPausedByFailsafe = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                    val hadPremiumBefore = hadPremiumBeforePause(context) || prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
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
                            val editor = prefs.edit()
                                .putLong(KEY_LAST_ONLINE_TIMESTAMP, checkTime)
                                .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, checkTime)
                                .putLong(KEY_LAST_SEEN_WALL_CLOCK_MS, checkTime)
                                .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
                                .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                                .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
                                .putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, true)
                                .putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
                                .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                                .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                                .putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
                            signState(editor, context, hadPremium = true, isPaused = false, lastOnline = checkTime, lastCheck = checkTime)
                            editor.apply()
                            _isPaused.value = false
                            _offlineDaysState.value = 0
                            onUnlock()

                            if (currentlyPaused) {
                                _popupState.value = FailsafePopup(
                                    title = "Subscription Reactivated",
                                    message = "Internet connection restored! We verified your active premium subscription and immediately reactivated all your premium features.",
                                    isPausedAlert = false,
                                    isReactivatedAlert = true,
                                    popupType = PopupType.REACTIVATED
                                )
                            } else if (_popupState.value?.isReactivatedAlert == false) {
                                _popupState.value = null
                            }
                        } else if (hasActiveSub == false) {
                            val hadSubEver = hadPremiumBefore || hasEverHadSubscription(context)
                            val editor = prefs.edit()
                                .putLong(KEY_LAST_ONLINE_TIMESTAMP, checkTime)
                                .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, checkTime)
                                .putLong(KEY_LAST_SEEN_WALL_CLOCK_MS, checkTime)
                                .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
                                .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                                .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)
                                .putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                                .putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                                .putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
                                .remove(KEY_SUBSCRIPTION_EXPIRATION_MS)
                                .remove(KEY_SUBSCRIPTION_WILL_RENEW)
                            if (hadSubEver) {
                                editor
                                    .putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, true)
                                    .putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
                            }
                            signState(editor, context, hadPremium = false, isPaused = false, lastOnline = checkTime, lastCheck = checkTime)
                            editor.apply()
                            _isPaused.value = false
                            _offlineDaysState.value = 0
                            onLock()

                            if (wasPausedByFailsafe || (isPremiumCurrent && hadPremiumBefore)) {
                                _popupState.value = FailsafePopup(
                                    title = "Subscription Ended",
                                    message = "Your premium subscription is no longer active. Premium features have been turned off.",
                                    isPausedAlert = true,
                                    isReactivatedAlert = false,
                                    popupType = PopupType.ENDED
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
                updateOnlineTimestampsAndSign(context, prefs, now = now, clearWarningFlags = false)
                _offlineDaysState.value = 0
            }

            val lastSubCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, 0L)
            val isWeeklyCheckDue = (lastSubCheck == 0L) || ((now - lastSubCheck) >= SEVEN_DAYS_MS)

            if (wasPaused || !isPremiumCurrent || (isPremiumCurrent && (isWeeklyCheckDue || isPastKnownExpiration(context, now)))) {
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
                onPause = onPause,
                onUnlock = onUnlock
            )
        }
    }

    fun simulateOfflineDays(
        context: Context,
        days: Int,
        onPause: () -> Unit
    ) {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val simulatedLastOnline = now - (days * ONE_DAY_MS) - 60_000L
        val editor = prefs.edit()
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, simulatedLastOnline)
            .putLong(KEY_LAST_SEEN_WALL_CLOCK_MS, now)
            .putLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, true)
            .putBoolean(KEY_SHOWN_DAY_2_WARNING, days > 2)
            .putBoolean(KEY_SHOWN_DAY_4_WARNING, days > 4)
            .putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        signState(editor, context, hadPremium = true, isPaused = false, lastOnline = simulatedLastOnline, lastCheck = now)
        editor.apply()
        _isPaused.value = false
        checkOfflineStatus(context = context, isPremium = true, onPause = onPause)
    }

    fun isPausedByOfflineFailsafe(context: Context): Boolean {
        val prefs = getPrefs(context)
        val offlineDurationMs = computeOfflineDurationMs(context, updateState = false)
        if (offlineDurationMs >= SEVEN_DAYS_MS) return true
        return prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false) && offlineDurationMs >= SEVEN_DAYS_MS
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

                val hadPremiumBefore = hadPremiumBeforePause(context)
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
                        markUserHasNoActiveSubscription(context, forceClear = isOnline)
                        if (currentDbIsPremium) {
                            Log.w("SubscriptionFailsafe", "isPremium in DB was 1 without active subscription; resetting to 0")
                            onSetPremiumStatus(false)
                            if (hadPremiumBefore) {
                                _popupState.value = FailsafePopup(
                                    title = "Subscription Ended",
                                    message = "Your premium subscription is no longer active. Premium features have been turned off.",
                                    isPausedAlert = true,
                                    isReactivatedAlert = false,
                                    popupType = PopupType.ENDED
                                )
                            }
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
                        },
                        onUnlock = {
                            lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                repository.setPremiumStatus(true)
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
                        updateOnlineTimestampsAndSign(appContext, prefs, now = now, clearWarningFlags = false)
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
                var lastExpirationCheckAttemptMs = 0L
                var lastPeriodicOnlineVerifyMs = 0L

                suspend fun checkAndEnforce(forceCheck: Boolean = false) {
                    evaluateOfflineOrOnlineTimeState()

                    val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(appContext)
                    val currentDbIsPremium = repository.getIsPremiumSync() ?: return
                    val pausedNow = !isOnline && isPausedByOfflineFailsafe(appContext)
                    val now = System.currentTimeMillis()
                    val expiredNow = currentDbIsPremium && isPastKnownExpiration(appContext, now) && (now - lastExpirationCheckAttemptMs >= 5_000L)
                    val periodicVerifyDue = isOnline && currentDbIsPremium && (now - lastPeriodicOnlineVerifyMs >= 10_000L)
                    if (!forceCheck && !expiredNow && !periodicVerifyDue && currentDbIsPremium == lastVerifiedDbIsPremium && !(pausedNow && currentDbIsPremium)) {
                        return
                    }
                    if (expiredNow) {
                        lastExpirationCheckAttemptMs = now
                    }
                    if (periodicVerifyDue) {
                        lastPeriodicOnlineVerifyMs = now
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
            isReactivatedAlert = true,
            popupType = PopupType.REACTIVATED
        )
    }
}
