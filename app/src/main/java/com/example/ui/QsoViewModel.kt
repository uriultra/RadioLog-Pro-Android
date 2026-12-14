package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettings
import com.example.data.LogProfile
import com.example.data.Qso
import com.example.data.QsoRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import android.net.Uri
import android.content.Context
import com.example.util.AdifHelper


class QsoViewModel(
    private val repository: QsoRepository,
    private val sharedPreferences: android.content.SharedPreferences,
    private val wasSetupCompleted: Boolean = false
) : ViewModel() {
    private val _isImporting = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isImporting: kotlinx.coroutines.flow.StateFlow<Boolean> = _isImporting

    var sessionFrequency: String? = null
    var sessionBand: String? = null
    var sessionMode: String? = null

    val appSettings: StateFlow<AppSettings?> = flow {
        var existing = try {
            repository.getSettingsSync()
        } catch (_: Exception) {
            null
        }
        if (existing == null) {
            existing = try {
                repository.insertSettingsIgnore(AppSettings())
                repository.getSettingsSync() ?: AppSettings()
            } catch (_: Exception) {
                AppSettings()
            }
        } else if (wasSetupCompleted && (existing.currentLogProfileId == -1 || !existing.hasAcceptedPrivacyPolicy)) {
            try {
                val profiles = repository.getAllLogProfilesSync()
                if (profiles.isNotEmpty()) {
                    val validProfileId = if (profiles.any { it.id == existing!!.currentLogProfileId }) {
                        existing!!.currentLogProfileId
                    } else {
                        profiles.last().id
                    }
                    repository.recoverSetupState(validProfileId)
                    existing = repository.getSettingsSync() ?: existing!!.copy(
                        currentLogProfileId = validProfileId,
                        hasAcceptedPrivacyPolicy = true
                    )
                }
            } catch (_: Exception) {}
        }
        emit(existing)
        emitAll(repository.appSettings.filterNotNull())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val allLogProfiles = repository.allLogProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentLogProfile = appSettings
        .filterNotNull()
        .flatMapLatest { settings -> repository.getLogProfile(settings.currentLogProfileId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val qsos: StateFlow<List<Qso>> = appSettings
        .filterNotNull()
        .flatMapLatest { settings -> repository.getQsosForProfile(settings.currentLogProfileId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val pendingQrzSyncCount: StateFlow<Int> = appSettings
        .filterNotNull()
        .flatMapLatest { settings -> repository.getPendingQrzSyncCount(settings.currentLogProfileId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _isSyncingQrzQueue = MutableStateFlow(false)
    val isSyncingQrzQueue: StateFlow<Boolean> = _isSyncingQrzQueue

    private val _isCommentLocked = MutableStateFlow(false)
    val isCommentLocked: StateFlow<Boolean> = _isCommentLocked

    fun toggleCommentLock() {
        _isCommentLocked.value = !_isCommentLocked.value
    }

    private val _currentQso = MutableStateFlow(Qso())
    var autoUpdateTime = true
        private set

    fun stopAutoUpdate() { autoUpdateTime = false }

    val currentQso: StateFlow<Qso> = _currentQso
    private var hasUserEditedNewQsoFields = false

    private val _isLookupLoading = MutableStateFlow(false)
    val isLookupLoading: StateFlow<Boolean> = _isLookupLoading

    private val _hasQrzPage = MutableStateFlow(false)
    val hasQrzPage: StateFlow<Boolean> = _hasQrzPage

    private var lookupJob: kotlinx.coroutines.Job? = null
    private var qrzPageJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                repository.migrateLegacyPlaintextCredentialsIfNeeded()
            } catch (_: Exception) {}
        }
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(1000)
                if (autoUpdateTime && _currentQso.value.id == 0) {
                    val now = System.currentTimeMillis()
                    _currentQso.update { it.copy(startDate = now, endDate = now) }
                }
            }
        }
        // Automatically sync pending offline QRZ logbook QSOs when internet returns
        viewModelScope.launch {
            com.example.util.NetworkMonitor.isOnline
                .collect { online ->
                    if (online) {
                        syncPendingQrzQsos()
                    }
                }
        }
        // Automatically revert off locked 3rd+ log profiles when premium expires or is paused
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(repository.appSettings, repository.allLogProfiles) { settings, profiles ->
                Pair(settings, profiles)
            }.collect { (settings, profiles) ->
                if (settings != null && !settings.isPremium && profiles.size > 2) {
                    val currentIdx = profiles.indexOfFirst { it.id == settings.currentLogProfileId }
                    if (currentIdx >= 2) {
                        try {
                            repository.setCurrentLogProfileId(profiles.first().id)
                        } catch (_: Exception) {}
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.appSettings.collect { settings ->
                if (settings == null) {
                    try {
                        repository.insertSettingsIgnore(AppSettings())
                    } catch (_: Exception) {}
                } else if (!hasUserEditedNewQsoFields && _currentQso.value.id == 0 && _currentQso.value.callsign.isEmpty() && _currentQso.value.band.isEmpty()) {
                    val currentMode = sessionMode ?: settings.defaultMode
                    val defaultRst = when (com.example.util.ModeUtils.getModeType(currentMode)) {
                        com.example.util.ModeType.DB -> "00"
                        com.example.util.ModeType.RST -> "599"
                        com.example.util.ModeType.RS -> "59"
                    }
                    _currentQso.value = _currentQso.value.copy(
                        mode = currentMode,
                        rstSent = defaultRst,
                        rstReceived = defaultRst
                    )
                }
            }
        }
    }

    var isNameManuallyEntered: Boolean = false
        private set
    var isGridManuallyEntered: Boolean = false
        private set
    var isCallsignChangedByUser: Boolean = false
        private set

    fun setCurrentQso(qso: Qso) {
        autoUpdateTime = false
        hasUserEditedNewQsoFields = false
        isCallsignChangedByUser = false
        isNameManuallyEntered = qso.operatorName.isNotBlank()
        isGridManuallyEntered = qso.gridSquare.isNotBlank()
        _currentQso.value = qso
    }

    suspend fun loadQsoByIdIfNeeded(qsoId: Int) {
        if (qsoId == 0 || _currentQso.value.id == qsoId) return
        val profileId = appSettings.value?.currentLogProfileId
            ?: repository.getSettingsSync()?.currentLogProfileId
            ?: return
        if (profileId == -1) return
        val match = repository.getQsosForProfileSync(profileId).firstOrNull { it.id == qsoId }
        if (match != null) {
            setCurrentQso(match)
        }
    }

    fun setOperatorNameManually(name: String) {
        isNameManuallyEntered = true
        updateCurrentQso(operatorName = name)
    }

    fun setGridSquareManually(grid: String) {
        isGridManuallyEntered = true
        updateCurrentQso(gridSquare = grid)
    }

    fun onCallsignInputChanged(newCallsign: String) {
        isCallsignChangedByUser = true
        isNameManuallyEntered = false
        isGridManuallyEntered = false
        _hasQrzPage.value = false
        updateCurrentQso(
            callsign = newCallsign,
            country = "",
            dxcc = "",
            ituZone = "",
            cqZone = "",
            gridSquare = ""
        )
    }

    fun updateCurrentQso(
        callsign: String? = null,
        startDate: Long? = null,
        endDate: Long? = null,
        band: String? = null,
        mode: String? = null,
        frequency: String? = null,
        rstSent: String? = null,
        rstReceived: String? = null,
        dxcc: String? = null,
        country: String? = null,
        operatorName: String? = null,
        comment: String? = null,
        ituZone: String? = null,
        cqZone: String? = null,
        myGridSquare: String? = null,
        gridSquare: String? = null,
        mySig: String? = null,
        mySigInfo: String? = null,
        sig: String? = null,
        sigInfo: String? = null
    ) {
        val newModeToSet = mode
        if (_currentQso.value.id == 0 && (mode != null || rstSent != null || rstReceived != null || band != null || frequency != null)) {
            hasUserEditedNewQsoFields = true
        }

        _currentQso.update { current ->
            var finalMode = newModeToSet ?: current.mode
            val finalBand = band ?: current.band

            if (newModeToSet != null && finalBand.isNotBlank()) {
                sharedPreferences.edit().putString("mode_for_band_$finalBand", newModeToSet).apply()
            }

            if (band != null && band != current.band && newModeToSet == null) {
                finalMode = if (band.isNotBlank()) {
                    sharedPreferences.getString("mode_for_band_$band", current.mode.ifBlank { "USB" }) ?: "USB"
                } else {
                    current.mode.ifBlank { "USB" }
                }
            }

            val resolvedRstSent = if (rstSent != null) {
                rstSent
            } else if (finalMode != current.mode) {
                com.example.util.ModeUtils.convertRstForMode(current.rstSent, finalMode, current.mode)
            } else {
                current.rstSent
            }

            val resolvedRstRecv = if (rstReceived != null) {
                rstReceived
            } else if (finalMode != current.mode) {
                com.example.util.ModeUtils.convertRstForMode(current.rstReceived, finalMode, current.mode)
            } else {
                current.rstReceived
            }

            if (callsign != null && callsign != current.callsign) {
                _hasQrzPage.value = false
            }

            current.copy(
                callsign = callsign ?: current.callsign,
                startDate = startDate ?: current.startDate,
                endDate = endDate ?: current.endDate,
                band = finalBand,
                mode = finalMode,
                frequency = frequency ?: current.frequency,
                rstSent = resolvedRstSent,
                rstReceived = resolvedRstRecv,
                dxcc = dxcc ?: current.dxcc,
                country = country ?: current.country,
                operatorName = operatorName ?: current.operatorName,
                comment = comment ?: current.comment,
                ituZone = ituZone ?: current.ituZone,
                cqZone = cqZone ?: current.cqZone,
                myGridSquare = myGridSquare ?: current.myGridSquare,
                gridSquare = gridSquare ?: current.gridSquare,
                mySig = mySig ?: current.mySig,
                mySigInfo = mySigInfo ?: current.mySigInfo,
                sig = sig ?: current.sig,
                sigInfo = sigInfo ?: current.sigInfo
            )
        }
    }

    suspend fun lookupCallsignDirect(callsign: String): com.example.network.QrzResponse? {
        val settings = appSettings.value ?: return null
        if (!settings.isPremium) return null
        if (callsign.isBlank()) return null
        return repository.lookupCallsign(callsign.trim(), settings.qrzUsername, settings.qrzPassword)
    }

    suspend fun checkQrzPageExists(callsign: String): Boolean {
        if (callsign.isBlank() || !com.example.util.CallsignHelper.isValidCallsign(callsign.trim())) return false
        return repository.checkHasQrzPage(callsign.trim())
    }

    fun lookupCallsign(callsign: String) {
        val settings = appSettings.value ?: return
        val clean = callsign.trim().uppercase()
        val isQrzConnected = settings.isPremium && settings.qrzUsername.isNotBlank() && settings.qrzPassword.isNotBlank()

        lookupJob?.cancel()
        qrzPageJob?.cancel()

        if (clean.isBlank()) {
            _hasQrzPage.value = false
            _isLookupLoading.value = false
            return
        }

        // If editing an existing QSO and the callsign was NOT changed by user,
        // do not change any fields (operatorName, gridSquare, etc.) on page load (even if QRZ API is on).
        val isExistingQsoOnLoad = _currentQso.value.id != 0 && !isCallsignChangedByUser

        // 1. Immediately perform local prefix lookup (0 ms, completely offline ARRL dataset)
        val prefixData = if (!isExistingQsoOnLoad) com.example.network.getPrefixData(clean) else emptyMap()
        if (prefixData.isNotEmpty() && _currentQso.value.callsign.trim().uppercase() == clean) {
            updateCurrentQso(
                country = prefixData["country"]?.takeIf { it.isNotBlank() } ?: _currentQso.value.country,
                dxcc = prefixData["dxcc"]?.takeIf { it.isNotBlank() } ?: _currentQso.value.dxcc,
                ituZone = prefixData["itu"]?.takeIf { it.isNotBlank() } ?: _currentQso.value.ituZone,
                cqZone = prefixData["cq"]?.takeIf { it.isNotBlank() } ?: _currentQso.value.cqZone
            )
        }

        val isOnline = com.example.util.NetworkMonitor.isOnline.value

        // 2. If QRZ XML API is connected and device is online, perform remote lookup for name/grid
        if (isOnline && isQrzConnected && !isExistingQsoOnLoad) {
            _isLookupLoading.value = true
            lookupJob = viewModelScope.launch {
                try {
                    val remoteResponse = repository.lookupCallsign(clean, settings.qrzUsername, settings.qrzPassword)
                    if (_currentQso.value.callsign.trim().uppercase() == clean && remoteResponse != null) {
                        val currentCountry = _currentQso.value.country
                        val currentName = _currentQso.value.operatorName
                        val currentGrid = _currentQso.value.gridSquare

                        val finalName = if (isNameManuallyEntered) {
                            currentName
                        } else if (!remoteResponse.name.isNullOrBlank()) {
                            remoteResponse.name!!
                        } else {
                            currentName
                        }

                        val finalGrid = if (isGridManuallyEntered) {
                            currentGrid
                        } else {
                            remoteResponse.grid?.takeIf { it.isNotBlank() }?.let { com.example.util.LocationHelper.formatGridSquare(it) } ?: currentGrid
                        }

                        updateCurrentQso(
                            operatorName = finalName,
                            country = remoteResponse.country?.takeIf { it.isNotBlank() } ?: currentCountry,
                            dxcc = remoteResponse.dxcc?.takeIf { it.isNotBlank() } ?: _currentQso.value.dxcc,
                            ituZone = remoteResponse.itu?.takeIf { it.isNotBlank() } ?: _currentQso.value.ituZone,
                            cqZone = remoteResponse.cq?.takeIf { it.isNotBlank() } ?: _currentQso.value.cqZone,
                            gridSquare = finalGrid
                        )

                        if (!remoteResponse.callsign.isNullOrBlank()) {
                            _hasQrzPage.value = true
                            repository.markQrzPageExists(clean, true)
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("QsoViewModel", "Error looking up QRZ data", e)
                } finally {
                    _isLookupLoading.value = false
                }
            }
        } else {
            _isLookupLoading.value = false
        }

        // 3. Asynchronously check if QRZ page exists for the callsign in the background
        if (isOnline && com.example.util.CallsignHelper.isValidCallsign(clean)) {
            qrzPageJob = viewModelScope.launch {
                try {
                    val pageExists = repository.checkHasQrzPage(clean)
                    if (_currentQso.value.callsign.trim().uppercase() == clean) {
                        _hasQrzPage.value = pageExists
                    }
                } catch (e: Exception) {
                    android.util.Log.d("QsoViewModel", "Error checking QRZ page: ${e.message}")
                }
            }
        } else {
            _hasQrzPage.value = false
        }
    }

    fun saveCurrentQso() {
        val profileId = appSettings.value?.currentLogProfileId ?: return
        if (profileId == -1) return

        if (_currentQso.value.id == 0 && appSettings.value?.saveCurrentSession == true) {
            sessionFrequency = _currentQso.value.frequency
            sessionBand = _currentQso.value.band
            sessionMode = _currentQso.value.mode
        } else if (_currentQso.value.id == 0) {
            sessionFrequency = null
            sessionBand = null
            sessionMode = null
        }

        val grid = currentLogProfile.value?.gridSquare ?: ""
        val qsoToSave = _currentQso.value.copy(
            logProfileId = profileId,
            myGridSquare = if (_currentQso.value.id == 0) grid else _currentQso.value.myGridSquare.ifBlank { grid }
        )

        viewModelScope.launch {
            if (qsoToSave.id == 0) {
                var finalQso = qsoToSave
                val currentSettings = appSettings.value
                val qrzConnected = currentSettings?.isPremium == true &&
                        currentSettings.qrzUsername.isNotBlank() &&
                        currentSettings.qrzPassword.isNotBlank() &&
                        com.example.util.NetworkMonitor.isOnline.value
                if ((finalQso.country.isBlank() || finalQso.dxcc.isBlank()) && qrzConnected) {
                    val response = repository.lookupCallsign(finalQso.callsign, currentSettings!!.qrzUsername, currentSettings.qrzPassword)
                    if (response != null) {
                        finalQso = finalQso.copy(
                            operatorName = finalQso.operatorName.ifBlank { response.name ?: "" },
                            country = finalQso.country.ifBlank { response.country ?: "" },
                            dxcc = finalQso.dxcc.ifBlank { response.dxcc ?: "" },
                            ituZone = finalQso.ituZone.ifBlank { response.itu ?: "" },
                            cqZone = finalQso.cqZone.ifBlank { response.cq ?: "" },
                            gridSquare = finalQso.gridSquare.ifBlank { response.grid?.let { com.example.util.LocationHelper.formatGridSquare(it) } ?: "" }
                        )
                    }
                }
                if (finalQso.country.isBlank() || finalQso.dxcc.isBlank()) {
                    val prefixData = com.example.network.getPrefixData(finalQso.callsign)
                    if (prefixData.isNotEmpty()) {
                        finalQso = finalQso.copy(
                            country = finalQso.country.ifBlank { prefixData["country"] ?: "" },
                            dxcc = finalQso.dxcc.ifBlank { prefixData["dxcc"] ?: "" },
                            ituZone = finalQso.ituZone.ifBlank { prefixData["itu"] ?: "" },
                            cqZone = finalQso.cqZone.ifBlank { prefixData["cq"] ?: "" }
                        )
                    }
                }
                val settings = appSettings.value
                val profile = currentLogProfile.value
                val syncKey = profile?.qrzApiKey?.trim()?.takeIf { it.isNotBlank() } ?: ""
                val shouldQueueQrzSync = settings?.isPremium == true && settings.qrzLogSyncEnabled && syncKey.isNotBlank() && profile != null
                val insertedId = repository.insert(finalQso.copy(qrzSyncPending = shouldQueueQrzSync)).toInt()

                if (shouldQueueQrzSync && com.example.util.NetworkMonitor.isOnline.value) {
                    val qrzStationCallsign = profile!!.qrzSyncCallsign.ifBlank {
                        com.example.util.CallsignHelper.extractBaseCallsign(profile.callsign)
                    }
                    val adif = com.example.util.AdifHelper.exportToAdif(listOf(finalQso), qrzStationCallsign)
                    val synced = repository.insertQrzLogbook(adif, syncKey)
                    if (synced) {
                        repository.markQrzSynced(insertedId)
                    }
                }
            } else {
                repository.update(qsoToSave)
            }
        }
    }

    fun syncPendingQrzQsos(onResult: ((Int) -> Unit)? = null) {
        if (_isSyncingQrzQueue.value) return
        viewModelScope.launch {
            _isSyncingQrzQueue.value = true
            var syncedCount = 0
            try {
                if (!com.example.util.NetworkMonitor.isOnline.value) return@launch
                val settings = appSettings.value ?: repository.getSettingsSync() ?: return@launch
                if (!settings.isPremium || !settings.qrzLogSyncEnabled) return@launch
                val profile = currentLogProfile.value ?: repository.getLogProfileSync(settings.currentLogProfileId) ?: return@launch
                val syncKey = profile.qrzApiKey.trim()
                if (syncKey.isBlank()) return@launch
                val qrzStationCallsign = profile.qrzSyncCallsign.ifBlank {
                    com.example.util.CallsignHelper.extractBaseCallsign(profile.callsign)
                }
                val pending = repository.getPendingQrzSyncQsos(profile.id)
                for (qso in pending) {
                    if (!com.example.util.NetworkMonitor.isOnline.value) break
                    val adif = com.example.util.AdifHelper.exportToAdif(listOf(qso), qrzStationCallsign)
                    val ok = repository.insertQrzLogbook(adif, syncKey)
                    if (ok) {
                        repository.markQrzSynced(qso.id)
                        syncedCount++
                    }
                }
            } catch (_: Exception) {
            } finally {
                _isSyncingQrzQueue.value = false
                onResult?.invoke(syncedCount)
            }
        }
    }

    fun deleteQso(qso: Qso) {
        resetCurrentQso()
        viewModelScope.launch {
            repository.delete(qso)
        }
    }

    fun deleteLogProfile(profile: LogProfile) {
        viewModelScope.launch {
            repository.deleteQsosForProfile(profile.id)
            repository.deleteLogProfile(profile)
        }
    }

    fun exportCsv(context: Context, profileId: Int, uri: Uri) {
        viewModelScope.launch {
            val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
            if (!settings.isPremium) return@launch
            val qsos = repository.getQsosForProfileSync(profileId)
            val profile = repository.getLogProfileSync(profileId)
            val stationCallsign = profile?.callsign ?: ""
            val csvString = AdifHelper.exportToCsv(qsos, stationCallsign)
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(csvString.toByteArray())
                }
            } catch (e: Exception) {
                android.util.Log.w("QsoViewModel", "Failed to export CSV: ${e.message}")
            }
        }
    }

    fun exportAdif(context: Context, profileId: Int, uri: Uri) {
        viewModelScope.launch {
            val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
            if (!settings.isPremium) return@launch
            val qsos = repository.getQsosForProfileSync(profileId)
            val profile = repository.getLogProfileSync(profileId)
            val stationCallsign = profile?.callsign ?: ""
            val adifString = AdifHelper.exportToAdif(qsos, stationCallsign)
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(adifString.toByteArray())
                }
            } catch (e: Exception) {
                android.util.Log.w("QsoViewModel", "Failed to export ADIF: ${e.message}")
            }
        }
    }

    fun importAdif(context: Context, profileId: Int, uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
                    if (!settings.isPremium) return@withContext
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        val content = AdifHelper.readBoundedText(inputStream)
                        var qsos = AdifHelper.parseAdif(content, profileId)
                        val allowQrzLookup = settings.isPremium && settings.qrzUsername.isNotBlank() && settings.qrzPassword.isNotBlank()
                        val qrzUser = if (allowQrzLookup) settings.qrzUsername else ""
                        val qrzPass = if (allowQrzLookup) settings.qrzPassword else ""

                        qsos = qsos.map { qso ->
                            if (qso.country.isBlank() || qso.dxcc.isBlank() || (allowQrzLookup && qso.operatorName.isBlank())) {
                                val response = repository.lookupCallsign(qso.callsign, qrzUser, qrzPass)
                                if (response != null) {
                                    qso.copy(
                                        operatorName = qso.operatorName.ifBlank { response.name ?: "" },
                                        country = qso.country.ifBlank { response.country ?: "" },
                                        dxcc = qso.dxcc.ifBlank { response.dxcc ?: "" },
                                        ituZone = qso.ituZone.ifBlank { response.itu ?: "" },
                                        cqZone = qso.cqZone.ifBlank { response.cq ?: "" },
                                        gridSquare = qso.gridSquare.ifBlank { response.grid?.let { com.example.util.LocationHelper.formatGridSquare(it) } ?: "" }
                                    )
                                } else {
                                    qso
                                }
                            } else {
                                qso
                            }
                        }

                        if (qsos.isNotEmpty()) {
                            repository.insertQsos(qsos)
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("QsoViewModel", "Failed to import ADIF: ${e.message}")
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun getFileName(context: Context, uri: Uri): String {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) {
                        result = cursor.getString(index)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result?.removeSuffix(".adi")?.removeSuffix(".adif") ?: "Imported Log"
    }

    fun importValidatedQsosAsNewProfile(
        qsosToImport: List<Qso>,
        profileName: String,
        callsign: String,
        gridSquare: String,
        apiKey: String = ""
    ) {
        if (qsosToImport.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
                    if (!settings.isPremium) return@withContext
                    val effectiveApiKey = apiKey.trim()
                    val finalCallsign = callsign.trim().uppercase().ifBlank { "N0CALL" }
                    val finalGridSquare = com.example.util.LocationHelper.filterGridSquare(gridSquare.trim())
                    val profileId = repository.insertLogProfile(
                        com.example.data.LogProfile(
                            logName = profileName.trim(),
                            callsign = finalCallsign,
                            gridSquare = finalGridSquare,
                            qrzApiKey = effectiveApiKey
                        )
                    )

                    val allowQrzLookup = settings.isPremium && settings.qrzUsername.isNotBlank() && settings.qrzPassword.isNotBlank()
                    val qrzUser = if (allowQrzLookup) settings.qrzUsername else ""
                    val qrzPass = if (allowQrzLookup) settings.qrzPassword else ""
                    val qsos = qsosToImport.map { rawQso ->
                        val baseQso = rawQso.copy(
                            logProfileId = profileId.toInt(),
                            myGridSquare = finalGridSquare.ifBlank { rawQso.myGridSquare }
                        )
                        if (baseQso.country.isBlank() || baseQso.dxcc.isBlank() || (allowQrzLookup && baseQso.operatorName.isBlank())) {
                            val response = repository.lookupCallsign(baseQso.callsign, qrzUser, qrzPass)
                            if (response != null) {
                                baseQso.copy(
                                    operatorName = baseQso.operatorName.ifBlank { response.name ?: "" },
                                    country = baseQso.country.ifBlank { response.country ?: "" },
                                    dxcc = baseQso.dxcc.ifBlank { response.dxcc ?: "" },
                                    ituZone = baseQso.ituZone.ifBlank { response.itu ?: "" },
                                    cqZone = baseQso.cqZone.ifBlank { response.cq ?: "" },
                                    gridSquare = baseQso.gridSquare.ifBlank { response.grid?.let { com.example.util.LocationHelper.formatGridSquare(it) } ?: "" }
                                )
                            } else {
                                baseQso
                            }
                        } else {
                            baseQso
                        }
                    }

                    if (qsos.isNotEmpty()) {
                        repository.insertQsos(qsos.sortedByDescending { it.startDate })
                    }
                    if (effectiveApiKey.isNotBlank()) {
                        val cur = repository.getOrCreateSettingsSync()
                        repository.insertSettings(cur.copy(
                            currentLogProfileId = profileId.toInt(),
                            qrzLogSyncEnabled = true
                        ))
                    } else {
                        repository.setCurrentLogProfileId(profileId.toInt())
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("QsoViewModel", "Failed to import validated QSOs: ${e.message}")
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun importAdifAsNewProfile(context: Context, uri: Uri, profileName: String? = null, apiKey: String = "") {
        viewModelScope.launch {
            val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
            if (!settings.isPremium) return@launch
            val fileName = profileName ?: getFileName(context, uri).take(20)
            val content = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { AdifHelper.readBoundedText(it) } ?: ""
                } catch (e: Exception) {
                    android.util.Log.w("QsoViewModel", "Failed to read ADIF import: ${e.message}")
                    ""
                }
            }
            val analysis = AdifHelper.analyzeAdif(content, 0)
            if (analysis.validQsos.isEmpty()) return@launch
            importValidatedQsosAsNewProfile(
                qsosToImport = analysis.validQsos.map { it.qso },
                profileName = fileName,
                callsign = analysis.initialOperatorCallsign.ifBlank { "N0CALL" },
                gridSquare = analysis.initialOperatorGridSquare,
                apiKey = apiKey
            )
        }
    }

    fun resetCurrentQso() {
        autoUpdateTime = true
        hasUserEditedNewQsoFields = false
        isCallsignChangedByUser = false
        isNameManuallyEntered = false
        isGridManuallyEntered = false
        _hasQrzPage.value = false
        val settings = appSettings.value ?: AppSettings()

        val initialBand = sessionBand ?: ""
        val savedMode = if (initialBand.isNotBlank()) sharedPreferences.getString("mode_for_band_$initialBand", "USB") ?: "USB" else "USB"
        val currentMode = sessionMode ?: savedMode

        val defaultRst = when (com.example.util.ModeUtils.getModeType(currentMode)) {
            com.example.util.ModeType.DB -> "00"
            com.example.util.ModeType.RST -> "599"
            com.example.util.ModeType.RS -> "59"
        }

        val preservedComment = if (_isCommentLocked.value) _currentQso.value.comment else ""
        _currentQso.value = com.example.data.Qso(
            frequency = sessionFrequency ?: "",
            band = sessionBand ?: "",
            mode = currentMode,
            rstSent = defaultRst,
            rstReceived = defaultRst,
            comment = preservedComment
        )
    }

    fun createProfileAndSetCurrent(
        logName: String,
        callsign: String,
        name: String,
        gridSquare: String,
        qrzUser: String? = null,
        qrzPass: String? = null,
        qrzApiKey: String? = null
    ) {
        viewModelScope.launch {
            var finalName = name
            var finalGrid = gridSquare
            val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
            val isPremium = settings.isPremium

            // Enforce the 2-profile free tier limit at the ViewModel layer
            if (!isPremium) {
                val existingProfiles = repository.getAllLogProfilesSync()
                if (existingProfiles.size >= 2) return@launch
            }

            val cleanCall = callsign.trim().uppercase()
            val user = if (isPremium) (qrzUser ?: settings.qrzUsername) else ""
            val pass = if (isPremium) (qrzPass ?: settings.qrzPassword) else ""
            val apiKey = if (isPremium) (qrzApiKey ?: "").trim() else ""

            if (isPremium && user.isNotBlank() && pass.isNotBlank() && com.example.util.NetworkMonitor.isOnline.value) {
                val response = repository.lookupCallsign(cleanCall, user, pass)
                if (response != null) {
                    if (finalName.isBlank() && !response.name.isNullOrBlank()) finalName = response.name
                    if (finalGrid.isBlank() && !response.grid.isNullOrBlank()) finalGrid = com.example.util.LocationHelper.formatGridSquare(response.grid)
                }
            }
            val id = repository.insertLogProfile(LogProfile(logName = logName, callsign = cleanCall, name = finalName, gridSquare = finalGrid, qrzApiKey = apiKey)).toInt()
            val currentSettings = repository.getOrCreateSettingsSync()

            val updatedSettings = currentSettings.copy(
                currentLogProfileId = id,
                qrzUsername = if (isPremium) (qrzUser ?: currentSettings.qrzUsername) else currentSettings.qrzUsername,
                qrzPassword = if (isPremium) (qrzPass ?: currentSettings.qrzPassword) else currentSettings.qrzPassword,
                qrzLogSyncEnabled = if (isPremium && apiKey.isNotBlank()) true else currentSettings.qrzLogSyncEnabled
            )
            repository.insertSettings(updatedSettings)
        }
    }

    fun updateProfile(logProfile: LogProfile) {
        viewModelScope.launch {
            val isPremium = appSettings.value?.isPremium == true
            val sanitized = if (isPremium) {
                logProfile
            } else {
                val existing = repository.getLogProfileSync(logProfile.id)
                logProfile.copy(qrzApiKey = existing?.qrzApiKey ?: "")
            }
            repository.updateLogProfile(sanitized)
        }
    }

    fun switchProfile(id: Int) {
        viewModelScope.launch {
            val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
            if (!settings.isPremium) {
                val profiles = repository.getAllLogProfilesSync()
                val idx = profiles.indexOfFirst { it.id == id }
                if (idx >= 2) return@launch
            }
            repository.setCurrentLogProfileId(id)
        }
    }

    suspend fun checkQrzConnection(username: String, password: String): Boolean {
        if (appSettings.value?.isPremium != true) return false
        return repository.checkQrzConnection(username, password)
    }

    suspend fun checkQrzApiKey(apiKey: String): Boolean {
        if (appSettings.value?.isPremium != true) return false
        return repository.checkQrzApiKey(apiKey)
    }

    suspend fun validateQrzApiKey(apiKey: String): com.example.network.QrzApiKeyValidationResult {
        if (appSettings.value?.isPremium != true) return com.example.network.QrzApiKeyValidationResult.INVALID
        return repository.validateQrzApiKey(apiKey)
    }

    fun updateQrzCredentials(username: String, password: String, apiKey: String = "") {
        viewModelScope.launch {
            val currentSettings = repository.getOrCreateSettingsSync()
            val isClearing = username.isBlank() && password.isBlank()
            if (!currentSettings.isPremium && !isClearing) return@launch
            repository.insertSettings(currentSettings.copy(qrzUsername = username, qrzPassword = password))

            val profile = currentLogProfile.value
            if (currentSettings.isPremium && profile != null && username.isNotBlank() && password.isNotBlank()) {
                val response = repository.lookupCallsign(profile.callsign.trim(), username, password)
                if (response != null) {
                    val finalName = response.name ?: profile.name
                    val finalGrid = response.grid?.let { com.example.util.LocationHelper.formatGridSquare(it) } ?: profile.gridSquare
                    repository.updateLogProfile(profile.copy(name = finalName, gridSquare = finalGrid))
                }
            }
        }
    }

    fun clearCurrentSession() {
        sessionFrequency = null
        sessionBand = null
        sessionMode = null
        if (_currentQso.value.id == 0) {
            resetCurrentQso()
        }
    }

    fun logDirectQso(
        qso: Qso,
        onComplete: () -> Unit = {}
    ) {
        val profileId = appSettings.value?.currentLogProfileId ?: return
        if (profileId == -1) return
        val grid = currentLogProfile.value?.gridSquare ?: ""
        val now = System.currentTimeMillis()
        val qsoToSave = qso.copy(
            id = 0,
            logProfileId = profileId,
            callsign = qso.callsign.trim().uppercase(),
            myGridSquare = if (qso.myGridSquare.isBlank()) grid else qso.myGridSquare,
            startDate = if (qso.startDate == 0L) now else qso.startDate,
            endDate = if (qso.endDate == 0L) now else qso.endDate
        )
        onComplete()
        viewModelScope.launch {
            var finalQso = qsoToSave
            val currentSettings = appSettings.value
            if (finalQso.country.isBlank() &&
                currentSettings?.isPremium == true &&
                currentSettings.qrzUsername.isNotBlank() &&
                currentSettings.qrzPassword.isNotBlank()
            ) {
                val response = repository.lookupCallsign(finalQso.callsign, currentSettings.qrzUsername, currentSettings.qrzPassword)
                if (response != null) {
                    finalQso = finalQso.copy(
                        operatorName = finalQso.operatorName.ifBlank { response.name ?: "" },
                        country = finalQso.country.ifBlank { response.country ?: "" },
                        dxcc = finalQso.dxcc.ifBlank { response.dxcc ?: "" },
                        ituZone = finalQso.ituZone.ifBlank { response.itu ?: "" },
                        cqZone = finalQso.cqZone.ifBlank { response.cq ?: "" },
                        gridSquare = finalQso.gridSquare.ifBlank { response.grid?.let { com.example.util.LocationHelper.formatGridSquare(it) } ?: "" }
                    )
                }
            }
            if (finalQso.country.isBlank() || finalQso.dxcc.isBlank()) {
                val base = com.example.util.CallsignHelper.extractBaseCallsign(finalQso.callsign)
                val prefixData = com.example.network.getPrefixData(base)
                val country = prefixData["country"] ?: ""
                val dxcc = prefixData["dxcc"] ?: ""
                val cq = prefixData["cq"] ?: ""
                val itu = prefixData["itu"] ?: ""
                if (country.isNotBlank()) {
                    finalQso = finalQso.copy(
                        country = finalQso.country.ifBlank { country },
                        dxcc = finalQso.dxcc.ifBlank { dxcc },
                        cqZone = finalQso.cqZone.ifBlank { cq },
                        ituZone = finalQso.ituZone.ifBlank { itu }
                    )
                }
            }
            val settings = appSettings.value
            val profile = currentLogProfile.value
            val syncKey = profile?.qrzApiKey?.trim()?.takeIf { it.isNotBlank() } ?: ""
            val shouldQueueQrzSync = settings?.isPremium == true && settings.qrzLogSyncEnabled && profile != null && syncKey.isNotBlank()
            val insertedId = repository.insert(finalQso.copy(qrzSyncPending = shouldQueueQrzSync)).toInt()

            if (shouldQueueQrzSync && com.example.util.NetworkMonitor.isOnline.value) {
                val qrzStationCallsign = profile!!.qrzSyncCallsign.ifBlank {
                    com.example.util.CallsignHelper.extractBaseCallsign(profile.callsign)
                }
                val adif = com.example.util.AdifHelper.exportToAdif(listOf(finalQso), qrzStationCallsign)
                val synced = repository.insertQrzLogbook(adif, syncKey)
                if (synced) {
                    repository.markQrzSynced(insertedId)
                }
            }
        }
    }

    fun logDirectQso(
        callsign: String,
        frequency: String,
        band: String,
        mode: String,
        rstSent: String = "59",
        rstReceived: String = "59",
        country: String = "",
        operatorName: String = "",
        comment: String = "",
        dxcc: String = "",
        ituZone: String = "",
        cqZone: String = "",
        onComplete: () -> Unit = {}
    ) {
        val profileId = appSettings.value?.currentLogProfileId ?: return
        if (profileId == -1) return
        val grid = currentLogProfile.value?.gridSquare ?: ""
        val now = System.currentTimeMillis()
        val qsoToSave = Qso(
            logProfileId = profileId,
            callsign = callsign.trim().uppercase(),
            frequency = frequency.trim(),
            band = band.trim(),
            mode = mode.trim(),
            rstSent = rstSent.trim(),
            rstReceived = rstReceived.trim(),
            country = country.trim(),
            operatorName = operatorName.trim(),
            comment = comment.trim(),
            dxcc = dxcc.trim(),
            ituZone = ituZone.trim(),
            cqZone = cqZone.trim(),
            myGridSquare = grid,
            startDate = now,
            endDate = now
        )
        viewModelScope.launch {
            repository.insert(qsoToSave)

            val settings = appSettings.value
            val profile = currentLogProfile.value
            val syncKey = profile?.qrzApiKey?.trim()?.takeIf { it.isNotBlank() } ?: ""
            if (settings?.isPremium == true && settings.qrzLogSyncEnabled && profile != null && syncKey.isNotBlank()) {
                val qrzStationCallsign = profile.qrzSyncCallsign.ifBlank {
                    com.example.util.CallsignHelper.extractBaseCallsign(profile.callsign)
                }
                val adif = com.example.util.AdifHelper.exportToAdif(listOf(qsoToSave), qrzStationCallsign)
                repository.insertQrzLogbook(adif, syncKey)
            }

            onComplete()
        }
    }

    fun unlockAllPremiumFeatures() {
        viewModelScope.launch {
            repository.setPremiumStatus(true)
        }
    }

    fun pauseSubscription() {
        viewModelScope.launch {
            repository.setPremiumStatus(false)
        }
    }

    fun acceptPrivacyPolicy() {
        viewModelScope.launch {
            repository.setHasAcceptedPrivacyPolicy(true)
        }
    }

    fun updateSettings(settings: AppSettings) {
        if (!settings.saveCurrentSession) {
            clearCurrentSession()
        }
        viewModelScope.launch {
            repository.insertSettings(settings)
        }
    }

    fun updateThemeMode(mode: Int) {
        viewModelScope.launch {
            val currentSettings = repository.getOrCreateSettingsSync()
            if (!currentSettings.isPremium) return@launch
            repository.insertSettings(currentSettings.copy(themeMode = mode))
        }
    }

    fun updatePrimaryColor(color: Long) {
        viewModelScope.launch {
            val currentSettings = repository.getOrCreateSettingsSync()
            if (!currentSettings.isPremium) return@launch
            repository.insertSettings(currentSettings.copy(primaryColor = color))
        }
    }
    fun clearAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.clearAllData()
            onComplete()
        }
    }
}

class QsoViewModelFactory(
    private val repository: QsoRepository,
    private val sharedPreferences: android.content.SharedPreferences,
    private val wasSetupCompleted: Boolean = false
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(QsoViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return QsoViewModel(repository, sharedPreferences, wasSetupCompleted) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}