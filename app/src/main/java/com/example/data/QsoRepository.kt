package com.example.data

import com.example.data.AppSettings
import com.example.data.AppSettingsDao
import com.example.data.LogProfile
import com.example.data.LogProfileDao
import com.example.network.QrzService
import com.example.network.QrzResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class QsoRepository(
    private val qsoDao: QsoDao,
    private val logProfileDao: LogProfileDao,
    private val appSettingsDao: AppSettingsDao,
    private val qrzService: QrzService = QrzService()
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
    suspend fun getAllLogProfilesSync(): List<LogProfile> = logProfileDao.getAllLogProfilesSync()
    fun getLogProfile(id: Int): Flow<LogProfile?> = logProfileDao.getLogProfile(id)
    suspend fun getLogProfileSync(id: Int): LogProfile? = logProfileDao.getLogProfileSync(id)
    suspend fun insertLogProfile(logProfile: LogProfile): Long = logProfileDao.insertLogProfile(logProfile)
    suspend fun updateLogProfile(logProfile: LogProfile) = logProfileDao.updateLogProfile(logProfile)

    val appSettings: Flow<AppSettings?> = appSettingsDao.getSettings()
    suspend fun getSettingsSync(): AppSettings? = appSettingsDao.getSettingsSync()
    suspend fun getIsPremiumSync(): Boolean? = appSettingsDao.getIsPremiumSync()
    suspend fun insertSettings(settings: AppSettings) = appSettingsDao.insertSettings(settings)
    suspend fun insertSettingsIgnore(settings: AppSettings): Long = appSettingsDao.insertSettingsIgnore(settings)
    suspend fun updateSettings(settings: AppSettings) = appSettingsDao.updateSettings(settings)

    suspend fun getOrCreateSettingsSync(): AppSettings {
        appSettingsDao.getSettingsSync()?.let { return it }
        appSettingsDao.insertSettingsIgnore(AppSettings())
        return appSettingsDao.getSettingsSync() ?: AppSettings()
    }

    suspend fun setPremiumStatus(isPremium: Boolean) {
        val updated = appSettingsDao.updateIsPremium(isPremium)
        if (updated == 0) {
            appSettingsDao.insertSettingsIgnore(AppSettings(isPremium = isPremium))
            appSettingsDao.updateIsPremium(isPremium)
        }
    }

    suspend fun setHasAcceptedPrivacyPolicy(accepted: Boolean) {
        val updated = appSettingsDao.updateHasAcceptedPrivacyPolicy(accepted)
        if (updated == 0) {
            appSettingsDao.insertSettingsIgnore(AppSettings(hasAcceptedPrivacyPolicy = accepted))
            appSettingsDao.updateHasAcceptedPrivacyPolicy(accepted)
        }
    }

    suspend fun setCurrentLogProfileId(profileId: Int) {
        val updated = appSettingsDao.updateCurrentLogProfileId(profileId)
        if (updated == 0) {
            appSettingsDao.insertSettingsIgnore(AppSettings(currentLogProfileId = profileId))
            appSettingsDao.updateCurrentLogProfileId(profileId)
        }
    }

    suspend fun recoverSetupState(profileId: Int): Int = appSettingsDao.recoverSetupState(profileId)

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
        
        // Ensure DXCC, ITU, and CQ always match authoritative ARRL reference data from local database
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
