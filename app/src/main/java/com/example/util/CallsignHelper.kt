package com.example.util

object CallsignHelper {
    /**
     * Validates that a callsign contains only uppercase letters, numbers, and up to 2 slashes
     * (e.g. prefix DL/4X4HQ, suffix 4X4HQ/P, or both DL/4X4HQ/P).
     * If there are no values before or after any slash (e.g. /4X4HQ, 4X4HQ/, /4X4HQ/, 4X4HQ//P),
     * it is marked as invalid.
     */
    fun isValidCallsign(callsign: String): Boolean {
        val c = callsign.trim().uppercase()
        if (c.isBlank()) return false
        if (!c.matches(Regex("^[A-Z0-9/]+$"))) return false

        val slashCount = c.count { it == '/' }
        if (slashCount > 2) return false

        val parts = c.split("/")
        // If there is any empty segment before, between, or after slashes, it is invalid
        if (parts.any { it.isEmpty() }) return false

        // Each part must contain only letters and numbers
        for (part in parts) {
            if (!part.matches(Regex("^[A-Z0-9]+$"))) return false
        }

        // At least one segment must represent a valid amateur radio callsign
        // (1-4 prefix alphanumeric characters, at least 1 digit, and suffix of any length containing alphanumeric/letters)
        val hasValidBase = parts.any { part ->
            part.matches(Regex("^[A-Z0-9]{1,4}[0-9]+[A-Z0-9]+$")) && part.any { it.isLetter() }
        }

        return hasValidBase
    }

    /**
     * Filters input to allow only letters, numbers, and up to 2 slashes,
     * with a maximum length of 30 characters.
     */
    fun filterCallsign(input: String, maxLength: Int = 30): String {
        val filtered = input.filter { c ->
            c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '/'
        }
        if (filtered.count { it == '/' } > 2) {
            // Drop excessive slashes beyond 2
            var slashCount = 0
            val sb = java.lang.StringBuilder()
            for (c in filtered) {
                if (c == '/') {
                    if (slashCount < 2) {
                        sb.append(c)
                        slashCount++
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString().take(maxLength).uppercase()
        }
        return filtered.take(maxLength).uppercase()
    }

    /**
     * Extracts the regular/base callsign from a callsign with operational modifiers
     * (e.g. DL/4X4HQ/P -> 4X4HQ, DL/4X5DX -> 4X5DX, 4X5DX/AM -> 4X5DX).
     *
     * QRZ.com logbook strictly requires the station callsign to match the logbook callsign exactly.
     */
    fun extractBaseCallsign(callsign: String): String {
        val trimmed = callsign.trim().uppercase()
        if (!trimmed.contains("/")) return trimmed

        val parts = trimmed.split("/").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return trimmed
        if (parts.size == 1) return parts[0]

        val commonSuffixes = setOf("P", "M", "MM", "AM", "QRP", "A", "B", "R", "LGT", "PORTABLE", "MOBILE")

        // Filter out single digits (e.g., /1, /4) and common operating status suffixes
        val filtered = parts.filter { part ->
            part !in commonSuffixes && !part.matches(Regex("^[0-9]$"))
        }.ifEmpty { parts }

        if (filtered.size == 1) return filtered[0]

        // Look for parts that conform to an amateur radio callsign structure
        // (1-4 prefix alphanumeric chars, at least 1 digit, and suffix containing letters/alphanumeric)
        val standardCallsigns = filtered.filter { part ->
            part.any { it.isDigit() } && part.any { it.isLetter() } &&
                part.matches(Regex("^[A-Z0-9]{1,4}[0-9]+[A-Z0-9]+$"))
        }

        if (standardCallsigns.isNotEmpty()) {
            return standardCallsigns.maxByOrNull { it.length } ?: standardCallsigns[0]
        }

        // Fallback to the longest part
        return filtered.maxByOrNull { it.length } ?: parts[0]
    }

    /**
     * Checks if two callsigns share the same base callsign (e.g., 4X4HQ and DL/4X4HQ/P).
     */
    fun matchesBaseCallsign(callsign1: String, callsign2: String): Boolean {
        val clean1 = callsign1.trim().uppercase()
        val clean2 = callsign2.trim().uppercase()
        if (clean1.isBlank() || clean2.isBlank()) return false
        if (clean1 == clean2) return true

        val base1 = extractBaseCallsign(clean1).uppercase()
        val base2 = extractBaseCallsign(clean2).uppercase()

        if (base1.isNotBlank() && base2.isNotBlank() && base1 == base2) return true
        if (base1.isNotBlank() && clean2.split('/').any { it.trim().uppercase() == base1 }) return true
        if (base2.isNotBlank() && clean1.split('/').any { it.trim().uppercase() == base2 }) return true

        return false
    }

    /**
     * Finds all QSOs matching the base callsign of the specified callsign, sorted newest first.
     */
    fun findMatchingPreviousQsos(
        callsign: String,
        allQsos: List<com.example.data.Qso>,
        excludeId: Int = 0
    ): List<com.example.data.Qso> {
        val cleanCall = callsign.trim().uppercase()
        if (cleanCall.isBlank()) return emptyList()

        return allQsos.filter { q ->
            if (excludeId != 0 && q.id == excludeId) return@filter false
            matchesBaseCallsign(cleanCall, q.callsign)
        }.sortedByDescending { it.startDate }
    }
}
