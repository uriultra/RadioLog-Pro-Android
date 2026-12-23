package com.example.network

import android.util.Log
import com.example.util.CallsignHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

data class TelnetClusterNode(
    val host: String,
    val port: Int,
    val name: String
)

data class ParsedSpotLine(
    val spot: DxSpot,
    val isHistoryLine: Boolean
)

sealed class SpotPostResult {
    data class Success(val confirmedSpot: DxSpot?) : SpotPostResult()
    data class Failure(val reason: String) : SpotPostResult()
}

object DxClusterService {
    private const val TAG = "DxClusterService"

    private fun logD(msg: String) {
        try { Log.d(TAG, msg) } catch (_: Throwable) {}
    }

    private fun logW(msg: String) {
        try { Log.w(TAG, msg) } catch (_: Throwable) {}
    }

    // Verified global live-streaming nodes: AI9T CC-Cluster first (healthy 21d uptime, carries self-spots,
    // full DXWatch parity), followed by healthy DXSpider nodes (WA9PIE demoted due to OOM fork errors).
    val DEFAULT_NODES = listOf(
        TelnetClusterNode("dxc.ai9t.com", 7300, "AI9T CC-Cluster"),
        TelnetClusterNode("dxc.w1nr.net", 7300, "W1NR DXSpider"),
        TelnetClusterNode("w3lpl.net", 7373, "W3LPL DXSpider"),
        TelnetClusterNode("sk3w.se", 8000, "SK3W DXSpider"),
        TelnetClusterNode("dxcluster.pl", 7300, "SR4DXC DXSpider"),
        TelnetClusterNode("dxc.wa9pie.net", 8000, "WA9PIE DXSpider"),
        TelnetClusterNode("w3lpl.net", 23, "W3LPL DXSpider")
    )

    // Dedicated open no-registration posting nodes (CC-Cluster first), isolated from the live stream.
    val SPOT_POST_NODES = listOf(
        TelnetClusterNode("dxspots.com", 7300, "AE5E CC-Cluster"),
        TelnetClusterNode("dxc.ai9t.com", 7300, "AI9T CC-Cluster"),
        TelnetClusterNode("dxspots.com", 23, "AE5E CC-Cluster"),
        TelnetClusterNode("dxc.w1nr.net", 7300, "W1NR DXSpider"),
        TelnetClusterNode("dxcluster.pl", 7300, "SR4DXC DXSpider"),
        TelnetClusterNode("w3lpl.net", 7373, "W3LPL DXSpider"),
        TelnetClusterNode("dxc.wa9pie.net", 8000, "WA9PIE DXSpider")
    )

    private val idCounter = AtomicLong(System.currentTimeMillis())

    fun nextSpotId(): Long = idCounter.incrementAndGet()

    fun isCcClusterNode(node: TelnetClusterNode): Boolean =
        node.name.contains("CC-Cluster", ignoreCase = true)

    fun shDxCommand(node: TelnetClusterNode, limit: Int): String =
        if (isCcClusterNode(node)) "SH/DX/$limit\r\n" else "SH/DX $limit\r\n"

    // Standard Live DX spot pattern:
    // "DX de <DE_CALL>:  <FREQ>  <DX_CALL>  [<COMMENTS>]  <TIME>Z [<GRID>]"
    private val liveSpotRegex = Regex(
        """^DX\s+de\s+([A-Za-z0-9\-\#\/@]+):\s+([\d\.]+)\s+([A-Za-z0-9\-\/@]+)\s+(?:(.*?)\s+)?(\d{4}Z)(?:\s+([A-Za-z0-9]{4,6}))?.*$""",
        RegexOption.IGNORE_CASE
    )

    // Standard SH/DX spot pattern:
    // "  <FREQ>  <DX_CALL>  <DATE> <TIME>Z  <COMMENTS>  <<DE_CALL>>"
    private val shDxSpotRegex = Regex(
        """^\s*([\d\.]+)\s+([A-Za-z0-9\-\/@]+)\s+(?:[\w\-]+\s+)?(\d{4}Z)\s+(.*?)\s*<([A-Za-z0-9\-\#\/@]+)>.*$""",
        RegexOption.IGNORE_CASE
    )

