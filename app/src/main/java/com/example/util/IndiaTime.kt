package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Fixed India Standard Time (Bihar, India — Asia/Kolkata, UTC+05:30) used consistently across
 * countdown calculations, date displays, daily check-ins, and AI timer creation.
 */
object IndiaTime {
    val TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    private val FULL_ISO_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}$")
    private val SHORT_ISO_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}$")
    private val ISO_EXTRACT_REGEX =
        Regex("^([0-9]{4}-[0-9]{2}-[0-9]{2})[T ]([0-9]{2}:[0-9]{2}(?::[0-9]{2})?)")

    fun nowCalendar(epochMillis: Long = System.currentTimeMillis()): Calendar =
        Calendar.getInstance(TIME_ZONE).apply { timeInMillis = epochMillis }

    fun formatIso(epochMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TIME_ZONE
        }.format(Date(epochMillis))

    fun parseIsoMillis(isoIst: String): Long? {
        val normalized = normalizeIso(isoIst) ?: return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                isLenient = false
                timeZone = TIME_ZONE
            }.parse(normalized)?.time
        }.getOrNull()
    }

    /**
     * Normalizes an ISO date/time string into strict `yyyy-MM-dd'T'HH:mm:ss` (IST local wall time),
     * stripping optional trailing fractional seconds, `Z`, or `+05:30` offset suffixes.
     */
    fun normalizeIso(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (FULL_ISO_REGEX.matches(trimmed)) return trimmed
        if (SHORT_ISO_REGEX.matches(trimmed)) return "$trimmed:00"

        val match = ISO_EXTRACT_REGEX.find(trimmed) ?: return null
        val datePart = match.groupValues[1]
        val timePart = match.groupValues[2]
        val fullTime = if (timePart.length == 5) "$timePart:00" else timePart
        val candidate = "${datePart}T$fullTime"
        return candidate.takeIf { FULL_ISO_REGEX.matches(it) }
    }
}
