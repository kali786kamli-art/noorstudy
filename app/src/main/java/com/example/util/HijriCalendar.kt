package com.example.util

import java.util.Calendar
import java.util.Locale

data class HijriDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..30
    val monthName: String,
    val shortMonthName: String
)

/**
 * Pure-Kotlin Gregorian <-> Hijri (Islamic) calendar conversion using the standard
 * Tabular / Kuwaiti algorithm via Julian Day Number, supporting minSdk 24+ with
 * a user-configurable day offset (-1, 0, +1) for regional moon sighting accuracy.
 */
object HijriCalendar {

    private val HIJRI_MONTHS = listOf(
        "Muharram",
        "Safar",
        "Rabi al-Awwal",
        "Rabi al-Thani",
        "Jumada al-Ula",
        "Jumada al-Akhirah",
        "Rajab",
        "Shaban",
        "Ramadan",
        "Shawwal",
        "Dhul Qadah",
        "Dhul Hijjah"
    )

    private val HIJRI_SHORT_MONTHS = listOf(
        "Muh",
        "Saf",
        "Rab I",
        "Rab II",
        "Jum I",
        "Jum II",
        "Raj",
        "Sha",
        "Ram",
        "Shaw",
        "Dhu Q",
        "Dhu H"
    )

    private val GREGORIAN_MONTHS = listOf(
        "January",
        "February",
        "March",
        "April",
        "May",
        "June",
        "July",
        "August",
        "September",
        "October",
        "November",
        "December"
    )

    private val GREGORIAN_SHORT_MONTHS = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    /**
     * Converts a Gregorian date (month 1..12, day 1..31) to Hijri with optional
     * day offset clamped to -1..+1 for local moon sighting adjustment.
     */
    fun fromGregorian(
        year: Int,
        month: Int,
        day: Int,
        dayOffset: Int = 0
    ): HijriDate {
        val clampedOffset = dayOffset.coerceIn(-1, 1)
        val jdn = gregorianToJulianDay(year, month, day) + clampedOffset
        return julianDayToHijri(jdn)
    }

    fun fromDateKey(dateKey: String, dayOffset: Int = 0): HijriDate? {
        val parts = parseDateKey(dateKey) ?: return null
        return fromGregorian(parts.first, parts.second, parts.third, dayOffset)
    }

    fun parseDateKey(dateKey: String): Triple<Int, Int, Int>? {
        val chunks = dateKey.trim().split("-")
        if (chunks.size != 3) return null
        val y = chunks[0].toIntOrNull() ?: return null
        val m = chunks[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        val d = chunks[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return null
        return Triple(y, m, d)
    }

    fun formatDateKey(year: Int, month: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun formatGregorianMonthHeader(year: Int, month: Int): String {
        val name = GREGORIAN_MONTHS.getOrElse(month - 1) { "Month" }
        return "$name $year"
    }

    fun formatGregorianShortDate(dateKey: String): String {
        val (year, month, day) = parseDateKey(dateKey) ?: return dateKey
        val shortMonth = GREGORIAN_SHORT_MONTHS.getOrElse(month - 1) { "" }
        return "$day $shortMonth $year"
    }

    fun formatHijriMonthHeader(year: Int, month: Int, dayOffset: Int = 0): String {
        val daysInMonth = daysInGregorianMonth(year, month)
        val start = fromGregorian(year, month, 1, dayOffset)
        val end = fromGregorian(year, month, daysInMonth, dayOffset)
        return when {
            start.month == end.month && start.year == end.year ->
                "${start.monthName} ${start.year} AH"
            start.year == end.year ->
                "${start.monthName} – ${end.monthName} ${start.year} AH"
            else ->
                "${start.shortMonthName} ${start.year} – ${end.shortMonthName} ${end.year} AH"
        }
    }

    fun formatHijriFullDate(date: HijriDate): String {
        return "${date.day} ${date.monthName} ${date.year} AH"
    }

    fun daysInGregorianMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance(IndiaTime.TIME_ZONE).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * Returns 0 for Sunday, 1 for Monday, ..., 6 for Saturday.
     */
    fun firstDayOfWeekOffset(year: Int, month: Int): Int {
        val cal = Calendar.getInstance(IndiaTime.TIME_ZONE).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    internal fun gregorianToJulianDay(year: Int, month: Int, day: Int): Long {
        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        return day.toLong() +
            (153L * m + 2L) / 5L +
            365L * y +
            y / 4L -
            y / 100L +
            y / 400L -
            32045L
    }

    internal fun julianDayToHijri(jdn: Long): HijriDate {
        // Kuwaiti / Tabular Islamic calendar algorithm
        var l = jdn - 1948440L + 10632L
        val n = (l - 1L) / 10631L
        l = l - 10631L * n + 354L
        val j = ((10985L - l) / 5316L) * ((50L * l) / 17719L) +
            (l / 5670L) * ((43L * l) / 15238L)
        l = l - ((30L - j) / 15L) * ((17719L * j) / 50L) -
            (j / 16L) * ((15238L * j) / 43L) + 29L
        val month = ((24L * l) / 709L).toInt().coerceIn(1, 12)
        val day = (l - (709L * month) / 24L).toInt().coerceIn(1, 30)
        val year = (30L * n + j - 30L).toInt()
        return HijriDate(
            year = year,
            month = month,
            day = day,
            monthName = HIJRI_MONTHS[month - 1],
            shortMonthName = HIJRI_SHORT_MONTHS[month - 1]
        )
    }
}
