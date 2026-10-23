import re

with open('app/src/main/java/com/example/billing/BillingManager.kt', 'r') as f:
    content = f.read()

func = """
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
    }

    fun launchBillingFlow"""

content = content.replace("    fun launchBillingFlow", func)

with open('app/src/main/java/com/example/billing/BillingManager.kt', 'w') as f:
    f.write(content)
