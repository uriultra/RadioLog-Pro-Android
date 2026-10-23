import re

# 1. PremiumUpgradeDialog.kt
with open("app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt", "r") as f:
    content = f.read()

# Remove LaunchedEffect for hasQueriedPurchases
launched_effect_regex = r"    LaunchedEffect\(hasQueriedPurchases, purchases\) \{\s*if \(hasQueriedPurchases\) \{\s*val hasActive = purchases\.any \{ it\.purchaseState == com\.android\.billingclient\.api\.Purchase\.PurchaseState\.PURCHASED \}\s*if \(hasActive\) \{\s*onUpgradeSuccess\(\)\s*\}\s*\}\s*\}"
content = re.sub(launched_effect_regex, "", content, flags=re.MULTILINE)

with open("app/src/main/java/com/example/ui/components/PremiumUpgradeDialog.kt", "w") as f:
    f.write(content)


# 2. SettingsScreen.kt
with open("app/src/main/java/com/example/ui/screens/SettingsScreen.kt", "r") as f:
    content = f.read()

# Find the block where DisposableEffect creates BillingManager
old_disposable = """    DisposableEffect(lifecycleOwner) {
        val billingManager = com.example.billing.BillingManager(context, coroutineScope, onPurchaseSuccess = {})"""
new_disposable = """    val billingManager = remember { com.example.billing.BillingManager(context, coroutineScope, onPurchaseSuccess = {}) }
    DisposableEffect(lifecycleOwner) {"""

content = content.replace(old_disposable, new_disposable)

old_switch = """                                        Switch(
                                            checked = settings?.isPremium == true,
                                            onCheckedChange = { viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = it)) }
                                        )
                                    },
                                    modifier = Modifier.clickable { viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = !(settings?.isPremium == true))) },"""

new_switch = """                                        Switch(
                                            checked = settings?.isPremium == true,
                                            onCheckedChange = { isChecked -> 
                                                if (isChecked) {
                                                    billingManager.queryPurchases()
                                                    val activePurchase = billingManager.purchases.value.find { it.purchaseState == com.android.billingclient.api.Purchase.PurchaseState.PURCHASED }
                                                    if (activePurchase != null) {
                                                        viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = true))
                                                        android.widget.Toast.makeText(context, "Premium Restored!", android.widget.Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        android.widget.Toast.makeText(context, "No active subscription found on this Google account.", android.widget.Toast.LENGTH_LONG).show()
                                                        viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = false))
                                                    }
                                                } else {
                                                    viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = false))
                                                }
                                            }
                                        )
                                    },
                                    modifier = Modifier.clickable { 
                                        val isChecked = !(settings?.isPremium == true)
                                        if (isChecked) {
                                            billingManager.queryPurchases()
                                            val activePurchase = billingManager.purchases.value.find { it.purchaseState == com.android.billingclient.api.Purchase.PurchaseState.PURCHASED }
                                            if (activePurchase != null) {
                                                viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = true))
                                                android.widget.Toast.makeText(context, "Premium Restored!", android.widget.Toast.LENGTH_SHORT).show()
                                            } else {
                                                android.widget.Toast.makeText(context, "No active subscription found on this Google account.", android.widget.Toast.LENGTH_LONG).show()
                                                viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = false))
                                            }
                                        } else {
                                            viewModel.updateSettings((settings ?: com.example.data.AppSettings()).copy(isPremium = false))
                                        }
                                    },"""

content = content.replace(old_switch, new_switch)

with open("app/src/main/java/com/example/ui/screens/SettingsScreen.kt", "w") as f:
    f.write(content)
