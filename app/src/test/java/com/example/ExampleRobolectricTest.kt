package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("RadioLog Pro", appName)
  }

  @Test
  fun `test grid square formatting and validation`() {
    val helper = com.example.util.LocationHelper

    // Test formatting from various cases
    assertEquals("FN31pr", helper.formatGridSquare("fn31pr"))
    assertEquals("FN31pr", helper.formatGridSquare("FN31PR"))
    assertEquals("FN31pr", helper.formatGridSquare("FN31pr"))
    assertEquals("FN31", helper.formatGridSquare("fn31"))
    assertEquals("FN31", helper.formatGridSquare("FN31"))
    assertEquals("EM48ww", helper.formatGridSquare("em48WW"))
    assertEquals("FN31pr24", helper.formatGridSquare("fn31pr24"))
    assertEquals("FN31pr24", helper.formatGridSquare("FN31PR24"))

    // Test validity
    assertEquals(true, helper.isValidGridSquare("FN31"))
    assertEquals(true, helper.isValidGridSquare("FN31pr"))
    assertEquals(true, helper.isValidGridSquare("FN31pr24"))
    assertEquals(false, helper.isValidGridSquare("FN31PR"))
    assertEquals(false, helper.isValidGridSquare("fn31pr"))
    assertEquals(false, helper.isValidGridSquare("FN3"))
  }

  @Test
  fun `startup premium status listener never overwrites persisted app settings`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())
      val profileId = repo.insertLogProfile(
        com.example.data.LogProfile(logName = "Home", callsign = "4X5DX", gridSquare = "KM72jc")
      ).toInt()
      repo.insertSettings(
        com.example.data.AppSettings(
          currentLogProfileId = profileId,
          hasAcceptedPrivacyPolicy = true,
          qrzUsername = "4X5DX",
          themeMode = 2,
          isPremium = false
        )
      )

      suspend fun awaitSettings(
        timeoutMs: Long = 2000L,
        predicate: (com.example.data.AppSettings) -> Boolean
      ): com.example.data.AppSettings {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
          org.robolectric.shadows.ShadowLooper.idleMainLooper()
          val current = repo.getSettingsSync()
          if (current != null && predicate(current)) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            return current
          }
          kotlinx.coroutines.delay(20)
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        return repo.getSettingsSync()!!
      }

      val prefs = context.getSharedPreferences("startup_race_test", Context.MODE_PRIVATE)
      // Simulate cold app startup where RevenueCat listener fires immediately before StateFlow emits
      val viewModel = com.example.ui.QsoViewModel(repo, prefs, wasSetupCompleted = true)
      viewModel.unlockAllPremiumFeatures()

      val afterUnlock = awaitSettings { it.isPremium }
      assertEquals(profileId, afterUnlock.currentLogProfileId)
      assertEquals(true, afterUnlock.hasAcceptedPrivacyPolicy)
      assertEquals("4X5DX", afterUnlock.qrzUsername)
      // Unlocking Premium must keep lighting in Light mode (1) until the user explicitly changes it
      assertEquals(1, afterUnlock.themeMode)
      assertEquals(true, afterUnlock.isPremium)

      // Once already Premium, user-chosen Dark mode (2) must be preserved across subsequent startup unlock checks
      viewModel.updateThemeMode(2)
      assertEquals(2, awaitSettings { it.themeMode == 2 }.themeMode)

      viewModel.unlockAllPremiumFeatures()
      repeat(3) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        kotlinx.coroutines.delay(50)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
      }
      assertEquals(2, repo.getSettingsSync()!!.themeMode)

      // Simulate cold app startup for non-subscribed user (pauseSubscription firing immediately)
      val viewModel2 = com.example.ui.QsoViewModel(repo, prefs, wasSetupCompleted = true)
      viewModel2.pauseSubscription()

      val afterPause = awaitSettings { !it.isPremium }
      assertEquals(profileId, afterPause.currentLogProfileId)
      assertEquals(true, afterPause.hasAcceptedPrivacyPolicy)
      assertEquals("4X5DX", afterPause.qrzUsername)
      assertEquals(1, afterPause.themeMode)
      assertEquals(false, afterPause.isPremium)
    } finally {
      db.close()
    }
  }

  @Test
  fun `database premium monitor resets unauthorized 1 to 0 and restores authorized 0 to 1`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.billing.SubscriptionFailsafeManager.init(context)
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())
      val profileId = repo.insertLogProfile(
        com.example.data.LogProfile(logName = "Home", callsign = "4X5DX", gridSquare = "KM72jc")
      ).toInt()
      repo.insertSettings(
        com.example.data.AppSettings(
          currentLogProfileId = profileId,
          hasAcceptedPrivacyPolicy = true,
          isPremium = true // Tampered to 1
        )
      )

      // Case 1: User does NOT have an active subscription -> DB isPremium=1 must immediately reset to 0
      com.example.billing.SubscriptionFailsafeManager.verifyAndSyncDatabasePremiumState(
        context = context,
        isOnline = true,
        currentDbIsPremium = repo.getIsPremiumSync()!!,
        onSetPremiumStatus = { repo.setPremiumStatus(it) },
        subscriptionChecker = { false }
      )
      assertEquals(false, repo.getIsPremiumSync())
      assertEquals(profileId, repo.getSettingsSync()!!.currentLogProfileId)

      // Case 2: User DOES have an active subscription, DB tampered to 0 -> must immediately restore to 1
      com.example.billing.SubscriptionFailsafeManager.verifyAndSyncDatabasePremiumState(
        context = context,
        isOnline = true,
        currentDbIsPremium = repo.getIsPremiumSync()!!,
        onSetPremiumStatus = { repo.setPremiumStatus(it) },
        subscriptionChecker = { true }
      )
      assertEquals(true, repo.getIsPremiumSync())
      assertEquals(profileId, repo.getSettingsSync()!!.currentLogProfileId)
    } finally {
      db.close()
    }
  }

  @Test
  fun `offline failsafe warnings are not reset by cached offline entitlement checks and trigger at 2 4 and 7 days`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    com.example.billing.SubscriptionFailsafeManager.dismissPopup()

    try {
      // 1. User is online with an active subscription
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      val baseOnlineTime = prefs.getLong("last_online_timestamp", 0L)

      // 2. Device goes offline and 2 days elapse
      com.example.util.NetworkMonitor.setOnlineForTesting(false)
      val twoDaysAgo = System.currentTimeMillis() - (2 * 24 * 60 * 60 * 1000L) - 5_000L
      prefs.edit().putLong("last_online_timestamp", twoDaysAgo).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      // Simulate RevenueCat emitting cached offline CustomerInfo while offline
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      // Must NOT overwrite last_online_timestamp while offline!
      assertEquals(twoDaysAgo, prefs.getLong("last_online_timestamp", 0L))

      var paused = false
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = true,
        onPause = { paused = true }
      )
      assertEquals("Offline Subscription Notice", com.example.billing.SubscriptionFailsafeManager.popupState.value?.title)
      assertEquals(false, paused)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup()

      // 3. 4 days offline
      val fourDaysAgo = System.currentTimeMillis() - (4 * 24 * 60 * 60 * 1000L) - 5_000L
      prefs.edit().putLong("last_online_timestamp", fourDaysAgo).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = true,
        onPause = { paused = true }
      )
      assertEquals("Subscription Pause Warning", com.example.billing.SubscriptionFailsafeManager.popupState.value?.title)
      assertEquals(false, paused)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup()

      // 4. 7 days offline -> pauses immediately and shows Subscription Paused
      val sevenDaysAgo = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L) - 5_000L
      prefs.edit().putLong("last_online_timestamp", sevenDaysAgo).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = true,
        onPause = { paused = true }
      )
      assertEquals("Subscription Paused", com.example.billing.SubscriptionFailsafeManager.popupState.value?.title)
      assertEquals(true, paused)
      assertEquals(true, com.example.billing.SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context))
      assertEquals(true, baseOnlineTime > 0L)
    } finally {
      com.example.util.NetworkMonitor.setOnlineForTesting(null)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup()
    }
  }

  @Test
  fun `time changes while app is closed or backgrounded still show popups on resume and reset cleanly when date moves backward`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)

    try {
      // 1. User is online with active subscription on Day 0
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)

      // 2. User goes offline, switches to Settings (background) or closes app, and advances 2 days
      com.example.util.NetworkMonitor.setOnlineForTesting(false)
      val day2OnlineBase = System.currentTimeMillis() - (2 * 24 * 60 * 60 * 1000L) - 10_000L
      prefs.edit().putLong("last_online_timestamp", day2OnlineBase).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      // Background receiver runs while user is in Android Settings
      com.example.billing.SubscriptionFailsafeManager.handleBackgroundTimeOrDateChanged(context)
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = true,
        onPause = {}
      )
      // Simulate process restart / Activity recreation before user tapped OK (without calling dismissPopup)
      // When user returns to app and checkOfflineStatus runs on resume, popup MUST still appear
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = true,
        onPause = {}
      )
      assertEquals("Offline Subscription Notice", com.example.billing.SubscriptionFailsafeManager.popupState.value?.title)
      assertEquals(false, prefs.getBoolean("shown_day_2_warning", false))

      // User taps OK to dismiss Day 2 popup -> now marked shown
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
      assertEquals(true, prefs.getBoolean("shown_day_2_warning", false))

      // 3. User advances to Day 7 in Settings -> pauses subscription
      val day7OnlineBase = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L) - 10_000L
      prefs.edit().putLong("last_online_timestamp", day7OnlineBase).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)
      var isPremiumInDb = true
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremiumInDb,
        onPause = { isPremiumInDb = false },
        onUnlock = { isPremiumInDb = true }
      )
      assertEquals("Subscription Paused", com.example.billing.SubscriptionFailsafeManager.popupState.value?.title)
      assertEquals(false, isPremiumInDb)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
      assertEquals(true, prefs.getBoolean("shown_day_7_paused_alert", false))

      // 4. User attempts to reset the date back to Day 0 while still offline -> MUST STAY PAUSED (anti-clock-rollback)
      val day0OnlineBase = System.currentTimeMillis() - 60_000L
      prefs.edit().putLong("last_online_timestamp", day0OnlineBase).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)
      com.example.billing.SubscriptionFailsafeManager.handleBackgroundTimeOrDateChanged(context)
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremiumInDb,
        onPause = { isPremiumInDb = false },
        onUnlock = { isPremiumInDb = true }
      )
      assertEquals(false, isPremiumInDb)
      assertEquals(true, prefs.getBoolean("is_paused_by_failsafe", false))
      assertEquals(true, com.example.billing.SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context))

      // 5. Only a real verified online check reactivates premium and clears offline warnings
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      assertEquals(false, prefs.getBoolean("is_paused_by_failsafe", false))
      assertEquals(false, prefs.getBoolean("shown_day_2_warning", false))
      assertEquals(false, prefs.getBoolean("shown_day_4_warning", false))
      assertEquals(false, prefs.getBoolean("shown_day_7_paused_alert", false))

      // 6. Going offline again and advancing 2 days shows Day 2 notice again
      com.example.util.NetworkMonitor.setOnlineForTesting(false)
      isPremiumInDb = true
      prefs.edit().putLong("last_online_timestamp", day2OnlineBase).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremiumInDb,
        onPause = { isPremiumInDb = false },
        onUnlock = { isPremiumInDb = true }
      )
      assertEquals("Offline Subscription Notice", com.example.billing.SubscriptionFailsafeManager.popupState.value?.title)
    } finally {
      com.example.util.NetworkMonitor.setOnlineForTesting(null)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
    }
  }

  @Test
  fun `offline failsafe messages adapt dynamically to days passed and skipped openings`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)

    try {
      com.example.util.NetworkMonitor.setOnlineForTesting(false)
      var isPremium = true
      val now = System.currentTimeMillis()

      // Case 1: Day 3 without having opened on Day 2 -> adapts to 3 days and 4 days remaining
      val day3Ago = now - (3 * 24 * 60 * 60 * 1000L) - 5_000L
      prefs.edit()
        .putLong("last_online_timestamp", day3Ago)
        .putBoolean("had_premium_before_pause", true)
        .commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremium,
        onPause = { isPremium = false }
      )
      val popupDay3 = com.example.billing.SubscriptionFailsafeManager.popupState.value
      assertNotNull(popupDay3)
      assertEquals("Offline Subscription Notice", popupDay3?.title)
      assertTrue(popupDay3?.message?.contains("for 3 days") == true)
      assertTrue(popupDay3?.message?.contains("within 4 days") == true)

      // Dismiss Day 3 notice
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
      assertTrue(prefs.getBoolean("shown_day_2_warning", false))

      // Re-checking on Day 3 shows nothing because user already opened and dismissed
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremium,
        onPause = { isPremium = false }
      )
      assertNull(com.example.billing.SubscriptionFailsafeManager.popupState.value)

      // Case 2: User skips Day 4 and opens on Day 5 -> adapts to 5 days and 2 days remaining
      val day5Ago = now - (5 * 24 * 60 * 60 * 1000L) - 5_000L
      prefs.edit().putLong("last_online_timestamp", day5Ago).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremium,
        onPause = { isPremium = false }
      )
      val popupDay5 = com.example.billing.SubscriptionFailsafeManager.popupState.value
      assertNotNull(popupDay5)
      assertEquals("Subscription Pause Warning", popupDay5?.title)
      assertTrue(popupDay5?.message?.contains("for 5 days") == true)
      assertTrue(popupDay5?.message?.contains("within 2 days") == true)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)

      // Case 3: User skips Day 4 and Day 5, opens on Day 6
      prefs.edit()
        .putBoolean("shown_day_4_warning", false)
        .putLong("last_online_timestamp", now - (6 * 24 * 60 * 60 * 1000L) - 5_000L)
        .commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremium,
        onPause = { isPremium = false }
      )
      val popupDay6 = com.example.billing.SubscriptionFailsafeManager.popupState.value
      assertNotNull(popupDay6)
      assertEquals("Subscription Pause Warning", popupDay6?.title)
      assertTrue(popupDay6?.message?.contains("for 6 days") == true)
      assertTrue(popupDay6?.message?.contains("within 1 day") == true)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)

      // Case 4: Exactly 7 days offline -> pauses and shows "for 7 days"
      val day7Ago = now - (7 * 24 * 60 * 60 * 1000L) - 5_000L
      prefs.edit().putLong("last_online_timestamp", day7Ago).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremium,
        onPause = { isPremium = false }
      )
      assertEquals(false, isPremium)
      val popupDay7 = com.example.billing.SubscriptionFailsafeManager.popupState.value
      assertNotNull(popupDay7)
      assertEquals("Subscription Paused", popupDay7?.title)
      assertTrue(popupDay7?.message?.contains("for 7 days") == true)
      assertFalse(popupDay7?.message?.contains("for more than 7 days") == true)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)

      // Case 5: More than 7 days offline (e.g. Day 9) without having opened on Day 7 -> shows "more than 7 days"
      prefs.edit()
        .putBoolean("shown_day_7_paused_alert", false)
        .putLong("last_online_timestamp", now - (9 * 24 * 60 * 60 * 1000L) - 5_000L)
        .commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = isPremium,
        onPause = { isPremium = false }
      )
      val popupDay9 = com.example.billing.SubscriptionFailsafeManager.popupState.value
      assertNotNull(popupDay9)
      assertEquals("Subscription Paused", popupDay9?.title)
      assertTrue(popupDay9?.message?.contains("for more than 7 days") == true)
    } finally {
      com.example.util.NetworkMonitor.setOnlineForTesting(null)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
    }
  }

  @Test
  fun `direct SharedPreferences tampering is detected and rejected`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    // 1. Legitimate user flow: markUserHasActiveSubscription generates a cryptographic HMAC signature
    com.example.util.NetworkMonitor.setOnlineForTesting(true)
    com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
    assertTrue("Signature should be valid after legitimate subscription", com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(context))

    // 2. Attacker modifies SharedPreferences XML directly to tamper with timestamps or forged values without valid HMAC
    prefs.edit().putLong("last_online_timestamp", 9999999999999L).commit()
    assertFalse("Tampered timestamps without valid HMAC signature must be rejected", com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(context))

    // 3. Attacker without prior subscription directly sets had_premium_before_pause = true in XML
    prefs.edit().clear().putBoolean("had_premium_before_pause", true).commit()
    assertFalse("Direct XML injection of had_premium_before_pause without HMAC signature must be rejected", com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(context))
  }

  @Test
  fun `app integrity checker detects tampered state and official signature helper operates correctly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // Default in debug mode is untampered
    assertFalse(com.example.security.AppIntegrityChecker.isAppTampered(context))

    // When tampered flag is set (e.g. signature mismatch or debugger in release), isAppTampered returns true
    com.example.security.AppIntegrityChecker.setTamperedForTesting(true)
    assertTrue(com.example.security.AppIntegrityChecker.isAppTampered(context))

    com.example.security.AppIntegrityChecker.setTamperedForTesting(false)
    assertFalse(com.example.security.AppIntegrityChecker.isAppTampered(context))

    com.example.security.AppIntegrityChecker.setTamperedForTesting(null)
  }

  @Test
  fun `returning subscribers who had a subscription in the past are not eligible for free trial`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
    try {
      com.example.util.NetworkMonitor.setOnlineForTesting(true)

      // 1. Brand new user: never had a subscription -> eligible by default
      assertFalse(com.example.billing.SubscriptionFailsafeManager.hasEverHadSubscription(context))
      assertTrue(com.example.billing.SubscriptionFailsafeManager.isEligibleForFreeTrial(context))
      val newUserBilling = com.example.billing.BillingManager(context, scope, onPurchaseSuccess = {})
      assertTrue(newUserBilling.hasFreeTrial.value)
      newUserBilling.endConnection()

      // 2. User activates a subscription -> marked as having had a subscription
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      assertTrue(com.example.billing.SubscriptionFailsafeManager.hasEverHadSubscription(context))
      assertFalse(com.example.billing.SubscriptionFailsafeManager.isEligibleForFreeTrial(context))

      // 3. Subscription cancels and expires -> active/grace status cleared, but past subscription history persists
      com.example.billing.SubscriptionFailsafeManager.recordEntitlementMetadata(
        context = context,
        expirationTimeMs = System.currentTimeMillis() - 60_000L,
        willRenew = false
      )
      com.example.billing.SubscriptionFailsafeManager.markUserHasNoActiveSubscription(context, forceClear = true)

      assertFalse(com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(context))
      assertTrue(com.example.billing.SubscriptionFailsafeManager.hasEverHadSubscription(context))
      assertFalse(com.example.billing.SubscriptionFailsafeManager.isEligibleForFreeTrial(context))

      // Even if Play Store offering metadata attempts to cache eligible = true, past subscriber remains ineligible
      com.example.billing.SubscriptionFailsafeManager.setCachedFreeTrialEligibility(context, true)
      assertFalse(com.example.billing.SubscriptionFailsafeManager.isEligibleForFreeTrial(context))

      val returningUserBilling = com.example.billing.BillingManager(context, scope, onPurchaseSuccess = {})
      assertFalse(returningUserBilling.hasFreeTrial.value)
      returningUserBilling.endConnection()
    } finally {
      com.example.util.NetworkMonitor.setOnlineForTesting(null)
      prefs.edit().clear().commit()
    }
  }

  @Test
  fun `online init and checkPeriodicStatus preserve failsafe HMAC signature`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
    try {
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      assertTrue(com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(context))

      com.example.billing.SubscriptionFailsafeManager.init(context)
      assertTrue(
        "Online init must re-sign timestamps instead of invalidating HMAC",
        com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(context)
      )

      com.example.billing.SubscriptionFailsafeManager.checkPeriodicStatus(
        context = context,
        coroutineScope = scope,
        isOnline = true,
        isPremiumCurrent = true,
        onUnlock = {},
        onPause = {}
      )
      assertTrue(
        "Online periodic check must re-sign timestamps instead of invalidating HMAC",
        com.example.billing.SubscriptionFailsafeManager.hadPremiumBeforePause(context)
      )
    } finally {
      com.example.util.NetworkMonitor.setOnlineForTesting(null)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
      prefs.edit().clear().commit()
    }
  }

  @Test
  fun `background expiration persists Subscription Ended popup across restart`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    try {
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      com.example.billing.SubscriptionFailsafeManager.recordEntitlementMetadata(
        context = context,
        expirationTimeMs = System.currentTimeMillis() - 60_000L,
        willRenew = false
      )
      com.example.util.NetworkMonitor.setOnlineForTesting(false)

      com.example.billing.SubscriptionFailsafeManager.handleBackgroundTimeOrDateChanged(context)
      assertEquals(
        com.example.billing.SubscriptionFailsafeManager.PopupType.ENDED,
        com.example.billing.SubscriptionFailsafeManager.popupState.value?.popupType
      )
      assertTrue(prefs.getBoolean("pending_subscription_ended_popup", false))

      com.example.billing.SubscriptionFailsafeManager.init(context)
      assertEquals(
        com.example.billing.SubscriptionFailsafeManager.PopupType.ENDED,
        com.example.billing.SubscriptionFailsafeManager.popupState.value?.popupType
      )

      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
      assertNull(com.example.billing.SubscriptionFailsafeManager.popupState.value)
      assertFalse(prefs.getBoolean("pending_subscription_ended_popup", false))
    } finally {
      com.example.util.NetworkMonitor.setOnlineForTesting(null)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
      prefs.edit().clear().commit()
    }
  }

  @Test
  fun `grid square poles and country flags across locales behave validly`() {
    val edgeGrid = com.example.util.LocationHelper.getGridSquare(90.0, 180.0)
    assertTrue("Expected valid grid square at +90/+180, got $edgeGrid", com.example.util.LocationHelper.isValidGridSquare(edgeGrid))

    val originalLocale = java.util.Locale.getDefault()
    try {
      java.util.Locale.setDefault(java.util.Locale.forLanguageTag("he-IL"))
      assertEquals("🇮🇱", com.example.ui.screens.getFlagEmojiForCountry("Israel"))
      assertEquals("🇮🇨", com.example.ui.screens.getFlagEmojiForCountry("Canary Is."))
    } finally {
      java.util.Locale.setDefault(originalLocale)
    }
  }

  @Test
  fun `resolveExpirationTimeMs prefers active entitlement over stale product expiration`() {
    val staleDate = java.util.Date(1795737600000L) // Nov 27, 2026
    val freshGoogleDate = java.util.Date(1800000000000L)
    val now = java.util.Date()
    val validJson = org.json.JSONObject().put(
      "subscriber",
      org.json.JSONObject().put("subscriptions", org.json.JSONObject())
    )
    val activeEntitlement = com.revenuecat.purchases.EntitlementInfo(
      identifier = com.example.billing.BillingManager.ENTITLEMENT_ID,
      isActive = true,
      willRenew = true,
      periodType = com.revenuecat.purchases.PeriodType.NORMAL,
      latestPurchaseDate = now,
      originalPurchaseDate = now,
      expirationDate = freshGoogleDate,
      store = com.revenuecat.purchases.Store.PLAY_STORE,
      productIdentifier = com.example.billing.BillingManager.PRODUCT_ID,
      productPlanIdentifier = com.example.billing.BillingManager.PLAN_YEARLY,
      isSandbox = false,
      unsubscribeDetectedAt = null,
      billingIssueDetectedAt = null,
      ownershipType = com.revenuecat.purchases.OwnershipType.PURCHASED,
      jsonObject = org.json.JSONObject(),
      verification = com.revenuecat.purchases.VerificationResult.NOT_REQUESTED
    )
    val entitlements = com.revenuecat.purchases.EntitlementInfos(
      all = mapOf(com.example.billing.BillingManager.ENTITLEMENT_ID to activeEntitlement),
      verification = com.revenuecat.purchases.VerificationResult.NOT_REQUESTED
    )
    val customerInfo = com.revenuecat.purchases.CustomerInfo(
      entitlements = entitlements,
      allExpirationDatesByProduct = mapOf(com.example.billing.BillingManager.PRODUCT_ID to staleDate),
      allPurchaseDatesByProduct = mapOf(com.example.billing.BillingManager.PRODUCT_ID to now),
      requestDate = now,
      schemaVersion = 3,
      firstSeen = now,
      originalAppUserId = "test_user",
      managementURL = null,
      originalPurchaseDate = now,
      jsonObject = validJson
    )

    val resolved = com.example.billing.BillingManager.resolveExpirationTimeMs(customerInfo)
    assertEquals(freshGoogleDate.time, resolved)
  }

  @Test
  fun `reinstall missing expiration forces server refresh and updates reactive metadata flows`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    com.example.billing.SubscriptionFailsafeManager.init(context)

    assertEquals(null, com.example.billing.SubscriptionFailsafeManager.subscriptionExpirationMs.value)

    // Play Store reports an active auto-renewing purchase on reinstall before RevenueCat returns expiration date
    com.example.billing.SubscriptionFailsafeManager.recordEntitlementMetadata(
      context = context,
      expirationTimeMs = null,
      willRenew = true
    )
    assertEquals(true, com.example.billing.SubscriptionFailsafeManager.shouldForceServerRefresh(context))
    assertEquals(true, com.example.billing.SubscriptionFailsafeManager.subscriptionWillRenew.value)
    assertEquals(null, com.example.billing.SubscriptionFailsafeManager.subscriptionExpirationMs.value)

    // Once RevenueCat sync/restore completes, the reactive flow immediately receives the real expiration date
    val expectedRenewalMs = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000L
    com.example.billing.SubscriptionFailsafeManager.recordEntitlementMetadata(
      context = context,
      expirationTimeMs = expectedRenewalMs,
      willRenew = true
    )
    assertEquals(expectedRenewalMs, com.example.billing.SubscriptionFailsafeManager.subscriptionExpirationMs.value)
    assertEquals(expectedRenewalMs, com.example.billing.SubscriptionFailsafeManager.getSavedSubscriptionExpirationMs(context))
    assertEquals(false, com.example.billing.SubscriptionFailsafeManager.shouldForceServerRefresh(context))
  }

  @Test
  fun `selectRicherCustomerInfo preserves restored expiration on reinstall and respects Play Store expiration`() {
    val now = java.util.Date()
    val futureExp = java.util.Date(now.time + 30L * 24 * 60 * 60 * 1000L)
    val validJson = org.json.JSONObject().put(
      "subscriber",
      org.json.JSONObject().put("subscriptions", org.json.JSONObject())
    )
    val emptyInfo = com.revenuecat.purchases.CustomerInfo(
      entitlements = com.revenuecat.purchases.EntitlementInfos(
        all = emptyMap(),
        verification = com.revenuecat.purchases.VerificationResult.VERIFIED
      ),
      allExpirationDatesByProduct = emptyMap(),
      allPurchaseDatesByProduct = emptyMap(),
      requestDate = now,
      schemaVersion = 3,
      firstSeen = now,
      originalAppUserId = "anon_new",
      managementURL = null,
      originalPurchaseDate = null,
      jsonObject = validJson
    )
    val activeEntitlement = com.revenuecat.purchases.EntitlementInfo(
      identifier = com.example.billing.BillingManager.ENTITLEMENT_ID,
      isActive = true,
      willRenew = true,
      periodType = com.revenuecat.purchases.PeriodType.NORMAL,
      latestPurchaseDate = now,
      originalPurchaseDate = now,
      expirationDate = futureExp,
      store = com.revenuecat.purchases.Store.PLAY_STORE,
      productIdentifier = com.example.billing.BillingManager.PRODUCT_ID,
      productPlanIdentifier = com.example.billing.BillingManager.PLAN_MONTHLY,
      isSandbox = false,
      unsubscribeDetectedAt = null,
      billingIssueDetectedAt = null,
      ownershipType = com.revenuecat.purchases.OwnershipType.PURCHASED,
      jsonObject = org.json.JSONObject(),
      verification = com.revenuecat.purchases.VerificationResult.VERIFIED
    )
    val restoredInfo = com.revenuecat.purchases.CustomerInfo(
      entitlements = com.revenuecat.purchases.EntitlementInfos(
        all = mapOf(com.example.billing.BillingManager.ENTITLEMENT_ID to activeEntitlement),
        verification = com.revenuecat.purchases.VerificationResult.VERIFIED
      ),
      allExpirationDatesByProduct = mapOf(
        "${com.example.billing.BillingManager.PRODUCT_ID}:${com.example.billing.BillingManager.PLAN_MONTHLY}" to futureExp
      ),
      allPurchaseDatesByProduct = mapOf(com.example.billing.BillingManager.PRODUCT_ID to now),
      requestDate = now,
      schemaVersion = 3,
      firstSeen = now,
      originalAppUserId = "anon_restored",
      managementURL = null,
      originalPurchaseDate = now,
      jsonObject = validJson
    )
    val basePlanKeyOnlyInfo = com.revenuecat.purchases.CustomerInfo(
      entitlements = com.revenuecat.purchases.EntitlementInfos(
        all = emptyMap(),
        verification = com.revenuecat.purchases.VerificationResult.VERIFIED
      ),
      allExpirationDatesByProduct = mapOf(
        "${com.example.billing.BillingManager.PRODUCT_ID}:${com.example.billing.BillingManager.PLAN_MONTHLY}" to futureExp
      ),
      allPurchaseDatesByProduct = emptyMap(),
      requestDate = now,
      schemaVersion = 3,
      firstSeen = now,
      originalAppUserId = "anon_baseplan",
      managementURL = null,
      originalPurchaseDate = now,
      jsonObject = validJson
    )

    val activePlay = com.example.billing.PlayStoreSubscriptionStatus(
      hasActivePurchase = true,
      isAutoRenewing = true,
      purchaseTimeMs = now.time,
      purchaseToken = "tok_reinstall"
    )
    val expiredPlay = com.example.billing.PlayStoreSubscriptionStatus(
      hasActivePurchase = false,
      isAutoRenewing = false,
      purchaseTimeMs = null
    )

    // Keeps restoredInfo when fetchedInfo timed out (null) or returned unsynced empty CustomerInfo
    assertEquals(restoredInfo, com.example.billing.BillingManager.selectRicherCustomerInfo(null, restoredInfo, activePlay))
    assertEquals(restoredInfo, com.example.billing.BillingManager.selectRicherCustomerInfo(emptyInfo, restoredInfo, activePlay))
    // Never restores stale active info if Google Play says subscription is no longer active
    assertEquals(emptyInfo, com.example.billing.BillingManager.selectRicherCustomerInfo(emptyInfo, restoredInfo, expiredPlay))
    // Resolves base-plan qualified keys in allExpirationDatesByProduct
    assertEquals(futureExp.time, com.example.billing.BillingManager.resolveExpirationTimeMs(basePlanKeyOnlyInfo))
  }

  @Test
  fun `offline date tampering backward forward or manual TIME_SET pauses immediately with date-tampered message`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)

    try {
      // Case A: Backward clock jump while offline
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      com.example.util.NetworkMonitor.setOnlineForTesting(false)

      val now = System.currentTimeMillis()
      prefs.edit().putLong("last_seen_wall_clock_ms", now + 24 * 60 * 60 * 1000L).commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      var paused = false
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = true,
        onPause = { paused = true }
      )
      assertTrue(paused)
      assertTrue(com.example.billing.SubscriptionFailsafeManager.isPausedDueToClockTamper(context))
      val backwardPopup = com.example.billing.SubscriptionFailsafeManager.popupState.value
      assertNotNull(backwardPopup)
      assertEquals(com.example.billing.SubscriptionFailsafeManager.PopupType.CLOCK_TAMPER_PAUSED, backwardPopup?.popupType)
      assertEquals("Subscription Paused", backwardPopup?.title)
      assertTrue(backwardPopup?.message?.contains("tampered with while offline", ignoreCase = true) == true)
      assertTrue(backwardPopup?.message?.contains("reconnect to the internet", ignoreCase = true) == true)
      assertFalse(backwardPopup?.message?.contains("7 days") == true)

      // Reconnecting online clears clock-tamper pause state
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      assertFalse(com.example.billing.SubscriptionFailsafeManager.isPausedDueToClockTamper(context))
      assertFalse(com.example.billing.SubscriptionFailsafeManager.isPausedDueToClockTamper.value)

      // Case B: Forward wall-clock jump faster than monotonic elapsedRealtime while offline
      com.example.util.NetworkMonitor.setOnlineForTesting(false)
      val currentElapsed = android.os.SystemClock.elapsedRealtime()
      prefs.edit()
        .putLong("last_seen_wall_clock_ms", System.currentTimeMillis() - 2 * 60 * 60 * 1000L)
        .putLong("last_seen_elapsed_ms", currentElapsed)
        .commit()
      com.example.billing.SubscriptionFailsafeManager.reSignStateForTesting(context)

      paused = false
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = true,
        onPause = { paused = true }
      )
      assertTrue(paused)
      assertTrue(com.example.billing.SubscriptionFailsafeManager.isPausedDueToClockTamper(context))
      val forwardPopup = com.example.billing.SubscriptionFailsafeManager.popupState.value
      assertEquals(com.example.billing.SubscriptionFailsafeManager.PopupType.CLOCK_TAMPER_PAUSED, forwardPopup?.popupType)
      assertTrue(forwardPopup?.message?.contains("tampered with while offline", ignoreCase = true) == true)

      // Case C: Manual ACTION_TIME_CHANGED while offline with automatic date/time disabled
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      com.example.billing.SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
      com.example.util.NetworkMonitor.setOnlineForTesting(false)
      com.example.billing.SubscriptionFailsafeManager.setAutomaticDateTimeForTesting(false)

      com.example.billing.SubscriptionFailsafeManager.handleBackgroundTimeOrDateChanged(
        context = context,
        isManualTimeSetEvent = true
      )
      paused = false
      com.example.billing.SubscriptionFailsafeManager.checkOfflineStatus(
        context = context,
        isPremium = true,
        onPause = { paused = true }
      )
      assertTrue(paused)
      assertTrue(com.example.billing.SubscriptionFailsafeManager.isPausedDueToClockTamper(context))
      val manualPopup = com.example.billing.SubscriptionFailsafeManager.popupState.value
      assertEquals(com.example.billing.SubscriptionFailsafeManager.PopupType.CLOCK_TAMPER_PAUSED, manualPopup?.popupType)
      assertTrue(manualPopup?.message?.contains("tampered with while offline", ignoreCase = true) == true)
    } finally {
      com.example.billing.SubscriptionFailsafeManager.setAutomaticDateTimeForTesting(null)
      com.example.util.NetworkMonitor.setOnlineForTesting(null)
      com.example.billing.SubscriptionFailsafeManager.dismissPopup(context)
    }
  }

  @Test
  fun `isAutomaticDateTimeEnabled reflects system Settings Global AUTO_TIME`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.billing.SubscriptionFailsafeManager.setAutomaticDateTimeForTesting(null)
    android.provider.Settings.Global.putInt(context.contentResolver, android.provider.Settings.Global.AUTO_TIME, 0)
    assertFalse(com.example.billing.SubscriptionFailsafeManager.isAutomaticDateTimeEnabled(context))
    android.provider.Settings.Global.putInt(context.contentResolver, android.provider.Settings.Global.AUTO_TIME, 1)
    assertTrue(com.example.billing.SubscriptionFailsafeManager.isAutomaticDateTimeEnabled(context))
  }

  @Test
  fun `offline dialog flag triggers once per disconnect and resets upon reconnecting`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    try {
      com.example.util.NetworkMonitor.resetOfflineDialogShown(context)
      com.example.util.NetworkMonitor.setOnlineForTesting(false)

      // First time offline -> not yet shown
      assertFalse(com.example.util.NetworkMonitor.hasShownOfflineDialogForCurrentDisconnect(context))

      // Dialog shown and marked -> stays marked while still disconnected
      com.example.util.NetworkMonitor.markOfflineDialogShown(context)
      assertTrue(com.example.util.NetworkMonitor.hasShownOfflineDialogForCurrentDisconnect(context))
      com.example.util.NetworkMonitor.setOnlineForTesting(false)
      assertTrue(com.example.util.NetworkMonitor.hasShownOfflineDialogForCurrentDisconnect(context))

      // Reconnecting online automatically resets the flag
      com.example.util.NetworkMonitor.setOnlineForTesting(true)
      assertFalse(com.example.util.NetworkMonitor.hasShownOfflineDialogForCurrentDisconnect(context))

      // Disconnecting again allows showing the dialog once more
      com.example.util.NetworkMonitor.setOnlineForTesting(false)
      assertFalse(com.example.util.NetworkMonitor.hasShownOfflineDialogForCurrentDisconnect(context))
    } finally {
      com.example.util.NetworkMonitor.resetOfflineDialogShown(context)
      com.example.util.NetworkMonitor.setOnlineForTesting(null)
    }
  }
}
