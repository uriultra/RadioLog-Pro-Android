package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.billing.SubscriptionFailsafeManager
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.DEFAULT_PRIMARY_COLOR
import com.example.data.LogProfile
import com.example.data.Qso
import com.example.data.QsoRepository
import com.example.data.effectiveLiquidGlassEnabled
import com.example.data.effectivePrimaryColor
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

            // Simulate user upgrading, enabling iOS design + custom primary color, creating & selecting 3rd profile, then subscription ending
            repo.setPremiumStatus(true)
            repo.insertSettings(
                repo.getSettingsSync()!!.copy(
                    isPremium = true,
                    liquidGlassEnabled = true,
                    primaryColor = 0xFFE91E63L
                )
            )
            val premiumSettings = repo.getSettingsSync()!!
            assertTrue("Active Premium user can use iOS design", premiumSettings.effectiveLiquidGlassEnabled)
            assertEquals(0xFFE91E63L, premiumSettings.effectivePrimaryColor)

            val p3 = repo.insertLogProfile(LogProfile(logName = "Log 3", callsign = "4X1CC", gridSquare = "KM72jb")).toInt()
            repo.setCurrentLogProfileId(p3)
            ShadowLooper.idleMainLooper()
            delay(100)
            assertEquals(p3, repo.getSettingsSync()!!.currentLogProfileId)

            // Premium expires -> must automatically revert to unlocked profile #1, Android design, and default blue theme color
            repo.setPremiumStatus(false)
            ShadowLooper.idleMainLooper()
            delay(150)
            ShadowLooper.idleMainLooper()
            val expiredSettings = repo.getSettingsSync()!!
            assertEquals(p1, expiredSettings.currentLogProfileId)
            assertFalse("Subscription end must switch back to Android design", expiredSettings.liquidGlassEnabled)
            assertFalse("Effective design after subscription end must be Android", expiredSettings.effectiveLiquidGlassEnabled)
            assertEquals("Subscription end must reset primary color to default blue", com.example.data.DEFAULT_PRIMARY_COLOR, expiredSettings.primaryColor)
            assertEquals("Effective primary color after subscription end must be default blue", com.example.data.DEFAULT_PRIMARY_COLOR, expiredSettings.effectivePrimaryColor)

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

    @Test
    fun `end-to-end ADIF export CSV export and ADIF import with offline prefix enrichment work for premium users`() = runBlocking {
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
                    hasAcceptedPrivacyPolicy = true,
                    isPremium = true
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

            // 1. Export ADIF & CSV for premium user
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
        } finally {
            tempAdif.delete()
            tempCsv.delete()
            db.close()
        }
    }

    @Test
    fun `end-to-end payment entitlement verification accepts verified active sub and rejects tampered or spoofed states`() {
        val now = java.util.Date()
        val futureExp = java.util.Date(now.time + 30L * 24 * 60 * 60 * 1000L)
        val pastExp = java.util.Date(now.time - 60_000L)
        val validJson = org.json.JSONObject().put(
            "subscriber",
            org.json.JSONObject().put("subscriptions", org.json.JSONObject())
        )

        fun buildCustomerInfo(
            isActive: Boolean,
            willRenew: Boolean,
            expirationDate: java.util.Date?,
            verification: com.revenuecat.purchases.VerificationResult
        ): com.revenuecat.purchases.CustomerInfo {
            val entitlement = com.revenuecat.purchases.EntitlementInfo(
                identifier = com.example.billing.BillingManager.ENTITLEMENT_ID,
                isActive = isActive,
                willRenew = willRenew,
                periodType = com.revenuecat.purchases.PeriodType.NORMAL,
                latestPurchaseDate = now,
                originalPurchaseDate = now,
                expirationDate = expirationDate,
                store = com.revenuecat.purchases.Store.PLAY_STORE,
                productIdentifier = com.example.billing.BillingManager.PRODUCT_ID,
                productPlanIdentifier = com.example.billing.BillingManager.PLAN_MONTHLY,
                isSandbox = false,
                unsubscribeDetectedAt = if (willRenew) null else now,
                billingIssueDetectedAt = null,
                ownershipType = com.revenuecat.purchases.OwnershipType.PURCHASED,
                jsonObject = org.json.JSONObject(),
                verification = verification
            )
            return com.revenuecat.purchases.CustomerInfo(
                entitlements = com.revenuecat.purchases.EntitlementInfos(
                    all = mapOf(com.example.billing.BillingManager.ENTITLEMENT_ID to entitlement),
                    verification = verification
                ),
                allExpirationDatesByProduct = expirationDate?.let { mapOf(com.example.billing.BillingManager.PRODUCT_ID to it) } ?: emptyMap(),
                allPurchaseDatesByProduct = mapOf(com.example.billing.BillingManager.PRODUCT_ID to now),
                requestDate = now,
                schemaVersion = 3,
                firstSeen = now,
                originalAppUserId = "test_user",
                managementURL = null,
                originalPurchaseDate = now,
                jsonObject = validJson
            )
        }

        val activePlayStatus = com.example.billing.PlayStoreSubscriptionStatus(
            hasActivePurchase = true,
            isAutoRenewing = true,
            purchaseTimeMs = now.time,
            purchaseToken = "tok_valid"
        )

        // 1. Legitimate active verified RevenueCat entitlement -> GRANTED online
        NetworkMonitor.setOnlineForTesting(true)
        val verifiedActive = buildCustomerInfo(true, true, futureExp, com.revenuecat.purchases.VerificationResult.VERIFIED)
        assertTrue(
            SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(context, verifiedActive, isOnline = true, playStoreStatus = activePlayStatus)
        )

        // Mark active online, then go offline within 7-day window -> GRANTED offline
        SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
        NetworkMonitor.setOnlineForTesting(false)
        assertTrue(
            SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(context, verifiedActive, isOnline = false, playStoreStatus = activePlayStatus)
        )

        // 2. Spoofed Play Billing status when RevenueCat says inactive -> REJECTED (H-2)
        NetworkMonitor.setOnlineForTesting(true)
        val inactiveServer = buildCustomerInfo(false, false, pastExp, com.revenuecat.purchases.VerificationResult.VERIFIED)
        assertFalse(
            SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(context, inactiveServer, isOnline = true, playStoreStatus = activePlayStatus)
        )

        // 3. RevenueCat signature verification FAILED (MITM/proxy tampering) -> REJECTED (H-2)
        val failedSig = buildCustomerInfo(true, true, futureExp, com.revenuecat.purchases.VerificationResult.FAILED)
        assertFalse(
            SubscriptionFailsafeManager.hasActiveOrGraceEntitlement(context, failedSig, isOnline = true, playStoreStatus = activePlayStatus)
        )
    }

    @Test
    fun `offline subscription locks immediately at exact expiration timestamp even when willRenew is true`() = runBlocking {
        NetworkMonitor.setOnlineForTesting(true)
        SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
        val now = System.currentTimeMillis()
        // Exact timestamp 1 minute in the future (same calendar day) -> still active offline
        SubscriptionFailsafeManager.recordEntitlementMetadata(
            context = context,
            expirationTimeMs = now + 60_000L,
            willRenew = true
        )
        NetworkMonitor.setOnlineForTesting(false)
        var paused = false
        SubscriptionFailsafeManager.checkOfflineStatus(
            context = context,
            isPremium = true,
            onPause = { paused = true }
        )
        assertFalse("Subscription must stay active before exact expiration time", paused)

        // Now exact expiration timestamp has passed by 1 second while offline -> immediately lock!
        SubscriptionFailsafeManager.recordEntitlementMetadata(
            context = context,
            expirationTimeMs = now - 1_000L,
            willRenew = true
        )
        SubscriptionFailsafeManager.checkOfflineStatus(
            context = context,
            isPremium = true,
            onPause = { paused = true }
        )
        assertTrue("Subscription must lock immediately once exact expiration time passes offline", paused)
        assertTrue(SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context))
    }

    @Test
    fun `rooted external SQLite modification immediately locks premium until reconnected online`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
            NetworkMonitor.setOnlineForTesting(true)
            SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            SubscriptionFailsafeManager.recordEntitlementMetadata(
                context = context,
                expirationTimeMs = System.currentTimeMillis() + 30L * 86_400_000L,
                willRenew = true
            )
            // Legitimate write through QsoRepository stores authorized KeyStore HMAC for app_settings
            repo.setPremiumStatus(true)
            val validRow = repo.getRawSettingsSync()!!
            assertFalse(SubscriptionFailsafeManager.detectDatabaseTampering(context, validRow))

            // Device goes offline; rooted user edits app_settings directly in SQLite (bypassing QsoRepository)
            NetworkMonitor.setOnlineForTesting(false)
            db.appSettingsDao().insertSettings(validRow.copy(primaryColor = 0xFFFF00FFL, liquidGlassEnabled = true))
            val tamperedRow = repo.getRawSettingsSync()!!
            assertTrue("External SQLite edit must trigger tamper detection", SubscriptionFailsafeManager.detectDatabaseTampering(context, tamperedRow))

            val res = SubscriptionFailsafeManager.verifyAndSyncDatabasePremiumState(
                context = context,
                isOnline = false,
                currentDbIsPremium = tamperedRow.isPremium,
                onSetPremiumStatus = { repo.setPremiumStatus(it) },
                currentDbSettings = tamperedRow
            )
            assertEquals(false, res)
            assertFalse("Tampered DB must immediately lock premium", repo.getIsPremiumSync()!!)
            assertTrue("Must remain locked in DB tamper pause state while offline", SubscriptionFailsafeManager.isPausedDueToDbTamper(context))
            assertTrue(SubscriptionFailsafeManager.isPausedByOfflineFailsafe(context))

            // Even if rooted user edits SQLite back to isPremium=1 while offline, it stays locked!
            db.appSettingsDao().updateIsPremium(true)
            val resAgain = SubscriptionFailsafeManager.verifyAndSyncDatabasePremiumState(
                context = context,
                isOnline = false,
                currentDbIsPremium = true,
                onSetPremiumStatus = { repo.setPremiumStatus(it) },
                currentDbSettings = repo.getRawSettingsSync()
            )
            assertEquals(false, resAgain)
            assertFalse(repo.getIsPremiumSync()!!)

            // Once reconnected online and verified active, tamper lock clears and premium unlocks cleanly
            NetworkMonitor.setOnlineForTesting(true)
            SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            assertFalse(SubscriptionFailsafeManager.isPausedDueToDbTamper(context))
        } finally {
            db.close()
        }
    }

    @Test
    fun `cold start keeps previously saved premium and display settings until server verification finishes`() = runBlocking {
        // 1. Passive listener deferral helper rules
        assertTrue(
            SubscriptionFailsafeManager.shouldDeferPassiveListenerLock(
                isOnline = true,
                previouslyPremium = true,
                hasActivePlayPurchase = false
            )
        )
        assertTrue(
            SubscriptionFailsafeManager.shouldDeferPassiveListenerLock(
                isOnline = true,
                previouslyPremium = false,
                hasActivePlayPurchase = true
            )
        )
        assertFalse(
            SubscriptionFailsafeManager.shouldDeferPassiveListenerLock(
                isOnline = true,
                previouslyPremium = false,
                hasActivePlayPurchase = false
            )
        )
        assertFalse(
            SubscriptionFailsafeManager.shouldDeferPassiveListenerLock(
                isOnline = false,
                previouslyPremium = true,
                hasActivePlayPurchase = true
            )
        )

        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
            NetworkMonitor.setOnlineForTesting(true)
            SubscriptionFailsafeManager.markUserHasActiveSubscription(context)
            SubscriptionFailsafeManager.recordEntitlementMetadata(
                context = context,
                expirationTimeMs = System.currentTimeMillis() + 30L * 86_400_000L,
                willRenew = true
            )
            repo.insertSettings(
                AppSettings(
                    isPremium = true,
                    themeMode = 2,
                    primaryColor = 0xFFE91E63L,
                    liquidGlassEnabled = true
                )
            )

            // 2. Simulate HMAC mismatch on cold start while online: must NOT lock/wipe before server confirms
            val savedRow = repo.getRawSettingsSync()!!
            db.appSettingsDao().insertSettings(savedRow.copy(primaryColor = 0xFF9C27B0L))
            val mismatchedRow = repo.getRawSettingsSync()!!
            assertTrue(SubscriptionFailsafeManager.detectDatabaseTampering(context, mismatchedRow))

            val statusUpdates = mutableListOf<Boolean>()
            val onlineActive = SubscriptionFailsafeManager.verifyAndSyncDatabasePremiumState(
                context = context,
                isOnline = true,
                currentDbIsPremium = mismatchedRow.isPremium,
                onSetPremiumStatus = {
                    statusUpdates.add(it)
                    repo.setPremiumStatus(it)
                },
                subscriptionChecker = { true },
                currentDbSettings = mismatchedRow
            )
            assertEquals(true, onlineActive)
            assertTrue("Must never temporarily lock premium while online check confirms active", statusUpdates.isEmpty())
            val afterVerified = repo.getRawSettingsSync()!!
            assertTrue(afterVerified.isPremium)
            assertEquals(2, afterVerified.themeMode)
            assertEquals(0xFF9C27B0L, afterVerified.primaryColor)
            assertTrue(afterVerified.liquidGlassEnabled)
            assertFalse("Authorized settings should be re-signed after server confirms active", SubscriptionFailsafeManager.detectDatabaseTampering(context, afterVerified))

            // 3. Offline within 7 days and before expiration: keeps saved Premium and Display & Style intact
            NetworkMonitor.setOnlineForTesting(false)
            val offlineResult = SubscriptionFailsafeManager.verifyAndSyncDatabasePremiumState(
                context = context,
                isOnline = false,
                currentDbIsPremium = afterVerified.isPremium,
                onSetPremiumStatus = { repo.setPremiumStatus(it) },
                subscriptionChecker = { null },
                currentDbSettings = afterVerified
            )
            assertNull(offlineResult)
            val afterOffline = repo.getRawSettingsSync()!!
            assertTrue(afterOffline.isPremium)
            assertEquals(2, afterOffline.themeMode)
            assertEquals(0xFF9C27B0L, afterOffline.primaryColor)
            assertTrue(afterOffline.liquidGlassEnabled)

            // 4. Online server genuinely returns inactive -> locks and resets Display & Style
            NetworkMonitor.setOnlineForTesting(true)
            val onlineExpired = SubscriptionFailsafeManager.verifyAndSyncDatabasePremiumState(
                context = context,
                isOnline = true,
                currentDbIsPremium = afterOffline.isPremium,
                onSetPremiumStatus = { repo.setPremiumStatus(it) },
                subscriptionChecker = { false },
                currentDbSettings = afterOffline
            )
            assertEquals(false, onlineExpired)
            val afterExpired = repo.getRawSettingsSync()!!
            assertFalse(afterExpired.isPremium)
            assertEquals(1, afterExpired.themeMode)
            assertEquals(DEFAULT_PRIMARY_COLOR, afterExpired.primaryColor)
            assertFalse(afterExpired.liquidGlassEnabled)
        } finally {
            db.close()
        }
    }

    @Test
    fun `backup and restore are strictly premium-only and external logbook secrets stay encrypted outside Room`() = runBlocking {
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

        // 2. Non-premium users are blocked from both exportFullBackup and restoreFullBackup
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tempZip = java.io.File.createTempFile("radiolog_backup_sec_", ".zip", context.cacheDir)
        try {
            val repo = QsoRepository(db.qsoDao(), db.logProfileDao(), db.appSettingsDao(), context = context)
            val p1 = repo.insertLogProfile(LogProfile(logName = "Home", callsign = "4X5DX", gridSquare = "KM72jc")).toInt()
            repo.insertSettings(
                AppSettings(currentLogProfileId = p1, hasAcceptedPrivacyPolicy = true, isPremium = false)
            )
            val prefs = context.getSharedPreferences("backup_sec_test_prefs", Context.MODE_PRIVATE)
            val vm = QsoViewModel(repo, prefs, wasSetupCompleted = true)
            repeat(3) { ShadowLooper.idleMainLooper(); delay(40) }

            var exportRes: Result<String>? = null
            vm.exportFullBackup(context, android.net.Uri.fromFile(tempZip)) { exportRes = it }
            repeat(3) { ShadowLooper.idleMainLooper(); delay(40) }
            assertTrue("Non-premium exportFullBackup must fail", exportRes?.isFailure == true)

            var restoreRes: Result<com.example.util.BackupManager.RestoreSummary>? = null
            vm.restoreFullBackup(context, android.net.Uri.fromFile(tempZip), replaceExisting = false) { restoreRes = it }
            repeat(3) { ShadowLooper.idleMainLooper(); delay(40) }
            assertTrue("Non-premium restoreFullBackup must fail", restoreRes?.isFailure == true)

            // 3. Premium user can create and restore backup while preserving current isPremium & secrets
            repo.setPremiumStatus(true)
            repo.insertSettings(repo.getSettingsSync()!!.copy(qrzUsername = "4X5DX", qrzPassword = "KeepMyQrzPassword"))
            repeat(3) { ShadowLooper.idleMainLooper(); delay(40) }

            exportRes = null
            vm.exportFullBackup(context, android.net.Uri.fromFile(tempZip)) { exportRes = it }
            repeat(4) { ShadowLooper.idleMainLooper(); delay(40) }
            assertTrue("Premium exportFullBackup should succeed: $exportRes", exportRes?.isSuccess == true)
            val parsed = com.example.util.BackupManager.readBackupBytes(tempZip.readBytes())
            val serialized = com.example.util.BackupManager.serializeToJson(parsed)
            assertFalse("Backup must never leak QRZ password", serialized.contains("KeepMyQrzPassword"))
            assertFalse("Backup must never leak Club Log password", serialized.contains("SuperSecretClubPass"))
            assertFalse("Backup must never leak eQSL password", serialized.contains("SuperSecretEqslPass"))
            assertFalse("Backup must never contain isPremium", serialized.contains("isPremium"))

            restoreRes = null
            vm.restoreFullBackup(context, android.net.Uri.fromFile(tempZip), replaceExisting = true) { restoreRes = it }
            repeat(4) { ShadowLooper.idleMainLooper(); delay(40) }
            assertTrue("Premium restoreFullBackup should succeed: $restoreRes", restoreRes?.isSuccess == true)
            assertTrue("isPremium must remain preserved", repo.getSettingsSync()!!.isPremium)
            assertEquals("KeepMyQrzPassword", repo.getSettingsSync()!!.qrzPassword)
        } finally {
            tempZip.delete()
            db.close()
        }
    }
}
