package com.example.util

import com.example.data.DEFAULT_PRIMARY_COLOR
import com.example.data.LogProfile
import com.example.data.Qso
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Full multi-log ZIP/JSON backup & restore utility.
 * Explicitly excludes all account passwords, API keys, and entitlement state.
 */
object BackupManager {
    const val BACKUP_SCHEMA_VERSION = 1
    const val MAX_BACKUP_UNCOMPRESSED_BYTES: Long = 50L * 1024L * 1024L
    const val ENTRY_NAME = "radiolog_backup.json"

    data class BackupPreferences(
        val themeMode: Int = 1,
        val primaryColor: Long = DEFAULT_PRIMARY_COLOR,
        val defaultMode: String = "USB",
        val animationsEnabled: Boolean = true,
        val saveCurrentSession: Boolean = true,
        val liquidGlassEnabled: Boolean = false,
        val txPowerLocked: Boolean = false,
        val lockedTxPower: String = "",
        val rigLocked: Boolean = false,
        val lockedRig: String = "",
        val antennaLocked: Boolean = false,
        val lockedAntenna: String = ""
    )

    data class BackupPayload(
        val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
        val exportedAtUtcMs: Long = System.currentTimeMillis(),
        val currentLogProfileOriginalId: Int = -1,
        val profiles: List<LogProfile>,
        val qsos: List<Qso>,
        val preferences: BackupPreferences = BackupPreferences()
    )

    data class RestoreSummary(
        val profilesRestored: Int,
        val qsosRestored: Int,
        val duplicatesSkipped: Int
    )

    fun serializeToJson(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("format", "RadioLogProBackup")
        root.put("schemaVersion", payload.schemaVersion)
        root.put("exportedAtUtcMs", payload.exportedAtUtcMs)
        root.put("currentLogProfileOriginalId", payload.currentLogProfileOriginalId)

        val prefsObj = JSONObject().apply {
            put("themeMode", payload.preferences.themeMode)
            put("primaryColor", payload.preferences.primaryColor)
            put("defaultMode", payload.preferences.defaultMode)
            put("animationsEnabled", payload.preferences.animationsEnabled)
            put("saveCurrentSession", payload.preferences.saveCurrentSession)
            put("liquidGlassEnabled", payload.preferences.liquidGlassEnabled)
            put("txPowerLocked", payload.preferences.txPowerLocked)
            put("lockedTxPower", payload.preferences.lockedTxPower)
            put("rigLocked", payload.preferences.rigLocked)
            put("lockedRig", payload.preferences.lockedRig)
            put("antennaLocked", payload.preferences.antennaLocked)
            put("lockedAntenna", payload.preferences.lockedAntenna)
        }
        root.put("preferences", prefsObj)

        val profilesArr = JSONArray()
        for (p in payload.profiles) {
            // Explicitly omit qrzApiKey so no secret is ever written to backup archives
            profilesArr.put(JSONObject().apply {
                put("id", p.id)
                put("logName", p.logName)
                put("callsign", p.callsign)
                put("name", p.name)
                put("gridSquare", p.gridSquare)
                put("qrzSyncCallsign", p.qrzSyncCallsign)
            })
        }
        root.put("profiles", profilesArr)

        val qsosArr = JSONArray()
        for (q in payload.qsos) {
            qsosArr.put(JSONObject().apply {
                put("id", q.id)
                put("logProfileId", q.logProfileId)
                put("callsign", q.callsign)
                put("startDate", q.startDate)
                put("endDate", q.endDate)
                put("band", q.band)
                put("mode", q.mode)
                put("frequency", q.frequency)
                put("rstSent", q.rstSent)
                put("rstReceived", q.rstReceived)
                put("dxcc", q.dxcc)
                put("country", q.country)
                put("operatorName", q.operatorName)
                put("comment", q.comment)
                put("ituZone", q.ituZone)
                put("cqZone", q.cqZone)
                put("myGridSquare", q.myGridSquare)
                put("gridSquare", q.gridSquare)
                put("mySig", q.mySig)
                put("mySigInfo", q.mySigInfo)
                put("sig", q.sig)
                put("sigInfo", q.sigInfo)
                put("txPower", q.txPower)
                put("myRig", q.myRig)
                put("myAntenna", q.myAntenna)
            })
        }
        root.put("qsos", qsosArr)

        return root.toString(2)
    }

    fun writeZipBackup(payload: BackupPayload, outputStream: OutputStream) {
        val jsonBytes = serializeToJson(payload).toByteArray(Charsets.UTF_8)
        ZipOutputStream(outputStream).use { zip ->
            val entry = ZipEntry(ENTRY_NAME)
            zip.putNextEntry(entry)
            zip.write(jsonBytes)
            zip.closeEntry()
            zip.finish()
        }
    }

    private fun readStreamBounded(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException(
                    "Backup exceeds maximum allowed size (${maxBytes / (1024 * 1024)} MB)"
                )
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    fun readBackup(inputStream: InputStream, maxUncompressedBytes: Long = MAX_BACKUP_UNCOMPRESSED_BYTES): BackupPayload {
        val buffered = BufferedInputStream(inputStream)
        buffered.mark(4)
        val header = ByteArray(4)
        val headerRead = buffered.read(header)
        buffered.reset()

        val isZip = headerRead >= 4 &&
            header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            (header[2] == 0x03.toByte() || header[2] == 0x05.toByte() || header[2] == 0x07.toByte())

        val jsonText = if (isZip) {
            var extracted: ByteArray? = null
            ZipInputStream(buffered).use { zis ->
                var totalUncompressed = 0L
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory && (entry.name == ENTRY_NAME || entry.name.endsWith(".json", ignoreCase = true))) {
                        val remaining = (maxUncompressedBytes - totalUncompressed).coerceAtLeast(0L)
                        val bytes = readStreamBounded(zis, remaining)
                        totalUncompressed += bytes.size
                        extracted = bytes
                        zis.closeEntry()
                        break
                    }
                    zis.closeEntry()
                }
            }
            val bytes = extracted ?: throw IllegalArgumentException("Backup ZIP does not contain a valid JSON archive.")
            String(bytes, Charsets.UTF_8)
        } else {
            val bytes = readStreamBounded(buffered, maxUncompressedBytes)
            String(bytes, Charsets.UTF_8)
        }

