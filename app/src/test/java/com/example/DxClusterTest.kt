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

    @Test
    fun testClusterStagesIncomingSpotsAndRefreshesOnlyOnFlush() {
        val vm = com.example.ui.DxClusterViewModel(autoStart = false)
        val spot1 = DxSpot(id = 1L, deCall = "K3LR", dxCall = "W1AW", frequency = 14025.0, time = "12:00:00 UTC", info = "CW")
        val spot2 = DxSpot(id = 2L, deCall = "W3LPL", dxCall = "DL1AA", frequency = 7074.0, time = "12:01:00 UTC", info = "FT8")
        val spot3 = DxSpot(id = 3L, deCall = "N1MM", dxCall = "JA1XYZ", frequency = 21074.0, time = "12:02:00 UTC", info = "FT8")

        vm.addIncomingSpot(spot1)
        assertEquals(0, vm.spots.value.size)

        vm.flushStagedSpots()
        assertEquals(1, vm.spots.value.size)
        assertEquals("W1AW", vm.spots.value.first().dxCall)

        // Subsequent incoming reports must stay staged until the next 5-second flush
        vm.addIncomingSpot(spot2)
        vm.addIncomingSpot(spot3)
        assertEquals(1, vm.spots.value.size)

        vm.flushStagedSpots()
        assertEquals(3, vm.spots.value.size)
        assertEquals("JA1XYZ", vm.spots.value[0].dxCall)
        assertEquals("DL1AA", vm.spots.value[1].dxCall)
        assertEquals("W1AW", vm.spots.value[2].dxCall)
    }

    @Test
    fun testNormalizeLoginCallsignStripsPortableModifiers() {
        assertEquals("4X5DX", DxClusterService.normalizeLoginCallsign("4X5DX/P"))
        assertEquals("4X5DX", DxClusterService.normalizeLoginCallsign("HB9/4X5DX"))
        assertEquals("4X5DX", DxClusterService.normalizeLoginCallsign("4x5dx"))
        assertEquals("K1ABC", DxClusterService.normalizeLoginCallsign("K1ABC/M\r\nQUIT"))
    }

    @Test
    fun testParseLiveSpotWithEmptyCommentAndHyphenCallsign() {
        val line = "DX de W3LPL-2:   14074.0  K1ABC/P      1829Z"
        val parsed = DxClusterService.parseSpotLineDetailed(line)
        assertNotNull(parsed)
        assertEquals(false, parsed?.isHistoryLine)
        assertEquals("W3LPL-2", parsed?.spot?.deCall)
        assertEquals("K1ABC/P", parsed?.spot?.dxCall)
        assertEquals(14074.0, parsed?.spot?.frequency ?: 0.0, 0.01)
        assertEquals("", parsed?.spot?.info)
    }

    @Test
    fun testHistorySpotsPreserveNewestFirstOrderAndLiveSpotsPrependOnTop() {
        val vm = com.example.ui.DxClusterViewModel(autoStart = false)
        // DXSpider SH/DX emits newest spot first
        val newestHist = DxClusterService.parseSpotLineDetailed(" 14200.0  VE2DM       22-Dec-2026 1829Z  WWFF      <VE2DM>")!!
        val midHist = DxClusterService.parseSpotLineDetailed("  3790.0  OH7WP       22-Dec-2026 1828Z  Tnx       <VK2EFM>")!!
        val oldHist = DxClusterService.parseSpotLineDetailed("  7002.0  5H3DX       22-Dec-2026 1827Z  CCC 5H*   <IZ7DJS>")!!
        assertEquals(true, newestHist.isHistoryLine)

        vm.addIncomingHistorySpot(newestHist.spot)
        vm.addIncomingHistorySpot(midHist.spot)
        vm.addIncomingHistorySpot(oldHist.spot)
        vm.flushStagedSpots()

        assertEquals(3, vm.spots.value.size)
        assertEquals("VE2DM", vm.spots.value[0].dxCall)
        assertEquals("OH7WP", vm.spots.value[1].dxCall)
        assertEquals("5H3DX", vm.spots.value[2].dxCall)

        // Live spot arriving after history must sit above history at index 0
        val live = DxClusterService.parseSpotLineDetailed("DX de W1AW:      21025.0  DL1XYZ       CW        1830Z")!!
        assertEquals(false, live.isHistoryLine)
        vm.addIncomingSpot(live.spot)
        vm.flushStagedSpots()
        assertEquals("DL1XYZ", vm.spots.value[0].dxCall)
        assertEquals("VE2DM", vm.spots.value[1].dxCall)
    }

    @Test
    fun testSpotAndLoginRejectionDetection() {
        assertEquals(true, DxClusterService.isLoginRejectionLine("Sorry 4X5DX/P is an invalid callsign"))
        assertEquals(true, DxClusterService.isLoginRejectionLine("Login temporarily delayed; retry in 390 seconds."))
        assertEquals(false, DxClusterService.isLoginRejectionLine("4X5DX de W3LPL 22-Dec-2026 1835Z dxspider >"))
        assertEquals(true, DxClusterService.isClusterPromptLine("4X5DX de W3LPL 22-Dec-2026 1835Z dxspider >"))

        val outOfBand = DxClusterService.extractSpotRejectionReason("Frequency 1000 not in band (see show/band); usage: DX")
        assertNotNull(outOfBand)
        assertEquals(false, DxClusterService.isNodePolicyRejection(outOfBand!!))

        val regReq = DxClusterService.extractSpotRejectionReason("Sorry, you need to be registered (SP G1TLH to register)")
        assertNotNull(regReq)
        assertEquals(true, DxClusterService.isNodePolicyRejection(regReq!!))

        val dup = DxClusterService.extractSpotRejectionReason("Spot rejected - duplicate spot")
        assertNotNull(dup)
        assertEquals(false, DxClusterService.isNodePolicyRejection(dup!!))

        // Normal live spot line must never be treated as a rejection
        assertEquals(null, DxClusterService.extractSpotRejectionReason("DX de W1AW: 14074.0 K1ABC sorry dup test 1835Z"))
    }

    @Test
    fun testParseBelAndEmbeddedAngleBracketsFromWa9pie() {
        val belLive = DxClusterService.parseSpotLineDetailed(
            "DX de RU4F:       3520.0  SV9MBH                                      1851Z\u0007\u0007"
        )
        assertNotNull(belLive)
        assertEquals(false, belLive?.isHistoryLine)
        assertEquals("RU4F", belLive?.spot?.deCall)
        assertEquals("SV9MBH", belLive?.spot?.dxCall)
        assertEquals(3520.0, belLive?.spot?.frequency ?: 0.0, 0.01)
        assertEquals("18:51:00 UTC", belLive?.spot?.time)

        val cn8ns = DxClusterService.parseSpotLineDetailed(
            "   7074.2 CN8NS       22-Dec-2026 1849Z IM98PG< >IM63 FT8 FT8  Sent: <EA5BCO>"
        )
        assertNotNull(cn8ns)
        assertEquals(true, cn8ns?.isHistoryLine)
        assertEquals("CN8NS", cn8ns?.spot?.dxCall)
        assertEquals("EA5BCO", cn8ns?.spot?.deCall)
        assertEquals("IM98PG< >IM63 FT8 FT8  Sent:", cn8ns?.spot?.info)

        val zs6hon = DxClusterService.parseSpotLineDetailed(
            "  21074.0 ZS6HON      22-Dec-2026 1848Z FT8 tu helgard for 5band qso G<HZ1BH>"
        )
        assertNotNull(zs6hon)
        assertEquals("ZS6HON", zs6hon?.spot?.dxCall)
        assertEquals("HZ1BH", zs6hon?.spot?.deCall)
        assertEquals("FT8 tu helgard for 5band qso G", zs6hon?.spot?.info)

        val wb0sft = DxClusterService.parseSpotLineDetailed(
            "  14074.0 WB0SFT      22-Dec-2026 1848Z SP4 Davis SP Event wb0sft.org<KC0VYS>"
        )
        assertNotNull(wb0sft)
        assertEquals("WB0SFT", wb0sft?.spot?.dxCall)
        assertEquals("KC0VYS", wb0sft?.spot?.deCall)
        assertEquals("SP4 Davis SP Event wb0sft.org", wb0sft?.spot?.info)
    }

    @Test
    fun testCcClusterPromptRejectionAndHistoryPreservesNewerLiveSpots() {
        assertEquals(true, DxClusterService.isClusterPromptLine("4X5DX de AE5E 23-Dec-2026 0615Z   CCC >"))
        assertEquals(true, DxClusterService.isClusterPromptLine("4X5DX de ND4X 23-Dec-2026 0615Z   CCC>"))

        val invalidFreq = DxClusterService.extractSpotRejectionReason("Error - invalid frequency")
        assertEquals("Frequency is not in an amateur radio band.", invalidFreq)
        assertEquals(false, DxClusterService.isNodePolicyRejection(invalidFreq!!))

        assertEquals(
            listOf("dxspots.com", "dxc.ai9t.com"),
            DxClusterService.SPOT_POST_NODES.take(2).map { it.host }
        )
        assertEquals(
            "dxc.ai9t.com",
            DxClusterService.DEFAULT_NODES.first().host
        )
        assertEquals("SH/DX/60\r\n", DxClusterService.shDxCommand(DxClusterService.DEFAULT_NODES.first(), 60))
        assertEquals("SH/DX 60\r\n", DxClusterService.shDxCommand(com.example.network.TelnetClusterNode("dxc.w1nr.net", 7300, "W1NR DXSpider"), 60))

        // Verify CC-Cluster oldest-first history reverses cleanly to newest-first
        val vmCc = com.example.ui.DxClusterViewModel(autoStart = false)
        val oldestCc = DxClusterService.parseSpotLineDetailed("  7074.0  DL1OLD      23-Dec-2026 0700Z  FT8        <W3LPL>")!!
        val newestCc = DxClusterService.parseSpotLineDetailed(" 14074.0  K1NEW       23-Dec-2026 0714Z  FT8        <HB9BQP>")!!
        vmCc.addIncomingHistorySpot(oldestCc.spot)
        vmCc.addIncomingHistorySpot(newestCc.spot)
        vmCc.flushStagedSpots()
        assertEquals("K1NEW", vmCc.spots.value[0].dxCall)
        assertEquals("DL1OLD", vmCc.spots.value[1].dxCall)

        val vm = com.example.ui.DxClusterViewModel(autoStart = false)
        val livePosted = DxClusterService.parseSpotLineDetailed("DX de 4X5DX:     14074.0  K1ABC        FT8        1835Z")!!
        val olderSpot = DxClusterService.parseSpotLineDetailed("  7074.0  DL1XYZ      22-Dec-2026 1830Z  FT8        <W3LPL>")!!
        vm.addIncomingHistorySpot(olderSpot.spot)
        vm.flushStagedSpots()
        vm.addIncomingSpot(livePosted.spot)
        vm.flushStagedSpots()
        assertEquals("K1ABC", vm.spots.value[0].dxCall)

        // Subsequent keepalive SH/DX repeating the older spot must NOT bump it above the newer live/posted spot
        val repeatedOlder = DxClusterService.parseSpotLineDetailed("  7074.0  DL1XYZ      22-Dec-2026 1830Z  FT8        <W3LPL>")!!
        vm.addIncomingHistorySpot(repeatedOlder.spot)
        vm.flushStagedSpots()
        assertEquals("K1ABC", vm.spots.value[0].dxCall)
        assertEquals("DL1XYZ", vm.spots.value[1].dxCall)
    }

    @Test
    fun testPostSpotHandlesDelayedEchoDuplicateSuppressionAndFreshShDxVerification() = kotlinx.coroutines.runBlocking {
        val nowUtc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        val dateFmt = java.text.SimpleDateFormat("d-MMM-yyyy", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val todayStr = dateFmt.format(nowUtc.time)
        val dupCal = (nowUtc.clone() as java.util.Calendar).apply { add(java.util.Calendar.MINUTE, -5) }
        val dupTime = String.format(java.util.Locale.US, "%02d%02dZ", dupCal.get(java.util.Calendar.HOUR_OF_DAY), dupCal.get(java.util.Calendar.MINUTE))
        val dupDateStr = dateFmt.format(dupCal.time)
        val nowTime = String.format(java.util.Locale.US, "%02d%02dZ", nowUtc.get(java.util.Calendar.HOUR_OF_DAY), nowUtc.get(java.util.Calendar.MINUTE))

        fun runMockNode(handler: (String, java.io.PrintWriter) -> Unit): com.example.network.SpotPostResult {
            val server = java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
            val port = server.localPort
            val thread = Thread {
                try {
                    server.accept().use { sock ->
                        val reader = java.io.BufferedReader(java.io.InputStreamReader(sock.getInputStream()))
                        val writer = java.io.PrintWriter(java.io.OutputStreamWriter(sock.getOutputStream()), true)
                        writer.print("Please enter your call: \r\n\r\nlogin: ")
                        writer.flush()
                        reader.readLine()
                        writer.print("Hello Unknown Name.\r\n4X5DX de AE5E $todayStr $nowTime   CCC >\r\n")
                        writer.flush()
                        while (true) {
                            val cmd = reader.readLine() ?: break
                            if (cmd.equals("QUIT", ignoreCase = true)) break
                            handler(cmd, writer)
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    server.close()
                }
            }
            thread.start()
            val node = com.example.network.TelnetClusterNode("127.0.0.1", port, "AE5E CC-Cluster")
            return try {
                kotlinx.coroutines.runBlocking {
                    DxClusterService.postSpotDetailed(
                        deCall = "4X5DX",
                        dxCall = "4X5DX",
                        frequency = 14250.0,
                        info = "test",
                        nodes = listOf(node)
                    )
                }
            } finally {
                thread.join(2000)
            }
        }

        // 1. Echo arriving 800ms after bare prompt must still succeed (old 600ms timeout missed it)
        val delayedResult = runMockNode { cmd, writer ->
            if (cmd.startsWith("DX ")) {
                writer.print("4X5DX de AE5E $todayStr $nowTime   CCC >\r\n")
                writer.flush()
                Thread.sleep(800)
                writer.print("DX de 4X5DX:     14250.0  4X5DX        test                           $nowTime\r\n")
                writer.flush()
            }
        }
        assertEquals(true, delayedResult is com.example.network.SpotPostResult.Success)

        // 2. Silent duplicate drop (bare prompt + SH/DX 4X5DX showing spot from 5 min ago today)
        val dupResult = runMockNode { cmd, writer ->
            when {
                cmd.startsWith("DX ") -> {
                    writer.print("4X5DX de AE5E $todayStr $nowTime   CCC >\r\n")
                    writer.flush()
                }
                cmd.equals("SH/DX 4X5DX", ignoreCase = true) -> {
                    writer.print("Search ended 29-Nov-2026 0215Z\r\n")
                    writer.print(" 14250.0  4X5DX       $dupDateStr $dupTime  test. please ignore       <4X5DX>\r\n")
                    writer.print("4X5DX de AE5E $todayStr $nowTime   CCC >\r\n")
                    writer.flush()
                }
            }
        }
        assertEquals(
            com.example.network.SpotPostResult.Failure("This spot was already posted recently (duplicate)."),
            dupResult
        )

        // 3. Bare prompt + SH/DX 4X5DX showing fresh spot from right now must succeed
        val freshShDxResult = runMockNode { cmd, writer ->
            when {
                cmd.startsWith("DX ") -> {
                    writer.print("4X5DX de AE5E $todayStr $nowTime   CCC >\r\n")
                    writer.flush()
                }
                cmd.equals("SH/DX 4X5DX", ignoreCase = true) -> {
                    writer.print("Search ended 29-Nov-2026 0215Z\r\n")
                    writer.print(" 14250.0  4X5DX       $todayStr $nowTime  test                           <4X5DX>\r\n")
                    writer.print("4X5DX de AE5E $todayStr $nowTime   CCC >\r\n")
                    writer.flush()
                }
            }
        }
        assertEquals(true, freshShDxResult is com.example.network.SpotPostResult.Success)
    }
}
