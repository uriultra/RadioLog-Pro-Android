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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

class DxClusterViewModel : ViewModel() {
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

    init {
        startTelnetSession()
    }

    private fun getEffectiveCallsign(): String {
        return if (com.example.util.CallsignHelper.isValidCallsign(operatorCallsign) && !operatorCallsign.equals("N0CALL", ignoreCase = true)) {
            operatorCallsign
        } else {
            "N0CALL-${(10..99).random()}"
        }
    }

    fun setOperatorCallsign(callsign: String) {
        val clean = callsign.trim().uppercase()
        if (clean.isNotBlank() && clean != operatorCallsign && com.example.util.CallsignHelper.isValidCallsign(clean)) {
            operatorCallsign = clean
            startTelnetSession()
        }
    }

    fun stopTelnetSession() {
        streamJob?.cancel()
        streamJob = null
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
                    delay(5000)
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

                        // Automatic periodic refresh to supplement real-time stream every 10 seconds
                        autoRefreshJob = launch {
                            while (isActive) {
                                delay(10000)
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
                            }
                        }

                        // Read incoming spots continuously
                        while (isActive) {
                            try {
                                val line = reader.readLine() ?: break
                                val spot = DxClusterService.parseSpotLine(line)
                                if (spot != null) {
                                    addSpot(spot)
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
                        delay(10000)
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

    private fun addSpot(newSpot: DxSpot) {
        val cleanDx = newSpot.dxCall?.uppercase()?.trim() ?: ""
        val cleanDeBase = com.example.util.CallsignHelper.extractBaseCallsign(newSpot.deCall ?: "").uppercase()
        val freqRounded = String.format(Locale.US, "%.1f", newSpot.frequency)

        _spots.update { current ->
            val isDuplicate = current.any { existing ->
                val existingDx = existing.dxCall?.uppercase()?.trim() ?: ""
                val existingDeBase = com.example.util.CallsignHelper.extractBaseCallsign(existing.deCall ?: "").uppercase()
                val existingFreq = String.format(Locale.US, "%.1f", existing.frequency)

                val existingDoubleFreq = existing.frequency ?: 0.0
                val newSpotDoubleFreq = newSpot.frequency ?: 0.0

                (existingDx == cleanDx && existingFreq == freqRounded) ||
                (existingDx == cleanDx && Math.abs(existingDoubleFreq - newSpotDoubleFreq) < 0.2 &&
                    (existingDeBase == cleanDeBase || cleanDeBase.isBlank() || existingDeBase.isBlank()))
            }

            if (isDuplicate) current else (listOf(newSpot) + current).take(200)
        }
    }

    fun refreshSpotsEvery5Seconds() {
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
        if (!_isConnected.value && streamJob?.isActive != true) {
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
                        (fetched + current).distinctBy {
                            val cleanDx = it.dxCall?.uppercase()?.trim() ?: ""
                            val freqRounded = String.format(Locale.US, "%.1f", it.frequency)
                            "${cleanDx}_${freqRounded}"
                        }.take(200)
                    }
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
                val comment = if (info.isBlank()) "CQ" else info.trim()
                val writer = activeWriter
                if (_isConnected.value && writer != null) {
                    try {
                        val cmd = "DX $formattedFreq ${dxCall.trim().uppercase()} $comment\r\n"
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
                        deCall = deCall,
                        dxCall = dxCall,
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
                    addSpot(newSpot)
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
