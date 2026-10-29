package com.example

import com.example.util.AdifHelper
import com.example.util.ModeType
import com.example.util.ModeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
