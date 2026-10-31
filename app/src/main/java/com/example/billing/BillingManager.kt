package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.RadioLogApp
import com.revenuecat.purchases.*
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class BillingManager(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val onPurchaseSuccess: () -> Unit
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

    private val _hasQueriedPurchases = MutableStateFlow(false)
    val hasQueriedPurchases: StateFlow<Boolean> = _hasQueriedPurchases.asStateFlow()

    private val _isBillingClientReady = MutableStateFlow(false)
    val isBillingClientReady: StateFlow<Boolean> = _isBillingClientReady.asStateFlow()

    private val customerInfoListener = UpdatedCustomerInfoListener { customerInfo ->
        handleCustomerInfo(customerInfo)
    }

    companion object {
        const val PRODUCT_ID = "premium_version1"
        const val PLAN_MONTHLY = "monthly-plan"
        const val PLAN_YEARLY = "yearly-plan"
        const val ENTITLEMENT_ID = "premium"
    }

    init {
        ensureConfigured()
        if (Purchases.isConfigured) {
            _isBillingClientReady.value = true
            Purchases.sharedInstance.updatedCustomerInfoListener = customerInfoListener
            fetchOfferings()
            queryPurchases()
        } else {
            _hasQueriedPurchases.value = true
        }
    }

    private fun ensureConfigured() {
        if (!Purchases.isConfigured) {
            try {
                Purchases.logLevel = LogLevel.WARN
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
                val current = offerings.current
                val monthlyPkg = current?.monthly ?: current?.availablePackages?.find {
                    it.packageType == PackageType.MONTHLY || it.identifier.contains("monthly", ignoreCase = true)
                }
                val annualPkg = current?.annual ?: current?.availablePackages?.find {
                    it.packageType == PackageType.ANNUAL || it.identifier.contains("annual", ignoreCase = true) || it.identifier.contains("yearly", ignoreCase = true)
                }

                monthlyPkg?.product?.price?.formatted?.let { _monthlyPrice.value = it }
                annualPkg?.product?.price?.formatted?.let { _yearlyPrice.value = it }
            }
        )
    }

    fun queryPurchases() {
        if (!Purchases.isConfigured) {
            _hasQueriedPurchases.value = true
            return
        }
        Purchases.sharedInstance.getCustomerInfoWith(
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

    suspend fun checkPurchasesAsync(): Boolean? = suspendCoroutine { continuation ->
        if (!Purchases.isConfigured) {
            ensureConfigured()
        }
        if (!Purchases.isConfigured) {
            continuation.resume(null)
            return@suspendCoroutine
        }

        Purchases.sharedInstance.getCustomerInfoWith(
            onError = { error ->
                Log.w("BillingManager", "checkPurchasesAsync error: ${error.message}")
                _hasQueriedPurchases.value = true
                continuation.resume(null)
            },
            onSuccess = { customerInfo ->
                _hasQueriedPurchases.value = true
                val hasActive = customerInfo.entitlements[ENTITLEMENT_ID]?.isActive == true
                handleCustomerInfo(customerInfo)
                continuation.resume(hasActive)
            }
        )
    }

    fun launchBillingFlow(activity: Activity, basePlanId: String) {
        if (!Purchases.isConfigured) {
            Log.e("BillingManager", "launchBillingFlow: RevenueCat is not configured")
            return
        }

        Purchases.sharedInstance.getOfferingsWith(
            onError = { error ->
                Log.e("BillingManager", "Failed to fetch offerings during purchase: ${error.message}")
            },
            onSuccess = { offerings ->
                val current = offerings.current
                val packageToBuy = if (basePlanId == PLAN_YEARLY) {
                    current?.annual ?: current?.availablePackages?.find {
                        it.packageType == PackageType.ANNUAL || it.identifier.contains("annual", ignoreCase = true) || it.identifier.contains("yearly", ignoreCase = true)
                    }
                } else {
                    current?.monthly ?: current?.availablePackages?.find {
                        it.packageType == PackageType.MONTHLY || it.identifier.contains("monthly", ignoreCase = true)
                    }
                } ?: current?.availablePackages?.firstOrNull()

                if (packageToBuy == null) {
                    Log.e("BillingManager", "No package found for basePlanId $basePlanId")
                    return@getOfferingsWith
                }

                Purchases.sharedInstance.purchaseWith(
                    PurchaseParams.Builder(activity, packageToBuy).build(),
                    onError = { error, userCancelled ->
                        if (userCancelled) {
                            Log.i("BillingManager", "User cancelled purchase flow")
                        } else {
                            Log.e("BillingManager", "Purchase failed: ${error.message}")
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
        )
    }

    fun restorePurchases(onResult: (Boolean) -> Unit) {
        if (!Purchases.isConfigured) {
            onResult(false)
            return
        }

        Purchases.sharedInstance.restorePurchasesWith(
            onError = { error ->
                Log.e("BillingManager", "Restore purchases failed: ${error.message}")
                onResult(false)
            },
            onSuccess = { customerInfo ->
                val hasActive = customerInfo.entitlements[ENTITLEMENT_ID]?.isActive == true
                handleCustomerInfo(customerInfo)
                if (hasActive) {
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
        val isActive = entitlement?.isActive == true
        _isSubscriptionActive.value = isActive
        _isAutoRenewing.value = entitlement?.willRenew
        _expirationDate.value = entitlement?.expirationDate?.time

        if (isActive) {
            SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            coroutineScope.launch {
                withContext(Dispatchers.Main) {
                    onPurchaseSuccess()
                }
            }
        }
    }

    fun endConnection() {
        // Purchases is managed globally as a singleton by RevenueCat
    }
}
