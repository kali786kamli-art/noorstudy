package com.example

import com.example.ui.NoorStudyViewModel
import com.example.util.IndiaTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {
    @Test
    fun countdown_computesZeroWhenPast() {
        val past = NoorStudyViewModel.computeCountdown(
            targetIsoLocal = "2020-01-01T00:00:00",
            nowMillis = System.currentTimeMillis()
        )
        assertEquals("00", past.days)
        assertEquals("00", past.hours)
        assertEquals("00", past.mins)
        assertEquals("00", past.secs)
        assertTrue(past.isEnded)
    }

    @Test
    fun countdown_computesExactIstNewYearCountdown() {
        // 31 Dec 2026 23:58:45 IST -> 1 Jan 2027 00:00:00 IST = 0d 00h 01m 15s
        val nowIstMillis = Calendar.getInstance(IndiaTime.TIME_ZONE).apply {
            set(2026, Calendar.DECEMBER, 31, 23, 58, 45)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val parts = NoorStudyViewModel.computeCountdown(
            targetIsoLocal = "2027-01-01T00:00:00",
            nowMillis = nowIstMillis
        )

        assertEquals("00", parts.days)
        assertEquals("00", parts.hours)
        assertEquals("01", parts.mins)
        assertEquals("15", parts.secs)
        assertTrue(!parts.isEnded)
    }

    @Test
    fun indiaTime_normalizesIsoWithOffsetsAndSpaces() {
        assertEquals("2027-01-01T00:00:00", IndiaTime.normalizeIso("2027-01-01T00:00:00+05:30"))
        assertEquals("2027-01-01T00:00:00", IndiaTime.normalizeIso("2027-01-01T00:00:00Z"))
        assertEquals("2027-01-01T09:30:00", IndiaTime.normalizeIso("2027-01-01 09:30"))
    }

    @Test
    fun streakStats_calculatesCurrentBestTotalAndLast7Days() {
        val nowMillis = Calendar.getInstance(IndiaTime.TIME_ZONE).apply {
            set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val stats = NoorStudyViewModel.computeStreakStats(
            checkInKeys = setOf("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-14"),
            nowMillis = nowMillis
        )

        assertEquals(1, stats.currentStreak)
        assertEquals(3, stats.bestStreak)
        assertEquals(4, stats.totalDays)
        assertTrue(stats.isTappedToday)
        assertEquals(7, stats.last7Days.size)
        assertTrue(stats.last7Days.last().isCompleted)
    }

    @Test
    fun appUpdateManager_parsesBuildNumbersAndValidatesUrls() {
        assertEquals(
            14,
            com.example.update.AppUpdateManager.parseRemoteBuildNumber(
                tagName = "debug-apk-build-14-1",
                releaseTitle = "Debug APK Build #14",
                assetName = "noorstudy-debug-build-14.apk"
            )
        )
        assertEquals(
            27,
            com.example.update.AppUpdateManager.parseRemoteBuildNumber(
                tagName = "v1.0.27",
                releaseTitle = "Release 27",
                assetName = "noorstudy.apk"
            )
        )
        assertEquals(
            38,
            com.example.update.AppUpdateManager.parseRemoteBuildNumber(
                tagName = "debug-apk-build-18-1",
                releaseTitle = "Debug APK Build #18",
                assetName = "noorstudy-debug-build-18.apk",
                releaseNotes = "- Version Code: 38\n- Build Number: #18"
            )
        )
        assertTrue(com.example.update.AppUpdateManager.isTrustedGitHubUrl("https://github.com/kali786kamli-art/noorstudy/releases/download/tag/app.apk"))
        assertTrue(com.example.update.AppUpdateManager.isTrustedGitHubUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(!com.example.update.AppUpdateManager.isTrustedGitHubUrl("http://github.com/insecure.apk"))
        assertTrue(!com.example.update.AppUpdateManager.isTrustedGitHubUrl("https://evil.example.com/fake.apk"))

        assertTrue(com.example.update.AppUpdateManager.hasValidApkMagicBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
        assertTrue(!com.example.update.AppUpdateManager.hasValidApkMagicBytes("<!DO".toByteArray()))
        assertTrue(com.example.update.AppUpdateManager.haveMatchingCertificates(setOf("abc123"), setOf("abc123")))
        assertTrue(!com.example.update.AppUpdateManager.haveMatchingCertificates(setOf("abc123"), setOf("def456")))
    }

    @Test
    fun hijriCalendar_convertsGregorianAndAppliesMoonSightingOffset() {
        val base = com.example.util.HijriCalendar.fromGregorian(2026, 3, 20, dayOffset = 0)
        val minusOne = com.example.util.HijriCalendar.fromGregorian(2026, 3, 20, dayOffset = -1)
        val plusOne = com.example.util.HijriCalendar.fromGregorian(2026, 3, 20, dayOffset = 1)

        assertEquals(1447, base.year)
        assertTrue(base.month in 1..12)
        assertTrue(base.day in 1..30)
        // Applying -1 and +1 must produce distinct adjacent dates
        assertTrue(minusOne != base)
        assertTrue(plusOne != base)
        assertTrue(minusOne != plusOne)

        // Offset clamping outside -1..1
        val clampedHigh = com.example.util.HijriCalendar.fromGregorian(2026, 3, 20, dayOffset = 5)
        assertEquals(plusOne, clampedHigh)

        val header = com.example.util.HijriCalendar.formatHijriMonthHeader(2026, 3, dayOffset = 0)
        assertTrue(header.contains("1447 AH"))
    }
}
