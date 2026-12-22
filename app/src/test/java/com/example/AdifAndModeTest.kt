package com.example

import com.example.util.AdifHelper
import com.example.util.ModeType
import com.example.util.ModeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class AdifAndModeTest {

    @Test
    fun testAdifDateTimeParsingWithFourDigitTimeAndSeparators() {
        val adifContent = """
            <ADIF_VER:5>3.1.0
            <EOH>
            <CALL:4>W1AW
            <BAND:3>20M
            <MODE:3>CW
            <FREQ:6>14.025
            <QSO_DATE:10>2023-10-15
            <TIME_ON:5>14:30
            <QSO_DATE_OFF:10>2023-10-15
            <TIME_OFF:5>14:35
            <EOR>
            <CALL:5>4X4HQ
            <BAND:3>40M
            <MODE:3>SSB
            <FREQ:5>7.150
            <QSO_DATE:8>20240101
            <TIME_ON:6>081530
            <EOR>
        """.trimIndent()

        val parsed = AdifHelper.parseAdif(adifContent, logProfileId = 1)
        assertEquals(2, parsed.size)

        val utcFormat = SimpleDateFormat("yyyyMMdd HHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        
        // QSO 1: 2023-10-15 14:30 -> 20231015 143000
        assertEquals("W1AW", parsed[0].callsign)
        assertEquals(utcFormat.parse("20231015 143000")?.time, parsed[0].startDate)
        assertEquals(utcFormat.parse("20231015 143500")?.time, parsed[0].endDate)

        // QSO 2: 20240101 081530
        assertEquals("4X4HQ", parsed[1].callsign)
        assertEquals(utcFormat.parse("20240101 081530")?.time, parsed[1].startDate)
        assertEquals(utcFormat.parse("20240101 081530")?.time, parsed[1].endDate)
    }

    @Test
    fun testDefaultRstForDbModesIs00() {
        val ft8Report = ModeUtils.detectRst("FT8")
        assertEquals("00", ft8Report)

        val ft4Report = ModeUtils.detectRst("FT4")
        assertEquals("00", ft4Report)

        val rttyReport = ModeUtils.detectRst("RTTY")
        assertEquals("599", rttyReport)

        val ssbReport = ModeUtils.detectRst("SSB")
        assertEquals("59", ssbReport)
    }

    @Test
    fun testRsAndRstOptionsDoNotContainExtraDb() {
        val ssbOptions = ModeUtils.getReportOptionsForMode("SSB")
        // Should contain standard 2-digit RS reports like 59, 58, etc., but NOT +10, +20 dB
        assertTrue(ssbOptions.contains("59"))
        assertFalse(ssbOptions.any { it.contains("+") })

        val cwOptions = ModeUtils.getReportOptionsForMode("CW")
        assertTrue(cwOptions.contains("599"))
        assertFalse(cwOptions.any { it.contains("+") })
    }

    @Test
    fun testRstSearchFilter() {
        val inputWithMultipleSigns = "+59+-10"
        val filtered = com.example.ui.screens.filterRstSearchInput(inputWithMultipleSigns)
        assertEquals("+5910", filtered)

        val negativeInput = "-15"
        assertEquals("-15", com.example.ui.screens.filterRstSearchInput(negativeInput))

        val plainInput = "599"
        assertEquals("599", com.example.ui.screens.filterRstSearchInput(plainInput))
    }

    @Test
    fun testGridSquareSearchFilter() {
        val rawInput = "KM72jb!@# 99"
        val filtered = com.example.ui.screens.filterGridSquareSearchInput(rawInput)
        assertEquals("KM72jb99", filtered)
    }

    @Test
    fun testSearchCriteriaExcludesOperatorName() {
        val criteriaNames = com.example.ui.screens.QsoSearchCriterion.values().map { it.name }
        assertFalse("Operator Name should be removed from search criteria", criteriaNames.contains("OPERATOR_NAME"))
        assertTrue(criteriaNames.contains("BAND"))
        assertTrue(criteriaNames.contains("MODE"))
        assertTrue(criteriaNames.contains("CALLSIGN"))
    }

    @Test
    fun testAdifExportFrequencyIsConvertedToMhz() {
        val qso = com.example.data.Qso(
            callsign = "4X4HQ",
            frequency = "14025",
            band = "20m",
            mode = "CW"
        )
        val exported = AdifHelper.exportToAdif(listOf(qso))
        assertTrue(exported.contains("<FREQ:6>14.025"))

        val qso70cm = com.example.data.Qso(
            callsign = "4X4HQ",
            frequency = "432100",
            band = "70cm",
            mode = "USB"
        )
        val exported70cm = AdifHelper.exportToAdif(listOf(qso70cm))
        assertTrue(exported70cm.contains("<FREQ:5>432.1"))
    }

    @Test
    fun testAdifParseInfersMissingBandAndFreq() {
        // Test missing BAND inferred from FREQ
        val adifWithoutBand = """
            <EOH>
            <CALL:4>W1AW
            <FREQ:6>14.025
            <MODE:2>CW
            <EOR>
        """.trimIndent()
        val parsed1 = AdifHelper.parseAdif(adifWithoutBand, logProfileId = 1)
        assertEquals(1, parsed1.size)
        assertEquals("20m", parsed1[0].band)
        assertEquals("14025", parsed1[0].frequency)

        // Test missing FREQ inferred from BAND
        val adifWithoutFreq = """
            <EOH>
            <CALL:4>W1AW
            <BAND:3>40m
            <MODE:3>SSB
            <EOR>
        """.trimIndent()
        val parsed2 = AdifHelper.parseAdif(adifWithoutFreq, logProfileId = 1)
        assertEquals(1, parsed2.size)
        assertEquals("40m", parsed2[0].band)
        assertEquals("7000", parsed2[0].frequency)
    }

    @Test
    fun testPrefixLookupGuestAndPortableCallsigns() {
        val dlGuest = com.example.network.getPrefixData("DL/4X4HQ")
        assertEquals("Germany", dlGuest["country"])

        val dlSuffix = com.example.network.getPrefixData("4X4HQ/DL")
        assertEquals("Germany", dlSuffix["country"])

        val portable = com.example.network.getPrefixData("4X4HQ/P")
        assertEquals("Israel", portable["country"])

        val guestPortable = com.example.network.getPrefixData("DL/4X4HQ/P")
        assertEquals("Germany", guestPortable["country"])
    }

    @Test
    fun testAnalyzeAdifNoValidQsos() {
        val invalidAdif = """
            <EOH>
            <CALL:3>123
            <BAND:3>20m
            <MODE:2>CW
            <EOR>
            <CALL:4>W1AW
            <FREQ:5>99999
            <MODE:3>SSB
            <EOR>
        """.trimIndent()
        val analysis = AdifHelper.analyzeAdif(invalidAdif, 0)
        assertTrue(analysis.validQsos.isEmpty())
        assertEquals(2, analysis.invalidQsoCount)
    }

    @Test
    fun testAnalyzeAdifValidAndInvalidQsos() {
        val mixedAdif = """
            <EOH>
            <CALL:3>INVALID_CALL
            <BAND:3>20m
            <EOR>
            <CALL:4>W1AW
            <BAND:3>20m
            <MODE:2>CW
            <STATION_CALLSIGN:5>4X1AA
            <MY_GRIDSQUARE:6>KM72jb
            <EOR>
            <CALL:5>4X4HQ
            <BAND:3>40m
            <MODE:7>BADMODE
            <EOR>
        """.trimIndent()
        val analysis = AdifHelper.analyzeAdif(mixedAdif, 0)
        assertEquals(1, analysis.validQsos.size)
        assertEquals(2, analysis.invalidQsoCount)
        assertEquals("W1AW", analysis.validQsos[0].qso.callsign)
        assertEquals("4X1AA", analysis.initialOperatorCallsign)
        assertEquals("KM72jb", analysis.initialOperatorGridSquare)
        assertFalse(analysis.hasOperatorConflict)
    }

    @Test
    fun testAnalyzeAdifConflictingOperatorInfoAndFiltering() {
        val conflictingAdif = """
            <EOH>
            <CALL:4>W1AW
            <BAND:3>20m
            <MODE:2>CW
            <STATION_CALLSIGN:5>4X1AA
            <MY_GRIDSQUARE:6>KM72jb
            <EOR>
            <CALL:5>K1ABC
            <BAND:3>40m
            <MODE:3>SSB
            <STATION_CALLSIGN:5>4X1BB
            <MY_GRIDSQUARE:6>KM72jb
            <EOR>
            <CALL:5>DL1AA
            <BAND:3>15m
            <MODE:3>FT8
            <STATION_CALLSIGN:5>4X1AA
            <MY_GRIDSQUARE:6>KM71aa
            <EOR>
        """.trimIndent()
        val analysis = AdifHelper.analyzeAdif(conflictingAdif, 0)
        assertEquals(3, analysis.validQsos.size)
        assertEquals(0, analysis.invalidQsoCount)
        assertTrue(analysis.hasCallsignConflict)
        assertTrue(analysis.hasGridSquareConflict)
        assertTrue(analysis.hasOperatorConflict)
        assertEquals("4X1AA", analysis.initialOperatorCallsign)
        assertEquals("KM72jb", analysis.initialOperatorGridSquare)

        val filteredFirst = AdifHelper.filterQsosByOperatorInfo(
            analysis = analysis,
            targetCallsign = analysis.initialOperatorCallsign,
            targetGridSquare = analysis.initialOperatorGridSquare
        )
        assertEquals(1, filteredFirst.size)
        assertEquals("W1AW", filteredFirst[0].callsign)

        val filteredSecond = AdifHelper.filterQsosByOperatorInfo(
            analysis = analysis,
            targetCallsign = "4X1BB",
            targetGridSquare = "KM72jb"
        )
        assertEquals(1, filteredSecond.size)
        assertEquals("K1ABC", filteredSecond[0].callsign)

        // Mismatched callsign + gridsquare combination returns empty
        val filteredMismatchCombo = AdifHelper.filterQsosByOperatorInfo(
            analysis = analysis,
            targetCallsign = "4X1BB",
            targetGridSquare = "KM71aa"
        )
        assertTrue(filteredMismatchCombo.isEmpty())

        // Non-existent callsign returns empty
        val filteredUnknownCall = AdifHelper.filterQsosByOperatorInfo(
            analysis = analysis,
            targetCallsign = "4X1CC",
            targetGridSquare = "KM72jb"
        )
        assertTrue(filteredUnknownCall.isEmpty())
    }

    @Test
    fun testShfAndEhfAdifFrequencyRoundTrip() {
        val qso3cm = com.example.data.Qso(
            callsign = "W1AW",
            band = "3cm",
            mode = "SSB",
            frequency = "10368000",
            startDate = 1700000000000L,
            endDate = 1700000060000L
        )
        val qso9cmMhz = com.example.data.Qso(
            callsign = "K1ABC",
            band = "9cm",
            mode = "CW",
            frequency = "3400.0",
            startDate = 1700000100000L,
            endDate = 1700000160000L
        )
        val exported = AdifHelper.exportToAdif(listOf(qso3cm, qso9cmMhz), stationCallsign = "4X1AA")
        assertTrue(exported.contains("<FREQ:7>10368.0"))
        assertTrue(exported.contains("<FREQ:6>3400.0"))

        val reimported = AdifHelper.parseAdif(exported, logProfileId = 1)
        assertEquals(2, reimported.size)
        assertEquals("10368000", reimported[0].frequency)
        assertEquals("3cm", reimported[0].band)
        assertEquals("3400000", reimported[1].frequency)
        assertEquals("9cm", reimported[1].band)
    }

    @Test
    fun testNonAsciiAdifRoundTripPreservesFollowingFields() {
        val qso = com.example.data.Qso(
            callsign = "EA1AA",
            band = "20m",
            mode = "SSB",
            frequency = "14200",
            operatorName = "José",
            comment = "שלום 73",
            country = "Spain",
            startDate = 1700000000000L,
            endDate = 1700000060000L
        )
        val exported = AdifHelper.exportToAdif(listOf(qso), stationCallsign = "4X1AA")
        assertTrue(exported.contains("<NAME:4>José"))
        val reimported = AdifHelper.parseAdif(exported, logProfileId = 1)
        assertEquals(1, reimported.size)
        assertEquals("José", reimported[0].operatorName)
        assertEquals("שלום 73", reimported[0].comment)
        assertEquals("14200", reimported[0].frequency)
    }

    @Test
    fun testPrefixLookupDisambiguationAndSpecialPrefixes() {
        val kh6 = com.example.network.getPrefixData("N6AA/KH6")
        assertEquals("110", kh6["dxcc"])
        assertEquals("Hawaii", kh6["country"])

        val asiaticRussia = com.example.network.getPrefixData("RW9AB")
        assertEquals("15", asiaticRussia["dxcc"])
        assertEquals("Asiatic Russia", asiaticRussia["country"])

        val alaska = com.example.network.getPrefixData("KL1AA")
        assertEquals("6", alaska["dxcc"])
        assertEquals("Alaska", alaska["country"])
    }

    @Test
    fun testAnalyzeAdifCollectsInvalidCallsignsAndSkipsMissingCallsign() {
        val adif = """
            <EOH>
            <CALL:4>W1AW <BAND:3>20m <FREQ:6>14.200 <MODE:3>SSB <QSO_DATE:8>20260401 <TIME_ON:6>120000 <EOR>
            <CALL:5>K1BAD <BAND:3>20m <FREQ:4>9999 <MODE:3>SSB <QSO_DATE:8>20260401 <TIME_ON:6>120500 <EOR>
            <BAND:3>20m <FREQ:6>14.200 <MODE:3>SSB <QSO_DATE:8>20260401 <TIME_ON:6>121000 <EOR>
            <CALL:4>BAD! <BAND:3>20m <FREQ:6>14.200 <MODE:3>SSB <QSO_DATE:8>20260401 <TIME_ON:6>121500 <EOR>
        """.trimIndent()

        val result = AdifHelper.analyzeAdif(adif, logProfileId = 1)
        assertEquals(1, result.validQsos.size)
        assertEquals(3, result.invalidQsoCount)
        assertEquals(listOf("K1BAD", "BAD!"), result.invalidQsoCallsigns)
    }

    @Test
    fun testPotaAndSotaAdifRoundTrip() {
        val qso = com.example.data.Qso(
            callsign = "K2POTA",
            band = "20m",
            mode = "SSB",
            frequency = "14250",
            mySig = "SOTA",
            mySigInfo = "W7W/KG-001",
            sig = "POTA",
            sigInfo = "US-1234",
            startDate = 1700000000000L,
            endDate = 1700000060000L
        )
        val exported = AdifHelper.exportToAdif(listOf(qso), stationCallsign = "4X1AA")
        assertTrue(exported.contains("<MY_SIG:4>SOTA"))
        assertTrue(exported.contains("<MY_SIG_INFO:10>W7W/KG-001"))
        assertTrue(exported.contains("<SIG:4>POTA"))
        assertTrue(exported.contains("<SIG_INFO:7>US-1234"))

        val reimported = AdifHelper.parseAdif(exported, logProfileId = 1)
        assertEquals(1, reimported.size)
        assertEquals("SOTA", reimported[0].mySig)
        assertEquals("W7W/KG-001", reimported[0].mySigInfo)
        assertEquals("POTA", reimported[0].sig)
        assertEquals("US-1234", reimported[0].sigInfo)

        // Validation rules (non-blocking hints)
        assertNull(AdifHelper.validatePortableRefFormat("POTA", ""))
        assertNull(AdifHelper.validatePortableRefFormat("POTA", "US-1234"))
        assertNull(AdifHelper.validatePortableRefFormat("POTA", "K-10001, US-0042"))
        assertNotNull(AdifHelper.validatePortableRefFormat("POTA", "US1234"))
        assertNotNull(AdifHelper.validatePortableRefFormat("POTA", "W4C/CM-001"))
        assertNull(AdifHelper.validatePortableRefFormat("SOTA", "W4C/CM-001"))
        assertNull(AdifHelper.validatePortableRefFormat("SOTA", "4X/JU-001"))
        assertNotNull(AdifHelper.validatePortableRefFormat("SOTA", "W4C-001"))
        assertNotNull(AdifHelper.validatePortableRefFormat("SOTA", "US-1234"))

        // Export normalization: trims spaces around commas for ADIF 3.1.4 POTARefList & CSV consistency
        val multiParkQso = qso.copy(
            mySig = "",
            mySigInfo = " w7w/kg-001 ",
            sig = "",
            sigInfo = " us-1234, k-5678 "
        )
        val multiAdif = AdifHelper.exportToAdif(listOf(multiParkQso), stationCallsign = "4X1AA")
        assertTrue(multiAdif.contains("<MY_SIG:4>SOTA"))
        assertTrue(multiAdif.contains("<MY_SOTA_REF:10>W7W/KG-001"))
        assertTrue(multiAdif.contains("<SIG:4>POTA"))
        assertTrue(multiAdif.contains("<POTA_REF:14>US-1234,K-5678"))
        assertTrue(multiAdif.contains("<SIG_INFO:14>US-1234,K-5678"))

        val multiCsv = AdifHelper.exportToCsv(listOf(multiParkQso), stationCallsign = "4X1AA")
        assertTrue(multiCsv.contains(",SOTA,W7W/KG-001,POTA,\"US-1234,K-5678\""))
    }

    @Test
    fun testQrzExportedAdifWithUppercaseGridsAndBomImportsCleanly() {
        val qrzAdif = "\uFEFFADIF Export from QRZ Logbook\n" +
            "<ADIF_VER:5>3.1.0\n" +
            "<PROGRAMID:10>QRZLogbook\n" +
            "<PROGRAMVERSION:3>2.0\n" +
            "<eoh>\n" +
            "<app_qrzlog_logid:10>1234567890<band:3>20m<call:5>4Z4DX<country:6>Israel<cqz:2>20<dxcc:3>336" +
            "<freq:8>14.20000<gridsquare:6>KM72KD<ituz:2>39<mode:3>SSB<submode:3>USB<my_gridsquare:6>KM72JC" +
            "<name:10>Dov Gavish<qso_date:8>20261123<rst_rcvd:2>59<rst_sent:2>59<station_callsign:5>4X5DX" +
            "<time_on:4>1614<eor>\n"

        val result = AdifHelper.analyzeAdif(qrzAdif, logProfileId = 1)
        assertEquals(0, result.invalidQsoCount)
        assertEquals(1, result.validQsos.size)
        assertEquals("4Z4DX", result.validQsos[0].qso.callsign)
        assertEquals("KM72kd", result.validQsos[0].qso.gridSquare)
        assertEquals("KM72jc", result.validQsos[0].qso.myGridSquare)
        assertEquals("USB", result.validQsos[0].qso.mode)
    }
}
