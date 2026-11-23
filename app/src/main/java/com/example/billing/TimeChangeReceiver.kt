package com.example.billing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context?.applicationContext ?: return
        val action = intent?.action ?: return
        if (
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            SubscriptionFailsafeManager.handleBackgroundTimeOrDateChanged(
                context = ctx,
                isManualTimeSetEvent = (action == Intent.ACTION_TIME_CHANGED)
            )
        }
    }
}
