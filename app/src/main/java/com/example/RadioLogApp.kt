package com.example

import android.app.Application
import android.util.Log
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration

class RadioLogApp : Application() {
    override fun onCreate() {
        super.onCreate()

        val isRobolectric = try {
            Class.forName("org.robolectric.Robolectric") != null
        } catch (_: Throwable) {
            false
        }

        if (!isRobolectric) {
            try {
                Purchases.logLevel = LogLevel.DEBUG
                Purchases.configure(
                    PurchasesConfiguration.Builder(this, REVENUECAT_API_KEY)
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

