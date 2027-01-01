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
      val repo = com.example.data.QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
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

  @Test
  fun `migration from v15 with or without extra column preserves user data and avoids crash`() = kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    for (includeLegacyCol in listOf(true, false)) {
      val dbName = "migration_test_$includeLegacyCol.db"
      context.deleteDatabase(dbName)
      val dbFile = context.getDatabasePath(dbName)
      dbFile.parentFile?.mkdirs()
      val legacyDb = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(dbFile, null)
      try {
        legacyDb.execSQL(
          "CREATE TABLE IF NOT EXISTS `qsos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `logProfileId` INTEGER NOT NULL, `callsign` TEXT NOT NULL, `startDate` INTEGER NOT NULL, `endDate` INTEGER NOT NULL, `band` TEXT NOT NULL, `mode` TEXT NOT NULL, `frequency` TEXT NOT NULL, `rstSent` TEXT NOT NULL, `rstReceived` TEXT NOT NULL, `dxcc` TEXT NOT NULL, `country` TEXT NOT NULL, `operatorName` TEXT NOT NULL, `comment` TEXT NOT NULL, `ituZone` TEXT NOT NULL, `cqZone` TEXT NOT NULL, `myGridSquare` TEXT NOT NULL, `gridSquare` TEXT NOT NULL)"
        )
        legacyDb.execSQL(
          "CREATE TABLE IF NOT EXISTS `log_profiles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `logName` TEXT NOT NULL, `callsign` TEXT NOT NULL, `name` TEXT NOT NULL, `gridSquare` TEXT NOT NULL, `qrzApiKey` TEXT NOT NULL, `qrzSyncCallsign` TEXT NOT NULL)"
        )
        val extraDef = if (includeLegacyCol) ", `legacyFlag` INTEGER NOT NULL DEFAULT 1" else ""
        legacyDb.execSQL(
          "CREATE TABLE IF NOT EXISTS `app_settings` (`id` INTEGER NOT NULL, `qrzUsername` TEXT NOT NULL, `qrzPassword` TEXT NOT NULL, `qrzApiKey` TEXT NOT NULL, `qrzLogSyncEnabled` INTEGER NOT NULL, `currentLogProfileId` INTEGER NOT NULL, `themeMode` INTEGER NOT NULL, `primaryColor` INTEGER NOT NULL, `defaultMode` TEXT NOT NULL, `animationsEnabled` INTEGER NOT NULL, `saveCurrentSession` INTEGER NOT NULL$extraDef, `hasAcceptedPrivacyPolicy` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        legacyDb.execSQL("INSERT INTO `log_profiles` (`id`, `logName`, `callsign`, `name`, `gridSquare`, `qrzApiKey`, `qrzSyncCallsign`) VALUES (1, 'Home', '4X5DX', 'Uri', 'KM72jb', '', '')")
        legacyDb.execSQL("INSERT INTO `qsos` (`id`, `logProfileId`, `callsign`, `startDate`, `endDate`, `band`, `mode`, `frequency`, `rstSent`, `rstReceived`, `dxcc`, `country`, `operatorName`, `comment`, `ituZone`, `cqZone`, `myGridSquare`, `gridSquare`) VALUES (1, 1, 'EA1AA', 1000, 1000, '20m', 'USB', '14200', '59', '59', '281', 'Spain', 'Jose', '73', '37', '14', 'KM72jb', 'IN80')")
        if (includeLegacyCol) {
          legacyDb.execSQL("INSERT INTO `app_settings` (`id`, `qrzUsername`, `qrzPassword`, `qrzApiKey`, `qrzLogSyncEnabled`, `currentLogProfileId`, `themeMode`, `primaryColor`, `defaultMode`, `animationsEnabled`, `saveCurrentSession`, `legacyFlag`, `hasAcceptedPrivacyPolicy`) VALUES (1, '4X5DX', 'pw', 'k', 0, 1, 2, 1234, 'CW', 1, 1, 1, 1)")
        } else {
          legacyDb.execSQL("INSERT INTO `app_settings` (`id`, `qrzUsername`, `qrzPassword`, `qrzApiKey`, `qrzLogSyncEnabled`, `currentLogProfileId`, `themeMode`, `primaryColor`, `defaultMode`, `animationsEnabled`, `saveCurrentSession`, `hasAcceptedPrivacyPolicy`) VALUES (1, '4X5DX', 'pw', 'k', 0, 1, 2, 1234, 'CW', 1, 1, 1)")
        }
        legacyDb.version = 15
      } finally {
        legacyDb.close()
      }

      val roomDb = androidx.room.Room.databaseBuilder(context, com.example.data.AppDatabase::class.java, dbName)
        .addMigrations(
          com.example.data.AppDatabase.MIGRATION_8_9,
          com.example.data.AppDatabase.MIGRATION_9_10,
          com.example.data.AppDatabase.MIGRATION_10_11,
          com.example.data.AppDatabase.MIGRATION_11_12,
          com.example.data.AppDatabase.MIGRATION_12_13,
          com.example.data.AppDatabase.MIGRATION_13_14,
          com.example.data.AppDatabase.MIGRATION_14_15,
          com.example.data.AppDatabase.MIGRATION_15_16,
          com.example.data.AppDatabase.MIGRATION_16_17,
          com.example.data.AppDatabase.MIGRATION_17_18,
          com.example.data.AppDatabase.MIGRATION_18_19
        )
        .allowMainThreadQueries()
        .build()
      try {
        val migratedSettings = roomDb.appSettingsDao().getSettingsSync()!!
        assertEquals(1, migratedSettings.currentLogProfileId)
        assertEquals(true, migratedSettings.hasAcceptedPrivacyPolicy)
        assertEquals(false, migratedSettings.liquidGlassEnabled)
        assertEquals("CW", migratedSettings.defaultMode)
        val profiles = roomDb.logProfileDao().getAllLogProfilesSync()
        assertEquals(1, profiles.size)
        assertEquals("4X5DX", profiles[0].callsign)
        val qsos = roomDb.qsoDao().getQsosForProfileSync(1)
        assertEquals(1, qsos.size)
        assertEquals("EA1AA", qsos[0].callsign)
      } finally {
        roomDb.close()
        context.deleteDatabase(dbName)
      }
    }
  }

  @Test
  fun `isAutomaticDateTimeEnabled reflects system Settings Global AUTO_TIME`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    android.provider.Settings.Global.putInt(context.contentResolver, android.provider.Settings.Global.AUTO_TIME, 0)
    assertFalse(com.example.ui.components.isAutomaticDateTimeEnabled(context))
    android.provider.Settings.Global.putInt(context.contentResolver, android.provider.Settings.Global.AUTO_TIME, 1)
    assertTrue(com.example.ui.components.isAutomaticDateTimeEnabled(context))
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
