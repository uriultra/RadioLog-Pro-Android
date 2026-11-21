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
import java.util.concurrent.atomic.AtomicLong

data class TelnetClusterNode(
    val host: String,
    val port: Int,
    val name: String
)

object DxClusterService {
    private const val TAG = "DxClusterService"

    // Premier global amateur radio Telnet DX Cluster servers
    val DEFAULT_NODES = listOf(
        TelnetClusterNode("dx.k3lr.com", 23, "K3LR AR-Cluster"),
        TelnetClusterNode("w3lpl.net", 23, "W3LPL DX Cluster"),
        TelnetClusterNode("sk3w.se", 8000, "SK3W DX Cluster")
    )

    private val idCounter = AtomicLong(System.currentTimeMillis())

    // Standard Live DX spot pattern:
    // "DX de <DE_CALL>:  <FREQ>  <DX_CALL>  <COMMENTS>  <TIME>Z [<GRID>]"
    private val liveSpotRegex = Regex(
        """^DX\s+de\s+([A-Za-z0-9\-\#\/]+):\s+([\d\.]+)\s+([A-Za-z0-9\/]+)\s+(.*?)\s+(\d{4}Z)(?:\s+([A-Za-z0-9]{4,6}))?.*$""",
        RegexOption.IGNORE_CASE
    )

    // Standard SH/DX spot pattern:
    // "  <FREQ>  <DX_CALL>  <DATE> <TIME>Z  <COMMENTS>  <<DE_CALL>>"
    private val shDxSpotRegex = Regex(
        """^\s*([\d\.]+)\s+([A-Za-z0-9\/]+)\s+(?:[\w\-]+\s+)?(\d{4}Z)\s+(.*?)\s*<([A-Za-z0-9\-\#\/]+)>.*$""",
        RegexOption.IGNORE_CASE
    )

    fun parseSpotLine(line: String): DxSpot? {
        val trimmed = line.trimEnd()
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

            return DxSpot(
                id = idCounter.incrementAndGet(),
                deCall = deCall,
                dxCall = dxCall,
                frequency = freq,
                rawFrequency = rawFreq,
                time = formattedTime,
                info = info,
                dxCountry = country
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

            return DxSpot(
                id = idCounter.incrementAndGet(),
                deCall = deCall,
                dxCall = dxCall,
                frequency = freq,
                rawFrequency = rawFreq,
                time = formattedTime,
                info = info,
                dxCountry = country
            )
        }

        return null
    }