    fun parseSpotLineDetailed(line: String): ParsedSpotLine? {
        val trimmed = line.replace("\u0007", "").trimEnd()
        if (trimmed.isBlank()) return null

        val liveMatch = liveSpotRegex.find(trimmed)
        if (liveMatch != null) {
            val deCall = liveMatch.groupValues[1].removeSuffix("-@")
            val rawFreq = liveMatch.groupValues[2]
            val freq = rawFreq.toDoubleOrNull() ?: return null
            val dxCall = liveMatch.groupValues[3].removeSuffix("-@")
            val info = liveMatch.groupValues[4].trim()
            val rawTime = liveMatch.groupValues[5]
            val formattedTime = formatClusterTime(rawTime)
            val baseCall = CallsignHelper.extractBaseCallsign(dxCall)
            val country = getPrefixData(baseCall)["country"] ?: ""

            return ParsedSpotLine(
                spot = DxSpot(
                    id = idCounter.incrementAndGet(),
                    deCall = deCall,
                    dxCall = dxCall,
                    frequency = freq,
                    rawFrequency = rawFreq,
                    time = formattedTime,
                    info = info,
                    dxCountry = country
                ),
                isHistoryLine = false
            )
        }

        val shDxMatch = shDxSpotRegex.find(trimmed)
        if (shDxMatch != null) {
            val rawFreq = shDxMatch.groupValues[1]
            val freq = rawFreq.toDoubleOrNull() ?: return null
            val dxCall = shDxMatch.groupValues[2].removeSuffix("-@")
            val rawTime = shDxMatch.groupValues[3]
            val info = shDxMatch.groupValues[4].trim()
            val deCall = shDxMatch.groupValues[5].removeSuffix("-@")
            val formattedTime = formatClusterTime(rawTime)
            val baseCall = CallsignHelper.extractBaseCallsign(dxCall)
            val country = getPrefixData(baseCall)["country"] ?: ""

            return ParsedSpotLine(
                spot = DxSpot(
                    id = idCounter.incrementAndGet(),
                    deCall = deCall,
                    dxCall = dxCall,
                    frequency = freq,
                    rawFrequency = rawFreq,
                    time = formattedTime,
                    info = info,
                    dxCountry = country
                ),
                isHistoryLine = true
            )
        }

        return null
    }

    fun parseSpotLine(line: String): DxSpot? = parseSpotLineDetailed(line)?.spot

    fun formatClusterTime(rawTime: String): String {
        val digits = rawTime.filter { it.isDigit() }
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        return if (digits.length >= 6) {
            "${digits.substring(0, 2)}:${digits.substring(2, 4)}:${digits.substring(4, 6)} UTC"
        } else if (digits.length >= 4) {
            val hh = digits.substring(0, 2)
            val mm = digits.substring(2, 4)
            val curHh = String.format(Locale.US, "%02d", cal.get(java.util.Calendar.HOUR_OF_DAY))
            val curMm = String.format(Locale.US, "%02d", cal.get(java.util.Calendar.MINUTE))
            val ss = if (hh == curHh && mm == curMm) {
                String.format(Locale.US, "%02d", cal.get(java.util.Calendar.SECOND))
            } else {
                "00"
            }
            "$hh:$mm:$ss UTC"
        } else {
            val curHh = String.format(Locale.US, "%02d", cal.get(java.util.Calendar.HOUR_OF_DAY))
            val curMm = String.format(Locale.US, "%02d", cal.get(java.util.Calendar.MINUTE))
            val curSs = String.format(Locale.US, "%02d", cal.get(java.util.Calendar.SECOND))
            "$curHh:$curMm:$curSs UTC"
        }
    }

