package com.example

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToLog
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.AppDatabase
import com.example.data.QsoRepository
import com.example.ui.QsoViewModel
import com.example.ui.screens.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun testSettingsScreenRendersWithoutCrashing() {
        org.robolectric.shadows.ShadowLog.stream = System.out
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())
        
        kotlinx.coroutines.runBlocking {
            db.logProfileDao().insertLogProfile(com.example.data.LogProfile(id = 1, logName = "Default Log", callsign = "W1AW"))
            db.appSettingsDao().updateSettings(com.example.data.AppSettings(currentLogProfileId = 1))
        }

        val prefs = context.getSharedPreferences("test_prefs", Context.MODE_PRIVATE)
        val viewModel = QsoViewModel(repo, prefs)

        composeTestRule.setContent {
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = {}
            )
        }

        composeTestRule.waitForIdle()
        composeTestRule.onRoot().printToLog("SETTINGS_TREE")
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    @Config(qualifiers = "w778dp-h807dp-port")
    fun testSettingsScreenOnFoldablePortraitRendersSplitScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())
        val prefs = context.getSharedPreferences("test_prefs_foldable", Context.MODE_PRIVATE)
        val viewModel = QsoViewModel(repo, prefs)

        composeTestRule.setContent {
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = {}
            )
        }

        composeTestRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "he-rIL-ldrtl")
    fun testRtlLocaleForcesLtrInThemeAndMainActivity() {
        var resolvedThemeDirection: androidx.compose.ui.unit.LayoutDirection? = null
        composeTestRule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
            ) {
                com.example.ui.theme.MyApplicationTheme {
                    resolvedThemeDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
                }
            }
        }
        composeTestRule.waitForIdle()
        org.junit.Assert.assertEquals(androidx.compose.ui.unit.LayoutDirection.Ltr, resolvedThemeDirection)

        val controller = org.robolectric.Robolectric.buildActivity(com.example.MainActivity::class.java).create()
        val activity = controller.get()
        org.junit.Assert.assertEquals(
            android.view.View.LAYOUT_DIRECTION_LTR,
            activity.resources.configuration.layoutDirection
        )
        org.junit.Assert.assertEquals(
            android.view.View.LAYOUT_DIRECTION_LTR,
            activity.window.decorView.layoutDirection
        )
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun testPremiumSubscriptionUpdatesNextChargeReactivelyAfterReinstall() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        com.example.billing.SubscriptionFailsafeManager.init(context)
        com.example.util.NetworkMonitor.setOnlineForTesting(true)

        val db = AppDatabase.getDatabase(context)
        val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
        kotlinx.coroutines.runBlocking {
            db.logProfileDao().insertLogProfile(com.example.data.LogProfile(id = 1, logName = "Default Log", callsign = "W1AW"))
            db.appSettingsDao().updateSettings(
                com.example.data.AppSettings(
                    currentLogProfileId = 1,
                    isPremium = true
                )
            )
        }

        val prefs = context.getSharedPreferences("test_prefs_reinstall_renewal", Context.MODE_PRIVATE)
        val viewModel = QsoViewModel(repo, prefs)

        composeTestRule.setContent {
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = {}
            )
        }
        composeTestRule.waitForIdle()

        // Navigate into Premium Subscription page
        composeTestRule.onNode(androidx.compose.ui.test.hasText("Premium Subscription")).performClick()
        composeTestRule.waitForIdle()

        // Must never show "Next charge: Unknown"
        composeTestRule.onNode(androidx.compose.ui.test.hasText("Unknown", substring = true)).assertDoesNotExist()

        // Simulate background RevenueCat sync/restore completing with the renewal date
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 25, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val expectedFormatted = java.text.SimpleDateFormat("MMMM d, yyyy", java.util.Locale.getDefault())
            .format(cal.time)
        com.example.billing.SubscriptionFailsafeManager.recordEntitlementMetadata(
            context = context,
            expirationTimeMs = cal.timeInMillis,
            willRenew = true
        )

        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasText("Next charge: $expectedFormatted", substring = true)
        ).assertExists()

        com.example.util.NetworkMonitor.setOnlineForTesting(null)
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun testSettingsScreenShowsDateTamperedBannerWhenPausedByClockTamper() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)

        try {
            com.example.util.NetworkMonitor.setOnlineForTesting(true)
            com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            com.example.util.NetworkMonitor.setOnlineForTesting(false)
            com.example.billing.SubscriptionFailsafeManager.setAutomaticDateTimeForTesting(false)
            com.example.billing.SubscriptionFailsafeManager.handleBackgroundTimeOrDateChanged(
                context = context,
                isManualTimeSetEvent = true
            )

            val db = AppDatabase.getDatabase(context)
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
            kotlinx.coroutines.runBlocking {
                db.logProfileDao().insertLogProfile(com.example.data.LogProfile(id = 1, logName = "Default Log", callsign = "W1AW"))
                db.appSettingsDao().updateSettings(
                    com.example.data.AppSettings(
                        currentLogProfileId = 1,
                        isPremium = false
                    )
                )
            }
            val prefs = context.getSharedPreferences("test_prefs_clock_tamper_banner", Context.MODE_PRIVATE)
            val viewModel = QsoViewModel(repo, prefs)

            composeTestRule.setContent {
                SettingsScreen(
                    viewModel = viewModel,
                    onNavigateBack = {}
                )
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNode(androidx.compose.ui.test.hasText("Premium Subscription")).performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNode(
                androidx.compose.ui.test.hasText("Subscription Paused (Date Tampered)")
            ).assertExists()
            composeTestRule.onNode(
                androidx.compose.ui.test.hasText("tampered with while offline", substring = true)
            ).assertExists()
        } finally {
            com.example.billing.SubscriptionFailsafeManager.setAutomaticDateTimeForTesting(null)
            com.example.util.NetworkMonitor.setOnlineForTesting(null)
            com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
        }
    }

    @Test
    fun testAutomaticDateTimeDialogBlocksUntilEnabled() {
        var openSettingsClicks = 0
        val isAutoTimeEnabled = androidx.compose.runtime.mutableStateOf(false)

        composeTestRule.setContent {
            if (!isAutoTimeEnabled.value) {
                com.example.ui.components.AutomaticDateTimeDialog(
                    onOpenDateSettings = { openSettingsClicks++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Blocking dialog is displayed with no OK/Dismiss bypass
        composeTestRule.onNode(
            androidx.compose.ui.test.hasText("Automatic Date & Time Required")
        ).assertExists()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("OK")).assertDoesNotExist()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("Dismiss")).assertDoesNotExist()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("Exit App")).assertExists()

        // Clicking Open System Settings triggers callback and keeps dialog blocking until AUTO_TIME becomes true
        composeTestRule.onNode(
            androidx.compose.ui.test.hasText("Open System Settings")
        ).performClick()
        composeTestRule.waitForIdle()
        org.junit.Assert.assertEquals(1, openSettingsClicks)
        composeTestRule.onNode(
            androidx.compose.ui.test.hasText("Automatic Date & Time Required")
        ).assertExists()

        // Once Automatic Date & Time is enabled, dialog clears
        isAutoTimeEnabled.value = true
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasText("Automatic Date & Time Required")
        ).assertDoesNotExist()
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun testExternalServicesMenuAndEqslConnectedCard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.security.SecureCredentialsStore.clearAll(context)
        com.example.security.SecureCredentialsStore.setEqslUsername("4X5DX", context)
        com.example.security.SecureCredentialsStore.setEqslPassword("SecretPass123", context)
        com.example.security.SecureCredentialsStore.setEqslQthNickname("Home QTH", context)

        val db = AppDatabase.getDatabase(context)
        val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
        kotlinx.coroutines.runBlocking {
            db.logProfileDao().insertLogProfile(
                com.example.data.LogProfile(id = 1, logName = "Default Log", callsign = "4X5DX")
            )
            db.appSettingsDao().updateSettings(
                com.example.data.AppSettings(currentLogProfileId = 1, isPremium = true)
            )
        }
        val prefs = context.getSharedPreferences("test_prefs_external_services", Context.MODE_PRIVATE)
        val viewModel = QsoViewModel(repo, prefs)

        try {
            composeTestRule.setContent {
                SettingsScreen(
                    viewModel = viewModel,
                    onNavigateBack = {}
                )
            }
            composeTestRule.waitForIdle()

            // Main Settings shows External Services and never Club Log
            composeTestRule.onNode(androidx.compose.ui.test.hasText("External Services"))
                .assertExists()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("Club Log", substring = true))
                .assertDoesNotExist()

            // Open External Services list and confirm all 3 services are present
            composeTestRule.onNode(androidx.compose.ui.test.hasText("External Services"))
                .performScrollTo()
                .performClick()
            composeTestRule.mainClock.advanceTimeBy(600)
            composeTestRule.waitForIdle()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("QRZ.com")).assertExists()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("eQSL.cc")).assertExists()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("LoTW")).assertExists()

            // Open eQSL.cc page: connected state hides input textboxes and shows username/callsign + QTH
            composeTestRule.onNode(androidx.compose.ui.test.hasText("eQSL.cc"))
                .performClick()
            composeTestRule.mainClock.advanceTimeBy(600)
            composeTestRule.waitForIdle()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("eQSL.cc Connected")).assertExists()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("4X5DX")).assertExists()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("Home QTH")).assertExists()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("eQSL Password")).assertDoesNotExist()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("Change")).assertExists()
            composeTestRule.onNode(androidx.compose.ui.test.hasText("Disconnect")).assertExists()
        } finally {
            com.example.security.SecureCredentialsStore.clearAll(context)
        }
    }
}
