package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.billing.SubscriptionFailsafeManager
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.LogProfile
import com.example.data.Qso
import com.example.data.QsoRepository
import com.example.network.DxClusterService
import com.example.security.AppIntegrityChecker
import com.example.security.FailsafeStateSigner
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
        context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        SubscriptionFailsafeManager.dismissPopup(context)
        NetworkMonitor.setOnlineForTesting(null)
        AppIntegrityChecker.setTamperedForTesting(null)
    }

    @After
    fun tearDown() {
        SecureCredentialsStore.clearAll(context)
        context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        SubscriptionFailsafeManager.dismissPopup(context)
        NetworkMonitor.setOnlineForTesting(null)
        AppIntegrityChecker.setTamperedForTesting(null)
    }

    @Test
    fun `C-1 and H-5 both rotated upload key and Play App Signing fingerprints are pinned and old key is removed`() {
        assertEquals(
            "92077F152E81863BFD2516613AC4ED7E10A17907A174AF50AB41D9C825BFC93C",
            AppIntegrityChecker.OFFICIAL_RELEASE_SHA256
        )
        assertEquals(
            "E35FA8CFE88790CEE31B18C01D44BC9B6202A2B3A280D8A24BF53E085CF5569F",
            AppIntegrityChecker.OFFICIAL_PLAY_APP_SIGNING_SHA256
        )
        val oldCompromisedKey = "879067EF2CD2BB2B5B79125A993FD84D180D890DC0A2091116F9C8A8A6DF4EC2"
        assertNotEquals(oldCompromisedKey, AppIntegrityChecker.OFFICIAL_RELEASE_SHA256)
        assertNotEquals(oldCompromisedKey, AppIntegrityChecker.OFFICIAL_PLAY_APP_SIGNING_SHA256)
    }

    @Test
    fun `C-2 and H-1 free users cannot attach QRZ API key via new profile or stay on 3rd profile after premium ends`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
            val p1 = repo.insertLogProfile(LogProfile(logName = "Log 1", callsign = "4X1AA", gridSquare = "KM72jb")).toInt()
            repo.insertSettings(
                AppSettings(
                    currentLogProfileId = p1,
                    hasAcceptedPrivacyPolicy = true,
                    isPremium = false
                )
            )

            val prefs = context.getSharedPreferences("sec_test_prefs", Context.MODE_PRIVATE)
            val vm = QsoViewModel(repo, prefs, wasSetupCompleted = true)
            ShadowLooper.idleMainLooper()
            delay(100)
            ShadowLooper.idleMainLooper()

            // Non-premium user creates 2nd profile and tries to sneak in a QRZ Logbook API key
            vm.createProfileAndSetCurrent(
                logName = "Log 2",
                callsign = "4X1BB",
                name = "",
                gridSquare = "KM72jb",
                qrzApiKey = "SECRET-FREE-BYPASS-KEY"
            )
            ShadowLooper.idleMainLooper()
            delay(100)
            ShadowLooper.idleMainLooper()

            val profilesAfter2 = repo.getAllLogProfilesSync()
            assertEquals(2, profilesAfter2.size)
            assertEquals("", profilesAfter2.last().qrzApiKey)
            assertFalse(repo.getSettingsSync()!!.qrzLogSyncEnabled)

            // Non-premium user cannot create a 3rd profile
            vm.createProfileAndSetCurrent(
                logName = "Log 3",
                callsign = "4X1CC",
                name = "",
                gridSquare = "KM72jb"
            )
            ShadowLooper.idleMainLooper()
            delay(100)
            ShadowLooper.idleMainLooper()
            assertEquals(2, repo.getAllLogProfilesSync().size)

            // Simulate user upgrading, creating & selecting 3rd profile, then subscription ending
            repo.setPremiumStatus(true)
            val p3 = repo.insertLogProfile(LogProfile(logName = "Log 3", callsign = "4X1CC", gridSquare = "KM72jb")).toInt()
            repo.setCurrentLogProfileId(p3)
            ShadowLooper.idleMainLooper()
            delay(100)
            assertEquals(p3, repo.getSettingsSync()!!.currentLogProfileId)

            // Premium expires -> ViewModel must automatically revert active profile back to unlocked profile #1
            repo.setPremiumStatus(false)
            ShadowLooper.idleMainLooper()
            delay(150)
            ShadowLooper.idleMainLooper()
            assertEquals(p1, repo.getSettingsSync()!!.currentLogProfileId)

            // Attempting to switch back to profile #3 while non-premium must be blocked
            vm.switchProfile(p3)
            repeat(3) {
                ShadowLooper.idleMainLooper()
                delay(50)
            }
            ShadowLooper.idleMainLooper()
            assertEquals(p1, repo.getSettingsSync()!!.currentLogProfileId)
        } finally {
            db.close()
        }
    }

    @Test
    fun `C-3 backward clock jump offline pauses premium and cannot extend canceled expiration`() {
        val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
        NetworkMonitor.setOnlineForTesting(true)
        SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
        val now = System.currentTimeMillis()
        // Subscription canceled, expires 2 days after last online
        SubscriptionFailsafeManager.recordEntitlementMetadata(
            context = context,
            expirationTimeMs = now + 2 * 24 * 60 * 60 * 1000L,
            willRenew = false
        )

        // Go offline and roll device clock backward by 10 days (simulate by moving last_seen_wall_clock_ms & last_online_timestamp ahead)
        NetworkMonitor.setOnlineForTesting(false)
        val tenDaysFuture = now + 10 * 24 * 60 * 60 * 1000L
        prefs.edit()
            .putLong("last_online_timestamp", tenDaysFuture)
            .putLong("last_seen_wall_clock_ms", tenDaysFuture)
            .commit()
        SubscriptionFailsafeManager.reSignStateForTesting(context)

        // Canceled subscription must still evaluate as expired using high-water-mark time
        assertTrue(SubscriptionFailsafeManager.isCanceledAndExpired(context, nowMs = now))

        // Reset without cancellation and test pure clock rollback pause while offline
        prefs.edit().clear().commit()
        NetworkMonitor.setOnlineForTesting(true)
        SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
        NetworkMonitor.setOnlineForTesting(false)
        prefs.edit()
            .putLong("last_seen_wall_clock_ms", now + 24 * 60 * 60 * 1000L)
            .commit()
        SubscriptionFailsafeManager.reSignStateForTesting(context)

        var paused = false
        SubscriptionFailsafeManager.checkOfflineStatus(
            context = context,
            isPremium = true,
            onPause = { paused = true }
        )
        assertTrue("Backward clock rollback while offline must pause premium", paused)
        assertTrue(SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context))
    }

    @Test
    fun `C-4 unverified online init and background receiver do not reset offline timestamp`() {
        val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
        NetworkMonitor.setOnlineForTesting(true)
        SubscriptionFailsafeManager.markUserHasActiveSubscription(context)

        val fiveDaysAgo = System.currentTimeMillis() - (5 * 24 * 60 * 60 * 1000L)
        prefs.edit().putLong("last_online_timestamp", fiveDaysAgo).commit()
        SubscriptionFailsafeManager.reSignStateForTesting(context)

        // Device reports online (e.g. captive portal / blocked firewall), but no billing check has succeeded yet
        SubscriptionFailsafeManager.init(context)
        SubscriptionFailsafeManager.handleBackgroundTimeOrDateChanged(context)

        assertEquals(
            "last_online_timestamp must not be reset before verified server check succeeds",
            fiveDaysAgo,
            prefs.getLong("last_online_timestamp", 0L)
        )
    }

    @Test
    fun `C-5 HMAC covers expiration willRenew and accumulated offline fields`() {
        val prefs = context.getSharedPreferences("subscription_failsafe_prefs", Context.MODE_PRIVATE)
        NetworkMonitor.setOnlineForTesting(true)
        SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
        SubscriptionFailsafeManager.recordEntitlementMetadata(
            context = context,
            expirationTimeMs = System.currentTimeMillis() + 86_400_000L,
            willRenew = false
        )
        assertTrue(FailsafeStateSigner.isSignatureValid(context, prefs))

        // Tamper with expirationMs without re-signing -> must invalidate HMAC
        prefs.edit().putLong("subscription_expiration_ms", System.currentTimeMillis() + 999_999_999_999L).commit()
        assertFalse(FailsafeStateSigner.isSignatureValid(context, prefs))
        assertFalse(SubscriptionFailsafeManager.hadPremiumBeforePause(context))

        // Restore valid state, then tamper with willRenew -> must invalidate HMAC
        SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
        SubscriptionFailsafeManager.recordEntitlementMetadata(context, System.currentTimeMillis() + 86_400_000L, false)
        assertTrue(FailsafeStateSigner.isSignatureValid(context, prefs))
        prefs.edit().putBoolean("subscription_will_renew", true).commit()
        assertFalse(FailsafeStateSigner.isSignatureValid(context, prefs))
    }

    @Test
    fun `H-3 offline tampered Room DB isPremium=1 without signed failsafe is immediately locked`() = runBlocking {
        NetworkMonitor.setOnlineForTesting(false)
        var pausedCalled = false
        SubscriptionFailsafeManager.checkOfflineStatus(
            context = context,
            isPremium = true,
            onPause = { pausedCalled = true }
        )
        assertTrue("Tampered offline DB isPremium=true must trigger onPause", pausedCalled)

        var dbIsPremium = true
        val res = SubscriptionFailsafeManager.verifyAndSyncDatabasePremiumState(
            context = context,
            isOnline = false,
            currentDbIsPremium = true,
            onSetPremiumStatus = { dbIsPremium = it },
            subscriptionChecker = { null }
        )
        assertEquals(false, res)
        assertFalse("Offline DB isPremium=1 without valid signed state must be reset to false", dbIsPremium)
    }

    @Test
    fun `H-6 QRZ credentials are stored encrypted outside Room SQLite and migrated seamlessly`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            // Simulate legacy plaintext credentials present directly in Room SQLite before upgrade
            db.appSettingsDao().insertSettings(
                AppSettings(qrzUsername = "4X5DX", qrzPassword = "LegacyPlainPassword", qrzApiKey = "LegacyKey", isPremium = true)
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
}
