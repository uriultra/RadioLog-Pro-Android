package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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

      val prefs = context.getSharedPreferences("startup_race_test", Context.MODE_PRIVATE)
      // Simulate cold app startup where RevenueCat listener fires immediately before StateFlow emits
      val viewModel = com.example.ui.QsoViewModel(repo, prefs, wasSetupCompleted = true)
      viewModel.unlockAllPremiumFeatures()

      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      kotlinx.coroutines.delay(100)
      org.robolectric.shadows.ShadowLooper.idleMainLooper()

      val afterUnlock = repo.getSettingsSync()!!
      assertEquals(profileId, afterUnlock.currentLogProfileId)
      assertEquals(true, afterUnlock.hasAcceptedPrivacyPolicy)
      assertEquals("4X5DX", afterUnlock.qrzUsername)
      assertEquals(2, afterUnlock.themeMode)
      assertEquals(true, afterUnlock.isPremium)

      // Simulate cold app startup for non-subscribed user (pauseSubscription firing immediately)
      val viewModel2 = com.example.ui.QsoViewModel(repo, prefs, wasSetupCompleted = true)
      viewModel2.pauseSubscription()

      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      kotlinx.coroutines.delay(100)
      org.robolectric.shadows.ShadowLooper.idleMainLooper()

      val afterPause = repo.getSettingsSync()!!
      assertEquals(profileId, afterPause.currentLogProfileId)
      assertEquals(true, afterPause.hasAcceptedPrivacyPolicy)
      assertEquals("4X5DX", afterPause.qrzUsername)
      assertEquals(2, afterPause.themeMode)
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
}
