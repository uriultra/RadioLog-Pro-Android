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
import com.example.BuildConfig
import com.example.data.AppDatabase
import com.example.data.QsoRepository
import com.example.security.AppIntegrityChecker
import com.example.security.FailsafeStateSigner
import com.example.util.NetworkMonitor
import com.revenuecat.purchases.VerificationResult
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

object SubscriptionFailsafeManager {

    private const val PREFS_NAME = "subscription_failsafe_prefs"
    private const val KEY_LAST_ONLINE_TIMESTAMP = "last_online_timestamp"
    private const val KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP = "last_subscription_check_timestamp"
    private const val KEY_OFFLINE_START_ELAPSED_MS = "offline_start_elapsed_ms"
    private const val KEY_ACCUMULATED_OFFLINE_MS = "accumulated_offline_ms"
    private const val KEY_LAST_SEEN_WALL_CLOCK_MS = "last_seen_wall_clock_ms"
    private const val KEY_LAST_SEEN_ELAPSED_MS = "last_seen_elapsed_ms"
    private const val KEY_SHOWN_DAY_2_WARNING = "shown_day_2_warning"
    private const val KEY_SHOWN_DAY_4_WARNING = "shown_day_4_warning"
    private const val KEY_SHOWN_DAY_7_PAUSED_ALERT = "shown_day_7_paused_alert"
    private const val KEY_IS_PAUSED_BY_FAILSAFE = "is_paused_by_failsafe"
    private const val KEY_PAUSED_DUE_TO_CLOCK_TAMPER = "is_paused_due_to_clock_tamper"
    private const val KEY_PAUSED_DUE_TO_DB_TAMPER = "is_paused_due_to_db_tamper"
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
    private const val CLOCK_ROLLBACK_TOLERANCE_MS = 5 * 60 * 1000L

    enum class PopupType {
        NONE,
        DAY_2_WARNING,
        DAY_4_WARNING,
        DAY_7_PAUSED,
        CLOCK_TAMPER_PAUSED,
        DB_TAMPER_PAUSED,
        OFFLINE_EXPIRED_PAUSED,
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

    @Volatile
    private var autoTimeOverrideForTesting: Boolean? = null

    private val _popupState = MutableStateFlow<FailsafePopup?>(null)
    val popupState: StateFlow<FailsafePopup?> = _popupState.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _isPausedDueToClockTamper = MutableStateFlow(false)
    val isPausedDueToClockTamper: StateFlow<Boolean> = _isPausedDueToClockTamper.asStateFlow()

    private val _offlineDaysState = MutableStateFlow(0)
    val offlineDaysState: StateFlow<Int> = _offlineDaysState.asStateFlow()

    private val _subscriptionExpirationMs = MutableStateFlow<Long?>(null)
    val subscriptionExpirationMs: StateFlow<Long?> = _subscriptionExpirationMs.asStateFlow()

    private val _subscriptionWillRenew = MutableStateFlow<Boolean?>(null)
    val subscriptionWillRenew: StateFlow<Boolean?> = _subscriptionWillRenew.asStateFlow()

    private val checkMutex = Mutex()
    private val prefsStateLock = Any()

    fun shouldDeferPassiveListenerLock(
        isOnline: Boolean,
        previouslyPremium: Boolean,
        hasActivePlayPurchase: Boolean
    ): Boolean {
        return isOnline && (previouslyPremium || hasActivePlayPurchase)
    }

    fun setAutomaticDateTimeForTesting(enabled: Boolean?) {
        if (!BuildConfig.DEBUG) return
        autoTimeOverrideForTesting = enabled
    }

    fun isAutomaticDateTimeEnabled(context: Context): Boolean {
        autoTimeOverrideForTesting?.let { return it }
        return try {
            android.provider.Settings.Global.getInt(
                context.contentResolver,
                android.provider.Settings.Global.AUTO_TIME,
                1
            ) == 1
        } catch (_: Exception) {
            true
        }
    }

    fun isPausedDueToClockTamper(context: Context): Boolean {
        val prefs = getPrefs(context)
        val value = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false) &&
            prefs.getBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
        if (_isPausedDueToClockTamper.value != value) {
            _isPausedDueToClockTamper.value = value
        }
        return value
    }

