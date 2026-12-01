package com.example

import android.app.Application
import android.util.Log
import com.example.security.SecureCredentialsStore
import kotlinx.coroutines.launch
import com.revenuecat.purchases.EntitlementVerificationMode
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration

class RadioLogApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            SecureCredentialsStore.init(this)
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                try {
                    SecureCredentialsStore.warmUp(this@RadioLogApp)
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            Log.e("RadioLogApp", "SecureCredentialsStore init failed: ${e.message}")
        }

        val isRobolectric = try {
            Class.forName("org.robolectric.Robolectric") != null
        } catch (_: Throwable) {
            false
        }

        if (!isRobolectric) {
            try {
                Purchases.logLevel = if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.WARN
                Purchases.configure(
                    PurchasesConfiguration.Builder(this, REVENUECAT_API_KEY)
                        .entitlementVerificationMode(EntitlementVerificationMode.INFORMATIONAL)
                        .build()
                )
            } catch (e: Exception) {
                Log.w("RadioLogApp", "RevenueCat configuration failed: ${e.message}")
            }
        }
    }

    companion object {
        const val REVENUECAT_API_KEY = "goog_vMuCsBNjTRkZqkgZtQTRVsqjkvr"
        const val ENTITLEMENT_PREMIUM = "premium"
    }
}