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
    val hasAcceptedPrivacyPolicy: Boolean = false,
    val liquidGlassEnabled: Boolean = true
)

val AppSettings?.effectiveAnimationsEnabled: Boolean
    get() = this?.animationsEnabled != false

val AppSettings?.effectiveLiquidGlassEnabled: Boolean
    get() = this?.liquidGlassEnabled != false

val AppSettings?.effectiveIosDesignEnabled: Boolean
    get() = effectiveLiquidGlassEnabled
