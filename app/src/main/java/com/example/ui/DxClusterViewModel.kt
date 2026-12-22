package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.DxClusterService
import com.example.network.DxSpot
import com.example.network.SpotPostResult
import com.example.network.TelnetClusterNode
import kotlinx.coroutines.CompletableDeferred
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

    private class PendingSpotMonitor(
        val dxCall: String,
        val frequency: Double,
        val deferred: CompletableDeferred<SpotPostResult>,
        @Volatile var promptSeenAtMs: Long = 0L
    )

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
    @Volatile
    private var pendingSpotMonitor: PendingSpotMonitor? = null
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

    fun stopTelnetSession() {
        val oldSocket: Socket?
        val pending: PendingSpotMonitor?
        synchronized(sessionLock) {
            sessionGeneration.incrementAndGet()
            streamJob?.cancel()
            streamJob = null
            activeWriter = null
            activeNode = null
            connectedCallsign = ""
            targetSessionCallsign = ""
            pending = pendingSpotMonitor
            pendingSpotMonitor = null
            oldSocket = activeSocket
            activeSocket = null
        }
        pending?.deferred?.complete(SpotPostResult.Failure("Connection closed while posting spot."))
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
        val pending: PendingSpotMonitor?
        synchronized(sessionLock) {
            myGen = sessionGeneration.incrementAndGet()
            streamJob?.cancel()
            activeWriter = null
            activeNode = null
            connectedCallsign = ""
            targetSessionCallsign = getEffectiveCallsign()
            pending = pendingSpotMonitor
            pendingSpotMonitor = null
            oldSocket = activeSocket
            activeSocket = null
            streamJob = launchTelnetLoop(myGen)
        }
        pending?.deferred?.complete(SpotPostResult.Failure("Connection restarted while posting spot."))
        if (oldSocket != null) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    oldSocket.close()
                } catch (_: Exception) {}
            }
        }
    }

    private fun launchTelnetLoop(myGen: Long): Job = viewModelScope.launch(Dispatchers.IO) {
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

                for (node in DxClusterService.DEFAULT_NODES) {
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

                        // Request initial history once (newest-first on DXSpider, matching DXWatch & Holy Cluster)
                        synchronized(writer) {
                            writer.print("SH/DX 60\r\n")
                            writer.flush()
                        }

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
                                delay(2000L)
                                if (myGen != sessionGeneration.get()) break
                                flushStagedSpots()
                                val currentWriter = activeWriter
                                val currentSocket = activeSocket
                                if (currentWriter == null || currentSocket == null || currentWriter.checkError()) {
                                    try { currentSocket?.close() } catch (_: Exception) {}
                                    break
                                }
                                val idleMs = System.currentTimeMillis() - lastIncomingDataMs
                                if (idleMs > 65_000L) {
                                    Log.w("DxClusterViewModel", "Cluster idle timeout on ${node.host}; reconnecting")
                                    try { currentSocket.close() } catch (_: Exception) {}
                                    break
                                } else if (idleMs > 45_000L) {
                                    try {
                                        synchronized(currentWriter) {
                                            currentWriter.print("SH/DX 10\r\n")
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
                                        val monitor = pendingSpotMonitor
                                        if (monitor != null &&
                                            parsed.spot.dxCall.equals(monitor.dxCall, ignoreCase = true) &&
                                            abs((parsed.spot.frequency ?: 0.0) - monitor.frequency) < 2.0
                                        ) {
                                            monitor.deferred.complete(SpotPostResult.Success(parsed.spot))
                                        }
                                    }
                                } else {
                                    val monitor = pendingSpotMonitor
                                    if (monitor != null) {
                                        val rejection = DxClusterService.extractSpotRejectionReason(line)
                                        if (rejection != null) {
                                            monitor.deferred.complete(SpotPostResult.Failure(rejection))
                                        } else if (DxClusterService.isClusterPromptLine(line) && monitor.promptSeenAtMs == 0L) {
                                            monitor.promptSeenAtMs = System.currentTimeMillis()
                                        }
                                    }
                                }
                            } catch (_: java.net.SocketTimeoutException) {
                                val currentWriter = activeWriter
                                if (myGen != sessionGeneration.get() ||
                                    currentWriter == null ||
                                    currentWriter.checkError() ||
                                    (System.currentTimeMillis() - lastIncomingDataMs) > 65_000L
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
                            pendingSpotMonitor?.deferred?.complete(
                                SpotPostResult.Failure("Connection interrupted while posting spot.")
                            )
                            _isConnected.value = false
                        }
                    }

                    if (!isActive || myGen != sessionGeneration.get()) break
                    val sessionDurationMs = System.currentTimeMillis() - sessionStartMs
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
        val combined = liveBatch + historyBatch
        val isInitialLoad = _spots.value.isEmpty()
        _spots.update { current ->
            if (isInitialLoad && liveBatch.isEmpty()) {
                mergeSpotBatch(current, histCopyOrdered(historyBatch), bumpExisting = false)
            } else {
                mergeSpotBatch(current, combined, bumpExisting = true)
            }
        }
    }

    private fun histCopyOrdered(historyBatch: List<DxSpot>): List<DxSpot> = historyBatch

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
                val writeFailed = try {
                    synchronized(writer) {
                        writer.print("SH/DX 60\r\n")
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

                var result: SpotPostResult? = null
                val writer = activeWriter
                val usedActiveNodeHost = activeNode?.host
                val canUseActiveSession = _isConnected.value &&
                    writer != null &&
                    !writer.checkError() &&
                    connectedCallsign.equals(loginDe, ignoreCase = true)

                if (canUseActiveSession) {
                    val monitor = PendingSpotMonitor(
                        dxCall = cleanDx,
                        frequency = frequency,
                        deferred = CompletableDeferred()
                    )
                    pendingSpotMonitor = monitor
                    try {
                        val cmd = if (comment.isNotBlank()) {
                            "DX $formattedFreq $cleanDx $comment\r\n"
                        } else {
                            "DX $formattedFreq $cleanDx\r\n"
                        }
                        val writeFailed = synchronized(writer) {
                            writer.print(cmd)
                            writer.flush()
                            writer.checkError()
                        }
                        if (!writeFailed) {
                            val waitStart = System.currentTimeMillis()
                            while (!monitor.deferred.isCompleted && (System.currentTimeMillis() - waitStart) < 3500L) {
                                if (monitor.promptSeenAtMs > 0L && (System.currentTimeMillis() - monitor.promptSeenAtMs) >= 450L) {
                                    monitor.deferred.complete(SpotPostResult.Success(null))
                                    break
                                }
                                delay(100L)
                            }
                            if (monitor.deferred.isCompleted) {
                                result = monitor.deferred.await()
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("DxClusterViewModel", "Direct spot send failed, falling back: ${e.message}")
                    } finally {
                        if (pendingSpotMonitor === monitor) {
                            pendingSpotMonitor = null
                        }
                    }
                }

                // Fallback to dedicated socket when active session wasn't used, timed out, or hit node policy restriction
                val finalResult: SpotPostResult = if (
                    result == null ||
                    (result is SpotPostResult.Failure && DxClusterService.isNodePolicyRejection(result.reason))
                ) {
                    val excludeHost = if (connectedCallsign.equals(loginDe, ignoreCase = true)) usedActiveNodeHost else null
                    DxClusterService.postSpotDetailed(
                        deCall = deCall,
                        dxCall = cleanDx,
                        frequency = frequency,
                        info = comment,
                        excludeHost = excludeHost
                    )
                } else {
                    result
                }

                when (finalResult) {
                    is SpotPostResult.Success -> {
                        val confirmed = finalResult.confirmedSpot ?: run {
                            val timeFormat = SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            val baseCall = com.example.util.CallsignHelper.extractBaseCallsign(cleanDx)
                            val country = com.example.network.getPrefixData(baseCall)["country"] ?: ""
                            DxSpot(
                                id = System.currentTimeMillis(),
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
        streamJob?.cancel()
        activeWriter = null
        activeNode = null
        pendingSpotMonitor?.deferred?.complete(SpotPostResult.Failure("Cluster closed."))
        pendingSpotMonitor = null
        try {
            activeSocket?.close()
        } catch (_: Exception) {}
    }
}
