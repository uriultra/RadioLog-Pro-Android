package com.example

import android.app.Application
import com.example.security.SecureCredentialsStore

class RadioLogApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SecureCredentialsStore.init(this)
    }
}