    fun formatClusterTime(rawTime: String): String {
        val digits = rawTime.filter { it.isDigit() }
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        return if (digits.length >= 6) {
            "${digits.substring(0, 2)}:${digits.substring(2, 4)}:${digits.substring(4, 6)} UTC"
        } else if (digits.length >= 4) {
            val hh = digits.substring(0, 2)
            val mm = digits.substring(2, 4)
            val curHh = String.format(java.util.Locale.US, "%02d", cal.get(java.util.Calendar.HOUR_OF_DAY))
            val curMm = String.format(java.util.Locale.US, "%02d", cal.get(java.util.Calendar.MINUTE))
            val ss = if (hh == curHh && mm == curMm) {
                String.format(java.util.Locale.US, "%02d", cal.get(java.util.Calendar.SECOND))
            } else {
                "00"
            }
            "$hh:$mm:$ss UTC"
        } else {
            val curHh = String.format(java.util.Locale.US, "%02d", cal.get(java.util.Calendar.HOUR_OF_DAY))
            val curMm = String.format(java.util.Locale.US, "%02d", cal.get(java.util.Calendar.MINUTE))
            val curSs = String.format(java.util.Locale.US, "%02d", cal.get(java.util.Calendar.SECOND))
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
     * Connects to a global Telnet cluster node, logs in, queries recent spots via SH/DX,
     * parses the response lines into DxSpot models, and disconnects.
     */
    suspend fun fetchSpots(limit: Int = 80, callsign: String = "N0CALL", timeoutMs: Int = 3000): List<DxSpot> = withContext(Dispatchers.IO) {
        val sanitizedCall = sanitizeTelnetField(callsign, maxLength = 20, allowSpaces = false).uppercase()
        val cleanCall = if (CallsignHelper.isValidCallsign(sanitizedCall) && !sanitizedCall.equals("N0CALL", ignoreCase = true)) {
            sanitizedCall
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

                // Read banner until login prompt
                val promptBuffer = StringBuilder()
                val startTime = System.currentTimeMillis()
                while (System.currentTimeMillis() - startTime < timeoutMs) {
                    if (reader.ready()) {
                        val ch = reader.read()
                        if (ch == -1) break
                        promptBuffer.append(ch.toChar())
                        val lower = promptBuffer.toString().lowercase()
                        if (lower.contains("login:") || lower.contains("call:") || lower.contains("callsign:")) {
                            break
                        }
                    } else {
                        Thread.sleep(50)
                    }
                }

                // Send login callsign
                writer.print("$cleanCall\r\n")
                writer.flush()
                Thread.sleep(600)

                // Query past spots
                writer.print("SH/DX $limit\r\n")
                writer.flush()

                val readStart = System.currentTimeMillis()
                while (System.currentTimeMillis() - readStart < 3500) {
                    while (reader.ready()) {
                        val line = reader.readLine() ?: break
                        val spot = parseSpotLine(line)
                        if (spot != null) {
                            spots.add(spot)
                        }
                    }
                    Thread.sleep(80)
                }

                try {
                    writer.print("QUIT\r\n")
                    writer.flush()
                } catch (ignored: Exception) {}

                if (spots.isNotEmpty()) {
                    break // Successfully fetched
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed fetching spots from ${node.host}:${node.port}: ${e.message}")
            } finally {
                try {
                    socket?.close()
                } catch (ignored: Exception) {}
            }
        }

        spots.distinctBy { "${it.dxCall?.uppercase()}_${it.frequency}_${it.time}" }
    }

    /**
     * Connects to a global Telnet cluster node, logs in with the operator's callsign,
     * sends the DX spot command, and disconnects.
     */
    suspend fun postSpot(
        deCall: String,
        dxCall: String,
        frequency: Double,
        info: String
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanDe = sanitizeTelnetField(deCall, maxLength = 20, allowSpaces = false).uppercase()
        val cleanDx = sanitizeTelnetField(dxCall, maxLength = 20, allowSpaces = false).uppercase()
        if (cleanDe.isBlank() || cleanDx.isBlank()) return@withContext false

        for (node in DEFAULT_NODES) {
            var socket: Socket? = null
            try {
                socket = Socket()
                socket.soTimeout = 4000
                socket.connect(InetSocketAddress(node.host, node.port), 3000)

                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
                val writer = PrintWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.ISO_8859_1), true)

                // Login handshake
                val promptBuffer = StringBuilder()
                val startTime = System.currentTimeMillis()
                while (System.currentTimeMillis() - startTime < 3000) {
                    if (reader.ready()) {
                        val ch = reader.read()
                        if (ch == -1) break
                        promptBuffer.append(ch.toChar())
                        val lower = promptBuffer.toString().lowercase()
                        if (lower.contains("login:") || lower.contains("call:") || lower.contains("callsign:")) {
                            break
                        }
                    } else {
                        Thread.sleep(50)
                    }
                }

                writer.print("$cleanDe\r\n")
                writer.flush()
                Thread.sleep(600)

                // Send spot
                val formattedFreq = String.format(java.util.Locale.US, "%.1f", frequency)
                val comment = sanitizeTelnetField(info, maxLength = 60, allowSpaces = true).ifBlank { "CQ" }
                val cmd = "DX $formattedFreq $cleanDx $comment\r\n"
                writer.print(cmd)
                writer.flush()
                Thread.sleep(800)

                try {
                    writer.print("QUIT\r\n")
                    writer.flush()
                } catch (ignored: Exception) {}

                return@withContext true
            } catch (e: Exception) {
                Log.w(TAG, "Failed to post spot to ${node.host}:${node.port}: ${e.message}")
            } finally {
                try {
                    socket?.close()
                } catch (ignored: Exception) {}
            }
        }
        false
    }
}
