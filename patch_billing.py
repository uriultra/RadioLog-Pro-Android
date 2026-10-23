import re

with open('app/src/main/java/com/example/billing/BillingManager.kt', 'r') as f:
    content = f.read()

target = """    private fun startConnection() {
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
            }"""
replacement = """    private fun startConnection() {
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    Log.d("BillingManager", "Billing client ready")
                    _isBillingClientReady.value = true
                    queryProductDetails()
                    // Don't auto-query purchases so we don't automatically unlock without user interaction
                    // but we set it to true so UI can show
                    _hasQueriedPurchases.value = true
                } else {
                    Log.e("BillingManager", "Billing setup failed: ${billingResult.debugMessage}")
                    _hasQueriedPurchases.value = true
                }
            }"""
content = content.replace(target, replacement)


target2 = """    fun queryPurchases() {
        if (!billingClient.isReady) {
            Log.w("BillingManager", "queryPurchases: BillingClient is not ready")
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
                
        billingClient.queryPurchasesAsync(params) { billingResult, purchasesList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                _purchases.value = purchasesList
                _hasQueriedPurchases.value = true
                for (purchase in purchasesList) {
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        handlePurchase(purchase)
                    }
                }
            } else {
                Log.e("BillingManager", "Query purchases failed: ${billingResult.debugMessage}")
                _hasQueriedPurchases.value = true
            }
        }
    }"""
replacement2 = """    fun queryPurchases() {
        if (!billingClient.isReady) {
            Log.w("BillingManager", "queryPurchases: BillingClient is not ready")
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
                
        billingClient.queryPurchasesAsync(params) { billingResult, purchasesList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                _purchases.value = purchasesList
                _hasQueriedPurchases.value = true
                for (purchase in purchasesList) {
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        handlePurchase(purchase)
                    }
                }
            } else {
                Log.e("BillingManager", "Query purchases failed: ${billingResult.debugMessage}")
                _hasQueriedPurchases.value = true
            }
        }
    }

    suspend fun checkPurchasesAsync(): Boolean = kotlin.coroutines.suspendCoroutine { continuation ->
        if (!billingClient.isReady) {
            continuation.resume(false)
            return@suspendCoroutine
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchasesList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                _purchases.value = purchasesList
                val active = purchasesList.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                for (purchase in purchasesList) {
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        handlePurchase(purchase)
                    }
                }
                continuation.resume(active)
            } else {
                continuation.resume(false)
            }
        }
    }"""
content = content.replace(target2, replacement2)

with open('app/src/main/java/com/example/billing/BillingManager.kt', 'w') as f:
    f.write(content)
