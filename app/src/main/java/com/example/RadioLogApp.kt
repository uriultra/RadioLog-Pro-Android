package com.example

import android.app.Application
import android.util.Log
import com.example.security.SecureCredentialsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RadioLogApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            SecureCredentialsStore.init(this)
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    SecureCredentialsStore.warmUp(this@RadioLogApp)
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            Log.e("RadioLogApp", "SecureCredentialsStore init failed: ${e.message}")
        }
    }
}
