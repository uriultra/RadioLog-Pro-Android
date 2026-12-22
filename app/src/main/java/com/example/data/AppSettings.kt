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
    val isPremium: Boolean = false,
    val hasAcceptedPrivacyPolicy: Boolean = false,
    val liquidGlassEnabled: Boolean = false
)

val AppSettings?.effectiveAnimationsEnabled: Boolean
    get() = if (this?.isPremium == true) animationsEnabled else true

val AppSettings?.effectiveLiquidGlassEnabled: Boolean
    get() = if (this?.isPremium == true) liquidGlassEnabled else false

val AppSettings?.effectivePrimaryColor: Long
    get() = if (this?.isPremium == true) primaryColor else DEFAULT_PRIMARY_COLOR

val AppSettings?.effectiveIosDesignEnabled: Boolean
    get() = effectiveLiquidGlassEnabled
