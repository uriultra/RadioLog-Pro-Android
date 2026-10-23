package com.example.data

import com.example.data.AppSettings
import com.example.data.AppSettingsDao
import com.example.data.LogProfile
import com.example.data.LogProfileDao
import com.example.network.QrzService
import com.example.network.HamDbService
import com.example.network.QrzResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class QsoRepository(
    private val qsoDao: QsoDao,
    private val logProfileDao: LogProfileDao,
    private val appSettingsDao: AppSettingsDao,
    private val qrzService: QrzService = QrzService(),
    private val hamDbService: HamDbService = HamDbService()
) {
    fun getQsosForProfile(logProfileId: Int): Flow<List<Qso>> = qsoDao.getQsosForProfile(logProfileId)

    suspend fun getQsosForProfileSync(logProfileId: Int): List<Qso> = qsoDao.getQsosForProfileSync(logProfileId)

    suspend fun deleteQsosForProfile(logProfileId: Int) = qsoDao.deleteQsosForProfile(logProfileId)

    suspend fun insertQsos(qsos: List<Qso>) = qsoDao.insertQsos(qsos)

    suspend fun insert(qso: Qso) {
        qsoDao.insertQso(qso)
    }

    suspend fun update(qso: Qso) {
        qsoDao.updateQso(qso)
    }

    suspend fun deleteLogProfile(logProfile: LogProfile) = logProfileDao.deleteLogProfile(logProfile)

    suspend fun delete(qso: Qso) {
        qsoDao.deleteQso(qso)
    }
    
    val allLogProfiles: Flow<List<LogProfile>> = logProfileDao.getAllLogProfiles()
    fun getLogProfile(id: Int): Flow<LogProfile?> = logProfileDao.getLogProfile(id)
    suspend fun getLogProfileSync(id: Int): LogProfile? = logProfileDao.getLogProfileSync(id)
    suspend fun insertLogProfile(logProfile: LogProfile): Long = logProfileDao.insertLogProfile(logProfile)
    suspend fun updateLogProfile(logProfile: LogProfile) = logProfileDao.updateLogProfile(logProfile)

    val appSettings: Flow<AppSettings?> = appSettingsDao.getSettings()
    suspend fun insertSettings(settings: AppSettings) = appSettingsDao.insertSettings(settings)
    suspend fun updateSettings(settings: AppSettings) = appSettingsDao.updateSettings(settings)

    suspend fun checkQrzConnection(username: String, password: String) = qrzService.checkQrzConnection(username, password)
    suspend fun checkQrzApiKey(apiKey: String) = qrzService.checkQrzApiKey(apiKey)
    suspend fun insertQrzLogbook(adif: String, apiKey: String) = qrzService.insertQso(adif, apiKey)
    suspend fun checkHasQrzPage(callsign: String): Boolean = qrzService.checkHasQrzPage(callsign)
    fun markQrzPageExists(callsign: String, exists: Boolean) = qrzService.markPageExists(callsign, exists)

    suspend fun lookupCallsign(callsign: String, username: String, password: String): QrzResponse? {
        var response: QrzResponse? = null
        val isQrzConnected = username.isNotBlank() && password.isNotBlank()
        
        if (isQrzConnected) {
            response = qrzService.lookupCallsign(callsign, username, password)
        }
        
        if (response == null || response.name.isNullOrBlank() || response.grid.isNullOrBlank() || response.dxcc.isNullOrBlank()) {
            val hamDbResponse = hamDbService.lookupCallsign(callsign)
            if (hamDbResponse != null) {
                response = QrzResponse(
                    callsign = callsign,
                    name = response?.name?.takeIf { it.isNotBlank() } ?: hamDbResponse.name,
                    country = response?.country?.takeIf { it.isNotBlank() } ?: hamDbResponse.country,
                    dxcc = response?.dxcc?.takeIf { it.isNotBlank() } ?: hamDbResponse.dxcc,
                    grid = response?.grid?.takeIf { it.isNotBlank() } ?: hamDbResponse.grid,
                    itu = response?.itu?.takeIf { it.isNotBlank() } ?: hamDbResponse.itu,
                    cq = response?.cq?.takeIf { it.isNotBlank() } ?: hamDbResponse.cq
                )
            }
        }
        
        // Ensure DXCC, ITU, and CQ always match authoritative ARRL reference data
        val prefixData = com.example.network.getPrefixData(callsign)
        if (response != null) {
            val authoritativeDxcc = prefixData["dxcc"]
                ?: response.country?.let { com.example.network.getDxccDataByCountry(it)?.get("dxcc") }
                ?: response.dxcc

            val authoritativeCountry = prefixData["country"]
                ?: response.country

            val authoritativeItu = response.itu?.takeIf { it.isNotBlank() }
                ?: prefixData["itu"]

            val authoritativeCq = response.cq?.takeIf { it.isNotBlank() }
                ?: prefixData["cq"]

            response = response.copy(
                country = authoritativeCountry,
                dxcc = authoritativeDxcc,
                itu = authoritativeItu,
                cq = authoritativeCq
            )
        } else if (prefixData.isNotEmpty()) {
            response = QrzResponse(
                callsign = callsign,
                name = null,
                country = prefixData["country"],
                dxcc = prefixData["dxcc"],
                grid = null,
                itu = prefixData["itu"],
                cq = prefixData["cq"]
            )
        }
        
        return response?.let {
            if (it.grid != null) {
                it.copy(grid = com.example.util.LocationHelper.formatGridSquare(it.grid))
            } else {
                it
            }
        }
    }

    suspend fun clearAllData() {
        qsoDao.deleteAll()
        logProfileDao.deleteAll()
        appSettingsDao.deleteAll()
    }
}
