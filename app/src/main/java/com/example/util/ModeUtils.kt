package com.example.util

enum class ModeType {
    RS,    // Phone (2 digits: 59, 59+10...)
    RST,   // CW / Digital RST (3 digits: 599, 599+10...)
    DB     // Digital dB SNR (-50 to +50: -15, +02, 00...)
}

object ModeUtils {

    val SUPPORTED_MODES = listOf(
        // Phone / RS (2 digits)
        "USB", "LSB", "SSB", "AM", "FM", "DSB", "DV", "C4FM", "DSTAR", "DMR",
        // CW / Digital RST (3 digits)
        "CW", "RTTY", "PSK31", "PSK63", "PSK110", "CONTESTI", "OLIVIA", "MFSK", "THOR", "THRB",
        // Digital dB (-50 to +50)
        "FT8", "FT4", "FT2", "MSK144", "JT65", "JT9", "Q65", "FST4", "JS8", "ARDOP"
    )

    fun getModeType(mode: String): ModeType {
        val upper = mode.trim().uppercase()
        return when (upper) {
            "FT8", "FT4", "FT2", "MSK144", "JT65", "JT9", "Q65", "FST4", "JS8", "ARDOP" -> ModeType.DB
            "CW", "RTTY", "PSK31", "PSK63", "PSK110", "CONTESTI", "OLIVIA", "MFSK", "THOR", "THRB" -> ModeType.RST
            else -> ModeType.RS
        }
    }

    fun isValidMode(mode: String): Boolean {
        if (mode.isBlank()) return false
        val upper = mode.trim().uppercase()
        return SUPPORTED_MODES.any { it.equals(upper, ignoreCase = true) }
    }

    fun normalizeMode(mode: String): String {
        val upper = mode.trim().uppercase()
        val matched = SUPPORTED_MODES.firstOrNull { it.equals(upper, ignoreCase = true) }
        return matched ?: upper
    }

    fun isValidRstForMode(rst: String, mode: String): Boolean {
        if (rst.isBlank()) return false
        val modeType = getModeType(mode)
        return when (modeType) {
            ModeType.DB -> {
                val regex = Regex("^[-+]?\\d{1,2}$")
                if (!regex.matches(rst.trim())) return false
                val num = rst.trim().toIntOrNull() ?: return false
                num in -50..50
            }
            ModeType.RST -> {
                val regex = Regex("^([1-5][1-8][1-9]|[1-5]9[1-9](\\+\\d{1,2})?)$")
                regex.matches(rst.trim())
            }
            ModeType.RS -> {
                val regex = Regex("^([1-5][1-8]|[1-5]9(\\+\\d{1,2})?)$")
                regex.matches(rst.trim())
            }
        }
    }

    fun filterRstInputForMode(input: String, mode: String): String {
        val modeType = getModeType(mode)
        return when (modeType) {
            ModeType.DB -> {
                var filtered = input.filter { c -> c.isDigit() || c == '+' || c == '-' }
                if (filtered.startsWith("+") || filtered.startsWith("-")) {
                    val sign = filtered[0]
                    val rest = filtered.substring(1).filter { it.isDigit() }.take(2)
                    sign + rest
                } else {
                    filtered.filter { it.isDigit() }.take(2)
                }
            }
            ModeType.RST, ModeType.RS -> {
                val isCw = (modeType == ModeType.RST)
                var filtered = input.filter { c -> c.isDigit() || c == '+' }
                if (filtered.count { c -> c == '+' } > 1) {
                    val firstPlus = filtered.indexOf('+')
                    filtered = filtered.substring(0, firstPlus + 1) + filtered.substring(firstPlus + 1).replace("+", "")
                }
                if (filtered.contains('+')) {
                    val beforePlus = filtered.substringBefore('+')
                    val isValidForPlus = if (isCw) {
                        beforePlus.length >= 3 && beforePlus[1] == '9'
                    } else {
                        beforePlus.length >= 2 && beforePlus[1] == '9'
                    }
                    if (!isValidForPlus) {
                        filtered = filtered.replace("+", "")
                    }
                }
                val maxLength = if (isCw) 6 else 5
                filtered.take(maxLength)
            }
        }
    }

    fun convertRstForMode(rst: String, newMode: String, oldMode: String): String {
        val newType = getModeType(newMode)
        val oldType = getModeType(oldMode)
        if (newType == oldType) return rst

        return when (newType) {
            ModeType.DB -> "-15"
            ModeType.RST -> "599"
            ModeType.RS -> "59"
        }
    }

