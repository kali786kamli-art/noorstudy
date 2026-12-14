package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("NoorStudy", appName)
  }

  @Test
  fun `countdown computes zero when target is in the past`() {
    val past = com.example.ui.NoorStudyViewModel.computeCountdown(
      targetIsoLocal = "2020-01-01T00:00:00",
      nowMillis = System.currentTimeMillis()
    )
    assertEquals("00", past.days)
    assertEquals("00", past.hours)
    assertEquals("00", past.mins)
    assertEquals("00", past.secs)
  }

  @Test
  fun `streak stats calculate current best total and last 7 days`() {
    val nowMillis = java.util.Calendar.getInstance().apply {
      set(2026, java.util.Calendar.DECEMBER, 14, 10, 0, 0)
    }.timeInMillis

    val stats = com.example.ui.NoorStudyViewModel.computeStreakStats(
      checkInKeys = setOf("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-14"),
      nowMillis = nowMillis
    )

    assertEquals(1, stats.currentStreak)
    assertEquals(3, stats.bestStreak)
    assertEquals(4, stats.totalDays)
    assertEquals(true, stats.isTappedToday)
    assertEquals(7, stats.last7Days.size)
    assertEquals(true, stats.last7Days.last().isCompleted)
  }
}
