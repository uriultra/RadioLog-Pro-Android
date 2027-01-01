package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.LogProfile
import com.example.data.Qso
import com.example.data.QsoRepository
import com.example.network.DxClusterService
import com.example.security.SecureCredentialsStore
import com.example.ui.QsoViewModel
import com.example.util.AdifHelper
import com.example.util.NetworkMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityAuditRegressionTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SecureCredentialsStore.init(context)
        SecureCredentialsStore.clearAll(context)
        NetworkMonitor.setOnlineForTesting(null)
    }

    @After
    fun tearDown() {
        SecureCredentialsStore.clearAll(context)
        NetworkMonitor.setOnlineForTesting(null)
    }

    @Test
    fun `H-6 QRZ credentials are stored encrypted outside Room SQLite and migrated seamlessly`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            // Simulate legacy plaintext credentials present directly in Room SQLite before upgrade
            db.appSettingsDao().insertSettings(
                AppSettings(qrzUsername = "4X5DX", qrzPassword = "LegacyPlainPassword", qrzApiKey = "LegacyKey")
            )
            val legacyProfileId = db.logProfileDao().insertLogProfile(
                LogProfile(logName = "Home", callsign = "4X5DX", qrzApiKey = "LegacyProfileApiKey")
            ).toInt()

            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
            repo.migrateLegacyPlaintextCredentialsIfNeeded()

            // Room SQLite columns must now be completely blank (zero plaintext secrets in DB)
            val rawDbSettings = db.appSettingsDao().getSettingsSync()!!
            assertEquals("", rawDbSettings.qrzPassword)
            assertEquals("", rawDbSettings.qrzApiKey)
            val rawDbProfile = db.logProfileDao().getLogProfileSync(legacyProfileId)!!
            assertEquals("", rawDbProfile.qrzApiKey)

            // Repository transparently returns decrypted credentials from Android KeyStore-backed store
            assertEquals("LegacyPlainPassword", repo.getSettingsSync()!!.qrzPassword)
            assertEquals("LegacyProfileApiKey", repo.getLogProfileSync(legacyProfileId)!!.qrzApiKey)

            // New writes through repository also keep Room blank while persisting encrypted values
            repo.insertSettings(repo.getSettingsSync()!!.copy(qrzPassword = "NewSuperSecretPassword"))
            assertEquals("", db.appSettingsDao().getSettingsSync()!!.qrzPassword)
            assertEquals("NewSuperSecretPassword", repo.getSettingsSync()!!.qrzPassword)
        } finally {
            db.close()
        }
    }

    @Test
    fun `M-3 Telnet sanitization strips CR LF and control characters`() {
        val maliciousComment = "CQ DX\r\nBYE\r\nDX 14200 FAKE\u0000\u0007"
        val sanitized = DxClusterService.sanitizeTelnetField(maliciousComment, maxLength = 60, allowSpaces = true)
        assertFalse(sanitized.contains('\r'))
        assertFalse(sanitized.contains('\n'))
        assertFalse(sanitized.any { it.code < 0x20 || it.code == 0x7F })
        assertEquals("CQ DX BYE DX 14200 FAKE", sanitized)

        val maliciousCall = "4X1AA\r\nQUIT"
        val sanitizedCall = DxClusterService.sanitizeTelnetField(maliciousCall, maxLength = 20, allowSpaces = false)
        assertEquals("4X1AAQUIT", sanitizedCall)
    }

    @Test
    fun `M-5 CSV export neutralizes spreadsheet formula injection and ADIF reader enforces size cap`() {
        val qso = Qso(
            callsign = "W1AW",
            band = "20m",
            mode = "FT8",
            frequency = "14074",
            rstSent = "-12",
            rstReceived = "+05",
            operatorName = "=HYPERLINK(\"http://evil.test\",\"Click\")",
            comment = "@SUM(A1:A10)",
            country = "+cmd|' /C calc'!A0"
        )
        val csv = AdifHelper.exportToCsv(listOf(qso), stationCallsign = "4X1AA")
        val dataRow = csv.lines()[1]
        assertTrue("Formula in operatorName must be prefixed with single quote", dataRow.contains("'=HYPERLINK"))
        assertTrue("Formula in comment must be prefixed with single quote", dataRow.contains("'@SUM(A1:A10)"))
        assertTrue("Formula in country must be prefixed with single quote", dataRow.contains("'+cmd|"))
        // Valid numeric FT8 RST values must remain untouched
        assertTrue("Valid numeric RST -12 should remain unprefixed", dataRow.contains(",-12,"))
        assertTrue("Valid numeric RST +05 should remain unprefixed", dataRow.contains(",+05,"))

        // Bounded reader accepts normal input and rejects oversized input
        val smallInput = ByteArrayInputStream("hello".toByteArray())
        assertEquals("hello", AdifHelper.readBoundedText(smallInput, maxBytes = 100))

        val oversizedInput = ByteArrayInputStream(ByteArray(200) { 'A'.code.toByte() })
        try {
            AdifHelper.readBoundedText(oversizedInput, maxBytes = 100)
            fail("Expected IllegalArgumentException for oversized ADIF stream")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun `end-to-end ADIF export CSV export and ADIF import with offline prefix enrichment work in free version`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tempAdif = java.io.File.createTempFile("radiolog_export_test_", ".adi", context.cacheDir)
        val tempCsv = java.io.File.createTempFile("radiolog_export_test_", ".csv", context.cacheDir)
        try {
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
            val p1 = repo.insertLogProfile(LogProfile(logName = "Primary Log", callsign = "4X5DX", gridSquare = "KM72jc")).toInt()
            repo.insertSettings(
                AppSettings(
                    currentLogProfileId = p1,
                    hasAcceptedPrivacyPolicy = true
                )
            )
            repo.insert(
                Qso(
                    logProfileId = p1,
                    callsign = "W1AW",
                    band = "20m",
                    mode = "CW",
                    frequency = "14025",
                    rstSent = "599",
                    rstReceived = "599",
                    operatorName = "Hiram",
                    comment = "Test QSO",
                    myGridSquare = "KM72jc",
                    startDate = 1700000000000L,
                    endDate = 1700000060000L
                )
            )

            val prefs = context.getSharedPreferences("adif_e2e_test_prefs", Context.MODE_PRIVATE)
            val vm = QsoViewModel(repo, prefs, wasSetupCompleted = true)
            repeat(3) { ShadowLooper.idleMainLooper(); delay(50) }

            // 1. Export ADIF & CSV
            vm.exportAdif(context, p1, android.net.Uri.fromFile(tempAdif))
            vm.exportCsv(context, p1, android.net.Uri.fromFile(tempCsv))
            repeat(4) { ShadowLooper.idleMainLooper(); delay(50) }

            val exportedAdif = tempAdif.readText()
            assertTrue("Exported ADIF must contain W1AW", exportedAdif.contains("<CALL:4>W1AW"))
            assertTrue("Exported ADIF must contain frequency in MHz", exportedAdif.contains("<FREQ:6>14.025"))

            val exportedCsv = tempCsv.readText()
            assertTrue("Exported CSV must contain header", exportedCsv.startsWith("CALL,BAND,MODE,"))
            assertTrue("Exported CSV must contain W1AW row", exportedCsv.contains("W1AW,20m,CW,"))

            // 2. Import exported ADIF as a new profile (with no QRZ credentials -> offline ARRL prefix enrichment must still populate Country/DXCC!)
            vm.importAdifAsNewProfile(context, android.net.Uri.fromFile(tempAdif), profileName = "Imported Log", apiKey = "PRO-API-KEY")
            repeat(6) { ShadowLooper.idleMainLooper(); delay(50) }

            val profiles = repo.getAllLogProfilesSync()
            assertEquals(2, profiles.size)
            val importedProfile = profiles.first { it.logName == "Imported Log" }
            assertEquals("PRO-API-KEY", importedProfile.qrzApiKey)
            assertEquals("", db.logProfileDao().getLogProfileSync(importedProfile.id)!!.qrzApiKey)

            val importedQsos = repo.getQsosForProfileSync(importedProfile.id)
            assertEquals(1, importedQsos.size)
            assertEquals("W1AW", importedQsos[0].callsign)
            assertEquals("United States", importedQsos[0].country)
            assertEquals("291", importedQsos[0].dxcc)

            // 3. Verify 3rd log profile and QRZ API key remain fully unlocked in Free Version
            vm.createProfileAndSetCurrent(
                logName = "Contest Log",
                callsign = "4X5DX/P",
                name = "",
                gridSquare = "KM72jb",
                qrzApiKey = "THIRD-PROFILE-KEY"
            )
            repeat(4) { ShadowLooper.idleMainLooper(); delay(50) }
            val allProfiles = repo.getAllLogProfilesSync()
            assertEquals(3, allProfiles.size)
            val thirdProfile = allProfiles.first { it.logName == "Contest Log" }
            assertEquals("THIRD-PROFILE-KEY", thirdProfile.qrzApiKey)
            assertEquals("", db.logProfileDao().getLogProfileSync(thirdProfile.id)!!.qrzApiKey)
            assertEquals(thirdProfile.id, repo.getSettingsSync()!!.currentLogProfileId)
        } finally {
            tempAdif.delete()
            tempCsv.delete()
            db.close()
        }
    }

    @Test
    fun `backup excludes secrets and external logbook secrets stay encrypted outside Room`() = runBlocking {
        // 1. Club Log & eQSL credentials are stored encrypted outside Room SQLite
        SecureCredentialsStore.setClubLogEmail("op@example.com", context)
        SecureCredentialsStore.setClubLogPassword("SuperSecretClubPass", context)
        SecureCredentialsStore.setClubLogCallsign("4X5DX", context)
        SecureCredentialsStore.setClubLogApiKey("CLUB-API-12345", context)
        SecureCredentialsStore.setEqslUsername("4X5DX", context)
        SecureCredentialsStore.setEqslPassword("SuperSecretEqslPass", context)
        assertEquals("SuperSecretClubPass", SecureCredentialsStore.getClubLogPassword(context))
        assertEquals("CLUB-API-12345", SecureCredentialsStore.getClubLogApiKey(context))
        assertEquals("SuperSecretEqslPass", SecureCredentialsStore.getEqslPassword(context))
        val rawPrefs = context.getSharedPreferences("secure_qrz_credentials", Context.MODE_PRIVATE).all.values.joinToString("|")
        assertFalse("Club Log password must be encrypted", rawPrefs.contains("SuperSecretClubPass"))
        assertFalse("eQSL password must be encrypted", rawPrefs.contains("SuperSecretEqslPass"))

        // 2. Backup and restore are unconditionally unlocked in Free Version and never leak secrets
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tempZip = java.io.File.createTempFile("radiolog_backup_sec_", ".zip", context.cacheDir)
        try {
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
            val p1 = repo.insertLogProfile(LogProfile(logName = "Home", callsign = "4X5DX", gridSquare = "KM72jc")).toInt()
            repo.insertSettings(
                AppSettings(
                    currentLogProfileId = p1,
                    hasAcceptedPrivacyPolicy = true,
                    qrzUsername = "4X5DX",
                    qrzPassword = "KeepMyQrzPassword"
                )
            )
            val prefs = context.getSharedPreferences("backup_sec_test_prefs", Context.MODE_PRIVATE)
            val vm = QsoViewModel(repo, prefs, wasSetupCompleted = true)
            repeat(3) { ShadowLooper.idleMainLooper(); delay(40) }

            var exportRes: Result<String>? = null
            vm.exportFullBackup(context, android.net.Uri.fromFile(tempZip)) { exportRes = it }
            repeat(4) { ShadowLooper.idleMainLooper(); delay(40) }
            assertTrue("Free Version exportFullBackup should succeed: $exportRes", exportRes?.isSuccess == true)
            val parsed = com.example.util.BackupManager.readBackupBytes(tempZip.readBytes())
            val serialized = com.example.util.BackupManager.serializeToJson(parsed)
            assertFalse("Backup must never leak QRZ password", serialized.contains("KeepMyQrzPassword"))
            assertFalse("Backup must never leak Club Log password", serialized.contains("SuperSecretClubPass"))
            assertFalse("Backup must never leak eQSL password", serialized.contains("SuperSecretEqslPass"))

            var restoreRes: Result<com.example.util.BackupManager.RestoreSummary>? = null
            vm.restoreFullBackup(context, android.net.Uri.fromFile(tempZip), replaceExisting = true) { restoreRes = it }
            repeat(4) { ShadowLooper.idleMainLooper(); delay(40) }
            assertTrue("Free Version restoreFullBackup should succeed: $restoreRes", restoreRes?.isSuccess == true)
            assertEquals("KeepMyQrzPassword", repo.getSettingsSync()!!.qrzPassword)
        } finally {
            tempZip.delete()
            db.close()
        }
    }
}
