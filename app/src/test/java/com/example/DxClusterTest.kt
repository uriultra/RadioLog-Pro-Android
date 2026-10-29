package com.example

import com.example.network.DxClusterService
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
        assertEquals("FT4 OJ77", spot?.info)
    }
}
