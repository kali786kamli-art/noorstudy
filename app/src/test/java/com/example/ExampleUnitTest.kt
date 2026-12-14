package com.example

import com.example.ui.NoorStudyViewModel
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
    fun streakStats_calculatesCurrentBestTotalAndLast7Days() {
        val nowMillis = Calendar.getInstance().apply {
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
}
