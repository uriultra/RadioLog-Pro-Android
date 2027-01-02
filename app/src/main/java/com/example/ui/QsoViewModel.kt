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

    private val _isTxPowerLocked = MutableStateFlow(sharedPreferences.getBoolean("tx_power_locked", false))
    val isTxPowerLocked: StateFlow<Boolean> = _isTxPowerLocked

    private val _isRigLocked = MutableStateFlow(sharedPreferences.getBoolean("rig_locked", false))
    val isRigLocked: StateFlow<Boolean> = _isRigLocked

    private val _isAntennaLocked = MutableStateFlow(sharedPreferences.getBoolean("antenna_locked", false))
    val isAntennaLocked: StateFlow<Boolean> = _isAntennaLocked

    fun toggleTxPowerLock() {
        val next = !_isTxPowerLocked.value
        _isTxPowerLocked.value = next
        sharedPreferences.edit()
            .putBoolean("tx_power_locked", next)
            .putString("locked_tx_power", if (next) _currentQso.value.txPower else "")
            .apply()
    }

    fun toggleRigLock() {
        val next = !_isRigLocked.value
        _isRigLocked.value = next
        sharedPreferences.edit()
            .putBoolean("rig_locked", next)
            .putString("locked_rig", if (next) _currentQso.value.myRig else "")
            .apply()
    }

    fun toggleAntennaLock() {
        val next = !_isAntennaLocked.value
        _isAntennaLocked.value = next
        sharedPreferences.edit()
            .putBoolean("antenna_locked", next)
            .putString("locked_antenna", if (next) _currentQso.value.myAntenna else "")
            .apply()
    }

    private val _currentQso = MutableStateFlow(Qso())
    var autoUpdateTime = true
        private set

    fun stopAutoUpdate() { autoUpdateTime = false }

    val currentQso: StateFlow<Qso> = _currentQso
    private var hasUserEditedNewQsoFields = false

    private val _isLookupLoading = MutableStateFlow(false)
    val isLookupLoading: StateFlow<Boolean> = _isLookupLoading

    private var lookupJob: kotlinx.coroutines.Job? = null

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
                        rstReceived = defaultRst,
                        txPower = if (_isTxPowerLocked.value) sharedPreferences.getString("locked_tx_power", "").orEmpty() else _currentQso.value.txPower,
                        myRig = if (_isRigLocked.value) sharedPreferences.getString("locked_rig", "").orEmpty() else _currentQso.value.myRig,
                        myAntenna = if (_isAntennaLocked.value) sharedPreferences.getString("locked_antenna", "").orEmpty() else _currentQso.value.myAntenna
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
        sigInfo: String? = null,
        txPower: String? = null,
        myRig: String? = null,
        myAntenna: String? = null
    ) {
        if (txPower != null && _isTxPowerLocked.value && _currentQso.value.id == 0) {
            sharedPreferences.edit().putString("locked_tx_power", txPower).apply()
        }
        if (myRig != null && _isRigLocked.value && _currentQso.value.id == 0) {
            sharedPreferences.edit().putString("locked_rig", myRig).apply()
        }
        if (myAntenna != null && _isAntennaLocked.value && _currentQso.value.id == 0) {
            sharedPreferences.edit().putString("locked_antenna", myAntenna).apply()
        }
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
                sigInfo = sigInfo ?: current.sigInfo,
                txPower = txPower ?: current.txPower,
                myRig = myRig ?: current.myRig,
                myAntenna = myAntenna ?: current.myAntenna
            )
        }
    }

    suspend fun lookupCallsignDirect(callsign: String): com.example.network.QrzResponse? {
        val settings = appSettings.value ?: return null
        if (!settings.isPremium) return null
        if (callsign.isBlank()) return null
        return repository.lookupCallsign(callsign.trim(), settings.qrzUsername, settings.qrzPassword)
    }

    fun lookupCallsign(callsign: String) {
        val settings = appSettings.value ?: return
        val clean = callsign.trim().uppercase()
        val isQrzConnected = settings.isPremium && settings.qrzUsername.isNotBlank() && settings.qrzPassword.isNotBlank()

        lookupJob?.cancel()

        if (clean.isBlank()) {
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

    suspend fun getQsosForProfileNow(profileId: Int): List<Qso> =
        repository.getQsosForProfileSync(profileId)

    fun restoreQso(qso: Qso) {
        viewModelScope.launch {
            repository.insert(qso)
        }
    }

    fun restoreQsos(qsos: List<Qso>) {
        if (qsos.isEmpty()) return
        viewModelScope.launch {
            repository.insertQsos(qsos)
        }
    }

    fun deleteQsosByIds(ids: List<Int>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteQsosByIds(ids)
        }
    }

    fun moveQsosToProfile(ids: List<Int>, targetProfileId: Int) {
        if (ids.isEmpty() || targetProfileId <= 0) return
        viewModelScope.launch {
            repository.moveQsosToProfile(ids, targetProfileId)
        }
    }

    fun exportSelectedQsos(
        context: Context,
        qsos: List<Qso>,
        format: String,
        stationCallsign: String,
        uri: Uri,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
            if (!settings.isPremium) {
                onComplete?.invoke(false)
                return@launch
            }
            val content = if (format.equals("csv", ignoreCase = true)) {
                AdifHelper.exportToCsv(qsos, stationCallsign)
            } else {
                AdifHelper.exportToAdif(qsos, stationCallsign)
            }
            val ok = try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                true
            } catch (e: Exception) {
                android.util.Log.w("QsoViewModel", "Failed to export selected QSOs: ${e.message}")
                false
            }
            onComplete?.invoke(ok)
        }
    }

    fun exportPotaActivation(
        context: Context,
        qsos: List<Qso>,
        stationCallsign: String,
        parkRef: String,
        uri: Uri,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
            if (!settings.isPremium) {
                onComplete?.invoke(false)
                return@launch
            }
            val adif = AdifHelper.exportPotaActivationAdif(qsos, stationCallsign, parkRef)
            val ok = try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(adif.toByteArray(Charsets.UTF_8))
                }
                true
            } catch (e: Exception) {
                android.util.Log.w("QsoViewModel", "Failed to export POTA activation: ${e.message}")
                false
            }
            onComplete?.invoke(ok)
        }
    }

    fun exportCabrillo(
        context: Context,
        profileId: Int,
        contestName: String,
        uri: Uri,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
            if (!settings.isPremium) {
                onComplete?.invoke(false)
                return@launch
            }
            val qsos = repository.getQsosForProfileSync(profileId)
            val profile = repository.getLogProfileSync(profileId)
            val cabrillo = AdifHelper.exportToCabrillo(
                qsos = qsos,
                stationCallsign = profile?.callsign.orEmpty(),
                contestName = contestName,
                operatorName = profile?.name.orEmpty(),
                gridSquare = profile?.gridSquare.orEmpty()
            )
            val ok = try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(cabrillo.toByteArray(Charsets.UTF_8))
                }
                true
            } catch (e: Exception) {
                android.util.Log.w("QsoViewModel", "Failed to export Cabrillo: ${e.message}")
                false
            }
            onComplete?.invoke(ok)
        }
    }

    fun exportFullBackup(
        context: Context,
        uri: Uri,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
                if (!settings.isPremium) {
                    onResult(Result.failure(SecurityException("Backup & Restore is a Premium feature.")))
                    return@launch
                }
                val summaryMsg = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val profiles = repository.getAllLogProfilesSync()
                    val allQsos = repository.getAllQsosSync()
                    val prefs = com.example.util.BackupManager.BackupPreferences(
                        themeMode = settings.themeMode,
                        primaryColor = settings.primaryColor,
                        defaultMode = settings.defaultMode,
                        animationsEnabled = settings.animationsEnabled,
                        saveCurrentSession = settings.saveCurrentSession,
                        liquidGlassEnabled = settings.liquidGlassEnabled,
                        txPowerLocked = _isTxPowerLocked.value,
                        lockedTxPower = sharedPreferences.getString("locked_tx_power", "").orEmpty(),
                        rigLocked = _isRigLocked.value,
                        lockedRig = sharedPreferences.getString("locked_rig", "").orEmpty(),
                        antennaLocked = _isAntennaLocked.value,
                        lockedAntenna = sharedPreferences.getString("locked_antenna", "").orEmpty()
                    )
                    val payload = com.example.util.BackupManager.BackupPayload(
                        currentLogProfileOriginalId = settings.currentLogProfileId,
                        profiles = profiles,
                        qsos = allQsos,
                        preferences = prefs
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        com.example.util.BackupManager.writeZipBackup(payload, out)
                    } ?: throw java.io.IOException("Unable to open backup destination.")
                    "Backed up ${profiles.size} log(s) and ${allQsos.size} QSO(s)."
                }
                onResult(Result.success(summaryMsg))
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }
    }

    fun restoreFullBackup(
        context: Context,
        uri: Uri,
        replaceExisting: Boolean,
        onResult: (Result<com.example.util.BackupManager.RestoreSummary>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val settings = appSettings.value ?: repository.getOrCreateSettingsSync()
                if (!settings.isPremium) {
                    onResult(Result.failure(SecurityException("Backup & Restore is a Premium feature.")))
                    return@launch
                }
                val summary = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val payload = context.contentResolver.openInputStream(uri)?.use { stream ->
                        com.example.util.BackupManager.readBackup(stream)
                    } ?: throw java.io.IOException("Unable to open backup file.")
                    applyBackupPayload(payload, replaceExisting, settings)
                }
                onResult(Result.success(summary))
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }
    }

    internal suspend fun applyBackupPayload(
        payload: com.example.util.BackupManager.BackupPayload,
        replaceExisting: Boolean,
        currentSettings: AppSettings
    ): com.example.util.BackupManager.RestoreSummary {
        val profileIdMap = mutableMapOf<Int, Int>()
        var profilesRestored = 0
        var qsosRestored = 0
        var duplicatesSkipped = 0

        if (replaceExisting) {
            repository.deleteAllLogProfilesAndQsos()
            for (p in payload.profiles) {
                val newId = repository.insertLogProfile(p.copy(id = 0, qrzApiKey = "")).toInt()
                profileIdMap[p.id] = newId
                profilesRestored++
            }
            val mappedQsos = payload.qsos.mapNotNull { q ->
                val targetId = profileIdMap[q.logProfileId] ?: profileIdMap.values.firstOrNull() ?: return@mapNotNull null
                q.copy(id = 0, logProfileId = targetId, qrzSyncPending = false)
            }
            if (mappedQsos.isNotEmpty()) {
                repository.insertQsos(mappedQsos)
                qsosRestored = mappedQsos.size
            }
            val newCurrentProfileId = profileIdMap[payload.currentLogProfileOriginalId]
                ?: profileIdMap.values.firstOrNull()
                ?: -1
            // Preserve current entitlement, privacy policy acceptance, and encrypted QRZ credentials
            val bp = payload.preferences
            repository.insertSettings(
                currentSettings.copy(
                    currentLogProfileId = newCurrentProfileId,
                    themeMode = bp.themeMode,
                    primaryColor = bp.primaryColor,
                    defaultMode = bp.defaultMode,
                    animationsEnabled = bp.animationsEnabled,
                    saveCurrentSession = bp.saveCurrentSession,
                    liquidGlassEnabled = bp.liquidGlassEnabled
                )
            )
            _isTxPowerLocked.value = bp.txPowerLocked
            _isRigLocked.value = bp.rigLocked
            _isAntennaLocked.value = bp.antennaLocked
            sharedPreferences.edit()
                .putBoolean("tx_power_locked", bp.txPowerLocked)
                .putString("locked_tx_power", bp.lockedTxPower)
                .putBoolean("rig_locked", bp.rigLocked)
                .putString("locked_rig", bp.lockedRig)
                .putBoolean("antenna_locked", bp.antennaLocked)
                .putString("locked_antenna", bp.lockedAntenna)
                .apply()
        } else {
            val existingProfiles = repository.getAllLogProfilesSync()
            for (p in payload.profiles) {
                val existing = existingProfiles.firstOrNull {
                    it.logName.equals(p.logName, ignoreCase = true) &&
                        it.callsign.equals(p.callsign, ignoreCase = true)
                }
                if (existing != null) {
                    profileIdMap[p.id] = existing.id
                } else {
                    val newId = repository.insertLogProfile(p.copy(id = 0, qrzApiKey = "")).toInt()
                    profileIdMap[p.id] = newId
                    profilesRestored++
                }
            }
            val existingByProfile = mutableMapOf<Int, MutableSet<String>>()
            for (targetId in profileIdMap.values.toSet()) {
                val keys = repository.getQsosForProfileSync(targetId).mapTo(mutableSetOf()) {
                    "${it.callsign.uppercase()}|${it.startDate}|${it.band.lowercase()}|${it.mode.uppercase()}"
                }
                existingByProfile[targetId] = keys
            }
            val toInsert = mutableListOf<Qso>()
            for (q in payload.qsos) {
                val targetId = profileIdMap[q.logProfileId] ?: continue
                val keySet = existingByProfile.getOrPut(targetId) { mutableSetOf() }
                val sigKey = "${q.callsign.uppercase()}|${q.startDate}|${q.band.lowercase()}|${q.mode.uppercase()}"
                if (keySet.add(sigKey)) {
                    toInsert.add(q.copy(id = 0, logProfileId = targetId, qrzSyncPending = false))
                } else {
                    duplicatesSkipped++
                }
            }
            if (toInsert.isNotEmpty()) {
                repository.insertQsos(toInsert)
                qsosRestored = toInsert.size
            }
        }
        return com.example.util.BackupManager.RestoreSummary(
            profilesRestored = profilesRestored,
            qsosRestored = qsosRestored,
            duplicatesSkipped = duplicatesSkipped
        )
    }

    suspend fun validateEqslCredentials(
        username: String,
        password: String,
        qthNickname: String
    ): com.example.network.ExternalUploadResult {
        return com.example.network.ExternalLogbookService.validateEqslCredentials(
            username = username,
            password = password,
            qthNickname = qthNickname
        )
    }

    fun uploadProfileToEqsl(
        context: Context,
        profileId: Int,
        onResult: (com.example.network.ExternalUploadResult) -> Unit
    ) {
        viewModelScope.launch {
            val profile = repository.getLogProfileSync(profileId)
            val qsos = repository.getQsosForProfileSync(profileId)
            val user = com.example.security.SecureCredentialsStore.getEqslUsername(context)
            val pass = com.example.security.SecureCredentialsStore.getEqslPassword(context)
            val nick = com.example.security.SecureCredentialsStore.getEqslQthNickname(context)
            val res = com.example.network.ExternalLogbookService.uploadToEqsl(
                qsos = qsos,
                stationCallsign = profile?.callsign.orEmpty(),
                username = user,
                password = pass,
                qthNickname = nick
            )
            onResult(res)
        }
    }

    suspend fun validateLotwCredentials(
        username: String,
        password: String
    ): com.example.network.ExternalUploadResult {
        return com.example.network.ExternalLogbookService.validateLotwCredentials(
            username = username,
            password = password
        )
    }

    fun syncProfileLotwConfirmations(
        context: Context,
        profileId: Int,
        onResult: (com.example.network.LotwSyncResult) -> Unit
    ) {
        viewModelScope.launch {
            val profile = repository.getLogProfileSync(profileId)
            val qsos = repository.getQsosForProfileSync(profileId)
            val user = com.example.security.SecureCredentialsStore.getLotwUsername(context)
            val pass = com.example.security.SecureCredentialsStore.getLotwPassword(context)
            val res = com.example.network.ExternalLogbookService.syncLotwConfirmations(
                username = user,
                password = pass,
                localQsos = qsos,
                logName = profile?.logName.orEmpty()
            )
            if (res.success && res.lastQslTimestamp.isNotBlank()) {
                com.example.security.SecureCredentialsStore.setLotwLastQsl(res.lastQslTimestamp, context)
            }
            onResult(res)
        }
    }

    fun uploadLotwTq8Uri(
        context: Context,
        uri: Uri,
        onResult: (com.example.network.ExternalUploadResult) -> Unit
    ) {
        viewModelScope.launch {
            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val maxBytes = 20L * 1024L * 1024L
                    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val read = stream.read(chunk)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) {
                                throw IllegalArgumentException("Selected .tq8 file exceeds the 20 MB limit.")
                            }
                            buffer.write(chunk, 0, read)
                        }
                        buffer.toByteArray()
                    } ?: return@withContext com.example.network.ExternalUploadResult(false, "Unable to read the selected file.")
                    val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "log.tq8"
                    com.example.network.ExternalLogbookService.uploadLotwTq8(bytes, fileName)
                } catch (e: Exception) {
                    com.example.network.ExternalUploadResult(false, e.localizedMessage ?: "Failed to read .tq8 file.")
                }
            }
            onResult(res)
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
        val preservedPower = if (_isTxPowerLocked.value) {
            _currentQso.value.txPower.ifEmpty { sharedPreferences.getString("locked_tx_power", "").orEmpty() }
        } else ""
        val preservedRig = if (_isRigLocked.value) {
            _currentQso.value.myRig.ifEmpty { sharedPreferences.getString("locked_rig", "").orEmpty() }
        } else ""
        val preservedAntenna = if (_isAntennaLocked.value) {
            _currentQso.value.myAntenna.ifEmpty { sharedPreferences.getString("locked_antenna", "").orEmpty() }
        } else ""
        _currentQso.value = com.example.data.Qso(
            frequency = sessionFrequency ?: "",
            band = sessionBand ?: "",
            mode = currentMode,
            rstSent = defaultRst,
            rstReceived = defaultRst,
            comment = preservedComment,
            txPower = preservedPower,
            myRig = preservedRig,
            myAntenna = preservedAntenna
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