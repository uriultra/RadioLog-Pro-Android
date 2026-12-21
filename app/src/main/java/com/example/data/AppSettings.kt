package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    val qrzUsername: String = "",
    val qrzPassword: String = "",
    val qrzApiKey: String = "",
    val qrzLogSyncEnabled: Boolean = false,
    val currentLogProfileId: Int = -1,
    val themeMode: Int = 1, // 0: System, 1: Light, 2: Dark
    val primaryColor: Long = 0xFF0050D1, // Default GeoPrimary
    val defaultMode: String = "USB",
    val animationsEnabled: Boolean = true,
    val saveCurrentSession: Boolean = true,
    val isPremium: Boolean = false,
    val hasAcceptedPrivacyPolicy: Boolean = false,
    val liquidGlassEnabled: Boolean = true
)

/**
 * Temporary testing override: keeps Liquid Glass active even when the user does not have
 * an active Premium subscription (Display & Style remains locked behind Premium).
 * Set to false to permanently restrict Liquid Glass to Premium users only.
 */
const val LIQUID_GLASS_TESTING_OVERRIDE: Boolean = true

val AppSettings?.effectiveAnimationsEnabled: Boolean
    get() = if (this?.isPremium == true) animationsEnabled else true

val AppSettings?.effectiveLiquidGlassEnabled: Boolean
    get() = if (this?.isPremium == true) liquidGlassEnabled else LIQUID_GLASS_TESTING_OVERRIDE

val AppSettings?.effectiveIosDesignEnabled: Boolean
    get() = effectiveLiquidGlassEnabled