    /**
     * Strips CR, LF, and ASCII control characters from Telnet-bound tokens so user input
     * cannot inject additional Telnet commands into a cluster session.
     */
    fun sanitizeTelnetField(value: String, maxLength: Int = 60, allowSpaces: Boolean = true): String {
        val cleaned = buildString(value.length) {
            for (ch in value) {
                if (ch == '\r' || ch == '\n' || ch.code < 0x20 || ch.code == 0x7F) {
                    if (allowSpaces) append(' ')
                } else if (allowSpaces || !ch.isWhitespace()) {
                    append(ch)
                }
            }
        }
        return cleaned.trim().replace(Regex("\\s+"), if (allowSpaces) " " else "").take(maxLength)
    }

    /**
     * Normalizes a callsign for DXSpider Telnet login by stripping portable/country modifiers
     * (e.g. "4X5DX/P" -> "4X5DX", "HB9/4X5DX" -> "4X5DX"), since DXSpider rejects slash logins.
     */
    fun normalizeLoginCallsign(raw: String): String {
        val sanitized = sanitizeTelnetField(raw, maxLength = 20, allowSpaces = false).uppercase(Locale.US)
        if (sanitized.isBlank()) return ""
        val base = CallsignHelper.extractBaseCallsign(sanitized).uppercase(Locale.US)
        return base.ifBlank { sanitized }
    }

    fun isLoginRejectionLine(text: String): Boolean {
        val lower = text.lowercase(Locale.US)
        return lower.contains("invalid callsign") ||
            lower.contains("temporarily delayed") ||
            lower.contains("banned") ||
            lower.contains("not allowed") ||
            lower.contains("disconnected") ||
            (lower.contains("sorry") && (lower.contains("callsign") || lower.contains("login") || lower.contains("denied")))
    }

    fun isClusterPromptLine(text: String): Boolean {
        val lower = text.lowercase(Locale.US).trim()
        if (lower.isEmpty()) return false
        return lower.contains("dxspider >") ||
            lower.contains("dxspider>") ||
            lower.contains("ccc >") ||
            lower.contains("ccc>") ||
            lower.contains("arc6>") ||
            (lower.contains(" de ") && lower.endsWith(">"))
    }

