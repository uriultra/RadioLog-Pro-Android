package com.example.data

import android.content.Context
import com.example.network.QrzResponse
import com.example.network.QrzService
import com.example.security.SecureCredentialsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class QsoRepository(
    private val qsoDao: QsoDao,
    private val logProfileDao: LogProfileDao,
    private val appSettingsDao: AppSettingsDao,
    private val qrzService: QrzService = QrzService(),
    private val context: Context? = null
) {
    private val settingsWriteMutex = Mutex()

    suspend fun <T> withSettingsLock(block: suspend () -> T): T =
        withContext(Dispatchers.IO) {
            settingsWriteMutex.withLock { block() }
        }

    init {
        context?.let { SecureCredentialsStore.init(it) }
    }

    private fun hydrateSettings(raw: AppSettings?): AppSettings? {
        raw ?: return null
        val storedPassword = SecureCredentialsStore.getQrzPassword(context)
        val effectivePassword = storedPassword.ifEmpty { raw.qrzPassword }
        return raw.copy(qrzPassword = effectivePassword, qrzApiKey = "")
    }

    private fun hydrateProfile(raw: LogProfile): LogProfile {
        val storedKey = SecureCredentialsStore.getProfileApiKey(raw.id, context)
        val effectiveKey = storedKey.ifEmpty { raw.qrzApiKey }
        return raw.copy(qrzApiKey = effectiveKey)
    }

    /**
     * One-time seamless migration moving any legacy plaintext QRZ password or per-profile
     * API keys out of Room SQLite into Android KeyStore AES-256-GCM encrypted storage.
     */
    suspend fun migrateLegacyPlaintextCredentialsIfNeeded() {
        withSettingsLock {
            val rawSettings = appSettingsDao.getSettingsSync()
            if (rawSettings != null && (rawSettings.qrzPassword.isNotBlank() || rawSettings.qrzApiKey.isNotBlank())) {
                if (rawSettings.qrzPassword.isNotBlank()) {
                    SecureCredentialsStore.setQrzPassword(rawSettings.qrzPassword, context)
                }
                appSettingsDao.insertSettings(rawSettings.copy(qrzPassword = "", qrzApiKey = ""))
                recordAuthorizedSettingsSignature()
            }
        }

        val rawProfiles = logProfileDao.getAllLogProfilesSync()
        for (profile in rawProfiles) {
            if (profile.qrzApiKey.isNotBlank()) {
                SecureCredentialsStore.setProfileApiKey(profile.id, profile.qrzApiKey, context)
                logProfileDao.updateLogProfile(profile.copy(qrzApiKey = ""))
            }
        }
    }

    fun getQsosForProfile(logProfileId: Int): Flow<List<Qso>> = qsoDao.getQsosForProfile(logProfileId)

    suspend fun getQsosForProfileSync(logProfileId: Int): List<Qso> = qsoDao.getQsosForProfileSync(logProfileId)

    suspend fun getAllQsosSync(): List<Qso> = qsoDao.getAllQsosSync()

    suspend fun deleteQsosForProfile(logProfileId: Int) = qsoDao.deleteQsosForProfile(logProfileId)

    suspend fun deleteQsosByIds(ids: List<Int>) {
        if (ids.isNotEmpty()) qsoDao.deleteQsosByIds(ids)
    }

    suspend fun moveQsosToProfile(ids: List<Int>, targetProfileId: Int) {
        if (ids.isNotEmpty()) qsoDao.moveQsosToProfile(ids, targetProfileId)
    }

    suspend fun deleteAllLogProfilesAndQsos() {
        qsoDao.deleteAll()
        logProfileDao.deleteAll()
    }

    suspend fun insertQsos(qsos: List<Qso>) = qsoDao.insertQsos(qsos)

    suspend fun insert(qso: Qso): Long {
        return qsoDao.insertQso(qso)
    }

    suspend fun markQrzSynced(id: Int) {
        qsoDao.markQrzSynced(id)
    }

    suspend fun getPendingQrzSyncQsos(logProfileId: Int): List<Qso> =
        qsoDao.getPendingQrzSyncQsos(logProfileId)

    fun getPendingQrzSyncCount(logProfileId: Int): Flow<Int> =
        qsoDao.getPendingQrzSyncCount(logProfileId)

    suspend fun update(qso: Qso) {
        qsoDao.updateQso(qso)
    }

    suspend fun deleteLogProfile(logProfile: LogProfile) {
        SecureCredentialsStore.removeProfileApiKey(logProfile.id, context)
        logProfileDao.deleteLogProfile(logProfile)
    }

    suspend fun delete(qso: Qso) {
        qsoDao.deleteQso(qso)
    }

    val allLogProfiles: Flow<List<LogProfile>> =
        combine(logProfileDao.getAllLogProfiles(), SecureCredentialsStore.version) { profiles, _ ->
            profiles.map { hydrateProfile(it) }
        }

    suspend fun getAllLogProfilesSync(): List<LogProfile> =
        logProfileDao.getAllLogProfilesSync().map { hydrateProfile(it) }

    fun getLogProfile(id: Int): Flow<LogProfile?> =
        combine(logProfileDao.getLogProfile(id), SecureCredentialsStore.version) { profile, _ ->
            profile?.let { hydrateProfile(it) }
        }

    suspend fun getLogProfileSync(id: Int): LogProfile? =
        logProfileDao.getLogProfileSync(id)?.let { hydrateProfile(it) }

    suspend fun insertLogProfile(logProfile: LogProfile): Long {
        val insertedId = logProfileDao.insertLogProfile(logProfile.copy(qrzApiKey = ""))
        if (logProfile.qrzApiKey.isNotBlank()) {
            SecureCredentialsStore.setProfileApiKey(insertedId.toInt(), logProfile.qrzApiKey, context)
        }
        return insertedId
    }

    suspend fun updateLogProfile(logProfile: LogProfile) {
        SecureCredentialsStore.setProfileApiKey(logProfile.id, logProfile.qrzApiKey, context)
        logProfileDao.updateLogProfile(logProfile.copy(qrzApiKey = ""))
    }

    val appSettings: Flow<AppSettings?> =
        combine(appSettingsDao.getSettings(), SecureCredentialsStore.version) { settings, _ ->
            hydrateSettings(settings)
        }

    suspend fun getSettingsSync(): AppSettings? = hydrateSettings(appSettingsDao.getSettingsSync())

    suspend fun getRawSettingsSync(): AppSettings? = appSettingsDao.getSettingsSync()

    suspend fun getIsPremiumSync(): Boolean? = appSettingsDao.getIsPremiumSync()

    private suspend fun recordAuthorizedSettingsSignature() {
        val ctx = context ?: return
        val current = appSettingsDao.getSettingsSync() ?: return
        com.example.billing.SubscriptionFailsafeManager.recordAuthorizedDatabaseSettings(ctx, current)
    }

    suspend fun insertSettings(settings: AppSettings) {
        withSettingsLock {
            SecureCredentialsStore.setQrzPassword(settings.qrzPassword, context)
            appSettingsDao.insertSettings(settings.copy(qrzPassword = "", qrzApiKey = ""))
            recordAuthorizedSettingsSignature()
        }
    }

    suspend fun insertSettingsIgnore(settings: AppSettings): Long {
        return withSettingsLock {
            val rowId = appSettingsDao.insertSettingsIgnore(settings.copy(qrzPassword = "", qrzApiKey = ""))
            if (rowId != -1L && settings.qrzPassword.isNotBlank()) {
                SecureCredentialsStore.setQrzPassword(settings.qrzPassword, context)
            }
            if (rowId != -1L) {
                recordAuthorizedSettingsSignature()
            }
            rowId
        }
    }

    suspend fun updateSettings(settings: AppSettings) {
        withSettingsLock {
            SecureCredentialsStore.setQrzPassword(settings.qrzPassword, context)
            appSettingsDao.updateSettings(settings.copy(qrzPassword = "", qrzApiKey = ""))
            recordAuthorizedSettingsSignature()
        }
    }

    suspend fun getOrCreateSettingsSync(): AppSettings {
        getSettingsSync()?.let { return it }
        withSettingsLock {
            if (appSettingsDao.getSettingsSync() == null) {
                appSettingsDao.insertSettingsIgnore(AppSettings())
                recordAuthorizedSettingsSignature()
            }
        }
        return getSettingsSync() ?: AppSettings()
    }

    suspend fun setPremiumStatus(isPremium: Boolean) {
        withSettingsLock {
            val existing = appSettingsDao.getSettingsSync()
            val wasPremium = existing?.isPremium == true
            if (isPremium && wasPremium) {
                recordAuthorizedSettingsSignature()
                return@withSettingsLock
            }
            if (!isPremium && existing != null && !wasPremium) {
                val needsReset = existing.liquidGlassEnabled ||
                    existing.primaryColor != DEFAULT_PRIMARY_COLOR ||
                    existing.themeMode != 1
                if (needsReset) {
                    appSettingsDao.resetPremiumThemeAndDesign(DEFAULT_PRIMARY_COLOR)
                }
                val profiles = logProfileDao.getAllLogProfilesSync()
                val currentIdx = profiles.indexOfFirst { it.id == existing.currentLogProfileId }
                if (profiles.size > 2 && currentIdx >= 2) {
                    appSettingsDao.updateCurrentLogProfileId(profiles.first().id)
                }
                recordAuthorizedSettingsSignature()
                return@withSettingsLock
            }
            val updated = appSettingsDao.updateIsPremium(isPremium)
            if (updated == 0) {
                appSettingsDao.insertSettingsIgnore(AppSettings(isPremium = isPremium, themeMode = 1))
                appSettingsDao.updateIsPremium(isPremium)
            }
            if (isPremium && !wasPremium) {
                // Keep lighting in Light mode (1) when unlocking Premium until the user explicitly changes it.
                appSettingsDao.updateThemeMode(1)
            } else if (!isPremium) {
                appSettingsDao.resetPremiumThemeAndDesign(DEFAULT_PRIMARY_COLOR)
                val profiles = logProfileDao.getAllLogProfilesSync()
                val currentId = appSettingsDao.getSettingsSync()?.currentLogProfileId ?: -1
                val currentIdx = profiles.indexOfFirst { it.id == currentId }
                if (profiles.size > 2 && currentIdx >= 2) {
                    appSettingsDao.updateCurrentLogProfileId(profiles.first().id)
                }
            }
            recordAuthorizedSettingsSignature()
        }
    }

    suspend fun setHasAcceptedPrivacyPolicy(accepted: Boolean) {
        withSettingsLock {
            val updated = appSettingsDao.updateHasAcceptedPrivacyPolicy(accepted)
            if (updated == 0) {
                appSettingsDao.insertSettingsIgnore(AppSettings(hasAcceptedPrivacyPolicy = accepted))
                appSettingsDao.updateHasAcceptedPrivacyPolicy(accepted)
            }
            recordAuthorizedSettingsSignature()
        }
    }

    suspend fun setCurrentLogProfileId(profileId: Int) {
        withSettingsLock {
            val updated = appSettingsDao.updateCurrentLogProfileId(profileId)
            if (updated == 0) {
                appSettingsDao.insertSettingsIgnore(AppSettings(currentLogProfileId = profileId))
                appSettingsDao.updateCurrentLogProfileId(profileId)
            }
            recordAuthorizedSettingsSignature()
        }
    }

    suspend fun recoverSetupState(profileId: Int): Int {
        return withSettingsLock {
            val count = appSettingsDao.recoverSetupState(profileId)
            recordAuthorizedSettingsSignature()
            count
        }
    }

    suspend fun checkQrzConnection(username: String, password: String) = qrzService.checkQrzConnection(username, password)
    suspend fun checkQrzApiKey(apiKey: String) = qrzService.checkQrzApiKey(apiKey)
    suspend fun validateQrzApiKey(apiKey: String) = qrzService.validateQrzApiKey(apiKey)
    suspend fun insertQrzLogbook(adif: String, apiKey: String) = qrzService.insertQso(adif, apiKey)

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
        SecureCredentialsStore.clearAll(context)
        qsoDao.deleteAll()
        logProfileDao.deleteAll()
        appSettingsDao.deleteAll()
    }
}
