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

class BillingManager(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val onPurchaseSuccess: () -> Unit,
    private val onSubscriptionExpired: () -> Unit = {}
) {

    private val _isSubscriptionActive = MutableStateFlow(false)
    val isSubscriptionActive: StateFlow<Boolean> = _isSubscriptionActive.asStateFlow()

    private val _isAutoRenewing = MutableStateFlow<Boolean?>(null)
    val isAutoRenewing: StateFlow<Boolean?> = _isAutoRenewing.asStateFlow()

    private val _expirationDate = MutableStateFlow<Long?>(null)
    val expirationDate: StateFlow<Long?> = _expirationDate.asStateFlow()

    private val _monthlyPrice = MutableStateFlow("$3.00")
    val monthlyPrice: StateFlow<String> = _monthlyPrice.asStateFlow()

    private val _yearlyPrice = MutableStateFlow("$24.90")
    val yearlyPrice: StateFlow<String> = _yearlyPrice.asStateFlow()

    private val _hasFreeTrial = MutableStateFlow(true)
    val hasFreeTrial: StateFlow<Boolean> = _hasFreeTrial.asStateFlow()

    private val _freeTrialDays = MutableStateFlow(7)
    val freeTrialDays: StateFlow<Int> = _freeTrialDays.asStateFlow()

    private val _hasQueriedPurchases = MutableStateFlow(true)
    val hasQueriedPurchases: StateFlow<Boolean> = _hasQueriedPurchases.asStateFlow()

    private val _isBillingClientReady = MutableStateFlow(false)
    val isBillingClientReady: StateFlow<Boolean> = _isBillingClientReady.asStateFlow()

    private var cachedOfferings: Offerings? = null

    companion object {
        const val PRODUCT_ID = "premium_version1"
        const val PLAN_MONTHLY = "monthly-plan"
        const val PLAN_YEARLY = "yearly-plan"
        const val ENTITLEMENT_ID = "premium"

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
    }

    init {
        ensureConfigured()
        if (Purchases.isConfigured) {
            _isBillingClientReady.value = true
            fetchOfferings()
            queryPurchases()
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
                Purchases.logLevel = LogLevel.DEBUG
                Purchases.configure(
                    PurchasesConfiguration.Builder(context.applicationContext, RadioLogApp.REVENUECAT_API_KEY)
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
                cachedOfferings = offerings
                val monthlyPkg = findPackage(offerings, isYearly = false)
                val annualPkg = findPackage(offerings, isYearly = true)

                monthlyPkg?.product?.price?.formatted?.let { _monthlyPrice.value = it }
                annualPkg?.product?.price?.formatted?.let { _yearlyPrice.value = it }

                val freeTrialOpt = annualPkg?.product?.subscriptionOptions?.freeTrial
                    ?: monthlyPkg?.product?.subscriptionOptions?.freeTrial
                    ?: annualPkg?.product?.subscriptionOptions?.find { opt -> opt.pricingPhases.any { it.price.amountMicros == 0L } }
                    ?: monthlyPkg?.product?.subscriptionOptions?.find { opt -> opt.pricingPhases.any { it.price.amountMicros == 0L } }

                if (freeTrialOpt != null) {
                    _hasFreeTrial.value = true
                    freeTrialOpt.freePhase?.billingPeriod?.let { period ->
                        val days = when (period.unit) {
                            com.revenuecat.purchases.models.Period.Unit.DAY -> period.value
                            com.revenuecat.purchases.models.Period.Unit.WEEK -> period.value * 7
                            com.revenuecat.purchases.models.Period.Unit.MONTH -> period.value * 30
                            else -> 7
                        }
                        if (days > 0) {
                            _freeTrialDays.value = days
                        }
                    }
                }
            }
        )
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

    fun queryPurchases(forceServerFetch: Boolean = false) {
        if (!Purchases.isConfigured) {
            _hasQueriedPurchases.value = true
            return
        }
        val shouldForceServer = forceServerFetch || SubscriptionFailsafeManager.shouldForceServerRefresh(context)
        val fetchPolicy = if (shouldForceServer) {
            Purchases.sharedInstance.invalidateCustomerInfoCache()
            CacheFetchPolicy.FETCH_CURRENT
        } else {
            CacheFetchPolicy.CACHED_OR_FETCHED
        }
        Purchases.sharedInstance.getCustomerInfoWith(
            fetchPolicy = fetchPolicy,
            onError = { error ->
                Log.w("BillingManager", "Error querying customer info: ${error.message}")
                _hasQueriedPurchases.value = true
            },
            onSuccess = { customerInfo ->
                _hasQueriedPurchases.value = true
                handleCustomerInfo(customerInfo)
            }
        )
    }

    suspend fun checkPurchasesAsync(
        forceServerFetch: Boolean = false,
        allowCacheFallback: Boolean = true
    ): Boolean? {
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

        if (!Purchases.isConfigured) {
            ensureConfigured()
        }
        if (!Purchases.isConfigured) {
            if (SubscriptionFailsafeManager.isCanceledAndExpired(context)) {
                SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context)
                withContext(Dispatchers.Main) {
                    onSubscriptionExpired()
                }
                return false
            }
            return null
        }

        val effectiveForceServer = allowCacheFallback &&
            (forceServerFetch || SubscriptionFailsafeManager.shouldForceServerRefresh(context))
        val fetchPolicy = if (effectiveForceServer) {
            Purchases.sharedInstance.invalidateCustomerInfoCache()
            CacheFetchPolicy.FETCH_CURRENT
        } else {
            CacheFetchPolicy.CACHED_OR_FETCHED
        }

        val result = withTimeoutOrNull(5000L) {
            suspendCancellableCoroutine { continuation ->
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
                        val onlineNow = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
                        val hasActive = SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(
                            context = context,
                            customerInfo = customerInfo,
                            isOnline = onlineNow
                        )
                        handleCustomerInfo(customerInfo)
                        if (!isCompleted && continuation.isActive) {
                            isCompleted = true
                            continuation.resume(hasActive)
                        }
                    }
                )
            }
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
                val freeTrialOption = packageToBuy.product.subscriptionOptions?.freeTrial
                    ?: packageToBuy.product.subscriptionOptions?.find { opt ->
                        opt.pricingPhases.any { it.price.amountMicros == 0L }
                    }

                val purchaseParams = if (freeTrialOption != null) {
                    PurchaseParams.Builder(activity, freeTrialOption).build()
                } else {
                    PurchaseParams.Builder(activity, packageToBuy).build()
                }

                Purchases.sharedInstance.purchaseWith(
                    purchaseParams,
                    onError = { error, userCancelled ->
                        if (userCancelled) {
                            Log.i("BillingManager", "User cancelled purchase flow")
                        } else if (error.code == PurchasesErrorCode.ProductAlreadyPurchasedError) {
                            Log.i("BillingManager", "Product already purchased, restoring subscription")
                            SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
                            restorePurchases { _ ->
                                coroutineScope.launch(Dispatchers.Main) {
                                    onPurchaseSuccess()
                                }
                            }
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
                        val hasActive = customerInfo.entitlements[ENTITLEMENT_ID]?.isActive == true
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
        }

        cachedOfferings?.let {
            if (it.current?.availablePackages?.isNotEmpty() == true) {
                launchWithOfferings(it)
                return
            }
        }

        Purchases.sharedInstance.getOfferingsWith(
            onError = { error ->
                Log.e("BillingManager", "Failed to fetch offerings during purchase: ${error.message}")
                coroutineScope.launch(Dispatchers.Main) {
                    android.widget.Toast.makeText(
                        context,
                        "Unable to load subscription options: ${error.message}",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onSuccess = { offerings ->
                cachedOfferings = offerings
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

        Purchases.sharedInstance.restorePurchasesWith(
            onError = { error ->
                Log.e("BillingManager", "Restore purchases failed: ${error.message}")
                onResult(false)
            },
            onSuccess = { customerInfo ->
                val onlineNow = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
                val hasActive = SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(
                    context = context,
                    customerInfo = customerInfo,
                    isOnline = onlineNow
                )
                handleCustomerInfo(customerInfo)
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

    private fun handleCustomerInfo(customerInfo: CustomerInfo) {
        val entitlement = customerInfo.entitlements[ENTITLEMENT_ID]
        val isOnline = com.example.util.NetworkMonitor.isCurrentlyOnline(context)
        val pausedOffline = !isOnline && SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context)
        val isActive = SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(
            context = context,
            customerInfo = customerInfo,
            isOnline = isOnline
        ) && !pausedOffline

        _isSubscriptionActive.value = isActive
        _isAutoRenewing.value = entitlement?.willRenew
        _expirationDate.value = entitlement?.expirationDate?.time

        if (isActive) {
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
        } else if (isOnline || SubscriptionFailsafeManager.isCanceledAndExpired(context)) {
            SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context)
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
