package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.RadioLogApp
import com.revenuecat.purchases.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class PlayStoreSubscriptionStatus(
    val hasActivePurchase: Boolean,
    val isAutoRenewing: Boolean?,
    val purchaseTimeMs: Long?,
    val purchaseToken: String? = null
)

class BillingManager(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val onPurchaseSuccess: () -> Unit,
    private val onSubscriptionExpired: () -> Unit = {},
    private val autoQueryPurchasesOnInit: Boolean = true
) {

    private val _isSubscriptionActive = MutableStateFlow(false)
    val isSubscriptionActive: StateFlow<Boolean> = _isSubscriptionActive.asStateFlow()

    private val _isAutoRenewing = MutableStateFlow(SubscriptionFailsafeManager.getSavedSubscriptionWillRenew(context))
    val isAutoRenewing: StateFlow<Boolean?> = _isAutoRenewing.asStateFlow()

    private val _expirationDate = MutableStateFlow(SubscriptionFailsafeManager.getSavedSubscriptionExpirationMs(context))
    val expirationDate: StateFlow<Long?> = _expirationDate.asStateFlow()

    private val _monthlyPrice = MutableStateFlow(cachedMonthlyPrice)
    val monthlyPrice: StateFlow<String> = _monthlyPrice.asStateFlow()

    private val _yearlyPrice = MutableStateFlow(cachedYearlyPrice)
    val yearlyPrice: StateFlow<String> = _yearlyPrice.asStateFlow()

    private val _hasFreeTrial = MutableStateFlow(SubscriptionFailsafeManager.isEligibleForFreeTrial(context))
    val hasFreeTrial: StateFlow<Boolean> = _hasFreeTrial.asStateFlow()

    private val _freeTrialDays = MutableStateFlow(7)
    val freeTrialDays: StateFlow<Int> = _freeTrialDays.asStateFlow()

    private val _hasQueriedPurchases = MutableStateFlow(true)
    val hasQueriedPurchases: StateFlow<Boolean> = _hasQueriedPurchases.asStateFlow()

    private val _isBillingClientReady = MutableStateFlow(false)
    val isBillingClientReady: StateFlow<Boolean> = _isBillingClientReady.asStateFlow()

    private var cachedOfferings: Offerings? = sharedCachedOfferings

    companion object {
        const val PRODUCT_ID = "premium_version1"
        const val PLAN_MONTHLY = "monthly-plan"
        const val PLAN_YEARLY = "yearly-plan"
        const val ENTITLEMENT_ID = "premium"

        @Volatile
        private var cachedMonthlyPrice: String = "$3.00"

        @Volatile
        private var cachedYearlyPrice: String = "$24.90"

        @Volatile
        private var sharedCachedOfferings: Offerings? = null

        @Volatile
        private var lastSyncedPurchaseToken: String? = null

        fun resolveExpirationTimeMs(customerInfo: CustomerInfo): Long? {
            val activeEntitlementExp = customerInfo.entitlements.active[ENTITLEMENT_ID]?.expirationDate?.time
            if (activeEntitlementExp != null) return activeEntitlementExp

            val anyActiveEntitlementExp = customerInfo.entitlements.active.values
                .mapNotNull { it.expirationDate?.time }
                .maxOrNull()
            if (anyActiveEntitlementExp != null) return anyActiveEntitlementExp

            val activeProductSubExp = customerInfo.subscriptionsByProductIdentifier.entries
                .filter { (id, sub) -> sub.isActive && (id == PRODUCT_ID || id.startsWith("$PRODUCT_ID:")) }
                .mapNotNull { it.value.expiresDate?.time }
                .maxOrNull()
            if (activeProductSubExp != null) return activeProductSubExp

            val anyActiveSubExp = customerInfo.subscriptionsByProductIdentifier.values
                .filter { it.isActive }
                .mapNotNull { it.expiresDate?.time }
                .maxOrNull()
            if (anyActiveSubExp != null) return anyActiveSubExp

            val activeAllSubExp = customerInfo.activeSubscriptions
                .mapNotNull { customerInfo.allExpirationDatesByProduct[it]?.time }
                .maxOrNull()
            if (activeAllSubExp != null) return activeAllSubExp

            val matchingProductExp = customerInfo.allExpirationDatesByProduct.entries
                .filter { (id, _) -> id == PRODUCT_ID || id.startsWith("$PRODUCT_ID:") }
                .mapNotNull { it.value?.time }
                .maxOrNull()
            if (matchingProductExp != null) return matchingProductExp

            return customerInfo.entitlements[ENTITLEMENT_ID]?.expirationDate?.time
                ?: customerInfo.latestExpirationDate?.time
                ?: customerInfo.allExpirationDatesByProduct[PRODUCT_ID]?.time
        }

        internal fun selectRicherCustomerInfo(
            primary: CustomerInfo?,
            fallback: CustomerInfo?,
            playStoreStatus: PlayStoreSubscriptionStatus?
        ): CustomerInfo? {
            if (primary == null) return fallback
            if (fallback == null) return primary
            if (playStoreStatus?.hasActivePurchase == false) return primary

            val primaryActive = primary.entitlements.verification != VerificationResult.FAILED &&
                primary.entitlements[ENTITLEMENT_ID]?.isActive == true
            val primaryExp = resolveExpirationTimeMs(primary)
            if (primaryActive && primaryExp != null) return primary

            val fallbackActive = fallback.entitlements.verification != VerificationResult.FAILED &&
                fallback.entitlements[ENTITLEMENT_ID]?.isActive == true
            val fallbackExp = resolveExpirationTimeMs(fallback)

            if (fallbackActive && fallbackExp != null && (primaryActive || playStoreStatus?.hasActivePurchase == true)) {
                return fallback
            }
            if (primaryActive && primaryExp == null && fallbackExp != null) {
                return fallback
            }
            return primary
        }

        fun resolveWillRenew(
            customerInfo: CustomerInfo,
            playStoreStatus: PlayStoreSubscriptionStatus? = null
        ): Boolean? {
            if (playStoreStatus?.isAutoRenewing != null) return playStoreStatus.isAutoRenewing
            return customerInfo.entitlements.active[ENTITLEMENT_ID]?.willRenew
                ?: customerInfo.subscriptionsByProductIdentifier.entries
                    .firstOrNull { (id, sub) -> sub.isActive && (id == PRODUCT_ID || id.startsWith("$PRODUCT_ID:")) }
                    ?.value?.willRenew
                ?: customerInfo.subscriptionsByProductIdentifier.values.firstOrNull { it.isActive }?.willRenew
                ?: customerInfo.entitlements[ENTITLEMENT_ID]?.willRenew
        }

        fun openPlayStoreSubscriptions(context: Context) {
            val subscriptionUri = android.net.Uri.parse(
                "https://play.google.com/store/account/subscriptions?sku=$PRODUCT_ID&package=${context.packageName}"
            )
            val playStoreIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, subscriptionUri).apply {
                setPackage("com.android.vending")
                if (context !is Activity) {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            try {
                context.startActivity(playStoreIntent)
            } catch (_: Exception) {
                try {
                    val fallbackIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, subscriptionUri).apply {
                        if (context !is Activity) {
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    context.startActivity(fallbackIntent)
                } catch (_: Exception) {
                    android.widget.Toast.makeText(context, "Could not open Google Play Store.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }

        suspend fun queryPlayStoreSubscriptionStatus(context: Context): PlayStoreSubscriptionStatus? {
            val isRobolectric = try {
                Class.forName("org.robolectric.Robolectric") != null
            } catch (_: Throwable) {
                false
            }
            if (isRobolectric) return null

            val appContext = context.applicationContext ?: context
            var billingClient: com.android.billingclient.api.BillingClient? = null
            return try {
                withTimeoutOrNull(4000L) {
                    suspendCancellableCoroutine { continuation ->
                        var isCompleted = false
                        fun complete(status: PlayStoreSubscriptionStatus?) {
                            if (!isCompleted && continuation.isActive) {
                                isCompleted = true
                                continuation.resume(status)
                            }
                        }

                        val client = com.android.billingclient.api.BillingClient.newBuilder(appContext)
                            .setListener { _, _ -> }
                            .enablePendingPurchases(
                                com.android.billingclient.api.PendingPurchasesParams.newBuilder()
                                    .enableOneTimeProducts()
                                    .build()
                            )
                            .build()
                        billingClient = client

                        client.startConnection(object : com.android.billingclient.api.BillingClientStateListener {
                            override fun onBillingSetupFinished(billingResult: com.android.billingclient.api.BillingResult) {
                                if (billingResult.responseCode != com.android.billingclient.api.BillingClient.BillingResponseCode.OK) {
                                    complete(null)
                                    return
                                }
                                val params = com.android.billingclient.api.QueryPurchasesParams.newBuilder()
                                    .setProductType(com.android.billingclient.api.BillingClient.ProductType.SUBS)
                                    .build()
                                client.queryPurchasesAsync(params) { queryResult, purchases ->
                                    if (queryResult.responseCode == com.android.billingclient.api.BillingClient.BillingResponseCode.OK) {
                                        val activePurchase = purchases.firstOrNull { purchase ->
                                            purchase.purchaseState == com.android.billingclient.api.Purchase.PurchaseState.PURCHASED &&
                                                !purchase.isSuspended &&
                                                purchase.products.contains(PRODUCT_ID)
                                        }
                                        if (activePurchase != null) {
                                            SubscriptionFailsafeManager.markUserHasEverHadSubscription(appContext)
                                            complete(
                                                PlayStoreSubscriptionStatus(
                                                    hasActivePurchase = true,
                                                    isAutoRenewing = activePurchase.isAutoRenewing,
                                                    purchaseTimeMs = activePurchase.purchaseTime,
                                                    purchaseToken = activePurchase.purchaseToken
                                                )
                                            )
                                        } else {
                                            complete(
                                                PlayStoreSubscriptionStatus(
                                                    hasActivePurchase = false,
                                                    isAutoRenewing = null,
                                                    purchaseTimeMs = null
                                                )
                                            )
                                        }
                                    } else {
                                        complete(null)
                                    }
                                }
                            }

                            override fun onBillingServiceDisconnected() {
                                complete(null)
                            }
                        })
                    }
                }
            } catch (e: Exception) {
                Log.w("BillingManager", "queryPlayStoreSubscriptionStatus failed: ${e.message}")
                null
            } finally {
                try {
                    billingClient?.endConnection()
                } catch (_: Exception) {}
            }
        }
    }

    init {
        ensureConfigured()
        if (Purchases.isConfigured) {
            _isBillingClientReady.value = true
            fetchOfferings()
            if (autoQueryPurchasesOnInit) {
                queryPurchases()
            }
        }
    }

    private fun ensureConfigured() {
        if (!Purchases.isConfigured) {
            val isRobolectric = try {
                Class.forName("org.robolectric.Robolectric") != null
            } catch (_: Throwable) {
                false
            }
            if (isRobolectric) return
            try {
                Purchases.logLevel = if (com.example.BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.WARN
                Purchases.configure(
                    PurchasesConfiguration.Builder(context.applicationContext, RadioLogApp.REVENUECAT_API_KEY)
                        .entitlementVerificationMode(EntitlementVerificationMode.INFORMATIONAL)
                        .build()
                )
            } catch (e: Exception) {
                Log.w("BillingManager", "Failed to configure RevenueCat: ${e.message}")
            }
        }
    }

    private fun fetchOfferings() {
        if (!Purchases.isConfigured) return
        Purchases.sharedInstance.getOfferingsWith(
            onError = { error ->
                Log.w("BillingManager", "Failed to fetch offerings: ${error.message}")
            },
            onSuccess = { offerings ->
                updateOfferingsMetadata(offerings)
            }
        )
    }

    private fun updateOfferingsMetadata(offerings: Offerings) {
        cachedOfferings = offerings
        sharedCachedOfferings = offerings
        val monthlyPkg = findPackage(offerings, isYearly = false)
        val annualPkg = findPackage(offerings, isYearly = true)

        monthlyPkg?.product?.price?.formatted?.let {
            _monthlyPrice.value = it
            cachedMonthlyPrice = it
        }
        annualPkg?.product?.price?.formatted?.let {
            _yearlyPrice.value = it
            cachedYearlyPrice = it
        }

        val allPackages = buildList {
            if (annualPkg != null) add(annualPkg)
            if (monthlyPkg != null) add(monthlyPkg)
            offerings.all.values.forEach { off ->
                off.availablePackages.forEach { pkg ->
                    if (pkg !in this) add(pkg)
                }
            }
        }
        val freeTrialOpt = allPackages.firstNotNullOfOrNull { it.product.subscriptionOptions?.freeTrial }
            ?: allPackages.firstNotNullOfOrNull { pkg ->
                pkg.product.subscriptionOptions?.find { opt -> opt.pricingPhases.any { it.price.amountMicros == 0L } }
            }

        val hasEverSubscribed = SubscriptionFailsafeManager.hasEverHadSubscription(context)
        val isEligible = freeTrialOpt != null && !hasEverSubscribed
        SubscriptionFailsafeManager.setCachedFreeTrialEligibility(context, isEligible)

        if (isEligible) {
            _hasFreeTrial.value = true
            val period = freeTrialOpt?.freePhase?.billingPeriod
                ?: freeTrialOpt?.pricingPhases?.firstOrNull { it.price.amountMicros == 0L }?.billingPeriod
            if (period != null) {
                val days = when (period.unit) {
                    com.revenuecat.purchases.models.Period.Unit.DAY -> period.value
                    com.revenuecat.purchases.models.Period.Unit.WEEK -> period.value * 7
                    com.revenuecat.purchases.models.Period.Unit.MONTH -> period.value * 30
                    com.revenuecat.purchases.models.Period.Unit.YEAR -> period.value * 365
                    else -> 7
                }
                if (days > 0) {
                    _freeTrialDays.value = days
                }
            }
        } else {
            _hasFreeTrial.value = false
        }
    }

    private fun findPackage(offerings: Offerings, isYearly: Boolean): Package? {
        val specificOfferingId = if (isYearly) "yearly-free-trial-1week" else "monthly-free-trial-1week"
        val specificOffering = offerings[specificOfferingId]
        val current = offerings.current
        val candidateOfferings = listOfNotNull(specificOffering, current)

        for (offering in candidateOfferings) {
            val pkg = if (isYearly) {
                offering.annual ?: offering.availablePackages.find {
                    it.packageType == PackageType.ANNUAL ||
                            it.identifier.contains("annual", ignoreCase = true) ||
                            it.identifier.contains("yearly", ignoreCase = true)
                }
            } else {
                offering.monthly ?: offering.availablePackages.find {
                    it.packageType == PackageType.MONTHLY ||
                            it.identifier.contains("monthly", ignoreCase = true)
                }
            }
            if (pkg != null) return pkg
        }
        return candidateOfferings.firstNotNullOfOrNull { it.availablePackages.firstOrNull() }
    }

    private suspend fun syncPlayPurchasesWithServer(purchaseToken: String?): CustomerInfo? =
        withTimeoutOrNull(8000L) {
            suspendCancellableCoroutine { continuation ->
                var isCompleted = false
                Purchases.sharedInstance.syncPurchasesWith(
                    onError = { error ->
                        Log.w("BillingManager", "syncPurchasesWith error: ${error.message}")
                        if (!isCompleted && continuation.isActive) {
                            isCompleted = true
                            continuation.resume(null)
                        }
                    },
                    onSuccess = { syncedInfo ->
                        val hasCompleteActiveInfo = syncedInfo.entitlements.verification != VerificationResult.FAILED &&
                            syncedInfo.entitlements.active[ENTITLEMENT_ID] != null &&
                            resolveExpirationTimeMs(syncedInfo) != null
                        if (!purchaseToken.isNullOrBlank() && hasCompleteActiveInfo) {
                            lastSyncedPurchaseToken = purchaseToken
                        }
                        if (!isCompleted && continuation.isActive) {
                            isCompleted = true
                            continuation.resume(syncedInfo)
                        }
                    }
                )
            }
        }

    private suspend fun restorePlayPurchasesWithServer(purchaseToken: String?): CustomerInfo? =
        withTimeoutOrNull(8000L) {
            suspendCancellableCoroutine { continuation ->
                var isCompleted = false
                Purchases.sharedInstance.restorePurchasesWith(
                    onError = { error ->
                        Log.w("BillingManager", "restorePurchasesWith error: ${error.message}")
                        if (!isCompleted && continuation.isActive) {
                            isCompleted = true
                            continuation.resume(null)
                        }
                    },
                    onSuccess = { restoredInfo ->
                        val hasCompleteActiveInfo = restoredInfo.entitlements.verification != VerificationResult.FAILED &&
                            restoredInfo.entitlements.active[ENTITLEMENT_ID] != null &&
                            resolveExpirationTimeMs(restoredInfo) != null
                        if (!purchaseToken.isNullOrBlank() && hasCompleteActiveInfo) {
                            lastSyncedPurchaseToken = purchaseToken
                        }
                        if (!isCompleted && continuation.isActive) {
                            isCompleted = true
                            continuation.resume(restoredInfo)
                        }
                    }
                )
            }
        }

    fun queryPurchases(forceServerFetch: Boolean = false) {
        coroutineScope.launch {
            checkPurchasesAsync(forceServerFetch = forceServerFetch)
        }
    }

    suspend fun checkPurchasesAsync(
        forceServerFetch: Boolean = false,
        allowCacheFallback: Boolean = true
    ): Boolean? {
        if (SubscriptionFailsafeManager.hasEverHadSubscription(context)) {
            _hasFreeTrial.value = false
        }
        val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
        if (!isOnline && SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context)) {
            _hasQueriedPurchases.value = true
            _isSubscriptionActive.value = false
            return false
        }
        if (!isOnline && SubscriptionFailsafeManager.isCanceledAndExpired(context)) {
            _hasQueriedPurchases.value = true
            _isSubscriptionActive.value = false
            SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context)
            return false
        }

        val playStoreStatus = queryPlayStoreSubscriptionStatus(context)
        if (playStoreStatus != null) {
            if (!playStoreStatus.hasActivePurchase) {
                val onlineNow = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
                if (onlineNow || SubscriptionFailsafeManager.isCanceledOrExpiredInPlayStore(context)) {
                    if (Purchases.isConfigured && !SubscriptionFailsafeManager.hasEverHadSubscription(context)) {
                        Purchases.sharedInstance.getCustomerInfoWith(
                            fetchPolicy = CacheFetchPolicy.CACHED_OR_FETCHED,
                            onError = {},
                            onSuccess = { customerInfo ->
                                if (SubscriptionFailsafeManager.hasCustomerEverSubscribed(customerInfo)) {
                                    SubscriptionFailsafeManager.markUserHasEverHadSubscription(context)
                                    _hasFreeTrial.value = false
                                }
                            }
                        )
                    }
                    _hasQueriedPurchases.value = true
                    _isSubscriptionActive.value = false
                    _isAutoRenewing.value = false
                    _expirationDate.value = null
                    SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context, forceClear = true)
                    withContext(Dispatchers.Main) {
                        onSubscriptionExpired()
                    }
                    return false
                }
            } else {
                SubscriptionFailsafeManager.markUserHasEverHadSubscription(context)
                _hasFreeTrial.value = false
                _isAutoRenewing.value = playStoreStatus.isAutoRenewing
                SubscriptionFailsafeManager.recordEntitlementMetadata(
                    context = context,
                    expirationTimeMs = null,
                    willRenew = playStoreStatus.isAutoRenewing
                )
            }
        }

        if (!Purchases.isConfigured) {
            ensureConfigured()
        }
        if (!Purchases.isConfigured) {
            _hasQueriedPurchases.value = true
            if (SubscriptionFailsafeManager.isCanceledAndExpired(context)) {
                SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context)
                withContext(Dispatchers.Main) {
                    onSubscriptionExpired()
                }
                return false
            }
            return null
        }

        val savedExpMs = SubscriptionFailsafeManager.getSavedSubscriptionExpirationMs(context)
        val missingExpirationDate = playStoreStatus?.hasActivePurchase == true &&
            (savedExpMs == null || _expirationDate.value == null)
        val tokenChanged = playStoreStatus?.hasActivePurchase == true &&
            !playStoreStatus.purchaseToken.isNullOrBlank() &&
            playStoreStatus.purchaseToken != lastSyncedPurchaseToken
        val effectiveForceServer = forceServerFetch ||
            missingExpirationDate ||
            (allowCacheFallback && (tokenChanged || SubscriptionFailsafeManager.shouldForceServerRefresh(context)))
        var attemptedRestore = false
        var serverSyncedInfo = if (isOnline && effectiveForceServer && playStoreStatus?.hasActivePurchase == true) {
            syncPlayPurchasesWithServer(playStoreStatus.purchaseToken)
        } else {
            null
        }
        // On a fresh reinstall, RevenueCat creates a new anonymous App User ID and syncPurchases()
        // alone may return an unsynced/cached CustomerInfo without the transferred subscription or
        // its expiration date. Fall back to restorePurchases() when Google Play confirms an active
        // subscription so RevenueCat aliases/transfers the purchase and returns the renewal date.
        if (isOnline &&
            effectiveForceServer &&
            playStoreStatus?.hasActivePurchase == true &&
            (serverSyncedInfo == null ||
                !evaluateCustomerInfoHasActive(serverSyncedInfo, playStoreStatus) ||
                resolveExpirationTimeMs(serverSyncedInfo) == null)
        ) {
            attemptedRestore = true
            val restoredInfo = restorePlayPurchasesWithServer(playStoreStatus.purchaseToken)
            serverSyncedInfo = selectRicherCustomerInfo(restoredInfo, serverSyncedInfo, playStoreStatus)
        }
        val fetchPolicy = if (effectiveForceServer) {
            Purchases.sharedInstance.invalidateCustomerInfoCache()
            CacheFetchPolicy.FETCH_CURRENT
        } else {
            CacheFetchPolicy.CACHED_OR_FETCHED
        }

        val fetchedInfo = withTimeoutOrNull(6000L) {
            suspendCancellableCoroutine<CustomerInfo?> { continuation ->
                var isCompleted = false
                Purchases.sharedInstance.getCustomerInfoWith(
                    fetchPolicy = fetchPolicy,
                    onError = { error ->
                        Log.w("BillingManager", "checkPurchasesAsync error: ${error.message}")
                        _hasQueriedPurchases.value = true
                        if (!isCompleted && continuation.isActive) {
                            isCompleted = true
                            continuation.resume(null)
                        }
                    },
                    onSuccess = { customerInfo ->
                        _hasQueriedPurchases.value = true
                        if (!isCompleted && continuation.isActive) {
                            isCompleted = true
                            continuation.resume(customerInfo)
                        }
                    }
                )
            }
        }

        var chosenInfo = selectRicherCustomerInfo(fetchedInfo, serverSyncedInfo, playStoreStatus)
        if (isOnline &&
            playStoreStatus?.hasActivePurchase == true &&
            !attemptedRestore &&
            (chosenInfo == null ||
                !evaluateCustomerInfoHasActive(chosenInfo, playStoreStatus) ||
                resolveExpirationTimeMs(chosenInfo) == null)
        ) {
            val restoredInfo = restorePlayPurchasesWithServer(playStoreStatus.purchaseToken)
            chosenInfo = selectRicherCustomerInfo(restoredInfo, chosenInfo, playStoreStatus)
        }

        val result = if (chosenInfo != null) {
            val hasActive = evaluateCustomerInfoHasActive(chosenInfo, playStoreStatus)
            handleCustomerInfo(chosenInfo, playStoreStatus)
            hasActive
        } else {
            null
        }

        if (result == null && effectiveForceServer && allowCacheFallback) {
            return checkPurchasesAsync(forceServerFetch = false, allowCacheFallback = false)
        }
        if (result == null && SubscriptionFailsafeManager.isCanceledAndExpired(context)) {
            SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context)
            withContext(Dispatchers.Main) {
                onSubscriptionExpired()
            }
            return false
        }
        return result
    }

    private fun executePurchase(activity: Activity, packageToBuy: Package) {
        val eligibleForTrial = _hasFreeTrial.value && !SubscriptionFailsafeManager.hasEverHadSubscription(context)
        val freeTrialOption = if (eligibleForTrial) {
            packageToBuy.product.subscriptionOptions?.freeTrial
                ?: packageToBuy.product.subscriptionOptions?.find { opt ->
                    opt.pricingPhases.any { it.price.amountMicros == 0L }
                }
        } else {
            null
        }
        val basePlanOption = packageToBuy.product.subscriptionOptions?.basePlan
            ?: packageToBuy.product.subscriptionOptions?.find { opt ->
                opt.pricingPhases.none { it.price.amountMicros == 0L }
            }

        val purchaseParams = when {
            freeTrialOption != null -> PurchaseParams.Builder(activity, freeTrialOption).build()
            basePlanOption != null -> PurchaseParams.Builder(activity, basePlanOption).build()
            else -> PurchaseParams.Builder(activity, packageToBuy).build()
        }

        purchasePackageWithCallbacks(
            activity = activity,
            purchaseParams = purchaseParams,
            fallbackPackage = if (freeTrialOption != null) packageToBuy else null
        )
    }

    private fun purchasePackageWithCallbacks(
        activity: Activity,
        purchaseParams: PurchaseParams,
        fallbackPackage: Package?
    ) {
        Purchases.sharedInstance.purchaseWith(
            purchaseParams,
            onError = { error, userCancelled ->
                if (userCancelled) {
                    Log.i("BillingManager", "User cancelled purchase flow")
                } else if (error.code == PurchasesErrorCode.ProductAlreadyPurchasedError) {
                    Log.i("BillingManager", "Product already purchased, verifying and restoring subscription")
                    restorePurchases { restored ->
                        if (!restored) {
                            coroutineScope.launch(Dispatchers.Main) {
                                android.widget.Toast.makeText(
                                    context,
                                    "Could not verify existing subscription. Please check your Google Play account.",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                } else if (fallbackPackage != null) {
                    Log.w("BillingManager", "Trial option purchase failed (${error.message}), retrying base plan")
                    purchasePackageWithCallbacks(
                        activity = activity,
                        purchaseParams = PurchaseParams.Builder(activity, fallbackPackage).build(),
                        fallbackPackage = null
                    )
                } else {
                    Log.e("BillingManager", "Purchase failed: ${error.message}")
                    coroutineScope.launch(Dispatchers.Main) {
                        android.widget.Toast.makeText(
                            context,
                            "Purchase error: ${error.message}",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onSuccess = { _, customerInfo ->
                fetchOfferings()
                val hasActive = customerInfo.entitlements.verification != VerificationResult.FAILED &&
                    customerInfo.entitlements[ENTITLEMENT_ID]?.isActive == true
                if (hasActive) {
                    handleCustomerInfo(customerInfo)
                    coroutineScope.launch {
                        withContext(Dispatchers.Main) {
                            onPurchaseSuccess()
                        }
                    }
                }
            }
        )
    }

    fun launchBillingFlow(activity: Activity, basePlanId: String) {
        if (!Purchases.isConfigured) {
            Log.e("BillingManager", "launchBillingFlow: RevenueCat is not configured")
            return
        }

        val launchWithOfferings = { offerings: Offerings ->
            val packageToBuy = findPackage(offerings, isYearly = (basePlanId == PLAN_YEARLY))
                ?: offerings.current?.availablePackages?.firstOrNull()

            if (packageToBuy == null) {
                Log.e("BillingManager", "No package found for basePlanId $basePlanId")
                coroutineScope.launch(Dispatchers.Main) {
                    android.widget.Toast.makeText(
                        context,
                        "Subscription plan is currently unavailable. Please check your Google Play connection.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                executePurchase(activity, packageToBuy)
            }
        }

        Purchases.sharedInstance.getOfferingsWith(
            onError = { error ->
                Log.e("BillingManager", "Failed to fetch offerings during purchase: ${error.message}")
                val fallback = cachedOfferings
                if (fallback != null && (findPackage(fallback, isYearly = (basePlanId == PLAN_YEARLY)) != null ||
                        fallback.current?.availablePackages?.isNotEmpty() == true)
                ) {
                    launchWithOfferings(fallback)
                } else {
                    coroutineScope.launch(Dispatchers.Main) {
                        android.widget.Toast.makeText(
                            context,
                            "Unable to load subscription options: ${error.message}",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onSuccess = { offerings ->
                updateOfferingsMetadata(offerings)
                launchWithOfferings(offerings)
            }
        )
    }

    fun restorePurchases(onResult: (Boolean) -> Unit) {
        if (!Purchases.isConfigured) {
            onResult(false)
            return
        }
        val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
        if (!isOnline && SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context)) {
            onResult(false)
            return
        }

        coroutineScope.launch {
            val playStoreStatus = queryPlayStoreSubscriptionStatus(context)
            val onlineAtRestore = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
            if (playStoreStatus != null && !playStoreStatus.hasActivePurchase &&
                (onlineAtRestore || SubscriptionFailsafeManager.isCanceledOrExpiredInPlayStore(context))
            ) {
                _hasQueriedPurchases.value = true
                _isSubscriptionActive.value = false
                _isAutoRenewing.value = false
                _expirationDate.value = null
                SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context, forceClear = true)
                withContext(Dispatchers.Main) {
                    onSubscriptionExpired()
                    onResult(false)
                }
                return@launch
            }

            Purchases.sharedInstance.restorePurchasesWith(
                onError = { error ->
                    Log.e("BillingManager", "Restore purchases failed: ${error.message}")
                    onResult(false)
                },
                onSuccess = { customerInfo ->
                    val onlineNow = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
                    val playStoreExpired = playStoreStatus != null &&
                        !playStoreStatus.hasActivePurchase &&
                        (onlineNow || SubscriptionFailsafeManager.isCanceledOrExpiredInPlayStore(context))
                    val hasActive = !playStoreExpired && SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(
                        context = context,
                        customerInfo = customerInfo,
                        isOnline = onlineNow,
                        playStoreStatus = playStoreStatus
                    )
                    handleCustomerInfo(customerInfo, playStoreStatus)
                    if (hasActive && onlineNow && resolveExpirationTimeMs(customerInfo) == null) {
                        coroutineScope.launch {
                            checkPurchasesAsync(forceServerFetch = true)
                        }
                    }
                    if (hasActive && (onlineNow || !SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context))) {
                        coroutineScope.launch {
                            withContext(Dispatchers.Main) {
                                onPurchaseSuccess()
                            }
                        }
                    }
                    onResult(hasActive)
                }
            )
        }
    }

    private fun evaluateCustomerInfoHasActive(
        customerInfo: CustomerInfo,
        playStoreStatus: PlayStoreSubscriptionStatus?
    ): Boolean {
        val onlineNow = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
        val playStoreExpired = playStoreStatus != null &&
            !playStoreStatus.hasActivePurchase &&
            (onlineNow || SubscriptionFailsafeManager.isCanceledOrExpiredInPlayStore(context))
        return !playStoreExpired && SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(
            context = context,
            customerInfo = customerInfo,
            isOnline = onlineNow,
            playStoreStatus = playStoreStatus
        )
    }

    private fun handleCustomerInfo(
        customerInfo: CustomerInfo,
        playStoreStatus: PlayStoreSubscriptionStatus? = null
    ) {
        val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
        val pausedOffline = !isOnline && SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context)
        val playStoreExpired = playStoreStatus != null &&
            !playStoreStatus.hasActivePurchase &&
            (isOnline || SubscriptionFailsafeManager.isCanceledOrExpiredInPlayStore(context))
        val isActive = !playStoreExpired && SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(
            context = context,
            customerInfo = customerInfo,
            isOnline = isOnline,
            playStoreStatus = playStoreStatus
        ) && !pausedOffline

        val resolvedWillRenew = resolveWillRenew(customerInfo, playStoreStatus)
        val expTime = resolveExpirationTimeMs(customerInfo)
        val effectiveExpTime = expTime ?: if (isActive) {
            SubscriptionFailsafeManager.getSavedSubscriptionExpirationMs(context)
        } else {
            null
        }

        _isSubscriptionActive.value = isActive
        _isAutoRenewing.value = if (playStoreExpired) false else resolvedWillRenew
        _expirationDate.value = if (playStoreExpired) null else effectiveExpTime

        if (isActive || SubscriptionFailsafeManager.hasCustomerEverSubscribed(customerInfo)) {
            SubscriptionFailsafeManager.markUserHasEverHadSubscription(context)
            _hasFreeTrial.value = false
        }

        if (isActive) {
            if (effectiveExpTime != null || resolvedWillRenew != null) {
                SubscriptionFailsafeManager.recordEntitlementMetadata(context, effectiveExpTime, resolvedWillRenew)
            }
            if (isOnline) {
                SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            } else {
                SubscriptionFailsafeManager.recordActiveEntitlementSeenOffline(context)
            }
            coroutineScope.launch {
                withContext(Dispatchers.Main) {
                    onPurchaseSuccess()
                }
            }
        } else if (isOnline || playStoreExpired || SubscriptionFailsafeManager.isCanceledAndExpired(context)) {
            SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context, forceClear = playStoreExpired)
            coroutineScope.launch {
                withContext(Dispatchers.Main) {
                    onSubscriptionExpired()
                }
            }
        }
    }

    fun endConnection() {
        // Purchases is managed globally as a singleton by RevenueCat
    }
}