        return parseJson(jsonText)
    }

    fun parseJson(jsonText: String): BackupPayload {
        if (jsonText.isBlank()) {
            throw IllegalArgumentException("Backup file is empty.")
        }
        val root = try {
            JSONObject(jsonText.removePrefix("\uFEFF"))
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup file is corrupted or not valid JSON.")
        }

        val format = root.optString("format", "")
        if (format.isNotEmpty() && format != "RadioLogProBackup") {
            throw IllegalArgumentException("Unrecognized backup format: $format")
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion < 1 || schemaVersion > BACKUP_SCHEMA_VERSION) {
            throw IllegalArgumentException("Unsupported backup schema version: $schemaVersion")
        }

        val exportedAt = root.optLong("exportedAtUtcMs", System.currentTimeMillis())
        val currentProfileOrigId = root.optInt("currentLogProfileOriginalId", -1)

        val prefsObj = root.optJSONObject("preferences")
        val prefs = if (prefsObj != null) {
            BackupPreferences(
                themeMode = prefsObj.optInt("themeMode", 1).coerceIn(0, 2),
                primaryColor = prefsObj.optLong("primaryColor", DEFAULT_PRIMARY_COLOR),
                defaultMode = prefsObj.optString("defaultMode", "USB").ifBlank { "USB" },
                animationsEnabled = prefsObj.optBoolean("animationsEnabled", true),
                saveCurrentSession = prefsObj.optBoolean("saveCurrentSession", true),
                liquidGlassEnabled = prefsObj.optBoolean("liquidGlassEnabled", false),
                txPowerLocked = prefsObj.optBoolean("txPowerLocked", false),
                lockedTxPower = prefsObj.optString("lockedTxPower", ""),
                rigLocked = prefsObj.optBoolean("rigLocked", false),
                lockedRig = prefsObj.optString("lockedRig", ""),
                antennaLocked = prefsObj.optBoolean("antennaLocked", false),
                lockedAntenna = prefsObj.optString("lockedAntenna", "")
            )
        } else {
            BackupPreferences()
        }

        val profilesArr = root.optJSONArray("profiles")
            ?: throw IllegalArgumentException("Backup file is missing log profiles.")
        val profiles = mutableListOf<LogProfile>()
        for (i in 0 until profilesArr.length()) {
            val obj = profilesArr.optJSONObject(i) ?: continue
            profiles.add(
                LogProfile(
                    id = obj.optInt("id", i + 1),
                    logName = obj.optString("logName", "Imported Log").ifBlank { "Imported Log" },
                    callsign = obj.optString("callsign", "N0CALL").uppercase(),
                    name = obj.optString("name", ""),
                    gridSquare = LocationHelper.filterGridSquare(obj.optString("gridSquare", "")),
                    qrzApiKey = "", // Never restore external secrets from backups
                    qrzSyncCallsign = obj.optString("qrzSyncCallsign", "")
                )
            )
        }

        val qsosArr = root.optJSONArray("qsos") ?: JSONArray()
        val qsos = mutableListOf<Qso>()
        for (i in 0 until qsosArr.length()) {
            val obj = qsosArr.optJSONObject(i) ?: continue
            qsos.add(
                Qso(
                    id = obj.optInt("id", 0),
                    logProfileId = obj.optInt("logProfileId", 0),
                    callsign = obj.optString("callsign", "").uppercase(),
                    startDate = obj.optLong("startDate", 0L),
                    endDate = obj.optLong("endDate", 0L),
                    band = obj.optString("band", ""),
                    mode = obj.optString("mode", ""),
                    frequency = obj.optString("frequency", ""),
                    rstSent = obj.optString("rstSent", "59"),
                    rstReceived = obj.optString("rstReceived", "59"),
                    dxcc = obj.optString("dxcc", ""),
                    country = obj.optString("country", ""),
                    operatorName = obj.optString("operatorName", ""),
                    comment = obj.optString("comment", ""),
                    ituZone = obj.optString("ituZone", ""),
                    cqZone = obj.optString("cqZone", ""),
                    myGridSquare = LocationHelper.filterGridSquare(obj.optString("myGridSquare", "")),
                    gridSquare = LocationHelper.filterGridSquare(obj.optString("gridSquare", "")),
                    mySig = obj.optString("mySig", ""),
                    mySigInfo = obj.optString("mySigInfo", ""),
                    sig = obj.optString("sig", ""),
                    sigInfo = obj.optString("sigInfo", ""),
                    qrzSyncPending = false,
                    txPower = obj.optString("txPower", ""),
                    myRig = obj.optString("myRig", ""),
                    myAntenna = obj.optString("myAntenna", "")
                )
            )
        }

        return BackupPayload(
            schemaVersion = schemaVersion,
            exportedAtUtcMs = exportedAt,
            currentLogProfileOriginalId = currentProfileOrigId,
            profiles = profiles,
            qsos = qsos,
            preferences = prefs
        )
    }

    fun readBackupBytes(bytes: ByteArray): BackupPayload = readBackup(ByteArrayInputStream(bytes))
}
