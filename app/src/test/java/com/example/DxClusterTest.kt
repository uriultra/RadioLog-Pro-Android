package com.example

import com.example.network.DxClusterService
import com.example.network.DxSpot
import com.example.network.formattedFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DxClusterTest {

    @Test
    fun testParseLiveSpotLine() {
        val line = "DX de I1VXV:      7108.0  I1UWF/P      tmba i011im                    1414Z"
        val spot = DxClusterService.parseSpotLine(line)
        assertNotNull(spot)
        assertEquals("I1VXV", spot?.deCall)
        assertEquals("I1UWF/P", spot?.dxCall)
        assertEquals(7108.0, spot?.frequency ?: 0.0, 0.01)
        assertEquals("7108.0", spot?.rawFrequency)
        assertEquals("7108", spot?.formattedFrequency)
        assertEquals("tmba i011im", spot?.info)
    }

    @Test
    fun testParseShDxSpotLine() {
        val line = " 14081.5  UR7FM/MM    29-Oct-2026 1412Z  FT4 OJ77                     <EA9PB>"
        val spot = DxClusterService.parseSpotLine(line)
        assertNotNull(spot)
        assertEquals("EA9PB", spot?.deCall)
        assertEquals("UR7FM/MM", spot?.dxCall)
        assertEquals(14081.5, spot?.frequency ?: 0.0, 0.01)
        assertEquals("14081.5", spot?.rawFrequency)
        assertEquals("14081.5", spot?.formattedFrequency)
        assertEquals("FT4 OJ77", spot?.info)
    }

    @Test
    fun testParseSpotWithoutDecimalInFrequency() {
        val line = "DX de W3LPL:      21250  EA1AR        CQ                              1415Z"
        val spot = DxClusterService.parseSpotLine(line)
        assertNotNull(spot)
        assertEquals("W3LPL", spot?.deCall)
        assertEquals("EA1AR", spot?.dxCall)
        assertEquals(21250.0, spot?.frequency ?: 0.0, 0.01)
        assertEquals("21250", spot?.rawFrequency)
        assertEquals("21250", spot?.formattedFrequency)
    }

    @Test
    fun testFormatSpotFrequencyVariations() {
        assertEquals("21250", DxSpot(frequency = 21250.0, rawFrequency = "21250").formattedFrequency)
        assertEquals("21250", DxSpot(frequency = 21250.0, rawFrequency = "21250.0").formattedFrequency)
        assertEquals("21250", DxSpot(frequency = 21250.0, rawFrequency = null).formattedFrequency)
        assertEquals("14025.5", DxSpot(frequency = 14025.5, rawFrequency = "14025.5").formattedFrequency)
        assertEquals("14025.5", DxSpot(frequency = 14025.5, rawFrequency = null).formattedFrequency)
        assertEquals("14025.52", DxSpot(frequency = 14025.52, rawFrequency = "14025.52").formattedFrequency)
    }
}
