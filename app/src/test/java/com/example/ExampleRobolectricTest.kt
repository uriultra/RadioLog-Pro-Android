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
  fun `app settings and multiple log profiles persist cleanly in free version`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.example.data.AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = com.example.data.QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao())
      val p1 = repo.insertLogProfile(
        com.example.data.LogProfile(logName = "Home", callsign = "4X5DX", gridSquare = "KM72jc")
      ).toInt()
      val p2 = repo.insertLogProfile(
        com.example.data.LogProfile(logName = "Portable", callsign = "4X5DX/P", gridSquare = "KM72jb")
      ).toInt()
      val p3 = repo.insertLogProfile(
        com.example.data.LogProfile(logName = "Contest", callsign = "4X0A", gridSquare = "KM72jc")
      ).toInt()

      repo.insertSettings(
        com.example.data.AppSettings(
          currentLogProfileId = p3,
          hasAcceptedPrivacyPolicy = true,
          qrzUsername = "4X5DX",
          themeMode = 2
        )
      )

      val profiles = repo.getAllLogProfilesSync()
      assertEquals(3, profiles.size)
      assertEquals(listOf(p1, p2, p3), profiles.map { it.id })

      val settings = repo.getSettingsSync()!!
      assertEquals(p3, settings.currentLogProfileId)
      assertEquals(true, settings.hasAcceptedPrivacyPolicy)
      assertEquals("4X5DX", settings.qrzUsername)
      assertEquals(2, settings.themeMode)
    } finally {
      db.close()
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
}
