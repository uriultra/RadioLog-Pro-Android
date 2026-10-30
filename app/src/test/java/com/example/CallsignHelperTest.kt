package com.example

import com.example.util.CallsignHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallsignHelperTest {

    @Test
    fun testIsValidCallsign_longSuffix() {
        assertTrue(CallsignHelper.isValidCallsign("AX2020STAYHOME"))
        assertTrue(CallsignHelper.isValidCallsign("DL/AX2020STAYHOME/P"))
        assertTrue(CallsignHelper.isValidCallsign("W1AW"))
        assertTrue(CallsignHelper.isValidCallsign("4X4HQ"))
        assertEquals("AX2020STAYHOME", CallsignHelper.extractBaseCallsign("DL/AX2020STAYHOME/P"))
    }

    @Test
    fun testExtractBaseCallsign_userExamples() {
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("DL/4X4HQ/P"))
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("4X4HQ/P"))
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("DL/4X4HQ/AM"))
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("R/4X4HQ"))
        assertEquals("4X5DX", CallsignHelper.extractBaseCallsign("DL/4X5DX"))
        assertEquals("4X5DX", CallsignHelper.extractBaseCallsign("4X5DX/AM"))
        assertEquals("A44A", CallsignHelper.extractBaseCallsign("A44A/M"))
        assertEquals("EA1AR", CallsignHelper.extractBaseCallsign("R/EA1AR"))
    }

    @Test
    fun testMatchesBaseCallsign() {
        assertTrue(CallsignHelper.matchesBaseCallsign("4X4HQ/P", "4X4HQ"))
        assertTrue(CallsignHelper.matchesBaseCallsign("DL/4X4HQ/AM", "4X4HQ"))
        assertTrue(CallsignHelper.matchesBaseCallsign("R/4X4HQ", "4X4HQ"))
        assertTrue(CallsignHelper.matchesBaseCallsign("4X4HQ", "4X4HQ/P"))
        assertTrue(CallsignHelper.matchesBaseCallsign("DL/4X4HQ/AM", "R/4X4HQ"))
        org.junit.Assert.assertFalse(CallsignHelper.matchesBaseCallsign("4X4HQ", "4X5DX"))
    }

    @Test
    fun testFindMatchingPreviousQsos() {
        val qso1 = com.example.data.Qso(id = 1, callsign = "4X4HQ", startDate = 1000L)
        val qso2 = com.example.data.Qso(id = 2, callsign = "DL/4X4HQ/AM", startDate = 2000L)
        val qso3 = com.example.data.Qso(id = 3, callsign = "4X5DX", startDate = 3000L)
        val list = listOf(qso1, qso2, qso3)

        val matches = CallsignHelper.findMatchingPreviousQsos("R/4X4HQ", list)
        assertEquals(2, matches.size)
        assertEquals("DL/4X4HQ/AM", matches[0].callsign)
        assertEquals("4X4HQ", matches[1].callsign)
    }

    @Test
    fun testExtractBaseCallsign_standardAndModifiers() {
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("4X4HQ"))
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("4X4HQ/P"))
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("4X4HQ/M"))
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("4X4HQ/MM"))
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("4X4HQ/QRP"))
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("W6/4X4HQ"))
        assertEquals("W1AW", CallsignHelper.extractBaseCallsign("W1AW"))
        assertEquals("W1AW", CallsignHelper.extractBaseCallsign("KH6/W1AW/P"))
    }
}