    fun getReportOptionsForMode(mode: String): List<String> {
        val modeType = getModeType(mode)
        return when (modeType) {
            ModeType.DB -> {
                val list = mutableListOf<String>()
                for (i in 50 downTo 1) {
                    list.add(String.format(java.util.Locale.ROOT, "+%02d", i))
                }
                list.add("00")
                for (i in 1..50) {
                    list.add(String.format(java.util.Locale.ROOT, "-%02d", i))
                }
                list
            }
            ModeType.RST -> {
                val list = mutableListOf<String>()
                for (i in 50 downTo 5 step 5) {
                    list.add("599+${i}")
                }
                for (r in 5 downTo 1) {
                    for (s in 9 downTo 1) {
                        list.add("${r}${s}9")
                    }
                }
                list
            }
            ModeType.RS -> {
                val list = mutableListOf<String>()
                for (i in 50 downTo 5 step 5) {
                    list.add("59+${i}")
                }
                for (r in 5 downTo 1) {
                    for (s in 9 downTo 1) {
                        list.add("${r}${s}")
                    }
                }
                list
            }
        }
    }

    fun detectMode(frequencyKHz: Double?, info: String?): String {
        val infoText = info?.lowercase() ?: ""

        // 1. Check explicit mode in spot comment/info
        val explicitMode = when {
            Regex("\\bft8\\b").containsMatchIn(infoText) -> "FT8"
            Regex("\\bft4\\b").containsMatchIn(infoText) -> "FT4"
            Regex("\\bft2\\b").containsMatchIn(infoText) -> "FT2"
            Regex("\\b(js8|js8call)\\b").containsMatchIn(infoText) -> "JS8"
            Regex("\\b(cw|c\\.w\\.|c/w)\\b").containsMatchIn(infoText) -> "CW"
            Regex("\\brtty\\b").containsMatchIn(infoText) -> "RTTY"
            Regex("\\bpsk31\\b").containsMatchIn(infoText) -> "PSK31"
            Regex("\\bpsk63\\b").containsMatchIn(infoText) -> "PSK63"
            Regex("\\bpsk\\b").containsMatchIn(infoText) -> "PSK31"
            Regex("\\busb\\b").containsMatchIn(infoText) -> "USB"
            Regex("\\blsb\\b").containsMatchIn(infoText) -> "LSB"
            Regex("\\b(ssb|phone)\\b").containsMatchIn(infoText) -> {
                if (frequencyKHz != null && frequencyKHz < 10000.0) "LSB" else "USB"
            }
            Regex("\\bfm\\b").containsMatchIn(infoText) -> "FM"
            Regex("\\bam\\b").containsMatchIn(infoText) -> "AM"
            Regex("\\b(c4fm|ysf)\\b").containsMatchIn(infoText) -> "C4FM"
            Regex("\\b(dstar|d-star)\\b").containsMatchIn(infoText) -> "DSTAR"
            Regex("\\bdmr\\b").containsMatchIn(infoText) -> "DMR"
            Regex("\\bmsk144\\b").containsMatchIn(infoText) -> "MSK144"
            Regex("\\bjt65\\b").containsMatchIn(infoText) -> "JT65"
            Regex("\\bjt9\\b").containsMatchIn(infoText) -> "JT9"
            Regex("\\bq65\\b").containsMatchIn(infoText) -> "Q65"
            else -> null
        }
        if (explicitMode != null) return explicitMode

        // 2. Infer from frequency (in kHz) based on international IARU band plans
        if (frequencyKHz != null) {
            val freq = frequencyKHz
            return when {
                // Exact digital calling frequencies (within +/- 2 kHz)
                Math.abs(freq - 1840.0) <= 2.0 -> "FT8"
                Math.abs(freq - 3573.0) <= 2.0 -> "FT8"
                Math.abs(freq - 3575.5) <= 1.5 -> "FT4"
                Math.abs(freq - 5357.0) <= 2.0 -> "FT8"
                Math.abs(freq - 7074.0) <= 2.0 -> "FT8"
                Math.abs(freq - 7047.5) <= 1.5 -> "FT4"
                Math.abs(freq - 7078.0) <= 1.5 -> "JS8"
                Math.abs(freq - 10136.0) <= 2.0 -> "FT8"
                Math.abs(freq - 10140.0) <= 1.5 -> "FT4"
                Math.abs(freq - 14074.0) <= 2.0 -> "FT8"
                Math.abs(freq - 14080.0) <= 1.5 -> "FT4"
                Math.abs(freq - 18100.0) <= 2.0 -> "FT8"
                Math.abs(freq - 18104.0) <= 1.5 -> "FT4"
                Math.abs(freq - 21074.0) <= 2.0 -> "FT8"
                Math.abs(freq - 21140.0) <= 1.5 -> "FT4"
                Math.abs(freq - 24915.0) <= 2.0 -> "FT8"
                Math.abs(freq - 24919.0) <= 1.5 -> "FT4"
                Math.abs(freq - 28074.0) <= 2.0 -> "FT8"
                Math.abs(freq - 28180.0) <= 1.5 -> "FT4"
                Math.abs(freq - 50313.0) <= 2.0 -> "FT8"
                Math.abs(freq - 50318.0) <= 1.5 -> "FT4"
                Math.abs(freq - 144174.0) <= 2.0 -> "FT8"

                // 160m (1800 - 2000 kHz)
                freq in 1800.0..1838.0 -> "CW"
                freq in 1838.0..1843.0 -> "FT8"
                freq in 1843.0..2000.0 -> "LSB"

                // 80m (3500 - 4000 kHz)
                freq in 3500.0..3570.0 -> "CW"
                freq in 3570.0..3600.0 -> "FT8"
                freq in 3600.0..4000.0 -> "LSB"

                // 60m (5351.5 - 5406 kHz)
                freq in 5351.5..5354.0 -> "CW"
                freq in 5354.0..5406.0 -> "USB"

                // 40m (7000 - 7300 kHz)
                freq in 7000.0..7040.0 -> "CW"
                freq in 7040.0..7080.0 -> "FT8"
                freq in 7080.0..7300.0 -> "LSB"

                // 30m (10100 - 10150 kHz - CW & Digital only)
                freq in 10100.0..10130.0 -> "CW"
                freq in 10130.0..10150.0 -> "FT8"

                // 20m (14000 - 14350 kHz)
                freq in 14000.0..14070.0 -> "CW"
                freq in 14070.0..14099.0 -> "FT8"
                freq in 14100.0..14350.0 -> "USB"

                // 17m (18068 - 18168 kHz)
                freq in 18068.0..18095.0 -> "CW"
                freq in 18095.0..18110.0 -> "FT8"
                freq in 18110.0..18168.0 -> "USB"

                // 15m (21000 - 21450 kHz)
                freq in 21000.0..21070.0 -> "CW"
                freq in 21070.0..21110.0 -> "FT8"
                freq in 21110.0..21450.0 -> "USB"

                // 12m (24890 - 24990 kHz)
                freq in 24890.0..24915.0 -> "CW"
                freq in 24915.0..24930.0 -> "FT8"
                freq in 24930.0..24990.0 -> "USB"

                // 10m (28000 - 29700 kHz)
                freq in 28000.0..28070.0 -> "CW"
                freq in 28070.0..28190.0 -> "FT8"
                freq in 28300.0..29300.0 -> "USB"
                freq in 29500.0..29700.0 -> "FM"

                // 6m (50000 - 54000 kHz)
                freq in 50000.0..50100.0 -> "CW"
                freq in 50100.0..50300.0 -> "USB"
                freq in 50300.0..50400.0 -> "FT8"
                freq in 51000.0..54000.0 -> "FM"

                // 2m (144000 - 148000 kHz)
                freq in 144000.0..144100.0 -> "CW"
                freq in 144100.0..144200.0 -> "FT8"
                freq in 144200.0..144300.0 -> "USB"
                freq in 144500.0..148000.0 -> "FM"

                // 70cm (420000 - 450000 kHz)
                freq in 432000.0..432100.0 -> "CW"
                freq in 432100.0..432400.0 -> "USB"
                freq in 433000.0..450000.0 -> "FM"

                // Fallback based on HF standard: < 10 MHz is LSB, >= 10 MHz is USB
                freq < 10000.0 -> "LSB"
                else -> "USB"
            }
        }

        return "USB"
    }

    fun detectRst(mode: String, info: String?): String {
        val infoText = info ?: ""
        val modeType = getModeType(mode)

        when (modeType) {
            ModeType.DB -> {
                // Look for SNR like "-15", "+03", "-08dB"
                val match = Regex("([+-]\\d{1,2})(?:\\s*db)?\\b", RegexOption.IGNORE_CASE).find(infoText)
                if (match != null) {
                    val rawNum = match.groupValues[1].toIntOrNull()
                    if (rawNum != null && rawNum in -50..50) {
                        return if (rawNum >= 0) String.format(java.util.Locale.ROOT, "+%02d", rawNum) else String.format(java.util.Locale.ROOT, "-%02d", -rawNum)
                    }
                }
                return "00"
            }
            ModeType.RST -> {
                val match = Regex("\\b([1-5][1-9]9)\\b").find(infoText)
                if (match != null) {
                    return match.groupValues[1]
                }
                return "599"
            }
            ModeType.RS -> {
                val match = Regex("\\b([1-5][1-9])\\b").find(infoText)
                if (match != null) {
                    return match.groupValues[1]
                }
                return "59"
            }
        }
    }
}