    private fun getPrefs(context: Context): SharedPreferences {
        val appCtx = context.applicationContext ?: context
        appContextRef = appCtx
        return appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun readWillRenew(prefs: SharedPreferences): Boolean? {
        return if (prefs.contains(KEY_SUBSCRIPTION_WILL_RENEW)) {
            prefs.getBoolean(KEY_SUBSCRIPTION_WILL_RENEW, true)
        } else {
            null
        }
    }

    /**
     * Atomically writes failsafe state fields and updates the AndroidKeyStore HMAC signature.
     * Never promotes an unverified raw had_premium_before_pause flag into a signed state.
     */
    private fun applySignedEdit(
        context: Context,
        prefs: SharedPreferences,
        hadPremium: Boolean = hadPremiumBeforePause(context),
        isPaused: Boolean = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false),
        lastOnline: Long = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, 0L),
        lastCheck: Long = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, 0L),
        expirationMs: Long = prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L),
        willRenew: Boolean? = readWillRenew(prefs),
        offlineStartElapsedMs: Long = prefs.getLong(KEY_OFFLINE_START_ELAPSED_MS, -1L),
        accumulatedOfflineMs: Long = prefs.getLong(KEY_ACCUMULATED_OFFLINE_MS, 0L),
        lastSeenWallClockMs: Long = prefs.getLong(KEY_LAST_SEEN_WALL_CLOCK_MS, 0L),
        lastSeenElapsedMs: Long = prefs.getLong(KEY_LAST_SEEN_ELAPSED_MS, -1L),
        hasEverHadSub: Boolean = prefs.getBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, false),
        commitSync: Boolean = false,
        extraEdits: SharedPreferences.Editor.() -> Unit = {}
    ) = synchronized(prefsStateLock) {
        val editor = prefs.edit()
            .putBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, hadPremium)
            .putBoolean(KEY_IS_PAUSED_BY_FAILSAFE, isPaused)
            .putLong(KEY_LAST_ONLINE_TIMESTAMP, lastOnline)
            .putLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, lastCheck)
            .putLong(KEY_OFFLINE_START_ELAPSED_MS, offlineStartElapsedMs)
            .putLong(KEY_ACCUMULATED_OFFLINE_MS, accumulatedOfflineMs)
            .putLong(KEY_LAST_SEEN_WALL_CLOCK_MS, lastSeenWallClockMs)
            .putLong(KEY_LAST_SEEN_ELAPSED_MS, lastSeenElapsedMs)
            .putBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, hasEverHadSub)

        if (expirationMs > 0L) {
            editor.putLong(KEY_SUBSCRIPTION_EXPIRATION_MS, expirationMs)
        } else {
            editor.remove(KEY_SUBSCRIPTION_EXPIRATION_MS)
        }

        if (willRenew != null) {
            editor.putBoolean(KEY_SUBSCRIPTION_WILL_RENEW, willRenew)
        } else {
            editor.remove(KEY_SUBSCRIPTION_WILL_RENEW)
        }

        editor.extraEdits()

        val sig = FailsafeStateSigner.computeSignature(
            context = context,
            hadPremium = hadPremium,
            isPaused = isPaused,
            lastOnline = lastOnline,
            lastCheck = lastCheck,
            expirationMs = if (expirationMs > 0L) expirationMs else -1L,
            willRenew = willRenew,
            offlineStartElapsedMs = offlineStartElapsedMs,
            accumulatedOfflineMs = accumulatedOfflineMs,
            lastSeenWallClockMs = lastSeenWallClockMs,
            lastSeenElapsedMs = lastSeenElapsedMs,
            hasEverHadSub = hasEverHadSub
        )
        editor.putString(FailsafeStateSigner.KEY_STATE_SIGNATURE, sig)
        if (commitSync) {
            editor.commit()
        } else {
            editor.apply()
        }
        _subscriptionExpirationMs.value = if (expirationMs > 0L) expirationMs else null
        _subscriptionWillRenew.value = willRenew
    }

    fun hadPremiumBeforePause(context: Context): Boolean {
        val prefs = getPrefs(context)
        if (!prefs.getBoolean(KEY_HAD_PREMIUM_BEFORE_PAUSE, false)) return false
        if (!FailsafeStateSigner.isSignatureValid(context, prefs)) {
            Log.e("SubscriptionFailsafe", "Security check failed: subscription_failsafe_prefs integrity invalid. Forged premium status rejected.")
            return false
        }
        return true
    }

    fun reSignStateForTesting(context: Context) {
        if (!BuildConfig.DEBUG) return
        val prefs = getPrefs(context)
        val sig = FailsafeStateSigner.computeSignatureForPrefs(context, prefs)
        prefs.edit().putString(FailsafeStateSigner.KEY_STATE_SIGNATURE, sig).commit()
    }

    fun hasEverHadSubscription(context: Context): Boolean {
        val prefs = getPrefs(context)
        if (prefs.getBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, false)) {
            return true
        }
        val inferredFromExistingMetadata =
            hadPremiumBeforePause(context) ||
                prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L) > 0L
        if (inferredFromExistingMetadata) {
            applySignedEdit(
                context = context,
                prefs = prefs,
                hasEverHadSub = true
            ) {
                putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
            }
            return true
        }
        return false
    }

    fun markUserHasEverHadSubscription(context: Context) {
        val prefs = getPrefs(context)
        if (prefs.getBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, false) &&
            !prefs.getBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, true)
        ) {
            return
        }
        applySignedEdit(
            context = context,
            prefs = prefs,
            hasEverHadSub = true
        ) {
            putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
        }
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
        val resolved = if (exp > 0L) exp else null
        if (_subscriptionExpirationMs.value != resolved) {
            _subscriptionExpirationMs.value = resolved
        }
        return resolved
    }

    fun getSavedSubscriptionWillRenew(context: Context): Boolean? {
        val resolved = readWillRenew(getPrefs(context))
        if (_subscriptionWillRenew.value != resolved) {
            _subscriptionWillRenew.value = resolved
        }
        return resolved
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
        val currentExp = prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
        val currentWillRenew = readWillRenew(prefs)
        val currentHasEver = prefs.getBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, false)

        val newExp = if (expirationTimeMs != null && expirationTimeMs > 0L) expirationTimeMs else currentExp
        val newWillRenew = willRenew ?: currentWillRenew
        val shouldMarkEver = (expirationTimeMs != null && expirationTimeMs > 0L) || willRenew != null
        val newHasEver = currentHasEver || shouldMarkEver

        val changed = newExp != currentExp ||
            newWillRenew != currentWillRenew ||
            newHasEver != currentHasEver ||
            (shouldMarkEver && prefs.getBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, true))

        if (changed) {
            applySignedEdit(
                context = context,
                prefs = prefs,
                expirationMs = newExp,
                willRenew = newWillRenew,
                hasEverHadSub = newHasEver
            ) {
                if (shouldMarkEver) {
                    putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
                }
            }
        } else {
            _subscriptionExpirationMs.value = if (newExp > 0L) newExp else null
            _subscriptionWillRenew.value = newWillRenew
        }
    }

    /**
     * Computes a monotonic lower bound for current epoch time so backward device clock changes
     * cannot postpone expiration of a canceled subscription.
     */
    private fun effectiveNowMs(prefs: SharedPreferences, nowMs: Long = System.currentTimeMillis()): Long {
        val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, 0L)
        val accumulatedOffline = prefs.getLong(KEY_ACCUMULATED_OFFLINE_MS, 0L).coerceAtLeast(0L)
        val lastSeenWall = prefs.getLong(KEY_LAST_SEEN_WALL_CLOCK_MS, 0L)
        val lastSeenElapsed = prefs.getLong(KEY_LAST_SEEN_ELAPSED_MS, -1L)
        val currentElapsed = SystemClock.elapsedRealtime()
        val liveDelta = if (lastSeenElapsed >= 0L && currentElapsed >= lastSeenElapsed) {
            currentElapsed - lastSeenElapsed
        } else {
            0L
        }
        val monotonicEstimate = if (lastOnline > 0L) lastOnline + accumulatedOffline + liveDelta else 0L
        return maxOf(nowMs, lastSeenWall, monotonicEstimate)
    }

    fun isCanceledAndExpired(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = getPrefs(context)
        val willRenew = readWillRenew(prefs)
        val expMs = prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
        val effectiveNow = effectiveNowMs(prefs, nowMs)
        return willRenew == false && expMs in 1..effectiveNow
    }

    fun isPastKnownExpiration(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = getPrefs(context)
        val expMs = prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
        val effectiveNow = effectiveNowMs(prefs, nowMs)
        return expMs in 1..effectiveNow
    }

    fun shouldForceServerRefresh(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val prefs = getPrefs(context)
        val willRenew = readWillRenew(prefs)
        val expMs = prefs.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
        val effectiveNow = effectiveNowMs(prefs, nowMs)
        return willRenew == false ||
            (expMs in 1..effectiveNow) ||
            ((hadPremiumBeforePause(context) || willRenew != null) && expMs <= 0L)
    }

    fun isCanceledOrExpiredInPlayStore(context: Context): Boolean {
        val prefs = getPrefs(context)
        val willRenew = readWillRenew(prefs)
        return willRenew == false || isCanceledAndExpired(context)
    }

    fun hasActiveOrGraceEntitlement(
        context: Context,
        customerInfo: com.revenuecat.purchases.CustomerInfo,
        isOnline: Boolean,
        playStoreStatus: PlayStoreSubscriptionStatus? = null
    ): Boolean {
        if (AppIntegrityChecker.isAppTampered(context)) {
            Log.e("SubscriptionFailsafe", "App tampering detected! Disabling premium entitlement.")
            return false
        }
        if (customerInfo.entitlements.verification == VerificationResult.FAILED) {
            Log.e("SubscriptionFailsafe", "RevenueCat entitlement signature verification failed! Rejecting entitlement.")
            return false
        }
        if (!isOnline && (isPausedByOfflineFailsafe(context) || !hadPremiumBeforePause(context))) {
            return false
        }

        val now = System.currentTimeMillis()
        val effectiveNow = effectiveNowMs(getPrefs(context), now)
        val entitlement = customerInfo.entitlements[BillingManager.ENTITLEMENT_ID]
        val expTime = BillingManager.resolveExpirationTimeMs(customerInfo)
        val effectiveWillRenew = BillingManager.resolveWillRenew(customerInfo, playStoreStatus)
        if (hasCustomerEverSubscribed(customerInfo)) {
            markUserHasEverHadSubscription(context)
        }
        recordEntitlementMetadata(context, expTime, effectiveWillRenew)

        if (effectiveWillRenew == false && expTime != null && expTime <= effectiveNow) {
            return false
        }
        if (playStoreStatus != null && !playStoreStatus.hasActivePurchase && isOnline) {
            return false
        }
        // Always require RevenueCat server-validated entitlement rather than trusting client-side Play Billing alone
        if (entitlement?.isActive == true && (expTime == null || expTime > effectiveNow)) {
            return true
        }
        if (entitlement?.isActive == true && effectiveWillRenew == true && expTime != null && (effectiveNow - expTime) <= 3 * 60 * 1000L) {
            return true
        }
        if (isOnline && expTime != null && expTime <= effectiveNow) {
            return false
        }
        if (!isOnline && !isPausedByOfflineFailsafe(context) && !isPastKnownExpiration(context, now)) {
            val hasEntitlementRecord = entitlement != null ||
                customerInfo.allPurchasedProductIds.any {
                    it == BillingManager.PRODUCT_ID || it.startsWith("${BillingManager.PRODUCT_ID}:")
                }
            if (hasEntitlementRecord && hadPremiumBeforePause(context)) {
                return true
            }
        }
        return false
    }

    /**
     * Computes offline elapsed time monotonically. System clock tampering while offline
     * (backward jump, forward jump faster than monotonic elapsedRealtime, or manual TIME_SET
     * with automatic date/time disabled) immediately pauses offline premium until the user
     * reconnects to the internet.
     */
    private fun computeOfflineDurationMs(
        context: Context,
        updateState: Boolean = true,
        isManualTimeSetEvent: Boolean = false
    ): Long {
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val currentElapsed = SystemClock.elapsedRealtime()
        val lastOnline = prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, now)
        val lastSeenWallClock = prefs.getLong(KEY_LAST_SEEN_WALL_CLOCK_MS, 0L)
        val lastSeenElapsed = prefs.getLong(KEY_LAST_SEEN_ELAPSED_MS, -1L)
        val savedOfflineStartElapsed = prefs.getLong(KEY_OFFLINE_START_ELAPSED_MS, -1L)
        val savedAccumulatedOffline = prefs.getLong(KEY_ACCUMULATED_OFFLINE_MS, 0L).coerceAtLeast(0L)
        val isOnline = NetworkMonitor.isCurrentlyOnline(context)

        val clockMovedBackward =
            (lastSeenWallClock > 0L && now < lastSeenWallClock - CLOCK_ROLLBACK_TOLERANCE_MS) ||
                (lastOnline > 0L && now < lastOnline - CLOCK_ROLLBACK_TOLERANCE_MS)

        // Advance accumulated monotonic offline time without ever decreasing it
        val deltaElapsed = if (!isOnline) {
            when {
                lastSeenElapsed < 0L -> 0L
                currentElapsed >= lastSeenElapsed -> (currentElapsed - lastSeenElapsed)
                else -> currentElapsed.coerceAtLeast(0L) // Device rebooted while offline
            }
        } else {
            0L
        }
        val clockJumpedForward =
            lastSeenWallClock > 0L &&
                lastSeenElapsed >= 0L &&
                currentElapsed >= lastSeenElapsed &&
                ((now - lastSeenWallClock) - (currentElapsed - lastSeenElapsed)) > CLOCK_ROLLBACK_TOLERANCE_MS
        val manualTimeChangeOffline = isManualTimeSetEvent && !isAutomaticDateTimeEnabled(context)
        val clockTampered = clockMovedBackward || clockJumpedForward || manualTimeChangeOffline

        val newAccumulatedOffline = (savedAccumulatedOffline + deltaElapsed).coerceAtLeast(savedAccumulatedOffline)
        val newOfflineStartElapsed = if (!isOnline) {
            if (savedOfflineStartElapsed < 0L) currentElapsed else savedOfflineStartElapsed
        } else {
            savedOfflineStartElapsed
        }

        val wallOfflineMs = (now - lastOnline).coerceAtLeast(0L)
        val monotonicSessionMs = if (!isOnline && newOfflineStartElapsed >= 0L && currentElapsed >= newOfflineStartElapsed) {
            (currentElapsed - newOfflineStartElapsed).coerceAtLeast(0L)
        } else {
            0L
        }
        val baseDurationMs = maxOf(wallOfflineMs, newAccumulatedOffline, monotonicSessionMs)

        // Never allow wall clock rollback to shrink lastSeenWallClock or clear pause state
        val newLastSeenWallClock = maxOf(lastSeenWallClock, now)
        val alreadyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        val alreadyPausedDueToTamper = alreadyPaused && prefs.getBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
        val hasValidPremium = hadPremiumBeforePause(context)
        val pauseDueToClockTamper = !isOnline && clockTampered && hasValidPremium
        val newPaused = alreadyPaused || pauseDueToClockTamper
        val newPausedDueToTamper = alreadyPausedDueToTamper || (!alreadyPaused && pauseDueToClockTamper)

        val effectiveDurationMs = if (newPaused) {
            maxOf(baseDurationMs, SEVEN_DAYS_MS)
        } else {
            baseDurationMs
        }

        if (updateState) {
            val shouldPersist =
                newLastSeenWallClock != lastSeenWallClock ||
                    currentElapsed != lastSeenElapsed ||
                    newAccumulatedOffline != savedAccumulatedOffline ||
                    newOfflineStartElapsed != savedOfflineStartElapsed ||
                    newPaused != alreadyPaused ||
                    newPausedDueToTamper != alreadyPausedDueToTamper

            if (shouldPersist) {
                applySignedEdit(
                    context = context,
                    prefs = prefs,
                    hadPremium = hasValidPremium,
                    isPaused = newPaused,
                    offlineStartElapsedMs = newOfflineStartElapsed,
                    accumulatedOfflineMs = newAccumulatedOffline,
                    lastSeenWallClockMs = newLastSeenWallClock,
                    lastSeenElapsedMs = currentElapsed
                ) {
                    putBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, newPausedDueToTamper)
                }
            }
            if (newPaused) {
                _isPaused.value = true
                if (newPausedDueToTamper) {
                    _isPausedDueToClockTamper.value = true
                }
            }
        }

        return effectiveDurationMs
    }

    fun handleBackgroundTimeOrDateChanged(context: Context, isManualTimeSetEvent: Boolean = false) {
        val appContext = context.applicationContext ?: context
        val prefs = getPrefs(appContext)
        val isOnline = NetworkMonitor.isCurrentlyOnline(appContext)

        if (AppIntegrityChecker.isAppTampered(appContext)) {
            disablePremiumInDbAsync(appContext)
            return
        }

        if (isCanceledAndExpired(appContext)) {
            val hadPremiumBefore = hadPremiumBeforePause(appContext)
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
            disablePremiumInDbAsync(appContext)
            return
        }

        if (isOnline) {
            // Do NOT reset offline timestamps until an actual billing verification succeeds
            return
        }

        val offlineDurationMs = computeOfflineDurationMs(
            context = appContext,
            updateState = true,
            isManualTimeSetEvent = isManualTimeSetEvent
        )
        _offlineDaysState.value = (offlineDurationMs / ONE_DAY_MS).toInt()

        // Never unpause or re-unlock premium offline. If paused or invalid, ensure DB is locked.
        if (isPausedByOfflineFailsafe(appContext) || offlineDurationMs >= SEVEN_DAYS_MS || !hadPremiumBeforePause(appContext)) {
            if (hadPremiumBeforePause(appContext) && !prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) {
                applySignedEdit(
                    context = appContext,
                    prefs = prefs,
                    hadPremium = true,
                    isPaused = true
                )
                _isPaused.value = true
            }
            disablePremiumInDbAsync(appContext)
        }
    }

    private fun disablePremiumInDbAsync(appContext: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val database = AppDatabase.getDatabase(appContext)
                val repository = QsoRepository(database.qsoDao(), database.logProfileDao(), database.appSettingsDao(), context = appContext)
                if (repository.getIsPremiumSync() == true) {
                    repository.setPremiumStatus(false)
                    database.invalidationTracker.refreshVersionsAsync()
                }
            } catch (_: Exception) {}
        }
    }

    fun init(context: Context) {
        val prefs = synchronized(prefsStateLock) {
            val p = getPrefs(context)
            val now = System.currentTimeMillis()
            val elapsed = SystemClock.elapsedRealtime()
            if (!p.contains(KEY_LAST_ONLINE_TIMESTAMP) || !p.contains(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP)) {
                val existingOnline = if (p.contains(KEY_LAST_ONLINE_TIMESTAMP)) p.getLong(KEY_LAST_ONLINE_TIMESTAMP, now) else now
                val existingCheck = if (p.contains(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP)) p.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, now) else now
                applySignedEdit(
                    context = context,
                    prefs = p,
                    lastOnline = existingOnline,
                    lastCheck = existingCheck,
                    lastSeenWallClockMs = maxOf(p.getLong(KEY_LAST_SEEN_WALL_CLOCK_MS, 0L), now),
                    lastSeenElapsedMs = elapsed
                )
            }
            val paused = p.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            _isPaused.value = paused
            _isPausedDueToClockTamper.value = paused && p.getBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
            val savedExp = p.getLong(KEY_SUBSCRIPTION_EXPIRATION_MS, -1L)
            _subscriptionExpirationMs.value = if (savedExp > 0L) savedExp else null
            _subscriptionWillRenew.value = readWillRenew(p)
            p
        }

        val paused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
        val isOnline = NetworkMonitor.isCurrentlyOnline(context)
        if (!isOnline) {
            val offlineDurationMs = computeOfflineDurationMs(context, updateState = true)
            _offlineDaysState.value = (offlineDurationMs / ONE_DAY_MS).toInt()
        } else if (!paused) {
            val offlineDurationMs = computeOfflineDurationMs(context, updateState = false)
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
                PopupType.DAY_7_PAUSED, PopupType.CLOCK_TAMPER_PAUSED, PopupType.DB_TAMPER_PAUSED, PopupType.OFFLINE_EXPIRED_PAUSED -> {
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
        // Only record offline entitlement if signature is already valid (never promote a forged state)
        if (!hadPremiumBeforePause(context)) return
        if (!prefs.getBoolean(KEY_HAS_EVER_HAD_SUBSCRIPTION, false)) {
            applySignedEdit(
                context = context,
                prefs = prefs,
                hadPremium = true,
                hasEverHadSub = true
            ) {
                putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
            }
        }
    }

    fun markUserHasActiveSubscription(context: Context, forceResetOfflineState: Boolean = false) {
        if (AppIntegrityChecker.isAppTampered(context)) return
        val isOnline = forceResetOfflineState || NetworkMonitor.isCurrentlyOnline(context)
        if (!isOnline) {
            recordActiveEntitlementSeenOffline(context)
            return
        }
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        applySignedEdit(
            context = context,
            prefs = prefs,
            hadPremium = true,
            isPaused = false,
            lastOnline = now,
            lastCheck = now,
            offlineStartElapsedMs = -1L,
            accumulatedOfflineMs = 0L,
            lastSeenWallClockMs = now,
            lastSeenElapsedMs = elapsed,
            hasEverHadSub = true
        ) {
            putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
            putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
            putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
            putBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
            putBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, false)
            putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
            putBoolean(KEY_PENDING_SUBSCRIPTION_ENDED_POPUP, false)
        }
        _isPaused.value = false
        _isPausedDueToClockTamper.value = false
        _offlineDaysState.value = 0
    }

    fun markUserHasNoActiveSubscription(context: Context, forceClear: Boolean = false) {
        if (!forceClear && !NetworkMonitor.isCurrentlyOnline(context) && !isCanceledAndExpired(context)) return
        val prefs = getPrefs(context)
        val hadSubEver = hasEverHadSubscription(context)
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        applySignedEdit(
            context = context,
            prefs = prefs,
            hadPremium = false,
            isPaused = false,
            lastOnline = now,
            lastCheck = now,
            expirationMs = -1L,
            willRenew = null,
            offlineStartElapsedMs = -1L,
            accumulatedOfflineMs = 0L,
            lastSeenWallClockMs = now,
            lastSeenElapsedMs = elapsed,
            hasEverHadSub = hadSubEver
        ) {
            putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
            putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
            putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
            putBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
            putBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, false)
            if (hadSubEver) {
                putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
            }
        }
        _isPaused.value = false
        _isPausedDueToClockTamper.value = false
        _offlineDaysState.value = 0
    }

    fun checkOfflineStatus(
        context: Context,
        isPremium: Boolean,
        onPause: () -> Unit,
        onUnlock: (() -> Unit)? = null
    ) {
        val prefs = getPrefs(context)

        if (AppIntegrityChecker.isAppTampered(context)) {
            if (isPremium) onPause()
            return
        }

        if (isCanceledAndExpired(context)) {
            val hadPremiumBefore = hadPremiumBeforePause(context)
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

        // Exact-timestamp (date + time) offline expiration check: if the current billing period's
        // saved expiration date & time has passed while offline, immediately lock Premium until
        // the user reconnects and renewal is verified with Google Play.
        if (isPastKnownExpiration(context)) {
            val hadPremiumBefore = hadPremiumBeforePause(context)
            val alreadyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            val shownExpiredPause = prefs.getBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
            if (!alreadyPaused || isPremium) {
                applySignedEdit(
                    context = context,
                    prefs = prefs,
                    hadPremium = hadPremiumBefore,
                    isPaused = true
                )
                _isPaused.value = true
                onPause()
            } else {
                _isPaused.value = true
            }
            if (hadPremiumBefore && !shownExpiredPause) {
                _popupState.value = FailsafePopup(
                    title = "Subscription Paused",
                    message = "Your current subscription billing period has ended while offline. Premium features have been locked until you reconnect to the internet so we can verify your subscription.",
                    isPausedAlert = true,
                    isReactivatedAlert = false,
                    popupType = PopupType.OFFLINE_EXPIRED_PAUSED
                )
            }
            return
        }

        if (prefs.getBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, false) || FailsafeStateSigner.isStateSignatureTampered(context, prefs)) {
            val alreadyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            val shownAlert = prefs.getBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
            if (!alreadyPaused || isPremium || !prefs.getBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, false)) {
                applySignedEdit(
                    context = context,
                    prefs = prefs,
                    hadPremium = false,
                    isPaused = true
                ) {
                    putBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, true)
                }
                _isPaused.value = true
                onPause()
            }
            if (!shownAlert) {
                _popupState.value = FailsafePopup(
                    title = "Subscription Paused",
                    message = "Unauthorized changes to the local database were detected. Premium features have been locked until you reconnect to the internet so we can verify your subscription.",
                    isPausedAlert = true,
                    isReactivatedAlert = false,
                    popupType = PopupType.DB_TAMPER_PAUSED
                )
            }
            return
        }

        val verifiedHadPremium = hadPremiumBeforePause(context)

        // Never promote an unverified Room DB isPremium=true into failsafe state.
        // If DB claims premium without a valid KeyStore-signed entitlement, immediately lock it.
        if (!verifiedHadPremium) {
            if (isPremium) {
                Log.w("SubscriptionFailsafe", "Offline DB isPremium=true has no valid signed entitlement; locking premium.")
                onPause()
            }
            return
        }

        val offlineDurationMs = computeOfflineDurationMs(context, updateState = true)
        val offlineDays = (offlineDurationMs / ONE_DAY_MS).toInt()
        _offlineDaysState.value = offlineDays

        val pausedNow = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false) || offlineDurationMs >= SEVEN_DAYS_MS

        when {
            pausedNow -> {
                val alreadyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                val pausedDueToClockTamper = prefs.getBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
                val shownDay7 = prefs.getBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
                if (!alreadyPaused || isPremium) {
                    applySignedEdit(
                        context = context,
                        prefs = prefs,
                        hadPremium = true,
                        isPaused = true
                    )
                    _isPaused.value = true
                    _isPausedDueToClockTamper.value = pausedDueToClockTamper
                    onPause()
                } else {
                    _isPaused.value = true
                    _isPausedDueToClockTamper.value = pausedDueToClockTamper
                }
                if (!shownDay7) {
                    if (pausedDueToClockTamper) {
                        _popupState.value = FailsafePopup(
                            title = "Subscription Paused",
                            message = "Your phone's date has been tampered with while offline, so your premium subscription will remain paused until you reconnect to the internet.\n\nOnce you reconnect to the internet, the app will verify your subscription and immediately reactivate your premium features.",
                            isPausedAlert = true,
                            isReactivatedAlert = false,
                            popupType = PopupType.CLOCK_TAMPER_PAUSED
                        )
                    } else {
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
        coroutineScope.launch(Dispatchers.IO) {
            if (AppIntegrityChecker.isAppTampered(context)) {
                withContext(Dispatchers.Main) {
                    onLock()
                }
                return@launch
            }
            if (!NetworkMonitor.isCurrentlyOnline(context)) {
                withContext(Dispatchers.Main) {
                    checkOfflineStatus(
                        context = context,
                        isPremium = isPremiumCurrent,
                        onPause = onLock,
                        onUnlock = onUnlock
                    )
                }
                return@launch
            }

            val prefs = getPrefs(context)

            checkMutex.withLock {
                try {
                    if (!NetworkMonitor.isCurrentlyOnline(context)) {
                        return@withLock
                    }

                    val wasPausedByFailsafe = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
                    val hadPremiumBefore = hadPremiumBeforePause(context)
                    val tempBillingManager = BillingManager(
                        context = context.applicationContext,
                        coroutineScope = this,
                        onPurchaseSuccess = {},
                        autoQueryPurchasesOnInit = false
                    )
                    val hasActiveSub = try {
                        var res = tempBillingManager.checkPurchasesAsync(
                            forceServerFetch = true,
                            allowCacheFallback = false
                        )
                        if (res == null && wasPausedByFailsafe && NetworkMonitor.isCurrentlyOnline(context)) {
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
                        val elapsed = SystemClock.elapsedRealtime()
                        if (hasActiveSub == true) {
                            val currentlyPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false) || wasPausedByFailsafe
                            applySignedEdit(
                                context = context,
                                prefs = prefs,
                                hadPremium = true,
                                isPaused = false,
                                lastOnline = checkTime,
                                lastCheck = checkTime,
                                offlineStartElapsedMs = -1L,
                                accumulatedOfflineMs = 0L,
                                lastSeenWallClockMs = checkTime,
                                lastSeenElapsedMs = elapsed,
                                hasEverHadSub = true
                            ) {
                                putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
                                putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                                putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                                putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
                                putBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
                                putBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, false)
                                putBoolean(KEY_PENDING_SUBSCRIPTION_ENDED_POPUP, false)
                            }
                            _isPaused.value = false
                            _isPausedDueToClockTamper.value = false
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
                            applySignedEdit(
                                context = context,
                                prefs = prefs,
                                hadPremium = false,
                                isPaused = false,
                                lastOnline = checkTime,
                                lastCheck = checkTime,
                                expirationMs = -1L,
                                willRenew = null,
                                offlineStartElapsedMs = -1L,
                                accumulatedOfflineMs = 0L,
                                lastSeenWallClockMs = checkTime,
                                lastSeenElapsedMs = elapsed,
                                hasEverHadSub = hadSubEver
                            ) {
                                putBoolean(KEY_SHOWN_DAY_2_WARNING, false)
                                putBoolean(KEY_SHOWN_DAY_4_WARNING, false)
                                putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
                                putBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
                                if (hadSubEver) {
                                    putBoolean(KEY_FREE_TRIAL_ELIGIBLE_CACHE, false)
                                }
                            }
                            _isPaused.value = false
                            _isPausedDueToClockTamper.value = false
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
                        } else {
                            // Server verification failed/blocked despite network reporting online:
                            // Do NOT reset offline timestamps; continue enforcing offline countdown.
                            checkOfflineStatus(
                                context = context,
                                isPremium = isPremiumCurrent,
                                onPause = onLock,
                                onUnlock = onUnlock
                            )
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
        val actuallyOnline = isOnline && NetworkMonitor.isCurrentlyOnline(context)
        if (actuallyOnline) {
            val prefs = getPrefs(context)
            val now = System.currentTimeMillis()
            val wasPaused = prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)
            val lastSubCheck = prefs.getLong(KEY_LAST_SUBSCRIPTION_CHECK_TIMESTAMP, 0L)
            val isWeeklyCheckDue = (lastSubCheck == 0L) || ((now - lastSubCheck) >= SEVEN_DAYS_MS)
            val hasUnverifiedOfflineTime = prefs.getLong(KEY_ACCUMULATED_OFFLINE_MS, 0L) > 0L ||
                (now - prefs.getLong(KEY_LAST_ONLINE_TIMESTAMP, now)) >= ONE_DAY_MS

            if (wasPaused || !isPremiumCurrent || isWeeklyCheckDue || hasUnverifiedOfflineTime || isPastKnownExpiration(context, now)) {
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
        if (!BuildConfig.DEBUG) return
        val prefs = getPrefs(context)
        val now = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val simulatedLastOnline = now - (days * ONE_DAY_MS) - 60_000L
        applySignedEdit(
            context = context,
            prefs = prefs,
            hadPremium = true,
            isPaused = false,
            lastOnline = simulatedLastOnline,
            lastCheck = now,
            offlineStartElapsedMs = -1L,
            accumulatedOfflineMs = 0L,
            lastSeenWallClockMs = now,
            lastSeenElapsedMs = elapsed,
            hasEverHadSub = true
        ) {
            putBoolean(KEY_SHOWN_DAY_2_WARNING, days > 2)
            putBoolean(KEY_SHOWN_DAY_4_WARNING, days > 4)
            putBoolean(KEY_SHOWN_DAY_7_PAUSED_ALERT, false)
            putBoolean(KEY_PAUSED_DUE_TO_CLOCK_TAMPER, false)
        }
        _isPaused.value = false
        _isPausedDueToClockTamper.value = false
        checkOfflineStatus(context = context, isPremium = true, onPause = onPause)
    }

    fun isPausedByOfflineFailsafe(context: Context): Boolean {
        val prefs = getPrefs(context)
        if (prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) return true
        if (prefs.getBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, false)) return true
        if (FailsafeStateSigner.isStateSignatureTampered(context, prefs)) return true
        if (isPastKnownExpiration(context)) return true
        val offlineDurationMs = computeOfflineDurationMs(context, updateState = false)
        return offlineDurationMs >= SEVEN_DAYS_MS
    }

    fun isPausedDueToDbTamper(context: Context): Boolean {
        val prefs = getPrefs(context)
        return prefs.getBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, false) ||
            FailsafeStateSigner.isStateSignatureTampered(context, prefs)
    }

    /**
     * Records a KeyStore-backed HMAC signature of security-sensitive fields in Room's app_settings
     * whenever the app itself legitimately writes to the database via QsoRepository.
     * Any direct external SQLite edit on a rooted device will mismatch this signature.
     */
    fun recordAuthorizedDatabaseSettings(context: Context, settings: com.example.data.AppSettings) {
        val prefs = getPrefs(context)
        val sig = FailsafeStateSigner.computeDbSettingsSignature(
            context = context,
            isPremium = settings.isPremium,
            currentLogProfileId = settings.currentLogProfileId,
            themeMode = settings.themeMode,
            primaryColor = settings.primaryColor,
            liquidGlassEnabled = settings.liquidGlassEnabled,
            qrzLogSyncEnabled = settings.qrzLogSyncEnabled
        )
        if (sig.isNotBlank()) {
            synchronized(prefsStateLock) {
                prefs.edit().putString(FailsafeStateSigner.KEY_DB_SETTINGS_SIGNATURE, sig).commit()
            }
        }
    }

    /**
     * Checks whether Room's app_settings row or failsafe preferences were modified externally
     * (e.g. via SQLite editor on a rooted Android device). Returns true if tampering was detected.
     */
    fun detectDatabaseTampering(
        context: Context,
        dbSettings: com.example.data.AppSettings?
    ): Boolean {
        val prefs = getPrefs(context)
        return synchronized(prefsStateLock) {
            if (FailsafeStateSigner.isStateSignatureTampered(context, prefs)) {
                Log.e("SubscriptionFailsafe", "Tampered failsafe preferences signature detected!")
                return@synchronized true
            }
            val settings = dbSettings ?: return@synchronized false
            val savedDbSig = prefs.getString(FailsafeStateSigner.KEY_DB_SETTINGS_SIGNATURE, null)
            if (savedDbSig.isNullOrBlank()) {
                // No baseline signature recorded yet (e.g. first launch after upgrade).
                // Only flag tamper if DB claims premium without a valid KeyStore-signed failsafe state.
                if (settings.isPremium && !hadPremiumBeforePause(context)) {
                    Log.e("SubscriptionFailsafe", "DB claims isPremium=true without signed entitlement!")
                    return@synchronized true
                }
                recordAuthorizedDatabaseSettings(context, settings)
                return@synchronized false
            }
            val valid = FailsafeStateSigner.isDbSettingsSignatureValid(
                context = context,
                prefs = prefs,
                isPremium = settings.isPremium,
                currentLogProfileId = settings.currentLogProfileId,
                themeMode = settings.themeMode,
                primaryColor = settings.primaryColor,
                liquidGlassEnabled = settings.liquidGlassEnabled,
                qrzLogSyncEnabled = settings.qrzLogSyncEnabled
            )
            if (!valid) {
                Log.e("SubscriptionFailsafe", "Room app_settings HMAC mismatch! External rooted DB modification detected.")
                return@synchronized true
            }
            false
        }
    }

    suspend fun verifyAndSyncDatabasePremiumState(
        context: Context,
        isOnline: Boolean,
        currentDbIsPremium: Boolean,
        onSetPremiumStatus: suspend (Boolean) -> Unit,
        subscriptionChecker: (suspend (Boolean) -> Boolean?)? = null,
        currentDbSettings: com.example.data.AppSettings? = null
    ): Boolean? {
        return checkMutex.withLock {
            try {
                if (AppIntegrityChecker.isAppTampered(context)) {
                    if (currentDbIsPremium) {
                        onSetPremiumStatus(false)
                    }
                    return@withLock false
                }

                val prefs = getPrefs(context)
                val dbTampered = currentDbSettings != null && detectDatabaseTampering(context, currentDbSettings)
                if (dbTampered && !isOnline) {
                    Log.e("SubscriptionFailsafe", "Database tampering detected while offline! Locking premium until online verification.")
                    applySignedEdit(
                        context = context,
                        prefs = prefs,
                        hadPremium = false,
                        isPaused = true,
                        commitSync = true
                    ) {
                        putBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, true)
                    }
                    _isPaused.value = true
                    onSetPremiumStatus(false)
                    _popupState.value = FailsafePopup(
                        title = "Subscription Paused",
                        message = "Unauthorized changes to the local database were detected. Premium features have been locked until you reconnect to the internet so we can verify your subscription.",
                        isPausedAlert = true,
                        isReactivatedAlert = false,
                        popupType = PopupType.DB_TAMPER_PAUSED
                    )
                    return@withLock false
                }

                val hadPremiumBefore = hadPremiumBeforePause(context)

                if (!isOnline) {
                    if (isCanceledAndExpired(context)) {
                        markUserHasNoActiveSubscription(context)
                        if (currentDbIsPremium) {
                            onSetPremiumStatus(false)
                        }
                        return@withLock false
                    }
                    if (isPastKnownExpiration(context)) {
                        withContext(Dispatchers.Main) {
                            checkOfflineStatus(
                                context = context,
                                isPremium = currentDbIsPremium,
                                onPause = {}
                            )
                        }
                        if (currentDbIsPremium) {
                            onSetPremiumStatus(false)
                        }
                        return@withLock false
                    }
                    if (!hadPremiumBefore) {
                        if (currentDbIsPremium) {
                            Log.w("SubscriptionFailsafe", "Offline DB isPremium=1 without valid signed state; resetting to 0")
                            onSetPremiumStatus(false)
                        }
                        return@withLock false
                    }
                    if (isPausedByOfflineFailsafe(context)) {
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
                }

                val hasActiveSub = if (subscriptionChecker != null) {
                    subscriptionChecker(isOnline)
                } else {
                    val scope = CoroutineScope(Dispatchers.IO)
                    val tempBillingManager = BillingManager(
                        context = context.applicationContext,
                        coroutineScope = scope,
                        onPurchaseSuccess = {},
                        autoQueryPurchasesOnInit = false
                    )
                    try {
                        tempBillingManager.checkPurchasesAsync(
                            forceServerFetch = isOnline,
                            allowCacheFallback = !isOnline
                        )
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
                        } else if (dbTampered) {
                            currentDbSettings?.let { recordAuthorizedDatabaseSettings(context, it) }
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
                } else if (dbTampered) {
                    Log.e("SubscriptionFailsafe", "Database tampering detected and online verification failed; locking premium.")
                    applySignedEdit(
                        context = context,
                        prefs = prefs,
                        hadPremium = false,
                        isPaused = true,
                        commitSync = true
                    ) {
                        putBoolean(KEY_PAUSED_DUE_TO_DB_TAMPER, true)
                    }
                    _isPaused.value = true
                    onSetPremiumStatus(false)
                    return@withLock false
                } else if (!isOnline && currentDbIsPremium && (!hadPremiumBefore || isPausedByOfflineFailsafe(context))) {
                    onSetPremiumStatus(false)
                    return@withLock false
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
            val isOnline = NetworkMonitor.isCurrentlyOnline(appContext)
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
                        onUnlock = null
                    )
                }
            } else if (prefs.getBoolean(KEY_IS_PAUSED_BY_FAILSAFE, false)) {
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
            }
        }

        // Keep BroadcastReceiver active across the Activity's entire lifetime (including while user
        // briefly visits Android Settings -> Date & time without closing the app)
        lifecycleOwner.lifecycleScope.launch(Dispatchers.Main) {
            val timeAndConnectivityReceiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val action = intent?.action
                    if (action == Intent.ACTION_TIME_CHANGED ||
                        action == Intent.ACTION_DATE_CHANGED ||
                        action == Intent.ACTION_TIMEZONE_CHANGED
                    ) {
                        handleBackgroundTimeOrDateChanged(
                            context = appContext,
                            isManualTimeSetEvent = (action == Intent.ACTION_TIME_CHANGED)
                        )
                    }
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
                    ContextCompat.RECEIVER_NOT_EXPORTED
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

        val externalDbEventFlag = java.util.concurrent.atomic.AtomicBoolean(false)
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
                        externalDbEventFlag.set(true)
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

                    val isOnline = NetworkMonitor.isCurrentlyOnline(appContext)
                    val (currentDbSettings, dbTamperedNow) = repository.withSettingsLock {
                        val raw = repository.getRawSettingsSync()
                        raw to (if (raw != null) detectDatabaseTampering(appContext, raw) else false)
                    }
                    if (currentDbSettings == null) return
                    val currentDbIsPremium = currentDbSettings.isPremium
                    val dbEvent = externalDbEventFlag.getAndSet(false)
                    val pausedNow = !isOnline && isPausedByOfflineFailsafe(appContext)
                    val now = System.currentTimeMillis()
                    val expiredNow = currentDbIsPremium && isPastKnownExpiration(appContext, now) && (now - lastExpirationCheckAttemptMs >= 5_000L)
                    val periodicVerifyDue = isOnline && currentDbIsPremium && (now - lastPeriodicOnlineVerifyMs >= 10_000L)
                    if (!forceCheck && !dbEvent && !dbTamperedNow && !expiredNow && !periodicVerifyDue && currentDbIsPremium == lastVerifiedDbIsPremium && !(pausedNow && currentDbIsPremium)) {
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
                        },
                        currentDbSettings = currentDbSettings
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
        if (!BuildConfig.DEBUG) return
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
