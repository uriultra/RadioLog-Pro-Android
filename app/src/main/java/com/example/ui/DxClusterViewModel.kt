package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.DxClusterService
import com.example.network.DxSpot
import com.example.network.PortableSpotsService
import com.example.network.SolarConditions
import com.example.network.SolarConditionsService
import com.example.network.SpotPostResult
import com.example.network.SpotSource
import com.example.network.TelnetClusterNode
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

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

    private val _isPostingSpot = MutableStateFlow(false)
    val isPostingSpot: StateFlow<Boolean> = _isPostingSpot.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _connectionStatus = MutableStateFlow("Connecting to Telnet Cluster...")
    val connectionStatus: StateFlow<String> = _connectionStatus.asStateFlow()

    private val _selectedSource = MutableStateFlow(SpotSource.DX_CLUSTER)
    val selectedSource: StateFlow<SpotSource> = _selectedSource.asStateFlow()

    private val _potaSpots = MutableStateFlow<List<DxSpot>>(emptyList())
    val potaSpots: StateFlow<List<DxSpot>> = _potaSpots.asStateFlow()

    private val _isLoadingPortable = MutableStateFlow(false)
    val isLoadingPortable: StateFlow<Boolean> = _isLoadingPortable.asStateFlow()

    private val _portableError = MutableStateFlow<String?>(null)
    val portableError: StateFlow<String?> = _portableError.asStateFlow()

    private val _solarConditions = MutableStateFlow<SolarConditions?>(null)
    val solarConditions: StateFlow<SolarConditions?> = _solarConditions.asStateFlow()

    private val _isLoadingSolar = MutableStateFlow(false)
    val isLoadingSolar: StateFlow<Boolean> = _isLoadingSolar.asStateFlow()

    private var portableRefreshJob: Job? = null

    private var streamJob: Job? = null
    private val sessionLock = Any()
    private val sessionGeneration = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile
    private var targetSessionCallsign: String = ""
    @Volatile
    private var activeSocket: Socket? = null
    @Volatile
    private var activeWriter: PrintWriter? = null
    @Volatile
    private var activeNode: TelnetClusterNode? = null
    @Volatile
    private var connectedCallsign: String = ""
    @Volatile
    private var lastIncomingDataMs: Long = 0L
    private var operatorCallsign: String = "N0CALL"
    @Volatile
    private var wasBackgrounded: Boolean = false
    private val stagedSpotsLock = Any()
    private val stagedSpots = mutableListOf<DxSpot>()
    private val stagedHistorySpots = mutableListOf<DxSpot>()

    init {
        if (autoStart) {
            startTelnetSession()
        }
    }

    private fun getEffectiveCallsign(): String {
        val normalized = DxClusterService.normalizeLoginCallsign(operatorCallsign)
        return if (com.example.util.CallsignHelper.isValidCallsign(normalized) && !normalized.equals("N0CALL", ignoreCase = true)) {
            normalized
        } else {
            "N0CALL-${(10..99).random()}"
        }
    }

    fun setOperatorCallsign(callsign: String) {
        val normalized = DxClusterService.normalizeLoginCallsign(callsign)
        if (normalized.isNotBlank() && normalized != operatorCallsign && com.example.util.CallsignHelper.isValidCallsign(normalized)) {
            operatorCallsign = normalized
            val shouldRestart = synchronized(sessionLock) {
                streamJob?.isActive == true &&
                    connectedCallsign != normalized &&
                    targetSessionCallsign != normalized
            }
            if (shouldRestart) {
                startTelnetSession()
            }
        }
    }

    fun selectSource(source: SpotSource) {
        _selectedSource.value = source
        _portableError.value = null
        if (source == SpotSource.POTA) {
            refreshPortableSpots(source)
            startPortableAutoRefresh()
        } else {
            portableRefreshJob?.cancel()
            portableRefreshJob = null
        }
    }

    private fun startPortableAutoRefresh() {
        portableRefreshJob?.cancel()
        portableRefreshJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(60_000L)
                if (_selectedSource.value != SpotSource.POTA) break
                if (com.example.util.NetworkMonitor.isOnline.value) {
                    fetchPortableInternal(SpotSource.POTA)
                }
            }
        }
    }

    private suspend fun fetchPortableInternal(source: SpotSource) {
        if (source != SpotSource.POTA) return
        _isLoadingPortable.value = _potaSpots.value.isEmpty()
        _portableError.value = null
        try {
            _potaSpots.value = PortableSpotsService.fetchPotaSpots()
        } catch (_: Exception) {
            _portableError.value = "Unable to load POTA spots. Please try again."
        } finally {
            _isLoadingPortable.value = false
        }
    }

    fun refreshPortableSpots(source: SpotSource = _selectedSource.value) {
        if (source != SpotSource.POTA) return
        if (!com.example.util.NetworkMonitor.isOnline.value) {
            _portableError.value = "No internet connection."
            _isLoadingPortable.value = false
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            fetchPortableInternal(SpotSource.POTA)
        }
    }

    fun refreshSolarConditions(force: Boolean = false) {
        if (!com.example.util.NetworkMonitor.isOnline.value) return
        if (_isLoadingSolar.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingSolar.value = true
            try {
                val res = SolarConditionsService.fetchSolarConditions(forceRefresh = force)
                if (res != null) {
                    _solarConditions.value = res
                }
            } finally {
                _isLoadingSolar.value = false
            }
        }
    }

    fun stopTelnetSession() {
        portableRefreshJob?.cancel()
        portableRefreshJob = null
        val oldSocket: Socket?
        synchronized(sessionLock) {
            sessionGeneration.incrementAndGet()
            streamJob?.cancel()
            streamJob = null
            activeWriter = null
            activeNode = null
            connectedCallsign = ""
            targetSessionCallsign = ""
            oldSocket = activeSocket
            activeSocket = null
        }
        synchronized(stagedSpotsLock) {
            stagedSpots.clear()
            stagedHistorySpots.clear()
        }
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
        refreshSolarConditions(force = false)
        if (_selectedSource.value == SpotSource.POTA) {
            refreshPortableSpots(SpotSource.POTA)
            startPortableAutoRefresh()
        }
        val shouldReconnect = wasBackgrounded ||
            streamJob?.isActive != true ||
            (_error.value != null && !_isConnected.value)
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
            val needsStart = synchronized(sessionLock) {
                streamJob?.isActive != true
            }
            if (needsStart) {
                startTelnetSession()
            }
        }
    }

    fun ensureTelnetSessionActive() {
        if (streamJob?.isActive != true) {
            startTelnetSession()
        }
    }

    fun startTelnetSession() {
        val myGen: Long
        val oldSocket: Socket?
        synchronized(sessionLock) {
            myGen = sessionGeneration.incrementAndGet()
            streamJob?.cancel()
            activeWriter = null
            activeNode = null
            connectedCallsign = ""
            targetSessionCallsign = getEffectiveCallsign()
            oldSocket = activeSocket
            activeSocket = null
            streamJob = launchTelnetLoop(myGen)
        }
        if (oldSocket != null) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    oldSocket.close()
                } catch (_: Exception) {}
            }
        }
    }

    private fun launchTelnetLoop(myGen: Long): Job = viewModelScope.launch(Dispatchers.IO) {
            var nodeStartIndex = 0
            while (isActive && myGen == sessionGeneration.get()) {
                val isLaunch = isAppLaunchConnection
                val connectTimeout = if (isLaunch) 5000 else 3500
                val handshakeTimeout = if (isLaunch) 5000 else 3500

                if (!com.example.util.NetworkMonitor.isOnline.value && isLaunch) {
                    val waitStart = System.currentTimeMillis()
                    while (!com.example.util.NetworkMonitor.isOnline.value && System.currentTimeMillis() - waitStart < 5000) {
                        delay(200)
                    }
                }
                if (!isActive || myGen != sessionGeneration.get()) break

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

                val nodes = DxClusterService.DEFAULT_NODES
                val rotatedNodes = List(nodes.size) { i -> nodes[(nodeStartIndex + i) % nodes.size] }
                for ((offset, node) in rotatedNodes.withIndex()) {
                    if (!isActive || myGen != sessionGeneration.get()) break
                    var socket: Socket? = null
                    var autoRefreshJob: Job? = null
                    var loginAccepted = false
                    var receivedAnyLineAfterLogin = false
                    val sessionStartMs = System.currentTimeMillis()
                    try {
                        val s = Socket()
                        val registered = synchronized(sessionLock) {
                            if (isActive && myGen == sessionGeneration.get()) {
                                activeSocket = s
                                true
                            } else {
                                false
                            }
                        }
                        if (!registered) {
                            try { s.close() } catch (_: Exception) {}
                            break
                        }
                        socket = s
                        s.soTimeout = connectTimeout + 1000
                        s.connect(InetSocketAddress(node.host, node.port), connectTimeout)
                        if (!isActive || myGen != sessionGeneration.get()) break

                        val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.ISO_8859_1))
                        val writer = PrintWriter(OutputStreamWriter(s.getOutputStream(), Charsets.ISO_8859_1), true)

                        DxClusterService.readUntilLoginPrompt(reader, handshakeTimeout)
                        if (!isActive || myGen != sessionGeneration.get()) break

                        val loginCall = synchronized(sessionLock) {
                            if (myGen == sessionGeneration.get()) {
                                getEffectiveCallsign().also { targetSessionCallsign = it }
                            } else {
                                ""
                            }
                        }
                        if (loginCall.isBlank() || !isActive || myGen != sessionGeneration.get()) break

                        writer.print("$loginCall\r\n")
                        writer.flush()
                        if (writer.checkError() || !DxClusterService.awaitLoginAcceptance(reader, 2500)) {
                            if (!isActive || myGen != sessionGeneration.get()) break
                            Log.w("DxClusterViewModel", "Node ${node.host}:${node.port} rejected login for $loginCall")
                            continue
                        }
                        if (!isActive || myGen != sessionGeneration.get()) break

                        loginAccepted = true
                        connected = true
                        synchronized(sessionLock) {
                            if (myGen != sessionGeneration.get()) {
                                loginAccepted = false
                            } else {
                                activeWriter = writer
                                activeNode = node
                                connectedCallsign = loginCall
                                lastIncomingDataMs = System.currentTimeMillis()
                            }
                        }
                        if (!loginAccepted) break

                        // Request initial history once (CC-Cluster uses SH/DX/60, DXSpider uses SH/DX 60)
                        synchronized(writer) {
                            writer.print(DxClusterService.shDxCommand(node, 60))
                            writer.flush()
                        }
                        Log.d("DxClusterViewModel", "Connected to ${node.host}:${node.port} as $loginCall")

                        _isConnected.value = true
                        _connectionStatus.value = "Telnet: ${node.name} (Live)"
                        _isLoading.value = false
                        _error.value = null
                        isAppLaunchConnection = false

                        s.soTimeout = 15000

                        // Initial quick flush + smooth live-spot flush & health keepalive (no SH/DX spam)
                        autoRefreshJob = launch {
                            val initialWaitStart = System.currentTimeMillis()
                            while (isActive && myGen == sessionGeneration.get() && _spots.value.isEmpty() && System.currentTimeMillis() - initialWaitStart < 2500L) {
                                delay(120L)
                                val hasBuffered = synchronized(stagedSpotsLock) {
                                    stagedSpots.isNotEmpty() || stagedHistorySpots.isNotEmpty()
                                }
                                if (hasBuffered) {
                                    delay(300L)
                                    flushStagedSpots()
                                    break
                                }
                            }
                            while (isActive && myGen == sessionGeneration.get()) {
                                delay(1500L)
                                if (myGen != sessionGeneration.get()) break
                                flushStagedSpots()
                                val currentWriter = activeWriter
                                val currentSocket = activeSocket
                                if (currentWriter == null || currentSocket == null || currentWriter.checkError()) {
                                    try { currentSocket?.close() } catch (_: Exception) {}
                                    break
                                }
                                val idleMs = System.currentTimeMillis() - lastIncomingDataMs
                                if (idleMs > 40_000L) {
                                    Log.w("DxClusterViewModel", "Cluster idle timeout on ${node.host}; reconnecting")
                                    try { currentSocket.close() } catch (_: Exception) {}
                                    break
                                } else if (idleMs > 25_000L) {
                                    try {
                                        synchronized(currentWriter) {
                                            currentWriter.print(DxClusterService.shDxCommand(node, 15))
                                            currentWriter.flush()
                                        }
                                    } catch (e: Exception) {
                                        Log.w("DxClusterViewModel", "Keepalive write error: ${e.message}")
                                        try { currentSocket.close() } catch (_: Exception) {}
                                        break
                                    }
                                }
                            }
                        }

                        while (isActive && myGen == sessionGeneration.get()) {
                            try {
                                val line = reader.readLine() ?: break
                                if (myGen != sessionGeneration.get()) break
                                receivedAnyLineAfterLogin = true
                                lastIncomingDataMs = System.currentTimeMillis()
                                val parsed = DxClusterService.parseSpotLineDetailed(line)
                                if (parsed != null) {
                                    if (parsed.isHistoryLine) {
                                        addIncomingHistorySpot(parsed.spot)
                                    } else {
                                        addIncomingSpot(parsed.spot)
                                    }
                                }
                            } catch (_: java.net.SocketTimeoutException) {
                                val currentWriter = activeWriter
                                if (myGen != sessionGeneration.get() ||
                                    currentWriter == null ||
                                    currentWriter.checkError() ||
                                    (System.currentTimeMillis() - lastIncomingDataMs) > 40_000L
                                ) {
                                    break
                                }
                                continue
                            }
                        }
                    } catch (e: Exception) {
                        if (myGen == sessionGeneration.get()) {
                            Log.d("DxClusterViewModel", "Node ${node.host} disconnected: ${e.message}")
                        }
                    } finally {
                        autoRefreshJob?.cancel()
                        try {
                            socket?.close()
                        } catch (_: Exception) {}
                        val isOwner = synchronized(sessionLock) {
                            if (myGen == sessionGeneration.get()) {
                                if (activeSocket === socket) activeSocket = null
                                activeWriter = null
                                activeNode = null
                                connectedCallsign = ""
                                true
                            } else {
                                false
                            }
                        }
                        if (isOwner) {
                            _isConnected.value = false
                        }
                    }

                    if (!isActive || myGen != sessionGeneration.get()) break
                    val sessionDurationMs = System.currentTimeMillis() - sessionStartMs
                    if (sessionDurationMs < 20_000L) {
                        nodeStartIndex = (nodeStartIndex + offset + 1) % nodes.size
                    } else {
                        nodeStartIndex = (nodeStartIndex + offset) % nodes.size
                    }
                    if (loginAccepted && (receivedAnyLineAfterLogin || sessionDurationMs >= 5000L)) {
                        break
                    }
                    connected = false
                }

                if (!isActive || myGen != sessionGeneration.get()) break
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
                        delay(2000)
                    }
                }
            }
        }

    private fun isDuplicateSpot(newSpot: DxSpot, existingSpots: List<DxSpot>): Boolean {
        val cleanDx = newSpot.dxCall?.uppercase(Locale.US)?.trim() ?: ""
        val cleanDeBase = com.example.util.CallsignHelper.extractBaseCallsign(newSpot.deCall ?: "").uppercase(Locale.US)
        val freqRounded = String.format(Locale.US, "%.1f", newSpot.frequency)

        return existingSpots.any { existing ->
            val existingDx = existing.dxCall?.uppercase(Locale.US)?.trim() ?: ""
            val existingDeBase = com.example.util.CallsignHelper.extractBaseCallsign(existing.deCall ?: "").uppercase(Locale.US)
            val existingFreq = String.format(Locale.US, "%.1f", existing.frequency)

            val existingDoubleFreq = existing.frequency ?: 0.0
            val newSpotDoubleFreq = newSpot.frequency ?: 0.0

            (existingDx == cleanDx && existingFreq == freqRounded) ||
                (existingDx == cleanDx && abs(existingDoubleFreq - newSpotDoubleFreq) < 0.2 &&
                    (existingDeBase == cleanDeBase || cleanDeBase.isBlank() || existingDeBase.isBlank()))
        }
    }

    private fun mergeSpotBatch(current: List<DxSpot>, incoming: List<DxSpot>, bumpExisting: Boolean = true): List<DxSpot> {
        if (incoming.isEmpty()) return current
        val accepted = mutableListOf<DxSpot>()
        for (spot in incoming) {
            if (!isDuplicateSpot(spot, accepted)) {
                if (bumpExisting || !isDuplicateSpot(spot, current)) {
                    accepted.add(spot)
                }
            }
        }
        if (accepted.isEmpty()) return current
        val remaining = if (bumpExisting) {
            current.filterNot { existing -> isDuplicateSpot(existing, accepted) }
        } else {
            current
        }
        return (accepted + remaining).take(200)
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

    fun addIncomingHistorySpot(historySpot: DxSpot) {
        synchronized(stagedSpotsLock) {
            if (!isDuplicateSpot(historySpot, stagedHistorySpots)) {
                stagedHistorySpots.add(historySpot)
                if (stagedHistorySpots.size > 200) {
                    stagedHistorySpots.removeAt(stagedHistorySpots.lastIndex)
                }
            }
        }
    }

    fun flushStagedSpots() {
        val (liveBatch, historyBatch) = synchronized(stagedSpotsLock) {
            if (stagedSpots.isEmpty() && stagedHistorySpots.isEmpty()) return
            val liveCopy = stagedSpots.toList()
            val histCopy = stagedHistorySpots.toList()
            stagedSpots.clear()
            stagedHistorySpots.clear()
            liveCopy to histCopy
        }
        // CC-Cluster emits SH/DX oldest-first while DXSpider emits newest-first; normalize to newest-first.
        val orderedHistory = if (historyBatch.size >= 2 && DxClusterService.isOlderThanWrapAware(historyBatch.first(), historyBatch.last())) {
            historyBatch.asReversed()
        } else {
            historyBatch
        }
        _spots.update { current ->
            var updated = current
            if (orderedHistory.isNotEmpty()) {
                updated = mergeSpotBatch(updated, orderedHistory, bumpExisting = false)
            }
            if (liveBatch.isNotEmpty()) {
                updated = mergeSpotBatch(updated, liveBatch, bumpExisting = true)
            }
            updated
        }
    }

    private fun addSpotImmediate(newSpot: DxSpot) {
        synchronized(stagedSpotsLock) {
            stagedSpots.removeAll { isDuplicateSpot(it, listOf(newSpot)) }
            stagedSpots.add(0, newSpot)
        }
        flushStagedSpots()
    }

    fun refreshSpotsEvery5Seconds() {
        flushStagedSpots()
        ensureTelnetSessionActive()
    }

    fun refreshSpots() {
        if (_selectedSource.value == SpotSource.POTA) {
            refreshPortableSpots(SpotSource.POTA)
            return
        }
        val isLaunch = isAppLaunchConnection

        if (!com.example.util.NetworkMonitor.isOnline.value) {
            if (!isLaunch) {
                _error.value = "There is a problem with the connection. Please try again later."
                _isLoading.value = false
                return
            }
        }
        val writer = activeWriter
        val isLoopActive = synchronized(sessionLock) { streamJob?.isActive == true }
        if (!isLoopActive) {
            _error.value = null
            _isLoading.value = _spots.value.isEmpty()
            startTelnetSession()
            return
        }
        if (_isConnected.value && writer != null) {
            _error.value = null
            viewModelScope.launch(Dispatchers.IO) {
                val node = activeNode
                val writeFailed = try {
                    synchronized(writer) {
                        val cmd = if (node != null) DxClusterService.shDxCommand(node, 60) else "SH/DX 60\r\n"
                        writer.print(cmd)
                        writer.flush()
                    }
                    writer.checkError()
                } catch (_: Exception) {
                    true
                }
                if (writeFailed) {
                    startTelnetSession()
                } else {
                    flushStagedSpots()
                }
                _isLoading.value = false
                isAppLaunchConnection = false
            }
        } else {
            // Single in-flight session is already connecting; let it complete without opening a competing socket.
            _error.value = null
            _isLoading.value = _spots.value.isEmpty()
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
            _isPostingSpot.value = true
            try {
                val formattedFreq = String.format(Locale.US, "%.1f", frequency)
                val loginDe = DxClusterService.normalizeLoginCallsign(deCall)
                val cleanDx = DxClusterService.sanitizeTelnetField(dxCall, maxLength = 20, allowSpaces = false).uppercase(Locale.US)
                val comment = DxClusterService.sanitizeTelnetField(info, maxLength = 60, allowSpaces = true)

                if (loginDe.isBlank() || !com.example.util.CallsignHelper.isValidCallsign(loginDe) || loginDe.equals("N0CALL", ignoreCase = true)) {
                    withContext(Dispatchers.Main) {
                        onError("Please enter a valid callsign (DE).")
                    }
                    return@launch
                }
                if (cleanDx.isBlank()) {
                    withContext(Dispatchers.Main) {
                        onError("Please enter a valid DX callsign.")
                    }
                    return@launch
                }

                // Always publish through dedicated posting socket so the live stream is never disturbed.
                val finalResult: SpotPostResult = DxClusterService.postSpotDetailed(
                    deCall = deCall,
                    dxCall = cleanDx,
                    frequency = frequency,
                    info = comment,
                    excludeHost = activeNode?.host
                )

                when (finalResult) {
                    is SpotPostResult.Success -> {
                        val confirmed = finalResult.confirmedSpot ?: run {
                            val timeFormat = SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            val baseCall = com.example.util.CallsignHelper.extractBaseCallsign(cleanDx)
                            val country = com.example.network.getPrefixData(baseCall)["country"] ?: ""
                            DxSpot(
                                id = DxClusterService.nextSpotId(),
                                deCall = loginDe,
                                dxCall = cleanDx,
                                frequency = frequency,
                                rawFrequency = formattedFreq,
                                time = timeFormat.format(Date()),
                                info = comment,
                                dxCountry = country
                            )
                        }
                        addSpotImmediate(confirmed)
                        ensureTelnetSessionActive()
                        viewModelScope.launch(Dispatchers.IO) {
                            delay(2000L)
                            val currentWriter = activeWriter
                            val currentNode = activeNode
                            if (_isConnected.value && currentWriter != null) {
                                val writeFailed = try {
                                    synchronized(currentWriter) {
                                        val syncCmd = if (currentNode != null) DxClusterService.shDxCommand(currentNode, 15) else "SH/DX 15\r\n"
                                        currentWriter.print(syncCmd)
                                        currentWriter.flush()
                                    }
                                    currentWriter.checkError()
                                } catch (_: Exception) {
                                    true
                                }
                                if (writeFailed) {
                                    startTelnetSession()
                                }
                            } else {
                                ensureTelnetSessionActive()
                            }
                        }
                        withContext(Dispatchers.Main) {
                            onSuccess()
                        }
                    }
                    is SpotPostResult.Failure -> {
                        ensureTelnetSessionActive()
                        withContext(Dispatchers.Main) {
                            onError(finalResult.reason)
                        }
                    }
                }
            } catch (e: Exception) {
                ensureTelnetSessionActive()
                withContext(Dispatchers.Main) {
                    onError("Error posting spot: ${e.localizedMessage}")
                }
            } finally {
                _isPostingSpot.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        portableRefreshJob?.cancel()
        streamJob?.cancel()
        activeWriter = null
        activeNode = null
        try {
            activeSocket?.close()
        } catch (_: Exception) {}
    }
}
