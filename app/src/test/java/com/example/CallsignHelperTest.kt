package com.example

import com.example.util.CallsignHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class CallsignHelperTest {

    @Test
    fun testExtractBaseCallsign_userExamples() {
        assertEquals("4X4HQ", CallsignHelper.extractBaseCallsign("DL/4X4HQ/P"))
        assertEquals("4X5DX", CallsignHelper.extractBaseCallsign("DL/4X5DX"))
        assertEquals("4X5DX", CallsignHelper.extractBaseCallsign("4X5DX/AM"))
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