    fun extractSpotRejectionReason(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("DX de ", ignoreCase = true)) return null
        val lower = trimmed.lowercase(Locale.US)
        return when {
            lower.contains("not in band") || lower.contains("invalid frequency") ->
                "Frequency is not in an amateur radio band."
            lower.contains("need to be registered") || lower.contains("not registered") || lower.contains("must be registered") ->
                "This cluster node requires callsign registration to post spots."
            lower.contains("duplicate") || lower.contains("dupe") ->
                "This spot was already posted recently (duplicate)."
            lower.contains("too soon") -> "Please wait a moment before posting another spot."
            lower.contains("usage: dx") || lower.contains("need a callsign") ->
                "Invalid spot format. Please check the frequency and callsigns."
            lower.contains("invalid") || lower.contains("bad ") ->
                trimmed.take(120)
            lower.contains("error -") ||
                lower.contains("error:") ||
                lower.contains("rejected") ||
                lower.contains("sorry") ||
                lower.contains("not allowed") ||
                lower.contains("denied") ||
                lower.contains("ignored") ||
                lower.contains("cannot") ||
                lower.contains("unknown command") ||
                lower.contains("temporarily delayed") ||
                lower.contains("banned") -> trimmed.take(120)
            else -> null
        }
    }

    fun isNodePolicyRejection(reason: String): Boolean {
        val lower = reason.lowercase(Locale.US)
        return lower.contains("registr") ||
            lower.contains("not allowed") ||
            lower.contains("delayed") ||
            lower.contains("banned") ||
            lower.contains("unknown command") ||
            lower.contains("denied")
    }

    internal fun readUntilLoginPrompt(reader: BufferedReader, timeoutMs: Int): String {
        val promptBuffer = StringBuilder()
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            if (reader.ready()) {
                val ch = reader.read()
                if (ch == -1) break
                promptBuffer.append(ch.toChar())
                val lower = promptBuffer.toString().lowercase(Locale.US)
                if (lower.contains("login:") || lower.contains("call:") || lower.contains("callsign:") || lower.contains("enter your call")) {
                    val drainEnd = System.currentTimeMillis() + 80L
                    while (System.currentTimeMillis() < drainEnd) {
                        if (reader.ready()) {
                            val ch2 = reader.read()
                            if (ch2 == -1) break
                            promptBuffer.append(ch2.toChar())
                        } else {
                            Thread.sleep(15)
                        }
                    }
                    break
                }
            } else {
                Thread.sleep(40)
            }
        }
        return promptBuffer.toString()
    }

    internal fun awaitLoginAcceptance(reader: BufferedReader, timeoutMs: Int = 2500): Boolean {
        val startTime = System.currentTimeMillis()
        val lineBuf = StringBuilder()
        var sawWelcome = false
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            if (reader.ready()) {
                val ch = reader.read()
                if (ch == -1) return false
                val c = ch.toChar()
                if (c == '\n' || c == '\r') {
                    val line = lineBuf.toString().trim()
                    lineBuf.setLength(0)
                    if (line.isNotEmpty()) {
                        if (isLoginRejectionLine(line)) return false
                        if (isClusterPromptLine(line)) return true
                        val lower = line.lowercase(Locale.US)
                        if (lower.contains("hello") || lower.contains("welcome") || lower.contains("dxspider") || lower.contains("please enter your name")) {
                            sawWelcome = true
                        }
                    }
                } else {
                    lineBuf.append(c)
                    val partial = lineBuf.toString()
                    if (isLoginRejectionLine(partial)) return false
                    if (isClusterPromptLine(partial)) return true
                }
            } else {
                if (sawWelcome && (System.currentTimeMillis() - startTime) > 1600) {
                    return true
                }
                Thread.sleep(40)
            }
        }
        val tail = lineBuf.toString()
        if (tail.isNotBlank() && isLoginRejectionLine(tail)) return false
        return sawWelcome || isClusterPromptLine(tail)
    }

    private fun timeSortKey(spot: DxSpot): Int {
        val digits = spot.time?.filter { it.isDigit() }.orEmpty()
        return digits.take(6).padEnd(6, '0').toIntOrNull() ?: 0
    }

    internal fun isOlderThanWrapAware(first: DxSpot, last: DxSpot): Boolean {
        val t1 = timeSortKey(first)
        val t2 = timeSortKey(last)
        if (t1 == t2) return false
        // Handle UTC midnight wrap (e.g. 23:55 vs 00:05)
        val diff = t2 - t1
        return diff in 1..43_0000
    }

    private val spotDateRegex = Regex("""(\d{1,2}-[A-Za-z]{3}-\d{4})""")

    internal fun isSpotLineFromTodayUtc(rawLine: String, nowUtc: java.util.Calendar = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))): Boolean {
        val match = spotDateRegex.find(rawLine) ?: return true
        val dateToken = match.groupValues[1]
        val sdf = java.text.SimpleDateFormat("d-MMM-yyyy", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val parsed = try {
            sdf.parse(dateToken) ?: return true
        } catch (_: Exception) {
            return true
        }
        val spotCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            time = parsed
        }
        return spotCal.get(java.util.Calendar.YEAR) == nowUtc.get(java.util.Calendar.YEAR) &&
            spotCal.get(java.util.Calendar.DAY_OF_YEAR) == nowUtc.get(java.util.Calendar.DAY_OF_YEAR)
    }

    internal fun spotAgeMinutesUtc(rawTime: String?, nowUtc: java.util.Calendar = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))): Int? {
        val digits = rawTime?.filter { it.isDigit() }.orEmpty()
        if (digits.length < 4) return null
        val hh = digits.substring(0, 2).toIntOrNull() ?: return null
        val mm = digits.substring(2, 4).toIntOrNull() ?: return null
        val spotTotalMin = hh * 60 + mm
        val nowTotalMin = nowUtc.get(java.util.Calendar.HOUR_OF_DAY) * 60 + nowUtc.get(java.util.Calendar.MINUTE)
        var diff = nowTotalMin - spotTotalMin
        if (diff < -720) diff += 1440
        if (diff > 720) diff -= 1440
        return diff
    }

    /**
     * Connects to a global DXSpider Telnet cluster node, verifies login, queries recent spots
     * via SH/DX, preserves newest-first order (matching DXWatch & Holy Cluster), and disconnects.
     */
    suspend fun fetchSpots(limit: Int = 80, callsign: String = "N0CALL", timeoutMs: Int = 3500): List<DxSpot> = withContext(Dispatchers.IO) {
        val normalized = normalizeLoginCallsign(callsign)
        val cleanCall = if (CallsignHelper.isValidCallsign(normalized) && !normalized.equals("N0CALL", ignoreCase = true)) {
            normalized
        } else {
            "N0CALL-${(10..99).random()}"
        }
        val spots = mutableListOf<DxSpot>()

        for (node in DEFAULT_NODES) {
            var socket: Socket? = null
            try {
                socket = Socket()
                socket.soTimeout = timeoutMs + 1000
                socket.connect(InetSocketAddress(node.host, node.port), timeoutMs)

                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
                val writer = PrintWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.ISO_8859_1), true)

                readUntilLoginPrompt(reader, timeoutMs)

                writer.print("$cleanCall\r\n")
                writer.flush()
                if (writer.checkError() || !awaitLoginAcceptance(reader, 2500)) {
                    continue
                }

                writer.print(shDxCommand(node, limit))
                writer.flush()

                val readStart = System.currentTimeMillis()
                var lastSpotTime = readStart
                while (System.currentTimeMillis() - readStart < 3500) {
                    var readAny = false
                    while (reader.ready()) {
                        val line = reader.readLine() ?: break
                        readAny = true
                        val parsed = parseSpotLineDetailed(line)
                        if (parsed != null) {
                            spots.add(parsed.spot)
                            lastSpotTime = System.currentTimeMillis()
                        } else if (spots.isNotEmpty() && isClusterPromptLine(line)) {
                            lastSpotTime = 0L
                            break
                        }
                    }
                    if (lastSpotTime == 0L) break
                    if (spots.isNotEmpty() && !readAny && (System.currentTimeMillis() - lastSpotTime) > 500) {
                        break
                    }
                    Thread.sleep(60)
                }

                try {
                    writer.print("QUIT\r\n")
                    writer.flush()
                } catch (_: Exception) {}

                if (spots.isNotEmpty()) {
                    break
                }
            } catch (e: Exception) {
                logW("Failed fetching spots from ${node.host}:${node.port}: ${e.message}")
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {}
            }
        }

        val ordered = if (spots.size >= 2 && isOlderThanWrapAware(spots.first(), spots.last())) {
            spots.asReversed()
        } else {
            spots
        }
        ordered.distinctBy { "${it.dxCall?.uppercase(Locale.US)}_${String.format(Locale.US, "%.1f", it.frequency)}_${it.time}" }
    }

    /**
     * Connects to a global DXSpider Telnet cluster node, verifies login with the base callsign,
     * sends the DX spot command, and reads server response to confirm success or report exact error.
     */
    suspend fun postSpotDetailed(
        deCall: String,
        dxCall: String,
        frequency: Double,
        info: String,
        excludeHost: String? = null,
        nodes: List<TelnetClusterNode> = SPOT_POST_NODES
    ): SpotPostResult = withContext(Dispatchers.IO) {
        val loginCall = normalizeLoginCallsign(deCall)
        val cleanDx = sanitizeTelnetField(dxCall, maxLength = 20, allowSpaces = false).uppercase(Locale.US)
        if (loginCall.isBlank() || !CallsignHelper.isValidCallsign(loginCall) || loginCall.equals("N0CALL", ignoreCase = true)) {
            return@withContext SpotPostResult.Failure("Please enter a valid callsign (DE).")
        }
        if (cleanDx.isBlank()) {
            return@withContext SpotPostResult.Failure("Please enter a valid DX callsign.")
        }

        val orderedNodes = if (excludeHost != null) {
            nodes.filterNot { it.host.equals(excludeHost, ignoreCase = true) }
                .ifEmpty { nodes }
        } else {
            nodes
        }

        val formattedFreq = String.format(Locale.US, "%.1f", frequency)
        val comment = sanitizeTelnetField(info, maxLength = 60, allowSpaces = true)
        val cmd = if (comment.isNotBlank()) {
            "DX $formattedFreq $cleanDx $comment\r\n"
        } else {
            "DX $formattedFreq $cleanDx\r\n"
        }

        var lastError: String? = null

        for (node in orderedNodes) {
            var socket: Socket? = null
            try {
                socket = Socket()
                socket.soTimeout = 3500
                socket.connect(InetSocketAddress(node.host, node.port), 3500)

                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
                val writer = PrintWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.ISO_8859_1), true)

                readUntilLoginPrompt(reader, 3500)

                writer.print("$loginCall\r\n")
                writer.flush()
                if (writer.checkError() || !awaitLoginAcceptance(reader, 2500)) {
                    lastError = "Node ${node.name} rejected login."
                    continue
                }

                // Drain any remaining greeting lines/prompts briefly before posting
                Thread.sleep(300)
                while (reader.ready()) {
                    if (reader.read() == -1) break
                }

                writer.print(cmd)
                writer.flush()
                if (writer.checkError()) {
                    lastError = "Connection error while sending spot."
                    continue
                }

                val readStart = System.currentTimeMillis()
                var promptSeenAt = 0L
                var echoedSpot: DxSpot? = null
                val lineBuf = StringBuilder()

                while (System.currentTimeMillis() - readStart < 3000) {
                    if (reader.ready()) {
                        val ch = reader.read()
                        if (ch == -1) break
                        val c = ch.toChar()
                        if (c == '\n' || c == '\r') {
                            val line = lineBuf.toString().trim()
                            lineBuf.setLength(0)
                            if (line.isNotEmpty()) {
                                val parsed = parseSpotLineDetailed(line)
                                if (parsed != null && !parsed.isHistoryLine &&
                                    parsed.spot.dxCall.equals(cleanDx, ignoreCase = true) &&
                                    abs((parsed.spot.frequency ?: 0.0) - frequency) < 2.0 &&
                                    CallsignHelper.extractBaseCallsign(parsed.spot.deCall.orEmpty()).equals(loginCall, ignoreCase = true)
                                ) {
                                    echoedSpot = parsed.spot
                                    break
                                }
                                val rejection = extractSpotRejectionReason(line)
                                if (rejection != null) {
                                    if (!isNodePolicyRejection(rejection)) {
                                        try {
                                            writer.print("QUIT\r\n")
                                            writer.flush()
                                        } catch (_: Exception) {}
                                        return@withContext SpotPostResult.Failure(rejection)
                                    }
                                    lastError = rejection
                                    promptSeenAt = -1L
                                    break
                                }
                                if (isClusterPromptLine(line) && promptSeenAt == 0L) {
                                    promptSeenAt = System.currentTimeMillis()
                                }
                            }
                        } else {
                            lineBuf.append(c)
                            val partial = lineBuf.toString()
                            if (isClusterPromptLine(partial) && promptSeenAt == 0L) {
                                promptSeenAt = System.currentTimeMillis()
                            }
                        }
                    } else {
                        if (promptSeenAt > 0L && (System.currentTimeMillis() - promptSeenAt) >= 1200L) {
                            break
                        }
                        Thread.sleep(40)
                    }
                }

                // Never treat a bare prompt as confirmed success: verify via callsign lookup on CC-Cluster
                // (or SH/DX 10 on DXSpider) so both fresh landings and silent duplicate suppressions are detected.
                var recentDuplicateDetected = false
                if (echoedSpot == null && promptSeenAt > 0L) {
                    val verifyCmd = if (isCcClusterNode(node)) "SH/DX $cleanDx\r\n" else "SH/DX 10\r\n"
                    writer.print(verifyCmd)
                    writer.flush()
                    if (!writer.checkError()) {
                        val verifyStart = System.currentTimeMillis()
                        var lastSpotAt = 0L
                        var promptAfterOutput = false
                        var sawSearchEnded = false
                        val verifyBuf = StringBuilder()
                        val matchingSpots = mutableListOf<Pair<String, DxSpot>>()
                        while (System.currentTimeMillis() - verifyStart < 2500L) {
                            if (reader.ready()) {
                                val ch = reader.read()
                                if (ch == -1) break
                                val c = ch.toChar()
                                if (c == '\n' || c == '\r') {
                                    val line = verifyBuf.toString().trim()
                                    verifyBuf.setLength(0)
                                    if (line.isNotEmpty()) {
                                        val parsed = parseSpotLineDetailed(line)
                                        if (parsed != null) {
                                            lastSpotAt = System.currentTimeMillis()
                                            if (parsed.spot.dxCall.equals(cleanDx, ignoreCase = true) &&
                                                abs((parsed.spot.frequency ?: 0.0) - frequency) < 2.0 &&
                                                CallsignHelper.extractBaseCallsign(parsed.spot.deCall.orEmpty()).equals(loginCall, ignoreCase = true)
                                            ) {
                                                matchingSpots.add(line to parsed.spot)
                                            }
                                        } else {
                                            if (line.contains("search ended", ignoreCase = true)) {
                                                sawSearchEnded = true
                                            }
                                            if ((lastSpotAt > 0L || sawSearchEnded) && isClusterPromptLine(line)) {
                                                promptAfterOutput = true
                                                break
                                            }
                                        }
                                    }
                                } else {
                                    verifyBuf.append(c)
                                    if ((lastSpotAt > 0L || sawSearchEnded) && isClusterPromptLine(verifyBuf.toString())) {
                                        promptAfterOutput = true
                                        break
                                    }
                                }
                            } else {
                                if (promptAfterOutput || (lastSpotAt > 0L && (System.currentTimeMillis() - lastSpotAt) >= 500L)) {
                                    break
                                }
                                Thread.sleep(40)
                            }
                        }

                        if (matchingSpots.isNotEmpty()) {
                            val nowUtc = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
                            val freshOrDup = matchingSpots.asReversed().firstOrNull { (rawLine, spot) ->
                                isSpotLineFromTodayUtc(rawLine, nowUtc) &&
                                    (spotAgeMinutesUtc(spot.time, nowUtc)?.let { it in -1..60 } == true)
                            }
                            if (freshOrDup != null) {
                                val ageMin = spotAgeMinutesUtc(freshOrDup.second.time, nowUtc)
                                if (ageMin != null && ageMin in -1..1) {
                                    echoedSpot = freshOrDup.second
                                } else if (ageMin != null && ageMin in 2..60) {
                                    recentDuplicateDetected = true
                                }
                            }
                        }
                    }
                }

                try {
                    writer.print("QUIT\r\n")
                    writer.flush()
                } catch (_: Exception) {}

                if (promptSeenAt == -1L) {
                    continue
                }
                if (echoedSpot != null) {
                    logD("Spot for $cleanDx confirmed via ${node.host}:${node.port}")
                    return@withContext SpotPostResult.Success(echoedSpot)
                }
                if (recentDuplicateDetected) {
                    logD("Duplicate spot for $cleanDx suppressed by ${node.host}:${node.port}")
                    return@withContext SpotPostResult.Failure("This spot was already posted recently (duplicate).")
                }
                logW("Node ${node.host}:${node.port} did not confirm spot for $cleanDx; trying next node")
                lastError = lastError ?: "Node ${node.name} did not confirm the spot."
            } catch (e: Exception) {
                logW("Failed to post spot to ${node.host}:${node.port}: ${e.message}")
                lastError = "Failed to connect to ${node.name}."
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {}
            }
        }
        SpotPostResult.Failure(lastError ?: "Failed to publish spot to DX cluster. Please try again.")
    }

    suspend fun postSpot(
        deCall: String,
        dxCall: String,
        frequency: Double,
        info: String
    ): Boolean = postSpotDetailed(deCall, dxCall, frequency, info) is SpotPostResult.Success
}
