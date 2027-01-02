package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.LogProfile
import com.example.data.Qso
import com.example.network.ExternalLogbookService
import com.example.network.PortableSpotsService
import com.example.network.SolarConditionsService
import com.example.network.SpotSource
import com.example.util.AdifHelper
import com.example.util.BackupManager
import com.example.util.DupeStatus
import com.example.util.DuplicateCheckHelper
import com.example.util.GridDistanceHelper
import com.example.util.LogStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NewFeaturesTest {

    @Test
    fun gridDistanceHelper_computesAccurateDistanceAndAzimuth() {
        val israel = GridDistanceHelper.gridToLatLon("KM72jc")
        val usa = GridDistanceHelper.gridToLatLon("FN31pr")
        assertNotNull(israel)
        assertNotNull(usa)
        assertTrue("Expected Israel lat ~32, got ${israel!!.lat}", israel.lat in 31.9..32.3)
        assertTrue("Expected Israel lon ~34.8, got ${israel.lon}", israel.lon in 34.6..35.0)

        val path = GridDistanceHelper.computePath(israel, usa!!)
        // Great-circle distance KM72jc -> FN31pr is ~8,980 km, SP bearing ~311 deg
        assertTrue("Expected ~8800-9200 km, got ${path.distanceKm}", path.distanceKm in 8700.0..9200.0)
        assertTrue("Expected SP azimuth ~305-320, got ${path.shortPathAzimuthDeg}", path.shortPathAzimuthDeg in 305..320)
        assertEquals((path.shortPathAzimuthDeg + 180) % 360, path.longPathAzimuthDeg)

        assertNull(GridDistanceHelper.gridToLatLon("INVALID"))
        assertNull(GridDistanceHelper.gridToLatLon("A1"))
        val full8 = GridDistanceHelper.gridToLatLon("KM72jc55")
        assertNotNull(full8)
    }

    @Test
    fun duplicateCheckHelper_distinguishesNormalAndPotaUtcDayDupes() {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val day1 = fmt.parse("2026-12-20 10:00:00")!!.time
        val day1Later = fmt.parse("2026-12-20 15:30:00")!!.time
        val day2 = fmt.parse("2026-12-21 08:00:00")!!.time

        val prev = listOf(
            Qso(id = 1, callsign = "W1AW", band = "20m", mode = "USB", startDate = day1)
        )

        // Same band & mode (non-POTA) -> DUPE warning
        val dupe = DuplicateCheckHelper.evaluate(
            Qso(callsign = "W1AW", band = "20m", mode = "USB", startDate = day2),
            prev
        )
        assertEquals(DupeStatus.DUPE_SAME_BAND_MODE, dupe.status)
        assertTrue(dupe.isWarning)

        // Different band -> not a dupe
        val newBand = DuplicateCheckHelper.evaluate(
            Qso(callsign = "W1AW", band = "40m", mode = "USB", startDate = day1Later),
            prev
        )
        assertEquals(DupeStatus.WORKED_OTHER_BAND_MODE, newBand.status)
        assertFalse(newBand.isWarning)

        // POTA same UTC day -> dupe warning
        val potaSameDay = DuplicateCheckHelper.evaluate(
            Qso(callsign = "W1AW", band = "20m", mode = "USB", startDate = day1Later, sig = "POTA", sigInfo = "US-1234"),
            prev
        )
        assertEquals(DupeStatus.POTA_DUPE_SAME_DAY, potaSameDay.status)
        assertTrue(potaSameDay.isWarning)

        // POTA next UTC day -> valid POTA contact!
        val potaNextDay = DuplicateCheckHelper.evaluate(
            Qso(callsign = "W1AW", band = "20m", mode = "USB", startDate = day2, sig = "POTA", sigInfo = "US-1234"),
            prev
        )
        assertEquals(DupeStatus.POTA_NEW_UTC_DAY, potaNextDay.status)
        assertFalse(potaNextDay.isWarning)
    }

    @Test
    fun portableSpotsService_parsesPotaAndExtractsSotaFromCluster() {
        val potaJson = """
            [
              {
                "spotId": 42,
                "activator": "K4POTA",
                "spotter": "W1AW",
                "frequency": "14250",
                "mode": "SSB",
                "reference": "US-1234",
                "name": "Sample State Park",
                "grid6": "FM18lv",
                "comments": "CQ POTA",
                "spotTime": "2026-12-23T14:25:10",
                "latitude": 38.89,
                "longitude": -77.03
              }
            ]
        """.trimIndent()
        val potaSpots = PortableSpotsService.parsePotaSpotsJson(potaJson)
        assertEquals(1, potaSpots.size)
        assertEquals(SpotSource.POTA, potaSpots[0].source)
        assertEquals("POTA", potaSpots[0].sig)
        assertEquals("US-1234", potaSpots[0].sigInfo)
        assertEquals("FM18lv", potaSpots[0].gridSquare)
        assertEquals(14250.0, potaSpots[0].frequency!!, 0.01)
        assertEquals("14:25:10 UTC", potaSpots[0].time)

        val clusterSpots = listOf(
            com.example.network.DxSpot(dxCall = "4X1SOTA/P", frequency = 14062.0, info = "SOTA 4X/JU-001 599"),
            com.example.network.DxSpot(dxCall = "W1AW", frequency = 14250.0, info = "CQ DX"),
            com.example.network.DxSpot(dxCall = "K2POTA", frequency = 7074.0, info = "POTA US-0042 FT8")
        )
        val extractedSota = PortableSpotsService.extractSotaSpotsFromCluster(clusterSpots)
        assertEquals(1, extractedSota.size)
        assertEquals(SpotSource.SOTA, extractedSota[0].source)
        assertEquals("SOTA", extractedSota[0].sig)
        assertEquals("4X/JU-001", extractedSota[0].sigInfo)
        assertEquals("POTA" to "US-0042", PortableSpotsService.extractPortableRefFromComment("POTA US-0042 FT8"))
        assertNull(PortableSpotsService.extractPortableRefFromComment("CQ DX"))
    }

    @Test
    fun solarConditionsService_parsesHamQslXml() {
        val xml = """
            <solar>
              <solardata>
                <updated>23 Dec 2026 1200 GMT</updated>
                <solarflux>162</solarflux>
                <aindex>6</aindex>
                <kindex>2</kindex>
                <sunspots>118</sunspots>
                <xray>C1.4</xray>
                <geomagfield>QUIET</geomagfield>
                <signalnoise>S1-S2</signalnoise>
                <calculatedconditions>
                  <band name="80m-40m" time="day">Fair</band>
                  <band name="80m-40m" time="night">Good</band>
                  <band name="20m-17m" time="day">Good</band>
                  <band name="20m-17m" time="night">Fair</band>
                </calculatedconditions>
              </solardata>
            </solar>
        """.trimIndent()
        val parsed = SolarConditionsService.parseHamQslXml(xml)
        assertNotNull(parsed)
        assertEquals(162, parsed!!.solarFlux)
        assertEquals(6, parsed.aIndex)
        assertEquals(2, parsed.kIndex)
        assertEquals(118, parsed.sunspots)
        assertEquals("C1.4", parsed.xray)
        assertEquals(2, parsed.bandConditions.size)
        assertEquals("Good", parsed.bandConditions[0].nightCondition)
        assertEquals("Good", parsed.bandConditions[1].dayCondition)
    }

    @Test
    fun adifHelper_roundTripsStationFields_potaActivationAndCabrillo() {
        val fmt = SimpleDateFormat("yyyyMMdd HHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val ts = fmt.parse("20261223 141500")!!.time
        val qso = Qso(
            callsign = "W1AW",
            band = "20m",
            mode = "CW",
            frequency = "14045",
            rstSent = "599",
            rstReceived = "599",
            startDate = ts,
            endDate = ts,
            mySig = "POTA",
            mySigInfo = "IL-0012",
            txPower = "25",
            myRig = "IC-705",
            myAntenna = "EFHW 40-10"
        )
        val adif = AdifHelper.exportToAdif(listOf(qso), stationCallsign = "4X5DX/P")
        assertTrue(adif.contains("<TX_PWR:2>25"))
        assertTrue(adif.contains("<MY_RIG:6>IC-705"))
        assertTrue(adif.contains("<MY_ANTENNA:10>EFHW 40-10"))

        val reparsed = AdifHelper.parseAdif(adif, logProfileId = 1)
        assertEquals(1, reparsed.size)
        assertEquals("25", reparsed[0].txPower)
        assertEquals("IC-705", reparsed[0].myRig)
        assertEquals("EFHW 40-10", reparsed[0].myAntenna)

        val csv = AdifHelper.exportToCsv(listOf(qso), stationCallsign = "4X5DX/P")
        assertTrue(csv.lines()[0].endsWith(",TX_PWR,MY_RIG,MY_ANTENNA"))
        assertTrue(csv.lines()[1].endsWith(",25,IC-705,EFHW 40-10"))

        // POTA activation summary & filename
        val activations = AdifHelper.findPotaActivations(listOf(qso), "4X5DX/P")
        assertEquals(1, activations.size)
        assertEquals("4X5DX-P@IL-0012-20261223.adi", activations[0].suggestedFilename)
        assertTrue(activations[0].validationIssues.isEmpty())
        assertTrue(activations[0].warnings.any { it.contains("10 QSOs") })

        // Cabrillo 3.0 export
        val cabrillo = AdifHelper.exportToCabrillo(listOf(qso), "4X5DX", contestName = "CQ-WW-CW", gridSquare = "KM72jc")
        assertTrue(cabrillo.contains("START-OF-LOG: 3.0"))
        assertTrue(cabrillo.contains("CONTEST: CQ-WW-CW"))
        assertTrue(cabrillo.contains("QSO: 14045 CW 2026-12-23 1415"))
        assertTrue(cabrillo.contains("END-OF-LOG:"))
    }

    @Test
    fun logStatsCalculator_aggregatesDxccZonesBandsModesAndMapPoints() {
        val qsos = listOf(
            Qso(callsign = "W1AW", country = "United States", dxcc = "291", cqZone = "05", ituZone = "08", band = "20m", mode = "CW", gridSquare = "FN31pr", sig = "POTA", sigInfo = "US-0001"),
            Qso(callsign = "DL1AA", country = "Fed. Rep. of Germany", dxcc = "230", cqZone = "14", ituZone = "28", band = "20m", mode = "SSB", gridSquare = "JO31aa"),
            Qso(callsign = "W1AW", country = "United States", dxcc = "291", cqZone = "05", ituZone = "08", band = "40m", mode = "FT8", mySig = "SOTA", mySigInfo = "4X/JU-001")
        )
        val stats = LogStatsCalculator.calculate(qsos, homeGridSquare = "KM72jc")
        assertEquals(3, stats.totalQsos)
        assertEquals(2, stats.uniqueCallsigns)
        assertEquals(2, stats.uniqueDxccCount)
        assertEquals(setOf(5, 14), stats.uniqueCqZones)
        assertEquals(setOf(8, 28), stats.uniqueItuZones)
        assertEquals(1, stats.potaQsosCount)
        assertEquals(1, stats.sotaQsosCount)
        assertNotNull(stats.homeLatLon)
        assertTrue(stats.workedGrid4Cells.contains("FN31"))
        assertTrue(stats.workedGrid4Cells.contains("JO31"))
        assertEquals(2, stats.bandBreakdown.first { it.first == "20m" }.second)
        assertEquals(1, stats.bandBreakdown.first { it.first == "40m" }.second)
    }

    @Test
    fun backupManager_zipRoundTripExcludesSecretsAndRejectsOversizedStreams() {
        val payload = BackupManager.BackupPayload(
            currentLogProfileOriginalId = 7,
            profiles = listOf(
                LogProfile(id = 7, logName = "Home", callsign = "4X5DX", gridSquare = "KM72jc", qrzApiKey = "SUPER-SECRET-API-KEY")
            ),
            qsos = listOf(
                Qso(id = 1, logProfileId = 7, callsign = "W1AW", band = "20m", mode = "CW", frequency = "14025", txPower = "100", myRig = "FT-710")
            ),
            preferences = BackupManager.BackupPreferences(themeMode = 2, txPowerLocked = true, lockedTxPower = "100")
        )
        val json = BackupManager.serializeToJson(payload)
        assertFalse("Backup JSON must never contain API keys", json.contains("SUPER-SECRET-API-KEY"))
        assertFalse("Backup JSON must never contain qrzApiKey field", json.contains("qrzApiKey"))
        assertFalse("Backup JSON must never contain isPremium field", json.contains("isPremium"))

        val zipBytes = ByteArrayOutputStream().also { BackupManager.writeZipBackup(payload, it) }.toByteArray()
        val restored = BackupManager.readBackupBytes(zipBytes)
        assertEquals(1, restored.profiles.size)
        assertEquals("", restored.profiles[0].qrzApiKey)
        assertEquals(1, restored.qsos.size)
        assertEquals("FT-710", restored.qsos[0].myRig)
        assertEquals(2, restored.preferences.themeMode)
        assertTrue(restored.preferences.txPowerLocked)

        try {
            BackupManager.readBackup(java.io.ByteArrayInputStream(zipBytes), maxUncompressedBytes = 10L)
            fail("Expected IllegalArgumentException for oversized backup stream")
        } catch (_: IllegalArgumentException) {
            // Expected zip-bomb / size cap enforcement
        }
    }

    @Test
    fun externalLogbookService_parsesEqslAndLotwResponses() {
        assertTrue(ExternalLogbookService.parseEqslResponse("Result: 3 records added").success)
        assertFalse(ExternalLogbookService.parseEqslResponse("Error: No match on e-mail/password").success)

        // eQSL credential validation parsing
        assertTrue(
            ExternalLogbookService.parseEqslValidationResponse(
                "<html><body>Your ADIF log file has been built</body></html>"
            ).success
        )
        assertTrue(
            ExternalLogbookService.parseEqslValidationResponse(
                "<html><body>No records found</body></html>"
            ).success
        )
        assertFalse(
            ExternalLogbookService.parseEqslValidationResponse(
                "<html><body>Error: No such Callsign found</body></html>"
            ).success
        )
        assertFalse(
            ExternalLogbookService.parseEqslValidationResponse(
                "<html><body>Error: No such Username/Password found</body></html>"
            ).success
        )
        assertFalse(
            ExternalLogbookService.parseEqslValidationResponse(
                "<html><body>Error: QTHNickname not found</body></html>"
            ).success
        )
        assertFalse(
            ExternalLogbookService.parseEqslValidationResponse(
                "<html><body>Login page</body></html>"
            ).success
        )

        // LoTW credential validation parsing
        assertTrue(
            ExternalLogbookService.parseLotwValidationResponse(
                "ARRL Logbook of the World Status Report\n<PROGRAMID:4>LoTW\n<APP_LoTW_NUMREC:1>0\n<eoh>\n"
            ).success
        )
        assertFalse(
            ExternalLogbookService.parseLotwValidationResponse(
                "<!DOCTYPE HTML><html><body>Username/password incorrect</body></html>"
            ).success
        )

        // LoTW confirmation report parsing and local log matching
        val reportAdif = """
            ARRL Logbook of the World Status Report
            <PROGRAMID:4>LoTW
            <APP_LoTW_LASTQSL:19>2026-12-20 14:30:00
            <APP_LoTW_NUMREC:1>1
            <eoh>
            <CALL:4>W1AW<BAND:3>20M<MODE:2>CW<QSO_DATE:8>20261220<TIME_ON:6>140000<QSL_RCVD:1>Y<eor>
        """.trimIndent()
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(2026, java.util.Calendar.DECEMBER, 20, 14, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val localQso = Qso(
            logProfileId = 1,
            callsign = "W1AW/P",
            band = "20m",
            mode = "CW",
            startDate = cal.timeInMillis,
            endDate = cal.timeInMillis
        )
        val syncResult = ExternalLogbookService.parseLotwReportResponse(reportAdif, listOf(localQso), "Home")
        assertTrue(syncResult.success)
        assertEquals(1, syncResult.totalConfirmations)
        assertEquals(1, syncResult.matchedInCurrentLog)
        assertEquals("2026-12-20 14:30:00", syncResult.lastQslTimestamp)

        // LoTW .tq8 upload response parsing
        assertTrue(
            ExternalLogbookService.parseLotwUploadResponse("<html><body>Your file has been queued for processing.</body></html>").success
        )
        assertFalse(
            ExternalLogbookService.parseLotwUploadResponse("<html><body>Error: invalid signature</body></html>").success
        )
    }

    @Test
    fun roomMigration17To18_addsStationColumnsWithEmptyDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("migration_17_18_test.db")
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            raw.execSQL(
                """
                CREATE TABLE qsos (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    logProfileId INTEGER NOT NULL,
                    callsign TEXT NOT NULL,
                    startDate INTEGER NOT NULL,
                    endDate INTEGER NOT NULL,
                    band TEXT NOT NULL,
                    mode TEXT NOT NULL,
                    frequency TEXT NOT NULL,
                    rstSent TEXT NOT NULL,
                    rstReceived TEXT NOT NULL,
                    dxcc TEXT NOT NULL,
                    country TEXT NOT NULL,
                    operatorName TEXT NOT NULL,
                    comment TEXT NOT NULL,
                    ituZone TEXT NOT NULL,
                    cqZone TEXT NOT NULL,
                    myGridSquare TEXT NOT NULL,
                    gridSquare TEXT NOT NULL,
                    mySig TEXT NOT NULL,
                    mySigInfo TEXT NOT NULL,
                    sig TEXT NOT NULL,
                    sigInfo TEXT NOT NULL,
                    qrzSyncPending INTEGER NOT NULL
                )
                """.trimIndent()
            )
            raw.execSQL(
                "INSERT INTO qsos VALUES (1, 1, 'W1AW', 1700000000000, 1700000060000, '20m', 'CW', '14025', '599', '599', '291', 'United States', 'Hiram', '', '08', '05', 'KM72jc', 'FN31pr', '', '', '', '', 0)"
            )
            raw.version = 17
        } finally {
            raw.close()
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(18) {
                    override fun onCreate(db: SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        AppDatabase.MIGRATION_17_18.migrate(db)
                    }
                })
                .build()
        )
        try {
            val migrated = helper.writableDatabase
            migrated.query("SELECT callsign, txPower, myRig, myAntenna FROM qsos WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("W1AW", c.getString(0))
                assertEquals("", c.getString(1))
                assertEquals("", c.getString(2))
                assertEquals("", c.getString(3))
            }
        } finally {
            helper.close()
            dbFile.delete()
        }
    }
}
