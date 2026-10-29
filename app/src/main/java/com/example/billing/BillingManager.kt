package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.*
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
) : PurchasesUpdatedListener {

    private val billingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    private val _products = MutableStateFlow<List<ProductDetails>>(emptyList())
    val products: StateFlow<List<ProductDetails>> = _products.asStateFlow()

    private val _purchases = MutableStateFlow<List<Purchase>>(emptyList())
    val purchases: StateFlow<List<Purchase>> = _purchases.asStateFlow()
    
    private val _hasQueriedPurchases = MutableStateFlow(false)
    val hasQueriedPurchases: StateFlow<Boolean> = _hasQueriedPurchases.asStateFlow()

    private val _isBillingClientReady = MutableStateFlow(false)
    val isBillingClientReady: StateFlow<Boolean> = _isBillingClientReady.asStateFlow()

    companion object {
        const val PRODUCT_ID = "premium_version1"
        const val PLAN_MONTHLY = "monthly-plan"
        const val PLAN_YEARLY = "yearly-plan"
    }

    init {
        startConnection()
    }

    private fun startConnection() {
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    Log.d("BillingManager", "Billing client ready")
                    _isBillingClientReady.value = true
                    queryProductDetails()
                    queryPurchases()
                } else {
                    Log.e("BillingManager", "Billing setup failed: ${billingResult.debugMessage}")
                    _hasQueriedPurchases.value = true
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.d("BillingManager", "Billing client disconnected")
                _isBillingClientReady.value = false
                _hasQueriedPurchases.value = true
            }
        })
    }

    private fun queryProductDetails() {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, productDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                _products.value = productDetailsResult.productDetailsList ?: emptyList()
            } else {
                Log.e("BillingManager", "Query product details failed: ${billingResult.debugMessage}")
            }
        }
    }

    fun queryPurchases() {
        if (!billingClient.isReady) {
            Log.w("BillingManager", "queryPurchases: BillingClient is not ready")
            return
        }
        val subParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(subParams) { billingResult, purchasesList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                _purchases.value = purchasesList
                _hasQueriedPurchases.value = true
                for (purchase in purchasesList) {
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        handlePurchase(purchase)
                    }
                }
            } else {
                Log.e("BillingManager", "Query SUBS purchases failed: ${billingResult.debugMessage}")
                _hasQueriedPurchases.value = true
            }

            // Also query INAPP purchases in case it was purchased as an in-app product
            val inAppParams = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
            billingClient.queryPurchasesAsync(inAppParams) { inAppResult, inAppList ->
                if (inAppResult.responseCode == BillingClient.BillingResponseCode.OK && inAppList.isNotEmpty()) {
                    _purchases.value = (_purchases.value + inAppList).distinctBy { it.purchaseToken }
                    for (purchase in inAppList) {
                        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                            handlePurchase(purchase)
                        }
                    }
                }
            }
        }
    }

    suspend fun checkPurchasesAsync(): Boolean? {
        if (!billingClient.isReady) {
            var waitCount = 0
            while (!billingClient.isReady && waitCount < 35) {
                kotlinx.coroutines.delay(100)
                waitCount++
            }
        }
        if (!billingClient.isReady) return null

        val subActive = queryPurchasesForType(BillingClient.ProductType.SUBS)
        if (subActive == true) return true

        val inAppActive = queryPurchasesForType(BillingClient.ProductType.INAPP)
        if (inAppActive == true) return true

        if (subActive == false || inAppActive == false) return false
        return null
    }

    private suspend fun queryPurchasesForType(productType: String): Boolean? = suspendCoroutine { continuation ->
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(productType)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchasesList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                _hasQueriedPurchases.value = true
                val activePurchases = purchasesList.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                if (activePurchases.isNotEmpty()) {
                    _purchases.value = (_purchases.value + purchasesList).distinctBy { it.purchaseToken }
                    for (purchase in activePurchases) {
                        handlePurchase(purchase)
                    }
                    continuation.resume(true)
                } else {
                    continuation.resume(false)
                }
            } else {
                Log.w("BillingManager", "queryPurchasesForType $productType query error: ${billingResult.debugMessage}")
                continuation.resume(null)
            }
        }
    }

    fun launchBillingFlow(activity: Activity, basePlanId: String) {
        val productDetails = products.value.find { it.productId == PRODUCT_ID }
        if (productDetails == null) {
            Log.e("BillingManager", "Product details not found for $PRODUCT_ID")
            return
        }

        val offerDetails = productDetails.subscriptionOfferDetails?.find { it.basePlanId == basePlanId }
        val offerToken = offerDetails?.offerToken
        
        if (offerToken == null) {
            Log.e("BillingManager", "Offer token not found for base plan $basePlanId")
            return
        }

        val productDetailsParamsList = listOf(
            BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(productDetails)
                .setOfferToken(offerToken)
                .build()
        )

        val billingFlowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(productDetailsParamsList)
            .build()

        val billingResult = billingClient.launchBillingFlow(activity, billingFlowParams)
        if (billingResult.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            Log.i("BillingManager", "launchBillingFlow returned ITEM_ALREADY_OWNED. Unlocking premium immediately.")
            SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            queryPurchases()
            coroutineScope.launch {
                withContext(Dispatchers.Main) {
                    onPurchaseSuccess()
                }
            }
        } else if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.e("BillingManager", "Failed to launch billing flow: ${billingResult.debugMessage}")
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            _purchases.value = purchases
            for (purchase in purchases) {
                handlePurchase(purchase)
            }
        } else if (billingResult.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            Log.i("BillingManager", "onPurchasesUpdated ITEM_ALREADY_OWNED. Unlocking premium immediately.")
            SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            queryPurchases()
            coroutineScope.launch {
                withContext(Dispatchers.Main) {
                    onPurchaseSuccess()
                }
            }
        } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            Log.i("BillingManager", "User canceled purchase flow")
        } else {
            Log.e("BillingManager", "Purchase failed: ${billingResult.debugMessage}")
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
            SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            if (!purchase.isAcknowledged) {
                val acknowledgePurchaseParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(acknowledgePurchaseParams) { billingResult ->
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        coroutineScope.launch {
                            withContext(Dispatchers.Main) {
                                onPurchaseSuccess()
                            }
                        }
                    }
                }
            } else {
                coroutineScope.launch {
                    withContext(Dispatchers.Main) {
                        onPurchaseSuccess()
                    }
                }
            }
        }
    }
    
    fun endConnection() {
        billingClient.endConnection()
    }
}
