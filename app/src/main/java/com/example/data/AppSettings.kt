package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

const val DEFAULT_PRIMARY_COLOR: Long = 0xFF0050D1L // Default Blue (GeoPrimary)

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    val qrzUsername: String = "",
    val qrzPassword: String = "",
    val qrzApiKey: String = "",
    val qrzLogSyncEnabled: Boolean = false,
    val currentLogProfileId: Int = -1,
    val themeMode: Int = 1, // 0: System, 1: Light, 2: Dark
    val primaryColor: Long = DEFAULT_PRIMARY_COLOR,
    val defaultMode: String = "USB",
    val animationsEnabled: Boolean = true,
    val saveCurrentSession: Boolean = true,
    val hasAcceptedPrivacyPolicy: Boolean = false,
    val liquidGlassEnabled: Boolean = false
)

val AppSettings?.effectiveAnimationsEnabled: Boolean
    get() = this?.animationsEnabled != false

val AppSettings?.effectiveLiquidGlassEnabled: Boolean
    get() = this?.liquidGlassEnabled == true

val AppSettings?.effectivePrimaryColor: Long
    get() = this?.primaryColor ?: DEFAULT_PRIMARY_COLOR

val AppSettings?.effectiveIosDesignEnabled: Boolean
    get() = effectiveLiquidGlassEnabled
