package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.DxClusterService
import com.example.network.DxSpot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class DxClusterViewModel @JvmOverloads constructor(
    autoStart: Boolean = true
) : ViewModel() {
    companion object {
        var isAppLaunchConnection = true
    }

    private val _spots = MutableStateFlow<List<DxSpot>>(emptyList())
    val spots: StateFlow<List<DxSpot>> = _spots.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _connectionStatus = MutableStateFlow("Connecting to Telnet Cluster...")
    val connectionStatus: StateFlow<String> = _connectionStatus.asStateFlow()

    private var streamJob: Job? = null
    private var activeSocket: Socket? = null
    private var activeWriter: PrintWriter? = null
    private var operatorCallsign: String = "N0CALL"
    @Volatile
    private var wasBackgrounded: Boolean = false
    private val stagedSpotsLock = Any()
    private val stagedSpots = mutableListOf<DxSpot>()

    init {
        if (autoStart) {
            startTelnetSession()
        }
    }

    private fun getEffectiveCallsign(): String {
        val clean = DxClusterService.sanitizeTelnetField(operatorCallsign, maxLength = 20, allowSpaces = false).uppercase()
        return if (com.example.util.CallsignHelper.isValidCallsign(clean) && !clean.equals("N0CALL", ignoreCase = true)) {
            clean
        } else {
            "N0CALL-${(10..99).random()}"
        }
    }

    fun setOperatorCallsign(callsign: String) {
        val clean = DxClusterService.sanitizeTelnetField(callsign, maxLength = 20, allowSpaces = false).uppercase()
        if (clean.isNotBlank() && clean != operatorCallsign && com.example.util.CallsignHelper.isValidCallsign(clean)) {
            operatorCallsign = clean
            startTelnetSession()
        }
    }

    fun stopTelnetSession() {
        streamJob?.cancel()
        streamJob = null
        activeWriter = null
        synchronized(stagedSpotsLock) {
            stagedSpots.clear()
        }
        val oldSocket = activeSocket
        activeSocket = null
        if (oldSocket != null) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    oldSocket.close()
                } catch (_: Exception) {}
            }
        }
    }

    fun onAppBackgrounded() {
        wasBackgrounded = true
        stopTelnetSession()
    }

    fun onAppResumed(context: android.content.Context) {
        val shouldReconnect = wasBackgrounded ||
            !_isConnected.value ||
            _error.value != null ||
            streamJob?.isActive != true
        wasBackgrounded = false
        if (!shouldReconnect) return

        _error.value = null
        _isLoading.value = _spots.value.isEmpty()
        _connectionStatus.value = "Connecting to Telnet cluster..."

        val appContext = context.applicationContext ?: context
        viewModelScope.launch(Dispatchers.IO) {
            try {
                com.example.util.NetworkMonitor.isCurrentlyOnline(appContext)
            } catch (_: Exception) {}
            startTelnetSession()
        }
    }

    fun ensureTelnetSessionActive() {
        if (streamJob?.isActive != true) {
            startTelnetSession()
        }
    }

    fun startTelnetSession() {
        streamJob?.cancel()
        activeWriter = null
        val oldSocket = activeSocket
        activeSocket = null
        if (oldSocket != null) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    oldSocket.close()
                } catch (_: Exception) {}
            }
        }

        streamJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val isLaunch = isAppLaunchConnection
                val connectTimeout = if (isLaunch) 5000 else 3000
                val handshakeTimeout = if (isLaunch) 5000 else 3000

                // When user opens the app, wait up to 5 seconds for network connection if not immediately online
                if (!com.example.util.NetworkMonitor.isOnline.value) {
                    if (isLaunch) {
                        val waitStart = System.currentTimeMillis()
                        while (!com.example.util.NetworkMonitor.isOnline.value && System.currentTimeMillis() - waitStart < 5000) {
                            delay(200)
                        }
                    }
                }

                if (!com.example.util.NetworkMonitor.isOnline.value) {
                    _isLoading.value = false
                    _isConnected.value = false
                    _connectionStatus.value = "There is a problem with the connection. Please try again later."
                    _error.value = "There is a problem with the connection. Please try again later."
                    isAppLaunchConnection = false
                    withTimeoutOrNull(5000L) {
                        com.example.util.NetworkMonitor.isOnline.first { it }
                    }
                    continue
                }

                var connected = false
                _isLoading.value = _spots.value.isEmpty()
                _isConnected.value = false
                _error.value = null
                _connectionStatus.value = "Connecting to Telnet cluster..."

                for (node in DxClusterService.DEFAULT_NODES) {
                    if (!isActive) break
                    var socket: Socket? = null
                    var autoRefreshJob: Job? = null
                    try {
                        socket = Socket()
                        socket.connect(InetSocketAddress(node.host, node.port), connectTimeout)
                        activeSocket = socket

                        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.ISO_8859_1))
                        val writer = PrintWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.ISO_8859_1), true)
                        activeWriter = writer

                        // Handshake - wait for login prompt
                        val promptBuffer = StringBuilder()
                        val startLogin = System.currentTimeMillis()
                        while (isActive && System.currentTimeMillis() - startLogin < handshakeTimeout) {
                            if (reader.ready()) {
                                val ch = reader.read()
                                if (ch == -1) break
                                promptBuffer.append(ch.toChar())
                                val lower = promptBuffer.toString().lowercase()
                                if (lower.contains("login:") || lower.contains("call:") || lower.contains("callsign:")) {
                                    break
                                }
                            } else {
                                delay(50)
                            }
                        }

                        // Send callsign
                        val loginCall = getEffectiveCallsign()
                        writer.print("$loginCall\r\n")
                        writer.flush()
                        delay(600)

                        // Request initial history
                        writer.print("SH/DX 60\r\n")
                        writer.flush()

                        connected = true
                        _isConnected.value = true
                        _connectionStatus.value = "Telnet: ${node.name} (Live)"
                        _isLoading.value = false
                        _error.value = null
                        isAppLaunchConnection = false

                        // Generous idle timeout; catch SocketTimeoutException so idle doesn't disconnect
                        socket.soTimeout = 30000

                        // Single periodic refresh cycle: initial load once if empty, then batch refresh strictly every 5 seconds
                        autoRefreshJob = launch {
                            if (_spots.value.isEmpty()) {
                                val initialWaitStart = System.currentTimeMillis()
                                while (isActive && _spots.value.isEmpty() && System.currentTimeMillis() - initialWaitStart < 1500L) {
                                    delay(150L)
                                    val hasBuffered = synchronized(stagedSpotsLock) { stagedSpots.isNotEmpty() }
                                    if (hasBuffered) {
                                        delay(350L)
                                        flushStagedSpots()
                                        break
                                    }
                                }
                            }
                            while (isActive) {
                                delay(4500L)
                                try {
                                    val currentWriter = activeWriter
                                    if (currentWriter != null && _isConnected.value) {
                                        synchronized(currentWriter) {
                                            currentWriter.print("SH/DX 60\r\n")
                                            currentWriter.flush()
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.w("DxClusterViewModel", "Auto-refresh tick error: ${e.message}")
                                }
                                delay(500L)
                                flushStagedSpots()
                            }
                        }

                        // Buffer incoming spots instead of refreshing UI on every individual report
                        while (isActive) {
                            try {
                                val line = reader.readLine() ?: break
                                val spot = DxClusterService.parseSpotLine(line)
                                if (spot != null) {
                                    addIncomingSpot(spot)
                                }
                            } catch (e: java.net.SocketTimeoutException) {
                                // Idle timeout reached while listening; keep streaming
                                continue
                            }
                        }
                    } catch (e: Exception) {
                        Log.d("DxClusterViewModel", "Node ${node.host} disconnected: ${e.message}")
                    } finally {
                        autoRefreshJob?.cancel()
                        activeWriter = null
                        _isConnected.value = false
                        try {
                            socket?.close()
                        } catch (ignored: Exception) {}
                    }

                    if (connected) {
                        break
                    }
                }

                _isLoading.value = false
                _isConnected.value = false
                isAppLaunchConnection = false
                if (!connected) {
                    _connectionStatus.value = "There is a problem with the connection. Please try again later."
                    if (_spots.value.isEmpty()) {
                        _error.value = "There is a problem with the connection. Please try again later."
                    }
                    if (isActive) {
                        withTimeoutOrNull(10000L) {
                            com.example.util.NetworkMonitor.isOnline.drop(1).first { it }
                        }
                    }
                } else {
                    _connectionStatus.value = "Connection lost. Reconnecting..."
                    if (isActive) {
                        delay(3000)
                    }
                }
            }
        }
    }

    private fun isDuplicateSpot(newSpot: DxSpot, existingSpots: List<DxSpot>): Boolean {
        val cleanDx = newSpot.dxCall?.uppercase()?.trim() ?: ""
        val cleanDeBase = com.example.util.CallsignHelper.extractBaseCallsign(newSpot.deCall ?: "").uppercase()
        val freqRounded = String.format(Locale.US, "%.1f", newSpot.frequency)

        return existingSpots.any { existing ->
            val existingDx = existing.dxCall?.uppercase()?.trim() ?: ""
            val existingDeBase = com.example.util.CallsignHelper.extractBaseCallsign(existing.deCall ?: "").uppercase()
            val existingFreq = String.format(Locale.US, "%.1f", existing.frequency)

            val existingDoubleFreq = existing.frequency ?: 0.0
            val newSpotDoubleFreq = newSpot.frequency ?: 0.0

            (existingDx == cleanDx && existingFreq == freqRounded) ||
                (existingDx == cleanDx && Math.abs(existingDoubleFreq - newSpotDoubleFreq) < 0.2 &&
                    (existingDeBase == cleanDeBase || cleanDeBase.isBlank() || existingDeBase.isBlank()))
        }
    }

    private fun mergeSpotBatch(current: List<DxSpot>, incoming: List<DxSpot>): List<DxSpot> {
        if (incoming.isEmpty()) return current
        val accepted = mutableListOf<DxSpot>()
        for (spot in incoming) {
            if (!isDuplicateSpot(spot, accepted) && !isDuplicateSpot(spot, current)) {
                accepted.add(spot)
            }
        }
        if (accepted.isEmpty()) return current
        return (accepted + current).take(200)
    }

    fun addIncomingSpot(newSpot: DxSpot) {
        synchronized(stagedSpotsLock) {
            if (!isDuplicateSpot(newSpot, stagedSpots)) {
                stagedSpots.add(0, newSpot)
                if (stagedSpots.size > 200) {
                    stagedSpots.removeAt(stagedSpots.lastIndex)
                }
            }
        }
    }

    fun flushStagedSpots() {
        val batch = synchronized(stagedSpotsLock) {
            if (stagedSpots.isEmpty()) return
            val copy = stagedSpots.toList()
            stagedSpots.clear()
            copy
        }
        _spots.update { current ->
            mergeSpotBatch(current, batch)
        }
    }

    private fun addSpotImmediate(newSpot: DxSpot) {
        synchronized(stagedSpotsLock) {
            if (!isDuplicateSpot(newSpot, stagedSpots)) {
                stagedSpots.add(0, newSpot)
            }
        }
        flushStagedSpots()
    }

    fun refreshSpotsEvery5Seconds() {
        flushStagedSpots()
        val writer = activeWriter ?: return
        if (!_isConnected.value) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                synchronized(writer) {
                    writer.print("SH/DX 60\r\n")
                    writer.flush()
                }
            } catch (e: Exception) {
                Log.w("DxClusterViewModel", "Periodic 5s refresh write error: ${e.message}")
            }
        }
    }

    fun refreshSpots() {
        val isLaunch = isAppLaunchConnection
        val timeoutMs = if (isLaunch) 5000 else 3000

        if (!com.example.util.NetworkMonitor.isOnline.value) {
            if (!isLaunch) {
                _error.value = "There is a problem with the connection. Please try again later."
                _isLoading.value = false
                return
            }
        }
        if (!_isConnected.value) {
            startTelnetSession()
        }
        viewModelScope.launch {
            _isLoading.value = _spots.value.isEmpty()
            _error.value = null
            try {
                if (isLaunch && !com.example.util.NetworkMonitor.isOnline.value) {
                    val waitStart = System.currentTimeMillis()
                    while (!com.example.util.NetworkMonitor.isOnline.value && System.currentTimeMillis() - waitStart < 5000) {
                        delay(200)
                    }
                }
                if (!com.example.util.NetworkMonitor.isOnline.value) {
                    if (_spots.value.isEmpty()) {
                        _error.value = "There is a problem with the connection. Please try again later."
                    }
                    _isLoading.value = false
                    isAppLaunchConnection = false
                    return@launch
                }
                val fetched = DxClusterService.fetchSpots(limit = 60, callsign = operatorCallsign, timeoutMs = timeoutMs)
                if (fetched.isNotEmpty()) {
                    _spots.update { current ->
                        mergeSpotBatch(current, fetched)
                    }
                    flushStagedSpots()
                    _error.value = null
                } else if (_spots.value.isEmpty() && !_isConnected.value) {
                    _error.value = "There is a problem with the connection. Please try again later."
                }
            } catch (e: Exception) {
                if (_spots.value.isEmpty() && !_isConnected.value) {
                    _error.value = "There is a problem with the connection. Please try again later."
                }
            } finally {
                _isLoading.value = false
                isAppLaunchConnection = false
            }
        }
    }

    fun postSpot(
        deCall: String,
        dxCall: String,
        frequency: Double,
        info: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            try {
                var success = false
                val formattedFreq = String.format(Locale.US, "%.1f", frequency)
                val cleanDe = DxClusterService.sanitizeTelnetField(deCall, maxLength = 20, allowSpaces = false).uppercase()
                val cleanDx = DxClusterService.sanitizeTelnetField(dxCall, maxLength = 20, allowSpaces = false).uppercase()
                val comment = DxClusterService.sanitizeTelnetField(info, maxLength = 60, allowSpaces = true).ifBlank { "CQ" }
                val writer = activeWriter
                if (_isConnected.value && writer != null && cleanDx.isNotBlank()) {
                    try {
                        val cmd = "DX $formattedFreq $cleanDx $comment\r\n"
                        synchronized(writer) {
                            writer.print(cmd)
                            writer.flush()
                        }
                        success = true
                    } catch (e: Exception) {
                        Log.w("DxClusterViewModel", "Direct send failed, fallback to socket: ${e.message}")
                    }
                }

                if (!success) {
                    success = DxClusterService.postSpot(
                        deCall = cleanDe,
                        dxCall = cleanDx,
                        frequency = frequency,
                        info = comment
                    )
                }

                if (success) {
                    val timeFormat = SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }
                    val baseCall = com.example.util.CallsignHelper.extractBaseCallsign(dxCall)
                    val country = com.example.network.getPrefixData(baseCall)["country"] ?: ""

                    val newSpot = DxSpot(
                        id = System.currentTimeMillis(),
                        deCall = deCall.uppercase(),
                        dxCall = dxCall.uppercase(),
                        frequency = frequency,
                        time = timeFormat.format(Date()),
                        info = info,
                        dxCountry = country
                    )
                    addSpotImmediate(newSpot)
                    withContext(Dispatchers.Main) {
                        onSuccess()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onError("Failed to post spot to global Telnet cluster network")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError("Error posting spot: ${e.localizedMessage}")
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        streamJob?.cancel()
        activeWriter = null
        try {
            activeSocket?.close()
        } catch (ignored: Exception) {}
    }
}
