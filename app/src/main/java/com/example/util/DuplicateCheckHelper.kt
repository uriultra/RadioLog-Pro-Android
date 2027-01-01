package com.example.util

import com.example.data.Qso
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DupeStatus {
    NONE,
    WORKED_OTHER_BAND_MODE,
    DUPE_SAME_BAND_MODE,
    POTA_NEW_UTC_DAY,
    POTA_DUPE_SAME_DAY
}

data class DupeCheckResult(
    val status: DupeStatus,
    val label: String,
    val isWarning: Boolean
)

object DuplicateCheckHelper {
    private fun utcDayKey(millis: Long): String {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(millis))
    }

    fun evaluate(currentQso: Qso, matchingPreviousQsos: List<Qso>): DupeCheckResult {
        if (matchingPreviousQsos.isEmpty()) {
            return DupeCheckResult(DupeStatus.NONE, "", isWarning = false)
        }

        val band = currentQso.band.trim()
        val mode = currentQso.mode.trim()
        val isPotaContext = (currentQso.sig.equals("POTA", ignoreCase = true) && currentQso.sigInfo.isNotBlank()) ||
            (currentQso.mySig.equals("POTA", ignoreCase = true) && currentQso.mySigInfo.isNotBlank())

        val sameBandMode = if (band.isNotEmpty() && mode.isNotEmpty()) {
            matchingPreviousQsos.filter {
                it.band.equals(band, ignoreCase = true) && it.mode.equals(mode, ignoreCase = true)
            }
        } else {
            emptyList()
        }

        if (sameBandMode.isNotEmpty()) {
            if (isPotaContext) {
                val targetDay = utcDayKey(currentQso.startDate)
                val workedSameDay = sameBandMode.any { utcDayKey(it.startDate) == targetDay }
                return if (workedSameDay) {
                    DupeCheckResult(
                        status = DupeStatus.POTA_DUPE_SAME_DAY,
                        label = "DUPE • Same UTC day POTA ($band $mode)",
                        isWarning = true
                    )
                } else {
                    DupeCheckResult(
                        status = DupeStatus.POTA_NEW_UTC_DAY,
                        label = "Worked prior UTC day • Valid POTA",
                        isWarning = false
                    )
                }
            }
            return DupeCheckResult(
                status = DupeStatus.DUPE_SAME_BAND_MODE,
                label = "DUPE • Worked on $band $mode",
                isWarning = true
            )
        }

        return DupeCheckResult(
            status = DupeStatus.WORKED_OTHER_BAND_MODE,
            label = "Worked before (${matchingPreviousQsos.size}) • New Band/Mode",
            isWarning = false
        )
    }
}
